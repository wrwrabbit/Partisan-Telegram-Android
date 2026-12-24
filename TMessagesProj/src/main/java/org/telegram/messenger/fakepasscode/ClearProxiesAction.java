package org.telegram.messenger.fakepasscode;

import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.SharedConfig;

import java.util.ArrayList;
import java.util.List;

@FakePasscodeSerializer.EnabledSerialization
public class ClearProxiesAction implements Action {
    public boolean enabled = false;

    @Override
    public void execute(FakePasscode fakePasscode) {
        if (!enabled) {
            return;
        }
        boolean needDefer = !fakePasscode.actionsResult.actionsPreventsLogoutAction.isEmpty()
                || !fakePasscode.actionsResult.pendingLogoutActions.isEmpty()
                || fakePasscode.actionsResult.hasLogoutActionExecuted;
        if (needDefer) {
            new CheckClearProxiesActionRunnable(fakePasscode).run();
        } else {
            clearProxies();
        }
    }

    public static void clearProxies() {
        SharedConfig.loadProxyList();
        List<SharedConfig.ProxyInfo> proxies = new ArrayList<>(SharedConfig.proxyList);
        for (SharedConfig.ProxyInfo proxy : proxies) {
            SharedConfig.deleteProxy(proxy);
        }
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.proxySettingsChanged);
    }
}