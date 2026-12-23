package org.telegram.messenger.partisan;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.fakepasscode.FakePasscodeUtils;
import org.telegram.messenger.partisan.settings.PartisanTelegramSettings;
import org.telegram.utils.twidget.WidgetMedia;
import org.telegram.utils.twidget.WidgetSandboxSession;

public class HtmlMessageBlocker {

    public static boolean isBlocked() {
        return PartisanTelegramSettings.blockHtmlMessages.get().orElse(true)
                && !FakePasscodeUtils.isFakePasscodeActivated();
    }

    public static boolean shouldShowBlockedSubtitle() {
        return PartisanTelegramSettings.showPartisanUnsupportedMediaText.get().orElse(true);
    }

    public static void setBlocked(boolean blocked) {
        PartisanTelegramSettings.blockHtmlMessages.set(blocked);
        onPolicyChanged();
    }

    public static void onPolicyChanged() {
        if (WidgetSandboxSession.disabledByConfig()) {
            WidgetMedia.onKillSwitch();
        } else if (ApplicationLoader.applicationContext != null) {
            Utilities.globalQueue.postRunnable(() -> WidgetSandboxSession.prewarmEngine(ApplicationLoader.applicationContext));
        }
        AndroidUtilities.runOnUIThread(() ->
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.htmlMessagesBlockStateChanged)
        );
    }
}
