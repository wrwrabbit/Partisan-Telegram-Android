package org.telegram.messenger.partisan;

import static java.util.regex.Pattern.CASE_INSENSITIVE;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.Build;
import android.os.Environment;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.widget.LinearLayout;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.widget.Toast;

import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import org.telegram.messenger.AccountInstance;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.DownloadController;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.ImageLoader;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.fakepasscode.FakePasscodeUtils;
import org.telegram.messenger.fakepasscode.FilteredArrayList;
import org.telegram.messenger.partisan.appmigration.TgnetKeyMigrationReceiver;
import org.telegram.messenger.partisan.fileprotection.DraftsStorage;
import org.telegram.messenger.partisan.fileprotection.FileProtectionTgnetEncryption;
import org.telegram.messenger.partisan.settings.TesterSettings;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.CacheControlActivity;
import org.telegram.ui.Cells.CheckBoxUserCell;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.DialogBuilder.DialogButtonWithTimer;
import org.telegram.ui.web.BrowserHistory;
import org.telegram.ui.web.WebBrowserSettings;
import org.telegram.ui.web.WebMetadataCache;

import java.io.BufferedWriter;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class Utils {
    private static final Pattern FOREIGN_AGENT_REGEX = Pattern.compile("\\s*данное\\s*сообщение\\s*\\(материал\\)\\s*создано\\s*и\\s*\\(или\\)\\s*распространено\\s*(иностранным\\s*)?средством\\s*массовой\\s*информации,\\s*выполняющим\\s*функции\\s*иностранного\\s*агента,\\s*и\\s*\\(или\\)\\s*российским\\s*юридическим\\s*лицом,\\s*выполняющим\\s*функции\\s*иностранного\\s*агента[\\.\\s\\r\\n]*", CASE_INSENSITIVE);
    private static final Pattern FOREIGN_AGENT_REGEX2 = Pattern.compile("(\\s*18\\+)?\\s*настоящий\\s*материал\\s*(\\(информация\\))?\\s*произвед[её]н\\s*(,|и\\s*(\\(или\\))?)\\s*распространен(\\s*и\\s*\\(или\\)\\s*направлен)?\\s*иностранным\\s*агентом\\s*.*(\\s*либо\\s*касается\\s*деятельности\\s*иностранного\\s*агента\\s*.*)?(\\s*18\\+)?[\\.\\s\\r\\n]*", CASE_INSENSITIVE);
    private static final Pattern FOREIGN_AGENT_REGEX_WWF = Pattern.compile("\\s*настоящий\\s*материал\\s*(\\(информация\\))?\\s*произвед[её]н(,|\\s*и)\\s*распространен\\s*[\\w\\s]+,\\s*внесенным\\s*в\\s*реестр\\s*иностранных\\s*агентов,\\s*либо\\s*касается\\s*деятельности\\s*[\\w\\s]+,\\s*внесенного\\s*в\\s*реестр\\s*иностранных\\s*агентов.[\\.\\s\\r\\n]*", CASE_INSENSITIVE);
    static Location getLastLocation() {
        boolean permissionGranted = ContextCompat.checkSelfPermission(ApplicationLoader.applicationContext, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        if (!permissionGranted) {
            return null;
        }

        LocationManager lm = (LocationManager) ApplicationLoader.applicationContext.getSystemService(Context.LOCATION_SERVICE);
        List<String> providers = lm.getProviders(true);
        Location l = null;
        for (int i = providers.size() - 1; i >= 0; i--) {
            l = lm.getLastKnownLocation(providers.get(i));
            if (l != null) {
                break;
            }
        }
        return l;
    }

    public static String getLastLocationString() {
        Location loc = Utils.getLastLocation();
        if (loc != null) {
            return " " + LocaleController.getString(R.string.Geolocation) + ":" + loc.getLatitude() + ", " + loc.getLongitude();
        } else {
            return "";
        }
    }

    public static void clearCache(Context context, Runnable onComplete) {
        runOnUIThreadAsSoonAsPossible(() -> {
            ImageLoader imageLoader = ImageLoader.getInstance();
            if (FileLoader.checkDirectory(FileLoader.MEDIA_DIR_IMAGE) == null) {
                imageLoader.checkMediaPaths(() -> clearCacheDirectories(context, onComplete));
            } else {
                clearCacheDirectories(context, onComplete);
            }
        });
    }

    private static void clearCacheDirectories(Context context, Runnable onComplete) {
        Utilities.globalQueue.postRunnable(() -> {
            try {
                try {
                    AndroidUtilities.runOnUIThread(() -> clearWebBrowserCache(context));
                    if (BrowserHistory.historyLoaded) {
                        BrowserHistory.clearHistory();
                    }
                } catch (Exception e) {
                    PartisanLog.e("Utils.clearCache browser cleanup failed", e);
                }

                for (int a = 0; a < 8; a++) {
                    try {
                        int type = -1;
                        int documentsMusicType = 0;
                        if (a == 0) {
                            type = FileLoader.MEDIA_DIR_IMAGE;
                        } else if (a == 1) {
                            type = FileLoader.MEDIA_DIR_VIDEO;
                        } else if (a == 2) {
                            type = FileLoader.MEDIA_DIR_DOCUMENT;
                            documentsMusicType = 1;
                        } else if (a == 3) {
                            type = FileLoader.MEDIA_DIR_DOCUMENT;
                            documentsMusicType = 2;
                        } else if (a == 4) {
                            type = FileLoader.MEDIA_DIR_AUDIO;
                        } else if (a == 5) {
                            type = FileLoader.MEDIA_DIR_STORIES;
                        } else if (a == 6) {
                            type = 100;
                        } else if (a == 7) {
                            type = FileLoader.MEDIA_DIR_CACHE;
                        }
                        if (type == -1) {
                            continue;
                        }
                        File cacheDir = FileLoader.checkDirectory(FileLoader.MEDIA_DIR_CACHE);
                        File file;
                        if (type == 100) {
                            file = cacheDir != null ? new File(cacheDir, "acache") : null;
                        } else {
                            file = FileLoader.checkDirectory(type);
                        }
                        if (file != null) {
                            CacheControlActivity.cleanDirJava(file.getAbsolutePath(), documentsMusicType, null, x -> {});
                        }

                        if (type == 100 && cacheDir != null) {
                            File drafts = new File(cacheDir, "drafts");
                            CacheControlActivity.cleanDirJava(drafts.getAbsolutePath(), documentsMusicType, null, x -> {});
                        }

                        if (type == FileLoader.MEDIA_DIR_IMAGE || type == FileLoader.MEDIA_DIR_VIDEO) {
                            int publicDirectoryType;
                            if (type == FileLoader.MEDIA_DIR_IMAGE) {
                                publicDirectoryType = FileLoader.MEDIA_DIR_IMAGE_PUBLIC;
                            } else {
                                publicDirectoryType = FileLoader.MEDIA_DIR_VIDEO_PUBLIC;
                            }
                            file = FileLoader.checkDirectory(publicDirectoryType);

                            if (file != null) {
                                CacheControlActivity.cleanDirJava(file.getAbsolutePath(), documentsMusicType, null, x -> {});
                            }
                        }
                        if (type == FileLoader.MEDIA_DIR_DOCUMENT) {
                            file = FileLoader.checkDirectory(FileLoader.MEDIA_DIR_FILES);
                            if (file != null) {
                                CacheControlActivity.cleanDirJava(file.getAbsolutePath(), documentsMusicType, null, x -> {});
                            }
                        }

                        if (cacheDir != null) {
                            file = new File(cacheDir, "sharing");
                            CacheControlActivity.cleanDirJava(file.getAbsolutePath(), 0, null, x -> {});
                        }

                        File downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                        File logs = new File(downloads, "logs");
                        if (logs.exists()) {
                            try {
                                CacheControlActivity.cleanDirJava(logs.getAbsolutePath(), 0, null, x -> {});
                                logs.delete();
                            } catch (Exception ignore) {
                            }
                        }

                        if (TesterSettings.clearLogsWithCache.get().orElse(false)) {
                            logs = new File(ApplicationLoader.applicationContext.getExternalFilesDir(null), "logs");
                            if (logs.exists()) {
                                CacheControlActivity.cleanDirJava(logs.getAbsolutePath(), 0, null, x -> {});
                                logs.delete();
                            }
                        }
                    } catch (Exception e) {
                        PartisanLog.e("Utils.clearCache failed for type " + a, e);
                    }
                }
            } finally {
                AndroidUtilities.runOnUIThread(() -> {
                    try {
                        for (int i = UserConfig.MAX_ACCOUNT_COUNT - 1; i >= 0; i--) {
                            if (UserConfig.getInstance(i).isClientActivated()) {
                                DownloadController controller = DownloadController.getInstance(i);
                                controller.deleteRecentFiles(new ArrayList<>(controller.recentDownloadingFiles));
                                controller.deleteRecentFiles(new ArrayList<>(controller.downloadingFiles));
                            }
                        }
                    } finally {
                        if (onComplete != null) {
                            try {
                                onComplete.run();
                            } catch (Exception ignored) {
                            }
                        }
                        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.cacheClearedByPtg);
                    }
                });
            }
        });
    }

    public static void clearWebBrowserCache(Context context) {
        ApplicationLoader.applicationContext.deleteDatabase("webview.db");
        ApplicationLoader.applicationContext.deleteDatabase("webviewCache.db");
        try {
            WebView webView = new WebView(context);
            webView.clearCache(true);
            webView.clearHistory();
            webView.destroy();
        } catch (Exception e) {}
        if (isWebBrowserInAppEnabledForAnyAccount()) { // Don't delete data from mini-apps if the user don't use inappBrowser
            WebStorage.getInstance().deleteAllData();
            try {
                File dir = new File(ApplicationLoader.applicationContext.getApplicationInfo().dataDir, "app_webview");
                if (dir.exists()) {
                    WebBrowserSettings.deleteDirectory(dir, false);
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
        }
        try {
            File dir = new File(ApplicationLoader.applicationContext.getApplicationInfo().dataDir, "cache/WebView");
            if (dir.exists()) {
                WebBrowserSettings.deleteDirectory(dir, null);
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        File cacheFile = WebMetadataCache.getInstance().getCacheFile();
        if (cacheFile.exists()) {
            WebMetadataCache.getInstance().clear();
            cacheFile.delete();
        }
    }

    private static boolean isWebBrowserInAppEnabledForAnyAccount() {
        for (int i = 0; i < UserConfig.MAX_ACCOUNT_COUNT; i++) {
            if (UserConfig.getInstance(i).isClientActivated()
                    && MessagesController.getInstance(i).isWebBrowserInAppEnabled()) {
                return true;
            }
        }
        return false;
    }

    public static void deleteDialog(int accountNum, long id) {
        deleteDialog(accountNum, id, false);
    }

    public static void deleteDialog(int accountNum, long id, boolean revoke) {
        AccountInstance account = AccountInstance.getInstance(accountNum);
        MessagesController messagesController = account.getMessagesController();
        TLRPC.Chat chat = null;
        TLRPC.User user = null;
        if (id > 0) {
            user = messagesController.getUser(id);
        } else {
            chat = messagesController.getChat(-id);
        }
        if (chat != null) {
            if (ChatObject.isNotInChat(chat)) {
                messagesController.deleteDialog(id, 0, revoke);
            } else {
                TLRPC.User currentUser = messagesController.getUser(account.getUserConfig().getClientUserId());
                messagesController.deleteParticipantFromChat(-id, currentUser);
            }
        } else {
            messagesController.deleteDialog(id, 0, revoke);
            MediaDataController.getInstance(accountNum).removePeer(id);
        }
        Utilities.globalQueue.postRunnable(() -> {
            if (isDialogsLeft(accountNum, new HashSet<>(Arrays.asList(id)))) {
                AndroidUtilities.runOnUIThread(() -> Utils.deleteDialog(accountNum, id, revoke));
            }
        }, 1000);
    }

    public static boolean isDialogsLeft(int accountNum, Set<Long> ids) {
        ArrayList<TLRPC.Dialog> dialogs = AccountInstance.getInstance(accountNum)
                .getMessagesController()
                .getDialogs(0);
        return new ArrayList<>(dialogs) // Workaround for ConcurrentModificationException
                .stream()
                .anyMatch(e -> ids.contains(e.id));
    }

    public static long getChatOrUserId(long id, Optional<Integer> account) {
        if (!DialogObject.isEncryptedDialog(id) || !account.isPresent()) {
            return id;
        } else {
            MessagesController controller = MessagesController.getInstance(account.get());
            TLRPC.EncryptedChat encryptedChat = controller.getEncryptedChat((int) (id >> 32));
            if (encryptedChat != null) {
                return encryptedChat.user_id;
            } else {
                return id;
            }
        }
    }

    public static boolean isNetworkConnected() {
        for (int i = 0; i < UserConfig.MAX_ACCOUNT_COUNT; i++) {
            AccountInstance account = AccountInstance.getInstance(i);
            ConnectionsManager connectionsManager = account.getConnectionsManager();
            int connectionState = connectionsManager.getConnectionState();
            if (connectionState != ConnectionsManager.ConnectionStateWaitingForNetwork) {
                return true;
            }
        }
        return false;
    }

    public static String fixStringMessage(String message) {
        return fixStringMessage(message, false);
    }

    public static String fixStringMessage(String message, boolean leaveEmpty) {
        if (message == null) {
            return null;
        }
        CharSequence fixedMessage = fixMessage(message, leaveEmpty);
        if (fixedMessage == null) {
            return null;
        }
        return fixedMessage.toString();
    }

    public static void fixTlrpcMessage(TLRPC.Message message) {
        if (message == null) {
            return;
        }
        if (SharedConfig.cutForeignAgentsText && !FakePasscodeUtils.isFakePasscodeActivated()) {
            try {
                SpannableString source = new SpannableString(message.message);
                for (TLRPC.MessageEntity entity : message.entities) {
                    source.setSpan(entity, entity.offset, entity.offset + entity.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
                CharSequence result = cutForeignAgentPart(source, message.media != null);
                message.message = result.toString();
                if (result instanceof Spannable) {
                    Spannable spannable = (Spannable) result;
                    TLRPC.MessageEntity[] entities = spannable.getSpans(0, result.length(), TLRPC.MessageEntity.class);
                    for (TLRPC.MessageEntity entity : entities) {
                        entity.offset = spannable.getSpanStart(entity);
                        entity.length = spannable.getSpanEnd(entity) - entity.offset;
                    }
                    message.entities.clear();
                    message.entities.addAll(Arrays.asList(entities));
                }
            } catch (Exception e) {
                message.message = fixStringMessage(message.message, message.media != null);
            }

        }
    }

    public static CharSequence fixMessage(CharSequence message) {
        return fixMessage(message, false);
    }

    public static CharSequence fixMessage(CharSequence message, boolean leaveEmpty) {
        if (message == null) {
            return null;
        }
        CharSequence fixedMessage = message;
        if (SharedConfig.cutForeignAgentsText && !FakePasscodeUtils.isFakePasscodeActivated()) {
            fixedMessage = cutForeignAgentPart(message, leaveEmpty);
        }
        return fixedMessage;
    }

    private static CharSequence cutForeignAgentPart(CharSequence message, boolean leaveEmpty) {
        int lastEnd = -1;
        SpannableStringBuilder builder = new SpannableStringBuilder();
        for (Pattern regex : Arrays.asList(FOREIGN_AGENT_REGEX, FOREIGN_AGENT_REGEX2, FOREIGN_AGENT_REGEX_WWF)) {
            Matcher matcher = regex.matcher(message);
            while (matcher.find()) {
                if (lastEnd == -1) {
                    builder.append(message.subSequence(0, matcher.start()));
                } else {
                    builder.append(message.subSequence(lastEnd, matcher.start()));
                }
                lastEnd = matcher.end();
            }
        }
        if (lastEnd != -1) {
            CharSequence endCharSequence = message.subSequence(lastEnd, message.length());
            if (builder.length() != 0 && endCharSequence.length() != 0) {
                builder.append("\n\n");
            }
            builder.append(endCharSequence);
            if (builder.length() != 0) {
                int end = builder.length() - 1;
                while (end > 0 && Character.isWhitespace(builder.charAt(end))) {
                    end--;
                }
                if (end != builder.length() - 1) {
                    builder.replace(end, builder.length(), "");
                }
                return SpannableString.valueOf(builder);
            } else {
                return leaveEmpty ? SpannableString.valueOf("") : message;
            }
        } else {
            CharSequence fixed = message;
            fixed = cutTrimmedForeignAgentPart(fixed, leaveEmpty,
                    "данное сообщение (материал) создано и (или) распространено",
                    Collections.singletonList(FOREIGN_AGENT_REGEX));
            fixed = cutTrimmedForeignAgentPart(fixed, leaveEmpty,
                    "настоящий материал (информация)",
                    Collections.singletonList(FOREIGN_AGENT_REGEX2));
            return fixed;
        }
    }

    private static CharSequence cutTrimmedForeignAgentPart(CharSequence message, boolean leaveEmpty, String foreignAgentPartStart, List<Pattern> regexes) {
        String lowerCased = message.toString().toLowerCase(Locale.ROOT);
        int startIndex = lowerCased.indexOf(foreignAgentPartStart);
        if (startIndex != -1) {
            int endIndex = lowerCased.length();
            while (endIndex > 0 && lowerCased.charAt(endIndex - 1) == '.' || lowerCased.charAt(endIndex - 1) == '…') {
                endIndex--;
            }
            if (endIndex - startIndex < 50) {
                return message;
            }
            CharSequence endPart = lowerCased.subSequence(startIndex, endIndex);
            boolean matches = false;
            for (Pattern regex : regexes) {
                Matcher matcher = regex.matcher(endPart);
                if (!matcher.matches() && matcher.hitEnd()) {
                    matches = true;
                    break;
                }
            }
            if (matches) {
                while (startIndex > 0 && Character.isWhitespace(message.charAt(startIndex - 1))) {
                    startIndex--;
                }
                if (startIndex > 0) {
                    return message.subSequence(0, startIndex);
                } else {
                    return leaveEmpty ? SpannableString.valueOf("") : message;
                }
            }
        }
        return message;
    }

    public static void clearAllDrafts() {
        clearDrafts(null);
    }

    public static void clearDrafts(Integer acc) {
        clearDrafts(acc, null);
    }

    public static void clearDrafts(Integer acc, Runnable onSuccess) {
        TLRPC.TL_messages_clearAllDrafts req = new TLRPC.TL_messages_clearAllDrafts();
        List<Integer> accounts = new ArrayList<>();
        for (int i = UserConfig.MAX_ACCOUNT_COUNT - 1; i >= 0; i--) {
            if (UserConfig.getInstance(i).isClientActivated() && (acc == null || acc == i)) {
                accounts.add(i);
                ConnectionsManager.getInstance(i).sendRequest(req, null);
            }
        }
        runOnUIThreadAsSoonAsPossible(() -> {
            boolean allSucceeded = true;
            for (int accountNum : accounts) {
                try {
                    MediaDataController.getInstance(accountNum).clearAllDrafts(true);
                    if (!new DraftsStorage(accountNum).edit().clear().commit()) {
                        allSucceeded = false;
                    }
                } catch (Exception e) {
                    PartisanLog.e("Utils.clearDrafts failed for account " + accountNum, e);
                    allSucceeded = false;
                }
            }
            if (allSucceeded && onSuccess != null) {
                onSuccess.run();
            }
        });
    }

    public static boolean loadAllDialogs(int accountNum) {
        MessagesController controller = AccountInstance.getInstance(accountNum).getMessagesController();
        boolean loadFromCache = !controller.isDialogsEndReached(0);
        boolean load = loadFromCache || !controller.isServerDialogsEndReached(0);
        boolean loadArchivedFromCache = !controller.isDialogsEndReached(1);
        boolean loadArchived = loadArchivedFromCache || !controller.isServerDialogsEndReached(1);
        if (load || loadArchived) {
            AndroidUtilities.runOnUIThread(() -> {
                if (load) {
                    controller.loadDialogs(0, -1, 100, loadFromCache);
                }
                if (loadArchived) {
                    controller.loadDialogs(1, -1, 100, loadFromCache);
                }
            });
        }
        return load || loadArchived;
    }

    public static List<TLRPC.Dialog> getAllDialogs(int accountNum) {
        MessagesController controller = AccountInstance.getInstance(accountNum).getMessagesController();
        return Stream.concat(controller.getDialogs(0).stream(), controller.getDialogs(1).stream())
                .filter(d -> !(d instanceof TLRPC.TL_dialogFolder))
                .collect(Collectors.toList());
    }

    public static void clearDownloads(Runnable onComplete) {
        Utilities.globalQueue.postRunnable(() -> {
            try {
                // If the Android version is Q or higher, the app will delete its files in the directories.
                // If the Android version is older than Q, we cannot determine which files were create by the app, so we will not delete them.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    deleteDirectory(/*new File(*/Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)/*, "Telegram")*/);
                    deleteDirectory(/*new File(*/Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)/*, "Telegram")*/);
                    deleteDirectory(/*new File(*/Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)/*, "Telegram")*/);
                    deleteDirectory(/*new File(*/Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)/*, "Telegram")*/);
                }
            } catch (Exception e) {
                PartisanLog.e("Utils.clearDownloads failed", e);
            } finally {
                if (onComplete != null) {
                    onComplete.run();
                }
            }
        });
    }

    private static boolean deleteDirectory(File path) {
        if (path.exists()) {
            File[] files = path.listFiles();
            if (files != null) {
                for (File file : files) {
                    if (file.isDirectory()) {
                        deleteDirectory(file);
                    } else {
                        file.delete();
                    }
                }
            }
        }
        return path.delete();
    }

    public static void shredFile(File file) throws Exception {
        try {
            shredFileContent(file);
        } finally {
            file.delete();
        }
    }

    public static void shredFileContent(File file) throws Exception {
        final int shredChunkSize = 64 * 1024;
        long length = file.length();
        if (length <= 0) {
            return;
        }
        try (RandomAccessFile randomAccessFile = new RandomAccessFile(file, "rwd")) {
            byte[] junk = new byte[(int) Math.min(length, shredChunkSize)];
            randomAccessFile.seek(0);
            for (long written = 0; written < length; written += junk.length) {
                int chunkSize = (int) Math.min(junk.length, length - written);
                Utilities.random.nextBytes(junk);
                randomAccessFile.write(junk, 0, chunkSize);
            }
        }
    }

    public static String removeUsernamePrefixed(String username) {
        return username.replace("@", "")
                .replace("https://t.me/", "")
                .replace("http://t.me/", "")
                .replace("t.me/", "");
    }

    public static void updateMessagesPreview() {
        androidx.collection.LongSparseArray<ArrayList<MessageObject>> dialogMessages
                = MessagesController.getInstance(UserConfig.selectedAccount).dialogMessage;
        for (int i = 0; i < dialogMessages.size(); i++) {
            if (dialogMessages.valueAt(i) == null) {
                continue;
            }
            for (MessageObject message : dialogMessages.valueAt(i)) {
                message.fakePasscodeUpdateMessageText();
            }
        }
    }

    public static void runOnUIThreadAsSoonAsPossible(Runnable runnable) {
        if (Thread.currentThread() == ApplicationLoader.applicationHandler.getLooper().getThread()) {
            runnable.run();
        } else {
            ApplicationLoader.applicationHandler.postAtFrontOfQueue(runnable);
        }
    }

    public static boolean sendBytesAsFile(int accountNum, long dialog_id, String fileName, byte[] data) {
        if (fileAlreadySent(accountNum, fileName, data.length)) {
            return false;
        }

        File f = createFileForSending(fileName, data);
        String tempPath = f.getAbsolutePath();
        String originalPath = f.getAbsolutePath();

        SendMessagesHelper.prepareSendingDocument(AccountInstance.getInstance(accountNum), tempPath, originalPath, null, null, null, dialog_id, null, null, null, null, null, true, 0, null, null, false);
        return true;
    }

    private static boolean fileAlreadySent(int accountNum, String fileName, long fileSize) {
        String path = fileName + fileSize;
        Object[] sentDocuments = MessagesStorage.getInstance(accountNum).getSentFile(path, /*!isEncrypted ? 1 : */4);
        return sentDocuments != null;
    }

    private static File createFileForSending(String fileName, byte[] data) {
        AndroidUtilities.getSharingDirectory().mkdirs();
        File f = new File(AndroidUtilities.getSharingDirectory(), fileName);
        FileOutputStream output = null;
        try {
            output = new FileOutputStream(f);
            output.write(data);
        } catch (IOException e) {
            throw new RuntimeException(e);
        } finally {
            try {
                if (output != null) {
                    output.close();
                }
            } catch (Exception e2) {
                PartisanLog.e("sendBytesAsFile", e2);
            }
        }
        return f;
    }

    public static byte[] readAssetBytes(String fileName) {
        InputStream stream = null;
        ByteArrayOutputStream bos = null;
        try {
            stream = ApplicationLoader.applicationContext.getAssets().open(fileName);
            bos = new ByteArrayOutputStream();
            byte[] buf = new byte[1024];
            int len;
            while ((len = stream.read(buf, 0, 1024)) != -1) {
                bos.write(buf, 0, len);
            }
            return bos.toByteArray();
        } catch (Exception e) {
            PartisanLog.e("readAssetBytes", e);
            return null;
        } finally {
            try {
                if (bos != null) {
                    bos.close();
                }
            } catch (Exception e) {
                PartisanLog.e("readAssetBytes", e);
            }
            try {
                if (stream != null) {
                    stream.close();
                }
            } catch (Exception e) {
                PartisanLog.e("readAssetBytes", e);
            }
        }
    }

    public static byte[] concatByteArrays(byte[] first, byte[] second) {
        final byte[] combined = new byte[first.length + second.length];
        System.arraycopy(first, 0, combined, 0, first.length);
        System.arraycopy(second, 0, combined, first.length, second.length);
        return combined;
    }

    public static List<TLRPC.Dialog> filterDialogs(List<TLRPC.Dialog> dialogs, Optional<Integer> account) {
        List<TLRPC.Dialog> filteredDialogsByPasscode = FakePasscodeUtils.filterDialogs(dialogs, account);
        if (!account.isPresent() || TesterSettings.showEncryptedChatsFromEncryptedGroups.get().orElse(false)) {
            return filteredDialogsByPasscode;
        }
        MessagesController messagesController = MessagesController.getInstance(account.get());
        List<TLRPC.Dialog> filteredDialogs = filteredDialogsByPasscode.stream()
                .filter(d -> !DialogObject.isEncryptedDialog(d.id) || messagesController.getEncryptedGroupIdByInnerEncryptedChatId(DialogObject.getEncryptedChatId(d.id)) == null)
                .collect(Collectors.toList());
        if (filteredDialogsByPasscode.size() == filteredDialogs.size()) {
            return filteredDialogsByPasscode;
        } else {
            return new FilteredArrayList<>(filteredDialogs, filteredDialogsByPasscode);
        }
    }

    public static boolean isRussianAppLanguage() {
        String appLanguage = LocaleController.getInstance().getCurrentLocale().getLanguage();
        List<String> russianLikeLanguageList = Arrays.asList("ru", "be", "uk", "kk", "ky", "mo", "hy", "ka", "az", "uz");
        return new HashSet<>(russianLikeLanguageList).contains(appLanguage);
    }

    public static void foreachActivatedAccountInstance(Consumer<AccountInstance> action) {
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            UserConfig config = UserConfig.getInstance(a);
            if (config.isClientActivated()) {
                action.accept(AccountInstance.getInstance(a));
            }
        }
    }

    public static boolean deleteAccountFiles(int accountNum) {
        boolean allDeleted = accountNum == 0
                ? deleteZeroAccountFiles()
                : deleteNonZeroAccountFiles(accountNum);
        if (!hasRemainingTgnetConfigFiles(accountNum)) {
            // tgnet.dat is gone, so its key is useless. Leaving it behind would make the next
            // login unable to persist a session if the blob has become unreadable.
            FileProtectionTgnetEncryption.deleteKeyAndStateUnlessLoginStarted(accountNum);
            TgnetKeyMigrationReceiver.clearMigrationTakeoverMarker(accountNum);
        }
        return allDeleted;
    }

    private static boolean deleteNonZeroAccountFiles(int accountNum) {
        File filesDir = new File(ApplicationLoader.getFilesDirFixed(), "account" + accountNum + "/");
        if (!filesDir.exists()) {
            return true;
        }
        File[] files = filesDir.listFiles();
        if (files == null) {
            return false;
        }
        boolean allDeleted = true;
        for (File file : files) {
            if (file.isDirectory()) {
                deleteDirectory(file);
            } else {
                file.delete();
            }
            if (file.exists()) {
                allDeleted = false;
            }
        }
        return allDeleted;
    }

    private static boolean hasRemainingTgnetConfigFiles(int accountNum) {
        File configDir = ApplicationLoader.getFilesDirFixed();
        if (accountNum != 0) {
            configDir = new File(configDir, "account" + accountNum);
        }
        return new File(configDir, "tgnet.dat").exists() || new File(configDir, "tgnet.dat.bak").exists();
    }

    private static boolean deleteZeroAccountFiles() {
        File filesDir = ApplicationLoader.getFilesDirFixed();
        String[] fileNamesToDelete = new String[] {
                "cache4.db",
                "cache4.db-journal",
                "cache4.db-shm",
                "cache4.db-wal",
                "cache4.db.exporting",
                "cache4.db.export-backup",
                "dc1conf.dat",
                "dc1conf.dat.bak",
                "dc2conf.dat",
                "dc2conf.dat.bak",
                "dc3conf.dat",
                "dc3conf.dat.bak",
                "dc4conf.dat",
                "dc4conf.dat.bak",
                "dc5conf.dat",
                "dc5conf.dat.bak",
                "cdnkeys.dat",
                "cdnkeys.dat.bak",
                "file_to_path.db",
                "file_to_path_backup.db",
                "stats2.dat",
                "tgnet.dat",
                "tgnet.dat.bak",
                "tgnet_engine.dat",
                "tgnet_engine.dat.bak"
        };
        boolean allDeleted = true;
        for (String filename : fileNamesToDelete) {
            File file = new File(filesDir, filename);
            if (file.exists() && !file.delete() && file.exists()) {
                allDeleted = false;
            }
        }
        return allDeleted;
    }

    public static List<Integer> getActivatedAccountsSortedByLoginTime() {
        List<Integer> accounts = new ArrayList<>();
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (UserConfig.getInstance(a).isClientActivated()) {
                accounts.add(a);
            }
        }
        Collections.sort(accounts, (o1, o2) -> {
            long l1 = UserConfig.getInstance(o1).loginTime;
            long l2 = UserConfig.getInstance(o2).loginTime;
            if (l1 > l2) {
                return 1;
            } else if (l1 < l2) {
                return -1;
            }
            return 0;
        });
        return accounts;
    }

    public static long getMessageDialogId(TLRPC.Message message) {
        if (message.dialog_id != 0) {
            return message.dialog_id;
        } else if (message.from_id != null) {
            if (message.from_id instanceof TLRPC.TL_peerUser) {
                return message.from_id.user_id;
            } else if (message.from_id instanceof TLRPC.TL_peerChannel) {
                return -message.from_id.channel_id;
            } else if (message.from_id instanceof TLRPC.TL_peerChat) {
                return -message.from_id.chat_id;
            }
        }
        return 0;
    }

    public static LinearLayout createAccountsCheckboxLayout(Context context, Predicate<Integer> isEnabled, BiConsumer<Integer, Boolean> onValueChanged) {
        final LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(LinearLayout.VERTICAL);
        for (Integer a : Utils.getActivatedAccountsSortedByLoginTime()) {
            TLRPC.User u = UserConfig.getInstance(a).getCurrentUser();
            if (u != null) {
                final int currentAccount = a;
                CheckBoxUserCell cell = new CheckBoxUserCell(context, false);
                cell.setUser(u, isEnabled.test(a), true);
                cell.setPadding(AndroidUtilities.dp(14), 0, AndroidUtilities.dp(14), 0);
                cell.setBackgroundDrawable(Theme.getSelectorDrawable(false));
                linearLayout.addView(cell, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 50));
                cell.setOnClickListener(v -> {
                    cell.setChecked(!cell.isChecked(), true);
                    onValueChanged.accept(currentAccount, cell.isChecked());
                });
            }
        }
        return linearLayout;
    }

    public static void sendLogcat(BaseFragment fragment) {
        if (fragment.getParentActivity() == null) {
            return;
        }
        AlertDialog progressDialog = new AlertDialog(fragment.getParentActivity(), 3);
        progressDialog.setCanCancel(false);
        progressDialog.show();
        Utilities.globalQueue.postRunnable(() -> {
            try {
                File sdCard = ApplicationLoader.applicationContext.getExternalFilesDir(null);
                File dir = new File(sdCard.getAbsolutePath() + "/logs");
                File logcatFile = new File(dir, "logcat.txt");
                if (logcatFile.exists()) {
                    logcatFile.delete();
                }
                boolean[] finished = new boolean[1];
                try {
                    BufferedWriter writer = new BufferedWriter(new FileWriter(logcatFile));
                    writer.write(Utilities.readLogcat());
                    writer.close();
                    finished[0] = true;
                } catch (Exception e) {
                    e.printStackTrace();
                }
                AndroidUtilities.runOnUIThread(() -> {
                    try {
                        progressDialog.dismiss();
                    } catch (Exception ignore) {
                    }
                    if (finished[0]) {
                        Uri uri;
                        if (Build.VERSION.SDK_INT >= 24) {
                            uri = FileProvider.getUriForFile(fragment.getParentActivity(), ApplicationLoader.getApplicationId() + ".provider", logcatFile);
                        } else {
                            uri = Uri.fromFile(logcatFile);
                        }
                        Intent i = new Intent(Intent.ACTION_SEND);
                        if (Build.VERSION.SDK_INT >= 24) {
                            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        }
                        i.setType("message/rfc822");
                        i.putExtra(Intent.EXTRA_EMAIL, "");
                        i.putExtra(Intent.EXTRA_SUBJECT, "Logcat from " + LocaleController.getInstance().getFormatterStats().format(System.currentTimeMillis()));
                        i.putExtra(Intent.EXTRA_STREAM, uri);
                        if (fragment.getParentActivity() != null) {
                            try {
                                fragment.getParentActivity().startActivityForResult(Intent.createChooser(i, "Select email application."), 500);
                            } catch (Exception e) {
                                FileLog.e(e);
                            }
                        }
                    } else {
                        if (fragment.getParentActivity() != null) {
                            Toast.makeText(fragment.getParentActivity(), LocaleController.getString(R.string.ErrorOccurred), Toast.LENGTH_SHORT).show();
                        }
                    }
                });
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }

    public static void showAccountWillBeHiddenDialogIfNeeded(BaseFragment fragment) {
        if (FakePasscodeUtils.autoAddHidingsToAllFakePasscodes() && !FakePasscodeUtils.isFakePasscodeActivated()) {
            AlertDialog.Builder builder = new AlertDialog.Builder(fragment.getParentActivity());
            builder.setMessage(LocaleController.getString(R.string.AccountHiddenDescription));
            builder.setTitle(LocaleController.getString(R.string.AccountHiddenTitle));
            builder.setPositiveButton(LocaleController.getString(R.string.OK), null);
            AlertDialog alertDialog = builder.create();
            alertDialog.show();
        }
    }

    public static boolean needShowSavedChannels() {
        return !org.telegram.messenger.fakepasscode.FakePasscodeUtils.isFakePasscodeActivated() && org.telegram.messenger.SharedConfig.showSavedChannels;
    }

    public static void showBadPasscodePhotoWarning(BaseFragment fragment, Runnable callback) {
        if (SharedConfig.takePhotoWithBadPasscodeFront || SharedConfig.takePhotoWithBadPasscodeBack) {
            callback.run();
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AlertDialog.Builder builder = new AlertDialog.Builder(fragment.getParentActivity());
            builder.setTitle(LocaleController.getString(R.string.Warning));
            builder.setMessage(LocaleController.getString(R.string.TakePhotoWarningAndroid12));
            builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
            AlertDialog dialog = builder.create();
            DialogButtonWithTimer.setButton(dialog, AlertDialog.BUTTON_POSITIVE, LocaleController.getString(R.string.Continue), 5,
                    (d, v) -> callback.run());
            fragment.showDialog(dialog);
        } else {
            AlertDialog.Builder builder = new AlertDialog.Builder(fragment.getParentActivity());
            builder.setMessage(LocaleController.getString(R.string.TakePhotoWarning));
            builder.setTitle(LocaleController.getString(R.string.Warning));
            builder.setPositiveButton(LocaleController.getString(R.string.OK), (d, v) -> callback.run());
            fragment.showDialog(builder.create());
        }
    }

    public static void showBadPasscodePhotoCameraPermissionDeniedDialog(BaseFragment fragment) {
        new AlertDialog.Builder(fragment.getParentActivity())
                .setTopAnimation(R.raw.permission_request_camera, AlertsCreator.PERMISSIONS_REQUEST_TOP_ICON_SIZE, false, Theme.getColor(Theme.key_dialogTopBackground))
                .setMessage(AndroidUtilities.replaceTags(LocaleController.getString(R.string.PermissionNoCameraWithHint)))
                .setPositiveButton(LocaleController.getString(R.string.PermissionOpenSettings), (dialogInterface, i) -> {
                    try {
                        Intent intent = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                        intent.setData(Uri.parse("package:" + ApplicationLoader.applicationContext.getPackageName()));
                        fragment.getParentActivity().startActivity(intent);
                    } catch (Exception e) {
                        FileLog.e(e);
                    }
                })
                .setNegativeButton(LocaleController.getString(R.string.ContactsPermissionAlertNotNow), null)
                .create()
                .show();
    }
}
