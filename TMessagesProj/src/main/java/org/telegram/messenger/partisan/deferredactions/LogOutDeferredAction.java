package org.telegram.messenger.partisan.deferredactions;

import org.telegram.messenger.fakepasscode.LogOutAction;
import org.telegram.messenger.partisan.PartisanLog;

public class LogOutDeferredAction extends DeferredAction {
    public int accountNum;
    public long userId;
    public boolean removeFromOtherPasscodes;

    public LogOutDeferredAction() {
    }

    public LogOutDeferredAction(int accountNum, long userId, boolean removeFromOtherPasscodes) {
        this.accountNum = accountNum;
        this.userId = userId;
        this.removeFromOtherPasscodes = removeFromOtherPasscodes;
    }

    @Override
    public String getKey() {
        return "logout:" + accountNum + ":" + userId;
    }

    @Override
    public StartupPhase getStartupPhase() {
        return StartupPhase.AFTER_ACCOUNTS_INIT;
    }

    @Override
    public void execute(Runnable onComplete) {
        try {
            LogOutAction.executeLogOut(accountNum, userId, removeFromOtherPasscodes);
        } catch (Exception e) {
            PartisanLog.e("LogOutDeferredAction: failed to log out account " + accountNum, e);
        } finally {
            onComplete.run();
        }
    }
}
