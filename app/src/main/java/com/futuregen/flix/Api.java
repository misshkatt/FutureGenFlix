package com.futuregen.flix;

import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Client for the Circle FTP catalog API and its HTTP index (directory listing) servers. */
public final class Api {
    public static final String DEFAULT_BASE = "http://new.circleftp.net:5000/api";

    /** Category ids used by the Circle site for its movie and series shelves. */
    public static final int[] MOVIE_CATS = {6, 2, 4, 3, 7, 8, 1, 20, 85};
    public static final int[] SERIES_CATS = {9, 22, 21, 5, 238, 251};

    private static Map<Integer, String> catNames;

    public static String base() { return Store.get().apiBase(); }

    public static String imageUrl(String name) {
        if (name == null || name.isEmpty()) return null;
        if (name.startsWith("http")) return fixUrl(name);
        String b = base();
        if (b.endsWith("/api")) b = b.substring(0, b.length() - 4);
        return b + "/uploads/" + Uri.encode(name);
    }

    /** Percent-encode spaces, brackets and non-ASCII so links work in players and DownloadManager. */
    public static String fixUrl(String url) {
        if (url == null) return "";
        url = url.trim();
        StringBuilder b = new StringBuilder();
        byte[] bytes = url.getBytes(StandardCharsets.UTF_8);
        for (byte by : bytes) {
            int ch = by & 0xFF;
            if (ch >= 128 || ch <= 32 || " \"<>|{}^`[]\\".indexOf(ch) >= 0) {
                b.append('%').append(String.format(Locale.US, "%02X", ch));
            } else {
                b.append((char) ch);
            }
        }
        return b.toString();
    }

    static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(fixUrl(url)).openConnection();
        c.setConnectTimeout(12000);
        c.setReadTimeout(25000);
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) FutureGenFlix/1.0");
        c.setRequestProperty("Accept", "*/*");
        c.setInstanceFollowRedirects(true);
        int code = c.getResponseCode();
        if (code >= 400) {
            c.disconnect();
            throw new IOException("Server answered HTTP " + code);
        }
        return c;
    }

    public static byte[] download(String url) throws IOException {
        HttpURLConnection c = open(url);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        } finally {
            c.disconnect();
        }
    }

    public static String text(String url) throws IOException { return new String(download(url), StandardCharsets.UTF_8); }

    static Object json(String path) throws Exception {
        String t = text(base() + path).trim();
        return t.startsWith("[") ? new JSONArray(t) : new JSONObject(t);
    }

    static String enc(String s) {
        try { return URLEncoder.encode(s, "UTF-8"); } catch (Exception e) { return s; }
    }

    public static List<Post> parsePosts(JSONArray a) {
        List<Post> out = new ArrayList<>();
        if (a == null) return out;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            Post p = Post.from(o);
            if (p.isVideo() && !p.id.isEmpty()) out.add(p);
        }
        return out;
    }

    // ---------------- catalog ----------------

    public static class Row {
        public String title;
        public int categoryId;
        public List<Post> posts;

        Row(String t, int id, List<Post> p) { title = t; categoryId = id; posts = p; }
    }

    public static class Home {
        public List<Post> latest = new ArrayList<>();
        public List<Row> rows = new ArrayList<>();
    }

    public static Home home() throws Exception {
        JSONObject d = (JSONObject) json("/home-page/getHomePagePosts");
        Home h = new Home();
        h.latest = parsePosts(d.optJSONArray("latestPost"));
        if (!h.latest.isEmpty()) h.rows.add(new Row("New on Circle FTP", 0, h.latest));
        List<Post> popular = parsePosts(d.optJSONArray("mostVisitedPosts"));
        if (!popular.isEmpty()) h.rows.add(new Row("Trending Now", 0, popular));
        JSONArray cats = d.optJSONArray("categoryPosts");
        if (cats != null) {
            for (int i = 0; i < cats.length(); i++) {
                JSONObject c = cats.optJSONObject(i);
                if (c == null) continue;
                List<Post> ps = parsePosts(c.optJSONArray("posts"));
                if (!ps.isEmpty()) h.rows.add(new Row(c.optString("name", "More"), c.optInt("id"), ps));
            }
        }
        if (h.latest.isEmpty() && !h.rows.isEmpty()) h.latest = h.rows.get(0).posts;
        return h;
    }

    public static class Page {
        public List<Post> posts = new ArrayList<>();
        public int total;
    }

    public static Page posts(int category, String search, int page, int limit) throws Exception {
        StringBuilder q = new StringBuilder("/posts?order=desc&page=").append(page).append("&limit=").append(limit);
        if (category > 0) q.append("&categoryExact=").append(category);
        if (search != null && !search.trim().isEmpty()) q.append("&searchTerm=").append(enc(search.trim()));
        Object r = json(q.toString());
        Page p = new Page();
        if (r instanceof JSONArray) {
            p.posts = parsePosts((JSONArray) r);
        } else {
            JSONObject d = (JSONObject) r;
            p.posts = parsePosts(d.optJSONArray("posts"));
            JSONObject pg = d.optJSONObject("pagination");
            if (pg != null) p.total = pg.optInt("total", pg.optInt("totalPosts", 0));
        }
        return p;
    }

    public static Post post(String id) throws Exception {
        Object r = json("/posts/" + Uri.encode(id));
        JSONObject o = (JSONObject) r;
        if (!o.has("content") && o.optJSONObject("post") != null) o = o.optJSONObject("post");
        return Post.from(o);
    }

    public static synchronized Map<Integer, String> categories() throws Exception {
        if (catNames != null) return catNames;
        Object r = json("/categories");
        JSONArray a = r instanceof JSONArray ? (JSONArray) r : ((JSONObject) r).optJSONArray("categories");
        Map<Integer, String> m = new HashMap<>();
        if (a != null) {
            for (int i = 0; i < a.length(); i++) {
                JSONObject c = a.optJSONObject(i);
                if (c != null) m.put(c.optInt("id"), c.optString("name", "").trim());
            }
        }
        catNames = m;
        return m;
    }

    // ---------------- FTP index servers ----------------

    public static class Entry {
        public String name = "", url = "", date = "";
        public long size;
        public boolean folder;
    }

    public static class Group {
        public String name;
        public List<Entry> items = new ArrayList<>();
    }

    /** The "Direct Link" menu of the Circle site: groups of index-server folders. */
    public static List<Group> indexRoots() throws Exception {
        JSONObject d = (JSONObject) json("/index-links");
        JSONArray a = d.optJSONArray("indexLinks");
        List<Group> out = new ArrayList<>();
        if (a == null) return out;
        for (int i = 0; i < a.length(); i++) {
            JSONObject g = a.optJSONObject(i);
            if (g == null) continue;
            Group grp = new Group();
            grp.name = g.optString("name", "Server").trim();
            JSONArray ch = g.optJSONArray("children");
            if (ch != null && ch.length() > 0) {
                for (int j = 0; j < ch.length(); j++) {
                    JSONObject c = ch.optJSONObject(j);
                    if (c != null) addRoot(grp, c.optString("name"), c.optString("link"));
                }
            } else {
                addRoot(grp, grp.name, g.optString("link"));
            }
            if (!grp.items.isEmpty()) out.add(grp);
        }
        return out;
    }

    private static void addRoot(Group g, String name, String link) {
        if (link == null || !link.startsWith("http")) return;
        Entry e = new Entry();
        e.name = name == null ? link : name.trim();
        e.url = link.trim();
        e.folder = true;
        g.items.add(e);
    }

    private static final Pattern ROW = Pattern.compile("<tr[^>]*>(.*?)</tr>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
    private static final Pattern H5AI = Pattern.compile(
            "alt=\"([^\"]+)\".*?href=\"([^\"]+)\"[^>]*>(.*?)</a>.*?fb-d\"[^>]*>(.*?)<.*?fb-s\"[^>]*>(.*?)<", Pattern.DOTALL);
    private static final Pattern HREF = Pattern.compile("href=\"([^\"#?][^\"]*)\"[^>]*>(.*?)</a>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);

    /** Parses an h5ai or plain Apache/nginx directory listing. */
    public static List<Entry> listDir(String url) throws Exception {
        if (!url.endsWith("/")) url = url + "/";
        String html = text(url);
        List<Entry> out = new ArrayList<>();
        Matcher rows = ROW.matcher(html);
        while (rows.find()) {
            Matcher m = H5AI.matcher(rows.group(1));
            if (!m.find() || m.group(1).equals("folder-parent")) continue;
            Entry e = new Entry();
            e.folder = m.group(1).startsWith("folder");
            e.name = strip(m.group(3));
            e.url = resolve(url, decode(m.group(2)));
            e.date = strip(m.group(4));
            try { e.size = Long.parseLong(strip(m.group(5)).replaceAll("[^0-9]", "")) * 1024L; } catch (Exception ignored) { }
            if (!e.name.isEmpty()) out.add(e);
        }
        if (out.isEmpty()) {
            Matcher m = HREF.matcher(html);
            while (m.find()) {
                String href = decode(m.group(1));
                String label = strip(m.group(2));
                if (href.startsWith("/") && !href.startsWith(Uri.parse(url).getPath())) continue;
                if (href.startsWith("..") || label.equalsIgnoreCase("parent directory") || label.equals("../")) continue;
                if (href.startsWith("http") && !href.startsWith(url)) continue;
                Entry e = new Entry();
                e.url = resolve(url, href);
                if (e.url.length() <= url.length()) continue;
                e.folder = href.endsWith("/");
                String n = Uri.decode(e.url.substring(url.length()));
                if (n.endsWith("/")) n = n.substring(0, n.length() - 1);
                e.name = n.isEmpty() ? label : n;
                out.add(e);
            }
        }
        Collections.sort(out, (a, b) -> a.folder != b.folder ? (a.folder ? -1 : 1) : a.name.compareToIgnoreCase(b.name));
        return out;
    }

    static String decode(String s) {
        return s.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
                .replace("&#39;", "'").replace("&#039;", "'");
    }

    static String strip(String s) { return decode(s.replaceAll("<[^>]*>", "")).trim(); }

    static String resolve(String base, String href) {
        try {
            return new URL(new URL(fixUrl(base)), fixUrl(href)).toString();
        } catch (Exception e) {
            return href;
        }
    }

    public static boolean isVideo(String name) {
        String n = name.toLowerCase(Locale.US);
        return n.endsWith(".mkv") || n.endsWith(".mp4") || n.endsWith(".avi") || n.endsWith(".m4v")
                || n.endsWith(".webm") || n.endsWith(".mov") || n.endsWith(".ts") || n.endsWith(".flv") || n.endsWith(".wmv");
    }

    public static boolean isSubtitle(String name) {
        String n = name.toLowerCase(Locale.US);
        return n.endsWith(".srt") || n.endsWith(".vtt");
    }

    /** "Movie.Name.2016.1080p.BluRay.mkv" -> "Movie Name (2016)" */
    public static String cleanName(String raw) {
        String s = raw.replaceAll("(?i)\\.(mkv|mp4|avi|m4v|webm|mov|ts)$", "");
        Matcher m = Pattern.compile("(?:^|[\\s._(\\[-])((?:19|20)\\d{2})(?=$|[\\s._)\\]-])").matcher(s);
        String year = "";
        if (m.find() && m.start(1) > 0) {
            year = m.group(1);
            s = s.substring(0, m.start(1));
        }
        s = s.replaceAll("[._]", " ").replaceAll("\\[[^\\]]*\\]", "")
                .replaceAll("(?i)\\b(480|720|1080|2160)p\\b.*$", "").replaceAll("[\\s(\\-]+$", "").replaceAll("\\s+", " ").trim();
        if (s.isEmpty()) return raw;
        return year.isEmpty() ? s : s + " (" + year + ")";
    }

    private Api() {}
}
