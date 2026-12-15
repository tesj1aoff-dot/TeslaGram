/*
 TeslaGram — a fork of exteraGram (https://github.com/exteraSquad/exteraGram).
 Licensed under the GNU GPL v. 3 or later.
*/

package com.teslagram.messenger.preferences

import android.content.Context
import android.view.View
import com.exteragram.messenger.preferences.BasePreferencesActivity
import com.exteragram.messenger.preferences.MainPreferencesActivity
import com.exteragram.messenger.preferences.components.HeaderSettingsCell
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.messenger.browser.Browser
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList

/** "TeslaGram Preferences": the home of TeslaGram's own features. */
class TeslaGramPreferencesActivity : BasePreferencesActivity() {

    enum class Item {
        HEADER_CELL,
        VISUAL,
        GHOST,
        SPY,
        CUSTOMIZATION,
        PLUGINS_ENABLED,
        PLUGIN_STORE,
        THEME_STORE,
        EXTERAGRAM_SETTINGS,
        SOURCE_CODE,
        UPSTREAM_SOURCE;

        val id: Int = ordinal + 1
    }

    private lateinit var headerSettingsCell: HeaderSettingsCell

    override fun getTitle(): String = getString(R.string.TeslaGramPreferences)
    override fun needHideTitle(): Boolean = true

    override fun createView(context: Context): View {
        headerSettingsCell = HeaderSettingsCell(
            context,
            getString(R.string.exteraAppName),
            R.drawable.ic_teslagram_icon,
            R.color.ic_teslagram_background,
            // Attribution required by exteraGram's ADDITIONAL_TERMS.md, section 1
            getString(R.string.TeslaGramBasedOn),
            UPSTREAM_URL,
        )
        fragmentView = super.createView(context)
        if (parentLayout?.isRightLayout == true) actionBar.setBackButtonImage(R.drawable.ic_ab_close)
        return fragmentView
    }

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(UItem.asCustomShadow(headerSettingsCell, 222).setId(Item.HEADER_CELL.id))

        items.add(UItem.asHeader(getString(R.string.TGCategories)))
        items.add(uButton(Item.VISUAL, getString(R.string.TGVisual), R.drawable.msg_customize, searchable = false))
        items.add(uButton(Item.GHOST, getString(R.string.TGGhostMode), R.drawable.ic_tg_ghost, searchable = false))
        items.add(uButton(Item.SPY, getString(R.string.TGSpy), R.drawable.ic_tg_spy, searchable = false))
        items.add(uButton(Item.CUSTOMIZATION, getString(R.string.TGCustomization), R.drawable.msg_palette, showDivider = false, searchable = false))
        items.add(UItem.asShadow())

        items.add(UItem.asHeader(getString(R.string.TGStores)))
        if (com.teslagram.messenger.store.TeslaPluginStore.isAvailable()) {
            items.add(uCheck(Item.PLUGINS_ENABLED, getString(R.string.TGPluginsEnabled), com.teslagram.messenger.store.TeslaPluginStore.isEnabled(), searchable = false))
        }
        items.add(uButton(Item.PLUGIN_STORE, getString(R.string.TGPluginStore), R.drawable.msg_plugins, searchable = false))
        items.add(uButton(Item.THEME_STORE, getString(R.string.TGThemeStore), R.drawable.msg_theme, showDivider = false, searchable = false))
        items.add(UItem.asShadow())

        items.add(uButton(Item.EXTERAGRAM_SETTINGS, getString(R.string.Preferences), R.drawable.msg_settings, showDivider = false, searchable = false))
        items.add(UItem.asShadow())

        items.add(UItem.asHeader(getString(R.string.Links)))
        items.add(uButton(Item.SOURCE_CODE, getString(R.string.TGSourceCode), R.drawable.msg_link, "GitHub", searchable = false))
        items.add(uButton(Item.UPSTREAM_SOURCE, getString(R.string.TGBasedOnShort), R.drawable.msg_info, "exteraGram", showDivider = false, searchable = false))
        items.add(UItem.asShadow())
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        when (Item.entries.getOrNull(item.id - 1)) {
            Item.VISUAL -> presentFragment(VisualPreferencesActivity())
            Item.GHOST -> presentFragment(GhostPreferencesActivity())
            Item.SPY -> presentFragment(SpyPreferencesActivity())
            Item.CUSTOMIZATION -> presentFragment(CustomizationPreferencesActivity())
            Item.PLUGINS_ENABLED -> toggleBooleanSettingAndRefresh(item) { com.teslagram.messenger.store.TeslaPluginStore.setEnabled(it, null) }
            Item.PLUGIN_STORE -> com.teslagram.messenger.store.TeslaPluginStore.open(this)
            Item.THEME_STORE -> presentFragment(com.teslagram.messenger.store.TeslaThemeStoreActivity())
            Item.EXTERAGRAM_SETTINGS -> presentFragment(MainPreferencesActivity())
            Item.SOURCE_CODE -> Browser.openUrl(parentActivity, SOURCE_URL)
            Item.UPSTREAM_SOURCE -> Browser.openUrl(parentActivity, UPSTREAM_URL)
            else -> {}
        }
    }

    companion object {
        const val SOURCE_URL = "https://github.com/tesj1aoff-dot/TeslaGram"
        const val UPSTREAM_URL = "https://github.com/exteraSquad/exteraGram"
    }
}
