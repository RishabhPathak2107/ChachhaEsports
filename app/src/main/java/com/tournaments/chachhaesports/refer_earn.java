package com.tournaments.chachhaesports;


import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class refer_earn extends AppCompatActivity {
  TextView uname;
  Button referBtn;
  ImageView back_btn;
  String username = "", link;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    EdgeToEdge.enable(this);
    setContentView(R.layout.activity_refer_earn);
    back_btn = findViewById(R.id.back_button);
    back_btn.setOnClickListener(v -> finish());
    ReadRef linkRef = ReadRef.getInstance().getReference("AppDetails").child("AllLinks");
    linkRef
        .child("AppLink")
        .addValueEventListener(
            new ReadRef.Listener() {
              @Override
              public void onDataChange(Snap dataSnapshot) {
                if (dataSnapshot.exists()) {
                  String linkValue = dataSnapshot.getValue(String.class);
                  link = linkValue;
                }
              }

              @Override
              public void onCancelled(Exception databaseError) {
                // Handle error
              }
            });

    uname = findViewById(R.id.uname);
    referBtn = findViewById(R.id.referBtn);

    if (getSupportActionBar() != null) {
      getSupportActionBar().hide();
    }

    View rootView = findViewById(R.id.main);
    View toolbar = findViewById(R.id.toolbar);

    // Safe insets handling
    ViewCompat.setOnApplyWindowInsetsListener(
        rootView,
        (v, insets) -> {
          Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
          v.setPadding(systemBars.left, 0, systemBars.right, systemBars.bottom);
          if (toolbar != null) {
            toolbar.setPadding(
                toolbar.getPaddingLeft(),
                systemBars.top,
                toolbar.getPaddingRight(),
                toolbar.getPaddingBottom());
          }
          getWindow().setNavigationBarColor(Color.BLACK);
          return WindowInsetsCompat.CONSUMED;
        });

    // 🔁 Firebase: get username
    FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
    if (currentUser != null) {
      String uid = currentUser.getUid();
      ReadRef userRef = ReadRef.getInstance().getReference().child("users").child(uid);

      userRef
          .child("username")
          .addValueEventListener(
              new ReadRef.Listener() {
                @Override
                public void onDataChange(Snap snapshot) {
                  if (snapshot.exists()) {
                    username = snapshot.getValue(String.class);
                    uname.setText(username); // Set username to TextView
                  }
                }

                @Override
                public void onCancelled(Exception error) {
                  // handle error
                }
              });
    }

    // 🔗 Share Refer Code
    referBtn.setOnClickListener(
        v -> {
          String shareText =
              "Addicted to Games? Want to make some cash out of it ?? Try out Chachha Esports,"
                  + " esport platform. Join daily matches & Get Rewared on Each Kill you score. Get"
                  + " Huge Prize on Winnings. Just Download Chachha Esports Android App & Register"
                  + " using the Promocode given Below to Get 5 bonus coins as newbie signup\n\n"
                  + "Use my referral code: "
                  + username
                  + " to get 5 bonus!\n\n"
                  + "Download now: "
                  + link;

          Intent intent = new Intent(Intent.ACTION_SEND);
          intent.setType("text/plain");
          intent.putExtra(Intent.EXTRA_SUBJECT, "Chachha Esports");
          intent.putExtra(Intent.EXTRA_TEXT, shareText);

          startActivity(Intent.createChooser(intent, "Share via"));
        });
  }
}
