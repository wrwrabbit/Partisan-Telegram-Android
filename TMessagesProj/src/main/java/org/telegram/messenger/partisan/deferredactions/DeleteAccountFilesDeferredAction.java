package org.telegram.messenger.partisan.deferredactions;

import android.content.SharedPreferences;
import android.util.Base64;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.partisan.PartisanLog;
import org.telegram.messenger.partisan.Utils;
import org.telegram.messenger.partisan.fileprotection.FileProtectionEncryptionKeyStore;
import org.telegram.messenger.partisan.fileprotection.FileProtectionEncryptionKeyStore.KeyType;
import org.telegram.messenger.partisan.fileprotection.FileProtectionTgnetEncryption;
import org.telegram.messenger.partisan.fileprotection.FileProtectionUtils;
import org.telegram.tgnet.SerializedData;
import org.telegram.tgnet.TLRPC;

import java.io.File;

public class DeleteAccountFilesDeferredAction extends DeferredAction {
    private static final long DELETE_DELAY_MS = 3000;
    private static final String[] DATABASE_FILE_NAMES = {
            "cache4.db",
            "cache4.db-journal",
            "cache4.db-shm",
            "cache4.db-wal",
            "cache4.db.exporting",
            "cache4.db.export-backup"
    };
    private static final Object[] ACCOUNT_LOCKS = createAccountLocks();
    private static final Runnable[] pendingDelayedRunnables = new Runnable[UserConfig.MAX_ACCOUNT_COUNT];

    public int accountNum;
    public long userId;

    public DeleteAccountFilesDeferredAction() {
    }

    public DeleteAccountFilesDeferredAction(int accountNum, long userId) {
        this.accountNum = accountNum;
        this.userId = userId;
    }

    private static Object[] createAccountLocks() {
        Object[] locks = new Object[UserConfig.MAX_ACCOUNT_COUNT];
        for (int i = 0; i < locks.length; i++) {
            locks[i] = new Object();
        }
        return locks;
    }

    public static String keyForAccount(int accountNum) {
        return "delete_account_files:" + accountNum;
    }

    public static void scheduleAfterLogout(int accountNum, long userId) {
        if (!isValidAccountNum(accountNum)) {
            return;
        }
        synchronized (ACCOUNT_LOCKS[accountNum]) {
            cancelScheduledRunnable(accountNum);
            DeleteAccountFilesDeferredAction action = new DeleteAccountFilesDeferredAction(accountNum, userId);
            DeferredActions.add(action);
            Runnable[] holder = new Runnable[1];
            holder[0] = () -> runDelayedDelete(accountNum, action, holder[0]);
            pendingDelayedRunnables[accountNum] = holder[0];
            Utilities.globalQueue.postRunnable(holder[0], DELETE_DELAY_MS);
        }
    }

    // Must run outside FileProtectionTgnetEncryption.class lock to preserve ACCOUNT_LOCKS -> FileProtectionTgnetEncryption order.
    public static void flushBeforeLoginIfPending(int accountNum) {
        if (!isValidAccountNum(accountNum)) {
            return;
        }
        synchronized (ACCOUNT_LOCKS[accountNum]) {
            cancelScheduledRunnable(accountNum);
            String key = keyForAccount(accountNum);
            if (DeferredActions.findPending(key) == null) {
                return;
            }
            if (!UserConfig.getInstance(accountNum).isClientActivated()
                    && !FileProtectionTgnetEncryption.isLoginInProgress(accountNum)) {
                deleteFilesAndKeys(accountNum);
            }
            DeferredActions.removeByKey(key);
        }
    }

    private static void runDelayedDelete(int accountNum, DeleteAccountFilesDeferredAction action, Runnable self) {
        synchronized (ACCOUNT_LOCKS[accountNum]) {
            if (pendingDelayedRunnables[accountNum] != self) {
                return;
            }
            pendingDelayedRunnables[accountNum] = null;
            if (FileProtectionUtils.isSlotInUse(accountNum)) {
                DeferredActions.remove(action);
                return;
            }
            if (deleteFilesAndKeys(accountNum)) {
                DeferredActions.remove(action);
            }
        }
    }

    private static void cancelScheduledRunnable(int accountNum) {
        Runnable existing = pendingDelayedRunnables[accountNum];
        if (existing != null) {
            Utilities.globalQueue.cancelRunnable(existing);
            pendingDelayedRunnables[accountNum] = null;
        }
    }

    @Override
    public String getKey() {
        return keyForAccount(accountNum);
    }

    @Override
    public StartupPhase getStartupPhase() {
        return StartupPhase.BEFORE_ACCOUNTS_INIT;
    }

    @Override
    public void execute(Runnable onComplete) {
        if (!isValidAccountNum(accountNum)) {
            onComplete.run();
            return;
        }
        synchronized (ACCOUNT_LOCKS[accountNum]) {
            if (FileProtectionTgnetEncryption.isLoginInProgress(accountNum)) {
                onComplete.run();
                return;
            }
            Long persistedUserId = readUserIdFromUserConfig(accountNum);
            if (persistedUserId != null) {
                if (userId == 0 || persistedUserId != userId) {
                    onComplete.run();
                    return;
                }
                clearUserConfig(accountNum);
            }
            if (deleteFilesAndKeys(accountNum)) {
                onComplete.run();
            }
        }
    }

    private static boolean deleteFilesAndKeys(int accountNum) {
        boolean allDeleted = Utils.deleteAccountFiles(accountNum);
        if (!hasRemainingDatabaseFiles(accountNum)) {
            FileProtectionEncryptionKeyStore.deleteKey(KeyType.DATABASE, accountNum);
        }
        return allDeleted;
    }

    private static boolean hasRemainingDatabaseFiles(int accountNum) {
        File dir = ApplicationLoader.getFilesDirFixed();
        if (accountNum != 0) {
            dir = new File(dir, "account" + accountNum);
        }
        if (!dir.exists()) {
            return false;
        }
        for (String name : DATABASE_FILE_NAMES) {
            if (new File(dir, name).exists()) {
                return true;
            }
        }
        return false;
    }

    // Reads raw prefs directly so UserConfig.loadConfig() doesn't cache a user we're about to clear.
    private static Long readUserIdFromUserConfig(int accountNum) {
        SharedPreferences preferences = UserConfig.getInstance(accountNum).getPreferences();
        String encoded = preferences.getString("user", null);
        if (encoded == null) {
            return null;
        }
        try {
            byte[] bytes = Base64.decode(encoded, Base64.DEFAULT);
            if (bytes == null) {
                return null;
            }
            SerializedData data = new SerializedData(bytes);
            TLRPC.User user = TLRPC.User.TLdeserialize(data, data.readInt32(false), false);
            data.cleanup();
            return user != null ? user.id : null;
        } catch (Exception e) {
            PartisanLog.e("DeleteAccountFilesDeferredAction: failed to read persisted user for account " + accountNum, e);
            return null;
        }
    }

    private static void clearUserConfig(int accountNum) {
        SharedPreferences zeroPrefs = UserConfig.getInstance(0).getPreferences();
        int previousSelectedAccount = zeroPrefs.getInt("selectedAccount", 0);
        UserConfig.getInstance(accountNum).getPreferences().edit().clear().commit();

        int firstRemainingAccount = -1;
        boolean previousSelectedStillActive = false;
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (UserConfig.getInstance(a).getPreferences().getString("user", null) != null) {
                if (firstRemainingAccount == -1) {
                    firstRemainingAccount = a;
                }
                if (a == previousSelectedAccount) {
                    previousSelectedStillActive = true;
                }
            }
        }
        if (firstRemainingAccount == -1) {
            // No accounts left: defer SharedConfig.clearConfig() instead of restoring global prefs.
            DeferredActions.markSharedConfigClearNeeded();
            return;
        }
        if (accountNum == 0) {
            // Account 0 shares "userconfing" with SharedConfig; rewrite SharedConfig keys back to disk.
            SharedConfig.saveConfig();
        }
        int nextSelectedAccount = previousSelectedStillActive ? previousSelectedAccount : firstRemainingAccount;
        if (accountNum == 0 || previousSelectedAccount != nextSelectedAccount) {
            zeroPrefs.edit().putInt("selectedAccount", nextSelectedAccount).commit();
        }
    }

    private static boolean isValidAccountNum(int accountNum) {
        return accountNum >= 0 && accountNum < UserConfig.MAX_ACCOUNT_COUNT;
    }
}
