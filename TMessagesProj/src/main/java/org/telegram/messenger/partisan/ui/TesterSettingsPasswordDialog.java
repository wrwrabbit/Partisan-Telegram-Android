package org.telegram.messenger.partisan.ui;

import static org.telegram.messenger.LocaleController.getString;

import android.app.Activity;

import org.telegram.messenger.R;
import org.telegram.messenger.partisan.settings.TesterSettings;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.EditTextCaption;

public class TesterSettingsPasswordDialog {
    public static void show(BaseFragment fragment) {
        Activity parentActivity = fragment.getParentActivity();
        if (parentActivity == null) {
            return;
        }
        AlertDialog.Builder alert = new AlertDialog.Builder(parentActivity, fragment.getResourceProvider());
        final EditTextCaption editText = new EditTextCaption(parentActivity, fragment.getResourceProvider());
        editText.setTextColor(fragment.getThemedColor(Theme.key_chat_messagePanelText));
        editText.setHintColor(fragment.getThemedColor(Theme.key_chat_messagePanelHint));
        editText.setHintTextColor(fragment.getThemedColor(Theme.key_chat_messagePanelHint));
        editText.setCursorColor(fragment.getThemedColor(Theme.key_chat_messagePanelCursor));
        alert.setTitle("Enter tester settings password");
        alert.setView(editText);
        alert.setPositiveButton(getString(R.string.Done), (dlg, which) ->
                TesterSettings.checkTesterSettingsPassword(editText.getText().toString())
        );
        fragment.showDialog(alert.create());
    }
}
