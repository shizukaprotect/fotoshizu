// Copyright (C) 2026 shizukaprotect
// SPDX-License-Identifier: GPL-3.0-only
package com.shizukaprotect.fotoshizu;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.Switch;
import android.widget.TextView;

/** MediaShizu'nun koyu temasındaki renkler ve parçalar. */
final class Ui {
    static final int BG = 0xFF0B0D12, PANEL = 0xFF161A22, WELL = 0xFF0D1016, INK = 0xFFF0F2F7, MUTED = 0xFF98A1B2, LINE = 0xFF282E3A;
    static final int ACCENT = 0xFF8F82FF, ON_ACCENT = 0xFF0D0B1E, EDGE = 0xFF4A4480, TINT = 0xFF252142, SOFT = 0xFFB3AAFF;
    static final int GOOD = 0xFF3DDC97, BAD = 0xFFFF7D8D;
    static final int FILL = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private static Typeface regular, bold;

    final Context context;
    private final float density;

    Ui(Context context) {
        this.context = context;
        density = context.getResources().getDisplayMetrics().density;
        if (regular == null) {
            regular = font(400, Typeface.DEFAULT);
            bold = font(700, Typeface.DEFAULT_BOLD);
        }
    }

    private Typeface font(int weight, Typeface fallback) {
        Typeface font = new Typeface.Builder(context.getAssets(), "dmsans.ttf")
            .setFontVariationSettings("'wght' " + weight).setWeight(weight).build();
        return font == null ? fallback : font;
    }

    int dp(float value) { return Math.round(value * density); }

    GradientDrawable box(int fill, int stroke, float radius) {
        GradientDrawable box = new GradientDrawable();
        box.setColor(fill);
        box.setCornerRadius(dp(radius));
        if (stroke != 0) box.setStroke(dp(1), stroke);
        return box;
    }

    TextView text(String value, float size, int color, boolean strong) {
        TextView text = new TextView(context);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        text.setTypeface(strong ? bold : regular);
        return text;
    }

    Button button(String label, int fill, int stroke, int ink, View.OnClickListener action) {
        Button button = new Button(context) {
            /** Verilen yükseklik en az yüksekliktir: büyük yazı boyutunda ikinci satır kesilmesin. */
            @Override protected void onMeasure(int width, int height) {
                super.onMeasure(width, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                boolean fixed = MeasureSpec.getMode(height) == MeasureSpec.EXACTLY;
                if (fixed && getMeasuredHeight() < MeasureSpec.getSize(height)) super.onMeasure(width, height);
            }
        };
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(16);
        button.setTextColor(ink);
        button.setTypeface(bold);
        button.setStateListAnimator(null);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setMinHeight(dp(48));
        button.setPadding(dp(16), 0, dp(16), 0);
        button.setBackground(press(box(fill, stroke, 14), 14));
        button.setOnClickListener(action);
        return button;
    }

    Drawable press(Drawable content, float radius) {
        return new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), content, box(0xFFFFFFFF, 0, radius));
    }

    LinearLayout row() {
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    LinearLayout column() {
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    LinearLayout panel(int padding) {
        LinearLayout panel = column();
        panel.setBackground(box(PANEL, LINE, 18));
        panel.setPadding(dp(padding), dp(padding), dp(padding), dp(padding));
        panel.setClipToOutline(true);
        return panel;
    }

    /** İki satırlık başlık ve açıklama. */
    LinearLayout label(String title, String note) {
        LinearLayout label = column();
        label.addView(text(title, 16, INK, true));
        label.addView(text(note, 14, MUTED, false));
        return label;
    }

    View line() {
        View line = new View(context);
        line.setBackgroundColor(LINE);
        line.setLayoutParams(new LinearLayout.LayoutParams(FILL, dp(1)));
        return line;
    }

    Switch toggle(String description, boolean checked) {
        Switch toggle = new Switch(context);
        toggle.setContentDescription(description);
        toggle.setShowText(false);
        toggle.setMinHeight(dp(48));
        toggle.setSwitchMinWidth(dp(60));
        toggle.setThumbDrawable(states(knob(ON_ACCENT), knob(MUTED)));
        toggle.setTrackDrawable(states(track(ACCENT, ACCENT), track(WELL, EDGE)));
        toggle.setChecked(checked);
        return toggle;
    }

    /** Birkaç seçenekten biri. Ekran okuyucu bunu radyo düğmesi olarak, seçili olup olmadığıyla okur. */
    static void choice(View view, boolean picked) {
        view.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(RadioButton.class.getName());
                info.setCheckable(true);
                info.setChecked(picked);
            }
        });
    }

    private Drawable knob(int color) {
        GradientDrawable knob = new GradientDrawable();
        knob.setShape(GradientDrawable.OVAL);
        knob.setColor(color);
        knob.setSize(dp(20), dp(20));
        return new InsetDrawable(knob, dp(5));
    }

    private Drawable track(int fill, int stroke) {
        GradientDrawable track = box(fill, stroke, 15);
        track.setSize(dp(60), dp(30));
        return track;
    }

    private static Drawable states(Drawable on, Drawable off) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[] {android.R.attr.state_checked}, on);
        states.addState(new int[0], off);
        return states;
    }

    ImageView cover(int size, float radius) {
        ImageView cover = new ImageView(context);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cover.setBackgroundColor(TINT);
        cover.setLayoutParams(new LinearLayout.LayoutParams(dp(size), dp(size)));
        cover.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(radius));
            }
        });
        cover.setClipToOutline(true);
        return cover;
    }

    static void show(ImageView view, Bitmap bitmap) { if (bitmap != null) view.setImageBitmap(bitmap); }

    LinearLayout.LayoutParams size(int width, int height, float weight, int left, int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(width, height, weight);
        params.leftMargin = dp(left);
        params.topMargin = dp(top);
        return params;
    }
}
