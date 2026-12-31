package com.tournaments.chachhaesports;


import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.*;
import com.tournaments.chachhaesports.Adapters.UserSearchAdapter;
import com.tournaments.chachhaesports.Models.UserModel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class UserSearchActivity extends AppCompatActivity {

  private EditText etSearchUser;
  private RecyclerView recyclerView;
  private UserSearchAdapter adapter;
  private ImageView ivFilterToggle, ivSearchTrigger;
  private LinearLayout filterPanelLayout, layoutSearchBar;
  private TextView tvFindMatesTitle;
  private View viewBlurOverlay;

  // Game Mode Chips
  private TextView chipGameBr, chipGameCs, chipGameLw;
  // Stat Sorting Chips
  private TextView chipKills, chipWins, chipKd, chipMvp;

  private final ArrayList<UserModel> userList = new ArrayList<>();
  private final ArrayList<String> uidList = new ArrayList<>();
  private final ArrayList<UserModel> allUsersList = new ArrayList<>();
  private final ArrayList<String> allUidList = new ArrayList<>();
  private final ArrayList<String> chattedUidList = new ArrayList<>();
  private final ArrayList<String> unreadUidList = new ArrayList<>();
  private final Map<String, Long> chatTimestampMap = new HashMap<>();
  private final Map<String, String> lastMessageMap = new HashMap<>();
  private final Map<String, Snap> userSnapshotsMap = new HashMap<>();

  private String currentGameMode = ""; // "", "br", "cs", "lw"
  private String currentSort = ""; // "", "kills", "wins", "kd", "mvp"

  private ValueEventListener chatsListener, usersListener;
  private DatabaseReference privateChatsRef, usersRef;

  private static class UserPair {
    UserModel user;
    String uid;
    Snap snap;

    UserPair(UserModel user, String uid, Snap snap) {
      this.user = user;
      this.uid = uid;
      this.snap = snap;
    }
  }

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    setContentView(R.layout.activity_user_search);

    if (getSupportActionBar() != null) {
      getSupportActionBar().hide();
    }

    Toolbar toolbar = findViewById(R.id.toolbar);
    int resourceId = getResources().getIdentifier("status_bar_height", "dimen", "android");
    int statusBarHeight = (resourceId > 0) ? getResources().getDimensionPixelSize(resourceId) : 0;
    toolbar.setPadding(0, statusBarHeight, 0, 0);
    toolbar.setClipToPadding(false);

    ImageView backBtn = findViewById(R.id.back_button);
    backBtn.setOnClickListener(v -> finish());

    tvFindMatesTitle = findViewById(R.id.tvFindMatesTitle);
    ivSearchTrigger = findViewById(R.id.ivSearchTrigger);
    layoutSearchBar = findViewById(R.id.layoutSearchBar);
    viewBlurOverlay = findViewById(R.id.viewBlurOverlay);
    etSearchUser = findViewById(R.id.etSearchUser);
    ivFilterToggle = findViewById(R.id.ivFilterToggle);
    filterPanelLayout = findViewById(R.id.filterPanelLayout);

    ivSearchTrigger.setOnClickListener(v -> activateSearch());

    viewBlurOverlay.setOnClickListener(
        v -> {
          if (etSearchUser.getText().toString().trim().isEmpty()) {
            deactivateSearch();
          } else {
            viewBlurOverlay.setVisibility(View.GONE);
          }
        });

    ivFilterToggle.setOnClickListener(
        v -> {
          if (filterPanelLayout.getVisibility() == View.VISIBLE) {
            filterPanelLayout.setVisibility(View.GONE);
          } else {
            filterPanelLayout.setVisibility(View.VISIBLE);
          }
        });

    recyclerView = findViewById(R.id.recyclerViewSearchUsers);
    recyclerView.setLayoutManager(new LinearLayoutManager(this));

    LinearLayout layoutPromoBanner = findViewById(R.id.layoutPromoBanner);
    View btnListProfile = findViewById(R.id.btnListProfile);

    String currentAuthUid =
        FirebaseAuth.getInstance().getCurrentUser() != null
            ? FirebaseAuth.getInstance().getCurrentUser().getUid()
            : "";

    if (!currentAuthUid.isEmpty()) {
      Api.get(
          "me",
          v ->
              layoutPromoBanner.setVisibility(
                  Boolean.TRUE.equals(new Snap("", v).child("isListed").getValue(Boolean.class))
                      ? View.GONE
                      : View.VISIBLE),
          e -> Api.error(this, e));
    }

    btnListProfile.setOnClickListener(
        v -> {
          if (currentAuthUid.isEmpty()) return;

          android.app.Dialog confirmDialog = new android.app.Dialog(UserSearchActivity.this);
          confirmDialog.setContentView(R.layout.dialog_locked_feature);
          confirmDialog.setCancelable(false);
          if (confirmDialog.getWindow() != null) {
            confirmDialog
                .getWindow()
                .setBackgroundDrawable(
                    new android.graphics.drawable.ColorDrawable(
                        android.graphics.Color.TRANSPARENT));
          }

          TextView title = confirmDialog.findViewById(R.id.dialogTitle);
          TextView message = confirmDialog.findViewById(R.id.dialogMessage);
          android.widget.Button btnCancel = confirmDialog.findViewById(R.id.btnDialogCancel);
          android.widget.Button btnAction = confirmDialog.findViewById(R.id.btnDialogAction);

          title.setText("⚡ Confirm Purchase");
          message.setText(
              "Are you sure you want to spend ₹10 from your wallet to list your profile in Find"
                  + " Your Mates and unlock unlimited private chat?");
          btnAction.setText("Confirm & Pay (₹10)");

          btnCancel.setOnClickListener(v2 -> confirmDialog.dismiss());
          btnAction.setOnClickListener(
              v2 -> {
                confirmDialog.dismiss();
                processListingPayment(currentAuthUid, layoutPromoBanner);
              });

          confirmDialog.show();
        });

    // Bind Game Mode Chips
    chipGameBr = findViewById(R.id.chipGameBr);
    chipGameCs = findViewById(R.id.chipGameCs);
    chipGameLw = findViewById(R.id.chipGameLw);

    chipGameBr.setOnClickListener(v -> setGameMode("br"));
    chipGameCs.setOnClickListener(v -> setGameMode("cs"));
    chipGameLw.setOnClickListener(v -> setGameMode("lw"));

    // Bind Stat Sorting Chips
    chipKills = findViewById(R.id.chipKills);
    chipWins = findViewById(R.id.chipWins);
    chipKd = findViewById(R.id.chipKd);
    chipMvp = findViewById(R.id.chipMvp);

    // Initially disable stat chips until a game mode is selected
    setStatChipsEnabled(false);

    chipKills.setOnClickListener(v -> handleStatClick("kills"));
    chipWins.setOnClickListener(v -> handleStatClick("wins"));
    chipKd.setOnClickListener(v -> handleStatClick("kd"));
    chipMvp.setOnClickListener(v -> handleStatClick("mvp"));

    adapter =
        new UserSearchAdapter(
            this,
            userList,
            uidList,
            (uid, user) -> {
              Intent intent = new Intent(UserSearchActivity.this, GamerCardActivity.class);
              intent.putExtra("userId", uid);
              startActivity(intent);
            });
    recyclerView.setAdapter(adapter);

    fetchAllUsersAndChats();

    etSearchUser.addTextChangedListener(
        new TextWatcher() {
          @Override
          public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

          @Override
          public void onTextChanged(CharSequence s, int start, int before, int count) {
            if (s.length() > 0 && viewBlurOverlay != null) {
              viewBlurOverlay.setVisibility(View.GONE);
            }
            filterAndSortUsers(s.toString().trim());
          }

          @Override
          public void afterTextChanged(Editable s) {}
        });
  }

  private void activateSearch() {
    if (tvFindMatesTitle != null) tvFindMatesTitle.setVisibility(View.GONE);
    if (ivSearchTrigger != null) ivSearchTrigger.setVisibility(View.GONE);
    if (layoutSearchBar != null) {
      layoutSearchBar.setVisibility(View.VISIBLE);
      layoutSearchBar.setAlpha(0f);
      layoutSearchBar.animate().alpha(1f).setDuration(200).start();
    }
    if (ivFilterToggle != null) ivFilterToggle.setVisibility(View.VISIBLE);
    if (viewBlurOverlay != null) viewBlurOverlay.setVisibility(View.VISIBLE);
    if (etSearchUser != null) {
      etSearchUser.requestFocus();
      android.view.inputmethod.InputMethodManager imm =
          (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
      if (imm != null) {
        imm.showSoftInput(etSearchUser, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
      }
    }
  }

  private void deactivateSearch() {
    if (etSearchUser != null) etSearchUser.setText("");
    if (layoutSearchBar != null) layoutSearchBar.setVisibility(View.GONE);
    if (ivFilterToggle != null) ivFilterToggle.setVisibility(View.GONE);
    if (filterPanelLayout != null) filterPanelLayout.setVisibility(View.GONE);
    if (viewBlurOverlay != null) viewBlurOverlay.setVisibility(View.GONE);
    if (tvFindMatesTitle != null) tvFindMatesTitle.setVisibility(View.VISIBLE);
    if (ivSearchTrigger != null) ivSearchTrigger.setVisibility(View.VISIBLE);

    if (etSearchUser != null) {
      android.view.inputmethod.InputMethodManager imm =
          (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
      if (imm != null) {
        imm.hideSoftInputFromWindow(etSearchUser.getWindowToken(), 0);
      }
    }
  }

  private void setStatChipsEnabled(boolean enabled) {
    float alpha = enabled ? 1.0f : 0.4f;
    chipKills.setAlpha(alpha);
    chipWins.setAlpha(alpha);
    chipKd.setAlpha(alpha);
    chipMvp.setAlpha(alpha);
  }

  private void handleStatClick(String mode) {
    if (currentGameMode.isEmpty()) {
      Toast.makeText(this, "Please select a Game Mode (BR, CS, or LW) first!", Toast.LENGTH_SHORT)
          .show();
      return;
    }
    setSortMode(mode);
  }

  private void setGameMode(String mode) {
    if (currentGameMode.equalsIgnoreCase(mode)) {
      // Deselect game mode
      currentGameMode = "";
      currentSort = "";
      resetAllChipsUI();
      setStatChipsEnabled(false);
      filterAndSortUsers(etSearchUser.getText().toString().trim());
      return;
    }

    currentGameMode = mode;
    setStatChipsEnabled(true);

    chipGameBr.setBackgroundResource(R.drawable.rounded_bg_dark_gray);
    chipGameBr.setTextColor(Color.parseColor("#A0AEC0"));

    chipGameCs.setBackgroundResource(R.drawable.rounded_bg_dark_gray);
    chipGameCs.setTextColor(Color.parseColor("#A0AEC0"));

    chipGameLw.setBackgroundResource(R.drawable.rounded_bg_dark_gray);
    chipGameLw.setTextColor(Color.parseColor("#A0AEC0"));

    TextView active;
    if ("br".equalsIgnoreCase(mode)) active = chipGameBr;
    else if ("cs".equalsIgnoreCase(mode)) active = chipGameCs;
    else active = chipGameLw;

    active.setBackgroundResource(R.drawable.bg_tab_selected);
    active.setTextColor(Color.WHITE);

    filterAndSortUsers(etSearchUser.getText().toString().trim());
  }

  private void setSortMode(String mode) {
    if (currentSort.equalsIgnoreCase(mode)) {
      // Deselect sort mode
      currentSort = "";
      resetStatChipsUI();
      filterAndSortUsers(etSearchUser.getText().toString().trim());
      return;
    }

    currentSort = mode;
    resetStatChipsUI();

    TextView active = null;
    if ("kills".equalsIgnoreCase(mode)) active = chipKills;
    else if ("wins".equalsIgnoreCase(mode)) active = chipWins;
    else if ("kd".equalsIgnoreCase(mode)) active = chipKd;
    else if ("mvp".equalsIgnoreCase(mode)) active = chipMvp;

    if (active != null) {
      active.setBackgroundResource(R.drawable.bg_tab_selected);
      active.setTextColor(Color.WHITE);
    }

    filterAndSortUsers(etSearchUser.getText().toString().trim());
  }

  private void resetAllChipsUI() {
    chipGameBr.setBackgroundResource(R.drawable.rounded_bg_dark_gray);
    chipGameBr.setTextColor(Color.parseColor("#A0AEC0"));

    chipGameCs.setBackgroundResource(R.drawable.rounded_bg_dark_gray);
    chipGameCs.setTextColor(Color.parseColor("#A0AEC0"));

    chipGameLw.setBackgroundResource(R.drawable.rounded_bg_dark_gray);
    chipGameLw.setTextColor(Color.parseColor("#A0AEC0"));

    resetStatChipsUI();
  }

  private void resetStatChipsUI() {
    chipKills.setBackgroundResource(R.drawable.rounded_bg_dark_gray);
    chipKills.setTextColor(Color.parseColor("#A0AEC0"));

    chipWins.setBackgroundResource(R.drawable.rounded_bg_dark_gray);
    chipWins.setTextColor(Color.parseColor("#A0AEC0"));

    chipKd.setBackgroundResource(R.drawable.rounded_bg_dark_gray);
    chipKd.setTextColor(Color.parseColor("#A0AEC0"));

    chipMvp.setBackgroundResource(R.drawable.rounded_bg_dark_gray);
    chipMvp.setTextColor(Color.parseColor("#A0AEC0"));
  }

  private void fetchAllUsersAndChats() {
    String currentAuthUid =
        FirebaseAuth.getInstance().getCurrentUser() != null
            ? FirebaseAuth.getInstance().getCurrentUser().getUid()
            : "";

    privateChatsRef = FirebaseDatabase.getInstance().getReference("PrivateChats");
    Api.get(
        "me",
        v -> {
          if (v.getAsJsonObject().has("isListed")
              && v.getAsJsonObject().get("isListed").getAsBoolean())
            findViewById(R.id.btnListProfile).setVisibility(View.GONE);
        },
        e -> Api.error(this, e));
    Api.get(
        "mates",
        v -> {
          for (com.google.gson.JsonElement row : v.getAsJsonArray()) {
            String id = row.getAsJsonObject().get("userId").getAsString();
            Snap s = new Snap(id, row);
            UserModel m = s.getValue(UserModel.class);
            if (m != null) {
              allUsersList.add(m);
              allUidList.add(id);
              userSnapshotsMap.put(id, s);
            }
          }
          filterAndSortUsers(etSearchUser.getText().toString().trim());
        },
        e -> Api.error(this, e));

    chatsListener =
        new ValueEventListener() {
          @Override
          public void onDataChange(@NonNull DataSnapshot chatSnapshot) {
            chattedUidList.clear();
            chatTimestampMap.clear();
            unreadUidList.clear();
            for (DataSnapshot snap : chatSnapshot.getChildren()) {
              String chatId = snap.getKey();
              if (chatId != null && chatId.contains("_")) {
                String[] parts = chatId.split("_");
                if (parts.length == 2) {
                  String otherUid = null;
                  if (parts[0].equals(currentAuthUid)) {
                    otherUid = parts[1];
                  } else if (parts[1].equals(currentAuthUid)) {
                    otherUid = parts[0];
                  }

                  if (otherUid != null && !otherUid.isEmpty()) {
                    long msgCount = snap.child("messages").getChildrenCount();
                    if (msgCount > 0) {
                      if (!chattedUidList.contains(otherUid)) {
                        chattedUidList.add(otherUid);
                      }
                      Long ts = snap.child("lastTimestamp").getValue(Long.class);
                      if (ts == null) ts = msgCount;
                      chatTimestampMap.put(otherUid, ts);

                      String lastSender = snap.child("lastSenderUid").getValue(String.class);
                      Boolean isSeen = snap.child("isSeen").getValue(Boolean.class);
                      if (lastSender != null
                          && !lastSender.equals(currentAuthUid)
                          && (isSeen == null || !isSeen)) {
                        if (!unreadUidList.contains(otherUid)) {
                          unreadUidList.add(otherUid);
                        }
                      }

                      String lastMsg = snap.child("lastMessage").getValue(String.class);
                      if (lastMsg == null && snap.hasChild("messages")) {
                        for (DataSnapshot msgSnap : snap.child("messages").getChildren()) {
                          String mText = msgSnap.child("message").getValue(String.class);
                          if (mText != null) lastMsg = mText;
                        }
                      }
                      if (lastMsg != null && !lastMsg.isEmpty()) {
                        lastMessageMap.put(otherUid, lastMsg);
                      }
                    }
                  }
                }
              }
            }

            filterAndSortUsers(etSearchUser.getText().toString().trim());
          }

          @Override
          public void onCancelled(@NonNull DatabaseError error) {}
        };

    privateChatsRef.addValueEventListener(chatsListener);
  }

  private void filterAndSortUsers(String query) {
    ArrayList<UserPair> tempPairs = new ArrayList<>();
    String currentAuthUid =
        FirebaseAuth.getInstance().getCurrentUser() != null
            ? FirebaseAuth.getInstance().getCurrentUser().getUid()
            : "";

    ArrayList<UserPair> recentPairs = new ArrayList<>();
    ArrayList<UserPair> otherPairs = new ArrayList<>();

    for (int i = 0; i < allUsersList.size(); i++) {
      UserModel user = allUsersList.get(i);
      String uid = allUidList.get(i);
      Snap snap = userSnapshotsMap.get(uid);

      if (uid.equals(currentAuthUid)) continue;

      String username = user.getUsername() != null ? user.getUsername().toLowerCase() : "";
      String fname = user.getFname() != null ? user.getFname().toLowerCase() : "";
      String lname = user.getLname() != null ? user.getLname().toLowerCase() : "";

      boolean matches =
          query.isEmpty()
              || username.contains(query.toLowerCase())
              || fname.contains(query.toLowerCase())
              || lname.contains(query.toLowerCase());

      if (matches) {
        UserPair pair = new UserPair(user, uid, snap);
        if (chattedUidList.contains(uid)) {
          recentPairs.add(pair);
        } else {
          otherPairs.add(pair);
        }
      }
    }

    // Sort recent pairs by last message timestamp descending
    Collections.sort(
        recentPairs,
        (a, b) -> {
          Long tsA = chatTimestampMap.get(a.uid) != null ? chatTimestampMap.get(a.uid) : 0L;
          Long tsB = chatTimestampMap.get(b.uid) != null ? chatTimestampMap.get(b.uid) : 0L;
          return Long.compare(tsB, tsA);
        });

    tempPairs.addAll(recentPairs);
    tempPairs.addAll(otherPairs);

    // Apply Game-Mode & Stat Sorting
    if (!currentSort.isEmpty()) {
      Collections.sort(
          tempPairs,
          (a, b) -> {
            long killsA = getStatValue(a, "kills");
            long killsB = getStatValue(b, "kills");
            long winsA = getStatValue(a, "matches_won");
            long winsB = getStatValue(b, "matches_won");
            long matchesA = getStatValue(a, "matches_played");
            long matchesB = getStatValue(b, "matches_played");
            long mvpA = getStatValue(a, "mvp_count");
            long mvpB = getStatValue(b, "mvp_count");

            if ("kills".equalsIgnoreCase(currentSort)) {
              return Long.compare(killsB, killsA);
            } else if ("wins".equalsIgnoreCase(currentSort)) {
              return Long.compare(winsB, winsA);
            } else if ("kd".equalsIgnoreCase(currentSort)) {
              double kdA = matchesA > 0 ? (double) killsA / matchesA : 0.0;
              double kdB = matchesB > 0 ? (double) killsB / matchesB : 0.0;
              return Double.compare(kdB, kdA);
            } else if ("mvp".equalsIgnoreCase(currentSort)) {
              return Long.compare(mvpB, mvpA);
            }
            return 0;
          });
    }

    userList.clear();
    uidList.clear();
    for (UserPair pair : tempPairs) {
      userList.add(pair.user);
      uidList.add(pair.uid);
    }
    adapter.setLastMessageMap(lastMessageMap);
    adapter.setUnreadUidList(unreadUidList);
  }

  private long getStatValue(UserPair pair, String statName) {
    if (pair == null) return 0;
    if (!currentGameMode.isEmpty() && pair.snap != null) {
      Snap modeSnap = pair.snap.child("game_stats").child(currentGameMode);
      if (modeSnap.exists() && modeSnap.hasChild(statName)) {
        Long val = modeSnap.child(statName).getValue(Long.class);
        if (val != null) return val;
      }
    }
    // Fallback to UserModel root fields
    if ("kills".equals(statName)) return pair.user.getKills();
    if ("matches_won".equals(statName)) return pair.user.getMatches_won();
    if ("matches_played".equals(statName)) return pair.user.getMatches_played();
    if ("mvp_count".equals(statName)) return pair.user.getMvp_count();
    return 0;
  }

  @Override
  protected void onDestroy() {
    super.onDestroy();
    if (privateChatsRef != null && chatsListener != null) {
      privateChatsRef.removeEventListener(chatsListener);
    }
    if (usersRef != null && usersListener != null) {
      usersRef.removeEventListener(usersListener);
    }
  }

  private void processListingPayment(String currentAuthUid, LinearLayout layoutPromoBanner) {
    Api.post(
        "mates/list",
        Api.json(),
        v -> triggerVibrationAndCongrats(this, () -> layoutPromoBanner.setVisibility(View.GONE)),
        e -> Api.error(this, e));
  }

  private double parseBalance(DataSnapshot snap, String key) {
    DataSnapshot child = snap.child(key);
    if (child.exists() && child.getValue() != null) {
      try {
        if (child.getValue(Double.class) != null) {
          return child.getValue(Double.class);
        } else if (child.getValue(Long.class) != null) {
          return child.getValue(Long.class).doubleValue();
        } else if (child.getValue(Integer.class) != null) {
          return child.getValue(Integer.class).doubleValue();
        }
      } catch (Exception ignored) {
        try {
          return Double.parseDouble(String.valueOf(child.getValue()));
        } catch (Exception ignored2) {
        }
      }
    }
    return 0.0;
  }

  public static void triggerVibrationAndCongrats(
      android.content.Context context, Runnable onDismiss) {
    android.os.Vibrator v =
        (android.os.Vibrator) context.getSystemService(android.content.Context.VIBRATOR_SERVICE);
    if (v != null) {
      if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
        v.vibrate(
            android.os.VibrationEffect.createOneShot(
                350, android.os.VibrationEffect.DEFAULT_AMPLITUDE));
      } else {
        v.vibrate(350);
      }
    }

    android.app.Dialog dialog = new android.app.Dialog(context);
    dialog.setContentView(R.layout.dialog_congratulations);
    dialog.setCancelable(false);
    if (dialog.getWindow() != null) {
      dialog
          .getWindow()
          .setBackgroundDrawable(
              new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
    }

    android.widget.Button btnOk = dialog.findViewById(R.id.btnCongratsOk);
    btnOk.setOnClickListener(
        v2 -> {
          dialog.dismiss();
          if (onDismiss != null) onDismiss.run();
        });
    dialog.show();
  }
}
