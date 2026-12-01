package org.telegram.messenger.partisan.links;

import android.os.Bundle;
import android.text.TextUtils;

import org.telegram.SQLite.SQLiteCursor;
import org.telegram.SQLite.SQLiteDatabase;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.LaunchActivity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

class LastSecretChatOpener {
    private static class ActiveSecretChatsLookup {
        final List<TLRPC.EncryptedChat> chats;
        final Map<Long, Integer> dialogDates;

        ActiveSecretChatsLookup(List<TLRPC.EncryptedChat> chats, Map<Long, Integer> dialogDates) {
            this.chats = chats;
            this.dialogDates = dialogDates;
        }
    }

    static void findLastActiveSecretChat(int accountNum, long userId, Consumer<TLRPC.EncryptedChat> onResult) {
        MessagesStorage storage = MessagesStorage.getInstance(accountNum);
        MessagesController messagesController = MessagesController.getInstance(accountNum);
        storage.getStorageQueue().postRunnable(() -> {
            ActiveSecretChatsLookup lookup = loadActiveSecretChatsFromStorage(accountNum, userId);
            AndroidUtilities.runOnUIThread(() -> {
                TLRPC.EncryptedChat existingChat = pickMostRecentlyActiveChat(messagesController, lookup.chats, lookup.dialogDates);
                onResult.accept(existingChat);
            });
        });
    }

    static void openSecretChat(LaunchActivity activity, int accountNum, TLRPC.EncryptedChat chat) {
        if (activity == null || activity.isFinishing() || activity.getActionBarLayout() == null || chat == null) {
            return;
        }
        MessagesController.getInstance(accountNum).putEncryptedChat(chat, true);
        BaseFragment lastFragment = activity.getActionBarLayout().getLastFragment();
        long encryptedDialogId = DialogObject.makeEncryptedDialogId(chat.id);
        if (lastFragment instanceof ChatActivity && ((ChatActivity) lastFragment).getDialogId() == encryptedDialogId) {
            return;
        }
        Bundle args = new Bundle();
        args.putInt("enc_id", chat.id);
        activity.getActionBarLayout().presentFragment(new ChatActivity(args));
        LaunchActivity.dismissAllWeb();
    }

    private static ActiveSecretChatsLookup loadActiveSecretChatsFromStorage(int accountNum, long userId) {
        MessagesStorage storage = MessagesStorage.getInstance(accountNum);
        MessagesController messagesController = MessagesController.getInstance(accountNum);
        SQLiteDatabase database = storage.getDatabase();
        if (database == null) {
            return new ActiveSecretChatsLookup(new ArrayList<>(), new HashMap<>());
        }
        try {
            List<Integer> chatIds = queryNonGroupEncryptedChatIds(database, userId);
            if (chatIds.isEmpty()) {
                return new ActiveSecretChatsLookup(new ArrayList<>(), new HashMap<>());
            }
            ArrayList<TLRPC.EncryptedChat> loadedChats = new ArrayList<>();
            storage.getEncryptedChatsInternal(TextUtils.join(",", chatIds), loadedChats, null);

            List<TLRPC.EncryptedChat> activeChats = new ArrayList<>();
            for (TLRPC.EncryptedChat chat : loadedChats) {
                if (chat == null || chat instanceof TLRPC.TL_encryptedChatDiscarded) {
                    continue;
                }
                if (messagesController.getEncryptedGroupByInnerEncryptedChatId(chat.id) != null) {
                    continue;
                }
                activeChats.add(chat);
            }
            Map<Long, Integer> dialogDates = activeChats.size() > 1
                    ? queryDialogDates(database, activeChats)
                    : new HashMap<>();
            return new ActiveSecretChatsLookup(activeChats, dialogDates);
        } catch (Exception e) {
            FileLog.e(e);
            return new ActiveSecretChatsLookup(new ArrayList<>(), new HashMap<>());
        }
    }

    private static List<Integer> queryNonGroupEncryptedChatIds(SQLiteDatabase database, long userId) throws Exception {
        List<Integer> chatIds = new ArrayList<>();
        SQLiteCursor cursor = database.queryFinalized(
                "SELECT uid FROM enc_chats WHERE user = ? " +
                        "AND NOT EXISTS (SELECT 1 FROM enc_group_inner_chats WHERE encrypted_chat_id = enc_chats.uid)",
                userId
        );
        try {
            while (cursor.next()) {
                chatIds.add(cursor.intValue(0));
            }
        } finally {
            cursor.dispose();
        }
        return chatIds;
    }

    private static TLRPC.EncryptedChat pickMostRecentlyActiveChat(
            MessagesController messagesController,
            List<TLRPC.EncryptedChat> chats,
            Map<Long, Integer> dialogDates
    ) {
        if (chats.isEmpty()) {
            return null;
        }
        if (chats.size() == 1) {
            return chats.get(0);
        }
        TLRPC.EncryptedChat bestChat = null;
        int bestDate = Integer.MIN_VALUE;
        for (TLRPC.EncryptedChat chat : chats) {
            long dialogId = DialogObject.makeEncryptedDialogId(chat.id);
            int activityDate = chat.date;
            Integer dbDate = dialogDates.get(dialogId);
            if (dbDate != null && dbDate > activityDate) {
                activityDate = dbDate;
            }
            TLRPC.Dialog memDialog = messagesController.dialogs_dict.get(dialogId);
            if (memDialog != null && memDialog.last_message_date > activityDate) {
                activityDate = memDialog.last_message_date;
            }
            if (bestChat == null || activityDate > bestDate) {
                bestChat = chat;
                bestDate = activityDate;
            }
        }
        return bestChat;
    }

    private static Map<Long, Integer> queryDialogDates(SQLiteDatabase database, List<TLRPC.EncryptedChat> chats) throws Exception {
        List<Long> dialogIds = new ArrayList<>(chats.size());
        for (TLRPC.EncryptedChat chat : chats) {
            dialogIds.add(DialogObject.makeEncryptedDialogId(chat.id));
        }
        Map<Long, Integer> dates = new HashMap<>();
        SQLiteCursor cursor = database.queryFinalized(
                String.format(Locale.US, "SELECT did, date FROM dialogs WHERE did IN(%s)", TextUtils.join(",", dialogIds))
        );
        try {
            while (cursor.next()) {
                dates.put(cursor.longValue(0), cursor.intValue(1));
            }
        } finally {
            cursor.dispose();
        }
        return dates;
    }
}
