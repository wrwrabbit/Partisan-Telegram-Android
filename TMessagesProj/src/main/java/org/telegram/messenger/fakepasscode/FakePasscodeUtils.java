package org.telegram.messenger.fakepasscode;

import android.os.SystemClock;
import android.text.TextUtils;

import org.telegram.messenger.ContactsController;
import org.telegram.messenger.LocationController;
import org.telegram.messenger.LocationSharingService;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationsController;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.fakepasscode.results.ActionsResult;
import org.telegram.messenger.fakepasscode.results.RemoveChatsResult;
import org.telegram.messenger.fakepasscode.results.TelegramMessageResult;
import org.telegram.messenger.partisan.deferredactions.ClearProxiesDeferredAction;
import org.telegram.messenger.partisan.deferredactions.DeferredActions;
import org.telegram.messenger.partisan.settings.TesterSettings;
import org.telegram.messenger.partisan.Utils;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_stories;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.NotificationsSettingsActivity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.stream.Collectors;

public class FakePasscodeUtils {
    public static FakePasscode getActivatedFakePasscode() {
        if (SharedConfig.fakePasscodeActivatedIndex > -1
                && SharedConfig.fakePasscodeActivatedIndex < SharedConfig.fakePasscodes.size()) {
            FakePasscode fakePasscode = SharedConfig.fakePasscodes.get(SharedConfig.fakePasscodeActivatedIndex);
            if (fakePasscode.activated) {
                return fakePasscode;
            }
        }
        return null;
    }

    public static boolean isFakePasscodeActivated() {
        return getActivatedFakePasscode() != null;
    }

    public static boolean isHideProxies() {
        return DeferredActions.findPending(ClearProxiesDeferredAction.KEY) != null;
    }

    public static void enterPasswordlessModeAfterLogout() {
        FakePasscode activated = getActivatedFakePasscode();
        if (activated != null) {
            activated.checkPasswordlessMode();
        }
    }

    private static ActionsResult getActivatedActionsResult() {
        if (isFakePasscodeActivated()) {
            return getActivatedFakePasscode().actionsResult.merge(SharedConfig.fakePasscodeActionsResult);
        } else {
            return SharedConfig.fakePasscodeActionsResult;
        }
    }

    public static ActionsResult getJustActivatedActionsResult() {
        ActionsResult result = getActivatedActionsResult();
        if (result != null && result.isJustActivated()) {
            return result;
        }
        return null;
    }

    public static RemoveChatsResult getJustActivatedRemoveChatsResult(int accountNum) {
        ActionsResult result = getActivatedActionsResult();
        if (result != null && result.isJustActivated()) {
            return result.getRemoveChatsResult(accountNum);
        }
        return null;
    }

    public static String getFakePhoneNumber(int accountNum) {
        ActionsResult actionsResult = getActivatedActionsResult();
        if (actionsResult != null) {
            String number = actionsResult.getFakePhoneNumber(accountNum);
            if (number != null) {
                return number;
            }
        }
        return TesterSettings.phoneOverride.get().orElse("");
    }

    public static String getFakePhoneNumber(int accountNum, String fallback) {
        String fakeNumber = getFakePhoneNumber(accountNum);
        if (TextUtils.isEmpty(fakeNumber)) {
            return fallback;
        } else {
            return fakeNumber;
        }
    }

    public static String getFakePhoneNumberIfSelf(int accountNum, TLRPC.User user) {
        if (user == null) {
            return "";
        }
        if (UserConfig.getInstance(accountNum).clientUserId != user.id) {
            return user.phone;
        }
        String fakeNumber = getFakePhoneNumber(accountNum);
        if (TextUtils.isEmpty(fakeNumber)) {
            return user.phone;
        } else {
            return fakeNumber;
        }
    }

    public static <T> List<T> filterItems(List<T> items, Optional<Integer> account, BiPredicate<T, ChatFilter> filter) {
        FakePasscode passcode = getActivatedFakePasscode();
        ActionsResult actionsResult = getActivatedActionsResult();
        if ((passcode == null && actionsResult == null) || items == null || (passcode != null && !passcode.activated)) {
            return items;
        }
        List<T> filteredItems = items;
        for (ChatFilter chatFilter : actionsResult.getChatFilters(account)) {
            filteredItems = filteredItems.stream().filter(i -> filter.test(i, chatFilter)).collect(Collectors.toList());
        }
        if (passcode != null) {
            for (AccountActions actions : passcode.getFilteredAccountActions()) {
                Integer accountNum = actions.getAccountNum();
                if (accountNum != null && (!account.isPresent() ||  accountNum.equals(account.get()))) {
                    filteredItems = filteredItems.stream().filter(i -> filter.test(i, actions.getRemoveChatsAction())).collect(Collectors.toList());
                }
            }
        }
        return new FilteredArrayList<>(filteredItems, items);
    }

    public static List<TLRPC.Dialog> filterDialogs(List<TLRPC.Dialog> dialogs, Optional<Integer> account) {
        List<TLRPC.Dialog> filteredDialogs = filterItems(dialogs, account, (dialog, filter) -> !filter.isHideChat(Utils.getChatOrUserId(dialog.id, account)));
        if (!isFakePasscodeActivated() || !account.isPresent()) {
            return filteredDialogs;
        }

        MessagesController messagesController = MessagesController.getInstance(account.get());
        List<TLRPC.Dialog> filteredDialogsWithoutEncryptedGroups = filteredDialogs.stream()
                .filter(d -> !messagesController.isEncryptedGroup(d.id))
                .collect(Collectors.toList());
        return new FilteredArrayList<>(filteredDialogsWithoutEncryptedGroups, filteredDialogs);
    }

    public static List<TLRPC.TL_topPeer> filterHints(List<TLRPC.TL_topPeer> hints, int account) {
        return filterItems(hints, Optional.of(account), (peer, filter) ->
                !filter.isHideChat(peer.peer.chat_id)
                        && !filter.isHideChat(peer.peer.channel_id)
                        && !filter.isHideChat(peer.peer.user_id));
    }

    public static List<TLRPC.Peer> filterPeers(List<TLRPC.Peer> peers, int account) {
        return filterItems(peers, Optional.of(account), (peer, filter) -> !filter.isHidePeer(peer));
    }

    public static List<TLRPC.TL_sendAsPeer> filterSendAsPeers(List<TLRPC.TL_sendAsPeer> peers, int account) {
        return filterItems(peers, Optional.of(account), (peer, filter) -> !filter.isHidePeer(peer.peer));
    }

    public static List<TLRPC.InputPeer> filterInputPeers(List<TLRPC.InputPeer> peers, int account) {
        return filterItems(peers, Optional.of(account), (peer, filter) ->
                !filter.isHideChat(peer.chat_id)
                && !filter.isHideChat(peer.channel_id)
                && !filter.isHideChat(peer.user_id));
    }

    public static boolean isHidePeer(TLRPC.Peer peer, int account) {
        FakePasscode passcode = getActivatedFakePasscode();
        ActionsResult actionsResult = getActivatedActionsResult();
        if ((passcode == null && actionsResult == null) || peer == null) {
            return false;
        }
        if (actionsResult.getChatFilters(Optional.of(account)).stream().anyMatch(filter -> filter.isHidePeer(peer))) {
            return true;
        }
        if (passcode != null) {
            for (AccountActions actions : passcode.getFilteredAccountActions()) {
                Integer accountNum = actions.getAccountNum();
                if (accountNum != null && accountNum.equals(account)) {
                    return actions.getRemoveChatsAction().isHidePeer(peer);
                }
            }
        }
        return false;
    }

    public static List<TLRPC.TL_contact> filterContacts(List<TLRPC.TL_contact> contacts, int account) {
        return filterItems(contacts, Optional.of(account), (contact, filter) -> !filter.isHideChat(contact.user_id));
    }

    public static List<Long> filterDialogIds(List<Long> ids, int account) {
        return filterItems(ids, Optional.of(account), (id, filter) -> !filter.isHideChat(id));
    }

    public static List<MessagesController.DialogFilter> filterFolders(List<MessagesController.DialogFilter> folders, int account) {
        return filterItems(folders, Optional.of(account), (folder, filter) -> !filter.isHideFolder(folder.id));
    }

    public static List<NotificationsSettingsActivity.NotificationException> filterNotificationExceptions(
            List<NotificationsSettingsActivity.NotificationException> exceptions, int account) {
        if (exceptions == null) {
            return null;
        }
        return filterItems(exceptions, Optional.of(account), (e, filter) -> !filter.isHideChat(e.did));
    }

    public static List<TL_stories.PeerStories> filterStories(List<TL_stories.PeerStories> stories, int account) {
        if (stories == null) {
            return null;
        }
        return filterItems(stories, Optional.of(account), (s, filter) -> !filter.isHidePeer(s.peer));
    }

    public static List<TLRPC.GroupCallParticipant> filterGroupCallParticipants(List<TLRPC.GroupCallParticipant> participants, int account) {
        if (participants == null) {
            return null;
        }
        return FakePasscodeUtils.filterItems(participants, Optional.of(account),
                (participant, filter) -> participant.peer == null || !filter.isHidePeer(participant.peer)
        );
    }

    public static ArrayList<Object> filterPhoneBookSection(ArrayList<Object> phoneBookSection, int account) {
        if (phoneBookSection == null) {
            return null;
        }
        return (ArrayList<Object>) FakePasscodeUtils.filterItems(phoneBookSection, Optional.of(account),
                (object, filter) -> {
                    TLRPC.User user;
                    if (object instanceof ContactsController.Contact) {
                        user = ((ContactsController.Contact) object).user;
                    } else {
                        user = (TLRPC.User) object;
                    }
                    return user == null || !filter.isHideChat(user.id);
                }
        );
    }

    public static boolean isHideChat(long chatId, int account) {
        FakePasscode passcode = getActivatedFakePasscode();
        ActionsResult actionsResult = getActivatedActionsResult();
        if (passcode == null && actionsResult == null) {
            return false;
        }
        if (actionsResult.getChatFilters(Optional.of(account)).stream().anyMatch(filter -> filter.isHideChat(chatId))) {
            return true;
        }
        if (passcode != null) {
            AccountActions actions = passcode.getAccountActions(account);
            return actions != null && actions.getRemoveChatsAction().isHideChat(chatId);
        } else {
            return false;
        }
    }

    public static boolean isHideFolder(int folderId, int account) {
        FakePasscode passcode = getActivatedFakePasscode();
        ActionsResult actionsResult = getActivatedActionsResult();
        if (passcode == null && actionsResult == null) {
            return false;
        }
        if (actionsResult.getChatFilters(Optional.of(account)).stream().anyMatch(filter -> filter.isHideFolder(folderId))) {
            return true;
        }
        if (passcode != null) {
            AccountActions actions = passcode.getAccountActions(account);
            return actions != null && actions.getRemoveChatsAction().isHideFolder(folderId);
        } else {
            return false;
        }
    }

    public static boolean isHideAccount(int account) {
        return isHideAccount(account, false);
    }

    public static boolean isHideAccount(int account, boolean strictHiding) {
        FakePasscode passcode = getActivatedFakePasscode();
        ActionsResult actionsResult = getActivatedActionsResult();
        if (passcode == null && actionsResult == null) {
            return false;
        }
        if (actionsResult.isHideAccount(account, strictHiding)) {
            return true;
        }
        if (passcode != null) {
            AccountActions actions = passcode.getAccountActions(account);
            return actions != null && actions.isHideAccount(strictHiding);
        } else {
            return false;
        }
    }

    public static ArrayList<Long> getVisibleLoggedInAccountIds() {
        ArrayList<Long> ids = new ArrayList<>();
        for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
            if (isHideAccount(account)) {
                continue;
            }
            UserConfig config = UserConfig.getInstance(account);
            if (config.isClientActivated()) {
                ids.add(config.getClientUserId());
            }
        }
        return ids;
    }

    public static boolean autoAddHidingsToAllFakePasscodes() {
        ActionsResultIdHashRunnable.start();
        boolean result = false;
        for (FakePasscode fakePasscode: SharedConfig.fakePasscodes) {
            result |= fakePasscode.autoAddAccountHidings();
        }
        return result;
    }

    public static void cleanupHiddenAccountSystemNotifications() {
        Map<Integer, Boolean> hideMap = getLogoutOrHideAccountMap();
        for (int i = 0; i < UserConfig.MAX_ACCOUNT_COUNT; i++) {
            Boolean hidden = hideMap.get(i);
            if (hidden != null && hidden) {
                NotificationsController.getInstance(i).cleanupSystemSettings();
            }
        }
    }

    public static void checkPendingRemovalChats() {
        if (RemoveChatsAction.pendingRemovalChatsChecked) {
            return;
        }
        FakePasscode passcode = getActivatedFakePasscode();
        if (passcode != null) {
            for (AccountActions actions : passcode.accountActions) {
                actions.getRemoveChatsAction().checkPendingRemovalChats();
            }
        }
        RemoveChatsAction.pendingRemovalChatsChecked = true;
    }

    public static Map<Integer, Boolean> getLogoutOrHideAccountMap() {
        Map<Integer, Boolean> result = new HashMap<>();
        for (int i = 0; i < UserConfig.MAX_ACCOUNT_COUNT; i++) {
            if (isLogOutOrHideAccountInAnyFakePasscode(i)) {
                result.put(i, true);
            } else {
                result.put(i, UserConfig.getInstance(i).isClientActivated() ? false : null);
            }
        }
        return result;
    }

    public static boolean isLogOutOrHideAccountInAnyFakePasscode(int account) {
        return SharedConfig.fakePasscodes.stream()
                .map(passcode -> passcode.getAccountActions(account))
                .anyMatch(actions -> actions != null && actions.isLogOutOrHideAccount());
    }

    public static boolean isHideOrRemoveDialogInAnyFakePasscode(long dialogId, int account) {
        return SharedConfig.fakePasscodes.stream()
                .map(passcode -> passcode.getAccountActions(account))
                .anyMatch(actions -> actions != null
                        && (actions.getRemoveChatsAction().contains(dialogId)
                            || actions.getRemoveChatsAction().contains(-dialogId)));
    }

    public static boolean isHideMessage(int accountNum, Long dialogId, Integer messageId) {
        return isHideMessage(accountNum, dialogId, messageId, false);
    }

    public static boolean isHideMessage(int accountNum, Long dialogId, Integer messageId, boolean strictHiding) {
        FakePasscode passcode = getActivatedFakePasscode();
        ActionsResult actionsResult = getActivatedActionsResult();
        if (passcode == null && actionsResult == null) {
            return false;
        }


        if (actionsResult.getChatFilters(Optional.of(accountNum)).stream().anyMatch(filter -> filter.isHideChat(dialogId, strictHiding))) {
            return true;
        }
        if (passcode != null) {
            AccountActions actions = passcode.getAccountActions(accountNum);
            if (actions != null) {
                RemoveChatsAction removeChatsAction = passcode.getAccountActions(accountNum).getRemoveChatsAction();
                boolean hideAccount = passcode.getAccountActions(accountNum).isHideAccount(strictHiding);
                if (hideAccount || removeChatsAction.isHideChat(dialogId, strictHiding)) {
                    return true;
                }
            }
        }

        if (messageId != null) {
            TelegramMessageResult telegramMessageResult = actionsResult.getTelegramMessageResult(accountNum);
            if (telegramMessageResult != null && telegramMessageResult.isSosMessage(dialogId, messageId)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isPreventMessageSaving(int accountNum, long dialogId) {
        FakePasscode passcode = getActivatedFakePasscode();
        ActionsResult actionsResult = getActivatedActionsResult();
        if (passcode == null && actionsResult == null) {
            return false;
        }
        if (actionsResult != null
                && actionsResult.getChatFilters(Optional.of(accountNum)).stream()
                    .anyMatch(filter -> filter.isRemoveNewMessagesFromChat(dialogId))) {
            return true;
        }
        return passcode != null && passcode.isPreventMessageSaving(accountNum, dialogId);
    }

    public static boolean hasActiveChatFilters(int accountNum) {
        FakePasscode passcode = getActivatedFakePasscode();
        ActionsResult actionsResult = getActivatedActionsResult();
        if (passcode == null && actionsResult == null) {
            return false;
        }
        if (actionsResult != null && !actionsResult.getChatFilters(Optional.of(accountNum)).isEmpty()) {
            return true;
        }
        return passcode != null && passcode.getAccountActions(accountNum) != null;
    }

    public static boolean isSosMessage(int accountNum, Long dialogId, int messageId) {
        ActionsResult actionsResult = getActivatedActionsResult();
        if (!isFakePasscodeActivated() && actionsResult == null) {
            return false;
        }

        TelegramMessageResult telegramMessageResult = actionsResult.getTelegramMessageResult(accountNum);
        return telegramMessageResult != null && telegramMessageResult.isSosMessage(dialogId, messageId);
    }

    public static FakePasscode getFingerprintFakePasscode() {
        for (FakePasscode passcode : SharedConfig.fakePasscodes) {
            if (passcode.activateByFingerprint) {
                return passcode;
            }
        }
        return null;
    }

    public static boolean isPreventStickersBulletin() {
        FakePasscode passcode = getActivatedFakePasscode();
        if (passcode == null) {
            return false;
        }
        return passcode.accountActions.stream().anyMatch(AccountActions::isPreventStickersBulletin);
    }

    public static boolean isNeedSwitchAccount() {
        if (!isFakePasscodeActivated()) {
            return false;
        }
        boolean isCurrentAccountCorrect = false;
        boolean hasPremium = false;
        int accountIndex = 0;
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            UserConfig userConfig = UserConfig.getInstance(a);
            if (userConfig.isClientActivated() && !FakePasscodeUtils.isHideAccount(a, false)) {
                if (a == UserConfig.selectedAccount) {
                    isCurrentAccountCorrect = true;
                    break;
                }
                accountIndex++;
                hasPremium |= userConfig.isPremium();
                int maxAccountCount = hasPremium
                        ? UserConfig.FAKE_PASSCODE_MAX_PREMIUM_ACCOUNT_COUNT
                        : UserConfig.FAKE_PASSCODE_MAX_ACCOUNT_COUNT;
                if (accountIndex >= maxAccountCount) {
                    break;
                }
            }
        }
        return !isCurrentAccountCorrect;
    }

    private static boolean isFakePasscodeWithTimerExist() {
        return SharedConfig.fakePasscodes.stream().anyMatch(f -> f.activateByTimerTime != null);
    }

    public static void updateLastPauseFakePasscodeTime() {
        if (SharedConfig.lastPauseFakePasscodeTime == 0 && isFakePasscodeWithTimerExist()) {
            SharedConfig.lastPauseFakePasscodeTime = SystemClock.elapsedRealtime() / 1000;
        }
    }

    private static int getActivatePasscodeTimerDuration() {
        FakePasscode activePasscode = getActivatedFakePasscode();
        return activePasscode != null && activePasscode.activateByTimerTime != null
                ? activePasscode.activateByTimerTime
                : 0;
    }

    public static synchronized void tryActivateByTimer() {
        tryActivateByTimer(false);
    }

    public static synchronized void tryActivateByTimer(boolean force) {
        try {
            if (SharedConfig.lastPauseFakePasscodeTime == 0) {
                return;
            }
            long uptime = SystemClock.elapsedRealtime() / 1000;
            long duration = Math.max(uptime - SharedConfig.lastPauseFakePasscodeTime, force ? 1 : 0);
            if (!force && SharedConfig.isAppLocked() && LaunchActivity.isResumed && duration < 30) {
                return; // Don't activate if PasscodeView is shown
            }
            List<FakePasscode> sortedPasscodes = SharedConfig.fakePasscodes.stream()
                    .filter(p -> p.activateByTimerTime != null && getActivatePasscodeTimerDuration() < p.activateByTimerTime && p.activateByTimerTime <= duration)
                    .sorted(Comparator.comparingLong(p -> p.activateByTimerTime))
                    .collect(Collectors.toList());
            if (!sortedPasscodes.isEmpty()) {
                for (FakePasscode passcode : sortedPasscodes) {
                    passcode.executeActions();
                }
                FakePasscode lastPasscode = sortedPasscodes.get(sortedPasscodes.size() - 1);
                SharedConfig.fakePasscodeActivated(SharedConfig.fakePasscodes.indexOf(lastPasscode));
                SharedConfig.saveConfig();
            }
        } catch (Exception ignore) {
        }
    }

    public static void hideFakePasscodeTraces() {
        Utils.updateMessagesPreview();
        if (LocationController.getLocationsCount() == 0) {
            LocationSharingService.hidePausedNotification();
        }
    }
}
