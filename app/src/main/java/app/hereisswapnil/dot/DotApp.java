package app.hereisswapnil.dot;

import android.app.Application;
import android.content.Context;

import app.hereisswapnil.dot.core.di.AppContainer;

/**
 * Application entry point owning the process-wide {@link AppContainer}.
 */
public class DotApp extends Application {

    private AppContainer container;

    @Override
    public void onCreate() {
        super.onCreate();
        container = new AppContainer(this);
    }

    public AppContainer getContainer() {
        if (container == null) {
            container = new AppContainer(this);
        }
        return container;
    }

    public static AppContainer from(Context context) {
        return ((DotApp) context.getApplicationContext()).getContainer();
    }
}
