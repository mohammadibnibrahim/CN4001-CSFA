package com.csfa.csfa.ui;

import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import com.csfa.csfa.R;
import com.csfa.csfa.data.PaymentRepository;
import com.csfa.csfa.model.Payment;
import com.csfa.csfa.model.PaymentMethods;
import com.csfa.csfa.util.Money;
import com.csfa.csfa.util.Validators;
import com.google.android.material.textfield.TextInputLayout;

import java.util.List;

public class PayActivity extends BaseActivity {

    private PaymentRepository repo;
    private RadioGroup rgCategory;
    private Spinner spMethod;
    private TextView tvSelectedAmount, tvMethodHint;
    private TextInputLayout tilReference, tilComment;
    private EditText etReference, etComment;
    private Button btnSubmit;
    private List<String> methods;

    @Override
    protected Access requiredAccess() { return Access.STUDENT; }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        setContentView(R.layout.activity_pay);

        repo = new PaymentRepository(this);
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        rgCategory = findViewById(R.id.rg_category);
        tvSelectedAmount = findViewById(R.id.tv_selected_amount);
        spMethod = findViewById(R.id.sp_method);
        tvMethodHint = findViewById(R.id.tv_method_hint);
        tilReference = findViewById(R.id.til_reference);
        tilComment = findViewById(R.id.til_comment);
        etReference = findViewById(R.id.et_reference);
        etComment = findViewById(R.id.et_comment);
        btnSubmit = findViewById(R.id.btn_submit);

        rgCategory.setOnCheckedChangeListener((group, checkedId) -> updateAmountDisplay(checkedId));
        updateAmountDisplay(rgCategory.getCheckedRadioButtonId());

        try {
            methods = repo.methodNames();
        } catch (SecurityException e) {
            goToLogin();
            return;
        }
        spMethod.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, methods));
        spMethod.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < methods.size()) {
                    updateMethodUi(methods.get(position));
                }
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {
                tilReference.setVisibility(View.GONE);
            }
        });

        etReference.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                validateReferenceLive(s == null ? "" : s.toString());
            }
        });
        etReference.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                String method = selectedMethod();
                String raw = etReference.getText() == null ? "" : etReference.getText().toString().trim();
                if (method != null && !PaymentMethods.isCash(method) && !raw.isEmpty()) {
                    tilReference.setError(Validators.referenceError(method, raw));
                }
            }
        });
        etComment.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                tilComment.setError(null);
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        btnSubmit.setOnClickListener(v -> submit());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!isFinishing() && rgCategory != null) {
            updateAmountDisplay(rgCategory.getCheckedRadioButtonId());
        }
    }

    private void updateAmountDisplay(int checkedId) {
        String cat = checkedId == R.id.rb_class ? Payment.CAT_CLASS : Payment.CAT_SESSION;
        tvSelectedAmount.setText(Money.formatPretty(Payment.fixedAmountMinor(cat)));
    }

    private String selectedMethod() {
        int selectedPos = spMethod.getSelectedItemPosition();
        if (methods == null || methods.isEmpty() || selectedPos < 0 || selectedPos >= methods.size()) {
            return null;
        }
        return methods.get(selectedPos);
    }

    private void validateReferenceLive(String raw) {
        String method = selectedMethod();
        if (method == null || PaymentMethods.isCash(method)) {
            tilReference.setError(null);
            return;
        }
        String partialError = Validators.referencePartialError(method, raw);
        if (partialError != null) {
            tilReference.setError(partialError);
            return;
        }
        if (raw.trim().length() >= 6) {
            tilReference.setError(Validators.referenceError(method, raw));
        } else {
            tilReference.setError(null);
        }
    }

    private void updateMethodUi(String method) {
        etReference.setText("");
        tilReference.setError(null);
        if (PaymentMethods.isCash(method)) {
            tilReference.setVisibility(View.GONE);
            tilReference.setHelperText(null);
            tvMethodHint.setText("Cash payments are confirmed manually by the administrator.");
        } else if (PaymentMethods.VODAFONE.equals(method)) {
            tilReference.setVisibility(View.VISIBLE);
            tilReference.setHint("TRX ID (from Vodafone Cash SMS)");
            tilReference.setHelperText("6-20 digits only");
            etReference.setInputType(InputType.TYPE_CLASS_NUMBER);
            etReference.setTypeface(Typeface.MONOSPACE);
            tvMethodHint.setText("Enter the numeric TRX ID (رقم العملية) from your Vodafone Cash receipt SMS.");
        } else {
            tilReference.setVisibility(View.VISIBLE);
            tilReference.setHint("Ref# / RefID (from InstaPay SMS)");
            tilReference.setHelperText("6-20 letters and digits (must include a letter)");
            etReference.setInputType(InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            etReference.setTypeface(Typeface.MONOSPACE);
            tvMethodHint.setText("Enter the 6-20 character Ref# or RefID from your InstaPay confirmation SMS.");
        }
    }

    private void submit() {
        if (!btnSubmit.isEnabled()) return;
        String category;
        int checked = rgCategory.getCheckedRadioButtonId();
        if (checked == R.id.rb_session) category = Payment.CAT_SESSION;
        else if (checked == R.id.rb_class) category = Payment.CAT_CLASS;
        else {
            Toast.makeText(this, "Choose what you are paying for", Toast.LENGTH_SHORT).show();
            return;
        }

        String method = selectedMethod();
        if (method == null) return;
        String ref = PaymentMethods.isCash(method) ? null : etReference.getText().toString();
        String refError = Validators.referenceError(method, ref);
        if (refError != null) {
            tilReference.setError(refError);
            etReference.requestFocus();
            return;
        }
        String comment = etComment.getText().toString();
        String error = Validators.commentError(comment);
        if (error != null) {
            tilComment.setError(error);
            etComment.requestFocus();
            return;
        }
        btnSubmit.setEnabled(false);
        try {
            long id = repo.submitPayment(category, method, Payment.fixedAmountMinor(category), ref, comment);
            if (id == -1) {
                btnSubmit.setEnabled(true);
                Toast.makeText(this, "Payment could not be saved. Check for a duplicate reference.", Toast.LENGTH_LONG).show();
                return;
            }
            Toast.makeText(this, "Payment submitted. It will show as verified once confirmed.",
                    Toast.LENGTH_LONG).show();
            finish();
        } catch (SecurityException e) {
            goToLogin();
        } catch (IllegalArgumentException e) {
            btnSubmit.setEnabled(true);
            Toast.makeText(this, "Invalid payment details", Toast.LENGTH_LONG).show();
        }
    }
}
