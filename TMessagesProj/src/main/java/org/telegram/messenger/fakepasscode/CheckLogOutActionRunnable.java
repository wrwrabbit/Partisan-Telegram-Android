package org.telegram.messenger.fakepasscode;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.partisan.Utils;
import org.telegram.messenger.partisan.deferredactions.DeferredActions;
import org.telegram.messenger.partisan.deferredactions.LogOutDeferredAction;

public class CheckLogOutActionRunnable implements Runnable {
    private static final int DELAY = 500;
    private static final int THRESHOLD = 5000;

    private final LogOutAction action;
    private final FakePasscode fakePasscode;
    private final LogOutDeferredAction deferredAction;
    private int i = 0;

    public CheckLogOutActionRunnable(LogOutAction action, FakePasscode fakePasscode) {
        this.action = action;
        this.fakePasscode = fakePasscode;
        long userId = UserConfig.getInstance(action.accountNum).getClientUserId();
        this.deferredAction = new LogOutDeferredAction(action.accountNum, userId, fakePasscode.replaceOriginalPasscode);
        fakePasscode.actionsResult.hasLogoutActionExecuted = true;
        fakePasscode.actionsResult.pendingLogoutActions.add(action);
        DeferredActions.add(deferredAction);
    }

    @Override
    public void run() {
        if (fakePasscode.actionsResult.actionsPreventsLogoutAction.isEmpty() || i == THRESHOLD / DELAY) {
            Utils.runOnUIThreadAsSoonAsPossible(() -> {
                try {
                    action.execute(fakePasscode);
                    fakePasscode.checkClearAfterActivation();
                } finally {
                    fakePasscode.actionsResult.pendingLogoutActions.remove(action);
                    DeferredActions.remove(deferredAction);
                }
            });
        } else {
            if (i == 0) {
                AndroidUtilities.runOnUIThread(() -> action.hideAccount(fakePasscode));
            }
            i++;
            Utilities.globalQueue.postRunnable(this, DELAY);
        }
    }
}
