/*
 TeslaGram — a fork of exteraGram (https://github.com/exteraSquad/exteraGram).
 Licensed under the GNU GPL v. 3 or later.
*/

package com.teslagram.messenger.stories;

import android.content.Context;

import com.teslagram.messenger.TeslaConfig;
import com.teslagram.messenger.ghost.TeslaGhost;

import org.telegram.messenger.DialogObject;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.tl.TL_stories;
import org.telegram.ui.ActionBar.AlertDialog;

import java.util.ArrayList;

/** "Offer ghost mode for stories": asks before a story of someone else is opened. */
public final class TeslaStoryPrompt {

    private static boolean bypassOnce;

    private TeslaStoryPrompt() {
    }

    public static boolean shouldPrompt(int account, TL_stories.StoryItem storyItem, ArrayList<Long> peerIds, int position, TL_stories.PeerStories userStories) {
        if (bypassOnce) {
            bypassOnce = false;
            return false;
        }
        if (!TeslaConfig.getTgGhostStoryPrompt() || TeslaConfig.getTgGhostNoReadStories()) {
            return false;
        }
        long dialogId = 0;
        if (userStories != null) {
            dialogId = DialogObject.getPeerDialogId(userStories.peer);
        } else if (storyItem != null) {
            dialogId = storyItem.dialogId;
        } else if (peerIds != null && position >= 0 && position < peerIds.size()) {
            dialogId = peerIds.get(position);
        }
        return dialogId != 0 && dialogId != UserConfig.getInstance(account).getClientUserId();
    }

    public static void show(Context context, Runnable open) {
        new AlertDialog.Builder(context)
                .setTitle(LocaleController.getString(R.string.TGGhostStoryAlertTitle))
                .setMessage(LocaleController.getString(R.string.TGGhostStoryAlertText))
                .setPositiveButton(LocaleController.getString(R.string.TGGhostStoryAlertEnable), (d, w) -> {
                    TeslaConfig.setTgGhostNoReadStories(true);
                    TeslaGhost.onGhostChanged();
                    open.run();
                })
                .setNegativeButton(LocaleController.getString(R.string.TGGhostStoryAlertOpen), (d, w) -> {
                    bypassOnce = true;
                    open.run();
                })
                .show();
    }
}
