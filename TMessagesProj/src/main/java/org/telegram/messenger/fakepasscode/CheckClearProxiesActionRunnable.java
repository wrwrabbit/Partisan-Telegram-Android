package org.telegram.messenger.fakepasscode;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.partisan.Utils;
import org.telegram.messenger.partisan.deferredactions.ClearProxiesDeferredAction;
import org.telegram.messenger.partisan.deferredactions.DeferredActions;

public class CheckClearProxiesActionRunnable implements Runnable {
    private static final int DELAY = 500;
    private static final int THRESHOLD = 5000;
    private static final int LOGOUT_WAIT_CAP = 6000;
    public static final int LOGOUT_GRACE_PERIOD_MS = 2000;

    private final FakePasscode fakePasscode;
    private final ClearProxiesDeferredAction deferredAction;
    private int i = 0;

    public CheckClearProxiesActionRunnable(FakePasscode fakePasscode) {
        this.fakePasscode = fakePasscode;
        this.deferredAction = new ClearProxiesDeferredAction(fakePasscode.actionsResult.hasLogoutActionExecuted);
        DeferredActions.add(deferredAction);
        AndroidUtilities.runOnUIThread(() ->
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.proxySettingsChanged));
    }

    @Override
    public void run() {
        boolean actionsBlocking = !fakePasscode.actionsResult.actionsPreventsLogoutAction.isEmpty()
                && i < THRESHOLD / DELAY;
        boolean logoutPending = !fakePasscode.actionsResult.pendingLogoutActions.isEmpty()
                && i < LOGOUT_WAIT_CAP / DELAY;
        if (actionsBlocking || logoutPending) {
            i++;
            Utilities.globalQueue.postRunnable(this, DELAY);
        } else if (fakePasscode.actionsResult.hasLogoutActionExecuted) {
            AndroidUtilities.runOnUIThread(this::finishClearProxies, LOGOUT_GRACE_PERIOD_MS);
        } else {
            Utils.runOnUIThreadAsSoonAsPossible(this::finishClearProxies);
        }
    }

    private void finishClearProxies() {
        try {
            ClearProxiesAction.clearProxies();
        } finally {
            DeferredActions.remove(deferredAction);
        }
    }
}
