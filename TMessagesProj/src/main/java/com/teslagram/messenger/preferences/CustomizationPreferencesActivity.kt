/*
 TeslaGram — a fork of exteraGram (https://github.com/exteraSquad/exteraGram).
 Licensed under the GNU GPL v. 3 or later.
*/

package com.teslagram.messenger.preferences

import android.view.View
import com.exteragram.messenger.preferences.BasePreferencesActivity
import com.teslagram.messenger.stories.TeslaStories
import com.teslagram.messenger.tgDisableAds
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
        HIDE_STORIES,
        STORIES_ALWAYS_SHOW,
        STORIES_NEVER_SHOW,
        HIDE_GROUP_STORIES,
        DISABLE_ADS;

        val id: Int = ordinal + 1
    }

    override fun getTitle(): String = getString(R.string.TGCustomization)

    private fun countValue(set: Set<String>): CharSequence =
        if (set.isEmpty()) getString(R.string.TGNobody) else set.size.toString()

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(UItem.asHeader(getString(R.string.TGStories)))
        items.add(uCheck(Item.HIDE_STORIES, getString(R.string.TGHideStories), tgHideStories, searchable = false))
        if (tgHideStories) {
            items.add(uButton(Item.STORIES_ALWAYS_SHOW, getString(R.string.TGStoriesAlwaysShow), value = countValue(tgStoriesAlwaysShow), searchable = false))
        } else {
            items.add(uButton(Item.STORIES_NEVER_SHOW, getString(R.string.TGStoriesNeverShow), value = countValue(tgStoriesNeverShow), searchable = false))
            items.add(uCheck(Item.HIDE_GROUP_STORIES, getString(R.string.TGHideGroupStories), tgHideGroupStories, searchable = false))
        }
        items.add(UItem.asShadow(getString(R.string.TGStoriesInfo)))

        items.add(UItem.asHeader(getString(R.string.TGUsefulFeatures)))
        items.add(uCheck(Item.DISABLE_ADS, getString(R.string.TGDisableAds), tgDisableAds, searchable = false))
        items.add(UItem.asShadow(getString(R.string.TGDisableAdsInfo) + "\n" + getString(R.string.TGAccountsInfo)))
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        when (Item.entries.getOrNull(item.id - 1)) {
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
