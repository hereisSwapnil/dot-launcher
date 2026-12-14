package app.hereisswapnil.dot.feature.orders.domain.repository;

import java.util.List;

import app.hereisswapnil.dot.feature.orders.domain.model.DeliveryOrder;

/**
 * Contract for observing live delivery orders.
 */
public interface OrdersRepository {

    interface Listener {
        void onOrdersChanged(List<DeliveryOrder> orders);
    }

    void addListener(Listener listener);
    void removeListener(Listener listener);

    List<DeliveryOrder> getActiveOrders();
    void dismissOrdersForPackage(String pkg);
}
