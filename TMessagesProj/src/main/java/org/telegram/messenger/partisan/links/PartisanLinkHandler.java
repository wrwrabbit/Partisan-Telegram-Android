package org.telegram.messenger.partisan.links;

import android.content.Context;
import android.net.Uri;

import java.util.Map;

public interface PartisanLinkHandler {
    boolean handleLinkAction(Context context, int accountNum, Uri uri, Map<String, String> parameters);
}
