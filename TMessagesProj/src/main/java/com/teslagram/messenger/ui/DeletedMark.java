/*
 TeslaGram — a fork of exteraGram (https://github.com/exteraSquad/exteraGram).
 Licensed under the GNU GPL v. 3 or later.
*/

package com.teslagram.messenger.ui;

import android.graphics.drawable.Drawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;

import androidx.core.content.ContextCompat;

import com.teslagram.messenger.TeslaConfig;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.R;
import org.telegram.ui.Components.ColoredImageSpan;

/** The mark drawn next to the time of messages deleted by the other side. */
public final class DeletedMark {

    public static final int[] ICONS = {
            R.drawable.msg_delete_filled,
            R.drawable.msg_delete,
            R.drawable.ic_tg_ghost_header,
            R.drawable.msg_block,
    };

    public static final int[] COLORS = {
            0xFF8E8E93, // gray
            0xFFEB3B2E, // red
            0xFFC8382F, // dark red
            0xFFD43F7A, // pink
            0xFFB03BD1, // purple
            0xFF8A3FE0, // violet
            0xFF4E46DC, // indigo
            0xFF3A6CE6, // blue
    };

    public static final float DELETED_ALPHA = 0.55f;

    private DeletedMark() {
    }

    public static int iconRes() {
        int i = TeslaConfig.getTgDeletedMarkIcon();
        return ICONS[i >= 0 && i < ICONS.length ? i : 0];
    }

    public static int color() {
        int i = TeslaConfig.getTgDeletedMarkColor();
        return COLORS[i >= 0 && i < COLORS.length ? i : 1];
    }

    public static float alpha() {
        return TeslaConfig.getTgDeletedSemiTransparent() ? DELETED_ALPHA : 1f;
    }

    /** Puts the mark in front of the time string. Returns the extra width to add to the measured text. */
    public static int prepend(SpannableStringBuilder time, android.text.TextPaint paint) {
        Drawable drawable = ContextCompat.getDrawable(ApplicationLoader.applicationContext, iconRes());
        if (drawable == null) return 0;
        drawable = drawable.mutate();
        int size = AndroidUtilities.dp(13);
        ColoredImageSpan span = new ColoredImageSpan(drawable, ColoredImageSpan.ALIGN_CENTER);
        span.setSize(size);
        span.setOverrideColor(color());
        String placeholder = "d ";
        time.insert(0, placeholder);
        time.setSpan(span, 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        float measured = paint.measureText("d");
        return Math.max(0, (int) Math.ceil(size - measured));
    }
}
