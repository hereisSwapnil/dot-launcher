package app.hereisswapnil.dot.feature.orders.data.repository;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import app.hereisswapnil.dot.feature.orders.data.datasource.OrdersDataSource;
import app.hereisswapnil.dot.feature.orders.domain.model.DeliveryOrder;
import app.hereisswapnil.dot.feature.orders.domain.repository.OrdersRepository;

/**
 * Repository implementation backed by {@link OrdersDataSource}.
 */
public final class OrdersRepositoryImpl implements OrdersRepository, OrdersDataSource.Observer {

    private final OrdersDataSource dataSource;
    private final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<>();

    public OrdersRepositoryImpl(OrdersDataSource dataSource) {
        this.dataSource = dataSource;
        this.dataSource.addObserver(this);
    }

    @Override
    public void addListener(Listener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    @Override
    public void removeListener(Listener listener) {
        listeners.remove(listener);
    }

    @Override
    public List<DeliveryOrder> getActiveOrders() {
        return dataSource.getSnapshot();
    }

    @Override
    public void dismissOrdersForPackage(String pkg) {
        if (pkg != null) dataSource.dismissPackage(pkg);
    }

    @Override
    public void onOrdersUpdated(List<DeliveryOrder> orders) {
        for (Listener l : listeners) l.onOrdersChanged(orders);
    }
}
