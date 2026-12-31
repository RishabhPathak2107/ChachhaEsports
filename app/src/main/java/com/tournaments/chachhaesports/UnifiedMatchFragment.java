package com.tournaments.chachhaesports;


import android.os.Bundle;
import android.os.Handler;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.tournaments.chachhaesports.Adapters.myAdapter;
import com.tournaments.chachhaesports.Models.Match_model;
import java.util.*;

public class UnifiedMatchFragment extends Fragment {

  RecyclerView recyclerView;
  myAdapter mAdapter;
  ArrayList<Match_model> list;
  Set<String> joinedMatchIds = new HashSet<>();
  String category = "Battle Royale";
  View skeletonLayout;
  TextView emptyView;

  private final Handler handler = new Handler();
  private int lastCheckedMinute = -1;

  public UnifiedMatchFragment() {}

  @Override
  public View onCreateView(
      LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
    View view = inflater.inflate(R.layout.fragment_br_match, container, false);

    if (getArguments() != null) {
      category = getArguments().getString("category", "Battle Royale");
    }

    recyclerView = view.findViewById(R.id.recycleView);
    recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
    skeletonLayout = view.findViewById(R.id.skeletonLayout);
    emptyView = view.findViewById(R.id.emptyView);
    list = new ArrayList<>();

    mAdapter = null;
    return view;
  }

  private int loadId;

  private void fetchMatches() {
    int id = ++loadId;
    Api.get(
        "matches",
        data -> {
          if (id != loadId || !isAdded() || getView() == null) return;
          list.clear();
          joinedMatchIds.clear();
          for (com.google.gson.JsonElement raw : data.getAsJsonArray()) {
            com.google.gson.JsonObject m = raw.getAsJsonObject();
            if (!m.get("state").getAsString().equals("upcoming")) continue;
            boolean found = false;
            for (com.google.gson.JsonElement c : m.getAsJsonArray("categories"))
              if (category.equals(c.getAsString())) found = true;
            if (!found) continue;
            String mid = m.get("matchId").getAsString();
            Match_model model = Match_model.fromSnapshot(new Snap(mid, m));
            model.setcUser(String.valueOf(m.getAsJsonArray("taken").size()));
            if (m.has("joined") && m.get("joined").getAsBoolean()) joinedMatchIds.add(mid);
            list.add(model);
          }
          updateAdapter();
        },
        e -> {
          if (isAdded() && getView() != null) {
            skeletonLayout.setVisibility(View.GONE);
            Api.error(requireContext(), e);
          }
        });
  }

  private void updateAdapter() {
    if (getActivity() == null) return;

    skeletonLayout.setVisibility(View.GONE);
    recyclerView.setVisibility(View.VISIBLE);
    if (list.isEmpty()) {
      if (skeletonLayout != null) skeletonLayout.setVisibility(View.GONE);
      if (emptyView != null) emptyView.setVisibility(View.VISIBLE);
      if (recyclerView != null) recyclerView.setVisibility(View.GONE);
    } else {
      if (emptyView != null) emptyView.setVisibility(View.GONE);
    }

    if (mAdapter == null) {
      mAdapter = new myAdapter(list, getContext(), joinedMatchIds, category);
      mAdapter.setImageLoadedListener(
          () -> {
            if (skeletonLayout != null) skeletonLayout.setVisibility(View.GONE);
            if (recyclerView != null) recyclerView.setVisibility(View.VISIBLE);
          });
      recyclerView.setAdapter(mAdapter);
    } else {
      mAdapter.notifyDataSetChanged();
      if (!list.isEmpty()
          && skeletonLayout != null
          && skeletonLayout.getVisibility() == View.GONE) {
        if (recyclerView != null) recyclerView.setVisibility(View.VISIBLE);
      }
    }
  }

  @Override
  public void onResume() {
    super.onResume();
    if (getView() != null) fetchMatches();
  }

  @Override
  public void onDestroyView() {
    super.onDestroyView();
    if (handler != null) {
      handler.removeCallbacksAndMessages(null);
    }
  }
}
