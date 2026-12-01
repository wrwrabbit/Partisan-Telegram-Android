package org.telegram.messenger.partisan.links;

import android.app.Activity;
import android.content.Context;
import android.net.Uri;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.LaunchActivity;

import java.util.Map;

public class UnknownActionLinkHandler implements PartisanLinkHandler {
    @Override
    public boolean handleLinkAction(Context context, int accountNum, Uri uri, Map<String, String> parameters) {
        if (context == null) {
            return true;
        }
        AndroidUtilities.runOnUIThread(() -> {
            AlertDialog.Builder builder = AlertsCreator.createSimpleAlert(context, LocaleController.getString(R.string.UnknownPartisanLinkWarning));
            if (context instanceof LaunchActivity) {
                ((LaunchActivity) context).showAlertDialog(builder);
            } else if (context instanceof Activity) {
                builder.show();
            }
        });
        return true;
    }
}
