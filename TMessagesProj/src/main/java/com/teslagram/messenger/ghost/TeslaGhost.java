/*
 TeslaGram — a fork of exteraGram (https://github.com/exteraSquad/exteraGram).
 Licensed under the GNU GPL v. 3 or later.
*/

package com.teslagram.messenger.ghost;

import com.teslagram.messenger.TeslaExceptions;

import android.os.SystemClock;

import com.teslagram.messenger.TeslaConfig;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_account;
import org.telegram.tgnet.tl.TL_stories;

import java.util.concurrent.ConcurrentHashMap;

/**
 * Ghost mode: everything here works by not telling the server what the user did
 * (read, online, typing), so it only changes what other people see.
 */
public final class TeslaGhost {

    public static final String ERROR_TEXT = "TESLAGRAM_GHOST";

    /** Bits of the ghost mask, also used for TeslaConfig.tgGhostLastMask. */
    public static final int NO_READ_MESSAGES = 1;
    public static final int NO_READ_STORIES = 2;
    public static final int NO_ONLINE = 4;
    public static final int NO_TYPING = 8;
    public static final int AUTO_OFFLINE = 16;

    /** dialogId -> elapsedRealtime until which reading that dialog is allowed ("read on actions"). */
    private static final ConcurrentHashMap<Long, Long> allowedReads = new ConcurrentHashMap<>();

    private TeslaGhost() {
    }

    // ---------------------------------------------------------------- state

    public static int getMask() {
        int mask = 0;
        if (TeslaConfig.getTgGhostNoReadMessages()) mask |= NO_READ_MESSAGES;
        if (TeslaConfig.getTgGhostNoReadStories()) mask |= NO_READ_STORIES;
        if (TeslaConfig.getTgGhostNoOnline()) mask |= NO_ONLINE;
        if (TeslaConfig.getTgGhostNoTyping()) mask |= NO_TYPING;
        if (TeslaConfig.getTgGhostAutoOffline()) mask |= AUTO_OFFLINE;
        return mask;
    }

    public static void setMask(int mask) {
        TeslaConfig.setTgGhostNoReadMessages((mask & NO_READ_MESSAGES) != 0);
        TeslaConfig.setTgGhostNoReadStories((mask & NO_READ_STORIES) != 0);
        TeslaConfig.setTgGhostNoOnline((mask & NO_ONLINE) != 0);
        TeslaConfig.setTgGhostNoTyping((mask & NO_TYPING) != 0);
        TeslaConfig.setTgGhostAutoOffline((mask & AUTO_OFFLINE) != 0);
        onGhostChanged();
    }

    /** Ghost mode counts as "on" when at least one of its options is on. */
    public static boolean isActive() {
        return getMask() != 0;
    }

    /** Header button: turn everything off (remembering the set), or bring it back. */
    public static void toggle() {
        int mask = getMask();
        if (mask != 0) {
            TeslaConfig.setTgGhostLastMask(mask);
            setMask(0);
        } else {
            int last = TeslaConfig.getTgGhostLastMask();
            setMask(last != 0 ? last : (NO_READ_MESSAGES | NO_READ_STORIES | NO_ONLINE | NO_TYPING | AUTO_OFFLINE));
        }
    }

    public static void onGhostChanged() {
        AndroidUtilities.runOnUIThread(() -> {
            NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.teslaGhostChanged);
            if (TeslaConfig.getTgGhostNoOnline()) {
                for (int a = 0; a < org.telegram.messenger.UserConfig.MAX_ACCOUNT_COUNT; a++) {
                    if (org.telegram.messenger.UserConfig.getInstance(a).isClientActivated()) {
                        sendOffline(a);
                    }
                }
            }
        });
    }

    // ------------------------------------------------------- interception

    /**
     * Called by ConnectionsManager for every outgoing request.
     *
     * @return the request to send (possibly modified), or null to drop it.
     */
    public static TLObject interceptRequest(int account, TLObject request) {
        try {
            if (request instanceof TLRPC.TL_messages_readHistory) {
                TLRPC.TL_messages_readHistory r = (TLRPC.TL_messages_readHistory) request;
                return blockRead(account, dialogIdOf(r.peer)) ? null : request;
            } else if (request instanceof TLRPC.TL_channels_readHistory) {
                TLRPC.TL_channels_readHistory r = (TLRPC.TL_channels_readHistory) request;
                return blockRead(account, r.channel != null ? -r.channel.channel_id : 0) ? null : request;
            } else if (request instanceof TLRPC.TL_messages_readMessageContents
                    || request instanceof TLRPC.TL_channels_readMessageContents
                    || request instanceof TLRPC.TL_messages_readDiscussion
                    || request instanceof TLRPC.TL_messages_readMentions
                    || request instanceof TLRPC.TL_messages_readReactions
                    || request instanceof TLRPC.TL_messages_readEncryptedHistory) {
                return TeslaConfig.getTgGhostNoReadMessages() ? null : request;
            } else if (request instanceof TLRPC.TL_messages_getMessagesViews) {
                if (TeslaConfig.getTgGhostNoReadMessages()) {
                    ((TLRPC.TL_messages_getMessagesViews) request).increment = false;
                }
                return request;
            } else if (request instanceof TL_stories.TL_stories_readStories
                    || request instanceof TL_stories.TL_stories_incrementStoryViews) {
                return TeslaConfig.getTgGhostNoReadStories() ? null : request;
            } else if (request instanceof TLRPC.TL_messages_setTyping) {
                // per-chat "неписалка" exception wins over the global switch
                int mode = TeslaExceptions.get(account, TeslaExceptions.TYPING, dialogIdOf(((TLRPC.TL_messages_setTyping) request).peer));
                if (mode == TeslaExceptions.NEVER) return null;
                if (mode == TeslaExceptions.ALWAYS) return request;
                return TeslaConfig.getTgGhostNoTyping() ? null : request;
            } else if (request instanceof TLRPC.TL_messages_setEncryptedTyping) {
                return TeslaConfig.getTgGhostNoTyping() ? null : request;
            } else if (request instanceof TL_account.updateStatus) {
                if (TeslaConfig.getTgGhostNoOnline()) {
                    ((TL_account.updateStatus) request).offline = true;
                }
                return request;
            } else if (isSendRequest(request)) {
                if (TeslaConfig.getTgGhostAutoOffline() || TeslaConfig.getTgGhostNoOnline()) {
                    AndroidUtilities.runOnUIThread(() -> sendOffline(account), 1500);
                }
                return request;
            }
        } catch (Throwable e) {
            FileLog.e(e);
        }
        return request;
    }

    public static TLRPC.TL_error makeError() {
        TLRPC.TL_error error = new TLRPC.TL_error();
        error.code = 400;
        error.text = ERROR_TEXT;
        return error;
    }

    private static boolean isSendRequest(TLObject request) {
        return request instanceof TLRPC.TL_messages_sendMessage
                || request instanceof TLRPC.TL_messages_sendMedia
                || request instanceof TLRPC.TL_messages_sendMultiMedia
                || request instanceof TLRPC.TL_messages_forwardMessages
                || request instanceof TLRPC.TL_messages_sendInlineBotResult
                || request instanceof TLRPC.TL_messages_sendReaction;
    }

    private static boolean blockRead(int account, long dialogId) {
        // per-chat "нечиталка" exception wins over the global switch
        int mode = TeslaExceptions.get(account, TeslaExceptions.READ, dialogId);
        if (mode == TeslaExceptions.NEVER) return true;
        if (mode == TeslaExceptions.ALWAYS) return false;
        if (!TeslaConfig.getTgGhostNoReadMessages()) {
            return false;
        }
        Long until = allowedReads.get(dialogId);
        return until == null || until < SystemClock.elapsedRealtime();
    }

    private static long dialogIdOf(TLRPC.InputPeer peer) {
        if (peer == null) return 0;
        if (peer.user_id != 0) return peer.user_id;
        if (peer.chat_id != 0) return -peer.chat_id;
        if (peer.channel_id != 0) return -peer.channel_id;
        return 0;
    }

    private static void sendOffline(int account) {
        TL_account.updateStatus req = new TL_account.updateStatus();
        req.offline = true;
        ConnectionsManager.getInstance(account).sendRequest(req, (response, error) -> {
        });
    }

    // ------------------------------------------------------ sending hooks

    /** Applies "send silently" and "delayed send" to a message that is about to be sent. */
    public static void adjustSendParams(SendMessagesHelper.SendMessageParams params) {
        if (params == null) return;
        if (shouldSendSilently()) {
            params.notify = false;
        }
        if (TeslaConfig.getTgGhostScheduledSend() && params.scheduleDate == 0 && canSchedule(params.peer)) {
            params.scheduleDate = scheduledSendDate();
        }
    }

    public static boolean shouldSendSilently() {
        int mode = TeslaConfig.getTgGhostSilentMode();
        return mode == 2 || mode == 1 && isActive();
    }

    public static boolean canSchedule(long dialogId) {
        // secret chats and bots-only flows can't be scheduled
        return !org.telegram.messenger.DialogObject.isEncryptedDialog(dialogId);
    }

    public static int scheduledSendDate() {
        return ConnectionsManager.getInstance(org.telegram.messenger.UserConfig.selectedAccount).getCurrentTime() + 12;
    }

    /** "Read on actions": the user answered or reacted, so the dialog may be read for real. */
    public static void onUserAction(int account, long dialogId) {
        if (!TeslaConfig.getTgGhostNoReadMessages() || !TeslaConfig.getTgGhostReadOnActions() || dialogId == 0) {
            return;
        }
        AndroidUtilities.runOnUIThread(() -> markReadOnServer(account, dialogId));
    }

    private static void markReadOnServer(int account, long dialogId) {
        MessagesController controller = MessagesController.getInstance(account);
        TLRPC.Dialog dialog = controller.dialogs_dict.get(dialogId);
        if (dialog == null || dialog.top_message <= 0) {
            return;
        }
        allowedReads.put(dialogId, SystemClock.elapsedRealtime() + 5000);
        TLObject req;
        if (dialogId < 0 && ChatObject.isChannel(controller.getChat(-dialogId))) {
            TLRPC.TL_channels_readHistory r = new TLRPC.TL_channels_readHistory();
            r.channel = controller.getInputChannel(-dialogId);
            r.max_id = dialog.top_message;
            req = r;
        } else {
            TLRPC.TL_messages_readHistory r = new TLRPC.TL_messages_readHistory();
            r.peer = controller.getInputPeer(dialogId);
            r.max_id = dialog.top_message;
            req = r;
        }
        ConnectionsManager.getInstance(account).sendRequest(req, (response, error) -> {
            if (response instanceof TLRPC.TL_messages_affectedMessages) {
                TLRPC.TL_messages_affectedMessages res = (TLRPC.TL_messages_affectedMessages) response;
                controller.processNewDifferenceParams(-1, res.pts, -1, res.pts_count);
            }
        });
    }
}
