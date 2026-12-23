package org.telegram.messenger.fakepasscode;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import org.telegram.messenger.UserConfig;
import org.telegram.messenger.partisan.deferredactions.ClearSearchHistoryDeferredAction;
import org.telegram.messenger.partisan.deferredactions.DeferredActions;

@FakePasscodeSerializer.ToggleSerialization
@JsonIgnoreProperties(ignoreUnknown=true)
public class ClearSearchHistoryAction extends AccountAction {
    @Override
    public void execute(FakePasscode fakePasscode) {
        UserConfig userConfig = UserConfig.getInstance(accountNum);
        if (userConfig.isClientActivated()) {
            DeferredActions.addAndRun(new ClearSearchHistoryDeferredAction(accountNum, userConfig.getClientUserId()));
        }
    }
}
