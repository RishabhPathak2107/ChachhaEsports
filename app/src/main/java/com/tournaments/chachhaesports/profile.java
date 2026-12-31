package com.tournaments.chachhaesports;


import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import de.hdodenhof.circleimageview.CircleImageView;
import java.util.HashMap;

public class profile extends AppCompatActivity {

  EditText fname, lname, etBio, etPrimaryRole, etInGameId;
  TextView mobile, gmail, username, tvProfilePlayerTag;
  Button saveBtn;
  Toolbar toolbar;
  ImageView back_btn;
  CircleImageView profileImage;
  FirebaseUser currentUser;
  ReadRef userRef;
  Uri imageUri;
  ActivityResultLauncher<Intent> imagePickerLauncher;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    setContentView(R.layout.activity_profile);
    back_btn = findViewById(R.id.back_button);
    back_btn.setOnClickListener(v -> finish());

    // Toolbar setup
    toolbar = findViewById(R.id.toolbar);
    if (toolbar != null) {
      int resourceId = getResources().getIdentifier("status_bar_height", "dimen", "android");
      int statusBarHeight = (resourceId > 0) ? getResources().getDimensionPixelSize(resourceId) : 0;
      toolbar.setPadding(0, statusBarHeight, 0, 0);
      toolbar.setClipToPadding(false);
    }
    getSupportActionBar().hide();

    // Firebase setup
    currentUser = FirebaseAuth.getInstance().getCurrentUser();
    if (currentUser == null) {
      Toast.makeText(this, "User not logged in", Toast.LENGTH_SHORT).show();
      finish();
      return;
    }

    userRef = ReadRef.getInstance().getReference("users").child(currentUser.getUid());

    // Views
    fname = findViewById(R.id.fname);
    lname = findViewById(R.id.lname);
    username = findViewById(R.id.username);
    mobile = findViewById(R.id.mobile);
    gmail = findViewById(R.id.gmail);
    etBio = findViewById(R.id.etBio);
    etPrimaryRole = findViewById(R.id.etPrimaryRole);
    etInGameId = findViewById(R.id.etInGameId);
    tvProfilePlayerTag = findViewById(R.id.tvProfilePlayerTag);
    saveBtn = findViewById(R.id.saveBtn);
    profileImage = findViewById(R.id.profileImage);

    imagePickerLauncher =
        registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
              if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                imageUri = result.getData().getData();
                if (imageUri != null) {
                  profileImage.setImageURI(imageUri);
                  uploadImageToImgBB(imageUri);
                }
              }
            });

    profileImage.setOnClickListener(
        v -> {
          Intent intent =
              new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
          intent.setType("image/*");
          imagePickerLauncher.launch(intent);
        });

    // Fetch and show user data
    userRef.addValueEventListener(
        new ReadRef.Listener() {
          @Override
          public void onDataChange(@NonNull Snap snapshot) {
            if (snapshot.exists()) {
              fname.setText(snapshot.child("fname").getValue(String.class));
              lname.setText(snapshot.child("lname").getValue(String.class));
              username.setText(snapshot.child("username").getValue(String.class));
              gmail.setText(snapshot.child("email").getValue(String.class));
              mobile.setText(snapshot.child("phone").getValue(String.class));

              String playerTag = snapshot.child("playerTag").getValue(String.class);
              if (playerTag == null || playerTag.isEmpty()) {
                playerTag = "GC-" + (10000 + new java.util.Random().nextInt(90000));
              }
              tvProfilePlayerTag.setText("Player Tag: " + playerTag);

              String bio = snapshot.child("bio").getValue(String.class);
              if (bio != null) etBio.setText(bio);

              String primaryRole = snapshot.child("primaryRole").getValue(String.class);
              if (primaryRole == null) {
                primaryRole = snapshot.child("primaryGame").getValue(String.class);
              }
              if (primaryRole != null) etPrimaryRole.setText(primaryRole);

              String inGameId = snapshot.child("inGameId").getValue(String.class);
              if (inGameId != null) etInGameId.setText(inGameId);

              String profileUrl = snapshot.child("profileImg").getValue(String.class);
              if (profileUrl == null || profileUrl.isEmpty()) {
                profileUrl = snapshot.child("profile").getValue(String.class);
              }
              if (profileUrl != null && !profileUrl.isEmpty()) {
                if (!isFinishing() && !isDestroyed()) {
                  Glide.with(profile.this)
                      .load(profileUrl)
                      .placeholder(R.drawable.user)
                      .error(R.drawable.user)
                      .into(profileImage);
                }
              }
            }
          }

          @Override
          public void onCancelled(@NonNull Exception error) {
            Toast.makeText(profile.this, "Failed to fetch data", Toast.LENGTH_SHORT).show();
          }
        });

    // Save updated data
    saveBtn.setOnClickListener(
        new View.OnClickListener() {
          @Override
          public void onClick(View v) {
            saveProfileData();
          }
        });
  }

  private void saveProfileData() {
    String first = fname.getText().toString().trim();
    String last = lname.getText().toString().trim();
    String user = username.getText().toString().trim();
    String bio = etBio.getText().toString().trim();
    String primaryRole = etPrimaryRole.getText().toString().trim();
    String inGameId = etInGameId.getText().toString().trim();

    if (first.isEmpty() || last.isEmpty() || user.isEmpty()) {
      Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show();
      return;
    }

    HashMap<String, Object> updatedData = new HashMap<>();
    updatedData.put("fname", first);
    updatedData.put("lname", last);
    updatedData.put("username", user);
    updatedData.put("bio", bio);
    updatedData.put("primaryRole", primaryRole);
    updatedData.put("primaryGame", primaryRole);
    updatedData.put("inGameId", inGameId);

    Api.call(
        "PATCH",
        "profile",
        new com.google.gson.Gson().toJsonTree(updatedData).getAsJsonObject(),
        v -> Api.error(this, "Profile saved"),
        e -> Api.error(this, e));
  }

  private void uploadImageToImgBB(Uri uri) {
    String uid = FirebaseAuth.getInstance().getUid();
    if (uid == null) return;
    com.google.firebase.storage.StorageReference image =
        com.google.firebase.storage.FirebaseStorage.getInstance()
            .getReference()
            .child("avatars/" + uid + "/profile");
    image
        .putFile(uri)
        .continueWithTask(
            t -> {
              if (!t.isSuccessful()) throw t.getException();
              return image.getDownloadUrl();
            })
        .addOnSuccessListener(
            this,
            url -> {
              if (uid.equals(FirebaseAuth.getInstance().getUid()))
                Api.call(
                    "PATCH",
                    "profile",
                    Api.json("profileImg", url.toString()),
                    v -> recreate(),
                    e -> Api.error(this, e));
            })
        .addOnFailureListener(
            this, e -> Api.error(this, "Image upload failed. Check Storage access."));
  }
}
