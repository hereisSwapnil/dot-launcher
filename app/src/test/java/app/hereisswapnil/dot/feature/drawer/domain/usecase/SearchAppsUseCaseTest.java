package app.hereisswapnil.dot.feature.drawer.domain.usecase;

import static app.hereisswapnil.dot.feature.drawer.domain.usecase.SearchAppsUseCase.scoreLabels;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SearchAppsUseCaseTest {
    @Test public void renamedAppMatchesBothNames() {
        assertEquals(0, scoreLabels("chat", "chat", "Chat", "WhatsApp"));
        assertTrue(scoreLabels("whatsapp", "whatsapp", "Chat", "WhatsApp") >= 0);
    }

    @Test public void visibleExactRanksBeforeOriginalExactThenPrefix() {
        int exact = scoreLabels("chat", "chat", "Chat", "Messages");
        int original = scoreLabels("chat", "chat", "Messages", "Chat");
        int prefix = scoreLabels("chat", "chat", "ChatGPT", "ChatGPT");
        assertTrue(exact < original && original < prefix);
    }

    @Test public void originalNameSupportsTyposAndCompactSearch() {
        assertTrue(scoreLabels("wahtsapp", "wahtsapp", "Chat", "WhatsApp") >= 0);
        assertTrue(scoreLabels("googlemaps", "googlemaps", "Drive", "Google Maps") >= 0);
    }

    @Test public void unmatchedNamesStayExcluded() {
        assertEquals(-1, scoreLabels("camera", "camera", "Chat", "WhatsApp"));
    }
}
