/*
 TeslaGram — a fork of exteraGram (https://github.com/exteraSquad/exteraGram).
 Licensed under the GNU GPL v. 3 or later.
*/

package com.teslagram.messenger.spy;

import android.database.Cursor;
import android.os.Environment;
import android.text.TextUtils;

import androidx.collection.LongSparseArray;

import com.teslagram.messenger.TeslaConfig;

import org.telegram.SQLite.SQLiteCursor;
import org.telegram.SQLite.SQLiteDatabase;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.DispatchQueue;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.NativeByteBuffer;
import org.telegram.tgnet.TLRPC;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * "Spy": keeps messages deleted by other people, edit history, read dates and last online.
 * Everything is stored locally in {@link TeslaSpyDatabase}; nothing is sent anywhere.
 */
public final class TeslaSpy {

    private static final TeslaSpy[] instances = new TeslaSpy[UserConfig.MAX_ACCOUNT_COUNT];
    private static final DispatchQueue queue = new DispatchQueue("teslaSpyQueue");

    public static TeslaSpy getInstance(int account) {
        TeslaSpy local = instances[account];
        if (local == null) {
            synchronized (TeslaSpy.class) {
                local = instances[account];
                if (local == null) {
                    instances[account] = local = new TeslaSpy(account);
                }
            }
        }
        return local;
    }

    private final int account;
    private TeslaSpyDatabase database;
    /** dialogId -> ids of messages that were deleted by the other side but are kept locally */
    private final ConcurrentHashMap<Long, Set<Integer>> deletedIndex = new ConcurrentHashMap<>();
    /** userId -> last time we saw them online (unix time) */
    private final ConcurrentHashMap<Long, Integer> lastOnline = new ConcurrentHashMap<>();
    private volatile boolean loaded;

    private TeslaSpy(int account) {
        this.account = account;
        queue.postRunnable(this::load);
    }

    private TeslaSpyDatabase db() {
        if (database == null) {
            database = new TeslaSpyDatabase(ApplicationLoader.applicationContext, account);
        }
        return database;
    }

    private void load() {
        try (Cursor c = db().getReadableDatabase().rawQuery("SELECT dialog_id, mid FROM deleted", null)) {
            while (c.moveToNext()) {
                index(c.getLong(0), c.getInt(1));
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        try (Cursor c = db().getReadableDatabase().rawQuery("SELECT user_id, seen_at FROM last_online", null)) {
            while (c.moveToNext()) {
                lastOnline.put(c.getLong(0), c.getInt(1));
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        loaded = true;
        AndroidUtilities.runOnUIThread(() -> NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.teslaSpyChanged, 0L));
    }

    private void index(long dialogId, int mid) {
        Set<Integer> set = deletedIndex.get(dialogId);
        if (set == null) {
            set = Collections.newSetFromMap(new ConcurrentHashMap<>());
            Set<Integer> prev = deletedIndex.putIfAbsent(dialogId, set);
            if (prev != null) set = prev;
        }
        set.add(mid);
    }

    private static int now() {
        return (int) (System.currentTimeMillis() / 1000);
    }

    // ------------------------------------------------------------ deleted

    public boolean isDeleted(long dialogId, int mid) {
        Set<Integer> set = deletedIndex.get(dialogId);
        return set != null && set.contains(mid);
    }

    public static boolean isDeleted(MessageObject messageObject) {
        if (messageObject == null || messageObject.messageOwner == null || messageObject.getId() <= 0) {
            return false;
        }
        return getInstance(messageObject.currentAccount).isDeleted(messageObject.getDialogId(), messageObject.getId());
    }

    /**
     * Called by MessagesController with the deletions that came from the server.
     *
     * @return true if the messages must be kept (the caller then skips the deletion).
     */
    public boolean interceptDeleted(LongSparseArray<ArrayList<Integer>> deleted) {
        if (deleted == null || deleted.size() == 0) {
            return false;
        }
        if (!TeslaConfig.getTgSpySaveDeleted() && !com.teslagram.messenger.TeslaExceptions.hasAlways(account, com.teslagram.messenger.TeslaExceptions.SAVE)) {
            return false;
        }
        final int deletedAt = now();
        final MessagesStorage storage = MessagesStorage.getInstance(account);
        for (int a = 0; a < deleted.size(); a++) {
            final long key = deleted.keyAt(a);
            final ArrayList<Integer> ids = new ArrayList<>(deleted.valueAt(a));
            if (ids.isEmpty()) continue;
            storage.getStorageQueue().postRunnable(() -> {
                ArrayList<Object[]> rows = new ArrayList<>();
                SQLiteCursor cursor = null;
                try {
                    SQLiteDatabase database = storage.getDatabase();
                    String idList = TextUtils.join(",", ids);
                    if (key == 0) {
                        cursor = database.queryFinalized("SELECT uid, mid, data FROM messages_v2 WHERE mid IN (" + idList + ") AND is_channel = 0");
                    } else {
                        cursor = database.queryFinalized("SELECT uid, mid, data FROM messages_v2 WHERE uid = " + key + " AND mid IN (" + idList + ")");
                    }
                    while (cursor.next()) {
                        long uid = cursor.longValue(0);
                        int mid = cursor.intValue(1);
                        byte[] bytes = cursor.byteArrayValue(2);
                        rows.add(new Object[]{uid, mid, bytes});
                    }
                } catch (Exception e) {
                    FileLog.e(e);
                } finally {
                    if (cursor != null) cursor.dispose();
                }
                // per-chat "Исключение сохранения": chats that must not keep deleted messages are deleted for real
                ArrayList<Object[]> keep = new ArrayList<>();
                java.util.HashMap<Long, ArrayList<Integer>> drop = new java.util.HashMap<>();
                for (Object[] row : rows) {
                    long uid = (Long) row[0];
                    if (com.teslagram.messenger.TeslaExceptions.shouldSave(account, uid)) {
                        keep.add(row);
                    } else {
                        ArrayList<Integer> list = drop.get(uid);
                        if (list == null) drop.put(uid, list = new ArrayList<>());
                        list.add((Integer) row[1]);
                    }
                }
                for (java.util.Map.Entry<Long, ArrayList<Integer>> entry : drop.entrySet()) {
                    reallyDelete(entry.getKey(), entry.getValue());
                }
                if (keep.isEmpty()) return;
                queue.postRunnable(() -> saveDeletedRows(keep, deletedAt));
            });
        }
        return true;
    }

    private void saveDeletedRows(ArrayList<Object[]> rows, int deletedAt) {
        ArrayList<Long> dialogs = new ArrayList<>();
        for (Object[] row : rows) {
            long dialogId = (Long) row[0];
            int mid = (Integer) row[1];
            byte[] bytes = (byte[]) row[2];
            TLRPC.Message message = deserialize(bytes);
            String text = message != null ? message.message : null;
            long fromId = message != null && message.from_id != null ? DialogObject.getPeerDialogId(message.from_id) : 0;
            int date = message != null ? message.date : 0;
            try {
                db().putDeleted(dialogId, mid, date, fromId, text, bytes, deletedAt);
                index(dialogId, mid);
                if (!dialogs.contains(dialogId)) dialogs.add(dialogId);
                if (message != null && TeslaConfig.getTgSpySaveAttachments()) {
                    saveAttachment(message);
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
        }
        AndroidUtilities.runOnUIThread(() -> {
            for (Long dialogId : dialogs) {
                NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.teslaSpyChanged, dialogId);
            }
        });
    }

    private TLRPC.Message deserialize(byte[] bytes) {
        if (bytes == null || bytes.length == 0) return null;
        NativeByteBuffer buffer = null;
        try {
            buffer = new NativeByteBuffer(bytes.length);
            buffer.writeBytes(bytes);
            buffer.rewind();
            TLRPC.Message message = TLRPC.Message.TLdeserialize(buffer, buffer.readInt32(false), false);
            if (message != null) {
                message.readAttachPath(buffer, UserConfig.getInstance(account).clientUserId);
            }
            return message;
        } catch (Throwable e) {
            FileLog.e(e);
            return null;
        } finally {
            if (buffer != null) buffer.reuse();
        }
    }

    // -------------------------------------------------------- attachments

    public static File attachmentsDir() {
        File base = ApplicationLoader.applicationContext.getExternalFilesDir(null);
        if (base == null) base = ApplicationLoader.applicationContext.getFilesDir();
        File dir = new File(base, "TeslaGram/Saved Attachments");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        return dir;
    }

    public static long attachmentsSize() {
        long size = 0;
        File[] files = attachmentsDir().listFiles();
        if (files != null) {
            for (File f : files) size += f.length();
        }
        return size;
    }

    private void saveAttachment(TLRPC.Message message) {
        if (message.media == null || message.media instanceof TLRPC.TL_messageMediaEmpty || message.media instanceof TLRPC.TL_messageMediaWebPage) {
            return;
        }
        try {
            File src = FileLoader.getInstance(account).getPathToMessage(message);
            if (src == null || !src.exists() || src.length() == 0) return;
            int limitMb = TeslaConfig.getTgSpyAttachmentsLimitMb();
            if (limitMb > 0 && attachmentsSize() + src.length() > (long) limitMb * 1024 * 1024) {
                return;
            }
            File dst = new File(attachmentsDir(), message.date + "_" + message.id + "_" + src.getName());
            if (dst.exists()) return;
            copy(src, dst);
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private static void copy(File src, File dst) throws Exception {
        try (InputStream in = new FileInputStream(src); OutputStream out = new FileOutputStream(dst)) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
    }

    // -------------------------------------------------------------- edits

    public static final class EditEntry {
        public final int editDate;
        public final String text;

        EditEntry(int editDate, String text) {
            this.editDate = editDate;
            this.text = text;
        }
    }

    /** Called before an edit coming from the server overwrites the stored message. */
    public void onEditUpdate(TLRPC.Message newMessage) {
        if (!TeslaConfig.getTgSpySaveEdits() || newMessage == null || newMessage.edit_hide) {
            return;
        }
        final long dialogId = MessageObject.getDialogId(newMessage);
        final int mid = newMessage.id;
        final String newText = newMessage.message;
        final MessagesStorage storage = MessagesStorage.getInstance(account);
        storage.getStorageQueue().postRunnable(() -> {
            SQLiteCursor cursor = null;
            byte[] bytes = null;
            try {
                cursor = storage.getDatabase().queryFinalized("SELECT data FROM messages_v2 WHERE uid = " + dialogId + " AND mid = " + mid);
                if (cursor.next()) {
                    bytes = cursor.byteArrayValue(0);
                }
            } catch (Exception e) {
                FileLog.e(e);
            } finally {
                if (cursor != null) cursor.dispose();
            }
            if (bytes == null) return;
            final byte[] oldBytes = bytes;
            queue.postRunnable(() -> {
                TLRPC.Message old = deserialize(oldBytes);
                if (old == null || TextUtils.equals(old.message, newText)) {
                    return;
                }
                try {
                    db().putEdit(dialogId, mid, old.edit_date != 0 ? old.edit_date : old.date, old.message, oldBytes, now());
                } catch (Exception e) {
                    FileLog.e(e);
                }
            });
        });
    }

    public void getEdits(long dialogId, int mid, org.telegram.messenger.Utilities.Callback<ArrayList<EditEntry>> callback) {
        queue.postRunnable(() -> {
            ArrayList<EditEntry> result = new ArrayList<>();
            try (Cursor c = db().getReadableDatabase().rawQuery(
                    "SELECT edit_date, text FROM edits WHERE dialog_id = ? AND mid = ? ORDER BY id ASC",
                    new String[]{Long.toString(dialogId), Integer.toString(mid)})) {
                while (c.moveToNext()) {
                    result.add(new EditEntry(c.getInt(0), c.getString(1)));
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
            AndroidUtilities.runOnUIThread(() -> callback.run(result));
        });
    }

    // --------------------------------------------------------- read dates

    public void onReadOutbox(long dialogId, int maxId) {
        if (!TeslaConfig.getTgSpySaveReadDate() || dialogId <= 0 || maxId <= 0) return;
        final int readAt = ConnectionsManager.getInstance(account).getCurrentTime();
        queue.postRunnable(() -> {
            try {
                db().putReadDate(dialogId, maxId, readAt);
            } catch (Exception e) {
                FileLog.e(e);
            }
        });
    }

    /** @return the first time a read of this outgoing message was seen, or 0 */
    public void getReadDate(long dialogId, int mid, org.telegram.messenger.Utilities.Callback<Integer> callback) {
        queue.postRunnable(() -> {
            int result = 0;
            try (Cursor c = db().getReadableDatabase().rawQuery(
                    "SELECT MIN(read_at) FROM read_dates WHERE dialog_id = ? AND max_id >= ?",
                    new String[]{Long.toString(dialogId), Integer.toString(mid)})) {
                if (c.moveToFirst()) result = c.getInt(0);
            } catch (Exception e) {
                FileLog.e(e);
            }
            final int r = result;
            AndroidUtilities.runOnUIThread(() -> callback.run(r));
        });
    }

    // -------------------------------------------------------- last online

    public void onUserStatus(long userId, TLRPC.UserStatus status) {
        if (!TeslaConfig.getTgSpySaveLastOnline() || userId <= 0 || status == null) return;
        final int seenAt;
        if (status instanceof TLRPC.TL_userStatusOnline) {
            seenAt = ConnectionsManager.getInstance(account).getCurrentTime();
        } else if (status instanceof TLRPC.TL_userStatusOffline && status.expires > 0) {
            seenAt = status.expires;
        } else {
            return;
        }
        Integer prev = lastOnline.get(userId);
        if (prev != null && prev >= seenAt) return;
        lastOnline.put(userId, seenAt);
        queue.postRunnable(() -> {
            try {
                db().putLastOnline(userId, seenAt);
            } catch (Exception e) {
                FileLog.e(e);
            }
        });
    }

    public int getLastOnline(long userId) {
        if (!TeslaConfig.getTgSpySaveLastOnline()) return 0;
        Integer v = lastOnline.get(userId);
        return v == null ? 0 : v;
    }

    // ------------------------------------------------------------- tools

    /** Number of kept deleted messages. */
    public int deletedCount() {
        int count = 0;
        for (Set<Integer> s : deletedIndex.values()) count += s.size();
        return count;
    }

    /**
     * Forgets everything: the kept deleted messages are now really removed from the chats,
     * edit history, read dates and last online records are erased.
     */
    /** Deletes messages from the local database and the open chat, as Telegram normally would. */
    private void reallyDelete(long dialogId, ArrayList<Integer> ids) {
        if (ids == null || ids.isEmpty()) return;
        final boolean isChannel = dialogId < 0 && org.telegram.messenger.ChatObject.isChannel(org.telegram.messenger.MessagesController.getInstance(account).getChat(-dialogId));
        final long key = isChannel ? dialogId : 0;
        final MessagesStorage storage = MessagesStorage.getInstance(account);
        storage.getStorageQueue().postRunnable(() -> {
            ArrayList<Long> dialogIds = storage.markMessagesAsDeleted(key, ids, false, true, 0, 0);
            storage.updateDialogsWithDeletedMessages(key, -key, ids, dialogIds);
        });
        AndroidUtilities.runOnUIThread(() -> NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.messagesDeleted, ids, -key, false));
    }

    /** A kept deleted message, for the "Посмотреть удалёнки" list. */
    public static class DeletedEntry {
        public int mid;
        public int date;
        public int deletedAt;
        public String text;
    }

    /** Kept deleted messages of one chat, newest first. Callback runs on the UI thread. */
    public void getDeleted(long dialogId, org.telegram.messenger.Utilities.Callback<ArrayList<DeletedEntry>> callback) {
        queue.postRunnable(() -> {
            ArrayList<DeletedEntry> result = new ArrayList<>();
            try (Cursor c = db().getReadableDatabase().rawQuery("SELECT mid, date, deleted_at, text FROM deleted WHERE dialog_id = ? ORDER BY date DESC", new String[]{String.valueOf(dialogId)})) {
                while (c.moveToNext()) {
                    DeletedEntry e = new DeletedEntry();
                    e.mid = c.getInt(0);
                    e.date = c.getInt(1);
                    e.deletedAt = c.getInt(2);
                    e.text = c.getString(3);
                    result.add(e);
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
            AndroidUtilities.runOnUIThread(() -> callback.run(result));
        });
    }

    /** Forgets and really deletes the kept deleted messages of one chat. */
    public void clearDialog(long dialogId, Runnable onDone) {
        Set<Integer> set = deletedIndex.remove(dialogId);
        final ArrayList<Integer> ids = set != null ? new ArrayList<>(set) : new ArrayList<>();
        queue.postRunnable(() -> {
            try {
                db().getWritableDatabase().delete("deleted", "dialog_id = ?", new String[]{String.valueOf(dialogId)});
            } catch (Exception e) {
                FileLog.e(e);
            }
            reallyDelete(dialogId, ids);
            AndroidUtilities.runOnUIThread(() -> {
                NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.teslaSpyChanged, dialogId);
                if (onDone != null) onDone.run();
            });
        });
    }

    public void clear(Runnable onDone) {
        final Map<Long, Set<Integer>> kept = new java.util.HashMap<>(deletedIndex);
        deletedIndex.clear();
        lastOnline.clear();
        queue.postRunnable(() -> {
            try {
                db().clearAll();
            } catch (Exception e) {
                FileLog.e(e);
            }
            MessagesStorage storage = MessagesStorage.getInstance(account);
            for (Map.Entry<Long, Set<Integer>> entry : kept.entrySet()) {
                final long dialogId = entry.getKey();
                final ArrayList<Integer> ids = new ArrayList<>(entry.getValue());
                final boolean isChannel = dialogId < 0 && org.telegram.messenger.ChatObject.isChannel(org.telegram.messenger.MessagesController.getInstance(account).getChat(-dialogId));
                final long key = isChannel ? dialogId : 0;
                storage.getStorageQueue().postRunnable(() -> {
                    ArrayList<Long> dialogIds = storage.markMessagesAsDeleted(key, ids, false, true, 0, 0);
                    storage.updateDialogsWithDeletedMessages(key, -key, ids, dialogIds);
                });
                AndroidUtilities.runOnUIThread(() -> NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.messagesDeleted, ids, -key, false));
            }
            AndroidUtilities.runOnUIThread(() -> {
                NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.teslaSpyChanged, 0L);
                if (onDone != null) onDone.run();
            });
        });
    }

    /** Copies the spy database to the public Downloads folder. */
    public void exportDatabase(org.telegram.messenger.Utilities.Callback<File> callback) {
        queue.postRunnable(() -> {
            File result = null;
            try {
                if (database != null) database.close();
                database = null;
                File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                //noinspection ResultOfMethodCallIgnored
                dir.mkdirs();
                File dst = new File(dir, "TeslaGram_spy_" + account + "_" + System.currentTimeMillis() / 1000 + ".db");
                copy(TeslaSpyDatabase.file(account), dst);
                result = dst;
            } catch (Exception e) {
                FileLog.e(e);
            }
            final File r = result;
            AndroidUtilities.runOnUIThread(() -> callback.run(r));
        });
    }

    /** Replaces the spy database with a previously exported one. */
    public void importDatabase(File src, Runnable onDone) {
        queue.postRunnable(() -> {
            try {
                if (database != null) database.close();
                database = null;
                copy(src, TeslaSpyDatabase.file(account));
                deletedIndex.clear();
                lastOnline.clear();
                load();
            } catch (Exception e) {
                FileLog.e(e);
            }
            if (onDone != null) AndroidUtilities.runOnUIThread(onDone);
        });
    }

    public static List<Integer> noIds() {
        return Collections.emptyList();
    }
}
