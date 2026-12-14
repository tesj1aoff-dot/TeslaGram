/*
 TeslaGram — a fork of exteraGram (https://github.com/exteraSquad/exteraGram).
 Licensed under the GNU GPL v. 3 or later.
*/

package com.teslagram.messenger.ui;

import android.content.Context;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.FrameLayout;

import com.teslagram.messenger.TeslaConfig;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.LayoutHelper;

/** Small dialogs shared by TeslaGram screens. */
public final class TeslaUi {

    private TeslaUi() {
    }

    public static void showTextInputDialog(BaseFragment fragment, String title, String hint, String initial,
                                           int inputType, int maxLength, Utilities.Callback<String> onDone) {
        Context context = fragment != null ? fragment.getParentActivity() : null;
        if (context == null) return;

        EditTextBoldCursor editText = new EditTextBoldCursor(context);
        editText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
        editText.setTextColor(Theme.getColor(Theme.key_dialogTextBlack));
        editText.setHintTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteHintText));
        editText.setCursorColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        editText.setCursorSize(AndroidUtilities.dp(20));
        editText.setCursorWidth(1.5f);
        editText.setLineColors(Theme.getColor(Theme.key_windowBackgroundWhiteInputField),
                Theme.getColor(Theme.key_windowBackgroundWhiteInputFieldActivated),
                Theme.getColor(Theme.key_text_RedRegular));
        editText.setBackground(null);
        editText.setSingleLine(true);
        editText.setInputType(inputType);
        editText.setHint(hint);
        if (maxLength > 0) {
            editText.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(maxLength)});
        }
        if (initial != null) {
            editText.setText(initial);
            editText.setSelection(editText.length());
        }
        editText.setPadding(0, AndroidUtilities.dp(8), 0, AndroidUtilities.dp(8));

        FrameLayout container = new FrameLayout(context);
        container.addView(editText, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 24, 6, 24, 0));

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(title)
                .setView(container)
                .setPositiveButton(LocaleController.getString(R.string.OK), (d, w) -> {
                    if (onDone != null) onDone.run(editText.getText() == null ? "" : editText.getText().toString().trim());
                })
                .setNegativeButton(LocaleController.getString(R.string.Cancel), null)
                .create();
        dialog.setOnShowListener(d -> AndroidUtilities.runOnUIThread(() -> {
            editText.requestFocus();
            AndroidUtilities.showKeyboard(editText);
        }, 150));
        fragment.showDialog(dialog);
    }

    /** Asks for the custom chat list title and stores it in TeslaConfig.tgCustomTitle. */
    public static void showCustomTitleDialog(BaseFragment fragment, Runnable onDone) {
        showTextInputDialog(fragment,
                LocaleController.getString(R.string.TeslaGramCustomTitle),
                LocaleController.getString(R.string.TeslaGramCustomTitleHint),
                TeslaConfig.getTgCustomTitle(),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,
                40,
                text -> {
                    TeslaConfig.setTgCustomTitle(text);
                    if (onDone != null) onDone.run();
                });
    }
}
