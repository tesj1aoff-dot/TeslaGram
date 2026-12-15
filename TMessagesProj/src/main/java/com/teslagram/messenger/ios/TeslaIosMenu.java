/*
 TeslaGram — a fork of exteraGram (https://github.com/exteraSquad/exteraGram).
 Licensed under the GNU GPL v. 3 or later.
*/

package com.teslagram.messenger.ios;

import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import com.teslagram.messenger.TeslaConfig;

import org.telegram.ui.ActionBar.ActionBarMenuSubItem;
import org.telegram.ui.ActionBar.ActionBarPopupWindow;

import java.lang.ref.WeakReference;
import java.util.ArrayList;

/**
 * iPhone-style message menu: long-press a message, keep the finger on the screen,
 * slide it to an action and release to choose it.
 * Works at the Activity level, so it keeps getting the finger even after the menu opens.
 */
public final class TeslaIosMenu {

    public static final int NOT_HANDLED = 0;
    public static final int HANDLED = 1;
    /** Handled; the window must also get a CANCEL so it forgets the long press. */
    public static final int HANDLED_CANCEL_WINDOW = 2;

    private static WeakReference<ActionBarPopupWindow> active;
    private static boolean tracking;
    private static boolean gestureFromLongPress;
    private static ActionBarMenuSubItem highlighted;
    private static final int[] loc = new int[2];
    private static final ArrayList<ActionBarMenuSubItem> items = new ArrayList<>();

    private TeslaIosMenu() {
    }

    public static boolean isIphoneStyle() {
        return TeslaConfig.getTgInterfaceStyle() == 1;
    }

    /** Called right after a message menu was shown, while the finger may still be down. */
    public static void setActive(ActionBarPopupWindow popup) {
        if (!isIphoneStyle()) return;
        active = popup != null ? new WeakReference<>(popup) : null;
        gestureFromLongPress = true;
        tracking = false;
        highlighted = null;
        if (popup != null && popup.getContentView() != null) {
            popup.getContentView().performHapticFeedback(HapticFeedbackConstants.LONG_PRESS, HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
        }
    }

    /** @return one of NOT_HANDLED, HANDLED, HANDLED_CANCEL_WINDOW */
    public static int dispatch(MotionEvent ev) {
        final int action = ev.getActionMasked();
        ActionBarPopupWindow popup = active != null ? active.get() : null;
        if (popup == null || !popup.isShowing() || !isIphoneStyle()) {
            active = null;
            reset();
            return NOT_HANDLED;
        }
        if (action == MotionEvent.ACTION_DOWN || !gestureFromLongPress) {
            // a new touch while the menu is open: normal taps
            gestureFromLongPress = false;
            reset();
            return NOT_HANDLED;
        }
        boolean first = false;
        if (!tracking) {
            tracking = true;
            first = true;
        }
        switch (action) {
            case MotionEvent.ACTION_MOVE: {
                ActionBarMenuSubItem item = findItem(popup, ev.getRawX(), ev.getRawY());
                if (item != highlighted) {
                    if (highlighted != null) {
                        highlighted.setPressed(false);
                    }
                    if (item != null) {
                        item.getLocationOnScreen(loc);
                        if (item.getBackground() != null) {
                            item.getBackground().setHotspot(ev.getRawX() - loc[0], ev.getRawY() - loc[1]);
                        }
                        item.setPressed(true);
                        item.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP, HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
                    }
                    highlighted = item;
                }
                break;
            }
            case MotionEvent.ACTION_UP: {
                ActionBarMenuSubItem item = highlighted;
                gestureFromLongPress = false;
                reset();
                if (item != null) {
                    item.setPressed(false);
                    item.performClick();
                }
                break;
            }
            case MotionEvent.ACTION_CANCEL: {
                if (highlighted != null) highlighted.setPressed(false);
                gestureFromLongPress = false;
                reset();
                break;
            }
        }
        return first ? HANDLED_CANCEL_WINDOW : HANDLED;
    }

    /** A springy scale-in of the menu from its top corner, like Telegram for iPhone. */
    public static void animateMenuIn(View menu, boolean fromRight) {
        if (menu == null) return;
        menu.post(() -> {
            menu.setPivotX(fromRight ? menu.getWidth() : 0);
            menu.setPivotY(0);
            menu.setScaleX(0.7f);
            menu.setScaleY(0.7f);
            menu.animate().scaleX(1f).scaleY(1f).setDuration(420)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(1.3f)).start();
        });
    }

    /** Position of a message menu option in Telegram for iPhone's order. */
    public static int optionRank(int option, int reply, int copy, int edit, int pin, int unpin, int forward, int delete) {
        if (option == reply) return 0;
        if (option == copy) return 1;
        if (option == edit) return 2;
        if (option == pin || option == unpin) return 3;
        if (option == forward) return 4;
        if (option == delete) return 100;
        return 50;
    }

    private static ActionBarMenuSubItem findItem(ActionBarPopupWindow popup, float rawX, float rawY) {
        items.clear();
        collect(popup.getContentView(), items);
        for (ActionBarMenuSubItem item : items) {
            if (!item.isEnabled() || !item.isShown() || item.getAlpha() < 0.5f) continue;
            item.getLocationOnScreen(loc);
            if (rawX >= loc[0] && rawX <= loc[0] + item.getWidth() && rawY >= loc[1] && rawY <= loc[1] + item.getHeight()) {
                return item;
            }
        }
        return null;
    }

    private static void collect(View view, ArrayList<ActionBarMenuSubItem> out) {
        if (view == null || view.getVisibility() != View.VISIBLE) return;
        if (view instanceof ActionBarMenuSubItem) {
            out.add((ActionBarMenuSubItem) view);
            return;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                collect(group.getChildAt(i), out);
            }
        }
    }

    private static void reset() {
        tracking = false;
        highlighted = null;
    }
}
