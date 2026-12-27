package app.hereisswapnil.dot.feature.home.data;

import static org.junit.Assert.*;
import org.junit.Test;
import java.util.*;
import java.lang.reflect.Proxy;
import android.content.SharedPreferences;
import app.hereisswapnil.dot.feature.home.domain.model.IconPage;
import app.hereisswapnil.dot.feature.home.presentation.LayoutEdits;

public class LayoutProfilesTest {
    private final Map<String,Object> values = new HashMap<>();
    private int saves;

    private SharedPreferences prefs() {
        return (SharedPreferences) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class[]{SharedPreferences.class},(obj,m,args) -> {
            switch (m.getName()) {
                case "getAll": return new HashMap<>(values);
                case "getInt":
                case "getString": return values.getOrDefault(args[0],args[1]);
                case "edit": return Proxy.newProxyInstance(getClass().getClassLoader(),
                        new Class[]{SharedPreferences.Editor.class}, (ed,method,a) -> {
                    if (method.getName().equals("apply")) saves++;
                    else if (method.getName().equals("remove")) values.remove(a[0]);
                    else values.put((String)a[0],a[1]);
                    return ed;
                });
                default: throw new AssertionError(m);
            }
        });
    }

    @Test public void scheduleBoundaries() {
        assertEquals(0,LayoutProfiles.atHour(8));
        assertEquals(1,LayoutProfiles.atHour(9));
        assertEquals(1,LayoutProfiles.atHour(17));
        assertEquals(2,LayoutProfiles.atHour(18));
        assertEquals(0,LayoutProfiles.atHour(0));
    }

    @Test public void switchingKeepsEditsAndSharedPreferencesSeparate() {
        values.put("favs","chat");
        values.put("confirm:chat",true);
        LayoutProfiles.switchTo(prefs(),1);
        assertEquals("chat",values.get("favs"));
        values.put("favs","mail");
        values.put("theme",2);
        values.remove("confirm:chat");
        LayoutProfiles.switchTo(prefs(),0);
        assertEquals("chat",values.get("favs"));
        assertEquals(2,values.get("theme"));
        assertEquals(true,values.get("confirm:chat"));
        LayoutProfiles.switchTo(prefs(),1);
        assertEquals("mail",values.get("favs"));
        assertFalse(values.containsKey("confirm:chat"));
    }

    @Test public void fullDestinationDoesNotRemoveSource() {
        List<IconPage> pages = List.of(new IconPage("0","A",List.of("item")),
                new IconPage("1","B",Collections.nCopies(24,"other")));
        assertThrows(IllegalArgumentException.class,() ->
                LayoutEdits.membership(pages,"item",new boolean[]{false,true}));
        assertEquals(List.of("item"),pages.get(0).appKeys);
        assertEquals(0,saves);
    }

    @Test public void moveAndUndoAreOneWriteEach() {
        values.put("icons","item");
        List<IconPage> pages = List.of(new IconPage("0","A",List.of("item")),
                new IconPage("1","B",List.of()));
        LayoutEdits edit = LayoutEdits.membership(pages,"item",new boolean[]{false,true});
        assertTrue(edit.apply(prefs(),false));
        assertEquals(1,saves);
        assertEquals("item",values.get("icons:1"));
        assertTrue(edit.apply(prefs(),true));
        assertEquals("item",values.get("icons"));
        assertEquals(2,saves);
    }

    @Test public void conflictingUndoDoesNotOverwriteAnotherEdit() {
        values.put("dock","a");
        LayoutEdits edit = new LayoutEdits().change("dock",List.of("a"),List.of("b"));
        assertTrue(edit.apply(prefs(),false));
        values.put("dock","c");
        assertFalse(edit.apply(prefs(),true));
        assertEquals("c",values.get("dock"));
    }
}
