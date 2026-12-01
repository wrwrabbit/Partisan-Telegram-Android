package org.telegram.messenger.partisan.links;

import android.net.Uri;
import android.text.TextUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.Utilities;
import org.telegram.ui.LaunchActivity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;

class UserLinkParser {
    private static final Set<String> RESERVED_HTTP_SEGMENTS = new HashSet<>(Arrays.asList(
            "sendgrams", "getpremium", "invoice", "addstyle", "oauth", "newbot", "boost"
    ));

    private static final List<String> RESERVED_HTTP_PREFIXES = Arrays.asList(
            "invoice/", "nft/", "bg/", "login/", "joinchat/", "addstickers/",
            "auction/", "stargift_auction/", "stargift_preview/", "call/",
            "addemoji/", "msg/", "share/", "setlanguage/", "addtheme/",
            "c/", "contact/", "folder/", "addlist/", "m/"
    );

    static class Target {
        final String username;
        final boolean openProfile;
        final String text;

        Target(String username, boolean openProfile, String text) {
            this.username = username;
            this.openProfile = openProfile;
            this.text = text;
        }
    }

    static Target parse(Uri uri) {
        if (uri == null) {
            return null;
        }
        String scheme = uri.getScheme();
        if ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme)) {
            return parseHttpTarget(uri);
        }
        if ("tg".equalsIgnoreCase(scheme)) {
            return parseTgTarget(uri);
        }
        return null;
    }

    private static Target parseHttpTarget(Uri uri) {
        String host = uri.getHost();
        if (host == null) {
            return null;
        }
        String lowerHost = host.toLowerCase(Locale.US);
        Matcher prefixMatcher = LaunchActivity.PREFIX_T_ME_PATTERN.matcher(lowerHost);
        boolean isPrefix = prefixMatcher.find();
        if (!"t.me".equals(lowerHost) && !"telegram.me".equals(lowerHost) && !"telegram.dog".equals(lowerHost) && !isPrefix) {
            return null;
        }
        if (isPrefix) {
            String encodedPath = TextUtils.isEmpty(uri.getEncodedPath()) ? "" : uri.getEncodedPath();
            String encodedQuery = TextUtils.isEmpty(uri.getEncodedQuery()) ? "" : "?" + uri.getEncodedQuery();
            uri = Uri.parse("https://t.me/" + prefixMatcher.group(1) + encodedPath + encodedQuery);
        }

        String path = uri.getPath();
        if (path == null || path.length() <= 1) {
            return null;
        }
        String trimmedPath = path.substring(1);

        if (trimmedPath.startsWith("+")) {
            String phone = trimmedPath.substring(1);
            if (!AndroidUtilities.isNumeric(phone) || uri.getQueryParameter("free") != null) {
                return null;
            }
            return new Target(phone, false, uri.getQueryParameter("text"));
        }

        ArrayList<String> segments = new ArrayList<>(uri.getPathSegments());
        if (segments.isEmpty() || isReservedHttpPath(trimmedPath, segments.get(0))) {
            return null;
        }
        if ("s".equals(segments.get(0))) {
            segments.remove(0);
        }
        if (segments.size() != 1 || hasNonUserQueryParams(uri)) {
            return null;
        }

        return new Target(
                segments.get(0),
                uri.getBooleanQueryParameter("profile", false),
                uri.getQueryParameter("text")
        );
    }

    private static boolean isReservedHttpPath(String trimmedPath, String firstSegment) {
        if (trimmedPath.startsWith("$") || trimmedPath.startsWith("confirmphone")) {
            return true;
        }
        if (RESERVED_HTTP_SEGMENTS.contains(firstSegment.toLowerCase(Locale.US))) {
            return true;
        }
        for (String prefix : RESERVED_HTTP_PREFIXES) {
            if (trimmedPath.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private static Target parseTgTarget(Uri uri) {
        if (!"resolve".equalsIgnoreCase(uri.getHost())) {
            return null;
        }
        String domain = uri.getQueryParameter("domain");
        String phone = uri.getQueryParameter("phone");
        if (phone != null) {
            phone = phone.trim();
            if (phone.startsWith("+")) {
                phone = phone.substring(1);
            }
        }
        String username = !TextUtils.isEmpty(domain) ? domain : phone;
        if (TextUtils.isEmpty(username)) {
            return null;
        }
        if ("telegrampassport".equals(username)
                || "sendgrams".equalsIgnoreCase(username)
                || ("oauth".equalsIgnoreCase(username) && !TextUtils.isEmpty(uri.getQueryParameter("startapp")))) {
            return null;
        }
        if (hasNonUserQueryParams(uri)) {
            return null;
        }
        return new Target(
                username,
                uri.getBooleanQueryParameter("profile", false),
                uri.getQueryParameter("text")
        );
    }

    private static boolean hasNonUserQueryParams(Uri uri) {
        return uri.getQueryParameter("start") != null
                || uri.getQueryParameter("startgroup") != null
                || uri.getQueryParameter("startchannel") != null
                || uri.getQueryParameter("startapp") != null
                || uri.getQueryParameter("appname") != null
                || uri.getQueryParameter("startattach") != null
                || uri.getQueryParameter("attach") != null
                || uri.getQueryParameter("game") != null
                || uri.getQueryParameter("voicechat") != null
                || uri.getBooleanQueryParameter("videochat", false)
                || uri.getQueryParameter("livestream") != null
                || uri.getBooleanQueryParameter("direct", false)
                || uri.getQueryParameter("boost") != null
                || uri.getQueryParameter("album") != null
                || uri.getQueryParameter("task") != null
                || uri.getQueryParameter("option") != null
                || uri.getQueryParameter("free") != null
                || Utilities.parseInt(uri.getQueryParameter("post")) != 0
                || Utilities.parseInt(uri.getQueryParameter("story")) != 0
                || Utilities.parseInt(uri.getQueryParameter("collection")) != 0
                || Utilities.parseLong(uri.getQueryParameter("thread")) != 0
                || Utilities.parseLong(uri.getQueryParameter("topic")) != 0
                || Utilities.parseInt(uri.getQueryParameter("comment")) != 0;
    }
}
