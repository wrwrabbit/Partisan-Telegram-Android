package org.telegram.messenger.partisan.deferredactions;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.partisan.PartisanLog;

public class ClearSearchHistoryDeferredAction extends DeferredAction {
    public int accountNum;
    public long userId;

    public ClearSearchHistoryDeferredAction() {
    }

    public ClearSearchHistoryDeferredAction(int accountNum, long userId) {
        this.accountNum = accountNum;
        this.userId = userId;
    }

    @Override
    public String getKey() {
        return "clear_search_history:" + accountNum + ":" + userId;
    }

    @Override
    public StartupPhase getStartupPhase() {
        return StartupPhase.AFTER_ACCOUNTS_INIT;
    }

    @Override
    public void execute(Runnable onComplete) {
        if (needClear()) {
            clearSearchHistory(onComplete);
        } else {
            onComplete.run();
        }
    }

    private boolean needClear() {
        if (accountNum < 0 || accountNum >= UserConfig.MAX_ACCOUNT_COUNT) {
            return false;
        }
        UserConfig userConfig = UserConfig.getInstance(accountNum);
        return userConfig.isClientActivated() && (userId == 0 || userConfig.getClientUserId() == userId);
    }

    private void clearSearchHistory(Runnable onComplete) {
        MessagesStorage.getInstance(accountNum).getStorageQueue().postRunnable(() -> {
            try {
                try {
                    MessagesStorage.getInstance(accountNum).getDatabase().executeFast("DELETE FROM hashtag_recent_v2 WHERE 1").stepThis().dispose();
                } catch (Exception ignored) {
                }
                try {
                    MessagesStorage.getInstance(accountNum).getDatabase().executeFast("DELETE FROM search_recent WHERE 1").stepThis().dispose();
                } catch (Exception ignored) {
                }
                AndroidUtilities.runOnUIThread(() -> {
                    try {
                        NotificationCenter.getInstance(accountNum).postNotificationName(NotificationCenter.searchCleared);
                        MediaDataController.getInstance(accountNum).clearTopPeers();
                    } finally {
                        onComplete.run();
                    }
                });
            } catch (Exception e) {
                PartisanLog.e("ClearSearchHistoryDeferredAction: failed for account " + accountNum, e);
                onComplete.run();
            }
        });
    }
}
