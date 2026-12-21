package org.telegram.messenger.partisan.fileprotection;

import org.telegram.messenger.UserConfig;
import org.telegram.messenger.fakepasscode.FakePasscodeUtils;

public class FileProtectionUtils {
    public static boolean shouldEncryptDatabase(int account) {
        return isDatabaseEncryptionEnabledInSettings(account) && isSlotInUse(account);
    }

    static boolean isDatabaseEncryptionEnabledInSettings(int account) {
        return FileProtectionSettings.encryptDatabase.get().orElse(true) && fileProtectionEnabledForAccount(account);
    }

    static boolean shouldDecryptExistingDatabase(int account) {
        return isSlotInUse(account) && !isDatabaseEncryptionEnabledInSettings(account);
    }

    static boolean shouldKeepExistingTgnetEncrypted(int account) {
        return !isSlotInUse(account) || isAuthTokenEncryptionEnabledInSettings(account);
    }

    public static boolean shouldKeepChatPrefsInMemoryOnly(int account) {
        if (shouldEncryptDatabase(account)) {
            return true;
        }
        if (!FileProtectionSettings.storeDataInMemoryOnly.get().orElse(true)
                || !FileProtectionSettings.storeChatsInMemoryOnly.get().orElse(true)) {
            return false;
        }
        if (FakePasscodeUtils.isFakePasscodeActivated()
                && !FileProtectionSettings.fileProtectionWorksWhenFakePasscodeActivated.get().orElse(true)) {
            return false;
        }
        return fileProtectionEnabledForAccount(account);
    }

    public static boolean shouldEncryptAuthToken(int account) {
        return isAuthTokenEncryptionEnabledInSettings(account) && isSlotInUse(account);
    }

    static boolean isAuthTokenEncryptionEnabledInSettings(int account) {
        return FileProtectionSettings.encryptAuthToken.get().orElse(true) && fileProtectionEnabledForAccount(account);
    }

    public static boolean isSlotInUse(int account) {
        UserConfig userConfig = UserConfig.getInstance(account);
        userConfig.loadConfig();
        return userConfig.isClientActivated() || FileProtectionTgnetEncryption.isLoginInProgress(account);
    }

    public static boolean fileProtectionEnabledForAccount(int account) {
        if (FileProtectionSettings.fileProtectionForAllAccountsEnabled.get().orElse(true)) {
            return true;
        }
        UserConfig userConfig = UserConfig.getInstance(account);
        if (userConfig.isConfigLoaded()) {
            return userConfig.fileProtectionEnabled;
        } else {
            return userConfig.getPreferences().getBoolean("fileProtectionEnabled", false);
        }
    }

    public static boolean fileProtectionEnabledForAnyAccount() {
        return anyProtectionFeatureEnabled() && getAccountsWithFileProtectionCount() > 0;
    }

    private static boolean anyProtectionFeatureEnabled() {
        return FileProtectionSettings.storeDataInMemoryOnly.get().orElse(true)
                || FileProtectionSettings.encryptDatabase.get().orElse(true)
                || FileProtectionSettings.encryptAuthToken.get().orElse(true);
    }

    private static int getAccountsWithFileProtectionCount() {
        if (FileProtectionSettings.fileProtectionForAllAccountsEnabled.get().orElse(true)) {
            return UserConfig.getActivatedAccountsCount();
        }
        int count = 0;
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            UserConfig config = UserConfig.getInstance(a);
            if (config.isClientActivated() && config.fileProtectionEnabled) {
                count++;
            }
        }
        return count;
    }
}
