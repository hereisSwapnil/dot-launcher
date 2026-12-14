package app.hereisswapnil.dot.core.di;

import android.content.Context;

import java.util.Arrays;

import app.hereisswapnil.dot.core.action.ActionExecutor;
import app.hereisswapnil.dot.core.config.ConfigManager;
import app.hereisswapnil.dot.core.config.PresetRegistry;
import app.hereisswapnil.dot.core.platform.ActionExecutorImpl;
import app.hereisswapnil.dot.feature.audio.data.config.AudioConfigSection;
import app.hereisswapnil.dot.feature.audio.data.repository.AudioRepositoryImpl;
import app.hereisswapnil.dot.feature.audio.domain.repository.AudioRepository;
import app.hereisswapnil.dot.feature.audio.presentation.AudioViewModel;
import app.hereisswapnil.dot.feature.drawer.data.config.DrawerConfigSection;
import app.hereisswapnil.dot.feature.drawer.data.datasource.AppsLocalDataSource;
import app.hereisswapnil.dot.feature.drawer.data.repository.AppRepositoryImpl;
import app.hereisswapnil.dot.feature.drawer.domain.repository.AppRepository;
import app.hereisswapnil.dot.feature.drawer.domain.usecase.SearchAppsUseCase;
import app.hereisswapnil.dot.feature.drawer.presentation.DrawerViewModel;
import app.hereisswapnil.dot.feature.gestures.data.config.GesturesConfigSection;
import app.hereisswapnil.dot.feature.gestures.data.datasource.GestureCatalog;
import app.hereisswapnil.dot.feature.gestures.data.datasource.GestureLocalDataSource;
import app.hereisswapnil.dot.feature.gestures.data.repository.GestureRepositoryImpl;
import app.hereisswapnil.dot.feature.gestures.domain.repository.GestureRepository;
import app.hereisswapnil.dot.feature.gestures.presentation.GestureViewModel;
import app.hereisswapnil.dot.feature.home.data.config.FavoritesConfigSection;
import app.hereisswapnil.dot.feature.home.data.datasource.HomeLocalDataSource;
import app.hereisswapnil.dot.feature.home.data.repository.HomeRepositoryImpl;
import app.hereisswapnil.dot.feature.home.domain.repository.HomeRepository;
import app.hereisswapnil.dot.feature.home.presentation.HomeViewModel;
import app.hereisswapnil.dot.feature.orders.data.config.OrdersConfigSection;
import app.hereisswapnil.dot.feature.orders.data.datasource.DeliveryAppRegistry;
import app.hereisswapnil.dot.feature.orders.data.datasource.OrdersDataSource;
import app.hereisswapnil.dot.feature.orders.data.repository.OrdersRepositoryImpl;
import app.hereisswapnil.dot.feature.orders.data.service.OrdersListenerService;
import app.hereisswapnil.dot.feature.orders.domain.repository.OrdersRepository;
import app.hereisswapnil.dot.feature.orders.presentation.OrdersViewModel;
import app.hereisswapnil.dot.feature.settings.data.config.AppearanceConfigSection;
import app.hereisswapnil.dot.feature.settings.data.repository.SettingsRepositoryImpl;
import app.hereisswapnil.dot.feature.settings.domain.repository.SettingsRepository;
import app.hereisswapnil.dot.feature.settings.presentation.SettingsViewModel;
import app.hereisswapnil.dot.feature.wellbeing.data.config.WellbeingConfigSection;
import app.hereisswapnil.dot.feature.wellbeing.data.repository.WellbeingRepositoryImpl;
import app.hereisswapnil.dot.feature.wellbeing.domain.repository.WellbeingRepository;
import app.hereisswapnil.dot.feature.wellbeing.presentation.WellbeingViewModel;

/**
 * Manual dependency injection container (zero external DI libraries).
 */
public final class AppContainer {

    public final PresetRegistry      presetRegistry;
    public final GestureCatalog      gestureCatalog;
    public final DeliveryAppRegistry deliveryAppRegistry;
    public final ActionExecutor      actionExecutor;
    public final ConfigManager       configManager;
    public final HomeRepository      homeRepository;
    public final AppRepository       appRepository;
    public final GestureRepository   gestureRepository;
    public final SettingsRepository  settingsRepository;
    public final OrdersDataSource    ordersDataSource;
    public final OrdersRepository    ordersRepository;
    public final WellbeingRepository wellbeingRepository;
    public final AudioRepository     audioRepository;

    public AppContainer(Context context) {
        Context appContext = context.getApplicationContext();

        this.presetRegistry      = new PresetRegistry(appContext);
        this.gestureCatalog      = new GestureCatalog(appContext);
        this.deliveryAppRegistry = new DeliveryAppRegistry(appContext);
        this.actionExecutor      = new ActionExecutorImpl(appContext);
        this.configManager       = new ConfigManager(Arrays.asList(
                new AppearanceConfigSection(presetRegistry),
                new GesturesConfigSection(gestureCatalog),
                new FavoritesConfigSection(),
                new DrawerConfigSection(),
                new WellbeingConfigSection(presetRegistry),
                new AudioConfigSection(presetRegistry),
                new OrdersConfigSection(deliveryAppRegistry)
        ));

        this.homeRepository      = new HomeRepositoryImpl(new HomeLocalDataSource(appContext));
        this.appRepository       = new AppRepositoryImpl(appContext, new AppsLocalDataSource(appContext));
        this.gestureRepository   = new GestureRepositoryImpl(new GestureLocalDataSource(appContext), gestureCatalog);
        this.settingsRepository  = new SettingsRepositoryImpl(appContext, configManager, presetRegistry);
        this.ordersDataSource    = new OrdersDataSource();
        this.ordersRepository    = new OrdersRepositoryImpl(ordersDataSource);
        this.wellbeingRepository = new WellbeingRepositoryImpl(appContext, presetRegistry);
        this.audioRepository     = new AudioRepositoryImpl(appContext, presetRegistry);

        OrdersListenerService.attachDataSource(ordersDataSource);
    }

    public HomeViewModel createHomeViewModel() {
        return new HomeViewModel(homeRepository);
    }

    public DrawerViewModel createDrawerViewModel() {
        return new DrawerViewModel(appRepository, new SearchAppsUseCase());
    }

    public GestureViewModel createGestureViewModel(ActionExecutor.HostCallbacks host) {
        return new GestureViewModel(gestureRepository, actionExecutor, host);
    }

    public OrdersViewModel createOrdersViewModel() {
        return new OrdersViewModel(ordersRepository);
    }

    public SettingsViewModel createSettingsViewModel() {
        return new SettingsViewModel(settingsRepository);
    }

    public WellbeingViewModel createWellbeingViewModel() {
        return new WellbeingViewModel(wellbeingRepository);
    }

    public AudioViewModel createAudioViewModel() {
        return new AudioViewModel(audioRepository);
    }
}
