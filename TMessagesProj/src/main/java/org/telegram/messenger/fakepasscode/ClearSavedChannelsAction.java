package org.telegram.messenger.fakepasscode;

import org.telegram.messenger.UserConfig;
import org.telegram.messenger.partisan.SavedChannelsController;

@FakePasscodeSerializer.ToggleSerialization
public class ClearSavedChannelsAction extends AccountAction {
    @Override
    public void execute(FakePasscode fakePasscode) {
        SavedChannelsController.getInstance(accountNum).resetAndClearCache();
        UserConfig userConfig = getUserConfig();
        userConfig.saveConfig(false);
    }
}
