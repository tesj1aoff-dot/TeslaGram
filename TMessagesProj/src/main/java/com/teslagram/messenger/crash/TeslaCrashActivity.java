/*
 TeslaGram — a fork of exteraGram (https://github.com/exteraSquad/exteraGram).
 Licensed under the GNU GPL v. 3 or later.
*/

package com.teslagram.messenger.crash;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Runs in its own ":crash" process and shows the last crash so the user can copy it. */
public class TeslaCrashActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        final String text = TeslaCrash.read(this);
        float d = getResources().getDisplayMetrics().density;
        int pad = (int) (16 * d);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);
        root.setPadding(pad, pad * 3, pad, pad);
        root.setFitsSystemWindows(true);

        TextView title = new TextView(this);
        title.setText("TeslaGram вылетел 😕\nНажми «Скопировать» и отправь текст разработчику.");
        title.setTextColor(Color.BLACK);
        title.setTextSize(17);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        Button copy = new Button(this);
        copy.setText("Скопировать");
        copy.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("TeslaGram crash", text));
            Toast.makeText(this, "Скопировано", Toast.LENGTH_SHORT).show();
        });
        Button share = new Button(this);
        share.setText("Поделиться");
        share.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, text);
            startActivity(Intent.createChooser(i, "TeslaGram crash"));
        });
        Button restart = new Button(this);
        restart.setText("Перезапуск");
        restart.setOnClickListener(v -> {
            Intent launch = getPackageManager().getLaunchIntentForPackage(getPackageName());
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(launch);
            }
            finish();
            android.os.Process.killProcess(android.os.Process.myPid());
        });
        buttons.addView(copy);
        buttons.addView(share);
        buttons.addView(restart);
        root.addView(buttons);

        ScrollView scroll = new ScrollView(this);
        TextView log = new TextView(this);
        log.setText(text.isEmpty() ? "Нет данных" : text);
        log.setTextColor(0xFF333333);
        log.setTextSize(11);
        log.setTypeface(Typeface.MONOSPACE);
        log.setTextIsSelectable(true);
        scroll.addView(log);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
    }
}
