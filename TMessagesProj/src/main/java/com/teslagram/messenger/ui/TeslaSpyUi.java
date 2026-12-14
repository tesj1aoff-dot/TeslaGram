/*
 TeslaGram — a fork of exteraGram (https://github.com/exteraSquad/exteraGram).
 Licensed under the GNU GPL v. 3 or later.
*/

package com.teslagram.messenger.ui;

import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;

import com.teslagram.messenger.spy.TeslaSpy;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.TypefaceSpan;

import java.util.ArrayList;

/** Dialogs of the "Spy" features. */
public final class TeslaSpyUi {

    private TeslaSpyUi() {
    }

    public static void showEditHistory(BaseFragment fragment, MessageObject messageObject) {
        if (fragment == null || messageObject == null || fragment.getParentActivity() == null) return;
        TeslaSpy.getInstance(messageObject.currentAccount).getEdits(messageObject.getDialogId(), messageObject.getId(), edits -> {
            if (fragment.getParentActivity() == null) return;
            if (edits == null || edits.isEmpty()) {
                BulletinFactory.of(fragment).createSimpleBulletin(R.raw.info, LocaleController.getString(R.string.TGEditHistoryEmpty)).show();
                return;
            }
            SpannableStringBuilder text = new SpannableStringBuilder();
            int grayColor = Theme.getColor(Theme.key_dialogTextGray3);
            for (TeslaSpy.EditEntry entry : edits) {
                appendVersion(text, LocaleController.formatDateAudio(entry.editDate, true), entry.text, grayColor);
            }
            CharSequence current = messageObject.messageOwner != null ? messageObject.messageOwner.message : messageObject.messageText;
            appendVersion(text, LocaleController.getString(R.string.TGEditHistoryNow), current, grayColor);
            new AlertDialog.Builder(fragment.getParentActivity(), fragment.getResourceProvider())
                    .setTitle(LocaleController.getString(R.string.TGEditHistory))
                    .setMessage(text)
                    .setPositiveButton(LocaleController.getString(R.string.OK), null)
                    .show();
        });
    }

    private static void appendVersion(SpannableStringBuilder sb, CharSequence header, CharSequence body, int headerColor) {
        if (sb.length() > 0) sb.append("\n\n");
        int start = sb.length();
        sb.append(header);
        sb.setSpan(new ForegroundColorSpan(headerColor), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new TypefaceSpan(org.telegram.messenger.AndroidUtilities.bold()), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.append("\n");
        sb.append(TextUtils.isEmpty(body) ? LocaleController.getString(R.string.TGEditHistoryNoText) : body);
    }

    /** "You are replying to a message the other side deleted": callback(true) = with quote, (false) = without. */
    public static void askReplyToDeleted(BaseFragment fragment, Utilities.Callback<Boolean> onSend) {
        if (fragment == null || fragment.getParentActivity() == null) return;
        AlertDialog dialog = new AlertDialog.Builder(fragment.getParentActivity(), fragment.getResourceProvider())
                .setTitle(LocaleController.getString(R.string.TGReplyDeletedTitle))
                .setMessage(LocaleController.getString(R.string.TGReplyDeletedText))
                .setPositiveButton(LocaleController.getString(R.string.TGReplyDeletedWithQuote), (d, w) -> onSend.run(true))
                .setNeutralButton(LocaleController.getString(R.string.TGReplyDeletedWithoutQuote), (d, w) -> onSend.run(false))
                .setNegativeButton(LocaleController.getString(R.string.Cancel), null)
                .create();
        fragment.showDialog(dialog);
    }

    public static ArrayList<String> noStrings() {
        return new ArrayList<>();
    }
}
