/*
 TeslaGram — a fork of exteraGram (https://github.com/exteraSquad/exteraGram).
 Licensed under the GNU GPL v. 3 or later.
*/

package com.teslagram.messenger.preferences

import android.view.View
import com.exteragram.messenger.preferences.BasePreferencesActivity
import com.exteragram.messenger.preferences.SwitchGroup
import com.teslagram.messenger.ghost.TeslaGhost
import com.teslagram.messenger.tgGhostAutoOffline
import com.teslagram.messenger.tgGhostNoOnline
import com.teslagram.messenger.tgGhostNoReadMessages
import com.teslagram.messenger.tgGhostNoReadStories
import com.teslagram.messenger.tgGhostNoTyping
import com.teslagram.messenger.tgGhostReadOnActions
import com.teslagram.messenger.tgGhostScheduledSend
import com.teslagram.messenger.tgGhostSilentMode
import com.teslagram.messenger.tgGhostStatusInHeader
import com.teslagram.messenger.tgGhostStoryPrompt
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.NotificationCenter
import org.telegram.messenger.R
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList

class GhostPreferencesActivity : BasePreferencesActivity() {

    enum class Item {
        GHOST_GROUP,
        NO_READ_MESSAGES,
        NO_READ_STORIES,
        NO_ONLINE,
        NO_TYPING,
        AUTO_OFFLINE,
        READ_ON_ACTIONS,
        SCHEDULED_SEND,
        SILENT_MODE,
        STORY_PROMPT,
        HEADER_STATUS;

        val id: Int = ordinal + 1
    }

    private lateinit var silentModes: Array<CharSequence>

    private val ghostGroup =
        SwitchGroup(this, Item.GHOST_GROUP, R.string.TGGhostMode, searchable = false).apply {
            onChanged { TeslaGhost.onGhostChanged() }
            add(Item.NO_READ_MESSAGES, R.string.TGGhostNoReadMessages, ::tgGhostNoReadMessages)
            add(Item.NO_READ_STORIES, R.string.TGGhostNoReadStories, ::tgGhostNoReadStories)
            add(Item.NO_ONLINE, R.string.TGGhostNoOnline, ::tgGhostNoOnline)
            add(Item.NO_TYPING, R.string.TGGhostNoTyping, ::tgGhostNoTyping)
            add(Item.AUTO_OFFLINE, R.string.TGGhostAutoOffline, ::tgGhostAutoOffline)
        }

    override fun initializeOptionStrings() {
        silentModes = arrayOf(
            getString(R.string.TGGhostSilentNever),
            getString(R.string.TGGhostSilentGhost),
            getString(R.string.TGGhostSilentAlways),
        )
    }

    override fun getTitle(): String = getString(R.string.TGGhostMode)

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(UItem.asHeader(getString(R.string.TGGhostMode)))
        ghostGroup.fill(items)
        items.add(uCheck(Item.READ_ON_ACTIONS, getString(R.string.TGGhostReadOnActions), tgGhostReadOnActions, searchable = false))
        items.add(UItem.asShadow(getString(R.string.TGGhostReadOnActionsInfo)))

        items.add(uCheck(Item.SCHEDULED_SEND, getString(R.string.TGGhostScheduledSend), tgGhostScheduledSend, searchable = false))
        items.add(UItem.asShadow(getString(R.string.TGGhostScheduledSendInfo)))

        items.add(uButton(Item.SILENT_MODE, getString(R.string.TGGhostSilent), value = silentModes[tgGhostSilentMode.coerceIn(0, 2)], searchable = false))
        items.add(UItem.asShadow(getString(R.string.TGGhostSilentInfo)))

        items.add(uCheck(Item.STORY_PROMPT, getString(R.string.TGGhostStoryPrompt), tgGhostStoryPrompt, searchable = false))
        items.add(UItem.asShadow(getString(R.string.TGGhostStoryPromptInfo)))

        items.add(uCheck(Item.HEADER_STATUS, getString(R.string.TGGhostHeaderStatus), tgGhostStatusInHeader, searchable = false))
        items.add(UItem.asShadow(getString(R.string.TGGhostHeaderStatusInfo)))
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        when (Item.entries.getOrNull(item.id - 1)) {
            Item.GHOST_GROUP, Item.NO_READ_MESSAGES, Item.NO_READ_STORIES, Item.NO_ONLINE,
            Item.NO_TYPING, Item.AUTO_OFFLINE -> ghostGroup.onClick(item)
            Item.READ_ON_ACTIONS -> toggleBooleanSettingAndRefresh(item) { tgGhostReadOnActions = it }
            Item.SCHEDULED_SEND -> toggleBooleanSettingAndRefresh(item) { tgGhostScheduledSend = it }
            Item.SILENT_MODE -> showListDialog(item, silentModes, getString(R.string.TGGhostSilent), tgGhostSilentMode) { i ->
                tgGhostSilentMode = i
            }
            Item.STORY_PROMPT -> toggleBooleanSettingAndRefresh(item) { tgGhostStoryPrompt = it }
            Item.HEADER_STATUS -> {
                toggleBooleanSettingAndRefresh(item) { tgGhostStatusInHeader = it }
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.teslaGhostChanged)
            }
            else -> {}
        }
    }
}
