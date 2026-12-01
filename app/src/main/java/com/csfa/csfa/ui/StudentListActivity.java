package com.csfa.csfa.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.csfa.csfa.R;
import com.csfa.csfa.data.UserRepository;
import com.csfa.csfa.data.UserRepository.PaymentFilter;
import com.csfa.csfa.model.User;
import com.csfa.csfa.security.Session;

import java.util.ArrayList;
import java.util.List;

public class StudentListActivity extends BaseActivity {

    private static final String[] FILTER_LABELS = {
            "All students", "Paid (has a verified payment)", "Unpaid", "Pending verification"};
    private static final PaymentFilter[] FILTERS = {
            PaymentFilter.ALL, PaymentFilter.PAID, PaymentFilter.UNPAID, PaymentFilter.PENDING};

    private UserRepository users;
    private Spinner spFilter;
    private TextView tvCount;
    private StudentAdapter adapter;
    private final List<User> shown = new ArrayList<>();

    @Override
    protected Access requiredAccess() { return Access.ADMIN; }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        setContentView(R.layout.activity_student_list);

        users = new UserRepository(this);
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        tvCount = findViewById(R.id.tv_student_count);

        spFilter = findViewById(R.id.sp_filter);
        spFilter.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, FILTER_LABELS));
        spFilter.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { reload(); }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        });

        ListView list = findViewById(R.id.list_students);
        adapter = new StudentAdapter(this, shown);
        list.setAdapter(adapter);
        list.setEmptyView(findViewById(R.id.tv_empty));

        list.setOnItemClickListener((p, v, pos, id) -> {
            if (pos < 0 || pos >= shown.size()) return;
            Intent i = new Intent(this, PaymentLogsActivity.class);
            i.putExtra(PaymentLogsActivity.EXTRA_STUDENT_ID, shown.get(pos).getId());
            startActivity(i);
        });
        list.setOnItemLongClickListener((p, v, pos, id) -> {
            if (pos < 0 || pos >= shown.size()) return true;
            confirmDelete(shown.get(pos));
            return true;
        });

        findViewById(R.id.btn_add).setOnClickListener(
                v -> startActivity(new Intent(this, AddStudentActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!isFinishing() && adapter != null && Session.isAdmin()) reload();
    }

    private void reload() {
        if (!Session.isAdmin()) {
            goToLogin();
            return;
        }
        int pos = spFilter.getSelectedItemPosition();
        if (pos < 0 || pos >= FILTERS.length) pos = 0;
        try {
            shown.clear();
            shown.addAll(users.listStudents(FILTERS[pos]));
            adapter.notifyDataSetChanged();
            tvCount.setText(shown.size() == 1 ? "1 student" : shown.size() + " students");
        } catch (SecurityException e) {
            goToLogin();
        }
    }

    private void confirmDelete(User u) {
        new AlertDialog.Builder(this)
                .setTitle("Remove student?")
                .setMessage("Remove " + u.getFullName() + "? Their payment records are kept in the logs.")
                .setPositiveButton("Remove", (d, w) -> {
                    try {
                        if (users.deleteStudent(u.getId())) {
                            Toast.makeText(this, "Student removed", Toast.LENGTH_SHORT).show();
                            reload();
                        }
                    } catch (SecurityException e) {
                        goToLogin();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
