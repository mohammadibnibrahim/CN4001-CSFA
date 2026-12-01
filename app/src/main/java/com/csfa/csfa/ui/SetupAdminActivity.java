package com.csfa.csfa.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import com.csfa.csfa.R;
import com.csfa.csfa.data.UserRepository;
import com.csfa.csfa.security.Session;
import com.csfa.csfa.util.Validators;
import com.google.android.material.textfield.TextInputLayout;

public class SetupAdminActivity extends BaseActivity {

    private UserRepository users;
    private EditText etPass, etConfirm;

    @Override
    protected Access requiredAccess() { return Access.PUBLIC; }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        Session.end();

        users = new UserRepository(this);
        if (users.adminExists()) {
            goToLogin();
            return;
        }
        setContentView(R.layout.activity_setup_admin);

        TextInputLayout tilUser = findViewById(R.id.til_username);
        TextInputLayout tilPass = findViewById(R.id.til_password);
        TextInputLayout tilConfirm = findViewById(R.id.til_confirm);
        EditText etUser = findViewById(R.id.et_username);
        etPass = findViewById(R.id.et_password);
        etConfirm = findViewById(R.id.et_confirm);
        Button btn = findViewById(R.id.btn_create);

        clearOnEdit(etUser, tilUser);
        clearOnEdit(etPass, tilPass);
        clearOnEdit(etConfirm, tilConfirm);

        btn.setOnClickListener(v -> {
            if (!btn.isEnabled()) return;
            String u = etUser.getText().toString().trim();
            String p = etPass.getText().toString();
            String err = Validators.username(u);
            if (err != null) { tilUser.setError(err); etUser.requestFocus(); return; }
            err = Validators.password(p);
            if (err != null) { tilPass.setError(err); etPass.requestFocus(); return; }
            if (!p.equals(etConfirm.getText().toString())) {
                tilConfirm.setError("Passwords do not match");
                etConfirm.requestFocus();
                return;
            }
            btn.setEnabled(false);
            btn.setText("Creating account...");
            new Thread(() -> {
                boolean ok = false;
                try {
                    ok = users.createAdmin(u, p);
                } catch (IllegalArgumentException ignored) {
                }
                boolean created = ok;
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    etPass.setText("");
                    etConfirm.setText("");
                    if (created) {
                        Toast.makeText(this, "Admin account created", Toast.LENGTH_SHORT).show();
                        Intent next = new Intent(this, LoginActivity.class);
                        next.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(next);
                        finish();
                    } else {
                        btn.setEnabled(true);
                        btn.setText("Create admin");
                        Toast.makeText(this, "Could not create admin", Toast.LENGTH_LONG).show();
                    }
                });
            }).start();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!isFinishing() && users != null && users.adminExists()) {
            goToLogin();
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (!isChangingConfigurations()) {
            if (etPass != null) etPass.setText("");
            if (etConfirm != null) etConfirm.setText("");
        }
    }

    private static void clearOnEdit(EditText field, TextInputLayout til) {
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                til.setError(null);
            }
            @Override public void afterTextChanged(Editable s) {}
        });
    }
}
