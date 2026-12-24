package org.telegram.messenger.partisan.ui;

import static org.telegram.messenger.LocaleController.getString;

import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.partisan.SavedChannelsController;
import org.telegram.messenger.partisan.settings.PartisanTelegramSettings;
import org.telegram.messenger.partisan.ui.items.AbstractViewItem;
import org.telegram.messenger.partisan.ui.items.DescriptionItem;
import org.telegram.messenger.partisan.ui.items.ToggleItem;

public class SavedChannelsSettingsFragment extends PartisanBaseFragment {

    @Override
    protected String getTitle() {
        return getString(R.string.SavedChannels);
    }

    @Override
    protected AbstractViewItem[] createItems() {
        return new AbstractViewItem[]{
                new ToggleItem(this, getString(R.string.Enable),
                        () -> SharedConfig.showSavedChannels,
                        value -> {
                            DangerousSettingSwitcher switcher = new DangerousSettingSwitcher();
                            switcher.fragment = this;
                            switcher.value = SharedConfig.showSavedChannels;
                            switcher.setValue = v -> {
                                SharedConfig.showSavedChannels = v;
                                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.savedChannelsButtonStateChanged);
                            };
                            switcher.isChanged = SavedChannelsController::hasCustomSavedChannels;
                            switcher.dangerousActionTitle = getString(R.string.ClearSavedChannelsTitle);
                            switcher.positiveButtonText = getString(R.string.ClearButton);
                            switcher.negativeButtonText = getString(R.string.NotClear);
                            switcher.neutralButtonText = getString(R.string.Cancel);
                            switcher.dangerousAction = accountInstance -> {
                                SavedChannelsController.getInstance(accountInstance.getCurrentAccount()).resetAndClearCache();
                                accountInstance.getUserConfig().saveConfig(false);
                            };
                            switcher.onSettingChanged = () -> listAdapter.notifyItemRangeChanged(0, listAdapter.getItemCount());
                            switcher.switchSetting();
                        }),
                new DescriptionItem(this, getString(R.string.SavedChannelsSettingInfo)),
                new ToggleItem(this, getString(R.string.SavedChannelsInChatList),
                        PartisanTelegramSettings.savedChannelsShowInChatList::getOrDefault,
                        value -> {
                            PartisanTelegramSettings.savedChannelsShowInChatList.set(value);
                            NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.savedChannelsButtonStateChanged);
                        })
                        .addEnabledCondition(() -> SharedConfig.showSavedChannels),
                new DescriptionItem(this, getString(R.string.SavedChannelsInChatListInfo)),
                new ToggleItem(this, getString(R.string.SavedChannelsInSettings),
                        PartisanTelegramSettings.savedChannelsShowInSettings::getOrDefault,
                        value -> {
                            PartisanTelegramSettings.savedChannelsShowInSettings.set(value);
                            NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.savedChannelsButtonStateChanged);
                        })
                        .addEnabledCondition(() -> SharedConfig.showSavedChannels),
                new DescriptionItem(this, getString(R.string.SavedChannelsInSettingsInfo)),
                new ToggleItem(this, getString(R.string.SavedChannelsAsTab),
                        PartisanTelegramSettings.savedChannelsShowAsTab::getOrDefault,
                        value -> {
                            PartisanTelegramSettings.savedChannelsShowAsTab.set(value);
                            NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.savedChannelsButtonStateChanged);
                        })
                        .addEnabledCondition(() -> SharedConfig.showSavedChannels),
                new DescriptionItem(this, getString(R.string.SavedChannelsAsTabInfo)),
        };
    }
}
