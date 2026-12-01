package org.telegram.messenger.partisan.links;

import android.net.Uri;

import org.telegram.ui.LaunchActivity;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

class LinkParser {
    private static final String ACTION_KEY = "ptg-action";
    private final Uri uri;

    public LinkParser(Uri uri) {
        this.uri = normalizeUri(uri);
    }

    // Android treats `tg:resolve?...` (no `//`) as opaque, so getQueryParameter()/getHost()
    // fail unless rewritten to `tg://...`.
    static Uri normalizeUri(Uri uri) {
        if (uri == null || !uri.isOpaque()) {
            return uri;
        }
        String scheme = uri.getScheme();
        if (!"tg".equalsIgnoreCase(scheme) || uri.getAuthority() != null) {
            return uri;
        }
        String ssp = uri.getSchemeSpecificPart();
        if (ssp == null) {
            return uri;
        }
        return Uri.parse(scheme + "://" + ssp);
    }

    static Uri stripPtgActionParam(Uri uri) {
        if (uri == null) {
            return null;
        }
        Uri normalized = normalizeUri(uri);
        String encodedQuery = normalized.getEncodedQuery();
        if (encodedQuery == null || encodedQuery.isEmpty()) {
            return normalized;
        }
        StringBuilder filteredQuery = new StringBuilder();
        boolean removedAny = false;
        for (String part : encodedQuery.split("&")) {
            if (part.isEmpty()) {
                continue;
            }
            int eqIndex = part.indexOf('=');
            String rawKey = eqIndex >= 0 ? part.substring(0, eqIndex) : part;
            if (ACTION_KEY.equals(Uri.decode(rawKey))) {
                removedAny = true;
                continue;
            }
            if (filteredQuery.length() > 0) {
                filteredQuery.append('&');
            }
            filteredQuery.append(part);
        }
        if (!removedAny) {
            return normalized;
        }
        Uri.Builder builder = normalized.buildUpon();
        builder.encodedQuery(filteredQuery.length() > 0 ? filteredQuery.toString() : null);
        return builder.build();
    }

    Uri getNormalizedUri() {
        return uri;
    }

    boolean isPartisanLink() {
        return getActionName() != null;
    }

    String getActionName() {
        if (uri == null) {
            return null;
        }
        try {
            if (isTelegramLink()) {
                String action = uri.getQueryParameter(ACTION_KEY);
                if (action == null || action.trim().isEmpty()) {
                    return null;
                }
                return action.trim();
            } else {
                return null;
            }
        } catch (UnsupportedOperationException ignore) {
            return null;
        }
    }

    private boolean isTelegramLink() {
        String scheme = uri.getScheme();
        if ("tg".equalsIgnoreCase(scheme)) {
            return true;
        }
        if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
            return false;
        }
        return isTelegramHost();
    }

    private boolean isTelegramHost() {
        String host = uri.getHost();
        if (host == null) {
            return false;
        }
        String lowerHost = host.toLowerCase(Locale.US);
        return "t.me".equals(lowerHost)
                || "telegram.me".equals(lowerHost)
                || "telegram.dog".equals(lowerHost)
                || LaunchActivity.PREFIX_T_ME_PATTERN.matcher(lowerHost).find();
    }

    Map<String, String> getActionParams() {
        if (uri == null) {
            return Collections.emptyMap();
        }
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
