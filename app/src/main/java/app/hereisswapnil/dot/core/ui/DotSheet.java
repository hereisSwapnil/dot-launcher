package app.hereisswapnil.dot.core.ui;

import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import app.hereisswapnil.dot.DotApp;
import app.hereisswapnil.dot.R;

/** A compact, scrollable action surface using the launcher's current colours. */
public final class DotSheet extends Dialog {
    private final LinearLayout content;
    private final int fg, bg, width, columns;
    private LinearLayout tiles;
    private int tileCount;

    public DotSheet(Context context, String heading) {
        this(context,heading,true);
    }

    /** Use false when the body has its own scrolling list. */
    public DotSheet(Context context, String heading, boolean scrollBody) {
        super(context,android.R.style.Theme_DeviceDefault_Dialog_NoActionBar);
        var theme = DotApp.from(context).settingsRepository.getAppearance();
        fg = theme.fgColor;
        bg = mix(theme.bgColor,fg,.075f);
        Window window = getWindow();
        window.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setDimAmount(.55f);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        width = Math.min(dp(480),context.getSystemService(WindowManager.class)
                .getCurrentWindowMetrics().getBounds().width());
        columns = Math.min(4,Math.max(2,(int)((width-dp(52))/dp(78*context.getResources().getConfiguration().fontScale))));
        LinearLayout surface = new LinearLayout(context);
        surface.setOrientation(LinearLayout.VERTICAL);
        surface.setBackground(shape(bg,26));
        surface.setPadding(dp(14),dp(10),dp(14),dp(18));
        LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text(heading,21);
        title.setAccessibilityHeading(true);
        title.setPadding(dp(10),0,0,0);
        header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        ImageButton close = new ImageButton(context);
        close.setImageResource(R.drawable.action_close);
        close.setColorFilter(fg);
        close.setContentDescription(context.getString(R.string.close_pages));
        close.setBackground(ripple(Color.TRANSPARENT));
        close.setOnClickListener(v -> cancel());
        header.addView(close,dp(48),dp(48));
        surface.addView(header,-1,-2);

        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0,dp(6),0,0);
        if (scrollBody) {
            ScrollView scroll = new ScrollView(context);
            scroll.addView(content,-1,-2);
            surface.addView(scroll,new LinearLayout.LayoutParams(-1,-2,1));
        } else {
            surface.addView(content,new LinearLayout.LayoutParams(-1,-2,1));
        }
        LinearLayout outer = new LinearLayout(context);
        outer.setPadding(dp(10),dp(8),dp(10),dp(12));
        outer.addView(surface,-1,-2);
        setContentView(outer);
        setCanceledOnTouchOutside(true);
        outer.setOnClickListener(v -> cancel());
        surface.setClickable(true);
    }

    @Override public void show() {
        super.show();
        getWindow().setLayout(width,WindowManager.LayoutParams.WRAP_CONTENT);
    }

    public static int mix(int base,int ink,float amount) {
        return Color.rgb(Math.round(Color.red(base)*(1-amount)+Color.red(ink)*amount),
                Math.round(Color.green(base)*(1-amount)+Color.green(ink)*amount),
                Math.round(Color.blue(base)*(1-amount)+Color.blue(ink)*amount));
    }

    private int dp(float n) { return Math.round(n*getContext().getResources().getDisplayMetrics().density); }

    private GradientDrawable shape(int color,int radius) {
        GradientDrawable fill = new GradientDrawable();
        fill.setColor(color);
        fill.setCornerRadius(dp(radius));
        return fill;
    }

    private RippleDrawable ripple(int color) {
        return new RippleDrawable(ColorStateList.valueOf((fg & 0xffffff) | 0x28000000),shape(color,16),shape(fg,16));
    }

    public TextView text(String label,int size) {
        TextView t = new TextView(getContext());
        t.setText(label);
        t.setTextColor(fg);
        t.setTextSize(size);
        return t;
    }

    public void add(View view) {
        tiles = null;
        content.addView(view,-1,-2);
    }

    public void note(String message) {
        TextView t = text(message,15);
        t.setPadding(dp(10),dp(4),dp(10),dp(12));
        t.setAlpha(.78f);
        add(t);
    }

    public EditText field(String value,String hint) {
        EditText edit = new EditText(getContext());
        edit.setTextColor(fg);
        edit.setHintTextColor(mix(bg,fg,.65f));
        edit.setSingleLine();
        edit.setHint(hint);
        edit.setText(value);
        edit.setSelectAllOnFocus(true);
        edit.setBackground(shape(mix(bg,fg,.08f),14));
        edit.setPadding(dp(16),dp(13),dp(16),dp(13));
        add(edit);
        return edit;
    }

    public void tile(int icon,String label,Runnable task) {
        if (tiles == null || tileCount == columns) {
            LinearLayout row = new LinearLayout(getContext());
            row.setWeightSum(columns);
            add(row);
            tiles = row;
            tileCount = 0;
        }
        TextView action = text(label,13);
        action.setGravity(Gravity.CENTER);
        action.setPadding(dp(2),dp(14),dp(2),dp(14));
        var glyph = getContext().getDrawable(icon).mutate();
        glyph.setTint(fg);
        action.setCompoundDrawablesWithIntrinsicBounds(null,glyph,null,null);
        action.setCompoundDrawablePadding(dp(9));
        action.setBackground(ripple(mix(bg,fg,.055f)));
        action.setOnClickListener(v -> { dismiss(); task.run(); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,-1,1);
        lp.setMargins(dp(3),dp(3),dp(3),dp(3));
        tiles.addView(action,lp);
        tileCount++;
    }

    public TextView action(String label,Runnable task) {
        TextView action = text(label,16);
        action.setMinimumHeight(dp(50));
        action.setGravity(Gravity.CENTER_VERTICAL);
        action.setPadding(dp(12),dp(8),dp(12),dp(8));
        action.setBackground(ripple(Color.TRANSPARENT));
        action.setOnClickListener(v -> { dismiss(); task.run(); });
        add(action);
        return action;
    }

    public void primary(String label,Runnable task) {
        TextView button = action(label,task);
        button.setGravity(Gravity.CENTER);
        button.setTextColor(bg);
        button.setBackground(ripple(fg));
        ((LinearLayout.LayoutParams)button.getLayoutParams()).topMargin = dp(10);
        button.setOnClickListener(v -> task.run());
    }

    public android.widget.CheckBox check(String label,boolean checked) {
        var cb = checkRow();
        cb.setText(label);
        cb.setChecked(checked);
        add(cb);
        return cb;
    }

    public android.widget.CheckBox checkRow() {
        android.widget.CheckBox cb = new android.widget.CheckBox(getContext());
        cb.setTextColor(fg);
        cb.setButtonTintList(ColorStateList.valueOf(fg));
        cb.setMinHeight(dp(50));
        cb.setPadding(dp(8),0,dp(6),0);
        return cb;
    }
}
