package org.weboard.ime;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Colors and native view defaults shared by the launcher pages. */
final class SettingsViews {
    private final Context context;
    final int background, surface, ink, muted, accent, accentSoft;
    private final int border;

    SettingsViews(Context context, boolean dark) {
        this.context = context;
        background = dark ? 0xff1b1d22 : 0xfff0f1f4;
        surface = dark ? 0xff24272e : 0xfffafafc;
        ink = dark ? 0xffeceef4 : 0xff25272d;
        muted = dark ? 0xffb0b5c2 : 0xff5d626e;
        accent = context.getColor(dark ? R.color.weboard_slate_accent : R.color.weboard_light_accent);
        accentSoft = dark ? 0xff344039 : 0xffe2ead8;
        border = dark ? 0xff3b404b : 0xffdadde5;
    }

    void section(LinearLayout container, String title) {
        TextView section = text(title, 13, accent);
        section.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        section.setPadding(dp(5), dp(17), 0, dp(8));
        container.addView(section);
    }

    LinearLayout card() {
        LinearLayout card = column();
        card.setPadding(dp(17), dp(16), dp(17), dp(16));
        card.setBackground(shape(surface, 22));
        return card;
    }

    LinearLayout preferenceRow(String title, String detail, String symbol, Runnable action) {
        LinearLayout line = row();
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setMinimumHeight(dp(64));
        line.setPadding(symbol == null ? 0 : dp(15), dp(10), symbol == null ? 0 : dp(14), dp(10));
        if (symbol != null) {
            TextView icon = text(symbol, 18, accent);
            icon.setGravity(Gravity.CENTER);
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            icon.setBackground(shape(accentSoft, 12));
            LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(36), dp(36));
            iconParams.setMarginEnd(dp(13));
            line.addView(icon, iconParams);
        }
        LinearLayout words = column();
        TextView label = text(title, 16, ink);
        label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        words.addView(label);
        TextView description = text(detail, 13, muted);
        description.setPadding(0, dp(3), dp(6), 0);
        words.addView(description);
        line.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView arrow = text("›", 22, muted);
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        line.addView(arrow);
        line.setContentDescription(title + ", " + detail);
        line.setFocusable(true);
        line.setForeground(new RippleDrawable(ColorStateList.valueOf((accent & 0x00ffffff) | 0x20000000),
                null, shape(Color.WHITE, 12)));
        line.setOnClickListener(view -> action.run());
        return line;
    }

    void divider(LinearLayout container, int inset) {
        View line = new View(context);
        line.setBackgroundColor(border);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        params.setMarginStart(dp(inset));
        container.addView(line, params);
    }

    void addParagraph(LinearLayout container, String value) {
        TextView paragraph = text(value, 14, muted);
        paragraph.setLineSpacing(dp(2), 1f);
        paragraph.setPadding(0, dp(8), 0, dp(7));
        container.addView(paragraph);
    }

    Button button(String title, Runnable action) {
        Button button = new Button(context);
        button.setText(title);
        button.setTextSize(13);
        button.setTextColor(accent);
        button.setAllCaps(false);
        button.setMinHeight(dp(48));
        button.setMinimumHeight(dp(48));
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setPadding(dp(9), dp(6), dp(9), dp(6));
        button.setBackground(shape(accentSoft, 18));
        button.setStateListAnimator(null);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        params.setMargins(0, dp(5), 0, dp(5));
        button.setLayoutParams(params);
        button.setOnClickListener(view -> action.run());
        return button;
    }

    EditText editText(String hint) {
        EditText edit = new EditText(context);
        edit.setHint(hint);
        edit.setTextColor(ink);
        edit.setHintTextColor(muted);
        edit.setTextSize(15);
        edit.setPadding(dp(13), dp(10), dp(13), dp(10));
        GradientDrawable field = shape(background, 13);
        field.setStroke(dp(1), border);
        edit.setBackground(field);
        return edit;
    }

    TextView text(String value, int size, int color) {
        TextView text = new TextView(context);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        return text;
    }

    LinearLayout column() {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    LinearLayout row() {
        return new LinearLayout(context);
    }

    GradientDrawable shape(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    int dp(float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    LinearLayout.LayoutParams cardParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(10);
        return params;
    }

    LinearLayout.LayoutParams fieldParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, dp(5), 0, dp(5));
        return params;
    }

    LinearLayout.LayoutParams weightedButton() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(48), 1);
        params.setMargins(dp(3), 0, dp(3), 0);
        return params;
    }
}
