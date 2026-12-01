package com.csfa.csfa.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.csfa.csfa.R;
import com.csfa.csfa.data.PaymentRepository;
import com.csfa.csfa.model.Payment;
import com.csfa.csfa.model.User;
import com.csfa.csfa.security.Session;
import com.csfa.csfa.util.Money;

import java.util.ArrayList;
import java.util.List;

public class StudentHomeActivity extends BaseActivity {

    private PaymentRepository repo;
    private PaymentAdapter adapter;
    private final List<Payment> payments = new ArrayList<>();
    private TextView tvVerified, tvPending, tvHistoryCount;

    @Override
    protected Access requiredAccess() { return Access.STUDENT; }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        User current = Session.current();
        if (current == null || !current.isStudent()) {
            goToLogin();
            return;
        }
        setContentView(R.layout.activity_student_home);

        repo = new PaymentRepository(this);
        ((TextView) findViewById(R.id.tv_welcome)).setText("Welcome, " + current.getFullName());
        tvVerified = findViewById(R.id.tv_student_verified);
        tvPending = findViewById(R.id.tv_student_pending);
        tvHistoryCount = findViewById(R.id.tv_history_count);

        ListView list = findViewById(R.id.list_history);
        adapter = new PaymentAdapter(this, payments, false);
        list.setAdapter(adapter);
        list.setEmptyView(findViewById(R.id.tv_empty));
        list.setOnItemClickListener((p, v, pos, id) -> {
            if (pos < 0 || pos >= payments.size()) return;
            Payment pay = payments.get(pos);
            new AlertDialog.Builder(this)
                    .setTitle("Payment receipt")
                    .setMessage(pay.describe(false))
                    .setPositiveButton("Close", null)
                    .show();
        });

        findViewById(R.id.btn_pay).setOnClickListener(v -> startActivity(new Intent(this, PayActivity.class)));
        findViewById(R.id.btn_logout).setOnClickListener(v -> logout());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isFinishing() || adapter == null || !Session.isStudent()) return;
        try {
            payments.clear();
            payments.addAll(repo.myPayments());
            adapter.notifyDataSetChanged();

            long verifiedMinor = 0;
            int pendingCount = 0;
            for (Payment p : payments) {
                if (p.isVerified()) verifiedMinor += p.getAmountMinor();
                else if (p.isPending()) pendingCount++;
            }
            tvVerified.setText(Money.formatPretty(verifiedMinor));
            tvPending.setText(String.valueOf(pendingCount));
            tvHistoryCount.setText(payments.size() == 1 ? "1 entry" : payments.size() + " entries");
        } catch (SecurityException e) {
            goToLogin();
        }
    }
}
