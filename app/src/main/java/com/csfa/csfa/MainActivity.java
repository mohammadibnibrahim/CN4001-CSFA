package com.csfa.csfa;

import android.content.Intent;
import android.os.Bundle;
import android.view.WindowManager;

import androidx.appcompat.app.AppCompatActivity;

import com.csfa.csfa.data.UserRepository;
import com.csfa.csfa.security.Session;
import com.csfa.csfa.ui.LoginActivity;
import com.csfa.csfa.ui.SetupAdminActivity;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE);
        Session.end();
        boolean ready = new UserRepository(this).adminExists();
        Intent next = new Intent(this, ready ? LoginActivity.class : SetupAdminActivity.class);
        next.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(next);
        finish();
    }
}
