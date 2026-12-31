package com.tournaments.chachhaesports.utils;

import android.content.Context;
import com.tournaments.chachhaesports.Api;

public class FreeFireNameFetcher {

  public interface FetchCallback {
    void onSuccess(String uid, String inGameName);

    void onError(String errorMsg);
  }

  public static void fetchInGameName(
      Context context, String uid, boolean bypassCache, FetchCallback callback) {
    Api.get(
        "player?uid=" + android.net.Uri.encode(uid),
        v -> callback.onSuccess(uid, v.getAsJsonObject().get("name").getAsString()),
        callback::onError);
  }
}
