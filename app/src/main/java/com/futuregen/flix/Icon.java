package com.futuregen.flix;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** Vector icons drawn on a 24x24 grid, so the app needs no image resources. */
public class Icon extends Drawable {
    public static final int PLAY = 1, PAUSE = 2, BACK = 3, CHEV = 4, SEARCH = 5, HOME = 6, MOVIE = 7, TV = 8,
            BOOKMARK = 9, PLUS = 10, CHECK = 11, REW = 12, FWD = 13, AUDIO = 14, SUBS = 15, SPEED = 16, LOCK = 17,
            UNLOCK = 18, NEXT = 19, ASPECT = 20, SETTINGS = 21, DOWNLOAD = 22, SHARE = 23, EXTERNAL = 24, INFO = 25,
            FOLDER = 26, FILE = 27, CLOSE = 28, PIP = 29, TIMER = 30, SERVER = 31, MORE = 32, SUN = 33, VOLUME = 34,
            HISTORY = 35, TRASH = 36, HEART = 37, HEART_ON = 38, BELL = 39, USER = 40, STAR = 41, SYNC = 42, CPU = 43;

    private final int type;
    private final Paint st = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fi = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tx = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int size;

    public Icon(int type, int color) { this(type, color, 24); }

    public Icon(int type, int color, int sizeDp) {
        this.type = type;
        this.size = Ui.dp(sizeDp);
        st.setStyle(Paint.Style.STROKE);
        st.setStrokeWidth(2f);
        st.setStrokeCap(Paint.Cap.ROUND);
        st.setStrokeJoin(Paint.Join.ROUND);
        st.setColor(color);
        fi.setStyle(Paint.Style.FILL);
        fi.setColor(color);
        tx.setColor(color);
        tx.setTextSize(7.2f);
        tx.setFakeBoldText(true);
        tx.setTextAlign(Paint.Align.CENTER);
    }

    @Override public int getIntrinsicWidth() { return size; }

    @Override public int getIntrinsicHeight() { return size; }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        float s = Math.min(b.width(), b.height()) / 24f;
        c.save();
        c.translate(b.exactCenterX() - 12 * s, b.exactCenterY() - 12 * s);
        c.scale(s, s);
        drawIcon(c);
        c.restore();
    }

    private static Path poly(float... pts) {
        Path p = new Path();
        p.moveTo(pts[0], pts[1]);
        for (int i = 2; i < pts.length; i += 2) p.lineTo(pts[i], pts[i + 1]);
        return p;
    }

    private void filled(Canvas c, Path p) {
        p.close();
        c.drawPath(p, fi);
        Paint edge = new Paint(st);
        edge.setStrokeWidth(1.5f);
        c.drawPath(p, edge);
    }

    private void drawIcon(Canvas c) {
        switch (type) {
            case PLAY: filled(c, poly(7.5f, 4.5f, 19.5f, 12, 7.5f, 19.5f)); break;
            case PAUSE:
                c.drawRoundRect(new RectF(6, 4.5f, 10, 19.5f), 1.3f, 1.3f, fi);
                c.drawRoundRect(new RectF(14, 4.5f, 18, 19.5f), 1.3f, 1.3f, fi);
                break;
            case BACK: c.drawPath(poly(15, 5, 8, 12, 15, 19), st); break;
            case CHEV: c.drawPath(poly(9, 5, 16, 12, 9, 19), st); break;
            case SEARCH:
                c.drawCircle(10.5f, 10.5f, 6.5f, st);
                c.drawLine(15.5f, 15.5f, 20.5f, 20.5f, st);
                break;
            case HOME: {
                Path p = poly(4, 11, 12, 4, 20, 11, 20, 20, 14.5f, 20, 14.5f, 14.5f, 9.5f, 14.5f, 9.5f, 20, 4, 20);
                p.close();
                c.drawPath(p, st);
                break;
            }
            case MOVIE:
                c.drawRoundRect(new RectF(3, 5, 21, 19), 2.5f, 2.5f, st);
                filled(c, poly(10, 9, 15, 12, 10, 15));
                break;
            case TV:
                c.drawRoundRect(new RectF(3, 7.5f, 21, 19.5f), 2.5f, 2.5f, st);
                c.drawPath(poly(8, 3, 12, 7.5f, 16, 3), st);
                break;
            case BOOKMARK: {
                Path p = poly(6, 3.5f, 18, 3.5f, 18, 20.5f, 12, 16, 6, 20.5f);
                p.close();
                c.drawPath(p, st);
                break;
            }
            case PLUS:
                c.drawLine(12, 5, 12, 19, st);
                c.drawLine(5, 12, 19, 12, st);
                break;
            case CHECK: c.drawPath(poly(5, 12.5f, 10, 17.5f, 19.5f, 7), st); break;
            case REW:
            case FWD: {
                c.save();
                if (type == FWD) c.scale(-1, 1, 12, 12);
                c.drawArc(new RectF(3.5f, 3.5f, 20.5f, 20.5f), -60, 300, false, st);
                filled(c, poly(3.6f, 3.4f, 9.6f, 2.2f, 6.9f, 7.8f));
                c.restore();
                c.drawText("10", 12, 14.6f, tx);
                break;
            }
            case AUDIO: {
                Path p = poly(4, 9.5f, 8, 9.5f, 13, 5, 13, 19, 8, 14.5f, 4, 14.5f);
                p.close();
                c.drawPath(p, st);
                c.drawArc(new RectF(11, 8, 19, 16), -50, 100, false, st);
                c.drawArc(new RectF(10, 4.5f, 22, 19.5f), -50, 100, false, st);
                break;
            }
            case SUBS:
                c.drawRoundRect(new RectF(3, 5, 21, 19), 2.5f, 2.5f, st);
                c.drawLine(7, 11, 10.5f, 11, st);
                c.drawLine(13, 11, 17, 11, st);
                c.drawLine(7, 15, 13, 15, st);
                c.drawLine(15.5f, 15, 17, 15, st);
                break;
            case SPEED:
                c.drawArc(new RectF(3, 5, 21, 23), 195, 150, false, st);
                c.drawLine(12, 14, 16.5f, 9, st);
                c.drawCircle(12, 14, 1.6f, fi);
                break;
            case LOCK:
            case UNLOCK: {
                c.drawRoundRect(new RectF(5, 11, 19, 20.5f), 2, 2, st);
                Path p = new Path();
                p.moveTo(8, 11);
                p.lineTo(8, 8);
                p.arcTo(new RectF(8, 4, 16, 12), 180, 180);
                if (type == LOCK) p.lineTo(16, 11);
                c.drawPath(p, st);
                c.drawCircle(12, 15.7f, 1.3f, fi);
                break;
            }
            case NEXT:
                filled(c, poly(5.5f, 5.5f, 14.5f, 12, 5.5f, 18.5f));
                c.drawRoundRect(new RectF(16.5f, 5, 19, 19), 1, 1, fi);
                break;
            case ASPECT:
                c.drawRoundRect(new RectF(3, 5, 21, 19), 2.5f, 2.5f, st);
                c.drawPath(poly(7, 12, 7, 9, 10, 9), st);
                c.drawPath(poly(17, 12, 17, 15, 14, 15), st);
                break;
            case SETTINGS: {
                c.drawCircle(12, 12, 3, st);
                c.drawCircle(12, 12, 7, st);
                Paint t = new Paint(st);
                t.setStrokeWidth(2.8f);
                for (int i = 0; i < 8; i++) {
                    c.save();
                    c.rotate(i * 45, 12, 12);
                    c.drawLine(12, 2.6f, 12, 4.6f, t);
                    c.restore();
                }
                break;
            }
            case DOWNLOAD:
                c.drawLine(12, 4, 12, 15, st);
                c.drawPath(poly(7, 10.5f, 12, 15.5f, 17, 10.5f), st);
                c.drawLine(5, 20, 19, 20, st);
                break;
            case SHARE:
                c.drawLine(6, 12, 18, 5, st);
                c.drawLine(6, 12, 18, 19, st);
                c.drawCircle(18, 5, 2.6f, fi);
                c.drawCircle(6, 12, 2.6f, fi);
                c.drawCircle(18, 19, 2.6f, fi);
                break;
            case EXTERNAL:
                c.drawPath(poly(13.5f, 4, 20, 4, 20, 10.5f), st);
                c.drawLine(20, 4, 11, 13, st);
                c.drawPath(poly(17, 14, 17, 20, 4, 20, 4, 7, 10, 7), st);
                break;
            case INFO:
                c.drawCircle(12, 12, 9, st);
                c.drawLine(12, 11, 12, 16.5f, st);
                c.drawCircle(12, 7.6f, 1.3f, fi);
                break;
            case FOLDER: {
                Path p = poly(3, 6, 9, 6, 11, 8.5f, 21, 8.5f, 21, 19, 3, 19);
                p.close();
                c.drawPath(p, st);
                break;
            }
            case FILE:
                c.drawRoundRect(new RectF(5, 3, 19, 21), 2, 2, st);
                filled(c, poly(10, 9, 15, 12, 10, 15));
                break;
            case CLOSE:
                c.drawLine(6, 6, 18, 18, st);
                c.drawLine(18, 6, 6, 18, st);
                break;
            case PIP:
                c.drawRoundRect(new RectF(3, 5, 21, 19), 2, 2, st);
                c.drawRoundRect(new RectF(12, 12, 18, 16.5f), 1, 1, fi);
                break;
            case TIMER:
                c.drawCircle(12, 13.5f, 7.5f, st);
                c.drawLine(12, 13.5f, 12, 9.5f, st);
                c.drawLine(9.5f, 2.8f, 14.5f, 2.8f, st);
                break;
            case SERVER:
                c.drawRoundRect(new RectF(4, 4, 20, 10.5f), 2, 2, st);
                c.drawRoundRect(new RectF(4, 13.5f, 20, 20), 2, 2, st);
                c.drawCircle(7.6f, 7.25f, 1.1f, fi);
                c.drawCircle(7.6f, 16.75f, 1.1f, fi);
                break;
            case MORE:
                c.drawCircle(12, 5, 1.9f, fi);
                c.drawCircle(12, 12, 1.9f, fi);
                c.drawCircle(12, 19, 1.9f, fi);
                break;
            case SUN:
                c.drawCircle(12, 12, 4, st);
                for (int i = 0; i < 8; i++) {
                    c.save();
                    c.rotate(i * 45, 12, 12);
                    c.drawLine(12, 2.5f, 12, 4.5f, st);
                    c.restore();
                }
                break;
            case VOLUME: {
                Path p = poly(4, 9.5f, 8, 9.5f, 13, 5, 13, 19, 8, 14.5f, 4, 14.5f);
                filled(c, p);
                c.drawArc(new RectF(11, 8, 19, 16), -50, 100, false, st);
                break;
            }
            case HISTORY:
                c.drawArc(new RectF(3.5f, 3.5f, 20.5f, 20.5f), 200, 300, false, st);
                c.drawPath(poly(12, 7.5f, 12, 12, 15, 14), st);
                filled(c, poly(2.5f, 7.5f, 7.5f, 9.5f, 3, 12.5f));
                break;
            case TRASH:
                c.drawLine(4, 6.5f, 20, 6.5f, st);
                c.drawPath(poly(9, 6.5f, 9.5f, 3.5f, 14.5f, 3.5f, 15, 6.5f), st);
                c.drawPath(poly(6, 6.5f, 7, 20.5f, 17, 20.5f, 18, 6.5f), st);
                break;
            case HEART:
            case HEART_ON: {
                Path p = new Path();
                p.moveTo(12, 20);
                p.cubicTo(5, 15.5f, 2.5f, 12, 2.5f, 8.5f);
                p.cubicTo(2.5f, 5.5f, 4.8f, 3.5f, 7.5f, 3.5f);
                p.cubicTo(9.5f, 3.5f, 11, 4.6f, 12, 6.2f);
                p.cubicTo(13, 4.6f, 14.5f, 3.5f, 16.5f, 3.5f);
                p.cubicTo(19.2f, 3.5f, 21.5f, 5.5f, 21.5f, 8.5f);
                p.cubicTo(21.5f, 12, 19, 15.5f, 12, 20);
                p.close();
                if (type == HEART_ON) c.drawPath(p, fi);
                c.drawPath(p, st);
                break;
            }
            case BELL: {
                Path p = new Path();
                p.moveTo(6, 16.5f);
                p.lineTo(6, 11);
                p.cubicTo(6, 7.2f, 8.6f, 4.5f, 12, 4.5f);
                p.cubicTo(15.4f, 4.5f, 18, 7.2f, 18, 11);
                p.lineTo(18, 16.5f);
                p.lineTo(19.5f, 18);
                p.lineTo(4.5f, 18);
                p.close();
                c.drawPath(p, st);
                c.drawArc(new RectF(10, 18.5f, 14, 22), 0, 180, false, st);
                c.drawLine(12, 2.5f, 12, 4.5f, st);
                break;
            }
            case USER:
                c.drawCircle(12, 8.5f, 4, st);
                c.drawArc(new RectF(4.5f, 13.5f, 19.5f, 28), 180, 180, false, st);
                break;
            case STAR:
                filled(c, poly(12, 3, 14.6f, 9, 21, 9.5f, 16.1f, 13.7f, 17.6f, 20, 12, 16.6f, 6.4f, 20, 7.9f, 13.7f, 3, 9.5f, 9.4f, 9));
                break;
            case SYNC:
                c.drawArc(new RectF(4, 4, 20, 20), 200, 140, false, st);
                c.drawArc(new RectF(4, 4, 20, 20), 20, 140, false, st);
                filled(c, poly(18.5f, 4, 20.5f, 9.2f, 15, 8.6f));
                filled(c, poly(5.5f, 20, 3.5f, 14.8f, 9, 15.4f));
                break;
            case CPU:
                c.drawRoundRect(new RectF(6, 6, 18, 18), 2, 2, st);
                c.drawRect(new RectF(9.5f, 9.5f, 14.5f, 14.5f), fi);
                for (int i = 0; i < 3; i++) {
                    float x = 9 + i * 3;
                    c.drawLine(x, 3, x, 6, st);
                    c.drawLine(x, 18, x, 21, st);
                    c.drawLine(3, x, 6, x, st);
                    c.drawLine(18, x, 21, x, st);
                }
                break;
            default: break;
        }
    }

    @Override public void setAlpha(int a) { st.setAlpha(a); fi.setAlpha(a); tx.setAlpha(a); }

    @Override public void setColorFilter(ColorFilter cf) { st.setColorFilter(cf); fi.setColorFilter(cf); tx.setColorFilter(cf); }

    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
