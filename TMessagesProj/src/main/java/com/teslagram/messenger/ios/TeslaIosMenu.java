/*
 TeslaGram — a fork of exteraGram (https://github.com/exteraSquad/exteraGram).
 Licensed under the GNU GPL v. 3 or later.
*/

package com.teslagram.messenger.ios;

import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import com.teslagram.messenger.TeslaConfig;

import org.telegram.ui.ActionBar.ActionBarMenuSubItem;
import org.telegram.ui.ActionBar.ActionBarPopupWindow;

/**
 * iPhone-style message menu: after long-pressing a message, keep the finger on the screen,
 * slide it to an action and release to choose it.
 */
public final class TeslaIosMenu {

    public static final int NOT_HANDLED = 0;
    public static final int HANDLED = 1;
    /** Handled; the list must also get a CANCEL so it forgets the long press. */
    public static final int HANDLED_CANCEL_LIST = 2;

    private static boolean tracking;
    private static ActionBarMenuSubItem highlighted;
    private static final int[] loc = new int[2];

    private TeslaIosMenu() {
    }

    public static boolean isIphoneStyle() {
        return TeslaConfig.getTgInterfaceStyle() == 1;
    }

    /** @return one of NOT_HANDLED, HANDLED, HANDLED_CANCEL_LIST */
    public static int dispatch(ActionBarPopupWindow popup, ActionBarMenuSubItem[] items, MotionEvent ev) {
        if (!isIphoneStyle() || popup == null || !popup.isShowing() || items == null) {
            reset();
            return NOT_HANDLED;
        }
        final int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            // a new touch while the menu is open is not a "slide to choose" gesture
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
                ActionBarMenuSubItem item = findItem(items, ev.getRawX(), ev.getRawY());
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
                return first ? HANDLED_CANCEL_LIST : HANDLED;
            }
            case MotionEvent.ACTION_UP: {
                ActionBarMenuSubItem item = highlighted;
                reset();
                if (item != null) {
                    item.setPressed(false);
                    item.performClick();
                }
                return first ? HANDLED_CANCEL_LIST : HANDLED;
            }
            case MotionEvent.ACTION_CANCEL: {
                if (highlighted != null) highlighted.setPressed(false);
                reset();
                return HANDLED;
            }
        }
        return first ? HANDLED_CANCEL_LIST : HANDLED;
    }

    private static ActionBarMenuSubItem findItem(ActionBarMenuSubItem[] items, float rawX, float rawY) {
        for (ActionBarMenuSubItem item : items) {
            if (item == null || item.getVisibility() != View.VISIBLE || !item.isEnabled() || !item.isShown()) continue;
            item.getLocationOnScreen(loc);
            if (rawX >= loc[0] && rawX <= loc[0] + item.getWidth() && rawY >= loc[1] && rawY <= loc[1] + item.getHeight()) {
                return item;
            }
        }
        return null;
    }

    private static void reset() {
        tracking = false;
        highlighted = null;
    }
}
