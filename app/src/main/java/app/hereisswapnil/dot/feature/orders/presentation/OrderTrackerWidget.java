package app.hereisswapnil.dot.feature.orders.presentation;

import android.app.ActivityOptions;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import app.hereisswapnil.dot.core.ui.HomeWidget;
import app.hereisswapnil.dot.feature.orders.domain.model.DeliveryOrder;

/**
 * Widget that renders ambient delivery countdown rings on the home canvas.
 */
public class OrderTrackerWidget implements HomeWidget {
    private final Context      context;
    private final LinearLayout container;

    private int   fgColor  = 0xFFEEEEEE;
    private float scale    = 1f;
    private int   gravity  = Gravity.START;
    private boolean wallShadow = false;
    private List<DeliveryOrder> currentOrders = Collections.emptyList();

    public OrderTrackerWidget(Context context) {
        this.context   = context;
        this.container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
    }

    @Override public View    getView()   { return container; }
    @Override public void    onResume()  { render(); }
    @Override public void    onPause()   {}
    @Override public void    onDestroy() {}
    @Override public boolean isVisible() { return !currentOrders.isEmpty(); }

    public void setWallShadow(boolean wallShadow) {
        this.wallShadow = wallShadow;
    }

    @Override
    public void applyTheme(int fgColor, int bgColor, int gravity, float scale) {
        this.fgColor = fgColor;
        this.scale   = scale;
        this.gravity = gravity;
        render();
    }

    public void update(List<DeliveryOrder> orders) {
        this.currentOrders = orders != null ? orders : Collections.emptyList();
        render();
    }

    private void render() {
        container.removeAllViews();
        List<DeliveryOrder> orders = new ArrayList<>(currentOrders);
        container.setPadding(0, orders.isEmpty() ? 0 : dp(20), 0, 0);
        if (orders.isEmpty()) return;

        container.setGravity(gravity);
        orders.sort((a, b) ->
                Integer.compare(a.mins < 0 ? 999 : a.mins, b.mins < 0 ? 999 : b.mins));

        if (orders.size() == 1) {
            renderSingle(orders.get(0));
        } else {
            renderMulti(orders);
        }
    }

    private void details(View view, DeliveryOrder order) {
        String time = android.text.format.DateFormat.getTimeFormat(context).format(new java.util.Date(order.updated));
        view.setContentDescription("Order updated at " + time + (order.mins >= 0 ? ", " + order.mins + " minutes" : ""));
        view.setOnLongClickListener(v -> {
            var sheet = new app.hereisswapnil.dot.core.ui.DotSheet(context,"Updated at " + time);
            sheet.note("Hide this app’s orders until the next notification update?");
            sheet.action("Hide orders",() -> app.hereisswapnil.dot.DotApp.from(context)
                    .ordersDataSource.dismissPackage(order.pkg));
            sheet.show();
            return true;
        });
    }

    private void renderSingle(DeliveryOrder o) {
        LinearLayout row = new LinearLayout(context);
        row.setGravity(gravity | Gravity.CENTER_VERTICAL);
        details(row,o);
        row.setOnClickListener(v -> openOrder(o));
        row.addView(makeRing(o, 72));

        if (o.mins >= 0) {
            TextView mins = new TextView(context);
            mins.setText(o.mins + " min");
            mins.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28 * scale);
            mins.setTextColor(fgColor);
            if (wallShadow) mins.setShadowLayer(6, 0, 2, 0x99000000);
            mins.setPadding(dp(16), 0, 0, 0);
            row.addView(mins);
        }
        container.addView(row);
    }

    private void renderMulti(List<DeliveryOrder> orders) {
        LinearLayout row = new LinearLayout(context);
        row.setGravity(gravity);
        for (int i = 0; i < orders.size(); i++) {
            DeliveryOrder o = orders.get(i);
            LinearLayout col = new LinearLayout(context);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            col.addView(makeRing(o, 56));

            TextView mins = new TextView(context);
            mins.setText(o.mins >= 0 ? o.mins + "m" : " ");
            mins.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15 * scale);
            mins.setTextColor(fgColor);
            if (wallShadow) mins.setShadowLayer(6, 0, 2, 0x99000000);
            mins.setGravity(Gravity.CENTER);
            mins.setPadding(0, dp(6), 0, 0);
            mins.setAlpha(i == 0 ? 1f : 0.7f);
            col.addView(mins);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.leftMargin = dp(18);
            details(col,o);
            col.setOnClickListener(v -> openOrder(o));
            row.addView(col, lp);
        }
        container.addView(row);
    }

    private OrderRingView makeRing(DeliveryOrder o, int sizeDp) {
        Drawable icon = iconFor(o);
        OrderRingView ring = new OrderRingView(context, icon, o.progress, fgColor);
        if (icon == null && o.pkg != null) {
            int dot = o.pkg.lastIndexOf('.');
            if (dot >= 0 && dot + 1 < o.pkg.length()) {
                ring.setLetter(o.pkg.substring(dot + 1, dot + 2).toUpperCase(java.util.Locale.ROOT));
            } else if (!o.pkg.isEmpty()) {
                ring.setLetter(o.pkg.substring(0, 1).toUpperCase(java.util.Locale.ROOT));
            }
        }
        ring.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        return ring;
    }

    private void openOrder(DeliveryOrder o) {
        try {
            ActivityOptions ao = ActivityOptions.makeBasic();
            if (android.os.Build.VERSION.SDK_INT >= 34) {
                ao.setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
            }
            o.open.send(context, 0, null, null, null, null, ao.toBundle());
        } catch (Exception e) {
            Intent i = context.getPackageManager().getLaunchIntentForPackage(o.pkg);
            if (i != null) context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
    }

    private Drawable iconFor(DeliveryOrder o) {
        try {
            return context.getPackageManager().getApplicationIcon(o.pkg).mutate();
        } catch (Exception e) {
            return null;
        }
    }

    private int dp(int v) {
        return Math.round(v * context.getResources().getDisplayMetrics().density);
    }
}
