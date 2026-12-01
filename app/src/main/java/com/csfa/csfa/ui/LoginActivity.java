package com.csfa.csfa.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import com.csfa.csfa.R;
import com.csfa.csfa.data.AuthResult;
import com.csfa.csfa.data.UserRepository;
import com.csfa.csfa.security.Session;

public class LoginActivity extends BaseActivity {

    private UserRepository users;
    private EditText etUsername, etPassword;
    private TextView tvError;
    private Button btnLogin;

    @Override
    protected Access requiredAccess() { return Access.PUBLIC; }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        Session.end();
        setContentView(R.layout.activity_login);

        users = new UserRepository(this);
        etUsername = findViewById(R.id.et_username);
        etPassword = findViewById(R.id.et_password);
        tvError = findViewById(R.id.tv_error);
        btnLogin = findViewById(R.id.btn_login);

        TextWatcher clearError = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                tvError.setVisibility(View.GONE);
            }
            @Override public void afterTextChanged(Editable s) {}
        };
        etUsername.addTextChangedListener(clearError);
        etPassword.addTextChangedListener(clearError);
        etPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                attemptLogin();
                return true;
            }
            return false;
        });

        btnLogin.setOnClickListener(v -> attemptLogin());
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (!isChangingConfigurations() && etPassword != null) {
            etPassword.setText("");
        }
    }

    private void attemptLogin() {
        if (!btnLogin.isEnabled()) return;
        String username = etUsername.getText().toString().trim();
        String password = etPassword.getText().toString();
        if (username.isEmpty() || password.isEmpty()) {
            showError("Enter your username and password");
            return;
        }
        btnLogin.setEnabled(false);
        btnLogin.setText("Signing in...");
        new Thread(() -> {
            AuthResult result = users.authenticate(username, password);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                btnLogin.setEnabled(true);
                btnLogin.setText("Log in");
                handle(result);
            });
        }).start();
    }

    private void handle(AuthResult r) {
        etPassword.setText("");
        switch (r.status) {
            case SUCCESS:
                Session.start(r.user);
                Intent i = new Intent(this, r.user.isAdmin()
                        ? AdminHomeActivity.class : StudentHomeActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(i);
                finish();
                break;
            case LOCKED:
                long minutes = Math.max(1, (r.lockRemainingMs + 59_999) / 60_000);
                showError("Too many failed attempts. Try again in " + minutes + " min.");
                break;
            default:
                showError("Invalid username or password");
        }
    }

    private void showError(String msg) {
        tvError.setText(msg);
        tvError.setVisibility(View.VISIBLE);
    }
}
