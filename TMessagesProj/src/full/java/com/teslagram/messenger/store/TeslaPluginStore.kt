/*
 TeslaGram — a fork of exteraGram (https://github.com/exteraSquad/exteraGram).
 Licensed under the GNU GPL v. 3 or later.
*/

package com.teslagram.messenger.store

import com.exteragram.messenger.pluginsEngine
import com.exteragram.messenger.plugins.catalog.ui.PluginRepositoriesActivity
import com.exteragram.messenger.plugins.ui.PluginsActivity
import org.telegram.messenger.LocaleController
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.BaseFragment
import org.telegram.ui.Components.BulletinFactory

/** Opens exteraGram's plugin catalog (repositories of plugins) — our "plugin store". */
object TeslaPluginStore {
    @JvmStatic
    fun open(fragment: BaseFragment) {
        if (!pluginsEngine) {
            // plugins are off: open the plugins screen, where they can be turned on
            fragment.presentFragment(PluginsActivity())
            BulletinFactory.of(fragment).createSimpleBulletin(R.raw.info, LocaleController.getString(R.string.TGPluginStoreEnableFirst)).show()
            return
        }
        fragment.presentFragment(PluginRepositoriesActivity())
    }
}
