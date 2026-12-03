package com.futuregen.flix;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** A catalog title from the Circle FTP API (movie = "singleVideo", show = "series"). */
public class Post {
    public String id = "", name = "", title = "", image = "", imageSm = "", year = "", quality = "", type = "",
            watchTime = "", meta = "", tags = "";
    public JSONObject json = new JSONObject();

    public static class Episode {
        public int season, index;
        public String seasonName = "", title = "", url = "";
    }

    public static Post from(JSONObject o) {
        Post p = new Post();
        if (o == null) return p;
        p.json = o;
        p.id = s(o, "id");
        p.name = s(o, "name");
        p.title = s(o, "title");
        p.image = s(o, "image");
        p.imageSm = s(o, "imageSm");
        p.year = s(o, "year");
        p.quality = s(o, "quality");
        p.type = s(o, "type");
        p.watchTime = s(o, "watchTime");
        p.meta = s(o, "metaData");
        p.tags = s(o, "tags");
        if (p.name.isEmpty()) p.name = p.title;
        return p;
    }

    static String s(JSONObject o, String k) {
        Object v = o.opt(k);
        if (v == null || v == JSONObject.NULL) return "";
        return String.valueOf(v).trim();
    }

    public boolean isVideo() { return "singleVideo".equals(type) || "series".equals(type); }

    public boolean isSeries() { return "series".equals(type); }

    public String displayName() { return name.isEmpty() ? (title.isEmpty() ? "Untitled" : title) : name; }

    public String poster() { return Api.imageUrl(!imageSm.isEmpty() ? imageSm : image); }

    public String backdrop() { return Api.imageUrl(!image.isEmpty() ? image : imageSm); }

    public boolean hasContent() { return json.has("content") && json.opt("content") != JSONObject.NULL; }

    public String badge() {
        String q = quality.toLowerCase();
        if (q.contains("2160") || q.contains("4k")) return "4K";
        if (q.contains("1080")) return "HD";
        if (q.contains("720")) return "720p";
        return "";
    }

    public String metaLine() {
        StringBuilder b = new StringBuilder();
        add(b, year);
        add(b, isSeries() ? "Series" : "Movie");
        add(b, watchTime);
        return b.toString();
    }

    private static void add(StringBuilder b, String s) {
        if (s == null || s.isEmpty()) return;
        if (b.length() > 0) b.append("  •  ");
        b.append(s);
    }

    public String movieUrl() {
        Object c = json.opt("content");
        if (c instanceof String) return ((String) c).trim();
        if (c instanceof JSONArray) {
            Object f = ((JSONArray) c).opt(0);
            if (f instanceof JSONObject) return ((JSONObject) f).optString("link", "").trim();
            if (f instanceof String) return ((String) f).trim();
        }
        return "";
    }

    public List<List<Episode>> seasons() {
        List<List<Episode>> out = new ArrayList<>();
        JSONArray arr = json.optJSONArray("content");
        if (arr == null) return out;
        for (int s = 0; s < arr.length(); s++) {
            JSONObject so = arr.optJSONObject(s);
            if (so == null) continue;
            List<Episode> eps = new ArrayList<>();
            JSONArray ea = so.optJSONArray("episodes");
            String sn = so.optString("seasonName", "");
            if (sn.isEmpty()) sn = "Season " + (out.size() + 1);
            if (ea != null) {
                for (int e = 0; e < ea.length(); e++) {
                    JSONObject eo = ea.optJSONObject(e);
                    if (eo == null) continue;
                    Episode ep = new Episode();
                    ep.season = out.size();
                    ep.index = eps.size();
                    ep.seasonName = sn;
                    ep.title = eo.optString("title", "");
                    if (ep.title.isEmpty()) ep.title = "Episode " + (ep.index + 1);
                    ep.url = eo.optString("link", "").trim();
                    if (!ep.url.isEmpty()) eps.add(ep);
                }
            }
            if (!eps.isEmpty()) out.add(eps);
        }
        return out;
    }

    /** Everything that is playable for this title, in order, as a player playlist. */
    public JSONArray playlist() {
        JSONArray pl = new JSONArray();
        try {
            if (isSeries()) {
                for (List<Episode> season : seasons()) {
                    for (Episode e : season) {
                        JSONObject it = new JSONObject();
                        it.put("url", e.url);
                        it.put("title", displayName());
                        it.put("label", "S" + (e.season + 1) + " · E" + (e.index + 1) + "  " + e.title);
                        it.put("key", Store.key(id, e.season, e.index));
                        it.put("season", e.season);
                        it.put("episode", e.index);
                        pl.put(it);
                    }
                }
            } else {
                String u = movieUrl();
                if (!u.isEmpty()) {
                    JSONObject it = new JSONObject();
                    it.put("url", u);
                    it.put("title", displayName());
                    it.put("label", metaLine());
                    it.put("key", Store.key(id, 0, 0));
                    it.put("season", 0);
                    it.put("episode", 0);
                    pl.put(it);
                }
            }
        } catch (JSONException ignored) {
        }
        return pl;
    }

    /** The post without its (possibly large) content, for history and My List. */
    public JSONObject brief() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id);
            o.put("name", name);
            o.put("title", title);
            o.put("image", image);
            o.put("imageSm", imageSm);
            o.put("year", year);
            o.put("quality", quality);
            o.put("type", type);
            o.put("watchTime", watchTime);
        } catch (JSONException ignored) {
        }
        return o;
    }
}
