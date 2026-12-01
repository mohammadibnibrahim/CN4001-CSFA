package com.csfa.csfa.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.csfa.csfa.model.User;
import com.csfa.csfa.security.PasswordHasher;
import com.csfa.csfa.security.Session;
import com.csfa.csfa.util.Validators;

import java.util.ArrayList;
import java.util.List;

public class UserRepository {

    public enum PaymentFilter { ALL, PAID, UNPAID, PENDING }

    private static final int FAILS_PER_LOCK = 5;
    private static final long BASE_LOCK_MS = 5 * 60 * 1000L;
    private static final long MAX_LOCK_MS = BASE_LOCK_MS << 4;
    private static final int MAX_PASSWORD_LENGTH = 128;

    private static final String COLS =
            "id, username, role, full_name, phone, email, parent_name, parent_phone, parent_email";

    private final DatabaseHelper helper;

    public UserRepository(Context context) {
        this.helper = DatabaseHelper.get(context);
    }

    public boolean adminExists() {
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT 1 FROM users WHERE role = ? LIMIT 1",
                new String[]{User.ROLE_ADMIN})) {
            return c.moveToFirst();
        }
    }

    public boolean createAdmin(String username, String password) {
        String cleanUser = username == null ? null : username.trim();
        if (Validators.username(cleanUser) != null || Validators.password(password) != null) {
            throw new IllegalArgumentException("Invalid admin credentials");
        }
        synchronized (UserRepository.class) {
            SQLiteDatabase db = helper.getWritableDatabase();
            db.beginTransaction();
            try {
                try (Cursor c = db.rawQuery("SELECT 1 FROM users WHERE role = ? LIMIT 1",
                        new String[]{User.ROLE_ADMIN})) {
                    if (c.moveToFirst()) return false;
                }
                ContentValues v = credentialValues(cleanUser, password, User.ROLE_ADMIN);
                v.put("full_name", "Administrator");
                long id = db.insert("users", null, v);
                if (id == -1) return false;
                db.setTransactionSuccessful();
                return true;
            } finally {
                db.endTransaction();
            }
        }
    }

    public AuthResult authenticate(String username, String password) {
        String cleanUser = username == null ? null : username.trim();
        if (cleanUser == null || password == null || cleanUser.isEmpty() || password.isEmpty()
                || cleanUser.length() > 64 || password.length() > MAX_PASSWORD_LENGTH) {
            return AuthResult.invalid();
        }
        synchronized (UserRepository.class) {
            SQLiteDatabase db = helper.getWritableDatabase();

            User user;
            String hash;
            int failed;
            long lockedUntil;
            try (Cursor c = db.rawQuery("SELECT " + COLS + ", password_hash, failed_attempts, locked_until"
                    + " FROM users WHERE username = ?", new String[]{cleanUser})) {
                if (!c.moveToFirst()) {
                    PasswordHasher.verifyDummy(password);
                    return AuthResult.invalid();
                }
                user = mapUser(c);
                hash = c.getString(9);
                failed = c.getInt(10);
                lockedUntil = c.getLong(11);
            }

            if (!User.isValidRole(user.getRole())) {
                PasswordHasher.verifyDummy(password);
                return AuthResult.invalid();
            }

            long now = System.currentTimeMillis();
            if (lockedUntil > now) {
                long remaining = Math.min(lockedUntil - now, MAX_LOCK_MS);
                if (lockedUntil - now > MAX_LOCK_MS) {
                    ContentValues clamp = new ContentValues();
                    clamp.put("locked_until", now + MAX_LOCK_MS);
                    db.update("users", clamp, "id = ?", new String[]{String.valueOf(user.getId())});
                }
                PasswordHasher.verifyDummy(password);
                return AuthResult.locked(remaining);
            }

            boolean verified = PasswordHasher.verify(password, hash);
            String newHash = verified && PasswordHasher.needsRehash(hash) ? PasswordHasher.hash(password) : null;

            db.beginTransaction();
            try {
                ContentValues v = new ContentValues();
                String[] idArg = {String.valueOf(user.getId())};

                if (verified) {
                    v.put("failed_attempts", 0);
                    v.put("locked_until", 0);
                    if (newHash != null) {
                        v.put("password_hash", newHash);
                    }
                    db.update("users", v, "id = ?", idArg);
                    db.setTransactionSuccessful();
                    return AuthResult.success(user);
                }

                if (failed < Integer.MAX_VALUE) {
                    failed++;
                }
                v.put("failed_attempts", failed);
                AuthResult result = AuthResult.invalid();
                if (failed % FAILS_PER_LOCK == 0) {
                    long lockMs = BASE_LOCK_MS * (1L << Math.min(failed / FAILS_PER_LOCK - 1, 4));
                    v.put("locked_until", now + lockMs);
                    result = AuthResult.locked(lockMs);
                }
                db.update("users", v, "id = ?", idArg);
                db.setTransactionSuccessful();
                return result;
            } finally {
                db.endTransaction();
            }
        }
    }

    public long createStudent(User s, String password) {
        Session.requireAdmin();
        if (s == null) {
            throw new IllegalArgumentException("Student required");
        }
        String username = s.getUsername() == null ? null : s.getUsername().trim();
        String fullName = s.getFullName() == null ? null : s.getFullName().trim();
        String phone = Validators.normalizePhone(s.getPhone());
        String email = s.getEmail() == null ? null : s.getEmail().trim();
        String parentName = s.getParentName() == null ? null : s.getParentName().trim();
        String parentPhone = Validators.normalizePhone(s.getParentPhone());
        String parentEmail = s.getParentEmail() == null ? "" : s.getParentEmail().trim();

        if (Validators.username(username) != null
                || Validators.password(password) != null
                || Validators.personName(fullName) != null
                || phone == null
                || Validators.email(email) != null
                || Validators.personName(parentName) != null
                || parentPhone == null
                || (!parentEmail.isEmpty() && Validators.email(parentEmail) != null)) {
            throw new IllegalArgumentException("Invalid student details");
        }

        ContentValues v = credentialValues(username, password, User.ROLE_STUDENT);
        v.put("full_name", fullName);
        v.put("phone", phone);
        v.put("email", email);
        v.put("parent_name", parentName);
        v.put("parent_phone", parentPhone);
        v.put("parent_email", parentEmail);
        return helper.getWritableDatabase().insert("users", null, v);
    }

    public List<User> listStudents(PaymentFilter filter) {
        Session.requireAdmin();
        String extra;
        switch (filter) {
            case PAID:
                extra = " AND EXISTS (SELECT 1 FROM payments p WHERE p.student_id = users.id AND p.status = 'VERIFIED')";
                break;
            case UNPAID:
                extra = " AND NOT EXISTS (SELECT 1 FROM payments p WHERE p.student_id = users.id AND p.status = 'VERIFIED')";
                break;
            case PENDING:
                extra = " AND EXISTS (SELECT 1 FROM payments p WHERE p.student_id = users.id AND p.status = 'PENDING')";
                break;
            default:
                extra = "";
        }
        List<User> out = new ArrayList<>();
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT " + COLS + " FROM users WHERE role = ?" + extra
                + " ORDER BY full_name COLLATE NOCASE", new String[]{User.ROLE_STUDENT})) {
            while (c.moveToNext()) out.add(mapUser(c));
        }
        return out;
    }

    public boolean deleteStudent(long studentId) {
        Session.requireAdmin();
        if (studentId <= 0) return false;
        return helper.getWritableDatabase().delete("users", "id = ? AND role = ?",
                new String[]{String.valueOf(studentId), User.ROLE_STUDENT}) > 0;
    }

    private ContentValues credentialValues(String username, String password, String role) {
        ContentValues v = new ContentValues();
        v.put("username", username);
        v.put("password_hash", PasswordHasher.hash(password));
        v.put("role", role);
        v.put("created_at", System.currentTimeMillis());
        return v;
    }

    private static User mapUser(Cursor c) {
        return new User(c.getLong(0), c.getString(1), c.getString(2), c.getString(3),
                c.getString(4), c.getString(5), c.getString(6), c.getString(7), c.getString(8));
    }
}
