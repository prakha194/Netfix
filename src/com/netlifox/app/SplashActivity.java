package com.netlifox.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;

/** Full-screen icon animation shown before anything else, on every launch. */
public class SplashActivity extends Activity {

    private static final long HOLD_MS = 1900;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_splash);

        final View icon = findViewById(R.id.splash_icon);
        icon.setScaleX(0.92f);
        icon.setScaleY(0.92f);
        icon.setAlpha(0f);

        icon.post(new Runnable() {
            public void run() {
                icon.animate().alpha(1f).scaleX(1f).scaleY(1f)
                        .setDuration(800)
                        .setInterpolator(new DecelerateInterpolator())
                        .start();
            }
        });

        icon.postDelayed(new Runnable() {
            public void run() { leave(icon); }
        }, HOLD_MS);
    }

    private void leave(final View icon) {
        icon.animate().alpha(0f).scaleX(1.06f).scaleY(1.06f)
                .setDuration(420)
                .setInterpolator(new AccelerateInterpolator())
                .withEndAction(new Runnable() {
                    public void run() {
                        Intent i = new Intent(SplashActivity.this, MainActivity.class);
                        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                        startActivity(i);
                        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                        finish();
                    }
                }).start();
    }
}
