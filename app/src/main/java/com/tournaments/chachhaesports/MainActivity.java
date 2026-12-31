package com.tournaments.chachhaesports;


import android.Manifest;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;
import androidx.navigation.ui.AppBarConfiguration;
import androidx.navigation.ui.NavigationUI;
import com.google.firebase.auth.FirebaseAuth;
import com.onesignal.OneSignal;
import com.tournaments.chachhaesports.Models.UserModel;
import com.tournaments.chachhaesports.databinding.ActivityMainBinding;
import com.tournaments.chachhaesports.utils.AppUpdateHelper;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

  private static final int REQUEST_NOTIFICATION_PERMISSION = 1001;
  private static final String TAG = "MainActivity";

  private ActivityMainBinding binding;
  TextView totalBalance;
  FirebaseAuth auth;
  ImageView img;
  double total;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);

    // 🔄 Force App Update Check
    AppUpdateHelper.checkAppUpdate(this);

    binding = ActivityMainBinding.inflate(getLayoutInflater());
    setContentView(binding.getRoot());
    getSupportActionBar().hide();

    auth = FirebaseAuth.getInstance();

    askNotificationPermission();
    handleIncomingDeepLink(getIntent());

    img = findViewById(R.id.notification_img);
    img.setOnClickListener(
        v -> {
          Intent intent = new Intent(MainActivity.this, UserSearchActivity.class);
          startActivity(intent);
        });

    View fabAiAgent = findViewById(R.id.fabAiAgent);
    if (fabAiAgent != null) {
      fabAiAgent.setOnClickListener(
          v -> {
            Intent intent = new Intent(MainActivity.this, AiAgentActivity.class);
            startActivity(intent);
          });
    }

    AppBarConfiguration appBarConfiguration =
        new AppBarConfiguration.Builder(
                R.id.navigation_home, R.id.navigation_dashboard, R.id.navigation_notifications)
            .build();

    NavController navController = Navigation.findNavController(this, R.id.layoutHolder);
    NavigationUI.setupActionBarWithNavController(this, navController, appBarConfiguration);
    NavigationUI.setupWithNavController(binding.navView, navController);

    View toolbar = findViewById(R.id.toolbar);
    if (toolbar != null) {
      toolbar.setPadding(
          toolbar.getPaddingLeft(),
          getStatusBarHeight(),
          toolbar.getPaddingRight(),
          toolbar.getPaddingBottom());
    }

    getWindow().setNavigationBarColor(Color.BLACK);

    totalBalance = findViewById(R.id.totalBalance);

    totalBalance.setOnClickListener(
        v -> {
          Intent intent = new Intent(MainActivity.this, wallet.class);
          startActivity(intent);
        });

    OneSignal.setNotificationOpenedHandler(
        result -> {
          String goToUrl = result.getNotification().getAdditionalData().optString("goTo", "");

          if (!goToUrl.isEmpty()) {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(goToUrl));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
          }
        });
  }

  private boolean isSessionDialogShowing = false;

  @Override
  protected void onResume() {
    super.onResume();
    if (auth == null || auth.getCurrentUser() == null) {
      finish();
      return;
    }
    Api.get(
        "me",
        v -> {
          if (isFinishing() || isDestroyed()) return;
          Snap s = new Snap("", v);
          String remote = s.child("Id").getValue(String.class);
          String local =
              android.provider.Settings.Secure.getString(
                  getContentResolver(), android.provider.Settings.Secure.ANDROID_ID);
          if (!TextUtils.isEmpty(remote) && !remote.equals(local)) {
            showLoggedOutFromOtherDeviceDialog();
            return;
          }
          UserModel m = s.getValue(UserModel.class);
          if (m != null)
            totalBalance.setText(
                String.format(
                    Locale.getDefault(), "%.2f", m.getDeposit() + m.getBonus() + m.getWinnings()));
        },
        error -> {
          if (error.startsWith("403")) showSuspendedDialog();
          else Api.error(this, error);
        });
  }

  // 🚨 NON-CANCELABLE MULTIPLE DEVICE LOGOUT POPUP (CUSTOM UI)
  private void showLoggedOutFromOtherDeviceDialog() {
    if (isSessionDialogShowing || isFinishing()) return;
    isSessionDialogShowing = true;

    Dialog dialog = new Dialog(this);
    dialog.setContentView(R.layout.dialog_session_logout);
    dialog.setCancelable(false);
    if (dialog.getWindow() != null) {
      dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
    }

    View btnOk = dialog.findViewById(R.id.btnDialogOk);
    if (btnOk != null) {
      btnOk.setOnClickListener(
          v -> {
            FirebaseAuth.getInstance().signOut();
            Intent intent = new Intent(MainActivity.this, login.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
          });
    }

    dialog.show();
  }

  // 🚨 NON-CANCELABLE SUSPENDED POPUP
  private void showSuspendedDialog() {
    AlertDialog.Builder builder = new AlertDialog.Builder(this);
    builder.setTitle("Account Suspended");
    builder.setMessage("Your ID has been suspended.\nPlease contact support.");

    builder.setCancelable(false); // ❌ Cancel nahi hoga

    builder.setPositiveButton(
        "OK",
        (dialog, which) -> {
          FirebaseAuth.getInstance().signOut();
          finishAffinity(); // 🔥 App band
        });

    AlertDialog dialog = builder.create();
    dialog.setCanceledOnTouchOutside(false); // ❌ Outside touch se bhi nahi
    dialog.show();
  }

  private void askNotificationPermission() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
          != PackageManager.PERMISSION_GRANTED) {

        ActivityCompat.requestPermissions(
            this,
            new String[] {Manifest.permission.POST_NOTIFICATIONS},
            REQUEST_NOTIFICATION_PERMISSION);
      }
    }
  }

  @Override
  public void onRequestPermissionsResult(
      int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
    super.onRequestPermissionsResult(requestCode, permissions, grantResults);

    if (requestCode == REQUEST_NOTIFICATION_PERMISSION) {
      if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
        Log.d(TAG, "Notification permission granted.");
      } else {
        Log.d(TAG, "Notification permission denied.");
      }
    }
  }

  private int getStatusBarHeight() {
    int result = 0;
    int resourceId = getResources().getIdentifier("status_bar_height", "dimen", "android");

    if (resourceId > 0) {
      result = getResources().getDimensionPixelSize(resourceId);
    }
    return result;
  }

  @Override
  public void onBackPressed() {
    super.onBackPressed();
    finishAffinity();
  }

  private void handleIncomingDeepLink(Intent intent) {
    if (intent != null && Intent.ACTION_VIEW.equals(intent.getAction())) {
      Uri uri = intent.getData();
      if (uri != null) {
        String path = uri.getPath();
        if (path != null) {
          if (path.contains("wallet")) {
            startActivity(new Intent(this, wallet.class));
          } else if (path.contains("battleroyale")) {
            startActivity(new Intent(this, battle_royale.class));
          } else if (path.contains("referearn")) {
            startActivity(new Intent(this, refer_earn.class));
          } else if (path.contains("missions")) {
            startActivity(new Intent(this, MissionsActivity.class));
          } else if (path.contains("leaderboard")) {
            startActivity(new Intent(this, leaderboard.class));
          } else if (path.contains("gamercard")) {
            startActivity(new Intent(this, GamerCardActivity.class));
          } else if (path.contains("chat")) {
            startActivity(new Intent(this, chatMessage.class));
          } else if (path.contains("profile")) {
            startActivity(new Intent(this, profile.class));
          } else if (path.contains("transactions")) {
            startActivity(new Intent(this, transactionsActivity.class));
          } else if (path.contains("contact")) {
            startActivity(new Intent(this, contactus.class));
          }
        }
      }
    }
  }
}
