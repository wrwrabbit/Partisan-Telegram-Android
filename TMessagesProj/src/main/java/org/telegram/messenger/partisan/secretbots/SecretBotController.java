package org.telegram.messenger.partisan.secretbots;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BaseController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.fakepasscode.FakePasscodeUtils;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_bots;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

public class SecretBotController extends BaseController {
    private static final int MAX_COMMANDS = 100;
    private static final SecretBotController[] Instance = new SecretBotController[UserConfig.MAX_ACCOUNT_COUNT];

    private final SecretBotStorage storage;
    private final ConcurrentHashMap<Integer, List<TLRPC.BotCommand>> commandsByChatId = new ConcurrentHashMap<>();

    public static SecretBotController getInstance(int num) {
        SecretBotController localInstance = Instance[num];
        if (localInstance == null) {
            synchronized (SecretBotController.class) {
                localInstance = Instance[num];
                if (localInstance == null) {
                    Instance[num] = localInstance = new SecretBotController(num);
                }
            }
        }
        return localInstance;
    }

    private SecretBotController(int num) {
        super(num);
        this.storage = new SecretBotStorage(num);
    }

    public void handleIncomingDecryptedLayer(TLRPC.EncryptedChat chat, TLRPC.TL_decryptedMessageLayer layer) {
        if (chat == null || layer == null || !isNoopServiceMessage(layer.message)) {
            return;
        }
        if (getMessagesController().getEncryptedGroupByInnerEncryptedChatId(chat.id) != null) {
            return;
        }
        SecretBotCommandsServiceMessage parsed = SecretBotCommandsServiceMessage.parseFromRandomBytes(layer.random_bytes);
        if (parsed == null) {
            return;
        }
        List<TLRPC.BotCommand> normalized = normalizeCommands(parsed.commands);
        commandsByChatId.put(chat.id, normalized);
        getMessagesStorage().getStorageQueue().postRunnable(() -> {
            if (normalized.isEmpty()) {
                storage.deleteCommands(chat.id);
            } else {
                storage.replaceCommands(chat.id, normalized);
            }
        });
        AndroidUtilities.runOnUIThread(() ->
                getNotificationCenter().postNotificationName(NotificationCenter.secretBotCommandsUpdated, chat.id)
        );
    }

    public void loadCommandsIfNeeded(int encryptedChatId) {
        if (commandsByChatId.containsKey(encryptedChatId)) {
            return;
        }
        getMessagesStorage().getStorageQueue().postRunnable(() -> {
            List<TLRPC.BotCommand> loaded = Collections.unmodifiableList(storage.loadCommands(encryptedChatId));
            List<TLRPC.BotCommand> existing = commandsByChatId.putIfAbsent(encryptedChatId, loaded);
            if (existing == null && !loaded.isEmpty()) {
                AndroidUtilities.runOnUIThread(() ->
                        getNotificationCenter().postNotificationName(NotificationCenter.secretBotCommandsUpdated, encryptedChatId)
                );
            }
        });
    }

    public List<TLRPC.BotCommand> getCommands(int encryptedChatId) {
        if (FakePasscodeUtils.isFakePasscodeActivated()) {
            return Collections.emptyList();
        }
        List<TLRPC.BotCommand> commands = commandsByChatId.get(encryptedChatId);
        return commands != null ? commands : Collections.emptyList();
    }

    public boolean isSecretBot(int encryptedChatId) {
        return !getCommands(encryptedChatId).isEmpty();
    }

    public TL_bots.BotInfo buildBotInfo(int encryptedChatId, long peerUserId) {
        List<TLRPC.BotCommand> commands = getCommands(encryptedChatId);
        if (commands.isEmpty()) {
            return null;
        }
        TL_bots.TL_botInfo info = new TL_bots.TL_botInfo();
        info.user_id = peerUserId;
        info.commands = new ArrayList<>(commands);
        return info;
    }

    public void onEncryptedChatDeleted(int encryptedChatId) {
        commandsByChatId.remove(encryptedChatId);
    }

    private static boolean isNoopServiceMessage(TLRPC.DecryptedMessage message) {
        if (!(message instanceof TLRPC.TL_decryptedMessageService)) {
            return false;
        }
        TLRPC.TL_decryptedMessageService serviceMessage = (TLRPC.TL_decryptedMessageService) message;
        return serviceMessage.action instanceof TLRPC.TL_decryptedMessageActionNoop;
    }

    private static List<TLRPC.BotCommand> normalizeCommands(List<TLRPC.BotCommand> rawCommands) {
        if (rawCommands == null || rawCommands.isEmpty()) {
            return Collections.emptyList();
        }
        List<TLRPC.BotCommand> result = new ArrayList<>();
        for (TLRPC.BotCommand raw : rawCommands) {
            if (result.size() >= MAX_COMMANDS) {
                break;
            }
            if (raw == null || raw.command == null) {
                continue;
            }
            String command = raw.command.trim();
            while (command.startsWith("/")) {
                command = command.substring(1).trim();
            }
            if (command.isEmpty()) {
                continue;
            }
            TLRPC.TL_botCommand normalized = new TLRPC.TL_botCommand();
            normalized.command = command;
            normalized.description = raw.description != null ? raw.description : "";
            result.add(normalized);
        }
        return Collections.unmodifiableList(result);
    }
}
