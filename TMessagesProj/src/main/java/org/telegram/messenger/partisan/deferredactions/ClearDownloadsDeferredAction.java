package org.telegram.messenger.partisan.deferredactions;

import org.telegram.messenger.partisan.Utils;

public class ClearDownloadsDeferredAction extends DeferredAction {
    public ClearDownloadsDeferredAction() {
    }

    @Override
    public String getKey() {
        return "clear_downloads";
    }

    @Override
    public StartupPhase getStartupPhase() {
        return StartupPhase.AFTER_ACCOUNTS_INIT;
    }

    @Override
    public void execute(Runnable onComplete) {
        Utils.clearDownloads(onComplete);
    }
}
