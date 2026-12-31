package com.tournaments.chachhaesports;


import android.graphics.Bitmap;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.qrcode.QRCodeWriter;
import com.journeyapps.barcodescanner.BarcodeEncoder;

public class Payment extends AppCompatActivity {

  private ImageView qrImage, backBtn;
  private TextView amountText;
  private EditText utrInput;
  private Button submitBtn;

  private String amount = "0";
  private String upiId = "", name = "", note = "";

  ReadRef dbRef;
  FirebaseAuth auth;
  String uid = "";

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    setContentView(R.layout.activity_payment);

    qrImage = findViewById(R.id.qrImage);
    backBtn = findViewById(R.id.back_button);
    amountText = findViewById(R.id.amountText);
    utrInput = findViewById(R.id.utrInput);
    submitBtn = findViewById(R.id.submitBtn);

    Toolbar toolbar = findViewById(R.id.toolbar);
    int statusBarHeight = 0;
    int resourceId = getResources().getIdentifier("status_bar_height", "dimen", "android");
    if (resourceId > 0) {
      statusBarHeight = getResources().getDimensionPixelSize(resourceId);
    }
    if (toolbar != null) {
      toolbar.setPadding(0, statusBarHeight, 0, 0);
      toolbar.setClipToPadding(false);
    }

    backBtn.setOnClickListener(v -> finish());
    getSupportActionBar().hide();

    auth = FirebaseAuth.getInstance();
    if (auth.getCurrentUser() != null) {
      uid = auth.getCurrentUser().getUid();
    }

    dbRef = ReadRef.getInstance().getReference();

    // Get data from intent
    amount = getIntent().getStringExtra("amount");
    if (amount == null) amount = "0";
    amountText.setText(" " + amount);

    // Fetch App Details for UPI
    fetchAppDetails();

    submitBtn.setOnClickListener(
        v -> {
          String utr = utrInput.getText().toString().trim();
          if (utr.isEmpty()) {
            utrInput.setError("Please enter UTR / Transaction ID");
            return;
          }

          if (utr.length() < 12) {
            utrInput.setError("Enter valid 12-digit UTR");
            return;
          }

          verifyAndProcessPayment(utr);
        });
  }

  private void fetchAppDetails() {
    dbRef
        .child("AppDetails")
        .addListenerForSingleValueEvent(
            new ReadRef.Listener() {
              @Override
              public void onDataChange(@NonNull Snap snapshot) {
                if (snapshot.exists()) {
                  if (snapshot.child("owner").child("upiId").exists()) {
                    upiId = snapshot.child("owner").child("upiId").getValue(String.class);
                  }
                  if (snapshot.child("owner").child("name").exists()) {
                    name = snapshot.child("owner").child("name").getValue(String.class);
                  }
                  if (snapshot.child("AddMoney").child(amount).exists()) {
                    note = "Add Money " + amount;
                  } else {
                    note = "Add Money";
                  }

                  if (upiId != null
                      && !upiId.trim().isEmpty()
                      && snapshot.child("AddMoney").child(amount).exists())
                    generateQRCode(upiId, name, amount, note);
                  else Api.error(Payment.this, "Payment option unavailable");
                }
              }

              @Override
              public void onCancelled(@NonNull Exception error) {
                Toast.makeText(Payment.this, "Failed to load payment details", Toast.LENGTH_SHORT)
                    .show();
              }
            });
  }

  private void generateQRCode(String upi, String name, String amt, String note) {
    String upiUri =
        "upi://pay?pa="
            + upi
            + "&pn="
            + UriEncode(name)
            + "&am="
            + amt
            + "&cu=INR&tn="
            + UriEncode(note);

    QRCodeWriter writer = new QRCodeWriter();
    try {
      com.google.zxing.common.BitMatrix bitMatrix =
          writer.encode(upiUri, BarcodeFormat.QR_CODE, 512, 512);
      BarcodeEncoder encoder = new BarcodeEncoder();
      Bitmap bitmap = encoder.createBitmap(bitMatrix);
      qrImage.setImageBitmap(bitmap);
    } catch (WriterException e) {
      e.printStackTrace();
      Toast.makeText(this, "Error generating QR Code", Toast.LENGTH_SHORT).show();
    }
  }

  private String UriEncode(String s) {
    if (s == null) return "";
    try {
      return java.net.URLEncoder.encode(s, "UTF-8");
    } catch (Exception e) {
      return s;
    }
  }

  private void verifyAndProcessPayment(String utr) {
    submitBtn.setEnabled(false);
    Api.post(
        "deposits/claim",
        Api.json("utr", utr),
        v -> {
          Api.error(this, "Payment credited");
          finish();
        },
        e -> {
          submitBtn.setEnabled(true);
          Api.error(this, e);
        });
  }
}
