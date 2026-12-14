/*
 TeslaGram — a fork of exteraGram (https://github.com/exteraSquad/exteraGram).
 Licensed under the GNU GPL v. 3 or later.
*/

package com.teslagram.messenger.preferences

import android.app.Activity
import android.content.Intent
import android.view.View
import com.exteragram.messenger.preferences.BasePreferencesActivity
import com.teslagram.messenger.spy.TeslaSpy
import com.teslagram.messenger.tgSpyAttachmentsLimitMb
import com.teslagram.messenger.tgSpyReplyToDeletedWarning
import com.teslagram.messenger.tgSpySaveAttachments
import com.teslagram.messenger.tgSpySaveDeleted
import com.teslagram.messenger.tgSpySaveEdits
import com.teslagram.messenger.tgSpySaveLastOnline
import com.teslagram.messenger.tgSpySaveReadDate
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.FileLog
import org.telegram.messenger.LocaleController.formatString
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.messenger.Utilities
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.Components.BulletinFactory
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.io.File
import java.util.ArrayList

class SpyPreferencesActivity : BasePreferencesActivity() {

    enum class Item {
        SAVE_DELETED,
        SAVE_EDITS,
        SAVE_ATTACHMENTS,
        ATTACHMENTS_LIMIT,
        READ_DATE,
        LAST_ONLINE,
        REPLY_WARNING,
        EXPORT,
        IMPORT,
        CLEAR;

        val id: Int = ordinal + 1
    }

    companion object {
        private const val REQUEST_IMPORT = 4301
        private val LIMITS_MB = intArrayOf(300, 1024, 2048, 5120, 16384, 0)
    }

    private lateinit var limitNames: Array<CharSequence>
    @Volatile private var attachmentsSize = -1L

    override fun initializeOptionStrings() {
        limitNames = arrayOf("300 MB", "1 GB", "2 GB", "5 GB", "16 GB", "∞")
    }

    override fun getTitle(): String = getString(R.string.TGSpy)

    override fun onFragmentCreate(): Boolean {
        refreshAttachmentsSize()
        return super.onFragmentCreate()
    }

    private fun refreshAttachmentsSize() {
        Utilities.globalQueue.postRunnable {
            attachmentsSize = TeslaSpy.attachmentsSize()
            AndroidUtilities.runOnUIThread { if (fragmentView != null) listView.adapter?.update(true) }
        }
    }

    private val limitIndex: Int
        get() = LIMITS_MB.indexOf(tgSpyAttachmentsLimitMb).let { if (it < 0) LIMITS_MB.size - 1 else it }

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(UItem.asHeader(getString(R.string.TGSpy)))
        items.add(uCheck(Item.SAVE_DELETED, getString(R.string.TGSpySaveDeleted), tgSpySaveDeleted, searchable = false))
        items.add(uCheck(Item.SAVE_EDITS, getString(R.string.TGSpySaveEdits), tgSpySaveEdits, searchable = false))
        items.add(UItem.asShadow(getString(R.string.TGSpyDeletedInfo)))

        items.add(uCheck(Item.SAVE_ATTACHMENTS, getString(R.string.TGSpySaveAttachments), tgSpySaveAttachments, searchable = false))
        if (tgSpySaveAttachments) {
            items.add(uButton(Item.ATTACHMENTS_LIMIT, getString(R.string.TGSpyAttachmentsLimit), value = limitNames[limitIndex], showDivider = false, searchable = false))
        }
        val used = if (attachmentsSize < 0) "…" else AndroidUtilities.formatFileSize(attachmentsSize)
        items.add(UItem.asShadow(formatString(R.string.TGSpyAttachmentsInfo, used, "TeslaGram/Saved Attachments")))

        items.add(uCheck(Item.READ_DATE, getString(R.string.TGSpySaveReadDate), tgSpySaveReadDate, searchable = false))
        items.add(UItem.asShadow(getString(R.string.TGSpySaveReadDateInfo)))

        items.add(uCheck(Item.LAST_ONLINE, getString(R.string.TGSpySaveLastOnline), tgSpySaveLastOnline, searchable = false))
        items.add(UItem.asShadow(getString(R.string.TGSpySaveLastOnlineInfo)))

        items.add(uCheck(Item.REPLY_WARNING, getString(R.string.TGSpyReplyWarning), tgSpyReplyToDeletedWarning, searchable = false))
        items.add(UItem.asShadow(getString(R.string.TGSpyReplyWarningInfo)))

        items.add(uButton(Item.EXPORT, getString(R.string.TGSpyExport), R.drawable.msg_share, searchable = false))
        items.add(uButton(Item.IMPORT, getString(R.string.TGSpyImport), R.drawable.msg_download, showDivider = false, searchable = false))
        items.add(UItem.asShadow())
        items.add(uButton(Item.CLEAR, getString(R.string.TGSpyClear), R.drawable.msg_delete, showDivider = false, searchable = false, red = true))
        items.add(UItem.asShadow(formatString(R.string.TGSpyClearInfo, TeslaSpy.getInstance(currentAccount).deletedCount())))
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        when (Item.entries.getOrNull(item.id - 1)) {
            Item.SAVE_DELETED -> toggleBooleanSettingAndRefresh(item) { tgSpySaveDeleted = it }
            Item.SAVE_EDITS -> toggleBooleanSettingAndRefresh(item) { tgSpySaveEdits = it }
            Item.SAVE_ATTACHMENTS -> toggleBooleanSettingAndRefresh(item) { tgSpySaveAttachments = it }
            Item.ATTACHMENTS_LIMIT -> showListDialog(item, limitNames, getString(R.string.TGSpyAttachmentsLimit), limitIndex) { i ->
                tgSpyAttachmentsLimitMb = LIMITS_MB[i]
            }
            Item.READ_DATE -> toggleBooleanSettingAndRefresh(item) { tgSpySaveReadDate = it }
            Item.LAST_ONLINE -> toggleBooleanSettingAndRefresh(item) { tgSpySaveLastOnline = it }
            Item.REPLY_WARNING -> toggleBooleanSettingAndRefresh(item) { tgSpyReplyToDeletedWarning = it }
            Item.EXPORT -> TeslaSpy.getInstance(currentAccount).exportDatabase { file: File? ->
                if (file != null) {
                    BulletinFactory.of(this).createSimpleBulletin(R.raw.done, formatString(R.string.TGSpyExported, "Download/" + file.name)).show()
                } else {
                    BulletinFactory.of(this).createErrorBulletin(getString(R.string.UnknownError)).show()
                }
            }
            Item.IMPORT -> {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
                try {
                    startActivityForResult(intent, REQUEST_IMPORT)
                } catch (e: Exception) {
                    FileLog.e(e)
                }
            }
            Item.CLEAR -> confirmClear()
            else -> {}
        }
    }

    private fun confirmClear() {
        val activity = parentActivity ?: return
        val dialog = AlertDialog.Builder(activity, resourceProvider)
            .setTitle(getString(R.string.TGSpyClear))
            .setMessage(getString(R.string.TGSpyClearConfirm))
            .setPositiveButton(getString(R.string.TGSpyClear)) { _, _ ->
                TeslaSpy.getInstance(currentAccount).clear {
                    if (fragmentView != null) {
                        refreshAttachmentsSize()
                        listView.adapter?.update(true)
                        BulletinFactory.of(this).createSimpleBulletin(R.raw.done, getString(R.string.TGSpyCleared)).show()
                    }
                }
            }
            .setNegativeButton(getString(R.string.Cancel), null)
            .create()
        showDialog(dialog)
        (dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE) as? android.widget.TextView)
            ?.setTextColor(org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_text_RedBold))
    }

    override fun onActivityResultFragment(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResultFragment(requestCode, resultCode, data)
        if (requestCode != REQUEST_IMPORT || resultCode != Activity.RESULT_OK) return
        val uri = data?.data ?: return
        val activity = parentActivity ?: return
        Utilities.globalQueue.postRunnable {
            try {
                val tmp = File(activity.cacheDir, "teslagram_spy_import.db")
                activity.contentResolver.openInputStream(uri)?.use { input ->
                    tmp.outputStream().use { output -> input.copyTo(output) }
                }
                TeslaSpy.getInstance(currentAccount).importDatabase(tmp) {
                    tmp.delete()
                    if (fragmentView != null) {
                        listView.adapter?.update(true)
                        BulletinFactory.of(this).createSimpleBulletin(R.raw.done, getString(R.string.TGSpyImported)).show()
                    }
                }
            } catch (e: Exception) {
                FileLog.e(e)
            }
        }
    }
}
