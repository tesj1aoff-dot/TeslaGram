/*
 TeslaGram — a fork of exteraGram (https://github.com/exteraSquad/exteraGram).
 Licensed under the GNU GPL v. 3 or later.
*/

package com.teslagram.messenger.store

import com.exteragram.messenger.editor
import com.exteragram.messenger.plugins.PluginsController
import com.exteragram.messenger.pluginsEngine
import org.telegram.messenger.AndroidUtilities
import com.exteragram.messenger.plugins.catalog.ui.PluginRepositoriesActivity
import org.telegram.ui.ActionBar.BaseFragment

/** Opens exteraGram's plugin catalog (repositories of plugins) — our "plugin store". */
object TeslaPluginStore {
    @JvmStatic
    fun open(fragment: BaseFragment) {
        if (!pluginsEngine) {
            // plugins are off: turn them on (the "Plugins" switch in TeslaGram settings turns them off again)
            setEnabled(true) { fragment.presentFragment(PluginRepositoriesActivity()) }
            return
        }
        fragment.presentFragment(PluginRepositoriesActivity())
    }

    @JvmStatic
    fun isAvailable(): Boolean = true

    @JvmStatic
    fun isEnabled(): Boolean = pluginsEngine

    /** Turns the plugins engine on or off, the same way the exteraGram plugins screen does. */
    @JvmStatic
    fun setEnabled(enabled: Boolean, onDone: Runnable?) {
        if (pluginsEngine == enabled) {
            onDone?.run()
            return
        }
        pluginsEngine = enabled
        editor.putBoolean("pluginsEngine", enabled).apply()
        val done = Runnable { AndroidUtilities.runOnUIThread { onDone?.run() } }
        if (enabled) PluginsController.getInstance().init(done) else PluginsController.getInstance().shutdown(done)
    }
}
