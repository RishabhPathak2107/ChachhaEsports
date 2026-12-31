package com.tournaments.chachhaesports;


import android.os.Bundle;
import android.widget.ImageView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.tournaments.chachhaesports.Adapters.MissionAdapter;
import com.tournaments.chachhaesports.Models.MissionModel;
import java.util.ArrayList;

public class MissionsActivity extends AppCompatActivity {

  private RecyclerView recyclerView;
  private MissionAdapter adapter;
  private final ArrayList<MissionModel> missionList = new ArrayList<>();
  private ReadRef userRef;
  private String userId;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    setContentView(R.layout.activity_missions);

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

    recyclerView = findViewById(R.id.recyclerViewMissions);
    recyclerView.setLayoutManager(new LinearLayoutManager(this));
    adapter = new MissionAdapter(this, missionList, this::claimMissionReward);
    recyclerView.setAdapter(adapter);

    FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
    if (currentUser == null) {
      Toast.makeText(this, "User not logged in", Toast.LENGTH_SHORT).show();
      finish();
      return;
    }

    userId = currentUser.getUid();
    userRef = ReadRef.getInstance().getReference("users").child(userId);

    loadMissionsData();
  }

  private void loadMissionsData() {
    Api.get(
        "missions",
        data -> {
          com.google.gson.JsonObject map = new com.google.gson.JsonObject();
          for (com.google.gson.JsonElement item : data.getAsJsonArray()) {
            com.google.gson.JsonObject o = item.getAsJsonObject();
            map.add(o.get("id").getAsString(), o);
          }
          Snap missionsSnap = new Snap("missions", map);
          missionList.clear();

          // Define 10 Missions
          missionList.add(
              createMission(
                  "play_1st_match",
                  "First Blood",
                  "Play your 1st Tournament Match",
                  1.0,
                  1,
                  0,
                  missionsSnap));
          missionList.add(
              createMission(
                  "play_10_matches",
                  "Veteran Warrior",
                  "Play 10 Tournament Matches",
                  5.0,
                  10,
                  0,
                  missionsSnap));
          missionList.add(
              createMission(
                  "play_50_matches",
                  "Century Grinder",
                  "Play 50 Tournament Matches",
                  10.0,
                  50,
                  0,
                  missionsSnap));
          missionList.add(
              createMission(
                  "win_1st_match",
                  "Champion Mindset",
                  "Achieve Rank 1 in any match",
                  2.0,
                  1,
                  0,
                  missionsSnap));
          missionList.add(
              createMission(
                  "top_3_finish",
                  "Podium Finisher",
                  "Achieve Top 3 in 1 match",
                  1.0,
                  1,
                  0,
                  missionsSnap));
          missionList.add(
              createMission(
                  "top_10_finishes",
                  "Elite Finalist",
                  "Achieve Top 3 in 3 matches",
                  5.0,
                  3,
                  0,
                  missionsSnap));
          missionList.add(
              createMission(
                  "kills_10",
                  "Assassin",
                  "Score a total of 10 Kills across matches",
                  2.0,
                  10,
                  0,
                  missionsSnap));
          missionList.add(
              createMission(
                  "kills_50",
                  "Killing Machine",
                  "Score a total of 50 Kills across matches",
                  5.0,
                  50,
                  0,
                  missionsSnap));
          missionList.add(
              createMission(
                  "coins_500",
                  "Coin Collector",
                  "Earn 500 daily coins",
                  25.0,
                  500,
                  0,
                  missionsSnap));
          missionList.add(
              createMission(
                  "coins_2000",
                  "High Roller",
                  "Earn 2,000 daily coins",
                  100.0,
                  2000,
                  0,
                  missionsSnap));

          adapter.notifyDataSetChanged();
        },
        e -> Api.error(this, e));
  }

  private MissionModel createMission(
      String id,
      String title,
      String desc,
      double reward,
      int target,
      int currentProgress,
      Snap missionsSnap) {
    Snap row = missionsSnap.child(id);
    MissionModel model = new MissionModel();
    model.setMissionId(id);
    model.setTitle(row.child("title").getValue(String.class));
    model.setDescription(desc);
    model.setRewardAmount(row.child("reward").getValue(Double.class));
    model.setTargetCount(row.child("target").getValue(Integer.class));
    model.setCurrentProgress(row.child("progress").getValue(Integer.class));
    model.setClaimed(Boolean.TRUE.equals(row.child("claimed").getValue(Boolean.class)));
    return model;
  }

  private void claimMissionReward(MissionModel mission) {
    if (mission.isClaimed() || !mission.isCompleted()) return;
    Api.post(
        "missions/claim",
        Api.json("missionId", mission.getMissionId()),
        v -> {
          Api.error(this, "Reward credited");
          loadMissionsData();
        },
        e -> Api.error(this, e));
  }
}
