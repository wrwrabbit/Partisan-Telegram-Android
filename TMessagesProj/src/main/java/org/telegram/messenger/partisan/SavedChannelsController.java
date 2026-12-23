package org.telegram.messenger.partisan;

import android.text.TextUtils;
import android.util.SparseArray;

import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.fakepasscode.FakePasscodeUtils;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

public class SavedChannelsController {
    public static final String DEFAULT_SAVED_CHANNELS = "cpartisans_security";

    private static final SparseArray<SavedChannelsController> instances = new SparseArray<>();

    private final int currentAccount;

    private SavedChannelsController(int account) {
        this.currentAccount = account;
    }

    public static SavedChannelsController getInstance(int account) {
        SavedChannelsController instance = instances.get(account);
        if (instance == null) {
            instance = new SavedChannelsController(account);
            instances.put(account, instance);
        }
        return instance;
    }

    private UserConfig getUserConfig() {
        return UserConfig.getInstance(currentAccount);
    }

    public List<String> getPinnedSavedChannels() {
        return getUserConfig().pinnedSavedChannels;
    }

    public static boolean hasCustomSavedChannels(UserConfig config) {
        List<String> defaults = getDefaultChannels();
        if (defaults.size() != config.savedChannels.size() || !defaults.containsAll(config.savedChannels)) {
            return true;
        }
        return !defaults.equals(config.pinnedSavedChannels);
    }

    public void resetAndClearCache() {
        UserConfig config = getUserConfig();
        List<String> defaults = getDefaultChannels();
        config.savedChannels = new HashSet<>(defaults);
        config.pinnedSavedChannels = new ArrayList<>(defaults);
        SavedChannelsDataCache.getInstance(currentAccount).clear();
    }

    private String getPrimaryChannelUsername(TLRPC.Chat chat) {
        if (chat == null) {
            return null;
        }
        if (!TextUtils.isEmpty(chat.username)) {
            return chat.username;
        }
        if (chat.usernames != null) {
            for (TLRPC.TL_username u : chat.usernames) {
                if (u != null && u.active && !TextUtils.isEmpty(u.username)) {
                    return u.username;
                }
            }
        }
        return null;
    }

    public static boolean matchesChatUsername(TLRPC.Chat chat, String username) {
        if (chat == null || TextUtils.isEmpty(username)) {
            return false;
        }
        if (!TextUtils.isEmpty(chat.username) && chat.username.equalsIgnoreCase(username)) {
            return true;
        }
        if (chat.usernames != null) {
            for (TLRPC.TL_username u : chat.usernames) {
                if (u != null && !TextUtils.isEmpty(u.username) && u.username.equalsIgnoreCase(username)) {
                    return true;
                }
            }
        }
        return false;
    }

    private String findSavedChannelUsername(TLRPC.Chat chat) {
        if (chat == null) {
            return null;
        }
        for (String saved : getUserConfig().savedChannels) {
            if (matchesChatUsername(chat, saved)) {
                return saved;
            }
        }
        return null;
    }

    public String findSavedOrPrimaryUsername(TLRPC.Chat chat) {
        String saved = findSavedChannelUsername(chat);
        return saved != null ? saved : getPrimaryChannelUsername(chat);
    }

    public int getPinnedIndex(TLRPC.Chat chat) {
        if (chat == null) {
            return -1;
        }
        List<String> pinned = getUserConfig().pinnedSavedChannels;
        for (int i = 0; i < pinned.size(); i++) {
            if (matchesChatUsername(chat, pinned.get(i))) {
                return i;
            }
        }
        return -1;
    }

    private int getPinnedIndex(String username) {
        if (TextUtils.isEmpty(username)) {
            return -1;
        }
        List<String> pinned = getUserConfig().pinnedSavedChannels;
        for (int i = 0; i < pinned.size(); i++) {
            if (username.equalsIgnoreCase(pinned.get(i))) {
                return i;
            }
        }
        return -1;
    }

    public boolean isPinned(TLRPC.Chat chat) {
        return getPinnedIndex(chat) >= 0;
    }

    public boolean isPinned(String username) {
        return getPinnedIndex(username) >= 0;
    }

    public void setPinned(String username, boolean pin) {
        if (TextUtils.isEmpty(username)) {
            return;
        }
        List<String> pinned = getUserConfig().pinnedSavedChannels;
        if (pin) {
            if (!isPinned(username)) {
                pinned.add(username);
            }
        } else {
            pinned.removeIf(u -> username.equalsIgnoreCase(u));
        }
    }

    public boolean swapPinnedOrder(TLRPC.Chat first, TLRPC.Chat second) {
        int firstIdx = getPinnedIndex(first);
        int secondIdx = getPinnedIndex(second);
        if (firstIdx < 0 || secondIdx < 0) {
            return false;
        }
        UserConfig config = getUserConfig();
        Collections.swap(config.pinnedSavedChannels, firstIdx, secondIdx);
        config.saveConfig(true);
        return true;
    }

    public void removeChannels(Collection<String> usernames) {
        if (usernames == null || usernames.isEmpty()) {
            return;
        }
        UserConfig config = getUserConfig();
        config.savedChannels.removeIf(saved -> usernames.stream().anyMatch(u -> u != null && u.equalsIgnoreCase(saved)));
        config.pinnedSavedChannels.removeIf(pinned -> usernames.stream().anyMatch(u -> u != null && u.equalsIgnoreCase(pinned)));
    }

    public boolean saveChannel(TLRPC.Chat chat) {
        if (chat == null || isChannelSaved(chat)) {
            return false;
        }
        String username = getPrimaryChannelUsername(chat);
        if (!TextUtils.isEmpty(username)) {
            getUserConfig().savedChannels.add(username);
            return true;
        }
        return false;
    }

    public boolean isChannelSavingAllowed(TLRPC.Chat chat) {
        return !FakePasscodeUtils.isFakePasscodeActivated() && chat != null && SharedConfig.showSavedChannels
                && !isChannelSaved(chat) && getPrimaryChannelUsername(chat) != null;
    }

    private boolean isChannelSaved(TLRPC.Chat chat) {
        return findSavedChannelUsername(chat) != null;
    }

    private static List<String> getDefaultChannels() {
        List<String> defaults = new ArrayList<>(Arrays.asList(DEFAULT_SAVED_CHANNELS.split(",")));
        defaults.removeIf(TextUtils::isEmpty);
        return defaults;
    }
}
