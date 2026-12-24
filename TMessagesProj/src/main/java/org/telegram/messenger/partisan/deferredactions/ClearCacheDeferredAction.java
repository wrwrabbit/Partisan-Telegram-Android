package org.telegram.messenger.partisan.deferredactions;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.partisan.Utils;

public class ClearCacheDeferredAction extends DeferredAction {
    public ClearCacheDeferredAction() {
    }

    @Override
    public String getKey() {
        return "clear_cache";
    }

    @Override
    public StartupPhase getStartupPhase() {
        return StartupPhase.AFTER_ACCOUNTS_INIT;
    }

    @Override
    public void execute(Runnable onComplete) {
        Utils.clearCache(ApplicationLoader.applicationContext, onComplete);
    }
}
