/*
 TeslaGram — a fork of exteraGram (https://github.com/exteraSquad/exteraGram).
 Licensed under the GNU GPL v. 3 or later.
*/

package com.teslagram.messenger.ui;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;

import com.teslagram.messenger.TeslaExceptions;
import com.teslagram.messenger.spy.TeslaSpy;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBarMenuSubItem;
import org.telegram.ui.ActionBar.ActionBarPopupWindow;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.PopupSwipeBackLayout;

import java.util.ArrayList;

/**
 * The "TeslaGram" submenu in the chat's ⋮ menu (like AyuGram's):
 * view / clear kept deleted messages and per-chat exceptions for saving, reading and typing.
 */
public class TeslaChatMenu {

    public final LinearLayout view;

    private final ChatActivity fragment;
    private final PopupSwipeBackLayout swipeBack;
    private final Theme.ResourcesProvider resourcesProvider;
    private final Runnable closeMenu;
    private final int account;
    private final long dialogId;
    private final boolean withExceptions;

    public TeslaChatMenu(ChatActivity fragment, PopupSwipeBackLayout swipeBack, int account, long dialogId,
                         Theme.ResourcesProvider resourcesProvider, Runnable closeMenu, boolean withExceptions) {
        this.withExceptions = withExceptions;
        this.fragment = fragment;
        this.swipeBack = swipeBack;
        this.account = account;
        this.dialogId = dialogId;
        this.resourcesProvider = resourcesProvider;
        this.closeMenu = closeMenu;
        view = new LinearLayout(swipeBack.getContext());
        view.setOrientation(LinearLayout.VERTICAL);
        showMain();
    }

    private Context context() {
        return view.getContext();
    }

    private ActionBarMenuSubItem addBack(Runnable onBack) {
        ActionBarMenuSubItem back = new ActionBarMenuSubItem(context(), true, false, resourcesProvider);
        back.setItemHeight(44);
        back.setTextAndIcon(LocaleController.getString(R.string.Back), R.drawable.msg_arrow_back);
        back.getTextView().setPadding(LocaleController.isRTL ? 0 : AndroidUtilities.dp(40), 0, LocaleController.isRTL ? AndroidUtilities.dp(40) : 0, 0);
        back.setOnClickListener(v -> onBack.run());
        view.addView(back, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        return back;
    }

    private void addGap() {
        view.addView(new ActionBarPopupWindow.GapView(context(), resourcesProvider), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 8));
    }

    private ActionBarMenuSubItem addItem(int icon, String text, boolean last, View.OnClickListener listener) {
        ActionBarMenuSubItem item = new ActionBarMenuSubItem(context(), false, last, resourcesProvider);
        item.setTextAndIcon(text, icon);
        item.setMinimumWidth(AndroidUtilities.dp(196));
        item.setOnClickListener(listener);
        view.addView(item, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        return item;
    }

    private void relayout() {
        view.requestLayout();
        swipeBack.requestLayout();
        swipeBack.invalidateTransforms();
    }

    // ------------------------------------------------------------ pages

    private void showMain() {
        view.removeAllViews();
        addBack(swipeBack::closeForeground);
        addGap();
        addItem(R.drawable.msg_view_file, LocaleController.getString(R.string.TGChatViewDeleted), false, v -> {
            closeMenu.run();
            showDeletedList();
        });
        if (withExceptions) {
        addItem(R.drawable.msg_list, LocaleController.getString(R.string.TGChatExceptionSave), false,
                v -> showException(TeslaExceptions.SAVE, R.string.TGChatExceptionSave, R.string.TGChatNeverSave, R.string.TGChatAlwaysSave))
                .setRightIcon(R.drawable.msg_arrowright);
        addItem(R.drawable.msg_seen, LocaleController.getString(R.string.TGChatExceptionRead), false,
                v -> showException(TeslaExceptions.READ, R.string.TGChatExceptionRead, R.string.TGChatNeverRead, R.string.TGChatAlwaysRead))
                .setRightIcon(R.drawable.msg_arrowright);
        addItem(R.drawable.msg_edit, LocaleController.getString(R.string.TGChatExceptionTyping), false,
                v -> showException(TeslaExceptions.TYPING, R.string.TGChatExceptionTyping, R.string.TGChatNeverTyping, R.string.TGChatAlwaysTyping))
                .setRightIcon(R.drawable.msg_arrowright);
        }
        addGap();
        ActionBarMenuSubItem clear = addItem(R.drawable.msg_clear, LocaleController.getString(R.string.TGChatClearDeleted), true, v -> {
            closeMenu.run();
            confirmClear();
        });
        int red = Theme.getColor(Theme.key_text_RedRegular, resourcesProvider);
        clear.setColors(red, red);
        clear.setSelectorColor(Theme.multAlpha(red, .12f));
        relayout();
    }

    private void showException(String type, int titleRes, int neverRes, int alwaysRes) {
        view.removeAllViews();
        addBack(this::showMain);
        addGap();
        final int current = TeslaExceptions.get(account, type, dialogId);
        int[] modes = {TeslaExceptions.DEFAULT, TeslaExceptions.NEVER, TeslaExceptions.ALWAYS};
        int[] texts = {R.string.TGChatDefault, neverRes, alwaysRes};
        for (int i = 0; i < modes.length; i++) {
            final int mode = modes[i];
            ActionBarMenuSubItem item = addItem(R.drawable.msg_text_check, LocaleController.getString(texts[i]), i == modes.length - 1, v -> {
                TeslaExceptions.set(account, type, dialogId, mode);
                showMain();
            });
            if (mode != current) {
                item.getImageView().setAlpha(0f);
            }
        }
        relayout();
    }

    // ------------------------------------------------------------ actions

    private void showDeletedList() {
        TeslaSpy.getInstance(account).getDeleted(dialogId, list -> {
            if (fragment.getParentActivity() == null) return;
            AlertDialog.Builder builder = new AlertDialog.Builder(fragment.getParentActivity(), resourcesProvider);
            builder.setTitle(LocaleController.getString(R.string.TGChatViewDeleted));
            if (list.isEmpty()) {
                builder.setMessage(LocaleController.getString(R.string.TGChatNoDeleted));
                builder.setPositiveButton(LocaleController.getString(R.string.OK), null);
            } else {
                ArrayList<TeslaSpy.DeletedEntry> entries = list;
                CharSequence[] items = new CharSequence[entries.size()];
                for (int i = 0; i < entries.size(); i++) {
                    TeslaSpy.DeletedEntry e = entries.get(i);
                    String text = e.text == null || e.text.trim().isEmpty() ? LocaleController.getString(R.string.TGChatDeletedMedia) : e.text.trim();
                    if (text.length() > 120) text = text.substring(0, 120) + "…";
                    items[i] = LocaleController.formatDateChat(e.date) + ", " + LocaleController.getInstance().getFormatterDay().format(e.date * 1000L) + "\n" + text;
                }
                builder.setItems(items, (dialog, which) -> fragment.scrollToMessageId(entries.get(which).mid, 0, true, 0, true, 0));
                builder.setNegativeButton(LocaleController.getString(R.string.Close), null);
            }
            fragment.showDialog(builder.create());
        });
    }

    private void confirmClear() {
        if (fragment.getParentActivity() == null) return;
        AlertDialog.Builder builder = new AlertDialog.Builder(fragment.getParentActivity(), resourcesProvider);
        builder.setTitle(LocaleController.getString(R.string.TGChatClearDeleted));
        builder.setMessage(LocaleController.getString(R.string.TGChatClearDeletedConfirm));
        builder.setPositiveButton(LocaleController.getString(R.string.TGChatClearDeletedButton), (d, w) -> TeslaSpy.getInstance(account).clearDialog(dialogId, null));
        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        AlertDialog dialog = builder.create();
        fragment.showDialog(dialog);
        android.widget.TextView button = (android.widget.TextView) dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE);
        if (button != null) {
            button.setTextColor(Theme.getColor(Theme.key_text_RedBold, resourcesProvider));
        }
    }
}
