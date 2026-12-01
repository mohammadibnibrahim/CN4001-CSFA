package com.csfa.csfa.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.csfa.csfa.R;
import com.csfa.csfa.data.PaymentRepository;
import com.csfa.csfa.model.User;
import com.csfa.csfa.security.Session;
import com.csfa.csfa.util.Money;

public class AdminHomeActivity extends BaseActivity {

    private PaymentRepository repo;
    private TextView tvStudents, tvPending, tvVerified, tvPendingBadge;

    @Override
    protected Access requiredAccess() { return Access.ADMIN; }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        User current = Session.current();
        if (current == null || !current.isAdmin()) {
            goToLogin();
            return;
        }
        setContentView(R.layout.activity_admin_home);

        repo = new PaymentRepository(this);
        ((TextView) findViewById(R.id.tv_welcome)).setText("Hello, " + current.getUsername());
        tvStudents = findViewById(R.id.tv_stat_students);
        tvPending = findViewById(R.id.tv_stat_pending);
        tvVerified = findViewById(R.id.tv_stat_verified);
        tvPendingBadge = findViewById(R.id.tv_pending_badge);

        findViewById(R.id.btn_payments).setOnClickListener(
                v -> startActivity(new Intent(this, PaymentLogsActivity.class)));
        findViewById(R.id.btn_students).setOnClickListener(
                v -> startActivity(new Intent(this, StudentListActivity.class)));
        findViewById(R.id.btn_add_student).setOnClickListener(
                v -> startActivity(new Intent(this, AddStudentActivity.class)));
        findViewById(R.id.btn_logout).setOnClickListener(v -> logout());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isFinishing() || repo == null || !Session.isAdmin()) return;
        try {
            PaymentRepository.DashboardStats stats = repo.dashboardStats();
            tvStudents.setText(String.valueOf(stats.studentCount));
            tvPending.setText(String.valueOf(stats.pendingCount));
            tvVerified.setText(Money.formatPretty(stats.verifiedTotalMinor));
            if (stats.pendingCount > 0) {
                tvPendingBadge.setVisibility(View.VISIBLE);
                tvPendingBadge.setText(stats.pendingCount + " pending");
            } else {
                tvPendingBadge.setVisibility(View.GONE);
            }
        } catch (SecurityException e) {
            goToLogin();
        }
    }
}
