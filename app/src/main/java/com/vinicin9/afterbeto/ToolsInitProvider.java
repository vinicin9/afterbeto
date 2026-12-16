package com.afterbeto.tools;

import android.app.Activity;
import android.app.Application;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Este provider roda sozinho quando o app abre (declarado no AndroidManifest.xml).
 * Ele coloca a bolinha flutuante em todas as telas do app.
 */
public class ToolsInitProvider extends ContentProvider {

    @Override
    public boolean onCreate() {
        Context c = getContext();
        if (c != null && c.getApplicationContext() instanceof Application) {
            ((Application) c.getApplicationContext())
                    .registerActivityLifecycleCallbacks(new BubbleCallbacks());
        }
        return true;
    }

    @Override public Cursor query(Uri uri, String[] p, String s, String[] a, String o) { return null; }
    @Override public String getType(Uri uri) { return null; }
    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String s, String[] a) { return 0; }
    @Override public int update(Uri uri, ContentValues v, String s, String[] a) { return 0; }
}

/** Coloca a bolinha em cada tela (menos na tela do Reverse). */
class BubbleCallbacks implements Application.ActivityLifecycleCallbacks {
    @Override public void onActivityResumed(Activity a) {
        if (a instanceof ReverseActivity) return;
        FloatingBubble.attach(a);
    }
    @Override public void onActivityCreated(Activity a, Bundle b) {}
    @Override public void onActivityStarted(Activity a) {}
    @Override public void onActivityPaused(Activity a) {}
    @Override public void onActivityStopped(Activity a) {}
    @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
    @Override public void onActivityDestroyed(Activity a) {}
}

/** A bolinha dourada arrastável + o menu "AFTER BETO TOOLS". */
final class FloatingBubble {
    private static final String TAG_BUBBLE = "afterbeto_bubble";
    private static final int GOLD = Color.parseColor("#E6C14F");
    private static float lastX = -1f;
    private static float lastY = -1f;

    private FloatingBubble() {}

    static void attach(final Activity act) {
        View c = act.findViewById(android.R.id.content);
        if (!(c instanceof FrameLayout)) return;
        final FrameLayout content = (FrameLayout) c;
        if (content.findViewWithTag(TAG_BUBBLE) != null) return;   // já existe

        final float d = act.getResources().getDisplayMetrics().density;
        final int size = (int) (56 * d);

        // ----- bolinha -----
        final TextView bubble = new TextView(act);
        bubble.setTag(TAG_BUBBLE);
        bubble.setText("\u25C0\u25C0");
        bubble.setTextSize(16);
        bubble.setTextColor(Color.parseColor("#1A1405"));
        bubble.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Color.parseColor("#F4D774"), Color.parseColor("#D9A93A")});
        bg.setShape(GradientDrawable.OVAL);
        bubble.setBackground(bg);
        bubble.setElevation(8 * d);

        // ----- menu -----
        final LinearLayout menu = new LinearLayout(act);
        menu.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (14 * d);
        menu.setPadding(pad, pad, pad, pad / 2);
        GradientDrawable mbg = new GradientDrawable();
        mbg.setColor(Color.parseColor("#140F1A"));
        mbg.setCornerRadius(16 * d);
        mbg.setStroke((int) d, Color.parseColor("#2A2433"));
        menu.setBackground(mbg);
        menu.setElevation(10 * d);
        menu.setVisibility(View.GONE);

        TextView title = new TextView(act);
        title.setText("AFTER BETO TOOLS");
        title.setTextColor(GOLD);
        title.setTextSize(11);
        menu.addView(title);

        TextView item = new TextView(act);
        item.setText("Reverse");
        item.setTextColor(Color.WHITE);
        item.setTextSize(16);
        item.setPadding(0, (int) (14 * d), (int) (48 * d), (int) (14 * d));
        item.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                menu.setVisibility(View.GONE);
                act.startActivity(new Intent(act, ReverseActivity.class));
            }
        });
        menu.addView(item);

        content.addView(menu, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        content.addView(bubble, new FrameLayout.LayoutParams(size, size));

        content.post(new Runnable() {
            @Override public void run() {
                float x = lastX >= 0 ? lastX : content.getWidth() - size - 16 * d;
                float y = lastY >= 0 ? lastY : content.getHeight() * 0.6f;
                place(bubble, content, x, y);
            }
        });

        final int slop = ViewConfiguration.get(act).getScaledTouchSlop();
        bubble.setOnTouchListener(new View.OnTouchListener() {
            float offX, offY, downX, downY;
            boolean moved;

            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = e.getRawX();
                        downY = e.getRawY();
                        offX = v.getX() - downX;
                        offY = v.getY() - downY;
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (!moved && Math.hypot(e.getRawX() - downX, e.getRawY() - downY) > slop) moved = true;
                        if (moved) {
                            menu.setVisibility(View.GONE);
                            place(v, content, e.getRawX() + offX, e.getRawY() + offY);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!moved) {
                            toggleMenu(content, bubble, menu, d);
                        } else {
                            float target = (v.getX() + v.getWidth() / 2f < content.getWidth() / 2f)
                                    ? 8 * d : content.getWidth() - v.getWidth() - 8 * d;
                            v.animate().x(target).setDuration(150).start();
                            lastX = target;
                        }
                        return true;
                    default:
                        return false;
                }
            }
        });
    }

    private static void place(View v, FrameLayout parent, float x, float y) {
        x = Math.max(0, Math.min(x, parent.getWidth() - v.getWidth()));
        y = Math.max(0, Math.min(y, parent.getHeight() - v.getHeight()));
        v.setX(x);
        v.setY(y);
        lastX = x;
        lastY = y;
    }

    private static void toggleMenu(FrameLayout content, View bubble, View menu, float d) {
        if (menu.getVisibility() == View.VISIBLE) {
            menu.setVisibility(View.GONE);
            return;
        }
        menu.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        int mw = menu.getMeasuredWidth();
        int mh = menu.getMeasuredHeight();
        float bx = bubble.getX();
        float by = bubble.getY();
        float x = (bx + bubble.getWidth() / 2f < content.getWidth() / 2f)
                ? bx + bubble.getWidth() + 8 * d
                : bx - mw - 8 * d;
        float y = by + bubble.getHeight() / 2f - mh / 2f;
        x = Math.max(0, Math.min(x, content.getWidth() - mw));
        y = Math.max(0, Math.min(y, content.getHeight() - mh));
        menu.setX(x);
        menu.setY(y);
        menu.setVisibility(View.VISIBLE);
        menu.bringToFront();
        bubble.bringToFront();
    }
                            }
          
