package app.hereisswapnil.dot.core.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * Minimalist, theme-matched bottom-sheet dialog for enabling optional launcher permissions.
 */
public final class SetupPromptDialog {

    public static final class Item {
        public final String   title;
        public final String   subtitle;
        public final String   actionLabel;
        public final Runnable onClick;

        public Item(String title, String subtitle, String actionLabel, Runnable onClick) {
            this.title       = title;
            this.subtitle    = subtitle;
            this.actionLabel = actionLabel;
            this.onClick     = onClick;
        }
    }

    private SetupPromptDialog() {}

    public static Dialog show(Context context,
                              int fgColor,
                              int bgColor,
                              boolean lightBg,
                              List<Item> items,
                              String dismissLabel,
                              Runnable onItemSelected,
                              Runnable onDismissForever) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        int surface = surfaceColor(bgColor, lightBg);
        int border  = blendAlpha(fgColor, lightBg ? 0x22 : 0x26);
        int muted   = blendAlpha(fgColor, 0x99);
        int divider = blendAlpha(fgColor, 0x1A);
        int pillBg  = blendAlpha(fgColor, 0x18);
        int ripple  = blendAlpha(fgColor, 0x24);

        LinearLayout wrapper = new LinearLayout(context);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.setGravity(Gravity.BOTTOM);
        int outerH = dp(context, 14);
        int outerB = dp(context, 28);
        wrapper.setPadding(outerH, dp(context, 24), outerH, outerB);
        wrapper.setOnClickListener(v -> {
            dialog.dismiss();
            if (onDismissForever != null) onDismissForever.run();
        });

        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true);
        card.setPadding(dp(context, 22), dp(context, 22), dp(context, 22), dp(context, 14));

        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(surface);
        cardBg.setCornerRadius(dp(context, 24));
        cardBg.setStroke(dp(context, 1), border);
        card.setBackground(cardBg);

        TextView title = new TextView(context);
        title.setText("Finish Dot setup");
        title.setTextColor(fgColor);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        card.addView(title);

        TextView subtitle = new TextView(context);
        subtitle.setText("Enable only the capabilities you want to use");
        subtitle.setTextColor(muted);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        subtitle.setPadding(0, dp(context, 4), 0, dp(context, 14));
        card.addView(subtitle);

        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);

        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            if (i > 0) {
                View div = new View(context);
                div.setBackgroundColor(divider);
                list.addView(div, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(context, 1))));
            }
            list.addView(buildRow(context, item, fgColor, muted, pillBg, ripple, dialog, onItemSelected));
        }

        scroll.addView(list);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        card.addView(scroll, scrollLp);

        LinearLayout footer = new LinearLayout(context);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.END);
        footer.setPadding(0, dp(context, 10), 0, 0);

        TextView skip = new TextView(context);
        skip.setText(dismissLabel != null ? dismissLabel : "Not now");
        skip.setTextColor(muted);
        skip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        skip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        skip.setPadding(dp(context, 14), dp(context, 10), dp(context, 14), dp(context, 10));
        skip.setBackground(pillRipple(Color.TRANSPARENT, ripple, dp(context, 12)));
        skip.setOnClickListener(v -> {
            dialog.dismiss();
            if (onDismissForever != null) onDismissForever.run();
        });
        footer.addView(skip);
        card.addView(footer);

        wrapper.addView(card, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        dialog.setContentView(wrapper);
        dialog.setCancelable(true);
        dialog.setCanceledOnTouchOutside(true);
        dialog.setOnCancelListener(d -> {
            if (onDismissForever != null) onDismissForever.run();
        });

        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
            w.setDimAmount(0.65f);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }

        dialog.show();
        return dialog;
    }

    private static View buildRow(Context context,
                                 Item item,
                                 int fgColor,
                                 int muted,
                                 int pillBg,
                                 int ripple,
                                 Dialog dialog,
                                 Runnable onItemSelected) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(context, 4), dp(context, 13), dp(context, 4), dp(context, 13));
        row.setBackground(pillRipple(Color.TRANSPARENT, ripple, dp(context, 14)));

        LinearLayout textCol = new LinearLayout(context);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setPadding(0, 0, dp(context, 12), 0);

        TextView t = new TextView(context);
        t.setText(item.title);
        t.setTextColor(fgColor);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        textCol.addView(t);

        TextView sub = new TextView(context);
        sub.setText(item.subtitle);
        sub.setTextColor(muted);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        sub.setPadding(0, dp(context, 2), 0, 0);
        textCol.addView(sub);

        row.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView pill = new TextView(context);
        pill.setText(item.actionLabel);
        pill.setTextColor(fgColor);
        pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        pill.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        pill.setPadding(dp(context, 13), dp(context, 6), dp(context, 13), dp(context, 6));

        GradientDrawable pillDrawable = new GradientDrawable();
        pillDrawable.setColor(pillBg);
        pillDrawable.setCornerRadius(dp(context, 999));
        pill.setBackground(pillDrawable);
        row.addView(pill);

        row.setOnClickListener(v -> {
            if (onItemSelected != null) onItemSelected.run();
            dialog.dismiss();
            if (item.onClick != null) item.onClick.run();
        });
        return row;
    }

    private static RippleDrawable pillRipple(int fillColor, int rippleColor, int radiusPx) {
        GradientDrawable content = new GradientDrawable();
        content.setColor(fillColor);
        content.setCornerRadius(radiusPx);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(radiusPx);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    private static int surfaceColor(int bgColor, boolean lightBg) {
        if (lightBg) return Color.WHITE;
        int r = Math.min(255, Color.red(bgColor) + 20);
        int g = Math.min(255, Color.green(bgColor) + 20);
        int b = Math.min(255, Color.blue(bgColor) + 20);
        return Color.rgb(r, g, b);
    }

    private static int blendAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    private static int dp(Context context, float v) {
        return Math.round(v * context.getResources().getDisplayMetrics().density);
    }
}
