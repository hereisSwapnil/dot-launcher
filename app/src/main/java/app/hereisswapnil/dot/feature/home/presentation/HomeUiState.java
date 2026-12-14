package app.hereisswapnil.dot.feature.home.presentation;

import java.util.Collections;
import java.util.List;

import app.hereisswapnil.dot.feature.home.domain.model.HomeFavorite;
import app.hereisswapnil.dot.feature.home.domain.model.IconPage;

/**
 * Immutable UI state snapshot for the home screen.
 */
public final class HomeUiState {

    public final List<HomeFavorite> favorites;
    public final List<String>       dockEntries;
    public final List<IconPage>     pages;
    public final int     fgColor;
    public final int     bgColor;
    public final int     gravity;
    public final float   scale;
    public final boolean isLoading;
    public final String  errorMessage;

    private HomeUiState(Builder b) {
        this.favorites    = Collections.unmodifiableList(b.favorites);
        this.dockEntries  = Collections.unmodifiableList(b.dockEntries);
        this.pages        = Collections.unmodifiableList(b.pages);
        this.fgColor      = b.fgColor;
        this.bgColor      = b.bgColor;
        this.gravity      = b.gravity;
        this.scale        = b.scale;
        this.isLoading    = b.isLoading;
        this.errorMessage = b.errorMessage;
    }

    public static final class Builder {
        List<HomeFavorite> favorites    = Collections.emptyList();
        List<String>       dockEntries  = Collections.emptyList();
        List<IconPage>     pages        = Collections.emptyList();
        int                fgColor      = 0xFFEEEEEE;
        int                bgColor      = 0x00000000;
        int                gravity      = android.view.Gravity.START;
        float              scale        = 1f;
        boolean            isLoading    = false;
        String             errorMessage = null;

        public Builder favorites(List<HomeFavorite> favorites) {
            this.favorites = favorites != null ? favorites : Collections.emptyList();
            return this;
        }
        public Builder dockEntries(List<String> dockEntries) {
            this.dockEntries = dockEntries != null ? dockEntries : Collections.emptyList();
            return this;
        }
        public Builder pages(List<IconPage> pages) {
            this.pages = pages != null ? pages : Collections.emptyList();
            return this;
        }
        public Builder fgColor(int color)       { this.fgColor      = color;   return this; }
        public Builder bgColor(int color)       { this.bgColor      = color;   return this; }
        public Builder gravity(int gravity)     { this.gravity      = gravity; return this; }
        public Builder scale(float scale)       { this.scale        = scale;   return this; }
        public Builder isLoading(boolean v)     { this.isLoading    = v;       return this; }
        public Builder errorMessage(String msg) { this.errorMessage = msg;     return this; }

        public HomeUiState build() { return new HomeUiState(this); }
    }

    public Builder toBuilder() {
        return new Builder()
                .favorites(favorites)
                .dockEntries(dockEntries)
                .pages(pages)
                .fgColor(fgColor)
                .bgColor(bgColor)
                .gravity(gravity)
                .scale(scale)
                .isLoading(isLoading)
                .errorMessage(errorMessage);
    }

    public HomeUiState withFavorites(List<HomeFavorite> newFavorites) {
        return toBuilder().favorites(newFavorites).build();
    }

    @Override
    public String toString() {
        return "HomeUiState{favorites=" + favorites.size()
                + ", dock=" + dockEntries.size()
                + ", pages=" + pages.size()
                + ", fgColor=" + Integer.toHexString(fgColor) + "}";
    }
}
