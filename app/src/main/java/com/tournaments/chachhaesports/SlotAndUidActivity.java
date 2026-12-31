package com.tournaments.chachhaesports;

import android.app.Dialog;
import android.app.ProgressDialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.firebase.auth.FirebaseAuth;
import com.tournaments.chachhaesports.Adapters.SlotAdapter;
import com.tournaments.chachhaesports.utils.FreeFireNameFetcher;
import java.util.*;

public class SlotAndUidActivity extends AppCompatActivity {

  private EditText etUid1, etUid2, etUid3, etUid4;
  private RecyclerView rvSlots;
  private Button btnCancel, btnDone;
  private ImageView backBtn;

  private String matchId, matchTitle, matchCategory, matchType;

  private FirebaseAuth mAuth;
  private ProgressDialog progressDialog;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    setContentView(R.layout.activity_slot_and_uid);

    if (getSupportActionBar() != null) {
      getSupportActionBar().hide();
    }

    Toolbar toolbar = findViewById(R.id.toolbar);
    int resourceId = getResources().getIdentifier("status_bar_height", "dimen", "android");
    int statusBarHeight = (resourceId > 0) ? getResources().getDimensionPixelSize(resourceId) : 0;
    toolbar.setPadding(0, statusBarHeight, 0, 0);
    toolbar.setClipToPadding(false);

    backBtn = findViewById(R.id.back_button);
    backBtn.setOnClickListener(v -> finish());

    mAuth = FirebaseAuth.getInstance();
    progressDialog = new ProgressDialog(this);
    progressDialog.setMessage("Booking slot & joining match...");
    progressDialog.setCancelable(false);

    // Get Intent Extras
    matchId = getIntent().getStringExtra("matchId");
    matchTitle = getIntent().getStringExtra("matchTitle");
    matchCategory = getIntent().getStringExtra("matchCategory");
    matchType = getIntent().getStringExtra("matchType");

    etUid1 = findViewById(R.id.etUid1);
    etUid2 = findViewById(R.id.etUid2);
    etUid3 = findViewById(R.id.etUid3);
    etUid4 = findViewById(R.id.etUid4);
    rvSlots = findViewById(R.id.rvSlots);
    btnCancel = findViewById(R.id.btnCancel);
    btnDone = findViewById(R.id.btnDone);

    // 🔢 Force 0-9 Numeric Keypad (Dialpad) & max length 15
    android.text.method.DigitsKeyListener keyListener =
        android.text.method.DigitsKeyListener.getInstance("0123456789");
    android.text.InputFilter lengthFilter = new android.text.InputFilter.LengthFilter(15);

    etUid1.setKeyListener(keyListener);
    etUid2.setKeyListener(keyListener);
    etUid3.setKeyListener(keyListener);
    etUid4.setKeyListener(keyListener);

    etUid1.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
    etUid2.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
    etUid3.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
    etUid4.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);

    etUid1.setFilters(new android.text.InputFilter[] {lengthFilter});
    etUid2.setFilters(new android.text.InputFilter[] {lengthFilter});
    etUid3.setFilters(new android.text.InputFilter[] {lengthFilter});
    etUid4.setFilters(new android.text.InputFilter[] {lengthFilter});

    btnCancel.setOnClickListener(v -> finish());

    String matchTypeStr = matchType != null ? matchType.toLowerCase() : "";
    int requiredUids = 1;
    if (matchTypeStr.contains("duo")) {
      requiredUids = 2;
      etUid2.setVisibility(View.VISIBLE);
    } else if (matchTypeStr.contains("squad")) {
      requiredUids = 4;
      etUid2.setVisibility(View.VISIBLE);
      etUid3.setVisibility(View.VISIBLE);
      etUid4.setVisibility(View.VISIBLE);
    }
    final int finalRequiredUids = requiredUids;

    rvSlots.setLayoutManager(new GridLayoutManager(this, 4));

    ReadRef matchRef = ReadRef.getInstance().getReference("All_Matches").child(matchId);

    ReadRef joiningsRef = ReadRef.getInstance().getReference("joinings").child(matchId);

    matchRef
        .child("tUser")
        .addListenerForSingleValueEvent(
            new ReadRef.Listener() {
              @Override
              public void onDataChange(@NonNull Snap snapshot) {
                String tUserStr = snapshot.getValue(String.class);
                int tUser = 48;
                try {
                  if (tUserStr != null) tUser = Integer.parseInt(tUserStr);
                } catch (Exception ignored) {
                }
                final int finalTUser = tUser;

                joiningsRef.addListenerForSingleValueEvent(
                    new ReadRef.Listener() {
                      @Override
                      public void onDataChange(@NonNull Snap joinSnapshot) {
                        Set<Integer> takenSlots = new HashSet<>();
                        for (Snap child : joinSnapshot.getChildren()) {
                          try {
                            if (child.getKey() != null) {
                              takenSlots.add(Integer.parseInt(child.getKey()));
                            }
                          } catch (Exception ignored) {
                            Object slotObj = child.child("slotNo").getValue();
                            if (slotObj != null) {
                              try {
                                takenSlots.add(Integer.parseInt(String.valueOf(slotObj)));
                              } catch (Exception ignored2) {
                              }
                            }
                          }
                        }

                        SlotAdapter slotAdapter =
                            new SlotAdapter(
                                SlotAndUidActivity.this, finalTUser, takenSlots, slot -> {});
                        rvSlots.setAdapter(slotAdapter);

                        btnDone.setOnClickListener(
                            v -> {
                              int selectedSlot = slotAdapter.getSelectedSlot();
                              if (selectedSlot <= 0) {
                                Toast.makeText(
                                        SlotAndUidActivity.this,
                                        "Please select an available slot number!",
                                        Toast.LENGTH_SHORT)
                                    .show();
                                return;
                              }

                              String u1 = etUid1.getText().toString().trim();
                              String u2 = etUid2.getText().toString().trim();
                              String u3 = etUid3.getText().toString().trim();
                              String u4 = etUid4.getText().toString().trim();

                              if (u1.isEmpty()) {
                                etUid1.setError("Required");
                                return;
                              }
                              if (!TextUtils.isDigitsOnly(u1) || u1.length() < 5) {
                                etUid1.setError("Enter valid UID (min 5 digits)");
                                return;
                              }

                              if (finalRequiredUids >= 2) {
                                if (u2.isEmpty()) {
                                  etUid2.setError("Required");
                                  return;
                                }
                                if (!TextUtils.isDigitsOnly(u2) || u2.length() < 5) {
                                  etUid2.setError("Enter valid UID (min 5 digits)");
                                  return;
                                }
                              }

                              if (finalRequiredUids >= 4) {
                                if (u3.isEmpty() || u4.isEmpty()) {
                                  if (u3.isEmpty()) etUid3.setError("Required");
                                  if (u4.isEmpty()) etUid4.setError("Required");
                                  return;
                                }
                                if (!TextUtils.isDigitsOnly(u3) || u3.length() < 5) {
                                  etUid3.setError("Enter valid UID (min 5 digits)");
                                  return;
                                }
                                if (!TextUtils.isDigitsOnly(u4) || u4.length() < 5) {
                                  etUid4.setError("Enter valid UID (min 5 digits)");
                                  return;
                                }
                              }

                              List<String> uidsList = new ArrayList<>();
                              uidsList.add(u1);
                              if (finalRequiredUids >= 2) uidsList.add(u2);
                              if (finalRequiredUids >= 4) {
                                uidsList.add(u3);
                                uidsList.add(u4);
                              }

                              progressDialog.setMessage("Verifying Player Nicknames...");
                              progressDialog.show();

                              verifyPlayer(uidsList, 0, new HashMap<>(), selectedSlot);
                            });
                      }

                      @Override
                      public void onCancelled(@NonNull Exception error) {
                        Api.error(SlotAndUidActivity.this, error.getMessage());
                        finish();
                      }
                    });
              }

              @Override
              public void onCancelled(@NonNull Exception error) {
                Api.error(SlotAndUidActivity.this, error.getMessage());
                finish();
              }
            });
  }

  private void verifyPlayer(
      List<String> uids, int index, Map<String, String> confirmedPlayers, int selectedSlot) {
    if (index >= uids.size()) {
      progressDialog.dismiss();
      submit(uids, selectedSlot);
      return;
    }

    String uid = uids.get(index);

    showVerificationDialog(
        uid,
        index + 1,
        null,
        new VerificationCallback() {
          @Override
          public void onConfirmed(String confirmedIgn) {
            confirmedPlayers.put(String.valueOf(index + 1), confirmedIgn);
            verifyPlayer(uids, index + 1, confirmedPlayers, selectedSlot);
          }

          @Override
          public void onCancelled() {
            progressDialog.dismiss();
          }
        });
  }

  private interface VerificationCallback {
    void onConfirmed(String confirmedIgn);

    void onCancelled();
  }

  private void showVerificationDialog(
      String uid, int playerNum, String initialIgn, VerificationCallback callback) {
    Dialog dialog = new Dialog(this);
    dialog.setContentView(R.layout.dialog_ign_verification);
    dialog.setCancelable(false);
    if (dialog.getWindow() != null) {
      dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
    }

    TextView tvUid = dialog.findViewById(R.id.tvVerifyUid);
    TextView tvIgn = dialog.findViewById(R.id.tvVerifyIgn);
    TextView tvPrompt = dialog.findViewById(R.id.tvVerifyPrompt);
    ProgressBar progressBar = dialog.findViewById(R.id.progressBarVerify);
    TextView tvError = dialog.findViewById(R.id.tvVerifyError);
    Button btnRefresh = dialog.findViewById(R.id.btnRefreshIgn);
    Button btnConfirm = dialog.findViewById(R.id.btnConfirmIgn);

    tvUid.setText("Player " + playerNum + " UID: " + uid);

    final String[] currentIgn = {initialIgn};
    final Runnable[] fetchActionHolder = new Runnable[1];

    fetchActionHolder[0] =
        () -> {
          progressBar.setVisibility(View.VISIBLE);
          tvError.setVisibility(View.GONE);
          tvIgn.setText("Detected IGN: Fetching...");
          btnConfirm.setVisibility(View.GONE);
          btnRefresh.setVisibility(View.GONE);

          // Pass bypassCache = true when refreshing (bypasses local cache AND triggers fresh API
          // fetch which updates Firebase playerUid)
          boolean bypass = (currentIgn[0] == null);

          FreeFireNameFetcher.fetchInGameName(
              this,
              uid,
              bypass,
              new FreeFireNameFetcher.FetchCallback() {
                @Override
                public void onSuccess(String fetchedUid, String inGameName) {
                  if (isFinishing()) return;
                  progressBar.setVisibility(View.GONE);
                  currentIgn[0] = inGameName;
                  tvIgn.setText("Detected IGN: " + inGameName);
                  if (tvPrompt != null) tvPrompt.setText("Is this your correct Free Fire name?");

                  btnRefresh.setText("Wrong Name? Refresh");
                  btnConfirm.setText("Yes, Continue");
                  btnConfirm.setVisibility(View.VISIBLE);
                  btnRefresh.setVisibility(View.VISIBLE);
                  btnConfirm.setEnabled(true);
                  btnRefresh.setEnabled(true);

                  btnRefresh.setOnClickListener(
                      v -> {
                        // When user clicks Refresh, bypass cache to fetch fresh from API and update
                        // Firebase playerUid
                        fetchActionHolder[0] =
                            () -> {
                              progressBar.setVisibility(View.VISIBLE);
                              tvError.setVisibility(View.GONE);
                              tvIgn.setText("Detected IGN: Fetching Fresh...");
                              btnConfirm.setVisibility(View.GONE);
                              btnRefresh.setVisibility(View.GONE);

                              FreeFireNameFetcher.fetchInGameName(
                                  SlotAndUidActivity.this,
                                  uid,
                                  true,
                                  new FreeFireNameFetcher.FetchCallback() {
                                    @Override
                                    public void onSuccess(String fUid, String fName) {
                                      if (isFinishing()) return;
                                      progressBar.setVisibility(View.GONE);
                                      currentIgn[0] = fName;
                                      tvIgn.setText("Detected IGN: " + fName);
                                      btnConfirm.setVisibility(View.VISIBLE);
                                      btnRefresh.setVisibility(View.VISIBLE);
                                      btnConfirm.setEnabled(true);
                                      btnRefresh.setEnabled(true);
                                    }

                                    @Override
                                    public void onError(String err) {
                                      if (isFinishing()) return;
                                      progressBar.setVisibility(View.GONE);
                                      tvError.setText("Refresh failed: " + err);
                                      tvError.setVisibility(View.VISIBLE);
                                      btnConfirm.setVisibility(View.VISIBLE);
                                      btnRefresh.setVisibility(View.VISIBLE);
                                      btnConfirm.setEnabled(true);
                                      btnRefresh.setEnabled(true);
                                    }
                                  });
                            };
                        fetchActionHolder[0].run();
                      });

                  btnConfirm.setOnClickListener(
                      v -> {
                        dialog.dismiss();
                        callback.onConfirmed(inGameName);
                      });
                }

                @Override
                public void onError(String errorMsg) {
                  if (isFinishing()) return;
                  progressBar.setVisibility(View.GONE);
                  tvError.setText("Player not found for UID: " + uid + ". Please check UID.");
                  tvError.setVisibility(View.VISIBLE);
                  if (tvPrompt != null) tvPrompt.setText("Verification Failed");

                  btnRefresh.setText("Retry");
                  btnConfirm.setText("Edit UID");
                  btnConfirm.setVisibility(View.VISIBLE);
                  btnRefresh.setVisibility(View.VISIBLE);
                  btnConfirm.setEnabled(true);
                  btnRefresh.setEnabled(true);

                  btnRefresh.setOnClickListener(v -> fetchActionHolder[0].run());
                  btnConfirm.setOnClickListener(
                      v -> {
                        dialog.dismiss();
                        callback.onCancelled();
                      });
                }
              });
        };

    if (initialIgn != null && !initialIgn.isEmpty()) {
      progressBar.setVisibility(View.GONE);
      tvIgn.setText("Detected IGN: " + initialIgn);
      if (tvPrompt != null) tvPrompt.setText("Is this your correct Free Fire name?");
      btnRefresh.setText("Wrong Name? Refresh");
      btnConfirm.setText("Yes, Continue");
      btnConfirm.setVisibility(View.VISIBLE);
      btnRefresh.setVisibility(View.VISIBLE);
      btnConfirm.setEnabled(true);
      btnRefresh.setEnabled(true);

      btnRefresh.setOnClickListener(
          v -> {
            fetchActionHolder[0] =
                () -> {
                  progressBar.setVisibility(View.VISIBLE);
                  tvError.setVisibility(View.GONE);
                  tvIgn.setText("Detected IGN: Fetching Fresh...");
                  btnConfirm.setVisibility(View.GONE);
                  btnRefresh.setVisibility(View.GONE);

                  FreeFireNameFetcher.fetchInGameName(
                      SlotAndUidActivity.this,
                      uid,
                      true,
                      new FreeFireNameFetcher.FetchCallback() {
                        @Override
                        public void onSuccess(String fUid, String fName) {
                          if (isFinishing()) return;
                          progressBar.setVisibility(View.GONE);
                          currentIgn[0] = fName;
                          tvIgn.setText("Detected IGN: " + fName);
                          btnConfirm.setVisibility(View.VISIBLE);
                          btnRefresh.setVisibility(View.VISIBLE);
                          btnConfirm.setEnabled(true);
                          btnRefresh.setEnabled(true);
                        }

                        @Override
                        public void onError(String err) {
                          if (isFinishing()) return;
                          progressBar.setVisibility(View.GONE);
                          tvError.setText("Refresh failed: " + err);
                          tvError.setVisibility(View.VISIBLE);
                          btnConfirm.setVisibility(View.VISIBLE);
                          btnRefresh.setVisibility(View.VISIBLE);
                          btnConfirm.setEnabled(true);
                          btnRefresh.setEnabled(true);
                        }
                      });
                };
            fetchActionHolder[0].run();
          });

      btnConfirm.setOnClickListener(
          v -> {
            dialog.dismiss();
            callback.onConfirmed(initialIgn);
          });
    } else {
      fetchActionHolder[0].run();
    }

    dialog.show();
  }

  private void submit(List<String> ids, int slot) {
    btnDone.setEnabled(false);
    com.google.gson.JsonObject body =
        Api.json("matchId", matchId, "slotNo", slot, "playerUids", ids);
    String code = getIntent().getStringExtra("joinCode");
    if (code != null) body.addProperty("joinCode", code);
    Api.post(
        "matches/join",
        body,
        v -> {
          Api.error(this, "Match joined");
          setResult(RESULT_OK);
          finish();
        },
        e -> {
          btnDone.setEnabled(true);
          Api.error(this, e);
          if (e.startsWith("403")) finish();
          else if (e.contains("Slot unavailable")) recreate();
        });
  }
}
