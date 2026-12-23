package org.telegram.messenger.partisan.fileprotection;

import android.content.SharedPreferences;

import org.telegram.SQLite.SQLiteCursor;
import org.telegram.SQLite.SQLiteDatabase;
import org.telegram.SQLite.SQLitePreparedStatement;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.partisan.PartisanLog;
import org.telegram.tgnet.NativeByteBuffer;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class DraftsLocationReconciler {
    private static final Map<Integer, Boolean> databaseBackedAccounts = new ConcurrentHashMap<>();

    public static void reconcileDraftsLocation(int account, SQLiteDatabase database) {
        if (!FileProtectionUtils.isSlotInUse(account)) {
            databaseBackedAccounts.remove(account);
            return;
        }
        boolean databaseBacked = FileProtectionUtils.shouldEncryptDatabase(account);
        databaseBackedAccounts.put(account, databaseBacked);
        try {
            SharedPreferences preferences = DraftsStorage.getPreferences(account);
            if (databaseBacked) {
                movePreferencesToDatabase(preferences, database);
            } else {
                moveDatabaseToPreferences(account, database, preferences);
            }
        } catch (Exception e) {
            PartisanLog.e("", e);
        }
    }

    static boolean isDatabaseBacked(int account) {
        Boolean databaseBacked = databaseBackedAccounts.get(account);
        return databaseBacked != null ? databaseBacked : FileProtectionUtils.shouldEncryptDatabase(account);
    }

    private static void movePreferencesToDatabase(SharedPreferences preferences, SQLiteDatabase database) throws Exception {
        Map<String, ?> entries = preferences.getAll();
        if (entries.isEmpty()) {
            return;
        }
        database.beginTransaction();
        for (Map.Entry<String, ?> entry : entries.entrySet()) {
            if (!(entry.getValue() instanceof String)) {
                continue;
            }
            byte[] data = Utilities.hexToBytes((String) entry.getValue());
            NativeByteBuffer buffer = new NativeByteBuffer(data.length);
            buffer.writeBytes(data);
            SQLitePreparedStatement statement = database.executeFast("REPLACE INTO drafts(key, data) VALUES(?, ?)");
            statement.bindString(1, entry.getKey());
            statement.bindByteBuffer(2, buffer);
            statement.step();
            statement.dispose();
        }
        database.commitTransaction();
        // Only clear the source after the DB copy is committed, so a mid-migration failure never loses data.
        preferences.edit().clear().commit();
    }

    private static void moveDatabaseToPreferences(int account, SQLiteDatabase database, SharedPreferences preferences) throws Exception {
        SQLiteCursor cursor = database.queryFinalized("SELECT key, data FROM drafts");
        SharedPreferences.Editor editor = null;
        boolean hasDbRows = false;
        while (cursor.next()) {
            hasDbRows = true;
            String key = cursor.stringValue(0);
            if (preferences.contains(key)) {
                continue;
            }
            if (editor == null) {
                editor = preferences.edit();
            }
            editor.putString(key, Utilities.bytesToHex(cursor.byteArrayValue(1)));
        }
        cursor.dispose();
        if (editor != null) {
            editor.commit();
            database.executeFast("DELETE FROM drafts").stepThis().dispose();
            AndroidUtilities.runOnUIThread(() -> MediaDataController.reloadDraftsIfCreated(account));
        } else if (hasDbRows) {
            database.executeFast("DELETE FROM drafts").stepThis().dispose();
        }
    }
}
