package app.hereisswapnil.dot.feature.home.presentation;

import org.junit.Test;
import java.util.List;
import static org.junit.Assert.assertEquals;

public class ReorderDragTest {
    @Test public void previewAgreesWithSavedOrderForEveryPairIncludingRowChanges() {
        List<String> keys = List.of("a","b","c","d","e","f","g","h");
        for (int from = 0; from < keys.size(); from++) {
            for (int to = 0; to < keys.size(); to++) {
                List<String> saved = ReorderDrag.moved(keys, keys.get(from), keys.get(to));
                for (int i = 0; i < keys.size(); i++) {
                    assertEquals(keys.get(i), saved.get(ReorderDrag.slotFor(i, from, to)));
                }
            }
        }
    }

    @Test public void unavailableProfilesArePreserved() {
        List<String> keys = List.of("personal","work","mail");
        assertEquals(List.of("work","mail","personal"), ReorderDrag.moved(keys, "personal", "mail"));
        assertEquals(keys, ReorderDrag.moved(keys, "absent", "mail"));
        assertEquals(keys, ReorderDrag.moved(keys, "mail", "absent"));
    }
}
