package com.tournaments.chachhaesports;

import android.content.Context;
import android.os.*;
import android.widget.Toast;
import com.google.firebase.auth.*;
import com.google.gson.*;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import okhttp3.*;

public final class Api {
  private static final Handler main = new Handler(Looper.getMainLooper());
  private static final OkHttpClient client =
      new OkHttpClient.Builder()
          .followRedirects(false)
          .followSslRedirects(false)
          .retryOnConnectionFailure(false)
          .callTimeout(30, TimeUnit.SECONDS)
          .build();
  private static final Gson gson = new Gson();
  private static final Map<String, JsonElement> cache = new HashMap<>();
  private static final Map<String, Long> times = new HashMap<>();
  private static final Map<String, List<Consumer<ResponseData>>> pending = new HashMap<>();
  private static int epoch;

  public static void invalidate() {
    epoch++;
    cache.clear();
    times.clear();
  }

  public static JsonObject json(Object... values) {
    JsonObject j = new JsonObject();
    for (int i = 0; i < values.length; i += 2)
      j.add((String) values[i], gson.toJsonTree(values[i + 1]));
    return j;
  }

  public static void error(Context c, String msg) {
    Toast.makeText(c.getApplicationContext(), msg, Toast.LENGTH_LONG).show();
  }

  static class ResponseData {
    JsonElement value;
    String error;

    ResponseData(JsonElement v, String e) {
      value = v;
      error = e;
    }
  }

  public static void get(String path, Consumer<JsonElement> ok, Consumer<String> fail) {
    call("GET", path, null, ok, fail);
  }

  public static void post(
      String path, JsonObject body, Consumer<JsonElement> ok, Consumer<String> fail) {
    call("POST", path, body, ok, fail);
  }

  public static void call(
      String verb, String path, JsonObject body, Consumer<JsonElement> ok, Consumer<String> fail) {
    FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
    if (user == null) {
      fail.accept("Please sign in");
      return;
    }
    String uid = user.getUid();
    boolean read = verb.equals("GET");
    int generation = epoch;
    String k = uid + "|" + epoch + "|" + path;
    Consumer<ResponseData> deliver =
        r -> {
          if (!uid.equals(FirebaseAuth.getInstance().getUid())) return;
          if (r.error != null) fail.accept(r.error);
          else ok.accept(r.value);
        };
    if (read) {
      if (cache.containsKey(k)
          && SystemClock.elapsedRealtime() - times.get(k) < 2500
          && !path.startsWith("player?")) {
        JsonElement saved = cache.get(k);
        main.post(() -> deliver.accept(new ResponseData(saved, null)));
        return;
      }
      if (pending.containsKey(k)) {
        pending.get(k).add(deliver);
        return;
      }
      pending.put(k, new ArrayList<>(Collections.singletonList(deliver)));
    }
    Consumer<ResponseData> complete =
        r ->
            main.post(
                () -> {
                  if (!read) {
                    invalidate();
                    deliver.accept(r);
                    return;
                  }
                  List<Consumer<ResponseData>> waits = pending.remove(k);
                  if (r.error == null && generation == epoch) {
                    cache.put(k, r.value);
                    times.put(k, SystemClock.elapsedRealtime());
                  }
                  if (waits != null) for (Consumer<ResponseData> cb : waits) cb.accept(r);
                });
    user.getIdToken(false)
        .addOnCompleteListener(
            task -> {
              if (!task.isSuccessful() || task.getResult().getToken() == null) {
                complete.accept(new ResponseData(null, "Session expired. Sign in again."));
                return;
              }
              try {
                String base = BuildConfig.API_BASE;
                if (!base.startsWith("https://")
                    && !(BuildConfig.DEBUG && base.equals("http://127.0.0.1:3000")))
                  throw new IllegalArgumentException();
                RequestBody payload =
                    read
                        ? null
                        : RequestBody.create(body.toString(), MediaType.get("application/json"));
                Request request =
                    new Request.Builder()
                        .url(base + "/api/" + path)
                        .header("Authorization", "Bearer " + task.getResult().getToken())
                        .method(verb, payload)
                        .build();
                client
                    .newCall(request)
                    .enqueue(
                        new Callback() {
                          public void onFailure(Call c, IOException e) {
                            complete.accept(
                                new ResponseData(
                                    null,
                                    read
                                        ? "Cannot reach API"
                                        : "Request status unknown. Refresh before retrying."));
                          }

                          public void onResponse(Call c, Response response) {
                            try (Response res = response) {
                              JsonElement data = JsonParser.parseString(res.body().string());
                              if (res.isSuccessful()) complete.accept(new ResponseData(data, null));
                              else
                                complete.accept(
                                    new ResponseData(
                                        null,
                                        res.code()
                                            + " "
                                            + data.getAsJsonObject().get("error").getAsString()));
                            } catch (Exception e) {
                              complete.accept(new ResponseData(null, "Invalid API response"));
                            }
                          }
                        });
              } catch (Exception e) {
                complete.accept(new ResponseData(null, "Check API_BASE in gradle.properties"));
              }
            });
  }
}
