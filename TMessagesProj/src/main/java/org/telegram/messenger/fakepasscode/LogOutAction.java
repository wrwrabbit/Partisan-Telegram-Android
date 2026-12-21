package org.telegram.messenger.fakepasscode;

import org.telegram.messenger.AccountInstance;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.fakepasscode.results.HideAccountResult;

@FakePasscodeSerializer.ToggleSerialization
public class LogOutAction extends AccountAction {
    private static final int WAIT_TIME = 0;

    public LogOutAction() {}

    public LogOutAction(int accountNum) {
        this.accountNum = accountNum;
    }

    @Override
    public void execute(FakePasscode fakePasscode) {
        boolean wasHidden = fakePasscode.actionsResult != null && fakePasscode.actionsResult.isHideAccount(accountNum, false);
        if (wasHidden) {
            fakePasscode.actionsResult.unhideAccount(accountNum);
        }
        executeLogOut(accountNum, 0, fakePasscode.replaceOriginalPasscode, wasHidden);
    }

    public static void executeLogOut(int accountNum, long expectedUserId, boolean removeFromOtherPasscodes) {
        executeLogOut(accountNum, expectedUserId, removeFromOtherPasscodes, false);
    }

    private static void executeLogOut(int accountNum, long expectedUserId, boolean removeFromOtherPasscodes, boolean unhidLocally) {
        if (accountNum < 0 || accountNum >= UserConfig.MAX_ACCOUNT_COUNT) {
            return;
        }
        UserConfig userConfig = UserConfig.getInstance(accountNum);
        boolean matchesExpectedUser = expectedUserId == 0 || userConfig.getClientUserId() == expectedUserId;
        if (userConfig.isClientActivated() && !matchesExpectedUser) {
            return;
        }
        unhideAccountInStoredResults(accountNum, unhidLocally);
        if (userConfig.isClientActivated()) {
            MessagesController.getInstance(accountNum).performLogout(1);
        }
        if (removeFromOtherPasscodes) {
            removeAccountFromOtherPasscodes(accountNum);
        }
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.appDidLogoutByAction, accountNum);
    }

    private static void unhideAccountInStoredResults(int accountNum, boolean unhidLocally) {
        boolean changed = unhidLocally;
        FakePasscode activated = FakePasscodeUtils.getActivatedFakePasscode();
        if (activated != null && activated.actionsResult != null && activated.actionsResult.isHideAccount(accountNum, false)) {
            activated.actionsResult.unhideAccount(accountNum);
            changed = true;
        }
        if (SharedConfig.fakePasscodeActionsResult != null && SharedConfig.fakePasscodeActionsResult.isHideAccount(accountNum, false)) {
            SharedConfig.fakePasscodeActionsResult.unhideAccount(accountNum);
            changed = true;
        }
        if (changed) {
            SharedConfig.saveConfig();
        }
    }

    private static void removeAccountFromOtherPasscodes(int accountNum) {
        for (FakePasscode fakePasscode : SharedConfig.fakePasscodes) {
            fakePasscode.removeAccountActions(accountNum);
        }
        SharedConfig.saveConfig();
    }

    public void hideAccount(FakePasscode fakePasscode) {
        fakePasscode.actionsResult.addHideAccountResult(new HideAccountResult(accountNum, true));
        SharedConfig.saveConfig();
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.accountHidingChanged);
        AccountInstance.getInstance(accountNum).getNotificationsController().removeAllNotifications();
    }
}
