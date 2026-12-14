/*
 TeslaGram — a fork of exteraGram (https://github.com/exteraSquad/exteraGram).
 Licensed under the GNU GPL v. 3 or later.
*/

package com.teslagram.messenger.stickers;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.SerializedData;
import org.telegram.tgnet.TLRPC;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;

/**
 * Favorite stickers beyond Telegram's server limit (5, or 10 with Premium).
 * Telegram keeps the newest ones on the server; the older ones are kept here, on this phone,
 * so up to {@link #MAX_TOTAL} favorites are shown in the sticker panel.
 */
public final class TeslaFavoriteStickers {

    public static final int MAX_TOTAL = 100;

    private static final TeslaFavoriteStickers[] instances = new TeslaFavoriteStickers[UserConfig.MAX_ACCOUNT_COUNT];

    public static TeslaFavoriteStickers getInstance(int account) {
        TeslaFavoriteStickers local = instances[account];
        if (local == null) {
            synchronized (TeslaFavoriteStickers.class) {
                local = instances[account];
                if (local == null) {
                    instances[account] = local = new TeslaFavoriteStickers(account);
                }
            }
        }
        return local;
    }

    private final int account;
    private final ArrayList<TLRPC.Document> extras = new ArrayList<>();

    private TeslaFavoriteStickers(int account) {
        this.account = account;
        load();
    }

    private File file() {
        return new File(ApplicationLoader.getFilesDirFixed(), "teslagram_fav_stickers_" + account + ".dat");
    }

    private void load() {
        File f = file();
        if (!f.exists()) return;
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] bytes = new byte[(int) f.length()];
            int read = 0;
            while (read < bytes.length) {
                int n = in.read(bytes, read, bytes.length - read);
                if (n < 0) break;
                read += n;
            }
            SerializedData data = new SerializedData(bytes);
            int count = data.readInt32(false);
            for (int i = 0; i < count; i++) {
                TLRPC.Document document = TLRPC.Document.TLdeserialize(data, data.readInt32(false), false);
                if (document != null) extras.add(document);
            }
            data.cleanup();
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private void save() {
        final ArrayList<TLRPC.Document> copy = new ArrayList<>(extras);
        Utilities.globalQueue.postRunnable(() -> {
            try {
                SerializedData data = new SerializedData();
                data.writeInt32(copy.size());
                for (TLRPC.Document d : copy) d.serializeToStream(data);
                try (FileOutputStream out = new FileOutputStream(file())) {
                    out.write(data.toByteArray());
                }
                data.cleanup();
            } catch (Exception e) {
                FileLog.e(e);
            }
        });
    }

    public synchronized ArrayList<TLRPC.Document> getExtras() {
        return new ArrayList<>(extras);
    }

    public synchronized boolean contains(TLRPC.Document document) {
        return indexOf(document) >= 0;
    }

    private int indexOf(TLRPC.Document document) {
        if (document == null) return -1;
        for (int i = 0; i < extras.size(); i++) {
            if (extras.get(i).id == document.id) return i;
        }
        return -1;
    }

    /** A favorite pushed out of the server list: keep it locally (newest first). */
    public synchronized void keep(TLRPC.Document document, int serverCount) {
        if (document == null || indexOf(document) >= 0) return;
        extras.add(0, document);
        int maxExtras = Math.max(0, MAX_TOTAL - serverCount);
        while (extras.size() > maxExtras) extras.remove(extras.size() - 1);
        save();
    }

    public synchronized void remove(TLRPC.Document document) {
        int i = indexOf(document);
        if (i >= 0) {
            extras.remove(i);
            save();
        }
    }

    /** Server favorites followed by local ones, without duplicates. */
    public synchronized ArrayList<TLRPC.Document> merge(ArrayList<TLRPC.Document> server) {
        ArrayList<TLRPC.Document> result = new ArrayList<>(server);
        for (TLRPC.Document d : extras) {
            boolean dup = false;
            for (TLRPC.Document s : server) {
                if (s.id == d.id) {
                    dup = true;
                    break;
                }
            }
            if (!dup) result.add(d);
        }
        return result;
    }
}
