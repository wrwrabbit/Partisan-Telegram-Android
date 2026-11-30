package org.telegram.messenger.partisan.links;

import android.content.Context;

import java.util.Map;

public interface PartisanLinkHandler {
    void handleLinkAction(Context context, int accountNum, Map<String, String> parameters);
}
