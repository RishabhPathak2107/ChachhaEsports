package com.tournaments.chachhaesports;

import android.net.Uri;
import com.google.firebase.auth.FirebaseAuth;
import com.google.gson.*;
import java.util.*;
import java.util.function.Consumer;

/** One-shot projections for the original Android adapters. No RTDB access. */
public final class ReadRef {
  public interface Listener {
    void onDataChange(Snap value);

    void onCancelled(Exception e);
  }

  public static ReadRef getInstance() {
    return new ReadRef("");
  }

  public ReadRef getReference() {
    return this;
  }

  public ReadRef getReference(String path) {
    return new ReadRef(path);
  }

  private final String path;

  private ReadRef(String path) {
    this.path = path;
  }

  public ReadRef child(String k) {
    return new ReadRef(path.isEmpty() ? k : path + "/" + k);
  }

  private final Set<Listener> cancelled = new HashSet<>();

  public void removeEventListener(Listener l) {
    cancelled.add(l);
  }

  public Listener addValueEventListener(Listener l) {
    addListenerForSingleValueEvent(l);
    return l;
  }

  public void addListenerForSingleValueEvent(Listener l) {
    String[] p = path.split("/");
    Consumer<String> fail =
        s -> {
          if (!cancelled.contains(l)) l.onCancelled(new Exception(s));
        };
    Consumer<JsonElement> done =
        v -> {
          if (cancelled.contains(l)) return;
          Snap s = new Snap("", v);
          for (String k : p) s = s.child(k);
          l.onDataChange(s);
        };
    String id = p.length > 1 ? p[1] : "";
    String uid = FirebaseAuth.getInstance().getUid();
    switch (p[0]) {
      case "AppDetails":
      case "Updates":
      case "SliderImages":
        Api.get(
            "config",
            v -> {
              JsonObject cfg = v.getAsJsonObject();
              done.accept(
                  Api.json(
                      "AppDetails",
                      cfg,
                      "Updates",
                      cfg.get("updates"),
                      "SliderImages",
                      cfg.get("sliders")));
            },
            fail);
        break;
      case "users":
        Api.get(
            id.equals(uid) ? "me" : "card?uid=" + Uri.encode(id),
            v -> done.accept(Api.json("users", Api.json(id, v))),
            fail);
        break;
      case "transactions":
        Api.get(
            "transactions",
            v -> {
              JsonObject rows = new JsonObject();
              int n = 0;
              for (JsonElement el : v.getAsJsonArray()) {
                JsonObject row = el.getAsJsonObject();
                if (!row.has("txnId")) row.add("txnId", row.get("id"));
                rows.add(
                    row.has("timestamp") ? row.get("timestamp").getAsString() : String.valueOf(n++),
                    row);
              }
              done.accept(Api.json("transactions", Api.json(id, rows)));
            },
            fail);
        break;
      case "board":
        Api.get(
            "leaderboard?period=" + Uri.encode(id),
            v -> {
              JsonObject rows = new JsonObject();
              for (JsonElement el : v.getAsJsonArray()) {
                JsonObject row = el.getAsJsonObject().deepCopy();
                row.add(id.equals("lifetime") ? "total_coins" : id + "_coins", row.get("score"));
                rows.add(row.get("userId").getAsString(), row);
              }
              done.accept(Api.json("board", Api.json(id, rows)));
            },
            fail);
        break;
      case "detail":
        Api.get(
            "match?matchId=" + Uri.encode(id),
            v -> {
              JsonObject m = v.getAsJsonObject().deepCopy();
              if (m.has("result")) {
                JsonObject r = new JsonObject();
                int i = 1;
                for (JsonElement row : m.getAsJsonArray("result")) r.add("" + i++, row);
                m.add("result", r);
              }
              done.accept(Api.json("detail", Api.json(id, m)));
            },
            fail);
        break;
      case "All_Matches":
      case "joinings":
      case "Matches":
      case "Results":
        String filter =
            p[0].equals("Results") && !id.isEmpty()
                ? "?state=completed&category=" + Uri.encode(id)
                : "";
        Api.get(
            "matches" + filter,
            v -> {
              JsonObject matches = new JsonObject(),
                  open = new JsonObject(),
                  results = new JsonObject(),
                  slots = new JsonObject();
              for (JsonElement el : v.getAsJsonArray()) {
                JsonObject m = el.getAsJsonObject();
                String mid = m.get("matchId").getAsString();
                JsonObject copy = m.deepCopy();
                copy.addProperty("cUser", m.getAsJsonArray("taken").size());
                matches.add(mid, copy);
                JsonObject occupied = new JsonObject();
                for (JsonElement slot : m.getAsJsonArray("taken"))
                  if (!slot.isJsonNull())
                    occupied.add(slot.getAsString(), Api.json("slotNo", slot));
                slots.add(mid, occupied);
                String state = m.get("state").getAsString();
                if (state.equals("completed")) index(results, filter.isEmpty() ? "all" : id, mid);
                if (state.equals("upcoming"))
                  for (JsonElement category : m.getAsJsonArray("categories"))
                    index(open, category.getAsString(), mid);
              }
              done.accept(
                  Api.json(
                      "All_Matches",
                      matches,
                      "Matches",
                      open,
                      "Results",
                      results,
                      "joinings",
                      slots));
            },
            fail);
        break;
      default:
        fail.accept("Unsupported read");
    }
  }

  private static void index(JsonObject map, String k, String id) {
    if (!map.has(k)) map.add(k, new JsonObject());
    map.getAsJsonObject(k).addProperty(id, true);
  }
}
