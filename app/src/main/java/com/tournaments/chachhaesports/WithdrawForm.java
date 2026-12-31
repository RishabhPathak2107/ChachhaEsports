package com.tournaments.chachhaesports;


import android.app.AlertDialog;
import android.content.Context;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;

public class WithdrawForm extends AppCompatActivity {

  TextView withdrawAmount, coinValue;
  EditText inputField;
  Button submitBtn;

  FirebaseAuth auth;
  ReadRef userRef, withdrawRef;

  Context mContext;

  int amount;
  String currentUsername = "";
  int currentWinnings = 0;
  String type = "UPI";

  boolean isDisabled = false; // 🔥 disabled flag

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    setContentView(R.layout.activity_withdraw_form);
    getSupportActionBar().hide();

    mContext = this;

    withdrawAmount = findViewById(R.id.withdrawAmount);
    coinValue = findViewById(R.id.coinValue);
    inputField = findViewById(R.id.inputField);
    submitBtn = findViewById(R.id.submitBtn);

    amount = getIntent().getIntExtra("amount", 0);
    type = getIntent().getStringExtra("type");

    withdrawAmount.setText("Amount: " + amount);
    coinValue.setText("Coins: " + amount);

    if (type != null && type.equalsIgnoreCase("UPI")) {
      inputField.setHint("Enter your UPI ID");
    } else {
      inputField.setHint("Enter your Gmail ID");
    }

    auth = FirebaseAuth.getInstance();
    userRef = ReadRef.getInstance().getReference("users").child(auth.getUid());

    Api.get(
        "withdrawals",
        v -> {
          if (!v.isJsonNull()) {
            submitBtn.setEnabled(false);
            Api.error(this, "Withdrawal already pending");
          }
        },
        e -> Api.error(this, e));
    userRef.addListenerForSingleValueEvent(
        new ReadRef.Listener() {
          @Override
          public void onDataChange(@NonNull Snap snapshot) {

            if (!snapshot.exists()) return;

            // 🚫 Disabled check
            Boolean disabled = snapshot.child("disabled").getValue(Boolean.class);
            if (disabled != null && disabled) {
              isDisabled = true;
              showSuspendedDialog();
              return;
            }

            currentUsername = snapshot.child("username").getValue(String.class);

            if (snapshot.child("winnings").getValue() != null) {
              currentWinnings = snapshot.child("winnings").getValue(Integer.class);
            }
          }

          @Override
          public void onCancelled(@NonNull Exception error) {
            Toast.makeText(WithdrawForm.this, "Error: " + error.getMessage(), Toast.LENGTH_SHORT)
                .show();
          }
        });

    submitBtn.setOnClickListener(
        v -> {
          if (isDisabled) {
            showSuspendedDialog();
          } else {
            submitWithdraw();
          }
        });
  }

  private void submitWithdraw() {
    String input = inputField.getText().toString().trim();

    if (input.isEmpty()) {
      Toast.makeText(
              this,
              "Please enter your " + (type.equalsIgnoreCase("UPI") ? "UPI ID" : "Gmail ID"),
              Toast.LENGTH_SHORT)
          .show();
      return;
    }

    // 👉 Validate UPI or Gmail
    if (type.equalsIgnoreCase("UPI")) {
      if (!input.contains("@") || input.startsWith("@") || input.endsWith("@")) {
        Toast.makeText(this, "Enter a valid UPI ID", Toast.LENGTH_SHORT).show();
        return;
      }
    } else {
      if (!input.endsWith("@gmail.com") || input.length() <= 10) {
        Toast.makeText(this, "Enter a valid Gmail ID", Toast.LENGTH_SHORT).show();
        return;
      }
    }

    submitBtn.setEnabled(false);
    Api.post(
        "withdrawals",
        Api.json("method", type, "amount", amount, "target", input),
        v -> {
          Api.error(this, "Withdrawal requested");
          finish();
        },
        e -> {
          submitBtn.setEnabled(true);
          Api.error(this, e);
        });
  }

  // 🚨 NON-CANCELABLE SUSPENDED POPUP
  private void showSuspendedDialog() {
    AlertDialog.Builder builder = new AlertDialog.Builder(this);
    builder.setTitle("Account Suspended");
    builder.setMessage("Your ID has been suspended.\nWithdraw is disabled.");

    builder.setCancelable(false);

    builder.setPositiveButton(
        "OK",
        (dialog, which) -> {
          FirebaseAuth.getInstance().signOut();
          finishAffinity();
        });

    AlertDialog dialog = builder.create();
    dialog.setCanceledOnTouchOutside(false);
    dialog.show();
  }
}
