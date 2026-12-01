package com.csfa.csfa.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "csfa.db";
    private static final int DB_VERSION = 2;
    private static DatabaseHelper instance;

    public static synchronized DatabaseHelper get(Context context) {
        if (instance == null) instance = new DatabaseHelper(context.getApplicationContext());
        return instance;
    }

    private DatabaseHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        db.setForeignKeyConstraintsEnabled(true);
        try (Cursor c = db.rawQuery("PRAGMA secure_delete = ON", null)) {
            if (c != null) {
                c.moveToFirst();
            }
        }
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE users ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "username TEXT NOT NULL UNIQUE COLLATE NOCASE,"
                + "password_hash TEXT NOT NULL,"
                + "role TEXT NOT NULL,"
                + "full_name TEXT,"
                + "phone TEXT,"
                + "email TEXT,"
                + "parent_name TEXT,"
                + "parent_phone TEXT,"
                + "parent_email TEXT,"
                + "failed_attempts INTEGER NOT NULL DEFAULT 0,"
                + "locked_until INTEGER NOT NULL DEFAULT 0,"
                + "created_at INTEGER NOT NULL)");
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_users_single_admin ON users(role) WHERE role = 'ADMIN'");

        db.execSQL("CREATE TABLE payment_methods ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "name TEXT NOT NULL UNIQUE COLLATE NOCASE,"
                + "requires_sms INTEGER NOT NULL DEFAULT 1)");

        db.execSQL("CREATE TABLE payments ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "student_id INTEGER REFERENCES users(id) ON DELETE SET NULL,"
                + "student_name TEXT NOT NULL,"
                + "category TEXT NOT NULL,"
                + "method TEXT NOT NULL,"
                + "amount_minor INTEGER NOT NULL CHECK(amount_minor > 0),"
                + "reference_id TEXT NOT NULL UNIQUE,"
                + "status TEXT NOT NULL DEFAULT 'PENDING',"
                + "note TEXT,"
                + "created_at INTEGER NOT NULL,"
                + "verified_at INTEGER)");
        db.execSQL("CREATE INDEX idx_payments_student ON payments(student_id)");

        seedMethod(db, "InstaPay", 1);
    }

    @Override
    public void onOpen(SQLiteDatabase db) {
        super.onOpen(db);
        if (!db.isReadOnly()) {
            try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM users WHERE role = 'ADMIN'", null)) {
                if (c.moveToFirst() && c.getInt(0) <= 1) {
                    db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_users_single_admin ON users(role) WHERE role = 'ADMIN'");
                }
            }
        }
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
    }

    private void seedMethod(SQLiteDatabase db, String name, int requiresSms) {
        ContentValues v = new ContentValues();
        v.put("name", name);
        v.put("requires_sms", requiresSms);
        db.insert("payment_methods", null, v);
    }
}
