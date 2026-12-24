package org.telegram.messenger.fakepasscode;

import org.telegram.messenger.partisan.deferredactions.ClearDownloadsDeferredAction;
import org.telegram.messenger.partisan.deferredactions.DeferredActions;

@FakePasscodeSerializer.EnabledSerialization
public class ClearDownloadsAction implements Action {
    public boolean enabled = false;

    @Override
    public void execute(FakePasscode fakePasscode) {
        if (enabled) {
            DeferredActions.addAndRun(new ClearDownloadsDeferredAction());
        }
    }
}
