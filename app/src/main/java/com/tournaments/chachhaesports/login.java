package com.tournaments.chachhaesports;

import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.gms.auth.api.signin.*;
import com.google.android.gms.common.api.ApiException;
import com.google.firebase.auth.*;
import com.onesignal.OSDeviceState;
import com.onesignal.OneSignal;
import java.util.*;

public class login extends AppCompatActivity {

  TextView btnLogin, btnSignUp, tvForgotPassword;
  EditText email, password;
  FirebaseAuth auth;
  Dialog dialog;
  ReadRef db;
  ImageView btnGoogle;

  private static final int RC_SIGN_IN = 9001;
  private GoogleSignInClient mGoogleSignInClient;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    androidx.core.splashscreen.SplashScreen.installSplashScreen(this);
    super.onCreate(savedInstanceState);

    EdgeToEdge.enable(this);
    setContentView(R.layout.activity_login);
    getSupportActionBar().hide();

    // 🔄 Force App Update Check

    btnLogin = findViewById(R.id.btnLogin);
    btnSignUp = findViewById(R.id.btnSignup);
    email = findViewById(R.id.email);
    password = findViewById(R.id.password);
    btnGoogle = findViewById(R.id.btnGoogle);

    tvForgotPassword = findViewById(R.id.tvForgotPassword);
    tvForgotPassword.setOnClickListener(
        new View.OnClickListener() {
          @Override
          public void onClick(View v) {
            startActivity(new Intent(getApplicationContext(), ForgotPassActivity.class));
          }
        });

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

    auth = FirebaseAuth.getInstance();
    db = ReadRef.getInstance().getReference();

    dialog = new Dialog(this);
    dialog.setContentView(R.layout.custom_progress_layout);
    dialog.setCancelable(false);
    dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));

    btnSignUp.setOnClickListener(
        v -> startActivity(new Intent(getApplicationContext(), signup.class)));
    if (auth.getCurrentUser() != null) {
      dialog.show();
      Api.get(
          "me",
          v -> {
            dialog.dismiss();
            startActivity(new Intent(this, MainActivity.class));
            finish();
          },
          msg -> {
            dialog.dismiss();
            if (msg.startsWith("403")) offerProfile();
            else Api.error(this, msg);
          });
    }

    // Google Sign-In Config
    GoogleSignInOptions gso =
        new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id)) // Add to strings.xml
            .requestEmail()
            .build();

    mGoogleSignInClient = GoogleSignIn.getClient(this, gso);

    btnGoogle.setOnClickListener(
        v -> {
          GoogleSignInAccount account = GoogleSignIn.getLastSignedInAccount(this);
          if (account != null) {
            // Already signed in
            firebaseAuthWithGoogle(account);
          } else {
            // Start Google sign-in
            Intent signInIntent = mGoogleSignInClient.getSignInIntent();
            startActivityForResult(signInIntent, RC_SIGN_IN);
          }
        });

    btnLogin.setOnClickListener(
        v -> {
          String input = email.getText().toString().trim();
          String pass = password.getText().toString().trim();

          if (TextUtils.isEmpty(input)) {
            Toast.makeText(this, "Enter email", Toast.LENGTH_SHORT).show();
            return;
          }
          if (TextUtils.isEmpty(pass)) {
            Toast.makeText(this, "Enter Password", Toast.LENGTH_SHORT).show();
            return;
          }

          dialog.show();

          if (input.contains("@")) {
            loginWithEmail(input, pass);
          } else {
            dialog.dismiss();
            email.setError("Use your email address");
          }
        });
  }

  private void offerProfile() {
    new android.app.AlertDialog.Builder(this)
        .setTitle("Profile unavailable")
        .setMessage(
            "New account? Complete your profile. If you already registered, contact support to"
                + " check account access.")
        .setPositiveButton(
            "Complete profile", (d, w) -> startActivity(new Intent(this, signup.class)))
        .setNegativeButton(
            "Sign out",
            (d, w) -> {
              auth.signOut();
              Api.invalidate();
            })
        .setCancelable(false)
        .show();
  }

  private void loginWithEmail(String matchedEmail, String password) {
    auth.signInWithEmailAndPassword(matchedEmail, password)
        .addOnCompleteListener(
            task -> {
              if (task.isSuccessful()) {
                FirebaseUser user = auth.getCurrentUser();
                if (user != null) {
                  fetchUserDataAndProceed();
                }
              } else {
                dialog.dismiss();
                Toast.makeText(this, "Login failed", Toast.LENGTH_LONG).show();
              }
            });
  }

  private void firebaseAuthWithGoogle(GoogleSignInAccount acct) {
    dialog.show();
    AuthCredential credential = GoogleAuthProvider.getCredential(acct.getIdToken(), null);
    auth.signInWithCredential(credential)
        .addOnCompleteListener(
            this,
            task -> {
              if (task.isSuccessful()) {
                fetchUserDataAndProceed();
              } else {
                dialog.dismiss();
                Toast.makeText(login.this, "Firebase Auth Failed", Toast.LENGTH_SHORT).show();
              }
            });
  }

  private void fetchUserDataAndProceed() {
    if (auth.getCurrentUser() == null) {
      dialog.dismiss();
      return;
    }
    String uid = auth.getCurrentUser().getUid();
    waitForOneSignalIdAndProceed(uid, 0);
  }

  private void waitForOneSignalIdAndProceed(String uid, int retryCount) {
    String currentDeviceId =
        android.provider.Settings.Secure.getString(
            getContentResolver(), android.provider.Settings.Secure.ANDROID_ID);

    final String finalDeviceId = currentDeviceId;

    if (TextUtils.isEmpty(finalDeviceId)) {
      dialog.dismiss();
      Api.error(this, "Missing device ID");
      return;
    }
    OSDeviceState state = OneSignal.getDeviceState();
    com.google.gson.JsonObject body = Api.json("Id", finalDeviceId);
    if (state != null && !TextUtils.isEmpty(state.getUserId()))
      body.addProperty("onesignalId", state.getUserId());
    Api.post(
        "device",
        body,
        ok -> {
          dialog.dismiss();
          startActivity(new Intent(this, MainActivity.class));
          finish();
        },
        msg -> {
          dialog.dismiss();
          if (msg.startsWith("403")) {
            offerProfile();
          } else {
            auth.signOut();
            Api.error(this, msg);
          }
        });
  }

  @Override
  protected void onActivityResult(int request, int result, Intent data) {
    super.onActivityResult(request, result, data);
    if (request == RC_SIGN_IN && result == RESULT_OK)
      try {
        firebaseAuthWithGoogle(
            GoogleSignIn.getSignedInAccountFromIntent(data).getResult(ApiException.class));
      } catch (ApiException e) {
        Api.error(this, "Google sign-in failed");
      }
  }
}
