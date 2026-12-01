package org.telegram.messenger.partisan.secretbots;

import org.telegram.SQLite.SQLiteCursor;
import org.telegram.SQLite.SQLiteDatabase;
import org.telegram.SQLite.SQLitePreparedStatement;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.partisan.PartisanLog;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.List;

public class SecretBotStorage {
    private final int currentAccount;

    public SecretBotStorage(int currentAccount) {
        this.currentAccount = currentAccount;
    }

    public List<TLRPC.BotCommand> loadCommands(int encryptedChatId) {
        List<TLRPC.BotCommand> commands = new ArrayList<>();
        SQLiteDatabase database = MessagesStorage.getInstance(currentAccount).getDatabase();
        if (database == null) {
            return commands;
        }
        SQLiteCursor cursor = null;
        try {
            cursor = database.queryFinalized(
                    "SELECT command, description FROM secret_bot_commands WHERE encrypted_chat_id = ? ORDER BY position ASC",
                    encryptedChatId
            );
            while (cursor.next()) {
                TLRPC.TL_botCommand botCommand = new TLRPC.TL_botCommand();
                botCommand.command = cursor.stringValue(0);
                botCommand.description = cursor.stringValue(1);
                commands.add(botCommand);
            }
        } catch (Exception e) {
            PartisanLog.e("Failed to load secret bot commands", e);
        } finally {
            if (cursor != null) {
                cursor.dispose();
            }
        }
        return commands;
    }

    public void replaceCommands(int encryptedChatId, List<TLRPC.BotCommand> commands) {
        SQLiteDatabase database = MessagesStorage.getInstance(currentAccount).getDatabase();
        if (database == null) {
            return;
        }
        try {
            database.beginTransaction();
            deleteCommandsInternal(database, encryptedChatId);
            if (!commands.isEmpty()) {
                SQLitePreparedStatement state = null;
                try {
                    state = database.executeFast(
                            "INSERT INTO secret_bot_commands (encrypted_chat_id, position, command, description) VALUES (?, ?, ?, ?)"
                    );
                    for (int i = 0; i < commands.size(); i++) {
                        TLRPC.BotCommand command = commands.get(i);
                        state.requery();
                        state.bindInteger(1, encryptedChatId);
                        state.bindInteger(2, i);
                        state.bindString(3, command.command);
                        state.bindString(4, command.description);
                        state.step();
                    }
                } finally {
                    if (state != null) {
                        state.dispose();
                    }
                }
            }
            database.commitTransaction();
        } catch (Exception e) {
            PartisanLog.e("Failed to save secret bot commands", e);
            try {
                database.commitTransaction();
            } catch (Exception ignore) {
            }
        }
    }

    public void deleteCommands(int encryptedChatId) {
        SQLiteDatabase database = MessagesStorage.getInstance(currentAccount).getDatabase();
        if (database == null) {
            return;
        }
        try {
            deleteCommandsInternal(database, encryptedChatId);
        } catch (Exception e) {
            PartisanLog.e("Failed to delete secret bot commands", e);
        }
    }

    private void deleteCommandsInternal(SQLiteDatabase database, int encryptedChatId) throws Exception {
        SQLitePreparedStatement state = null;
        try {
            state = database.executeFast("DELETE FROM secret_bot_commands WHERE encrypted_chat_id = ?");
            state.bindInteger(1, encryptedChatId);
            state.step();
        } finally {
            if (state != null) {
                state.dispose();
            }
        }
    }
}
