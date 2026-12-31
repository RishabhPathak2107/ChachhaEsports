package com.tournaments.chachhaesports;

import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.util.Patterns;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;

public class signup extends AppCompatActivity {

  EditText email, password, username, phone, referCodeInput, firstName, lastName;
  TextView btnSignup, btnLogin;
  FirebaseAuth auth;
  ReadRef db;
  Dialog dialog;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);

    setContentView(R.layout.activity_signup);
    getSupportActionBar().hide();

    email = findViewById(R.id.email);
    password = findViewById(R.id.password);
    username = findViewById(R.id.username);
    phone = findViewById(R.id.mobile);
    firstName = findViewById(R.id.firstName);
    lastName = findViewById(R.id.lastName);
    referCodeInput = findViewById(R.id.referCode);

    btnSignup = findViewById(R.id.btnSignUp);
    btnLogin = findViewById(R.id.btnLogin);

    auth = FirebaseAuth.getInstance();
    if (auth.getCurrentUser() != null) {
      email.setText(auth.getCurrentUser().getEmail());
      email.setEnabled(false);
      password.setVisibility(View.GONE);
      btnSignup.setText("Complete profile");
    }

    dialog = new Dialog(this);
    dialog.setContentView(R.layout.custom_progress_layout);
    dialog.setCancelable(false);
    dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));

    btnLogin.setOnClickListener(
        v -> {
          auth.signOut();
          Api.invalidate();
          Api.invalidate();

          startActivity(new Intent(getApplicationContext(), login.class));
        });

    btnSignup.setOnClickListener(v -> registerUser());

    ImageView ivShowPassword = findViewById(R.id.ivShowPassword);
    final boolean[] isPasswordVisible = {false};
    password.setTransformationMethod(PasswordTransformationMethod.getInstance());
    ivShowPassword.setImageResource(R.drawable.ic_eye);

    ivShowPassword.setOnClickListener(
        v -> {
          if (isPasswordVisible[0]) {
            password.setTransformationMethod(PasswordTransformationMethod.getInstance());
            ivShowPassword.setImageResource(R.drawable.ic_eye);
          } else {
            password.setTransformationMethod(HideReturnsTransformationMethod.getInstance());
            ivShowPassword.setImageResource(R.drawable.ic_eye_off);
          }
          password.setSelection(password.getText().length());
          isPasswordVisible[0] = !isPasswordVisible[0];
        });
  }

  private void registerUser() {
    String fname = firstName.getText().toString().trim();
    String lname = lastName.getText().toString().trim();
    String mail = email.getText().toString().trim();
    String pass = password.getText().toString().trim();
    String uname = username.getText().toString().trim().toUpperCase();
    String phoneNumber = phone.getText().toString().trim();
    String referCode = referCodeInput.getText().toString().trim().toUpperCase();

    if (TextUtils.isEmpty(fname) || fname.length() < 3) {
      firstName.setError("Enter valid first name");
      return;
    }

    if (TextUtils.isEmpty(lname) || lname.length() < 3) {
      lastName.setError("Enter valid last name");
      return;
    }

    if (TextUtils.isEmpty(mail) || !Patterns.EMAIL_ADDRESS.matcher(mail).matches()) {
      email.setError("Enter valid email");
      return;
    }

    if (auth.getCurrentUser() == null && (TextUtils.isEmpty(pass) || pass.length() < 6)) {
      password.setError("Password must be 6+ characters");
      return;
    }

    if (TextUtils.isEmpty(uname)) {
      username.setError("Enter username");
      return;
    }

    if (TextUtils.isEmpty(phoneNumber) || phoneNumber.length() != 10) {
      phone.setError("Enter valid 10-digit phone number");
      return;
    }

    dialog.show();

    Runnable register =
        () ->
            Api.post(
                "register",
                Api.json(
                    "fname",
                    fname,
                    "lname",
                    lname,
                    "phone",
                    phoneNumber,
                    "username",
                    uname,
                    "referCode",
                    referCode),
                result -> {
                  dialog.dismiss();
                  auth.signOut();
                  Api.invalidate();
                  startActivity(new Intent(this, login.class));
                  finish();
                },
                error -> {
                  dialog.dismiss();
                  Api.error(this, error);
                });
    if (auth.getCurrentUser() != null) {
      register.run();
      return;
    }
    auth.createUserWithEmailAndPassword(mail, pass)
        .addOnCompleteListener(
            this,
            t -> {
              if (t.isSuccessful()) register.run();
              else {
                dialog.dismiss();
                Api.error(this, "Signup failed. Check email or sign in.");
              }
            });
  }
}
