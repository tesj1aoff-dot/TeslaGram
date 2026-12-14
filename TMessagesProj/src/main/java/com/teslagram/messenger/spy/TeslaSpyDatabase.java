/*
 TeslaGram — a fork of exteraGram (https://github.com/exteraSquad/exteraGram).
 Licensed under the GNU GPL v. 3 or later.
*/

package com.teslagram.messenger.spy;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.telegram.messenger.ApplicationLoader;

import java.io.File;

/** Local storage of the "Spy" features. Lives only on this phone. */
public class TeslaSpyDatabase extends SQLiteOpenHelper {

    private static final int VERSION = 1;

    public static String fileName(int account) {
        return "teslagram_spy_" + account + ".db";
    }

    public static File file(int account) {
        return ApplicationLoader.applicationContext.getDatabasePath(fileName(account));
    }

    public TeslaSpyDatabase(Context context, int account) {
        super(context, fileName(account), null, VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE deleted(dialog_id INTEGER, mid INTEGER, date INTEGER, deleted_at INTEGER, from_id INTEGER, text TEXT, data BLOB, PRIMARY KEY(dialog_id, mid))");
        db.execSQL("CREATE TABLE edits(id INTEGER PRIMARY KEY AUTOINCREMENT, dialog_id INTEGER, mid INTEGER, edit_date INTEGER, saved_at INTEGER, text TEXT, data BLOB)");
        db.execSQL("CREATE INDEX edits_idx ON edits(dialog_id, mid)");
        db.execSQL("CREATE TABLE read_dates(dialog_id INTEGER, max_id INTEGER, read_at INTEGER, PRIMARY KEY(dialog_id, max_id))");
        db.execSQL("CREATE TABLE last_online(user_id INTEGER PRIMARY KEY, seen_at INTEGER)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
    }

    public void putDeleted(long dialogId, int mid, int date, long fromId, String text, byte[] data, int deletedAt) {
        ContentValues v = new ContentValues();
        v.put("dialog_id", dialogId);
        v.put("mid", mid);
        v.put("date", date);
        v.put("deleted_at", deletedAt);
        v.put("from_id", fromId);
        v.put("text", text);
        v.put("data", data);
        getWritableDatabase().insertWithOnConflict("deleted", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public void putEdit(long dialogId, int mid, int editDate, String text, byte[] data, int savedAt) {
        ContentValues v = new ContentValues();
        v.put("dialog_id", dialogId);
        v.put("mid", mid);
        v.put("edit_date", editDate);
        v.put("saved_at", savedAt);
        v.put("text", text);
        v.put("data", data);
        getWritableDatabase().insert("edits", null, v);
    }

    public void putReadDate(long dialogId, int maxId, int readAt) {
        ContentValues v = new ContentValues();
        v.put("dialog_id", dialogId);
        v.put("max_id", maxId);
        v.put("read_at", readAt);
        getWritableDatabase().insertWithOnConflict("read_dates", null, v, SQLiteDatabase.CONFLICT_IGNORE);
    }

    public void putLastOnline(long userId, int seenAt) {
        ContentValues v = new ContentValues();
        v.put("user_id", userId);
        v.put("seen_at", seenAt);
        getWritableDatabase().insertWithOnConflict("last_online", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public void clearAll() {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("deleted", null, null);
        db.delete("edits", null, null);
        db.delete("read_dates", null, null);
        db.delete("last_online", null, null);
        db.execSQL("VACUUM");
    }
}
