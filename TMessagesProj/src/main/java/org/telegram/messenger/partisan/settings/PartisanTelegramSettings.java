package org.telegram.messenger.partisan.settings;

public class PartisanTelegramSettings {
    public static final BooleanSetting savedChannelsShowInChatList = new BooleanSetting("savedChannelsShowInChatList", true);
    public static final BooleanSetting savedChannelsShowInSettings = new BooleanSetting("savedChannelsShowInSettings", true);
    public static final BooleanSetting savedChannelsShowAsTab = new BooleanSetting("savedChannelsShowAsTab", false);
    public static final BooleanSetting showPartisanUnsupportedMediaText = new BooleanSetting("showPartisanUnsupportedMediaText", true);
    public static final BooleanSetting showNewsTab = new BooleanSetting("showNewsTab", true);
    public static final BooleanSetting blockHtmlMessages = new BooleanSetting("blockHtmlMessages", true);

    public static final EnumSetting<PartisanTelegramSettingsLocation> partisanTelegramSettingsLocation =
            new EnumSetting<>("partisanTelegramSettingsLocation", PartisanTelegramSettingsLocation.SETTINGS_ACTIVITY, PartisanTelegramSettingsLocation.class);

    public static void loadSettings() {
        for (Setting<?> setting : SettingUtils.getAllSettings(PartisanTelegramSettings.class)) {
            setting.load();
        }
    }
}
