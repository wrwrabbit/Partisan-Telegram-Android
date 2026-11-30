package org.telegram.messenger.partisan.links;

import android.net.Uri;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

class LinkParser {
    private static final String TARGET_HOST = "t.me";
    private static final String TARGET_GROUP = "cpartisans_security";
    private static final String ACTION_KEY = "ptg-action";
    private final Uri uri;

    public LinkParser(Uri uri) {
        this.uri = uri;
    }

    boolean isPartisanLink() {
        return getActionName() != null;
    }

    String getActionName() {
        try {
            if (isSchemeValid() && isHostValid() && isGroupValid()) {
                String action = uri.getQueryParameter(ACTION_KEY);
                if (action == null || action.trim().isEmpty()) {
                    return null;
                }
                return action;
            } else {
                return null;
            }
        } catch (UnsupportedOperationException ignore) {
            return null;
        }
    }

    private boolean isSchemeValid() {
        String scheme = uri.getScheme();
        return "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
    }

    private boolean isHostValid() {
        String host = uri.getHost();
        return host != null && host.equalsIgnoreCase(TARGET_HOST);
    }

    private boolean isGroupValid() {
        List<String> pathSegments = uri.getPathSegments();
        return pathSegments != null
                && !pathSegments.isEmpty()
                && pathSegments.get(0).equalsIgnoreCase(TARGET_GROUP);
    }

    Map<String, String> getActionParams() {
        try {
            Set<String> parameterNames = uri.getQueryParameterNames();
            Map<String, String> params = new HashMap<>();
            for (String name : parameterNames) {
                String value = uri.getQueryParameter(name);
                if (value != null) {
                    params.put(name, value);
                }
            }
            return params;
        } catch (Exception ignore) {
            return Collections.emptyMap();
        }
    }
}
