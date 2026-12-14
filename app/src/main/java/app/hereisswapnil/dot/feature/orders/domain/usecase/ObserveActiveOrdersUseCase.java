package app.hereisswapnil.dot.feature.orders.domain.usecase;

import java.util.List;

import app.hereisswapnil.dot.feature.orders.domain.model.DeliveryOrder;
import app.hereisswapnil.dot.feature.orders.domain.repository.OrdersRepository;

/**
 * Use-case: observe active delivery orders reactively.
 */
public final class ObserveActiveOrdersUseCase {

    private final OrdersRepository repository;
    private OrdersRepository.Listener activeListener;

    public ObserveActiveOrdersUseCase(OrdersRepository repository) {
        this.repository = repository;
    }

    public void execute(OrdersRepository.Listener listener) {
        if (activeListener != null && activeListener != listener) {
            repository.removeListener(activeListener);
        }
        activeListener = listener;
        repository.addListener(listener);
        if (listener != null) {
            List<DeliveryOrder> current = repository.getActiveOrders();
            listener.onOrdersChanged(current);
        }
    }

    public void cancel() {
        if (activeListener != null) {
            repository.removeListener(activeListener);
            activeListener = null;
        }
    }
}
