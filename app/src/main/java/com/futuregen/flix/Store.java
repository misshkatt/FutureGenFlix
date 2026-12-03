package com.futuregen.flix;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Settings, My List and watch history, kept in SharedPreferences as JSON. */
public class Store {
    private static Store inst;
    private final SharedPreferences sp;
    private JSONObject hist;

    public static void init(Context c) { if (inst == null) inst = new Store(c.getApplicationContext()); }

    public static Store get() { return inst; }

    private Store(Context c) { sp = c.getSharedPreferences("flix", Context.MODE_PRIVATE); }

    // ---------- settings ----------
    public String apiBase() {
        String b = sp.getString("api", Api.DEFAULT_BASE).trim();
        while (b.endsWith("/")) b = b.substring(0, b.length() - 1);
        return b.isEmpty() ? Api.DEFAULT_BASE : b;
    }

    public String str(String k, String def) { return sp.getString(k, def); }

    public void put(String k, String v) { sp.edit().putString(k, v).apply(); }

    public boolean bool(String k, boolean def) { return sp.getBoolean(k, def); }

    public void put(String k, boolean v) { sp.edit().putBoolean(k, v).apply(); }

    public int integer(String k, int def) { return sp.getInt(k, def); }

    public void put(String k, int v) { sp.edit().putInt(k, v).apply(); }

    // ---------- My List ----------
    public JSONArray myList() {
        try { return new JSONArray(sp.getString("list", "[]")); } catch (JSONException e) { return new JSONArray(); }
    }

    public boolean inList(String id) {
        JSONArray a = myList();
        for (int i = 0; i < a.length(); i++) if (id.equals(a.optJSONObject(i).optString("id"))) return true;
        return false;
    }

    /** @return true if the title is now in the list. */
    public boolean toggleList(Post p) {
        JSONArray a = myList(), out = new JSONArray();
        boolean removed = false;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (p.id.equals(o.optString("id"))) removed = true; else out.put(o);
        }
        if (!removed) {
            JSONArray n = new JSONArray();
            n.put(p.brief());
            for (int i = 0; i < out.length(); i++) n.put(out.opt(i));
            out = n;
        }
        sp.edit().putString("list", out.toString()).apply();
        return !removed;
    }

    // ---------- history ----------
    public static String key(String postId, int season, int ep) { return postId + ":" + season + ":" + ep; }

    private JSONObject hist() {
        if (hist == null) {
            try { hist = new JSONObject(sp.getString("hist", "{}")); } catch (JSONException e) { hist = new JSONObject(); }
        }
        return hist;
    }

    public void saveProgress(String key, JSONObject meta, long pos, long dur) {
        if (key == null || dur <= 0) return;
        try {
            JSONObject e = new JSONObject(meta.toString());
            e.put("key", key);
            e.put("pos", pos);
            e.put("dur", dur);
            e.put("time", System.currentTimeMillis());
            hist().put(key, e);
            trim();
            sp.edit().putString("hist", hist().toString()).apply();
        } catch (JSONException ignored) {
        }
    }

    private void trim() {
        JSONObject h = hist();
        if (h.length() <= 300) return;
        List<JSONObject> all = all();
        for (int i = 300; i < all.size(); i++) h.remove(all.get(i).optString("key"));
    }

    /** All entries, newest first. */
    public List<JSONObject> all() {
        List<JSONObject> out = new ArrayList<>();
        Iterator<String> it = hist().keys();
        while (it.hasNext()) {
            JSONObject o = hist().optJSONObject(it.next());
            if (o != null) out.add(o);
        }
        Collections.sort(out, (a, b) -> Long.compare(b.optLong("time"), a.optLong("time")));
        return out;
    }

    public JSONObject entry(String key) { return hist().optJSONObject(key); }

    public long position(String key) {
        JSONObject e = entry(key);
        if (e == null) return 0;
        long pos = e.optLong("pos"), dur = e.optLong("dur");
        if (dur > 0 && pos > dur * 0.95) return 0;
        return pos;
    }

    public static boolean finished(JSONObject e) {
        long pos = e.optLong("pos"), dur = e.optLong("dur");
        return dur > 0 && pos > dur * 0.94;
    }

    public JSONObject lastForPost(String postId) {
        for (JSONObject o : all()) if (postId.equals(o.optString("postId"))) return o;
        return null;
    }

    /** Latest unfinished item per title. */
    public List<JSONObject> continueWatching() {
        List<JSONObject> out = new ArrayList<>();
        Map<String, Boolean> seen = new HashMap<>();
        for (JSONObject o : all()) {
            String pid = o.optString("postId", o.optString("key"));
            if (seen.containsKey(pid)) continue;
            seen.put(pid, true);
            if (o.optLong("pos") > 15000 && !finished(o)) out.add(o);
        }
        return out;
    }

    public void removeHistoryFor(String postId) {
        for (JSONObject o : all()) if (postId.equals(o.optString("postId", o.optString("key")))) hist().remove(o.optString("key"));
        sp.edit().putString("hist", hist().toString()).apply();
    }

    public void clearHistory() {
        hist = new JSONObject();
        sp.edit().putString("hist", "{}").apply();
    }
}
