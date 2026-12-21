package org.telegram.messenger.partisan.deferredactions;

import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.partisan.PartisanLog;
import org.telegram.messenger.partisan.Utils;

import java.util.List;

public class DeferredActions {
    private static final DeferredActionStore store = new DeferredActionStore();
    private static volatile boolean pendingSharedConfigClear;

    public static void add(DeferredAction action) {
        store.add(action);
    }

    public static void addAndRun(DeferredAction action) {
        store.add(action);
        runAction(action);
    }

    public static void remove(DeferredAction action) {
        store.removeById(action.id);
    }

    public static void removeByKey(String key) {
        store.removeByKey(key);
    }

    public static DeferredAction findPending(String key) {
        return store.findByKey(key);
    }

    public static void runPendingBeforeAccountsInit() {
        List<DeferredAction> pending = store.getByPhase(DeferredAction.StartupPhase.BEFORE_ACCOUNTS_INIT);
        for (DeferredAction action : pending) {
            runAction(action);
        }
    }

    static void markSharedConfigClearNeeded() {
        pendingSharedConfigClear = true;
    }

    public static void runPendingAfterAccountsInit() {
        boolean clearSharedConfig = pendingSharedConfigClear;
        pendingSharedConfigClear = false;
        List<DeferredAction> pending = store.getByPhase(DeferredAction.StartupPhase.AFTER_ACCOUNTS_INIT);
        if (!clearSharedConfig && pending.isEmpty()) {
            return;
        }
        // Single UI-thread dispatch preserves FIFO order even when postInitApplication runs off-UI.
        Utils.runOnUIThreadAsSoonAsPossible(() -> {
            if (clearSharedConfig) {
                SharedConfig.clearConfig();
            }
            for (DeferredAction action : pending) {
                runAction(action);
            }
        });
    }

    private static void runAction(DeferredAction action) {
        try {
            action.execute(() -> remove(action));
        } catch (Exception e) {
            PartisanLog.e("DeferredActions: action failed: " + action.getKey(), e);
        }
    }
}
