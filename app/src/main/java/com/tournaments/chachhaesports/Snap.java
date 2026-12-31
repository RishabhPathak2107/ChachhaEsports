package com.tournaments.chachhaesports;

import com.google.gson.*;
import java.util.*;

public final class Snap {
  static final Gson gson = new Gson();
  private final String key;
  private final JsonElement v;

  Snap(String key, JsonElement value) {
    this.key = key;
    v = value;
  }

  public String getKey() {
    return key;
  }

  public boolean exists() {
    return v != null && !v.isJsonNull();
  }

  public boolean hasChild(String name) {
    return child(name).exists();
  }

  public Snap child(String name) {
    JsonElement x = null;
    if (exists() && v.isJsonObject()) x = v.getAsJsonObject().get(name);
    if (exists() && v.isJsonArray())
      try {
        x = v.getAsJsonArray().get(Integer.parseInt(name));
      } catch (RuntimeException ignored) {
      }
    return new Snap(name, x);
  }

  public List<Snap> getChildren() {
    List<Snap> out = new ArrayList<>();
    if (exists() && v.isJsonArray()) {
      int i = 0;
      for (JsonElement el : v.getAsJsonArray()) {
        if (!el.isJsonNull()) out.add(new Snap("" + i, el));
        i++;
      }
    } else if (exists() && v.isJsonObject()) {
      for (String name : v.getAsJsonObject().keySet()) if (hasChild(name)) out.add(child(name));
    }
    return out;
  }

  public long getChildrenCount() {
    return getChildren().size();
  }

  public Object getValue() {
    if (!exists()) return null;
    if (v.isJsonPrimitive() && v.getAsJsonPrimitive().isNumber()) return v.getAsNumber();
    return gson.fromJson(v, Object.class);
  }

  public <T> T getValue(Class<T> type) {
    if (!exists()) return null;
    try {
      return gson.fromJson(v, type);
    } catch (RuntimeException e) {
      return null;
    }
  }
}
