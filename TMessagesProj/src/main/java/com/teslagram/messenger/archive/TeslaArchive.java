/*
 TeslaGram — a fork of exteraGram (https://github.com/exteraSquad/exteraGram).
 Licensed under the GNU GPL v. 3 or later.
*/

package com.teslagram.messenger.archive;

import android.os.Bundle;
import android.os.SystemClock;
import android.text.InputType;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;

import com.teslagram.messenger.TeslaConfig;
import com.teslagram.messenger.ui.TeslaUi;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.DialogsActivity;
import org.telegram.ui.LaunchActivity;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Locked and hidden archive. Works only inside TeslaGram on this phone. */
public final class TeslaArchive {

    private static final String SALT = "TeslaGramArchive";
    private static long unlockedUntil;
    private static int taps;
    private static long lastTap;

    private TeslaArchive() {
    }

    // ----------------------------------------------------------- passcode

    public static boolean isLockEnabled() {
        return TeslaConfig.getTgArchivePasscodeEnabled() && !TextUtils.isEmpty(TeslaConfig.getTgArchivePasscodeHash());
    }

    public static boolean isHidden() {
        return TeslaConfig.getTgArchiveHidden();
    }

    private static String hash(String pin) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest((SALT + pin).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            FileLog.e(e);
            return pin;
        }
    }

    public static void setPin(String pin) {
        TeslaConfig.setTgArchivePasscodeHash(TextUtils.isEmpty(pin) ? "" : hash(pin));
    }

    public static boolean checkPin(String pin) {
        return !TextUtils.isEmpty(pin) && hash(pin).equals(TeslaConfig.getTgArchivePasscodeHash());
    }

    /** Called by ActionBarLayout before showing any screen. */
    public static boolean shouldLock(BaseFragment fragment) {
        if (!(fragment instanceof DialogsActivity) || !isLockEnabled() || SystemClock.elapsedRealtime() <= unlockedUntil) {
            return false;
        }
        // the folder is read from the arguments only when the screen is created, so look at them directly
        android.os.Bundle args = fragment.getArguments();
        return ((DialogsActivity) fragment).isArchive() || args != null && args.getInt("folderId", 0) == 1;
    }

    public static void requestUnlock(BaseFragment from, Runnable onSuccess) {
        if (from == null || from.getParentActivity() == null) return;
        Runnable success = () -> {
            unlockedUntil = SystemClock.elapsedRealtime() + 5000;
            onSuccess.run();
        };
        if (TeslaConfig.getTgArchiveUseBiometrics() && canUseBiometrics()) {
            showBiometricPrompt(from, success);
        } else {
            askPin(from, success);
        }
    }

    public static boolean canUseBiometrics() {
        try {
            return BiometricManager.from(ApplicationLoader.applicationContext)
                    .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS;
        } catch (Throwable e) {
            return false;
        }
    }

    private static void showBiometricPrompt(BaseFragment from, Runnable success) {
        if (LaunchActivity.instance == null) {
            askPin(from, success);
            return;
        }
        try {
            BiometricPrompt prompt = new BiometricPrompt(LaunchActivity.instance, ContextCompat.getMainExecutor(LaunchActivity.instance),
                    new BiometricPrompt.AuthenticationCallback() {
                        @Override
                        public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                            success.run();
                        }

                        @Override
                        public void onAuthenticationError(int errorCode, @NonNull CharSequence errString) {
                            if (errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON || errorCode == BiometricPrompt.ERROR_USER_CANCELED
                                    || errorCode == BiometricPrompt.ERROR_LOCKOUT || errorCode == BiometricPrompt.ERROR_LOCKOUT_PERMANENT) {
                                if (errorCode != BiometricPrompt.ERROR_USER_CANCELED) {
                                    askPin(from, success);
                                }
                            }
                        }
                    });
            BiometricPrompt.PromptInfo info = new BiometricPrompt.PromptInfo.Builder()
                    .setTitle(LocaleController.getString(R.string.TGArchiveLocked))
                    .setNegativeButtonText(LocaleController.getString(R.string.TGArchiveEnterPin))
                    .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                    .build();
            prompt.authenticate(info);
        } catch (Throwable e) {
            FileLog.e(e);
            askPin(from, success);
        }
    }

    public static void askPin(BaseFragment from, Runnable success) {
        TeslaUi.showTextInputDialog(from, LocaleController.getString(R.string.TGArchiveLocked),
                LocaleController.getString(R.string.TGArchivePin), "",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD, 12, pin -> {
                    if (checkPin(pin)) {
                        success.run();
                    } else {
                        BulletinFactory.of(from).createErrorBulletin(LocaleController.getString(R.string.TGArchiveWrongPin)).show();
                    }
                });
    }

    /** Asks for a new PIN twice. */
    public static void setupPin(BaseFragment from, Utilities.Callback<Boolean> done) {
        TeslaUi.showTextInputDialog(from, LocaleController.getString(R.string.TGArchiveNewPin),
                LocaleController.getString(R.string.TGArchivePin), "",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD, 12, first -> {
                    if (first == null || first.length() < 4) {
                        BulletinFactory.of(from).createErrorBulletin(LocaleController.getString(R.string.TGArchivePinTooShort)).show();
                        done.run(false);
                        return;
                    }
                    TeslaUi.showTextInputDialog(from, LocaleController.getString(R.string.TGArchiveRepeatPin),
                            LocaleController.getString(R.string.TGArchivePin), "",
                            InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD, 12, second -> {
                                if (first.equals(second)) {
                                    setPin(first);
                                    done.run(true);
                                } else {
                                    BulletinFactory.of(from).createErrorBulletin(LocaleController.getString(R.string.TGArchivePinMismatch)).show();
                                    done.run(false);
                                }
                            });
                });
    }

    // ------------------------------------------------------- secret entry

    public static void openArchive(BaseFragment from) {
        if (from == null) return;
        Bundle args = new Bundle();
        args.putInt("folderId", 1);
        from.presentFragment(new DialogsActivity(args));
    }

    private static float downX, downY;
    private static boolean downOnTitle;
    private static Runnable longPressRunnable;
    private static final int[] titleLoc = new int[2];

    /** Watches touches on the chat list's action bar (without consuming them) for taps / holds on the title. */
    public static void onActionBarTouch(BaseFragment from, android.view.View title, android.view.MotionEvent ev) {
        if (!isHidden()) return;
        switch (ev.getActionMasked()) {
            case android.view.MotionEvent.ACTION_DOWN: {
                downOnTitle = false;
                if (title == null || title.getVisibility() != android.view.View.VISIBLE || title.getWidth() == 0) return;
                title.getLocationOnScreen(titleLoc);
                float slack = org.telegram.messenger.AndroidUtilities.dp(10);
                downX = ev.getRawX();
                downY = ev.getRawY();
                // the title view can be wider than its text: use the text width when known
                int textWidth = title instanceof org.telegram.ui.ActionBar.SimpleTextView ? ((org.telegram.ui.ActionBar.SimpleTextView) title).getTextWidth() : title.getWidth();
                if (textWidth <= 0) textWidth = title.getWidth();
                downOnTitle = downX >= titleLoc[0] - slack && downX <= titleLoc[0] + textWidth + slack
                        && downY >= titleLoc[1] - slack && downY <= titleLoc[1] + title.getHeight() + slack;
                if (downOnTitle && TeslaConfig.getTgArchiveSecretLongPress()) {
                    longPressRunnable = () -> {
                        longPressRunnable = null;
                        downOnTitle = false;
                        title.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
                        onTitleLongPress(from);
                    };
                    org.telegram.messenger.AndroidUtilities.runOnUIThread(longPressRunnable, android.view.ViewConfiguration.getLongPressTimeout());
                }
                break;
            }
            case android.view.MotionEvent.ACTION_MOVE:
                if (downOnTitle && Math.hypot(ev.getRawX() - downX, ev.getRawY() - downY) > org.telegram.messenger.AndroidUtilities.touchSlop) {
                    downOnTitle = false;
                    cancelLongPress();
                }
                break;
            case android.view.MotionEvent.ACTION_UP:
                if (downOnTitle) {
                    cancelLongPress();
                    onTitleTap(from);
                }
                downOnTitle = false;
                break;
            case android.view.MotionEvent.ACTION_CANCEL:
                downOnTitle = false;
                cancelLongPress();
                break;
        }
    }

    private static void cancelLongPress() {
        if (longPressRunnable != null) {
            org.telegram.messenger.AndroidUtilities.cancelRunOnUIThread(longPressRunnable);
            longPressRunnable = null;
        }
    }

    public static boolean onTitleLongPress(BaseFragment from) {
        if (!isHidden() || !TeslaConfig.getTgArchiveSecretLongPress()) return false;
        openArchive(from);
        return true;
    }

    public static void onTitleTap(BaseFragment from) {
        if (!isHidden() || !TeslaConfig.getTgArchiveSecretTaps()) return;
        long now = SystemClock.elapsedRealtime();
        taps = now - lastTap < 600 ? taps + 1 : 1;
        lastTap = now;
        if (taps >= 5) {
            taps = 0;
            openArchive(from);
        }
    }

    public static boolean checkSecretWord(String text) {
        String word = TeslaConfig.getTgArchiveSecretWord();
        return isHidden() && !TextUtils.isEmpty(word) && text != null && text.trim().equalsIgnoreCase(word.trim());
    }
}
