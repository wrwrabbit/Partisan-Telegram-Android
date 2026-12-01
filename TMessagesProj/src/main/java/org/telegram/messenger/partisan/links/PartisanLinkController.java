package org.telegram.messenger.partisan.links;

import android.content.Context;
import android.net.Uri;

import org.telegram.messenger.BaseController;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.fakepasscode.FakePasscodeUtils;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public class PartisanLinkController extends BaseController {
    private static volatile PartisanLinkController[] Instance = new PartisanLinkController[UserConfig.MAX_ACCOUNT_COUNT];
    private final Map<String, List<PartisanLinkHandler>> linkHandlers = new ConcurrentHashMap<>();

    public static PartisanLinkController getInstance(int num) {
        PartisanLinkController localInstance = Instance[num];
        if (localInstance == null) {
            synchronized (PartisanLinkController.class) {
                localInstance = Instance[num];
                if (localInstance == null) {
                    Instance[num] = localInstance = new PartisanLinkController(num);
                }
            }
        }
        return localInstance;
    }

    private PartisanLinkController(int num) {
        super(num);
        addActionHandler(OpenSecretChatLinkHandler.ACTION_NAME, OpenSecretChatLinkHandler.getInstance());
    }

    public void addActionHandler(String actionName, PartisanLinkHandler handler) {
        List<PartisanLinkHandler> handlers = linkHandlers.computeIfAbsent(actionName, k -> new CopyOnWriteArrayList<>());
        synchronized (handlers) {
            if (!handlers.contains(handler)) {
                handlers.add(handler);
            }
        }
    }

    public void removeActionHandler(String actionName, PartisanLinkHandler handler) {
        List<PartisanLinkHandler> handlers = linkHandlers.get(actionName);
        if (handlers != null) {
            synchronized (handlers) {
                handlers.remove(handler);
            }
        }
    }

    public boolean tryProcessAction(Context context, Uri uri) {
        LinkParser parser = new LinkParser(uri);
        if (FakePasscodeUtils.isFakePasscodeActivated() || !parser.isPartisanLink()) {
            return false;
        }
        Uri normalizedUri = parser.getNormalizedUri();
        String actionName = parser.getActionName();
        Map<String, String> params = parser.getActionParams();
        boolean consumed = false;
        for (PartisanLinkHandler handler : getLinkHandlers(actionName)) {
            if (handler.handleLinkAction(context, currentAccount, normalizedUri, params)) {
                consumed = true;
            }
        }
        return consumed;
    }

    private List<PartisanLinkHandler> getLinkHandlers(String actionName) {
        List<PartisanLinkHandler> handlers = linkHandlers.get(actionName);
        if (handlers != null && !handlers.isEmpty()) {
            return handlers;
        }
        return Collections.singletonList(new UnknownActionLinkHandler());
    }
}
