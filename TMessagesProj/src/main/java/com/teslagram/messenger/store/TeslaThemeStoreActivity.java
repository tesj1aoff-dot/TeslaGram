/*
 TeslaGram — a fork of exteraGram (https://github.com/exteraSquad/exteraGram).
 Licensed under the GNU GPL v. 3 or later.
*/

package com.teslagram.messenger.store;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.browser.Browser;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.ThemePreviewActivity;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;

/**
 * Theme store: a list of themes from the TeslaGram repository (store/themes.json).
 * Tapping a theme downloads its .attheme file and opens Telegram's theme preview with "Apply".
 * Anyone can add a theme with a pull request to the repository.
 */
public class TeslaThemeStoreActivity extends BaseFragment {

    public static final String CATALOG_URL = "https://raw.githubusercontent.com/tesj1aoff-dot/TeslaGram/main/store/themes.json";
    public static final String STORE_URL = "https://github.com/tesj1aoff-dot/TeslaGram/tree/main/store";

    private static class StoreTheme {
        String id;
        String name;
        String author;
        String description;
        String url;
        int[] colors;
    }

    private LinearLayout list;
    private TextView status;
    private boolean loading;

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle(LocaleController.getString(R.string.TGThemeStore));
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                } else if (id == 1) {
                    Browser.openUrl(getParentActivity(), STORE_URL);
                }
            }
        });
        actionBar.createMenu().addItem(1, R.drawable.msg_add);

        FrameLayout frame = new FrameLayout(context);
        frame.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
        ScrollView scroll = new ScrollView(context);
        list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(12), AndroidUtilities.dp(12), AndroidUtilities.dp(12));
        scroll.addView(list, new ScrollView.LayoutParams(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        frame.addView(scroll, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        status = new TextView(context);
        status.setGravity(Gravity.CENTER);
        status.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        status.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
        status.setPadding(AndroidUtilities.dp(24), AndroidUtilities.dp(40), AndroidUtilities.dp(24), AndroidUtilities.dp(40));
        list.addView(status, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        fragmentView = frame;
        load();
        return fragmentView;
    }

    private void load() {
        if (loading) return;
        loading = true;
        status.setVisibility(View.VISIBLE);
        status.setText(LocaleController.getString(R.string.TGStoreLoading));
        Utilities.globalQueue.postRunnable(() -> {
            ArrayList<StoreTheme> themes = null;
            try {
                JSONObject root = new JSONObject(new String(download(CATALOG_URL), "UTF-8"));
                JSONArray arr = root.getJSONArray("themes");
                themes = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    StoreTheme t = new StoreTheme();
                    t.id = o.optString("id");
                    t.name = o.optString("name");
                    t.author = o.optString("author");
                    t.description = o.optString("description");
                    t.url = o.optString("url");
                    JSONArray c = o.optJSONArray("preview");
                    if (c != null) {
                        t.colors = new int[c.length()];
                        for (int k = 0; k < c.length(); k++) t.colors[k] = Color.parseColor(c.getString(k));
                    }
                    if (!TextUtils.isEmpty(t.name) && !TextUtils.isEmpty(t.url)) themes.add(t);
                }
            } catch (Throwable e) {
                FileLog.e(e);
            }
            final ArrayList<StoreTheme> result = themes;
            AndroidUtilities.runOnUIThread(() -> {
                loading = false;
                if (list == null) return;
                if (result == null) {
                    status.setText(LocaleController.getString(R.string.TGStoreError));
                    status.setOnClickListener(v -> load());
                    return;
                }
                status.setVisibility(View.GONE);
                for (StoreTheme t : result) {
                    list.addView(new ThemeCard(getContext(), t), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 10));
                }
            });
        });
    }

    private void install(StoreTheme theme) {
        if (getParentActivity() == null) return;
        final AlertDialog progress = new AlertDialog(getParentActivity(), AlertDialog.ALERT_TYPE_SPINNER);
        progress.setCanCancel(false);
        progress.show();
        Utilities.globalQueue.postRunnable(() -> {
            File file = null;
            try {
                byte[] data = download(theme.url);
                File dir = new File(ApplicationLoader.applicationContext.getCacheDir(), "teslagram_themes");
                //noinspection ResultOfMethodCallIgnored
                dir.mkdirs();
                String safeName = theme.name.replaceAll("[^\\p{L}\\p{N} _-]", "").trim();
                if (safeName.isEmpty()) safeName = "TeslaGram theme";
                file = new File(dir, safeName + ".attheme");
                try (FileOutputStream out = new FileOutputStream(file)) {
                    out.write(data);
                }
            } catch (Throwable e) {
                FileLog.e(e);
                file = null;
            }
            final File result = file;
            AndroidUtilities.runOnUIThread(() -> {
                try {
                    progress.dismiss();
                } catch (Exception ignore) {
                }
                if (result == null) {
                    showAlert(LocaleController.getString(R.string.TGStoreError));
                    return;
                }
                String fileName = result.getName();
                Theme.ThemeInfo themeInfo = Theme.applyThemeFile(result, fileName.substring(0, fileName.length() - ".attheme".length()), null, true);
                if (themeInfo != null) {
                    presentFragment(new ThemePreviewActivity(themeInfo));
                } else {
                    showAlert(LocaleController.getString(R.string.IncorrectTheme));
                }
            });
        });
    }

    private void showAlert(String text) {
        if (getParentActivity() == null) return;
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity());
        builder.setTitle(LocaleController.getString(R.string.TGThemeStore));
        builder.setMessage(text);
        builder.setPositiveButton(LocaleController.getString(R.string.OK), null);
        showDialog(builder.create());
    }

    private static byte[] download(String url) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(20000);
        connection.setRequestProperty("User-Agent", "TeslaGram");
        try (InputStream in = connection.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > 8 * 1024 * 1024) throw new IllegalStateException("theme is too big");
            }
            return out.toByteArray();
        } finally {
            connection.disconnect();
        }
    }

    /** A card: a small chat preview in the theme's colors, the name, the author and a description. */
    private class ThemeCard extends LinearLayout {

        ThemeCard(Context context, StoreTheme theme) {
            super(context);
            setOrientation(VERTICAL);
            setPadding(AndroidUtilities.dp(14), AndroidUtilities.dp(14), AndroidUtilities.dp(14), AndroidUtilities.dp(14));
            setBackground(Theme.createRoundRectDrawable(AndroidUtilities.dp(16), Theme.getColor(Theme.key_windowBackgroundWhite)));

            addView(new PreviewView(context, theme.colors), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 96));

            TextView name = new TextView(context);
            name.setText(theme.name);
            name.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17);
            name.setTypeface(AndroidUtilities.bold());
            name.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
            addView(name, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 12, 0, 0));

            TextView info = new TextView(context);
            String sub = TextUtils.isEmpty(theme.author) ? "" : LocaleController.formatString(R.string.TGStoreBy, theme.author);
            if (!TextUtils.isEmpty(theme.description)) sub = sub.isEmpty() ? theme.description : sub + "\n" + theme.description;
            info.setText(sub);
            info.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
            info.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
            addView(info, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 2, 0, 0));

            TextView button = new TextView(context);
            button.setText(LocaleController.getString(R.string.TGStoreTryTheme));
            button.setGravity(Gravity.CENTER);
            button.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
            button.setTypeface(AndroidUtilities.bold());
            button.setTextColor(Theme.getColor(Theme.key_featuredStickers_buttonText));
            button.setBackground(Theme.createSimpleSelectorRoundRectDrawable(AndroidUtilities.dp(12), Theme.getColor(Theme.key_featuredStickers_addButton), Theme.getColor(Theme.key_featuredStickers_addButtonPressed)));
            button.setOnClickListener(v -> install(theme));
            addView(button, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 44, 0, 12, 0, 0));
        }
    }

    /** preview colors: [background, incoming bubble, outgoing bubble, accent] */
    private static class PreviewView extends View {
        private final int[] colors;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();

        PreviewView(Context context, int[] colors) {
            super(context);
            this.colors = colors != null && colors.length >= 4 ? colors : new int[]{0xFF17212B, 0xFF182533, 0xFF2B5278, 0xFF5EB5F7};
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight(), r = AndroidUtilities.dp(12);
            paint.setColor(colors[0]);
            rect.set(0, 0, w, h);
            canvas.drawRoundRect(rect, r, r, paint);
            float br = AndroidUtilities.dp(10);
            paint.setColor(colors[1]);
            rect.set(AndroidUtilities.dp(12), AndroidUtilities.dp(12), w * 0.6f, AndroidUtilities.dp(40));
            canvas.drawRoundRect(rect, br, br, paint);
            paint.setColor(colors[2]);
            rect.set(w * 0.4f, AndroidUtilities.dp(50), w - AndroidUtilities.dp(12), h - AndroidUtilities.dp(12));
            canvas.drawRoundRect(rect, br, br, paint);
            paint.setColor(colors[3]);
            canvas.drawCircle(w - AndroidUtilities.dp(26), AndroidUtilities.dp(26), AndroidUtilities.dp(12), paint);
        }
    }
}
