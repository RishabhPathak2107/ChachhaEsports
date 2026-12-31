package com.tournaments.chachhaesports.ui.notifications;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.tournaments.chachhaesports.R;
import com.tournaments.chachhaesports.ReadRef;
import com.tournaments.chachhaesports.Snap;
import com.tournaments.chachhaesports.chatMessage;
import com.tournaments.chachhaesports.contactus;
import com.tournaments.chachhaesports.databinding.FragmentNotificationsBinding;
import com.tournaments.chachhaesports.leaderboard;
import com.tournaments.chachhaesports.login;
import com.tournaments.chachhaesports.notification;
import com.tournaments.chachhaesports.profile;
import com.tournaments.chachhaesports.wallet;

public class NotificationsFragment extends Fragment {

  private FragmentNotificationsBinding binding;
  FirebaseUser auth;

  public View onCreateView(
      @NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {

    binding = FragmentNotificationsBinding.inflate(inflater, container, false);
    View root = binding.getRoot();

    binding.myWallet.setOnClickListener(
        view -> {
          Intent intent = new Intent(getActivity(), wallet.class);
          startActivity(intent);
        });
    binding.myprofile.setOnClickListener(
        view -> {
          Intent intent = new Intent(getActivity(), profile.class);
          startActivity(intent);
        });
    binding.btnViewGamerCard.setOnClickListener(
        view -> {
          Intent intent =
              new Intent(getActivity(), com.tournaments.chachhaesports.GamerCardActivity.class);
          startActivity(intent);
        });
    binding.leaderboard.setOnClickListener(
        view -> {
          Intent intent = new Intent(getActivity(), leaderboard.class);
          startActivity(intent);
        });
    binding.contactus.setOnClickListener(
        view -> {
          Intent intent = new Intent(getActivity(), contactus.class);
          startActivity(intent);
        });
    binding.notifications.setOnClickListener(
        view -> {
          Intent intent = new Intent(getActivity(), notification.class);
          startActivity(intent);
        });
    binding.chats.setOnClickListener(
        view -> {
          Intent intent = new Intent(getActivity(), chatMessage.class);
          startActivity(intent);
        });
    binding.logout.setOnClickListener(
        view -> {
          showLogoutDialog();
        });

    // Set notification status initially
    updateNotificationStatus();

    updateNotificationStatus();

    // Optional: take user to app notification settings when tapped
    binding.notificationOnOff.setOnClickListener(
        v -> {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Intent intent =
                new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(
                        android.provider.Settings.EXTRA_APP_PACKAGE,
                        requireContext().getPackageName());
            startActivity(intent);
          }
        });

    auth = FirebaseAuth.getInstance().getCurrentUser();
    if (auth != null) {
      ReadRef.getInstance()
          .getReference()
          .child("users")
          .child(auth.getUid())
          .addValueEventListener(
              new ReadRef.Listener() {
                @Override
                public void onDataChange(@NonNull Snap snapshot) {
                  if (!isAdded() || binding == null) return;

                  String name1 = snapshot.child("fname").getValue(String.class);
                  String name2 = snapshot.child("lname").getValue(String.class);

                  if (name1 != null && name2 != null) {
                    binding.name.setText(name1 + " " + name2);
                  }

                  // Matches Played
                  Long matchesPlayed = stat(snapshot, "matches_played");
                  binding.matchesPlayed.setText(
                      matchesPlayed != null ? String.valueOf(matchesPlayed) : "0");

                  // Total Kills
                  Long totalKills = stat(snapshot, "kills");
                  binding.totalKills.setText(totalKills != null ? String.valueOf(totalKills) : "0");

                  // Total Coins
                  Long totalDeaths = snapshot.child("total_coins").getValue(Long.class);
                  binding.totalCoins.setText(
                      totalDeaths != null ? String.valueOf(totalDeaths) : "0");

                  String profileUrl = snapshot.child("profileImg").getValue(String.class);
                  if (profileUrl == null || profileUrl.isEmpty()) {
                    profileUrl = snapshot.child("profile").getValue(String.class);
                  }
                  if (profileUrl != null && !profileUrl.isEmpty()) {
                    Glide.with(requireContext())
                        .load(profileUrl)
                        .placeholder(R.drawable.user)
                        .error(R.drawable.user)
                        .into(binding.profileImg);
                  }
                }

                @Override
                public void onCancelled(@NonNull Exception error) {
                  // Error handling
                }
              });
    }

    return root;
  }

  @Override
  public void onResume() {
    super.onResume();
    updateNotificationStatus();
  }

  private void updateNotificationStatus() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      boolean isGranted =
          requireContext().checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
              == PackageManager.PERMISSION_GRANTED;
      binding.notificationOnOff.setChecked(isGranted);
    } else {
      // For Android 12 and below, assume permission is granted
      binding.notificationOnOff.setChecked(true);
    }
  }

  private void showLogoutDialog() {
    android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(getActivity());
    View dialogView = LayoutInflater.from(getActivity()).inflate(R.layout.dialog_logout, null);
    builder.setView(dialogView);

    android.app.AlertDialog alertDialog = builder.create();
    alertDialog.setCancelable(false);

    // Buttons
    dialogView.findViewById(R.id.cancel_btn).setOnClickListener(v -> alertDialog.dismiss());
    dialogView
        .findViewById(R.id.logout_btn)
        .setOnClickListener(
            v -> {
              FirebaseAuth.getInstance().signOut();
              Intent intent = new Intent(getActivity(), login.class);
              intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
              startActivity(intent);
              alertDialog.dismiss();
            });

    alertDialog.show();
  }

  @Override
  public void onDestroyView() {
    super.onDestroyView();
    binding = null;
  }

  private long stat(Snap snapshot, String field) {
    long total = 0;
    for (Snap mode : snapshot.child("game_stats").getChildren()) {
      Long value = mode.child(field).getValue(Long.class);
      if (value != null) total += value;
    }
    return total;
  }
}
