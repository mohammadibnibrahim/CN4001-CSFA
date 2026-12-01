package com.csfa.csfa.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import com.csfa.csfa.R;
import com.csfa.csfa.data.UserRepository;
import com.csfa.csfa.model.User;
import com.csfa.csfa.util.Validators;
import com.google.android.material.textfield.TextInputLayout;

public class AddStudentActivity extends BaseActivity {

    private UserRepository users;
    private TextInputLayout tilUsername, tilPassword, tilName, tilPhone, tilEmail,
            tilParentName, tilParentPhone, tilParentEmail;
    private EditText etUsername, etPassword, etName, etPhone, etEmail,
            etParentName, etParentPhone, etParentEmail;
    private Button btnSave;

    @Override
    protected Access requiredAccess() { return Access.ADMIN; }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        setContentView(R.layout.activity_add_student);

        users = new UserRepository(this);
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        tilUsername = findViewById(R.id.til_username);
        tilPassword = findViewById(R.id.til_password);
        tilName = findViewById(R.id.til_full_name);
        tilPhone = findViewById(R.id.til_phone);
        tilEmail = findViewById(R.id.til_email);
        tilParentName = findViewById(R.id.til_parent_name);
        tilParentPhone = findViewById(R.id.til_parent_phone);
        tilParentEmail = findViewById(R.id.til_parent_email);

        etUsername = findViewById(R.id.et_username);
        etPassword = findViewById(R.id.et_password);
        etName = findViewById(R.id.et_full_name);
        etPhone = findViewById(R.id.et_phone);
        etEmail = findViewById(R.id.et_email);
        etParentName = findViewById(R.id.et_parent_name);
        etParentPhone = findViewById(R.id.et_parent_phone);
        etParentEmail = findViewById(R.id.et_parent_email);
        btnSave = findViewById(R.id.btn_save);

        bindClear(etUsername, tilUsername);
        bindClear(etPassword, tilPassword);
        bindClear(etName, tilName);
        bindClear(etPhone, tilPhone);
        bindClear(etEmail, tilEmail);
        bindClear(etParentName, tilParentName);
        bindClear(etParentPhone, tilParentPhone);
        bindClear(etParentEmail, tilParentEmail);

        btnSave.setOnClickListener(v -> save());
    }

    private void save() {
        if (!btnSave.isEnabled()) return;
        String username = etUsername.getText().toString().trim();
        String password = etPassword.getText().toString();
        String name = etName.getText().toString().trim();
        String phone = etPhone.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String pName = etParentName.getText().toString().trim();
        String pPhone = etParentPhone.getText().toString().trim();
        String pEmail = etParentEmail.getText().toString().trim();

        if (fail(tilUsername, etUsername, Validators.username(username))) return;
        if (fail(tilPassword, etPassword, Validators.password(password))) return;
        if (fail(tilName, etName, Validators.personName(name))) return;
        if (fail(tilPhone, etPhone, Validators.phone(phone))) return;
        if (fail(tilEmail, etEmail, Validators.email(email))) return;
        if (fail(tilParentName, etParentName, Validators.personName(pName))) return;
        if (fail(tilParentPhone, etParentPhone, Validators.phone(pPhone))) return;
        if (!pEmail.isEmpty() && fail(tilParentEmail, etParentEmail, Validators.email(pEmail))) return;

        User s = new User(0, username, User.ROLE_STUDENT, name,
                Validators.normalizePhone(phone), email, pName,
                Validators.normalizePhone(pPhone), pEmail);

        btnSave.setEnabled(false);
        btnSave.setText("Saving...");
        new Thread(() -> {
            long id = -1;
            boolean authError = false;
            boolean invalidError = false;
            try {
                id = users.createStudent(s, password);
            } catch (SecurityException e) {
                authError = true;
            } catch (IllegalArgumentException e) {
                invalidError = true;
            }
            long resultId = id;
            boolean isAuthError = authError;
            boolean isInvalidError = invalidError;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (isAuthError) {
                    goToLogin();
                    return;
                }
                btnSave.setEnabled(true);
                btnSave.setText("Save student");
                if (isInvalidError) {
                    Toast.makeText(this, "Invalid student details", Toast.LENGTH_LONG).show();
                    return;
                }
                if (resultId == -1) {
                    tilUsername.setError("Username already taken");
                    etUsername.requestFocus();
                    return;
                }
                etPassword.setText("");
                Toast.makeText(this, "Student added", Toast.LENGTH_SHORT).show();
                finish();
            });
        }).start();
    }

    private boolean fail(TextInputLayout til, EditText field, String error) {
        if (error == null) return false;
        til.setError(error);
        field.requestFocus();
        return true;
    }

    private static void bindClear(EditText field, TextInputLayout til) {
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                til.setError(null);
            }
            @Override public void afterTextChanged(Editable s) {}
        });
    }
}
