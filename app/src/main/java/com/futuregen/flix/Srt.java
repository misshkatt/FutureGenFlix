package com.futuregen.flix;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Minimal SRT / WebVTT parser for external subtitle files. */
public final class Srt {
    public static class Cue {
        long start, end;
        String text;
    }

    private static final Pattern TIME = Pattern.compile(
            "((?:\\d+:)?\\d{1,2}:\\d{2}[,.]\\d{1,3})\\s*-->\\s*((?:\\d+:)?\\d{1,2}:\\d{2}[,.]\\d{1,3})");

    public static List<Cue> parse(String text) {
        List<Cue> out = new ArrayList<>();
        if (text == null) return out;
        text = text.replace("﻿", "").replace("\r", "");
        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length; i++) {
            Matcher m = TIME.matcher(lines[i]);
            if (!m.find()) continue;
            Cue c = new Cue();
            c.start = ms(m.group(1));
            c.end = ms(m.group(2));
            StringBuilder b = new StringBuilder();
            int j = i + 1;
            while (j < lines.length && !lines[j].trim().isEmpty()) {
                if (TIME.matcher(lines[j]).find()) break;
                if (b.length() > 0) b.append('\n');
                b.append(lines[j]);
                j++;
            }
            c.text = b.toString().replaceAll("<[^>]*>", "").replaceAll("\\{[^}]*\\}", "").trim();
            if (!c.text.isEmpty()) out.add(c);
            i = j - 1;
        }
        java.util.Collections.sort(out, (a, b) -> Long.compare(a.start, b.start));
        last = 0;
        return out;
    }

    private static long ms(String t) {
        t = t.replace(',', '.');
        String[] parts = t.split(":");
        double sec = Double.parseDouble(parts[parts.length - 1]);
        long min = Long.parseLong(parts[parts.length - 2]);
        long hr = parts.length > 2 ? Long.parseLong(parts[0]) : 0;
        return (long) ((hr * 3600 + min * 60 + sec) * 1000);
    }

    private static int last;

    public static String at(List<Cue> cues, long pos) {
        if (cues == null || cues.isEmpty()) return "";
        if (last >= cues.size()) last = 0;
        Cue lc = cues.get(last);
        if (pos >= lc.start && pos <= lc.end) return lc.text;
        int lo = 0, hi = cues.size() - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            Cue c = cues.get(mid);
            if (pos < c.start) hi = mid - 1;
            else if (pos > c.end) lo = mid + 1;
            else { last = mid; return c.text; }
        }
        return "";
    }

    private Srt() {}
}
