package org.telegram.messenger.partisan.deferredactions;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.fakepasscode.CheckClearProxiesActionRunnable;
import org.telegram.messenger.fakepasscode.ClearProxiesAction;
import org.telegram.messenger.partisan.PartisanLog;
import org.telegram.messenger.partisan.Utils;

public class ClearProxiesDeferredAction extends DeferredAction {
    public static final String KEY = "clear_proxies";

    public boolean waitForLogoutGrace;

    public ClearProxiesDeferredAction() {
    }

    public ClearProxiesDeferredAction(boolean waitForLogoutGrace) {
        this.waitForLogoutGrace = waitForLogoutGrace;
    }

    @Override
    public String getKey() {
        return KEY;
    }

    @Override
    public StartupPhase getStartupPhase() {
        return StartupPhase.AFTER_ACCOUNTS_INIT;
    }

    @Override
    public void execute(Runnable onComplete) {
        Runnable clearTask = () -> {
            try {
                ClearProxiesAction.clearProxies();
            } catch (Exception e) {
                PartisanLog.e("ClearProxiesDeferredAction: failed to clear proxies", e);
            } finally {
                onComplete.run();
            }
        };
        if (waitForLogoutGrace) {
            AndroidUtilities.runOnUIThread(clearTask, CheckClearProxiesActionRunnable.LOGOUT_GRACE_PERIOD_MS);
        } else {
            Utils.runOnUIThreadAsSoonAsPossible(clearTask);
        }
    }
}
