/*
 TeslaGram — a fork of exteraGram (https://github.com/exteraSquad/exteraGram).
 Licensed under the GNU GPL v. 3 or later.
*/

package com.teslagram.messenger.store

import com.exteragram.messenger.plugins.ui.PluginsActivity
import org.telegram.ui.ActionBar.BaseFragment

/** The lite build has no plugins engine: show the plugins screen, which explains that. */
object TeslaPluginStore {
    @JvmStatic
    fun open(fragment: BaseFragment) {
        fragment.presentFragment(PluginsActivity())
    }

    @JvmStatic
    fun isAvailable(): Boolean = false

    @JvmStatic
    fun isEnabled(): Boolean = false

    @JvmStatic
    fun setEnabled(enabled: Boolean, onDone: Runnable?) {
        onDone?.run()
    }
}
