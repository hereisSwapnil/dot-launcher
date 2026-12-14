package app.hereisswapnil.dot.feature.orders.data.datasource;

import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import app.hereisswapnil.dot.feature.orders.domain.model.DeliveryOrder;

/**
 * In-memory live store of active delivery orders.
 *
 * <p>Fed by {@link app.hereisswapnil.dot.feature.orders.data.service.OrdersListenerService}
 * and observed by {@link app.hereisswapnil.dot.feature.orders.data.repository.OrdersRepositoryImpl}.
 */
public final class OrdersDataSource {

    public interface Observer {
        void onOrdersUpdated(List<DeliveryOrder> orders);
    }

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<String, DeliveryOrder> live = new LinkedHashMap<>();
    private final CopyOnWriteArrayList<Observer> observers = new CopyOnWriteArrayList<>();

    public void addObserver(Observer observer) {
        if (observer != null && !observers.contains(observer)) {
            observers.add(observer);
        }
    }

    public void removeObserver(Observer observer) {
        observers.remove(observer);
    }

    public synchronized List<DeliveryOrder> getSnapshot() {
        return new ArrayList<>(live.values());
    }

    public synchronized void put(String notificationKey, DeliveryOrder order) {
        live.put(notificationKey, order);
        notifyObservers(new ArrayList<>(live.values()));
    }

    public synchronized void remove(String notificationKey) {
        if (live.remove(notificationKey) != null) {
            notifyObservers(new ArrayList<>(live.values()));
        }
    }

    public synchronized void dismissPackage(String pkg) {
        boolean removed = live.entrySet().removeIf(e -> pkg.equals(e.getValue().pkg));
        if (removed) notifyObservers(new ArrayList<>(live.values()));
    }

    public synchronized void clear() {
        live.clear();
        notifyObservers(new ArrayList<>());
    }

    private void notifyObservers(List<DeliveryOrder> snapshot) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            for (Observer o : observers) o.onOrdersUpdated(snapshot);
        } else {
            main.post(() -> {
                for (Observer o : observers) o.onOrdersUpdated(snapshot);
            });
        }
    }
}
