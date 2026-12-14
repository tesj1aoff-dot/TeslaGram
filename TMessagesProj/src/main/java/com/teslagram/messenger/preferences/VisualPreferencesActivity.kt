/*
 TeslaGram — a fork of exteraGram (https://github.com/exteraSquad/exteraGram).
 Licensed under the GNU GPL v. 3 or later.
*/

package com.teslagram.messenger.preferences

import android.view.View
import com.exteragram.messenger.preferences.BasePreferencesActivity
import com.exteragram.messenger.titleText
import com.teslagram.messenger.tgCustomTitle
import com.teslagram.messenger.tgInterfaceStyle
import com.teslagram.messenger.ui.TeslaUi
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.NotificationCenter
import org.telegram.messenger.R
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList

class VisualPreferencesActivity : BasePreferencesActivity() {

    companion object {
        /** The iPhone style switch is shown once the iPhone message menu is in place. */
        const val IPHONE_STYLE_READY = false
    }

    enum class Item {
        INTERFACE_STYLE,
        CHAT_LIST_TITLE;

        val id: Int = ordinal + 1
    }

    private lateinit var styles: Array<CharSequence>
    private lateinit var titles: Array<CharSequence>

    override fun initializeOptionStrings() {
        styles = arrayOf(getString(R.string.TGStyleAndroid), getString(R.string.TGStyleIphone))
        titles = arrayOf(
            getString(R.string.exteraAppName),
            getString(R.string.Username),
            getString(R.string.ActionBarTitleName),
            getString(R.string.FilterChats),
            getString(R.string.TeslaGramCustomTitle),
        )
    }

    override fun getTitle(): String = getString(R.string.TGVisual)

    private val titleValue: CharSequence
        get() = if (titleText == 4 && tgCustomTitle.isNotEmpty()) tgCustomTitle else titles[titleText.coerceIn(0, titles.size - 1)]

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(UItem.asHeader(getString(R.string.TGVisual)))
        if (IPHONE_STYLE_READY) {
            items.add(uButton(Item.INTERFACE_STYLE, getString(R.string.TGInterfaceStyle), value = styles[tgInterfaceStyle.coerceIn(0, 1)], searchable = false))
        }
        items.add(uButton(Item.CHAT_LIST_TITLE, getString(R.string.TGChatListTitle), value = titleValue, showDivider = false, searchable = false))
        items.add(UItem.asShadow(if (IPHONE_STYLE_READY) getString(R.string.TGInterfaceStyleInfo) else null))
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        when (Item.entries.getOrNull(item.id - 1)) {
            Item.INTERFACE_STYLE -> showListDialog(item, styles, getString(R.string.TGInterfaceStyle), tgInterfaceStyle) { i ->
                tgInterfaceStyle = i
            }
            Item.CHAT_LIST_TITLE -> showListDialog(item, titles, null, getString(R.string.TGChatListTitle), titleText, { i ->
                if (i == 4) {
                    TeslaUi.showCustomTitleDialog(this) {
                        titleText = 4
                        onTitleChanged()
                    }
                } else {
                    titleText = i
                    onTitleChanged()
                }
            }, skipIfValueNotUpdated = false)
            else -> {}
        }
    }

    private fun onTitleChanged() {
        notificationCenter.postNotificationName(NotificationCenter.currentUserPremiumStatusChanged)
        listView.adapter?.update(true)
    }
}
