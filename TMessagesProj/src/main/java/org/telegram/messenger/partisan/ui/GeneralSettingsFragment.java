package org.telegram.messenger.partisan.ui;

import static org.telegram.messenger.LocaleController.getString;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.fakepasscode.FakePasscodeUtils;
import org.telegram.messenger.partisan.appmigration.AppMigrationActivity;
import org.telegram.messenger.partisan.appmigration.AppMigrator;
import org.telegram.messenger.partisan.appmigration.AppMigratorPreferences;
import org.telegram.messenger.partisan.fileprotection.FileProtectionActivity;
import org.telegram.messenger.partisan.fileprotection.FileProtectionUtils;
import org.telegram.messenger.partisan.settings.PartisanTelegramSettings;
import org.telegram.messenger.partisan.ui.items.AbstractViewItem;
import org.telegram.messenger.partisan.ui.items.ButtonItem;
import org.telegram.messenger.partisan.ui.items.DescriptionItem;
import org.telegram.messenger.partisan.ui.items.ToggleItem;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.LauncherIconController;
import org.telegram.ui.SecurityIssuesFragment;

public class GeneralSettingsFragment extends PartisanBaseFragment {

    @Override
    protected String getTitle() {
        return getString(R.string.PartisanGeneralSettings);
    }

    @Override
    protected AbstractViewItem[] createItems() {
        return new AbstractViewItem[]{
                new ButtonItem(this,
                        getString(R.string.TransferDataToAnotherPtgButton),
                        v -> presentFragment(new AppMigrationActivity()))
                        .addCondition(GeneralSettingsFragment::canTransferDataToOtherPtg),
                new ButtonItem(this,
                        getString(R.string.CancelDataTransfer),
                        v -> AppMigrationActivity.showCancelWarningIfNeeded(this, this::cancelMigration))
                        .addCondition(AppMigrator::isMigrationStarted),
                new DescriptionItem(this, getString(R.string.TransferDataToOtherPtgInfo))
                        .addCondition(GeneralSettingsFragment::canTransferDataToOtherPtg),
                new ButtonItem(this,
                        getString(R.string.OnScreenLockActionTitle),
                        OnScreenLockActionFragment::getSelectedActionName,
                        v -> presentFragment(new OnScreenLockActionFragment()))
                        .withEllipsizeValue(),
                new DescriptionItem(this, getString(R.string.OnScreenLockActionsSummaryInfo)),
                new ToggleItem(this,
                        getString(R.string.ClearCacheOnLock),
                        () -> SharedConfig.clearCacheOnLock,
                        newValue -> {
                            SharedConfig.clearCacheOnLock = newValue;
                            SharedConfig.saveConfig();
                        }),
                new DescriptionItem(this, getString(R.string.ClearCacheOnLockInfo)),
                new ButtonItem(this,
                        getString(R.string.FileProtection),
                        () -> FileProtectionUtils.fileProtectionEnabledForAnyAccount()
                                ? getString(R.string.PasswordOn)
                                : getString(R.string.PasswordOff),
                        v -> presentFragment(new FileProtectionActivity())),
                new DescriptionItem(this, getString(R.string.FileProtectionInfo)),
                new ButtonItem(this,
                        getString(R.string.SecurityIssuesTitle),
                        () -> String.valueOf(getUserConfig().getActiveSecurityIssues().size()),
                        v -> presentFragment(new SecurityIssuesFragment())),
                new DescriptionItem(this, getString(R.string.SecurityIssuesInfo)),
                new ToggleItem(this,
                        getString(R.string.AllowScreenshots),
                        () -> SharedConfig.allowScreenCapture,
                        this::setAllowScreenCapture)
                        .addCondition(SharedConfig::passcodeEnabled),
                new DescriptionItem(this, getString(R.string.ScreenCaptureInfo))
                        .addCondition(SharedConfig::passcodeEnabled),
                new ToggleItem(this,
                        getString(R.string.MarketIcons),
                        () -> SharedConfig.marketIcons,
                        newValue -> LauncherIconController.toggleMarketIcons())
                        .addCondition(ApplicationLoader::isRealBuildStandaloneBuild),
                new DescriptionItem(this, getString(R.string.MarketIconsInfo))
                        .addCondition(ApplicationLoader::isRealBuildStandaloneBuild),
                new ToggleItem(this,
                        getString(R.string.ShowVersion),
                        () -> SharedConfig.showVersion,
                        newValue -> {
                            SharedConfig.showVersion = newValue;
                            SharedConfig.saveConfig();
                        }),
                new DescriptionItem(this, getString(R.string.ShowVersionInfo)),
                new ToggleItem(this,
                        getString(R.string.ShowNewsTab),
                        () -> PartisanTelegramSettings.showNewsTab.get().orElse(true),
                        newValue -> {
                            PartisanTelegramSettings.showNewsTab.set(newValue);
                            NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.newsTabStateChanged);
                        })
                        .addCondition(GeneralSettingsFragment::isNewsFeedAvailableForAnyAccount),
                new DescriptionItem(this, getString(R.string.ShowNewsTabInfo))
                        .addCondition(GeneralSettingsFragment::isNewsFeedAvailableForAnyAccount),
        };
    }

    private void setAllowScreenCapture(boolean allow) {
        SharedConfig.allowScreenCapture = allow;
        SharedConfig.saveConfig();
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.didSetPasscode, false);
        if (!allow) {
            AlertsCreator.showSimpleAlert(this, getString(R.string.ScreenCaptureAlert));
        }
    }

    private void cancelMigration() {
        AppMigrator.cancelMigration(getContext());
        listAdapter.updateRows();
        listAdapter.notifyDataSetChanged();
    }

    private static boolean canTransferDataToOtherPtg() {
        return AppMigrator.isNewerPtgInstalled(ApplicationLoader.applicationContext, false)
                || AppMigratorPreferences.isMigrationToMaskedPtg();
    }

    private static boolean isNewsFeedAvailableForAnyAccount() {
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (UserConfig.getInstance(a).isClientActivated()
                    && !FakePasscodeUtils.isHideAccount(a)
                    && MessagesController.getInstance(a).isNewsFeedAllowedByServer()) {
                return true;
            }
        }
        return false;
    }
}
