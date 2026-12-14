/*
 TeslaGram — a fork of exteraGram (https://github.com/exteraSquad/exteraGram).
 Licensed under the GNU GPL v. 3 or later.
*/

package com.teslagram.messenger.stories;

import com.teslagram.messenger.TeslaConfig;

import org.telegram.messenger.DialogObject;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.tl.TL_stories;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

/** Local story filter: nothing is sent to the server, stories are just not shown. */
public final class TeslaStories {

    private TeslaStories() {
    }

    public static boolean isFilterActive() {
        return TeslaConfig.getTgHideStories() || TeslaConfig.getTgHideGroupStories() || !TeslaConfig.getTgStoriesNeverShow().isEmpty();
    }

    public static boolean isHidden(int account, long dialogId) {
        if (dialogId == 0 || dialogId == UserConfig.getInstance(account).getClientUserId()) {
            return false;
        }
        String key = Long.toString(dialogId);
        if (TeslaConfig.getTgHideStories()) {
            return !TeslaConfig.getTgStoriesAlwaysShow().contains(key);
        }
        if (dialogId < 0 && TeslaConfig.getTgHideGroupStories()) {
            return !TeslaConfig.getTgStoriesAlwaysShow().contains(key);
        }
        return TeslaConfig.getTgStoriesNeverShow().contains(key);
    }

    public static ArrayList<TL_stories.PeerStories> filter(int account, ArrayList<TL_stories.PeerStories> list) {
        if (list == null || list.isEmpty() || !isFilterActive()) {
            return list;
        }
        ArrayList<TL_stories.PeerStories> result = new ArrayList<>(list.size());
        for (TL_stories.PeerStories stories : list) {
            if (stories == null || !isHidden(account, DialogObject.getPeerDialogId(stories.peer))) {
                result.add(stories);
            }
        }
        return result;
    }

    public static ArrayList<Long> toIds(Set<String> set) {
        ArrayList<Long> ids = new ArrayList<>();
        for (String s : set) {
            try {
                ids.add(Long.parseLong(s));
            } catch (NumberFormatException ignored) {
            }
        }
        return ids;
    }

    public static Set<String> fromIds(ArrayList<Long> ids) {
        Set<String> set = new HashSet<>();
        if (ids != null) {
            for (Long id : ids) set.add(Long.toString(id));
        }
        return set;
    }
}
