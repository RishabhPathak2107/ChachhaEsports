package com.tournaments.chachhaesports.Adapters;


import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.tournaments.chachhaesports.Models.Match_model;
import com.tournaments.chachhaesports.R;
import com.tournaments.chachhaesports.details;
import com.tournaments.chachhaesports.utils.TimeUtils;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

public class myAdapter extends RecyclerView.Adapter<myAdapter.holder> {

  ArrayList<Match_model> mlist;
  Context mContext;
  Set<String> joinedMatchIds = new HashSet<>();

  String matchCategory;

  public interface OnImageLoadedListener {
    void onImageLoaded();
  }

  private OnImageLoadedListener imageLoadedListener;

  public void setImageLoadedListener(OnImageLoadedListener listener) {
    this.imageLoadedListener = listener;
  }

  public myAdapter(
      ArrayList<Match_model> list, Context context, Set<String> joinedMatchIds, String category) {
    this.mContext = context;
    this.mlist = list != null ? list : new ArrayList<>();
    if (joinedMatchIds != null) {
      this.joinedMatchIds = joinedMatchIds;
    }
    this.matchCategory = category;
  }

  @NonNull
  @Override
  public holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
    View view = LayoutInflater.from(mContext).inflate(R.layout.ff_match_deisgn, parent, false);
    return new holder(view);
  }

  @Override
  public void onBindViewHolder(@NonNull holder holder, int position) {
    Match_model model = mlist.get(position);

    // Text set
    holder.type.setText(model.getType());
    holder.map.setText(model.getMap());
    holder.title.setText(model.getTitle());
    holder.date.setText(model.getDate());
    holder.prizepool.setText(model.getPrizepool());
    holder.perkill.setText(model.getPerkill());
    holder.entryfee.setText(TimeUtils.formatEntryFee(model.getEntryfee()));

    // ✅ Live Remaining Time Countdown
    holder.bindTime(model.getDate());

    // ✅ IMAGE LOAD FROM URL (GLIDE)
    String imageUrl = model.getImage();
    holder.matchImage.setAlpha(0f);

    if (imageUrl != null && !imageUrl.trim().isEmpty()) {
      Glide.with(mContext)
          .load(imageUrl)
          .listener(
              new RequestListener<Drawable>() {
                @Override
                public boolean onLoadFailed(
                    @Nullable GlideException e,
                    Object model,
                    @NonNull Target<Drawable> target,
                    boolean isFirstResource) {
                  holder.matchImage.setAlpha(1f);
                  if (imageLoadedListener != null) imageLoadedListener.onImageLoaded();
                  return false;
                }

                @Override
                public boolean onResourceReady(
                    @NonNull Drawable resource,
                    Object model,
                    @NonNull Target<Drawable> target,
                    @NonNull DataSource dataSource,
                    boolean isFirstResource) {
                  holder.matchImage.animate().alpha(1f).setDuration(300).start();
                  if (imageLoadedListener != null) imageLoadedListener.onImageLoaded();
                  return false;
                }
              })
          .error(R.drawable.logo)
          .into(holder.matchImage);
    } else {
      holder.matchImage.setImageResource(R.drawable.logo);
      holder.matchImage.setAlpha(1f);
      if (imageLoadedListener != null) {
        imageLoadedListener.onImageLoaded();
      }
    }

    String matchId = model.getMatchid();

    long count = 0, capacity = 0;
    try {
      count = Long.parseLong(model.getcUser());
    } catch (Exception ignored) {
    }
    try {
      capacity = Long.parseLong(model.gettUser());
    } catch (Exception ignored) {
    }
    updateProgress(holder, count, capacity);
    updateJoinButton(holder, count, capacity, joinedMatchIds.contains(matchId));
    holder.joinBtn.setOnClickListener(
        v -> {
          String btnText = holder.joinBtn.getText().toString();
          if (btnText.equalsIgnoreCase("Join") || btnText.equalsIgnoreCase("Joined")) {
            Intent intent = new Intent(mContext, details.class);
            intent.putExtra("type", model.getType());
            intent.putExtra("map", model.getMap());
            intent.putExtra("title", model.getTitle());
            intent.putExtra("date", model.getDate());
            intent.putExtra("prizepool", model.getPrizepool());
            intent.putExtra("perkill", model.getPerkill());
            intent.putExtra("entryfee", TimeUtils.formatEntryFee(model.getEntryfee()));
            intent.putExtra("totalPrize", model.getTotalPrize());
            intent.putExtra("matchId", model.getMatchid());
            intent.putExtra("image_name", model.getImage()); // URL
            intent.putExtra("matchCategory", matchCategory);
            mContext.startActivity(intent);
          }
        });
  }

  private void updateJoinButton(
      holder holder, long currentUsers, long totalUsers, boolean isJoined) {
    FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

    if (user == null) {
      holder.joinBtn.setText("Login Required");
      holder.joinBtn.setEnabled(false);
      holder.joinBtn.setAlpha(0.5f);
      return;
    }

    if (isJoined) {
      holder.joinBtn.setText("Joined");
      holder.joinBtn.setEnabled(true);
      holder.joinBtn.setAlpha(1f);
    } else if (totalUsers > 0 && currentUsers >= totalUsers) {
      holder.joinBtn.setText("Full");
      holder.joinBtn.setEnabled(false);
      holder.joinBtn.setAlpha(0.5f);
    } else {
      holder.joinBtn.setText("Join");
      holder.joinBtn.setEnabled(true);
      holder.joinBtn.setAlpha(1f);
    }

    holder.joinBtn.setBackground(ContextCompat.getDrawable(mContext, R.drawable.button_border));
  }

  private void updateProgress(holder holder, long cUser, long tUser) {
    holder.cUser.setText(String.valueOf(cUser));
    holder.tUser.setText(String.valueOf(tUser));
    holder.available.setText(String.valueOf(tUser - cUser));
    holder.progressBar.setMax((int) Math.max(tUser, 1));
    holder.progressBar.setProgress((int) cUser);
  }

  @Override
  public int getItemCount() {
    return mlist.size();
  }

  @Override
  public void onViewRecycled(@NonNull holder holder) {
    super.onViewRecycled(holder);
    holder.stopCountdown();
  }

  class holder extends RecyclerView.ViewHolder {

    ProgressBar progressBar;
    TextView type,
        map,
        title,
        date,
        tvRemainingTime,
        prizepool,
        perkill,
        entryfee,
        cUser,
        tUser,
        available;
    Button joinBtn;
    ImageView matchImage;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable countdownRunnable;

    public holder(@NonNull View itemView) {
      super(itemView);
      type = itemView.findViewById(R.id.type);
      map = itemView.findViewById(R.id.map);
      title = itemView.findViewById(R.id.title);
      date = itemView.findViewById(R.id.date);
      tvRemainingTime = itemView.findViewById(R.id.tvRemainingTime);
      prizepool = itemView.findViewById(R.id.prizepool);
      perkill = itemView.findViewById(R.id.perkill);
      entryfee = itemView.findViewById(R.id.entryfee);
      joinBtn = itemView.findViewById(R.id.joinBtn);
      cUser = itemView.findViewById(R.id.cUser);
      tUser = itemView.findViewById(R.id.tUser);
      available = itemView.findViewById(R.id.available);
      progressBar = itemView.findViewById(R.id.progressBar);
      matchImage = itemView.findViewById(R.id.matchImage);
    }

    void stopCountdown() {
      if (countdownRunnable != null) {
        handler.removeCallbacks(countdownRunnable);
      }
    }

    void bindTime(String dateStr) {
      stopCountdown();
      if (tvRemainingTime == null) return;

      long matchTimeMs = TimeUtils.parseMatchTime(dateStr);
      if (matchTimeMs > 0) {
        countdownRunnable =
            new Runnable() {
              @Override
              public void run() {
                String remaining = TimeUtils.getRemainingTimeString(matchTimeMs);
                tvRemainingTime.setText(remaining);
                if (remaining.startsWith("Starts in:")) {
                  handler.postDelayed(this, 1000);
                }
              }
            };
        handler.post(countdownRunnable);
      } else {
        tvRemainingTime.setText("Time: " + (dateStr != null ? dateStr : "N/A"));
      }
    }
  }
}
