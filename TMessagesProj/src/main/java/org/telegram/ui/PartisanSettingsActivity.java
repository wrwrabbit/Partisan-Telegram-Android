package org.telegram.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.partisan.HtmlMessageBlocker;
import org.telegram.messenger.partisan.fileprotection.FileProtectionActivity;
import org.telegram.messenger.partisan.fileprotection.FileProtectionUtils;
import org.telegram.messenger.partisan.Utils;
import org.telegram.messenger.partisan.appmigration.AppMigrationActivity;
import org.telegram.messenger.partisan.appmigration.AppMigrator;
import org.telegram.messenger.partisan.appmigration.AppMigratorPreferences;
import org.telegram.messenger.partisan.settings.PartisanTelegramSettings;
import org.telegram.messenger.partisan.ui.DangerousSettingSwitcher;
import org.telegram.messenger.partisan.ui.GeneralSettingsFragment;
import org.telegram.messenger.partisan.ui.OnScreenLockActionFragment;
import org.telegram.messenger.partisan.ui.PartisanTelegramSettingsLocationFragment;
import org.telegram.messenger.partisan.verification.VerificationRepository;
import org.telegram.messenger.partisan.verification.VerificationStorage;
import org.telegram.messenger.partisan.verification.VerificationUtils;
import org.telegram.messenger.partisan.voicechange.VoiceChangeSettings;
import org.telegram.messenger.partisan.voicechange.VoiceChangeSettingsFragment;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeDescription;
import org.telegram.ui.Cells.NotificationsCheckCell;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Cells.TextSettingsCell;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;

import java.util.ArrayList;
import java.util.List;

public class PartisanSettingsActivity extends BaseFragment {

    private ListAdapter listAdapter;
    private RecyclerListView listView;

    private int rowCount;

    private int versionRow;
    private int versionDetailRow;
    private int idRow;
    private int idDetailRow;
    private int disableAvatarRow;
    private int disableAvatarDetailRow;
    private int renameChatRow;
    private int renameChatDetailRow;
    private int deleteMyMessagesRow;
    private int deleteMyMessagesDetailRow;
    private int deleteAfterReadRow;
    private int deleteAfterReadDetailRow;
    private int savedChannelsRow;
    private int savedChannelsDetailRow;
    private int reactionsRow;
    private int reactionsDetailRow;
    private int foreignAgentsRow;
    private int foreignAgentsDetailRow;
    private int onScreenLockActionRow;
    private int onScreenLockActionDetailRow;
    private int showCallButtonRow;
    private int showCallButtonDetailRow;
    private int isDeleteMessagesForAllByDefaultRow;
    private int isDeleteMessagesForAllByDefaultDetailRow;
    private int marketIconsRow;
    private int marketIconsDetailRow;
    private int verifiedRow;
    private int verifiedDetailRow;
    private int confirmDangerousActionRow;
    private int confirmDangerousActionDetailRow;
    private int fileProtectionRow;
    private int fileProtectionDetailRow;
    private int voiceChangeRow;
    private int voiceChangeDetailRow;
    private int transferDataToOtherPtgRow;
    private int transferDataToOtherPtgDetailRow;
    private int partisanTelegramSettingsPositionRow;
    private int partisanTelegramSettingsPositionDetailRow;
    private int clearCacheOnLockRow;
    private int clearCacheOnLockDetailRow;
    private int protectPtelegramSettingsRow;
    private int protectPtelegramSettingsDetailRow;
    private int blockHtmlMessagesRow;
    private int blockHtmlMessagesDetailRow;
    private int partisanUnsupportedMediaRow;
    private int partisanUnsupportedMediaDetailRow;
    private int showNewsTabRow;
    private int showNewsTabDetailRow;

    private final boolean ptelegramSettingsMode;

    public PartisanSettingsActivity() {
        this(false);
    }

    public PartisanSettingsActivity(boolean ptelegramSettingsMode) {
        super();
        this.ptelegramSettingsMode = ptelegramSettingsMode;
    }

    @Override
    public boolean onFragmentCreate() {
        super.onFragmentCreate();
        updateRows();
        return true;
    }

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(false);
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });

        fragmentView = new FrameLayout(context);
        FrameLayout frameLayout = (FrameLayout) fragmentView;

        actionBar.setTitle(LocaleController.getString(ptelegramSettingsMode ? R.string.OtherSettings : R.string.PartisanSettings));
        frameLayout.setTag(Theme.key_windowBackgroundGray);
        frameLayout.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
        listView = new RecyclerListView(context);
        listView.setSections();
        actionBar.setAdaptiveBackground(listView);
        listView.setLayoutManager(new LinearLayoutManager(context, LinearLayoutManager.VERTICAL, false) {
            @Override
            public boolean supportsPredictiveItemAnimations() {
                return false;
            }
        });
        listView.setVerticalScrollBarEnabled(false);
        listView.setItemAnimator(null);
        listView.setLayoutAnimation(null);
        frameLayout.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        listView.setAdapter(listAdapter = new ListAdapter(context));
        listView.setOnItemClickListener((view, position, x, y) -> {
            if (!view.isEnabled()) {
                return;
            }
            if (position == versionRow) {
                SharedConfig.showVersion = !SharedConfig.showVersion;
                SharedConfig.saveConfig();
                ((TextCheckCell) view).setChecked(SharedConfig.showVersion);
            } else if (position == idRow) {
                SharedConfig.showId = !SharedConfig.showId;
                SharedConfig.saveConfig();
                ((TextCheckCell) view).setChecked(SharedConfig.showId);
            } else if (position == disableAvatarRow) {
                DangerousSettingSwitcher switcher = new DangerousSettingSwitcher();
                switcher.fragment = this;
                switcher.value = SharedConfig.allowDisableAvatar;
                switcher.setValue = v -> SharedConfig.allowDisableAvatar = v;
                switcher.isChanged = c -> c.chatInfoOverrides.values().stream().anyMatch(o -> !o.avatarEnabled);
                switcher.dangerousActionTitle = LocaleController.getString(R.string.ResetChangedAvatarsTitle);
                switcher.positiveButtonText = LocaleController.getString(R.string.Reset);
                switcher.negativeButtonText = LocaleController.getString(R.string.NotReset);
                switcher.neutralButtonText = LocaleController.getString(R.string.Cancel);
                switcher.onSettingChanged = () -> listAdapter.notifyItemChanged(position);
                switcher.dangerousAction = accountInstance -> {
                    for (UserConfig.ChatInfoOverride override : accountInstance.getUserConfig().chatInfoOverrides.values()) {
                        override.avatarEnabled = true;
                    }
                    accountInstance.getUserConfig().saveConfig(false);
                };
                switcher.switchSetting();
            } else if (position == renameChatRow) {
                DangerousSettingSwitcher switcher = new DangerousSettingSwitcher();
                switcher.fragment = this;
                switcher.value = SharedConfig.allowRenameChat;
                switcher.setValue = v -> SharedConfig.allowRenameChat = v;
                switcher.isChanged = c -> c.chatInfoOverrides.values().stream().anyMatch(o -> o.title != null);
                switcher.dangerousActionTitle = LocaleController.getString(R.string.ResetChangedTitlesTitle);
                switcher.positiveButtonText = LocaleController.getString(R.string.Reset);
                switcher.negativeButtonText = LocaleController.getString(R.string.NotReset);
                switcher.neutralButtonText = LocaleController.getString(R.string.Cancel);
                switcher.onSettingChanged = () -> listAdapter.notifyItemChanged(position);
                switcher.dangerousAction = accountInstance -> {
                    for (UserConfig.ChatInfoOverride override : accountInstance.getUserConfig().chatInfoOverrides.values()) {
                        override.title = null;
                    }
                    accountInstance.getUserConfig().saveConfig(false);
                };
                switcher.switchSetting();
            } else if (position == deleteMyMessagesRow) {
                SharedConfig.showDeleteMyMessages = !SharedConfig.showDeleteMyMessages;
                SharedConfig.saveConfig();
                ((TextCheckCell) view).setChecked(SharedConfig.showDeleteMyMessages);
            } else if (position == deleteAfterReadRow) {
                SharedConfig.showDeleteAfterRead = !SharedConfig.showDeleteAfterRead;
                SharedConfig.saveConfig();
                ((TextCheckCell) view).setChecked(SharedConfig.showDeleteAfterRead);
            } else if (position == savedChannelsRow) {
                presentFragment(new org.telegram.messenger.partisan.ui.SavedChannelsSettingsFragment());
            } else if (position == reactionsRow) {
                SharedConfig.allowReactions = !SharedConfig.allowReactions;
                SharedConfig.saveConfig();
                ((TextCheckCell) view).setChecked(SharedConfig.allowReactions);
            } else if (position == foreignAgentsRow) {
                SharedConfig.cutForeignAgentsText = !SharedConfig.cutForeignAgentsText;
                SharedConfig.saveConfig();
                ((TextCheckCell) view).setChecked(SharedConfig.cutForeignAgentsText);
                Utils.updateMessagesPreview();
            } else if (position == clearCacheOnLockRow) {
                SharedConfig.clearCacheOnLock = !SharedConfig.clearCacheOnLock;
                SharedConfig.saveConfig();
                ((TextCheckCell) view).setChecked(SharedConfig.clearCacheOnLock);
            } else if (position == onScreenLockActionRow) {
                presentFragment(new OnScreenLockActionFragment());
            } else if (position == showCallButtonRow) {
                SharedConfig.toggleShowCallButton();
                ((TextCheckCell) view).setChecked(SharedConfig.showCallButton);
            } else if (position == isDeleteMessagesForAllByDefaultRow) {
                SharedConfig.toggleIsDeleteMsgForAll();
                ((TextCheckCell) view).setChecked(SharedConfig.deleteMessagesForAllByDefault);
            } else if (position == marketIconsRow) {
                LauncherIconController.toggleMarketIcons();
                ((TextCheckCell) view).setChecked(SharedConfig.marketIcons);
            } else if (position == confirmDangerousActionRow) {
                SharedConfig.toggleIsConfirmDangerousActions();
                ((TextCheckCell) view).setChecked(SharedConfig.confirmDangerousActions);
            } else if (position == verifiedRow) {
                NotificationsCheckCell verifiedCheckCell = (NotificationsCheckCell) view;
                if (!verifiedCheckCell.isCheckboxClicked(x)) {
                    VerificationUtils.showEditVerificationChannelUsernameDialog(this,
                            username -> verifiedCheckCell.setTextAndValueAndCheck(LocaleController.getString(R.string.AdditionalVerifiedSetting), username, SharedConfig.additionalVerifiedBadges, false),
                            () -> {
                                SharedConfig.toggleAdditionalVerifiedBadges();
                                verifiedCheckCell.setChecked(SharedConfig.additionalVerifiedBadges);
                            });
                } else {
                    SharedConfig.toggleAdditionalVerifiedBadges();
                    verifiedCheckCell.setChecked(SharedConfig.additionalVerifiedBadges);
                }
            } else if (position == fileProtectionRow) {
                presentFragment(new FileProtectionActivity());
            } else if (position == voiceChangeRow) {
                presentFragment(new VoiceChangeSettingsFragment());
            } else if (position == transferDataToOtherPtgRow) {
                presentFragment(new AppMigrationActivity());
            } else if (position == partisanTelegramSettingsPositionRow) {
                presentFragment(new PartisanTelegramSettingsLocationFragment());
            } else if (position == protectPtelegramSettingsRow) {
                SharedConfig.protectPtelegramSettings = !SharedConfig.protectPtelegramSettings;
                SharedConfig.saveConfig();
                ((TextCheckCell) view).setChecked(SharedConfig.protectPtelegramSettings);
            } else if (position == blockHtmlMessagesRow) {
                boolean newValue = !PartisanTelegramSettings.blockHtmlMessages.get().orElse(true);
                HtmlMessageBlocker.setBlocked(newValue);
                ((TextCheckCell) view).setChecked(newValue);
            } else if (position == partisanUnsupportedMediaRow) {
                boolean newValue = !PartisanTelegramSettings.showPartisanUnsupportedMediaText.get().orElse(true);
                PartisanTelegramSettings.showPartisanUnsupportedMediaText.set(newValue);
                Utils.updateMessagesPreview();
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.htmlMessagesBlockStateChanged);
                ((TextCheckCell) view).setChecked(newValue);
            } else if (position == showNewsTabRow) {
                boolean newValue = !PartisanTelegramSettings.showNewsTab.get().orElse(true);
                PartisanTelegramSettings.showNewsTab.set(newValue);
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.newsTabStateChanged);
                ((TextCheckCell) view).setChecked(newValue);
            }
        });

        return fragmentView;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (listAdapter != null) {
            listAdapter.notifyDataSetChanged();
        }
    }

    private void updateRows() {
        rowCount = 0;
        versionRow = versionDetailRow = -1;
        idRow = idDetailRow = -1;
        disableAvatarRow = disableAvatarDetailRow = -1;
        renameChatRow = renameChatDetailRow = -1;
        deleteMyMessagesRow = deleteMyMessagesDetailRow = -1;
        deleteAfterReadRow = deleteAfterReadDetailRow = -1;
        savedChannelsRow = savedChannelsDetailRow = -1;
        reactionsRow = reactionsDetailRow = -1;
        foreignAgentsRow = foreignAgentsDetailRow = -1;
        onScreenLockActionRow = onScreenLockActionDetailRow = -1;
        showCallButtonRow = showCallButtonDetailRow = -1;
        isDeleteMessagesForAllByDefaultRow = isDeleteMessagesForAllByDefaultDetailRow = -1;
        marketIconsRow = marketIconsDetailRow = -1;
        verifiedRow = verifiedDetailRow = -1;
        confirmDangerousActionRow = confirmDangerousActionDetailRow = -1;
        fileProtectionRow = fileProtectionDetailRow = -1;
        voiceChangeRow = voiceChangeDetailRow = -1;
        transferDataToOtherPtgRow = transferDataToOtherPtgDetailRow = -1;
        partisanTelegramSettingsPositionRow = partisanTelegramSettingsPositionDetailRow = -1;
        clearCacheOnLockRow = clearCacheOnLockDetailRow = -1;
        protectPtelegramSettingsRow = protectPtelegramSettingsDetailRow = -1;
        blockHtmlMessagesRow = blockHtmlMessagesDetailRow = -1;
        partisanUnsupportedMediaRow = partisanUnsupportedMediaDetailRow = -1;
        showNewsTabRow = showNewsTabDetailRow = -1;

        if (AppMigrator.isNewerPtgInstalled(ApplicationLoader.applicationContext, false)
                || AppMigratorPreferences.isMigrationToMaskedPtg()) {
            transferDataToOtherPtgRow = rowCount++;
            transferDataToOtherPtgDetailRow = rowCount++;
        }
        if (!ptelegramSettingsMode) {
            voiceChangeRow = rowCount++;
            voiceChangeDetailRow = rowCount++;
        }
        fileProtectionRow = rowCount++;
        fileProtectionDetailRow = rowCount++;
        onScreenLockActionRow = rowCount++;
        onScreenLockActionDetailRow = rowCount++;
        if (ptelegramSettingsMode) {
            clearCacheOnLockRow = rowCount++;
            clearCacheOnLockDetailRow = rowCount++;
        }
        if (!ptelegramSettingsMode) {
            confirmDangerousActionRow = rowCount++;
            confirmDangerousActionDetailRow = rowCount++;
            isDeleteMessagesForAllByDefaultRow = rowCount++;
            isDeleteMessagesForAllByDefaultDetailRow = rowCount++;
        }
        if (!ptelegramSettingsMode) {
            versionRow = rowCount++;
            versionDetailRow = rowCount++;
            idRow = rowCount++;
            idDetailRow = rowCount++;
        }
        if (!ptelegramSettingsMode) {
            disableAvatarRow = rowCount++;
            disableAvatarDetailRow = rowCount++;
            renameChatRow = rowCount++;
            renameChatDetailRow = rowCount++;
            deleteMyMessagesRow = rowCount++;
            deleteMyMessagesDetailRow = rowCount++;
            deleteAfterReadRow = rowCount++;
            deleteAfterReadDetailRow = rowCount++;
        }
        if (!ptelegramSettingsMode) {
            savedChannelsRow = rowCount++;
            savedChannelsDetailRow = rowCount++;
            reactionsRow = rowCount++;
            reactionsDetailRow = rowCount++;
            foreignAgentsRow = rowCount++;
            foreignAgentsDetailRow = rowCount++;
        }
        if (!ptelegramSettingsMode) {
            showCallButtonRow = rowCount++;
            showCallButtonDetailRow = rowCount++;
        }
        if (ApplicationLoader.isRealBuildStandaloneBuild()) {
            marketIconsRow = rowCount++;
            marketIconsDetailRow = rowCount++;
        }
        if (!ptelegramSettingsMode) {
            partisanTelegramSettingsPositionRow = rowCount++;
            partisanTelegramSettingsPositionDetailRow = rowCount++;
        }
        if (!ptelegramSettingsMode) {
            verifiedRow = rowCount++;
            verifiedDetailRow = rowCount++;
        }
        if (!ptelegramSettingsMode) {
            protectPtelegramSettingsRow = rowCount++;
            protectPtelegramSettingsDetailRow = rowCount++;
            blockHtmlMessagesRow = rowCount++;
            blockHtmlMessagesDetailRow = rowCount++;
            partisanUnsupportedMediaRow = rowCount++;
            partisanUnsupportedMediaDetailRow = rowCount++;
            if (GeneralSettingsFragment.isNewsFeedAvailableForAnyAccount()) {
                showNewsTabRow = rowCount++;
                showNewsTabDetailRow = rowCount++;
            }
        }
    }

    private class ListAdapter extends RecyclerListView.SelectionAdapter {

        private Context mContext;

        public ListAdapter(Context context) {
            mContext = context;
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            int position = holder.getAdapterPosition();
            return position != versionDetailRow && position != idDetailRow
                    && position != disableAvatarDetailRow && position != renameChatDetailRow && position != deleteMyMessagesDetailRow
                    && position != deleteAfterReadDetailRow && position != savedChannelsDetailRow
                    && position != reactionsDetailRow && position != foreignAgentsDetailRow
                    && position != onScreenLockActionDetailRow
                    && position != showCallButtonDetailRow && position != isDeleteMessagesForAllByDefaultDetailRow
                    && position != marketIconsDetailRow && position!= confirmDangerousActionDetailRow
                    && position != fileProtectionDetailRow && position != voiceChangeDetailRow
                    && position != transferDataToOtherPtgDetailRow && position != partisanTelegramSettingsPositionDetailRow
                    && position != clearCacheOnLockDetailRow
                    && position != protectPtelegramSettingsDetailRow
                    && position != blockHtmlMessagesDetailRow
                    && position != partisanUnsupportedMediaDetailRow
                    && position != showNewsTabDetailRow;
        }

        @Override
        public int getItemCount() {
            return rowCount;
        }

        @Override
        @NonNull
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view;
            switch (viewType) {
                case 0:
                    view = new TextCheckCell(mContext);
                    break;
                case 2:
                    TextSettingsCell textCell = new TextSettingsCell(mContext);
                    textCell.setCanDisable(true);
                    view = textCell;
                    break;
                case 3:
                    view = new NotificationsCheckCell(mContext);
                    break;
                case 1:
                default:
                    view = new TextInfoPrivacyCell(mContext);
                    break;
            }
            return new RecyclerListView.Holder(view);
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            switch (holder.getItemViewType()) {
                case 0: {
                    TextCheckCell textCell = (TextCheckCell) holder.itemView;
                    if (position == versionRow) {
                        textCell.setTextAndCheck(LocaleController.getString(R.string.ShowVersion),
                                SharedConfig.showVersion, true);
                    } else if (position == idRow) {
                        textCell.setTextAndCheck(LocaleController.getString(R.string.ShowId),
                                SharedConfig.showId, true);
                    } else if (position == disableAvatarRow) {
                        textCell.setTextAndCheck(LocaleController.getString(R.string.AvatarDisabling),
                                SharedConfig.allowDisableAvatar, true);
                    } else if (position == renameChatRow) {
                        textCell.setTextAndCheck(LocaleController.getString(R.string.ChatRenaming),
                                SharedConfig.allowRenameChat, true);
                    } else if (position == deleteMyMessagesRow) {
                        textCell.setTextAndCheck(LocaleController.getString(R.string.DeletingMyMessages),
                                SharedConfig.showDeleteMyMessages, true);
                    } else if (position == deleteAfterReadRow) {
                        textCell.setTextAndCheck(LocaleController.getString(R.string.DeletingAfterRead),
                                SharedConfig.showDeleteAfterRead, false);
                    } else if (position == reactionsRow) {
                        textCell.setTextAndCheck(LocaleController.getString(R.string.ReactToMessages),
                                SharedConfig.allowReactions, false);
                    } else if (position == foreignAgentsRow) {
                        textCell.setTextAndCheck(LocaleController.getString(R.string.CutForeignAgentsText),
                                SharedConfig.cutForeignAgentsText, false);
                    }  else if (position == showCallButtonRow) {
                        textCell.setTextAndCheck(LocaleController.getString(R.string.ShowCallButton),
                                SharedConfig.showCallButton, false);
                    }  else if (position == isDeleteMessagesForAllByDefaultRow) {
                        textCell.setTextAndCheck(LocaleController.getString(R.string.IsDeleteMessagesForAllByDefault),
                                SharedConfig.deleteMessagesForAllByDefault, false);
                    }  else if (position == marketIconsRow) {
                        textCell.setTextAndCheck(LocaleController.getString(R.string.MarketIcons),
                                SharedConfig.marketIcons, false);
                    } else if (position == confirmDangerousActionRow) {
                        textCell.setTextAndCheck(LocaleController.getString(R.string.ConfirmDangerousAction),
                                SharedConfig.confirmDangerousActions, false);
                    } else if (position == clearCacheOnLockRow) {
                        textCell.setTextAndCheck(LocaleController.getString(R.string.ClearCacheOnLock),
                                SharedConfig.clearCacheOnLock, false);
                    } else if (position == protectPtelegramSettingsRow) {
                        textCell.setTextAndCheck(LocaleController.getString(R.string.ProtectPartisanSettings),
                                SharedConfig.protectPtelegramSettings, false);
                    } else if (position == blockHtmlMessagesRow) {
                        textCell.setTextAndCheck(LocaleController.getString(R.string.BlockHtmlMessages),
                                PartisanTelegramSettings.blockHtmlMessages.get().orElse(true), false);
                    } else if (position == partisanUnsupportedMediaRow) {
                        textCell.setTextAndCheck(LocaleController.getString(R.string.PartisanUnsupportedMediaSetting),
                                PartisanTelegramSettings.showPartisanUnsupportedMediaText.get().orElse(true), false);
                    } else if (position == showNewsTabRow) {
                        textCell.setTextAndCheck(LocaleController.getString(R.string.ShowNewsTab),
                                PartisanTelegramSettings.showNewsTab.get().orElse(true), false);
                    }
                    break;
                }
                case 1: {
                    TextInfoPrivacyCell cell = (TextInfoPrivacyCell) holder.itemView;
                    if (position == versionDetailRow) {
                        cell.setText(LocaleController.getString(R.string.ShowVersionInfo));
                        cell.setBackgroundDrawable(Theme.getThemedDrawable(mContext, R.drawable.greydivider_bottom, Theme.key_windowBackgroundGrayShadow));
                    } else if (position == idDetailRow) {
                        cell.setText(LocaleController.getString(R.string.ShowIdInfo));
                        cell.setBackgroundDrawable(Theme.getThemedDrawable(mContext, R.drawable.greydivider_bottom, Theme.key_windowBackgroundGrayShadow));
                    } else if (position == disableAvatarDetailRow) {
                        cell.setText(LocaleController.getString(R.string.AvatarDisablingInfo));
                        cell.setBackgroundDrawable(Theme.getThemedDrawable(mContext, R.drawable.greydivider_bottom, Theme.key_windowBackgroundGrayShadow));
                    } else if (position == renameChatDetailRow) {
                        cell.setText(LocaleController.getString(R.string.ChatRenamingInfo));
                        cell.setBackgroundDrawable(Theme.getThemedDrawable(mContext, R.drawable.greydivider_bottom, Theme.key_windowBackgroundGrayShadow));
                    } else if (position == deleteMyMessagesDetailRow) {
                        cell.setText(LocaleController.getString(R.string.DeletingMyMessagesInfo));
                        cell.setBackgroundDrawable(Theme.getThemedDrawable(mContext, R.drawable.greydivider_bottom, Theme.key_windowBackgroundGrayShadow));
                    } else if (position == deleteAfterReadDetailRow) {
                        cell.setText(LocaleController.getString(R.string.DeletingAfterReadInfo));
                        cell.setBackgroundDrawable(Theme.getThemedDrawable(mContext, R.drawable.greydivider_bottom, Theme.key_windowBackgroundGrayShadow));
                    } else if (position == savedChannelsDetailRow) {
                        cell.setText(LocaleController.getString(R.string.SavedChannelsSettingInfo));
                        cell.setBackgroundDrawable(Theme.getThemedDrawable(mContext, R.drawable.greydivider_bottom, Theme.key_windowBackgroundGrayShadow));
                    } else if (position == reactionsDetailRow) {
                        cell.setText(LocaleController.getString(R.string.ReactToMessagesInfo));
                        cell.setBackgroundDrawable(Theme.getThemedDrawable(mContext, R.drawable.greydivider_bottom, Theme.key_windowBackgroundGrayShadow));
                    } else if (position == foreignAgentsDetailRow) {
                        cell.setText(LocaleController.getString(R.string.CutForeignAgentsTextInfo));
                        cell.setBackgroundDrawable(Theme.getThemedDrawable(mContext, R.drawable.greydivider_bottom, Theme.key_windowBackgroundGrayShadow));
                    } else if (position == onScreenLockActionDetailRow) {
                        cell.setText(LocaleController.getString(R.string.OnScreenLockActionsSummaryInfo));
                        cell.setBackgroundDrawable(Theme.getThemedDrawable(mContext, R.drawable.greydivider_bottom, Theme.key_windowBackgroundGrayShadow));
                    } else if (position == showCallButtonDetailRow) {
                        cell.setText(LocaleController.getString(R.string.ShowCallButtonInfo));
                        cell.setBackgroundDrawable(Theme.getThemedDrawable(mContext, R.drawable.greydivider_bottom, Theme.key_windowBackgroundGrayShadow));
                    } else if (position == isDeleteMessagesForAllByDefaultDetailRow) {
                        cell.setText(LocaleController.getString(R.string.IsDeleteMessagesForAllByDefaultInfo));
                        cell.setBackgroundDrawable(Theme.getThemedDrawable(mContext, R.drawable.greydivider_bottom, Theme.key_windowBackgroundGrayShadow));
                    } else if (position == marketIconsDetailRow) {
                        cell.setText(LocaleController.getString(R.string.MarketIconsInfo));
                        cell.setBackgroundDrawable(Theme.getThemedDrawable(mContext, R.drawable.greydivider_bottom, Theme.key_windowBackgroundGrayShadow));
                    } else if (position == verifiedDetailRow) {
                        cell.setText(LocaleController.getString(R.string.AdditionalVerifiedSettingInfo));
                        cell.setBackgroundDrawable(Theme.getThemedDrawable(mContext, R.drawable.greydivider_bottom, Theme.key_windowBackgroundGrayShadow));
                    } else if (position == confirmDangerousActionDetailRow) {
                        cell.setText(LocaleController.getString(R.string.ConfirmDangerousActionInfo));
                        cell.setBackgroundDrawable(Theme.getThemedDrawable(mContext, R.drawable.greydivider_bottom, Theme.key_windowBackgroundGrayShadow));
                    } else if (position == fileProtectionDetailRow) {
                        cell.setText(LocaleController.getString(R.string.FileProtectionInfo));
                        cell.setBackgroundDrawable(Theme.getThemedDrawable(mContext, R.drawable.greydivider_bottom, Theme.key_windowBackgroundGrayShadow));
                    } else if (position == voiceChangeDetailRow) {
                        cell.setText(LocaleController.getString(R.string.VoiceChangeDescription));
                        cell.setBackgroundDrawable(Theme.getThemedDrawable(mContext, R.drawable.greydivider_bottom, Theme.key_windowBackgroundGrayShadow));
                    } else if (position == transferDataToOtherPtgDetailRow) {
                        cell.setText(LocaleController.getString(R.string.TransferDataToOtherPtgInfo));
                        cell.setBackgroundDrawable(Theme.getThemedDrawable(mContext, R.drawable.greydivider_bottom, Theme.key_windowBackgroundGrayShadow));
                    } else if (position == partisanTelegramSettingsPositionDetailRow) {
                        cell.setText(LocaleController.getString(R.string.PartisanTelegramSettingsPositionInfo));
                        cell.setBackgroundDrawable(Theme.getThemedDrawable(mContext, R.drawable.greydivider_bottom, Theme.key_windowBackgroundGrayShadow));
                    } else if (position == clearCacheOnLockDetailRow) {
                        cell.setText(LocaleController.getString(R.string.ClearCacheOnLockInfo));
                        cell.setBackgroundDrawable(Theme.getThemedDrawable(mContext, R.drawable.greydivider_bottom, Theme.key_windowBackgroundGrayShadow));
                    } else if (position == protectPtelegramSettingsDetailRow) {
                        cell.setText(LocaleController.getString(R.string.ProtectPartisanSettingsInfo));
                        cell.setBackgroundDrawable(Theme.getThemedDrawable(mContext, R.drawable.greydivider_bottom, Theme.key_windowBackgroundGrayShadow));
                    } else if (position == blockHtmlMessagesDetailRow) {
                        cell.setText(LocaleController.getString(R.string.BlockHtmlMessagesInfo));
                        cell.setBackgroundDrawable(Theme.getThemedDrawable(mContext, R.drawable.greydivider_bottom, Theme.key_windowBackgroundGrayShadow));
                    } else if (position == partisanUnsupportedMediaDetailRow) {
                        cell.setText(LocaleController.getString(R.string.PartisanUnsupportedMediaSettingInfo));
                        cell.setBackgroundDrawable(Theme.getThemedDrawable(mContext, R.drawable.greydivider_bottom, Theme.key_windowBackgroundGrayShadow));
                    } else if (position == showNewsTabDetailRow) {
                        cell.setText(LocaleController.getString(R.string.ShowNewsTabInfo));
                        cell.setBackgroundDrawable(Theme.getThemedDrawable(mContext, R.drawable.greydivider_bottom, Theme.key_windowBackgroundGrayShadow));
                    }
                    break;
                }
                case 2: {
                    TextSettingsCell textCell = (TextSettingsCell) holder.itemView;
                    textCell.ellipsizeValueInsteadOfText = true;
                    if (position == onScreenLockActionRow) {
                        String value = null;
                        switch (SharedConfig.onScreenLockAction) {
                            case 0:
                                value = LocaleController.getString(R.string.OnScreenLockActionNothing);
                                break;
                            case 1:
                                value = LocaleController.getString(R.string.OnScreenLockActionHide);
                                break;
                            case 2:
                                value = LocaleController.getString(R.string.OnScreenLockActionClose);
                                break;
                        }
                        textCell.setTextAndValue(LocaleController.getString(R.string.OnScreenLockActionTitle), value, true);
                    } else if (position == fileProtectionRow) {
                        String value = FileProtectionUtils.fileProtectionEnabledForAnyAccount()
                                ? LocaleController.getString(R.string.PasswordOn)
                                : LocaleController.getString(R.string.PasswordOff);
                        textCell.setTextAndValue(LocaleController.getString(R.string.FileProtection), value, true);
                    } else if (position == voiceChangeRow) {
                        String value = VoiceChangeSettings.voiceChangeEnabled.get().orElse(false)
                                ? LocaleController.getString(R.string.PasswordOn)
                                : LocaleController.getString(R.string.PasswordOff);
                        textCell.setTextAndValue(LocaleController.getString(R.string.VoiceChange), value, true);
                    } else if (position == transferDataToOtherPtgRow) {
                        textCell.setText(LocaleController.getString(R.string.TransferDataToAnotherPtgButton), true);
                    } else if (position == savedChannelsRow) {
                        String value = SharedConfig.showSavedChannels
                                ? LocaleController.getString(R.string.PasswordOn)
                                : LocaleController.getString(R.string.PasswordOff);
                        textCell.setTextAndValue(LocaleController.getString(R.string.SavedChannelsSetting), value, true);
                    } else if (position == partisanTelegramSettingsPositionRow) {
                        String[] positionOptions = {
                            LocaleController.getString(R.string.Settings),
                            LocaleController.getString(R.string.PrivacySettings)
                        };
                        int pos = PartisanTelegramSettings.partisanTelegramSettingsLocation.getOrDefault().ordinal();
                        textCell.ellipsizeValueInsteadOfText = true;
                        textCell.setTextAndValue(LocaleController.getString(R.string.PartisanTelegramSettingsPosition), positionOptions[pos], false);
                    }
                    textCell.setEnabled(isEnabled(holder));
                    break;
                }
                case 3: {
                    NotificationsCheckCell checkCell = (NotificationsCheckCell) holder.itemView;
                    if (position == verifiedRow) {
                        List<VerificationStorage> storages = VerificationRepository.getInstance().getStorages();
                        String value = storages.size() == 1 ? storages.get(0).chatUsername : "";
                        boolean enabled = SharedConfig.additionalVerifiedBadges;
                        checkCell.setTextAndValueAndCheck(LocaleController.getString(R.string.AdditionalVerifiedSetting), value, enabled, false);
                    }
                    break;
                }
            }
        }

        @Override
        public void onViewAttachedToWindow(RecyclerView.ViewHolder holder) {
            if (holder.getItemViewType() == 2) {
                TextSettingsCell textCell = (TextSettingsCell) holder.itemView;
                textCell.setEnabled(isEnabled(holder));
            }
        }

        @Override
        public int getItemViewType(int position) {
            if (position == versionRow || position == idRow || position == disableAvatarRow
                    || position == renameChatRow || position == deleteMyMessagesRow || position == deleteAfterReadRow
                    || position == reactionsRow || position == foreignAgentsRow
                    || position == showCallButtonRow
                    || position == isDeleteMessagesForAllByDefaultRow || position == marketIconsRow
                    || position == confirmDangerousActionRow || position == clearCacheOnLockRow
                    || position == protectPtelegramSettingsRow || position == blockHtmlMessagesRow
                    || position == partisanUnsupportedMediaRow || position == showNewsTabRow) {
                return 0;
            } else if (position == versionDetailRow || position == idDetailRow || position == disableAvatarDetailRow
                    || position == renameChatDetailRow || position == deleteMyMessagesDetailRow
                    || position == deleteAfterReadDetailRow || position == savedChannelsDetailRow
                    || position == reactionsDetailRow || position == foreignAgentsDetailRow
                    || position == onScreenLockActionDetailRow
                    || position == showCallButtonDetailRow || position == isDeleteMessagesForAllByDefaultDetailRow
                    || position == marketIconsDetailRow || position == verifiedDetailRow
                    || position == confirmDangerousActionDetailRow || position == fileProtectionDetailRow
                    || position == voiceChangeDetailRow || position == transferDataToOtherPtgDetailRow
                    || position == partisanTelegramSettingsPositionDetailRow || position == clearCacheOnLockDetailRow
                    || position == protectPtelegramSettingsDetailRow || position == blockHtmlMessagesDetailRow
                    || position == partisanUnsupportedMediaDetailRow || position == showNewsTabDetailRow) {
                return 1;
            } else if (position == onScreenLockActionRow || position == fileProtectionRow || position == transferDataToOtherPtgRow || position == savedChannelsRow
                    || position == partisanTelegramSettingsPositionRow || position == voiceChangeRow) {
                return 2;
            } else if (position == verifiedRow) {
                return 3;
            }
            return 0;
        }
    }

    @Override
    public ArrayList<ThemeDescription> getThemeDescriptions() {
        ArrayList<ThemeDescription> themeDescriptions = new ArrayList<>();

        themeDescriptions.add(new ThemeDescription(listView, ThemeDescription.FLAG_CELLBACKGROUNDCOLOR, new Class[]{TextCheckCell.class, TextSettingsCell.class}, null, null, null, Theme.key_windowBackgroundWhite));
        themeDescriptions.add(new ThemeDescription(fragmentView, ThemeDescription.FLAG_BACKGROUND | ThemeDescription.FLAG_CHECKTAG, null, null, null, null, Theme.key_windowBackgroundWhite));
        themeDescriptions.add(new ThemeDescription(fragmentView, ThemeDescription.FLAG_BACKGROUND | ThemeDescription.FLAG_CHECKTAG, null, null, null, null, Theme.key_windowBackgroundGray));

        themeDescriptions.add(new ThemeDescription(actionBar, ThemeDescription.FLAG_BACKGROUND, null, null, null, null, Theme.key_actionBarDefault));
        themeDescriptions.add(new ThemeDescription(listView, ThemeDescription.FLAG_LISTGLOWCOLOR, null, null, null, null, Theme.key_actionBarDefault));
        themeDescriptions.add(new ThemeDescription(actionBar, ThemeDescription.FLAG_AB_ITEMSCOLOR, null, null, null, null, Theme.key_actionBarDefaultIcon));
        themeDescriptions.add(new ThemeDescription(actionBar, ThemeDescription.FLAG_AB_TITLECOLOR, null, null, null, null, Theme.key_actionBarDefaultTitle));
        themeDescriptions.add(new ThemeDescription(actionBar, ThemeDescription.FLAG_AB_SELECTORCOLOR, null, null, null, null, Theme.key_actionBarDefaultSelector));
        themeDescriptions.add(new ThemeDescription(actionBar, ThemeDescription.FLAG_AB_SUBMENUBACKGROUND, null, null, null, null, Theme.key_actionBarDefaultSubmenuBackground));
        themeDescriptions.add(new ThemeDescription(actionBar, ThemeDescription.FLAG_AB_SUBMENUITEM, null, null, null, null, Theme.key_actionBarDefaultSubmenuItem));
        themeDescriptions.add(new ThemeDescription(actionBar, ThemeDescription.FLAG_AB_SUBMENUITEM | ThemeDescription.FLAG_IMAGECOLOR, null, null, null, null, Theme.key_actionBarDefaultSubmenuItemIcon));

        themeDescriptions.add(new ThemeDescription(listView, ThemeDescription.FLAG_SELECTOR, null, null, null, null, Theme.key_listSelector));

        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{View.class}, Theme.dividerPaint, null, null, Theme.key_divider));

        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextCheckCell.class}, new String[]{"textView"}, null, null, null, Theme.key_windowBackgroundWhiteBlackText));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextCheckCell.class}, new String[]{"checkBox"}, null, null, null, Theme.key_switchTrack));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextCheckCell.class}, new String[]{"checkBox"}, null, null, null, Theme.key_switchTrackChecked));

        themeDescriptions.add(new ThemeDescription(listView, ThemeDescription.FLAG_CHECKTAG, new Class[]{TextSettingsCell.class}, new String[]{"textView"}, null, null, null, Theme.key_windowBackgroundWhiteBlackText));
        themeDescriptions.add(new ThemeDescription(listView, ThemeDescription.FLAG_CHECKTAG, new Class[]{TextSettingsCell.class}, new String[]{"textView"}, null, null, null, Theme.key_windowBackgroundWhiteGrayText7));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextSettingsCell.class}, new String[]{"valueTextView"}, null, null, null, Theme.key_windowBackgroundWhiteValueText));

        themeDescriptions.add(new ThemeDescription(listView, ThemeDescription.FLAG_BACKGROUNDFILTER, new Class[]{TextInfoPrivacyCell.class}, null, null, null, Theme.key_windowBackgroundGrayShadow));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextInfoPrivacyCell.class}, new String[]{"textView"}, null, null, null, Theme.key_windowBackgroundWhiteGrayText4));

        return themeDescriptions;
    }
}
