/*
 TeslaGram — a fork of exteraGram (https://github.com/exteraSquad/exteraGram).
 Licensed under the GNU GPL v. 3 or later.
*/

package com.teslagram.messenger;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;

import java.util.Map;

/**
 * Per-chat exceptions from the chat's "TeslaGram" menu:
 * save deleted messages, read messages ("нечиталка"), send typing ("неписалка").
 */
public final class TeslaExceptions {

    public static final int DEFAULT = 0;
    /** Save: never keep. Read: never read. Typing: never send. */
    public static final int NEVER = 1;
    /** Save: always keep. Read: always read. Typing: always send. */
    public static final int ALWAYS = 2;

    public static final String SAVE = "save";
    public static final String READ = "read";
    public static final String TYPING = "typing";

    private static SharedPreferences prefs;

    private TeslaExceptions() {
    }

    private static SharedPreferences prefs() {
        if (prefs == null) {
            prefs = ApplicationLoader.applicationContext.getSharedPreferences("teslagram_exceptions", Context.MODE_PRIVATE);
        }
        return prefs;
    }

    private static String key(int account, String type, long dialogId) {
        return "a" + account + "_" + type + "_" + dialogId;
    }

    public static int get(int account, String type, long dialogId) {
        if (dialogId == 0) return DEFAULT;
        return prefs().getInt(key(account, type, dialogId), DEFAULT);
    }

    public static void set(int account, String type, long dialogId, int mode) {
        SharedPreferences.Editor editor = prefs().edit();
        if (mode == DEFAULT) {
            editor.remove(key(account, type, dialogId));
        } else {
            editor.putInt(key(account, type, dialogId), mode);
        }
        editor.apply();
    }

    /** True if some chat of this account always keeps deleted messages. */
    public static boolean hasAlways(int account, String type) {
        String prefix = "a" + account + "_" + type + "_";
        for (Map.Entry<String, ?> e : prefs().getAll().entrySet()) {
            if (e.getKey().startsWith(prefix) && Integer.valueOf(ALWAYS).equals(e.getValue())) {
                return true;
            }
        }
        return false;
    }

    /** Should deleted messages of this chat be kept? */
    public static boolean shouldSave(int account, long dialogId) {
        int mode = get(account, SAVE, dialogId);
        if (mode == NEVER) return false;
        if (mode == ALWAYS) return true;
        return TeslaConfig.getTgSpySaveDeleted();
    }
}
