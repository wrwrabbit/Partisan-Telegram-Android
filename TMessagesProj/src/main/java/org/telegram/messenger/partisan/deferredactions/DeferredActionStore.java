package org.telegram.messenger.partisan.deferredactions;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.partisan.PartisanLog;

import java.util.ArrayList;
import java.util.List;

class DeferredActionStore {
    private static final String PREFS_NAME = "deferred_actions";
    private static final String ACTIONS_KEY = "actions";

    static class ActionsWrapper {
        public List<DeferredAction> actions = new ArrayList<>();

        public ActionsWrapper() {
        }

        ActionsWrapper(List<DeferredAction> actions) {
            this.actions = actions;
        }
    }

    private boolean loaded;
    private final List<DeferredAction> actions = new ArrayList<>();

    synchronized void add(DeferredAction action) {
        ensureLoaded();
        String key = action.getKey();
        actions.removeIf(existing -> key.equals(existing.getKey()));
        actions.add(action);
        save();
    }

    synchronized void removeById(String id) {
        ensureLoaded();
        if (actions.removeIf(existing -> id.equals(existing.id))) {
            save();
        }
    }

    synchronized void removeByKey(String key) {
        ensureLoaded();
        if (actions.removeIf(existing -> key.equals(existing.getKey()))) {
            save();
        }
    }

    synchronized DeferredAction findByKey(String key) {
        ensureLoaded();
        for (DeferredAction action : actions) {
            if (key.equals(action.getKey())) {
                return action;
            }
        }
        return null;
    }

    synchronized List<DeferredAction> getByPhase(DeferredAction.StartupPhase phase) {
        ensureLoaded();
        List<DeferredAction> result = new ArrayList<>();
        for (DeferredAction action : actions) {
            if (action.getStartupPhase() == phase) {
                result.add(action);
            }
        }
        return result;
    }

    private void ensureLoaded() {
        if (loaded) {
            return;
        }
        loaded = true;
        String json = getPreferences().getString(ACTIONS_KEY, null);
        if (json == null) {
            return;
        }
        try {
            ActionsWrapper wrapper = SharedConfig.fromJson(json, ActionsWrapper.class);
            if (wrapper != null && wrapper.actions != null) {
                for (DeferredAction action : wrapper.actions) {
                    if (action != null) {
                        actions.add(action);
                    }
                }
            }
        } catch (Exception e) {
            PartisanLog.e("DeferredActionStore: failed to load deferred actions", e);
        }
    }

    private void save() {
        SharedPreferences.Editor editor = getPreferences().edit();
        if (actions.isEmpty()) {
            editor.remove(ACTIONS_KEY).commit();
            return;
        }
        try {
            String json = SharedConfig.toJson(new ActionsWrapper(actions));
            editor.putString(ACTIONS_KEY, json).commit();
        } catch (Exception e) {
            PartisanLog.e("DeferredActionStore: failed to save deferred actions", e);
        }
    }

    private SharedPreferences getPreferences() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }
}
