/*
 TeslaGram — a fork of exteraGram (https://github.com/exteraSquad/exteraGram).
 Licensed under the GNU GPL v. 3 or later.
*/

package com.teslagram.messenger.preferences

import android.view.View
import com.exteragram.messenger.preferences.BasePreferencesActivity
import com.teslagram.messenger.archive.TeslaArchive
import com.teslagram.messenger.stories.TeslaStories
import com.teslagram.messenger.tgArchiveHidden
import com.teslagram.messenger.tgArchivePasscodeEnabled
import com.teslagram.messenger.tgArchiveSecretLongPress
import com.teslagram.messenger.tgArchiveSecretTaps
import com.teslagram.messenger.tgArchiveSecretWord
import com.teslagram.messenger.tgArchiveUseBiometrics
import com.teslagram.messenger.ui.TeslaUi
import com.teslagram.messenger.tgDeletedMarkColor
import com.teslagram.messenger.tgDeletedMarkIcon
import com.teslagram.messenger.tgDeletedSemiTransparent
import com.teslagram.messenger.tgBackgroundWork
import com.teslagram.messenger.tgDisableAds
import com.teslagram.messenger.tgLocalPremium
import com.teslagram.messenger.background.TeslaKeepAlive
import com.teslagram.messenger.ui.DeletedMark
import com.teslagram.messenger.tgHideGroupStories
import com.teslagram.messenger.tgHideStories
import com.teslagram.messenger.tgStoriesAlwaysShow
import com.teslagram.messenger.tgStoriesNeverShow
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.NotificationCenter
import org.telegram.messenger.R
import org.telegram.messenger.UserConfig
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import org.telegram.ui.UsersSelectActivity
import java.util.ArrayList

class CustomizationPreferencesActivity : BasePreferencesActivity() {

    enum class Item {
        DELETED_SEMI_TRANSPARENT,
        DELETED_MARK_ICON,
        DELETED_MARK_COLOR,
        HIDE_STORIES,
        STORIES_ALWAYS_SHOW,
        STORIES_NEVER_SHOW,
        HIDE_GROUP_STORIES,
        ARCHIVE_PASSCODE,
        ARCHIVE_BIOMETRICS,
        ARCHIVE_CHANGE_PIN,
        ARCHIVE_HIDDEN,
        ARCHIVE_SECRET_LONG_PRESS,
        ARCHIVE_SECRET_TAPS,
        ARCHIVE_SECRET_WORD,
        BACKGROUND_WORK,
        LOCAL_PREMIUM,
        DISABLE_ADS;

        val id: Int = ordinal + 1
    }

    override fun getTitle(): String = getString(R.string.TGCustomization)

    private fun countValue(set: Set<String>): CharSequence =
        if (set.isEmpty()) getString(R.string.TGNobody) else set.size.toString()

    private lateinit var markIcons: Array<CharSequence>
    private lateinit var markColors: Array<CharSequence>

    override fun initializeOptionStrings() {
        markIcons = arrayOf(
            getString(R.string.TGMarkTrash),
            getString(R.string.TGMarkTrashOutline),
            getString(R.string.TGMarkGhost),
            getString(R.string.TGMarkBlock),
        )
        markColors = arrayOf(
            getString(R.string.TGColorGray), getString(R.string.TGColorRed), getString(R.string.TGColorDarkRed),
            getString(R.string.TGColorPink), getString(R.string.TGColorPurple), getString(R.string.TGColorViolet),
            getString(R.string.TGColorIndigo), getString(R.string.TGColorBlue),
        )
    }

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(UItem.asHeader(getString(R.string.TGDeletedMessages)))
        items.add(uCheck(Item.DELETED_SEMI_TRANSPARENT, getString(R.string.TGDeletedSemiTransparent), tgDeletedSemiTransparent, searchable = false))
        items.add(uButton(Item.DELETED_MARK_ICON, getString(R.string.TGDeletedMark), value = markIcons[tgDeletedMarkIcon.coerceIn(0, markIcons.size - 1)], searchable = false))
        items.add(uButton(Item.DELETED_MARK_COLOR, getString(R.string.TGDeletedMarkColor), value = markColors[tgDeletedMarkColor.coerceIn(0, markColors.size - 1)], showDivider = false, searchable = false))
        items.add(UItem.asShadow(getString(R.string.TGDeletedMarkInfo)))

        items.add(UItem.asHeader(getString(R.string.TGStories)))
        items.add(uCheck(Item.HIDE_STORIES, getString(R.string.TGHideStories), tgHideStories, searchable = false))
        if (tgHideStories) {
            items.add(uButton(Item.STORIES_ALWAYS_SHOW, getString(R.string.TGStoriesAlwaysShow), value = countValue(tgStoriesAlwaysShow), searchable = false))
        } else {
            items.add(uButton(Item.STORIES_NEVER_SHOW, getString(R.string.TGStoriesNeverShow), value = countValue(tgStoriesNeverShow), searchable = false))
            items.add(uCheck(Item.HIDE_GROUP_STORIES, getString(R.string.TGHideGroupStories), tgHideGroupStories, searchable = false))
        }
        items.add(UItem.asShadow(getString(R.string.TGStoriesInfo)))

        items.add(UItem.asHeader(getString(R.string.TGArchive)))
        items.add(uCheck(Item.ARCHIVE_PASSCODE, getString(R.string.TGArchivePasscode), tgArchivePasscodeEnabled, searchable = false))
        if (tgArchivePasscodeEnabled) {
            if (TeslaArchive.canUseBiometrics()) {
                items.add(uCheck(Item.ARCHIVE_BIOMETRICS, getString(R.string.TGArchiveBiometrics), tgArchiveUseBiometrics, searchable = false))
            }
            items.add(uButton(Item.ARCHIVE_CHANGE_PIN, getString(R.string.TGArchiveChangePin), searchable = false))
        }
        items.add(uCheck(Item.ARCHIVE_HIDDEN, getString(R.string.TGArchiveHidden), tgArchiveHidden, searchable = false))
        if (tgArchiveHidden) {
            items.add(uCheck(Item.ARCHIVE_SECRET_LONG_PRESS, getString(R.string.TGArchiveSecretLongPress), tgArchiveSecretLongPress, searchable = false))
            items.add(uCheck(Item.ARCHIVE_SECRET_TAPS, getString(R.string.TGArchiveSecretTaps), tgArchiveSecretTaps, searchable = false))
            items.add(uButton(Item.ARCHIVE_SECRET_WORD, getString(R.string.TGArchiveSecretWord),
                value = if (tgArchiveSecretWord.isEmpty()) getString(R.string.TGArchiveSecretWordNone) else tgArchiveSecretWord,
                showDivider = false, searchable = false))
        }
        items.add(UItem.asShadow(getString(R.string.TGArchiveInfo)))

        items.add(UItem.asHeader(getString(R.string.TGUsefulFeatures)))
        items.add(uCheck(Item.BACKGROUND_WORK, getString(R.string.TGBackgroundWork), tgBackgroundWork, searchable = false))
        items.add(uCheck(Item.LOCAL_PREMIUM, getString(R.string.TGLocalPremium), tgLocalPremium, searchable = false))
        items.add(uCheck(Item.DISABLE_ADS, getString(R.string.TGDisableAds), tgDisableAds, searchable = false))
        items.add(UItem.asShadow(getString(R.string.TGBackgroundWorkInfo) + "\n\n" + getString(R.string.TGLocalPremiumInfo) + "\n\n" + getString(R.string.TGDisableAdsInfo) + "\n" + getString(R.string.TGAccountsInfo)))
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        when (Item.entries.getOrNull(item.id - 1)) {
            Item.DELETED_SEMI_TRANSPARENT -> toggleBooleanSettingAndRefresh(item) { tgDeletedSemiTransparent = it }
            Item.DELETED_MARK_ICON -> showListDialog(item, markIcons, DeletedMark.ICONS, getString(R.string.TGDeletedMark), tgDeletedMarkIcon, { i ->
                tgDeletedMarkIcon = i
            })
            Item.DELETED_MARK_COLOR -> showListDialog(item, markColors, getString(R.string.TGDeletedMarkColor), tgDeletedMarkColor) { i ->
                tgDeletedMarkColor = i
            }
            Item.HIDE_STORIES -> {
                toggleBooleanSettingAndRefresh(item) { tgHideStories = it }
                onStoriesFilterChanged()
            }
            Item.HIDE_GROUP_STORIES -> {
                toggleBooleanSettingAndRefresh(item) { tgHideGroupStories = it }
                onStoriesFilterChanged()
            }
            Item.STORIES_ALWAYS_SHOW -> pickChats(true)
            Item.STORIES_NEVER_SHOW -> pickChats(false)
            Item.ARCHIVE_PASSCODE -> {
                if (tgArchivePasscodeEnabled) {
                    TeslaArchive.requestUnlock(this) {
                        tgArchivePasscodeEnabled = false
                        TeslaArchive.setPin("")
                        listView.adapter?.update(true)
                    }
                } else {
                    TeslaArchive.setupPin(this) { ok ->
                        if (ok) {
                            tgArchivePasscodeEnabled = true
                            listView.adapter?.update(true)
                        }
                    }
                }
            }
            Item.ARCHIVE_BIOMETRICS -> toggleBooleanSettingAndRefresh(item) { tgArchiveUseBiometrics = it }
            Item.ARCHIVE_CHANGE_PIN -> TeslaArchive.requestUnlock(this) {
                TeslaArchive.setupPin(this) { }
            }
            Item.ARCHIVE_HIDDEN -> {
                toggleBooleanSettingAndRefresh(item) { tgArchiveHidden = it }
                for (a in 0 until UserConfig.MAX_ACCOUNT_COUNT) {
                    if (UserConfig.getInstance(a).isClientActivated) {
                        org.telegram.messenger.MessagesController.getInstance(a).checkArchiveFolder()
                    }
                }
            }
            Item.ARCHIVE_SECRET_LONG_PRESS -> toggleBooleanSettingAndRefresh(item) { tgArchiveSecretLongPress = it }
            Item.ARCHIVE_SECRET_TAPS -> toggleBooleanSettingAndRefresh(item) { tgArchiveSecretTaps = it }
            Item.ARCHIVE_SECRET_WORD -> TeslaUi.showTextInputDialog(this, getString(R.string.TGArchiveSecretWord),
                getString(R.string.TGArchiveSecretWordHint), tgArchiveSecretWord,
                android.text.InputType.TYPE_CLASS_TEXT, 32) { word ->
                tgArchiveSecretWord = word
                listView.adapter?.update(true)
            }
            Item.BACKGROUND_WORK -> {
                toggleBooleanSettingAndRefresh(item) { tgBackgroundWork = it }
                TeslaKeepAlive.apply()
            }
            Item.LOCAL_PREMIUM -> {
                toggleBooleanSettingAndRefresh(item) { tgLocalPremium = it }
                for (a in 0 until UserConfig.MAX_ACCOUNT_COUNT) {
                    if (UserConfig.getInstance(a).isClientActivated) {
                        NotificationCenter.getInstance(a).postNotificationName(NotificationCenter.currentUserPremiumStatusChanged)
                    }
                }
            }
            Item.DISABLE_ADS -> toggleBooleanSettingAndRefresh(item) { tgDisableAds = it }
            else -> {}
        }
    }

    private fun pickChats(alwaysShow: Boolean) {
        val current = if (alwaysShow) tgStoriesAlwaysShow else tgStoriesNeverShow
        val activity = UsersSelectActivity(alwaysShow, TeslaStories.toIds(current), 0)
        activity.noChatTypes = true
        activity.setDelegate { ids, _ ->
            val set = TeslaStories.fromIds(ids)
            if (alwaysShow) tgStoriesAlwaysShow = set else tgStoriesNeverShow = set
            onStoriesFilterChanged()
            listView.adapter?.update(true)
        }
        presentFragment(activity)
    }

    private fun onStoriesFilterChanged() {
        for (a in 0 until UserConfig.MAX_ACCOUNT_COUNT) {
            if (UserConfig.getInstance(a).isClientActivated) {
                NotificationCenter.getInstance(a).postNotificationName(NotificationCenter.storiesUpdated)
            }
        }
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.teslaStoriesFilterChanged)
        listView.adapter?.update(true)
    }
}
