package org.telegram.messenger.partisan.deferredactions;

import org.telegram.messenger.UserConfig;
import org.telegram.messenger.partisan.Utils;

public class ClearDraftsDeferredAction extends DeferredAction {
    public int accountNum;
    public long userId;

    public ClearDraftsDeferredAction() {
    }

    public ClearDraftsDeferredAction(int accountNum, long userId) {
        this.accountNum = accountNum;
        this.userId = userId;
    }

    @Override
    public String getKey() {
        return "clear_drafts:" + accountNum + ":" + userId;
    }

    @Override
    public StartupPhase getStartupPhase() {
        return StartupPhase.AFTER_ACCOUNTS_INIT;
    }

    @Override
    public void execute(Runnable onComplete) {
        if (needClear()) {
            Utils.clearDrafts(accountNum, onComplete);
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
}
