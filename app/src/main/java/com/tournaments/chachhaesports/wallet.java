package com.tournaments.chachhaesports;


import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.firebase.auth.FirebaseAuth;
import com.tournaments.chachhaesports.Models.UserModel;
import java.util.Locale;

public class wallet extends AppCompatActivity {

  TextView totalBalance, depositedBalance, bonusBalance, winningBalance;
  LinearLayout txn, withdraw, addMoney;
  FirebaseAuth auth;
  ImageView back_btn;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    EdgeToEdge.enable(this);
    setContentView(R.layout.activity_wallet);
    back_btn = findViewById(R.id.back_button);
    back_btn.setOnClickListener(v -> finish());

    // Initialize views
    totalBalance = findViewById(R.id.totalBalance);
    depositedBalance = findViewById(R.id.depositedBalance);
    bonusBalance = findViewById(R.id.bonusBalance);
    winningBalance = findViewById(R.id.winningBalance);
    txn = findViewById(R.id.txn);
    withdraw = findViewById(R.id.withdraw);
    addMoney = findViewById(R.id.addMoney);

    auth = FirebaseAuth.getInstance();

    // Hide ActionBar
    if (getSupportActionBar() != null) {
      getSupportActionBar().hide();
    }

    // Buttons click handlers
    txn.setOnClickListener(v -> startActivity(new Intent(wallet.this, transactionsActivity.class)));
    addMoney.setOnClickListener(v -> startActivity(new Intent(wallet.this, AddMoney.class)));
    withdraw.setOnClickListener(v -> startActivity(new Intent(wallet.this, Withdraw.class)));

    // Window insets
    ViewCompat.setOnApplyWindowInsetsListener(
        findViewById(R.id.main),
        (v, insets) -> {
          Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
          v.setPadding(systemBars.left, 0, systemBars.right, systemBars.bottom);
          return insets;
        });

    ViewCompat.setOnApplyWindowInsetsListener(
        findViewById(R.id.toolbar),
        (v, insets) -> {
          Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.statusBars());
          v.setPadding(0, systemBars.top, 0, 0);
          return insets;
        });
  }

  @Override
  protected void onResume() {
    super.onResume();
    Api.get(
        "wallet",
        v -> {
          UserModel m = new Snap("", v).getValue(UserModel.class);
          if (m == null) return;
          bonusBalance.setText(String.format(Locale.getDefault(), "%.2f", m.getBonus()));
          depositedBalance.setText(String.format(Locale.getDefault(), "%.2f", m.getDeposit()));
          winningBalance.setText(String.format(Locale.getDefault(), "%.2f", m.getWinnings()));
          totalBalance.setText(
              String.format(
                  Locale.getDefault(), "%.2f", m.getBonus() + m.getDeposit() + m.getWinnings()));
        },
        e -> Api.error(this, e));
  }

  private void setDefaultBalance() {
    bonusBalance.setText("0");
    depositedBalance.setText("0");
    winningBalance.setText("0");
    totalBalance.setText("0");
  }
}
