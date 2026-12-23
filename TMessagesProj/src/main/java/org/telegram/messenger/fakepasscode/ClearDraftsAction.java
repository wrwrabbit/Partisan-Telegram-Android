package org.telegram.messenger.fakepasscode;

import org.telegram.messenger.UserConfig;
import org.telegram.messenger.partisan.deferredactions.ClearDraftsDeferredAction;
import org.telegram.messenger.partisan.deferredactions.DeferredActions;

@FakePasscodeSerializer.ToggleSerialization
public class ClearDraftsAction extends AccountAction {
    @Override
    public void execute(FakePasscode fakePasscode) {
        UserConfig userConfig = UserConfig.getInstance(accountNum);
        if (userConfig.isClientActivated()) {
            DeferredActions.addAndRun(new ClearDraftsDeferredAction(accountNum, userConfig.getClientUserId()));
        }
    }
}
