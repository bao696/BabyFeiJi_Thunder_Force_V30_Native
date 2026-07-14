package com.babyfeiji.thunderforce;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;

public class MainActivity extends Activity {
    private GameView gameView;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        hide();
        gameView = new GameView(this);
        setContentView(gameView);
    }

    private void hide() {
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = getWindow().getInsetsController();
            if (c != null) c.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
        } else {
            getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        }
    }

    @Override protected void onResume() { super.onResume(); hide(); if (gameView != null) gameView.resumeGame(); }
    @Override protected void onPause() { if (gameView != null) gameView.pauseGame(); super.onPause(); }
}
