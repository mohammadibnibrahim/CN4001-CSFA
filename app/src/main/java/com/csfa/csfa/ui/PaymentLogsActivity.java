package com.csfa.csfa.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.csfa.csfa.R;
import com.csfa.csfa.data.PaymentRepository;
import com.csfa.csfa.model.Payment;
import com.csfa.csfa.model.PaymentMethods;
import com.csfa.csfa.security.Session;
import com.csfa.csfa.util.Money;
import com.csfa.csfa.util.PaymentFilter;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.List;

public class PaymentLogsActivity extends BaseActivity {

    public static final String EXTRA_STUDENT_ID = "student_id";

    private PaymentRepository repo;
    private long studentId = -1;
    private PaymentAdapter adapter;
    private TextView tvSummary;
    private Spinner categoryFilter, statusFilter;
    private Button btnScanSms, btnScanResults;
    private final List<Payment> all = new ArrayList<>();
    private final List<Payment> shown = new ArrayList<>();
    private PaymentRepository.ScanResult lastScan;

    private final ActivityResultLauncher<String> smsPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    scanSms();
                } else if (!ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.READ_SMS)) {
                    showPermissionSettingsDialog();
                } else {
                    Toast.makeText(this, "SMS permission is needed to scan payment messages",
                            Toast.LENGTH_LONG).show();
                }
            });

    @Override
    protected Access requiredAccess() { return Access.ADMIN; }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        setContentView(R.layout.activity_payment_logs);

        repo = new PaymentRepository(this);
        studentId = getIntent().getLongExtra(EXTRA_STUDENT_ID, -1);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        tvSummary = findViewById(R.id.tv_summary);
        btnScanSms = findViewById(R.id.btn_scan_sms);
        btnScanResults = findViewById(R.id.btn_scan_results);

        if (studentId > 0) {
            try {
                String name = repo.studentNameById(studentId);
                if (name != null && !name.isEmpty()) {
                    ((TextView) findViewById(R.id.tv_screen_title)).setText(name);
                    ((TextView) findViewById(R.id.tv_screen_subtitle)).setText("Student payment logs");
                }
            } catch (SecurityException e) {
                goToLogin();
                return;
            }
        }

        ListView list = findViewById(R.id.list_payments);
        adapter = new PaymentAdapter(this, shown, studentId <= 0);
        list.setAdapter(adapter);
        list.setEmptyView(findViewById(R.id.tv_empty));
        list.setOnItemClickListener((p, v, pos, id) -> {
            if (pos < 0 || pos >= shown.size()) return;
            Payment pay = shown.get(pos);
            if (pay.isPending()) {
                decide(pay);
            } else {
                new AlertDialog.Builder(this)
                        .setTitle("Payment details")
                        .setMessage(pay.describe(true))
                        .setPositiveButton("Close", null)
                        .show();
            }
        });

        btnScanSms.setOnClickListener(v -> onScanClicked());
        btnScanResults.setOnClickListener(v -> showScanResults());

        categoryFilter = findViewById(R.id.sp_filter_category);
        statusFilter = findViewById(R.id.sp_filter_status);
        categoryFilter.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"All categories", "Per Class", "Per Session"}));
        statusFilter.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"All statuses", "Verified", "Pending", "Rejected"}));

        AdapterView.OnItemSelectedListener listener = new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) { applyFilters(); }
            @Override public void onNothingSelected(AdapterView<?> parent) { applyFilters(); }
        };
        categoryFilter.setOnItemSelectedListener(listener);
        statusFilter.setOnItemSelectedListener(listener);
        findViewById(R.id.btn_clear_filters).setOnClickListener(v -> {
            categoryFilter.setSelection(0);
            statusFilter.setSelection(0);
            applyFilters();
        });
        reload();
    }

    private void showScanResults() {
        if (lastScan == null) return;
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_scan_results, null);

        ((TextView) dialogView.findViewById(R.id.tv_stat_verified)).setText(String.valueOf(lastScan.verified));
        ((TextView) dialogView.findViewById(R.id.tv_stat_trusted)).setText(String.valueOf(lastScan.trustedMessages));
        ((TextView) dialogView.findViewById(R.id.tv_stat_ignored)).setText(String.valueOf(lastScan.ignoredMessages));

        ListView resultsList = dialogView.findViewById(R.id.list_scan_results);
        TextView tvScanEmpty = dialogView.findViewById(R.id.tv_scan_empty);
        List<PaymentRepository.ScanEntry> displayed = new ArrayList<>();
        ScanEntryAdapter scanAdapter = new ScanEntryAdapter(displayed);
        resultsList.setAdapter(scanAdapter);

        boolean hasTrusted = false;
        for (PaymentRepository.ScanEntry item : lastScan.items) {
            if (item.trusted) {
                hasTrusted = true;
                break;
            }
        }

        ChipGroup chipGroup = dialogView.findViewById(R.id.cg_scan_filter);
        chipGroup.check(hasTrusted ? R.id.chip_bank_only : R.id.chip_all_sms);
        Runnable refresh = () -> {
            boolean bankOnly = chipGroup.getCheckedChipId() == R.id.chip_bank_only;
            displayed.clear();
            for (PaymentRepository.ScanEntry item : lastScan.items) {
                if (!bankOnly || item.trusted) displayed.add(item);
            }
            scanAdapter.notifyDataSetChanged();
            boolean empty = displayed.isEmpty();
            tvScanEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
            resultsList.setVisibility(empty ? View.GONE : View.VISIBLE);
        };
        chipGroup.setOnCheckedStateChangeListener((group, checkedIds) -> refresh.run());
        refresh.run();

        new AlertDialog.Builder(this)
                .setTitle("SMS verification results")
                .setView(dialogView)
                .setPositiveButton("Close", null)
                .show();
    }

    private final class ScanEntryAdapter extends ArrayAdapter<PaymentRepository.ScanEntry> {
        ScanEntryAdapter(List<PaymentRepository.ScanEntry> items) {
            super(PaymentLogsActivity.this, 0, items);
        }

        @NonNull
        @Override
        public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
            View v = convertView != null ? convertView
                    : LayoutInflater.from(getContext()).inflate(R.layout.item_scan_entry, parent, false);
            PaymentRepository.ScanEntry item = getItem(position);
            if (item == null) return v;

            ((TextView) v.findViewById(R.id.tv_scan_title)).setText(item.title);
            ((TextView) v.findViewById(R.id.tv_scan_detail)).setText(item.detail);

            int bgRes;
            int fgRes;
            String label;
            switch (item.outcome) {
                case VERIFIED:
                    bgRes = R.color.csfa_teal_light;
                    fgRes = R.color.csfa_teal;
                    label = "Verified";
                    break;
                case ALREADY_VERIFIED:
                    bgRes = R.color.csfa_teal_light;
                    fgRes = R.color.csfa_ink_soft;
                    label = "Already verified";
                    break;
                case IGNORED:
                    bgRes = R.color.csfa_slate_light;
                    fgRes = R.color.csfa_ink_soft;
                    label = "Ignored";
                    break;
                default:
                    bgRes = R.color.csfa_rose_light;
                    fgRes = R.color.csfa_rose;
                    label = "Not accepted";
                    break;
            }

            int fg = ContextCompat.getColor(getContext(), fgRes);
            int bg = ContextCompat.getColor(getContext(), bgRes);
            Drawable bar = v.findViewById(R.id.view_scan_bar).getBackground().mutate();
            bar.setTint(fg);

            TextView badge = v.findViewById(R.id.tv_scan_badge);
            Drawable badgeBg = badge.getBackground().mutate();
            badgeBg.setTint(bg);
            badge.setTextColor(fg);
            badge.setText(label);
            return v;
        }
    }

    private void reload() {
        if (!Session.isAdmin()) {
            goToLogin();
            return;
        }
        try {
            all.clear();
            all.addAll(studentId > 0 ? repo.paymentsForStudent(studentId) : repo.allPayments());
            applyFilters();
        } catch (SecurityException e) {
            goToLogin();
        }
    }

    private void applyFilters() {
        shown.clear();
        for (Payment p : all) {
            if (PaymentFilter.matches(p, categoryFilter.getSelectedItemPosition(),
                    statusFilter.getSelectedItemPosition(), "")) {
                shown.add(p);
            }
        }
        adapter.notifyDataSetChanged();
        long verifiedTotal = 0;
        int pendingCount = 0;
        for (Payment p : shown) {
            if (p.isVerified()) verifiedTotal += p.getAmountMinor();
            else if (p.isPending()) pendingCount++;
        }
        tvSummary.setText(shown.size() + " payments · " + pendingCount + " pending · verified "
                + Money.formatPretty(verifiedTotal));
    }

    private void onScanClicked() {
        if (!Session.isAdmin()) {
            goToLogin();
            return;
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_SMS)
                == PackageManager.PERMISSION_GRANTED) {
            scanSms();
        } else {
            smsPermission.launch(Manifest.permission.READ_SMS);
        }
    }

    private void showPermissionSettingsDialog() {
        new AlertDialog.Builder(this)
                .setTitle("SMS permission required")
                .setMessage("Allow SMS access in App Settings so CSFA can read QNB EGYPT and Vodafone Cash confirmation receipts.")
                .setPositiveButton("Open Settings", (d, w) -> {
                    Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", getPackageName(), null));
                    startActivity(intent);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void scanSms() {
        if (!btnScanSms.isEnabled()) return;
        btnScanSms.setEnabled(false);
        btnScanSms.setText("Scanning...");
        new Thread(() -> {
            try {
                PaymentRepository.ScanResult r = repo.scanSms();
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    btnScanSms.setEnabled(true);
                    btnScanSms.setText("Scan SMS");
                    lastScan = r;
                    btnScanResults.setEnabled(true);
                    reload();
                    showScanResults();
                });
            } catch (SecurityException | IllegalStateException e) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (!Session.isAdmin()) {
                        goToLogin();
                        return;
                    }
                    btnScanSms.setEnabled(true);
                    btnScanSms.setText("Scan SMS");
                    Toast.makeText(this, "SMS scan unavailable. Check SMS permission.",
                            Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private void decide(Payment p) {
        AlertDialog.Builder dialog = new AlertDialog.Builder(this)
                .setTitle("Pending payment")
                .setMessage(p.describe(true))
                .setNegativeButton("Reject", (d, w) -> {
                    try {
                        repo.setStatus(p.getId(), Payment.ST_REJECTED);
                        reload();
                    } catch (SecurityException e) {
                        goToLogin();
                    }
                })
                .setNeutralButton("Close", null);
        if (PaymentMethods.isCash(p.getMethod())) {
            dialog.setPositiveButton("Mark verified", (d, w) -> {
                try {
                    if (!repo.setStatus(p.getId(), Payment.ST_VERIFIED)) {
                        Toast.makeText(this, "Only cash can be manually verified. Electronic payments must pass Scan SMS.",
                                Toast.LENGTH_LONG).show();
                    }
                    reload();
                } catch (SecurityException e) {
                    goToLogin();
                }
            });
        }
        dialog.show();
    }
}
