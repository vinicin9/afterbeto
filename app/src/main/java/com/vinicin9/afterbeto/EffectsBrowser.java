package com.vinicin9.afterbeto;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class EffectsBrowser {
    public interface Picker {
        void pick(Effects.Preset preset);
    }

    private final Activity activity;
    private final Picker picker;
    interface DistPicker { void pick(int i); }
    DistPicker distortion;
    public interface MotionPicker { void pick(MotionPreset fx); }
    private final MotionPicker motion;
    java.util.function.Consumer<String> extra;
    private final android.graphics.Bitmap gojo;
    private final Dialog dialog;
    private final LinearLayout grid;
    private final LinearLayout chips;
    private final List<String> categories = new ArrayList<>();
    private String category = "Todos";
    private String query = "";

    public EffectsBrowser(Activity activity, MotionPicker motion, Picker picker) {
        this.activity = activity;
        this.motion = motion;
        gojo = android.graphics.BitmapFactory.decodeResource(activity.getResources(), R.drawable.gojo);
        this.picker = picker;
        dialog = new Dialog(activity, android.R.style.Theme_Black_NoTitleBar);

        Set<String> found = new LinkedHashSet<>();
        found.add("Todos");
        int count = MotionPreset.values().length + Fx.NAMES.length;
        found.add("Presets");
        found.add("Distorção");
        found.add("Estilizar");
        for (AeEffects.Effect e : AeEffects.ALL)
            if (!java.util.Arrays.asList(Fx.NAMES).contains(e.name)) {
                found.add("AE: " + e.category);
                count++;
            }
        categories.addAll(found);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(18, 14, 30));
        root.setFitsSystemWindows(true);

        TextView header = text("✕   Navegador de efeitos  •  " + count, 16);
        header.setOnClickListener(v -> dialog.dismiss());
        root.addView(header, new LinearLayout.LayoutParams(-1, dp(52)));

        EditText search = new EditText(activity);
        search.setHint("Buscar efeito");
        search.setHintTextColor(Color.GRAY);
        search.setTextColor(Color.WHITE);
        search.setSingleLine(true);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
                query = s.toString().toLowerCase();
                refresh();
            }

            public void afterTextChanged(Editable s) {
            }
        });
        root.addView(search);

        HorizontalScrollView chipScroll = new HorizontalScrollView(activity);
        chips = new LinearLayout(activity);
        chipScroll.addView(chips);
        root.addView(chipScroll);

        ScrollView scroll = new ScrollView(activity);
        grid = new LinearLayout(activity);
        grid.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(grid);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        dialog.setContentView(root);
        dialog.getWindow().setWindowAnimations(android.R.style.Animation_InputMethod);
        refresh();
    }

    public void show() {
        dialog.show();
    }

    private void refresh() {
        chips.removeAllViews();
        for (String name : categories) {
            TextView chip = text(name, 12);
            chip.setPadding(dp(14), dp(8), dp(14), dp(8));
            chip.setBackgroundColor(name.equals(category)
                    ? Color.rgb(125, 80, 220) : Color.rgb(36, 30, 55));
            chip.setOnClickListener(v -> {
                category = name;
                refresh();
            });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, -2);
            params.setMargins(dp(4), dp(4), dp(4), dp(8));
            chips.addView(chip, params);
        }

        List<View> tiles = new ArrayList<>();
        tiles.add(tile("Sem efeito", Color.DKGRAY, null));
        for (MotionPreset p : MotionPreset.values()) {
            if (!category.equals("Presets")
                    || !p.label.toLowerCase().contains(query)) continue;
            android.widget.FrameLayout card = new android.widget.FrameLayout(activity);
            PresetPreviewView preview = new PresetPreviewView(activity);
            preview.setBitmap(gojo);
            preview.setPreset(p);
            card.addView(preview);
            TextView name = text(p.label, 12);
            name.setShadowLayer(6, 0, 1, Color.BLACK);
            name.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            card.addView(name);
            card.setOnClickListener(v -> {
                motion.pick(p);
                dialog.dismiss();
            });
            tiles.add(card);
        }
        for (int i = 0; i < Fx.NAMES.length; i++) {
            if (!(category.equals("Todos") || category.equals(i < 10 || i >= 18 ? "Distorção" : "Estilizar"))
                    || !Fx.NAMES[i].toLowerCase().contains(query)) continue;
            final int index = i;
            android.widget.FrameLayout card = new android.widget.FrameLayout(activity);
            android.widget.ImageView image = new android.widget.ImageView(activity);
            image.setImageBitmap(gojo);
            image.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            card.addView(image);
            Fx.thumb(image, i);
            TextView name = text(Fx.NAMES[i], 12);
            name.setShadowLayer(6, 0, 1, Color.BLACK);
            name.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            card.addView(name);
            card.setOnClickListener(v -> {
                dialog.dismiss();
                distortion.pick(index);
            });
            tiles.add(card);
        }
        for (AeEffects.Effect e : AeEffects.ALL) {
            if (java.util.Arrays.asList(Fx.NAMES).contains(e.name)
                    || !(category.equals("AE: " + e.category) || (!query.isEmpty() && category.equals("Todos")))
                    || !e.name.toLowerCase().contains(query)) continue;
            android.widget.FrameLayout card = new android.widget.FrameLayout(activity);
            android.widget.ImageView image = new android.widget.ImageView(activity);
            image.setImageBitmap(gojo);
            image.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            if (android.os.Build.VERSION.SDK_INT >= 33)
                image.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
                    if (r > l && b > t) v.setRenderEffect(Fx.ae(e, r - l, b - t, 0.4f, 1f, 2));
                });
            card.addView(image);
            TextView name = text(e.name, 12);
            name.setShadowLayer(6, 0, 1, Color.BLACK);
            name.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            card.addView(name);
            card.setOnClickListener(v -> {
                dialog.dismiss();
                extra.accept(e.name);
            });
            tiles.add(card);
        }

        for (String[] famous : MoreFx.LIST) {
            if (!category.equals("Todos") || !famous[0].toLowerCase().contains(query)) continue;
            android.widget.FrameLayout card = new android.widget.FrameLayout(activity);
            android.widget.ImageView image = new android.widget.ImageView(activity);
            image.setImageBitmap(gojo);
            image.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            if (android.os.Build.VERSION.SDK_INT >= 33)
                image.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
                    if (r > l && b > t)
                        v.setRenderEffect(Fx.ae(MoreFx.source(famous[0]), r - l, b - t, 0.4f, 0.7f, 2, 1));
                });
            card.addView(image);
            TextView name = text(famous[0], 12);
            name.setShadowLayer(6, 0, 1, Color.BLACK);
            name.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            card.addView(name);
            card.setOnClickListener(v -> {
                dialog.dismiss();
                extra.accept(famous[0]);
            });
            tiles.add(card);
        }

        if (category.equals("Todos") && query.isEmpty()) {
            TextView combos = text("✚ 1000\ncombinações", 14);
            combos.setGravity(Gravity.CENTER);
            combos.setBackgroundColor(Color.rgb(60, 40, 110));
            combos.setOnClickListener(v -> {
                dialog.dismiss();
                ComboFx.pick((EditorBase) activity, extra);
            });
            tiles.add(0, combos);
        }

        grid.removeAllViews();
        LinearLayout row = null;
        int size = (activity.getResources().getDisplayMetrics().widthPixels - dp(18)) / 3;
        for (int i = 0; i < tiles.size(); i++) {
            if (i % 3 == 0) {
                row = new LinearLayout(activity);
                grid.addView(row);
            }
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
            params.setMargins(dp(3), dp(3), dp(3), dp(3));
            row.addView(tiles.get(i), params);
        }
    }

    private TextView tile(String name, int color, Effects.Preset preset) {
        TextView view = text(name, 14);
        view.setBackgroundColor(color);
        view.setShadowLayer(4, 0, 1, Color.BLACK);
        view.setOnClickListener(v -> {
            picker.pick(preset);
            dialog.dismiss();
        });
        return view;
    }

    private TextView text(String value, int size) {
        TextView view = new TextView(activity);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(Color.WHITE);
        view.setGravity(Gravity.CENTER);
        return view;
    }

    private int dp(int value) {
        return (int) (value * activity.getResources().getDisplayMetrics().density + 0.5f);
    }
}
