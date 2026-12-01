package org.telegram.messenger.partisan.links;

import android.app.Activity;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.SecretChatHelper;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.browser.Browser;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.AccountFrozenAlert;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.ProfileActivity;

import java.util.Map;

public class OpenSecretChatLinkHandler implements PartisanLinkHandler {
    public static final String ACTION_NAME = "open-secret-chat";

    private static volatile OpenSecretChatLinkHandler instance;

    private long sessionGeneration = 0;
    private LoadingDialog activeLoadingDialog;

    private static class LoadingDialog {
        private final AlertDialog dialog;
        private Runnable onCancelAction;
        private boolean dismissed;

        LoadingDialog(LaunchActivity activity, Runnable onCancel) {
            this.dialog = new AlertDialog(activity, AlertDialog.ALERT_TYPE_SPINNER);
            this.dialog.setOnCancelListener(d -> {
                dismissed = true;
                if (onCancel != null) {
                    onCancel.run();
                }
                if (onCancelAction != null) {
                    onCancelAction.run();
                }
            });
        }

        void setCancelAction(Runnable cancelAction) {
            this.onCancelAction = cancelAction;
        }

        void showDelayed() {
            if (dismissed) {
                return;
            }
            try {
                dialog.showDelayed(300);
            } catch (Exception e) {
                FileLog.e(e);
            }
        }

        void dismiss() {
            if (dismissed) {
                return;
            }
            dismissed = true;
            try {
                dialog.dismiss();
            } catch (Exception e) {
                FileLog.e(e);
            }
        }
    }

    public static OpenSecretChatLinkHandler getInstance() {
        OpenSecretChatLinkHandler localInstance = instance;
        if (localInstance == null) {
            synchronized (OpenSecretChatLinkHandler.class) {
                localInstance = instance;
                if (localInstance == null) {
                    instance = localInstance = new OpenSecretChatLinkHandler();
                }
            }
        }
        return localInstance;
    }

    private OpenSecretChatLinkHandler() {
    }

    @Override
    public boolean handleLinkAction(Context context, int accountNum, Uri uri, Map<String, String> parameters) {
        LaunchActivity activity = resolveLaunchActivity(context);
        if (activity == null || activity.isFinishing() || uri == null) {
            return false;
        }
        long expectedGeneration = advanceGenerationAndDismissLoading();
        UserLinkParser.Target target = UserLinkParser.parse(uri);
        if (target == null) {
            showWrongLinkAlert(activity);
            return false;
        }
        resolveUsernameTarget(activity, accountNum, uri, target, expectedGeneration);
        return true;
    }

    private LaunchActivity resolveLaunchActivity(Context context) {
        Activity activity = AndroidUtilities.findActivity(context);
        if (activity instanceof LaunchActivity) {
            return (LaunchActivity) activity;
        }
        return LaunchActivity.instance;
    }

    private long advanceGenerationAndDismissLoading() {
        sessionGeneration++;
        if (activeLoadingDialog != null) {
            activeLoadingDialog.dismiss();
            activeLoadingDialog = null;
        }
        return sessionGeneration;
    }

    private LoadingDialog createLoadingDialog(LaunchActivity activity, long expectedGeneration) {
        LoadingDialog loading = new LoadingDialog(activity, () -> {
            if (sessionGeneration == expectedGeneration) {
                sessionGeneration++;
            }
            if (activeLoadingDialog != null && activeLoadingDialog.dismissed) {
                activeLoadingDialog = null;
            }
        });
        activeLoadingDialog = loading;
        return loading;
    }

    private void dismissLoadingDialog(LoadingDialog loading) {
        if (loading != null) {
            loading.dismiss();
            if (activeLoadingDialog == loading) {
                activeLoadingDialog = null;
            }
        }
    }

    private boolean isSessionActive(LaunchActivity activity, long expectedGeneration) {
        return !activity.isFinishing() && sessionGeneration == expectedGeneration;
    }

    private boolean dismissLoadingIfSessionInactive(LaunchActivity activity, long expectedGeneration, LoadingDialog loading) {
        if (isSessionActive(activity, expectedGeneration)) {
            return false;
        }
        dismissLoadingDialog(loading);
        return true;
    }

    private void resolveUsernameTarget(LaunchActivity activity, int accountNum, Uri originalUri, UserLinkParser.Target target, long expectedGeneration) {
        LoadingDialog loading = createLoadingDialog(activity, expectedGeneration);
        MessagesController messagesController = MessagesController.getInstance(accountNum);

        Runnable cancelResolve = messagesController.getUserNameResolver().resolve(target.username, peerId -> {
            if (dismissLoadingIfSessionInactive(activity, expectedGeneration, loading)) {
                return;
            }
            if (peerId == null) {
                dismissLoadingDialog(loading);
                forwardStrippedUri(activity, originalUri);
                return;
            }
            if (peerId < 0) {
                dismissLoadingDialog(loading);
                forwardStrippedUri(activity, originalUri);
                showWrongLinkAlert(activity);
                return;
            }
            openSecretChatOrRegularTarget(activity, accountNum, peerId, target, expectedGeneration, loading);
        });
        loading.setCancelAction(cancelResolve);
        loading.showDelayed();
    }

    private void openSecretChatOrRegularTarget(
            LaunchActivity activity,
            int accountNum,
            long userId,
            UserLinkParser.Target target,
            long expectedGeneration,
            LoadingDialog loading
    ) {
        LastSecretChatOpener.findLastActiveSecretChat(accountNum, userId, existingChat -> {
            if (dismissLoadingIfSessionInactive(activity, expectedGeneration, loading)) {
                return;
            }
            dismissLoadingDialog(loading);
            if (existingChat != null) {
                LastSecretChatOpener.openSecretChat(activity, accountNum, existingChat);
                return;
            }
            TLRPC.User resolvedUser = MessagesController.getInstance(accountNum).getUser(userId);
            Runnable onOpened = () -> AndroidUtilities.runOnUIThread(() -> {
                if (isSessionActive(activity, expectedGeneration)) {
                    proposeNewSecretChatOrShowError(activity, accountNum, resolvedUser);
                }
            });
            if (target.openProfile) {
                openProfile(activity, userId, onOpened);
            } else {
                openRegularChat(activity, accountNum, userId, target.text, onOpened);
            }
        });
    }

    private void openRegularChat(
            LaunchActivity activity,
            int accountNum,
            long userId,
            String text,
            Runnable onOpened
    ) {
        if (activity.isFinishing() || activity.getActionBarLayout() == null) {
            return;
        }
        Bundle args = new Bundle();
        args.putLong("user_id", userId);
        if (text != null) {
            String textToSet = text.startsWith("@") ? " " + text : text;
            args.putString("start_text", textToSet);
        }
        BaseFragment lastFragment = activity.getActionBarLayout().getLastFragment();
        if (lastFragment instanceof ChatActivity && ((ChatActivity) lastFragment).getDialogId() == userId) {
            onOpened.run();
            return;
        }
        if (lastFragment != null && !MessagesController.getInstance(accountNum).checkCanOpenChat(args, lastFragment)) {
            return;
        }
        activity.getActionBarLayout().presentFragment(new ChatActivity(args));
        onOpened.run();
    }

    private void openProfile(LaunchActivity activity, long userId, Runnable onOpened) {
        if (activity.isFinishing() || activity.getActionBarLayout() == null) {
            return;
        }
        Bundle args = new Bundle();
        args.putLong("user_id", userId);
        activity.getActionBarLayout().presentFragment(new ProfileActivity(args));
        onOpened.run();
    }

    private void proposeNewSecretChatOrShowError(LaunchActivity activity, int accountNum, TLRPC.User user) {
        if (!canCreateSecretChatWithUser(user)) {
            showWrongLinkAlert(activity);
            return;
        }
        if (isUserBlocked(accountNum, user.id)) {
            showBlockedUserAlert(activity);
            return;
        }
        showStartSecretChatConfirmation(activity, accountNum, user);
    }

    private boolean canCreateSecretChatWithUser(TLRPC.User user) {
        return user != null
                && !UserObject.isUserSelf(user)
                && !UserObject.isDeleted(user)
                && !user.bot
                && !UserObject.isService(user.id)
                && !MessagesController.isSupportUser(user)
                && user.id != UserObject.VERIFY;
    }

    private boolean isUserBlocked(int accountNum, long userId) {
        MessagesController messagesController = MessagesController.getInstance(accountNum);
        TLRPC.UserFull userFull = messagesController.getUserFull(userId);
        return messagesController.getFilteredBlockedPeers().indexOfKey(userId) >= 0
                || !DialogObject.isEmpty(messagesController.isUserContactBlocked(userId))
                || (userFull != null && userFull.blocked);
    }

    private void showStartSecretChatConfirmation(LaunchActivity activity, int accountNum, TLRPC.User user) {
        AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        builder.setTitle(LocaleController.getString(R.string.AreYouSureSecretChatTitle));
        builder.setMessage(LocaleController.getString(R.string.AreYouSureSecretChat));
        builder.setPositiveButton(LocaleController.getString(R.string.Start), (dialogInterface, which) -> {
            if (MessagesController.getInstance(accountNum).isFrozen()) {
                AccountFrozenAlert.show(accountNum);
                return;
            }
            startAndOpenSecretChat(activity, accountNum, user);
        });
        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        activity.showAlertDialog(builder);
    }

    private void startAndOpenSecretChat(LaunchActivity activity, int accountNum, TLRPC.User user) {
        SecretChatHelper.getInstance(accountNum).startSecretChat(activity, user, new SecretChatHelper.SecretChatStartDelegate() {
            @Override
            public void onComplete(TLRPC.EncryptedChat encryptedChat) {
                if (activity.isFinishing() || encryptedChat == null || activity.getActionBarLayout() == null) {
                    return;
                }
                Bundle args = new Bundle();
                args.putInt("enc_id", encryptedChat.id);
                boolean removeLast = activity.getActionBarLayout().getFragmentStack().size() > 1;
                activity.getActionBarLayout().presentFragment(new ChatActivity(args), removeLast);
            }

            @Override
            public void onError(TLRPC.TL_error error) {
            }

            @Override
            public boolean allowShowingDialogs() {
                return true;
            }
        });
    }

    private void forwardStrippedUri(LaunchActivity activity, Uri originalUri) {
        Uri strippedUri = LinkParser.stripPtgActionParam(originalUri);
        if (strippedUri != null) {
            Browser.openAsInternalIntent(activity, strippedUri.toString());
        }
    }

    private void showWrongLinkAlert(LaunchActivity activity) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        AndroidUtilities.runOnUIThread(() -> {
            if (!activity.isFinishing()) {
                activity.showAlertDialog(AlertsCreator.createSimpleAlert(activity, LocaleController.getString(R.string.IncorrectPartisanLink)));
            }
        });
    }

    private void showBlockedUserAlert(LaunchActivity activity) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        AndroidUtilities.runOnUIThread(() -> {
            if (!activity.isFinishing()) {
                activity.showAlertDialog(AlertsCreator.createSimpleAlert(activity, LocaleController.getString(R.string.OpenSecretChatBlockedUser)));
            }
        });
    }
}
