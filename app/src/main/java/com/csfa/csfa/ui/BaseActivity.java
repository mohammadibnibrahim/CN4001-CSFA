package com.csfa.csfa.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.csfa.csfa.security.Session;

public abstract class BaseActivity extends AppCompatActivity {

    protected enum Access { PUBLIC, ADMIN, STUDENT }

    private static final boolean BLOCK_SCREENSHOTS = true;

    protected abstract Access requiredAccess();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (BLOCK_SCREENSHOTS) {
            getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,
                    WindowManager.LayoutParams.FLAG_SECURE);
        }
        if (!isAllowed()) {
            goToLogin();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (!isFinishing() && !isAllowed()) {
            goToLogin();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!isFinishing() && !isAllowed()) {
            goToLogin();
            return;
        }
        if (requiredAccess() != Access.PUBLIC) {
            Session.touch();
        }
    }

    @Override
    public void onUserInteraction() {
        super.onUserInteraction();
        if (requiredAccess() != Access.PUBLIC) {
            if (!isAllowed()) {
                goToLogin();
            } else {
                Session.touch();
            }
        }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (ev != null && (ev.getFlags() & MotionEvent.FLAG_WINDOW_IS_OBSCURED) != 0) {
            return false;
        }
        return super.dispatchTouchEvent(ev);
    }

    private boolean isAllowed() {
        switch (requiredAccess()) {
            case ADMIN: return Session.isAdmin();
            case STUDENT: return Session.isStudent();
            default: return true;
        }
    }

    protected void goToLogin() {
        Intent i = new Intent(this, LoginActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }

    protected void logout() {
        Session.end();
        goToLogin();
    }

    @Override
    public void setContentView(int layoutResID) {
        super.setContentView(layoutResID);
        View root = findViewById(android.R.id.content);
        root.setFilterTouchesWhenObscured(true);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
    }
}
