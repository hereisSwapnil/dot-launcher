package app.hereisswapnil.dot.feature.orders.presentation;

import java.util.Collections;
import java.util.List;

import app.hereisswapnil.dot.feature.orders.domain.model.DeliveryOrder;
import app.hereisswapnil.dot.feature.orders.domain.repository.OrdersRepository;
import app.hereisswapnil.dot.feature.orders.domain.usecase.ObserveActiveOrdersUseCase;

/**
 * ViewModel for delivery-order tracking.
 *
 * <p>Owns the {@link OrdersUiState} and bridges the reactive
 * {@link ObserveActiveOrdersUseCase} to the {@link OrderTrackerWidget}.
 */
public final class OrdersViewModel implements OrdersRepository.Listener {

    // ── Observer ──────────────────────────────────────────────────────

    public interface Observer {
        void onOrdersChanged(OrdersUiState state);
    }

    // ── Ui state ──────────────────────────────────────────────────────

    public static final class OrdersUiState {
        public final List<DeliveryOrder> orders;
        public final int fgColor;
        public final float scale;

        public OrdersUiState(List<DeliveryOrder> orders, int fgColor, float scale) {
            this.orders  = Collections.unmodifiableList(orders);
            this.fgColor = fgColor;
            this.scale   = scale;
        }

        public boolean hasOrders() { return !orders.isEmpty(); }
    }

    // ── State ─────────────────────────────────────────────────────────

    private final ObserveActiveOrdersUseCase observeOrders;
    private final OrdersRepository           repository;
    private OrdersUiState currentState;
    private Observer      observer;

    private int   fgColor = 0xFFEEEEEE;
    private float scale   = 1f;

    // ── Construction ──────────────────────────────────────────────────

    public OrdersViewModel(OrdersRepository repository) {
        this.repository    = repository;
        this.observeOrders = new ObserveActiveOrdersUseCase(repository);
        this.currentState  = new OrdersUiState(Collections.emptyList(), fgColor, scale);
    }

    // ── Lifecycle ─────────────────────────────────────────────────────

    public void setObserver(Observer observer) {
        this.observer = observer;
        observeOrders.execute(this);
    }

    public void destroy() {
        observeOrders.cancel();
        observer = null;
    }

    // ── Commands ──────────────────────────────────────────────────────

    public void applyTheme(int fgColor, float scale) {
        this.fgColor = fgColor;
        this.scale   = scale;
        emit(new OrdersUiState(currentState.orders, fgColor, scale));
    }

    public OrdersUiState getState() { return currentState; }

    // ── OrdersRepository.Listener ─────────────────────────────────────

    @Override
    public void onOrdersChanged(List<DeliveryOrder> orders) {
        emit(new OrdersUiState(orders, fgColor, scale));
    }

    // ── Internal ──────────────────────────────────────────────────────

    private void emit(OrdersUiState state) {
        this.currentState = state;
        if (observer != null) observer.onOrdersChanged(state);
    }
}
