package com.csfa.csfa.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.csfa.csfa.R;
import com.csfa.csfa.model.User;

import java.util.List;
import java.util.Locale;

public class StudentAdapter extends ArrayAdapter<User> {

    public StudentAdapter(Context context, List<User> items) {
        super(context, 0, items);
    }

    @NonNull
    @Override
    public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
        View v = convertView != null ? convertView
                : LayoutInflater.from(getContext()).inflate(R.layout.item_student, parent, false);
        User u = getItem(position);
        if (u == null) return v;

        ((TextView) v.findViewById(R.id.tv_initials)).setText(initials(u.getFullName()));
        ((TextView) v.findViewById(R.id.tv_name)).setText(u.getFullName());
        ((TextView) v.findViewById(R.id.tv_username)).setText("@" + u.getUsername());
        ((TextView) v.findViewById(R.id.tv_contact)).setText(u.getPhone() + " · " + u.getEmail());
        ((TextView) v.findViewById(R.id.tv_parent)).setText("Parent: " + u.getParentName() + " · " + u.getParentPhone());
        return v;
    }

    private static String initials(String fullName) {
        if (fullName == null) return "?";
        String trimmed = fullName.trim();
        if (trimmed.isEmpty()) return "?";
        String[] parts = trimmed.split("\\s+");
        if (parts.length == 1) {
            return firstChar(parts[0]).toUpperCase(Locale.ROOT);
        }
        return (firstChar(parts[0]) + firstChar(parts[parts.length - 1])).toUpperCase(Locale.ROOT);
    }

    private static String firstChar(String s) {
        if (s == null || s.isEmpty()) return "";
        int cp = s.codePointAt(0);
        return new String(Character.toChars(cp));
    }
}
