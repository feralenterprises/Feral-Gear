package com.feralenterprises.feralgear;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.client.plugins.banktags.tabs.Layout;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.feralenterprises.feralgear.Catalog.Slot.*;
import static com.feralenterprises.feralgear.TestAccounts.*;

public class BankViewsTest
{
    private static final class Port implements BankViews.Port
    {
        String active = "my potions";
        Layout layout;
        int opens, closes, releases;
        @Override public String active() { return active; }
        @Override public void open(Layout filter, boolean prep) { layout = filter; active = filter.getTag(); opens++; }
        @Override public void close() { active = null; closes++; }
        @Override public void release(String tag) { assertEquals(layout.getTag(), tag); releases++; }
    }

    @Test public void bankTagsOffDoesNotAffectPlanningOrInvokeTheService()
    {
        Session.View view = new Session(DATA, new Memory()).observe("a", player(80, 4151, 12695), false, 10);
        assertNotNull(view.plan);
        assertEquals(Set.of(12695), view.bankIds(true));
        BankViews views = new BankViews(null);
        views.toggle(false, false, view);
        views.sync(false, view);
        views.clear(false);
    }

    @Test public void theBankTitleNamesTheTabAndKeepsTheValue()
    {
        Port port = new Port();
        BankViews views = new BankViews(port);
        Session.View view = new Session(DATA, new Memory()).observe("a", player(80, 4151, 12695), true, 1);
        assertEquals("The Bank", views.title("The Bank"));
        views.toggle(true, false, view);
        String raw = "Tag tab <col=ff0000>" + port.active + "</col>";
        assertEquals("Best in Bank (GE: 33.9M) (HA: 1.45M)", views.title(raw + " (GE: 33.9M) (HA: 1.45M)"));
        views.toggle(true, true, view);
        assertEquals("Pre-Pot", views.title("Tag tab <col=ff0000>" + port.active + "</col>"));
        assertEquals("Tag tab <col=ff0000>slayer</col>", views.title("Tag tab <col=ff0000>slayer</col>"));
        assertNull(views.title(null));
        views.clear(true);
        assertEquals(raw, views.title(raw));
    }

    @Test public void aSavedLoadoutReplacesTheSuggestionsEvenWhenAllOfItIsWorn()
    {
        Port port = new Port();
        BankViews views = new BankViews(port);
        Memory store = new Memory();
        Session session = new Session(DATA, store);
        // Only a shark is in the bank: whip and fury worn, a bow and sharks in the bag.
        Account carrying = new Account(levels(99), Set.of(), true, true, stock(1333, 12695, 385), stock(861, 385, 385, 20754),
            stock(4151, 6585, 2550), 1, true, new int[][]{{0,861,1},{1,385,1},{2,20754,1},{3,385,1}},
            new int[][]{{2,6585,1},{3,4151,1},{12,2550,1}});
        Session.View before = session.observe("a", carrying, true, 1);
        assertNull(before.loadout);
        views.toggle(true, false, before);
        assertEquals(0, port.layout.count(6585));

        Session.View saved = session.act(Session.Action.SAVE, "");
        views.sync(true, saved);
        assertTrue("the open tab changes straight away", views.active(false));
        Layout shown = port.layout;
        assertEquals("worn weapon", 4151, shown.getItemAtPos(16));
        assertEquals("worn neck", 6585, shown.getItemAtPos(9));
        assertEquals("a ring without planner stats keeps its slot", 2550, shown.getItemAtPos(34));
        assertEquals("switch weapon", 861, shown.getItemAtPos(20));
        assertEquals("bag below", 385, shown.getItemAtPos(40));
        assertEquals(20754, shown.getItemAtPos(41));
        assertEquals("one tile per item", 1, shown.count(385));
        assertEquals("no suggestions mixed in", 0, shown.count(1333));
        assertEquals("Saved Loadout", views.title("Tag tab <col=ff0000>" + port.active + "</col>"));

        views.sync(true, session.act(Session.Action.SUGGESTED, ""));
        assertEquals(0, port.layout.count(6585));
        assertEquals("Best in Bank", views.title("Tag tab <col=ff0000>" + port.active + "</col>"));
        Session again = new Session(DATA, store);
        assertNull("the choice is remembered", again.observe("a", carrying, true, 2).loadout);
        assertNotNull(again.act(Session.Action.MINE, "").loadout);
        assertNull("another boss has no loadout", again.act(Session.Action.SELECT, "Vorkath").loadout);
    }

    @Test public void onlyActiveOwnedFiltersAreClosed()
    {
        Port port = new Port();
        BankViews views = new BankViews(port);
        Session.View view = new Session(DATA, new Memory()).observe("a", player(80, 4151, 12695), true, 1);
        views.toggle(true, true, view);
        assertTrue(views.active(true));
        assertEquals(1, port.layout.count(12695));
        views.toggle(true, false, view);
        assertEquals(1, port.closes);
        views.toggle(true, false, view);
        assertEquals(2, port.closes);
        views.toggle(true, true, view);
        port.active = "player tag";
        views.clear(true);
        assertEquals("player tag", port.active);
        assertEquals(3, port.releases);
        assertEquals(2, port.closes);
    }

    @Test public void staleItemsRefreshAndOffReleasesRegistration()
    {
        Port port = new Port();
        BankViews views = new BankViews(port);
        Session.View view = new Session(DATA, new Memory()).observe("a", player(80, 4151), true, 1);
        views.toggle(true, false, view);
        Session.View updated = new Session(DATA, new Memory()).observe("a", player(80, 1333), true, 1);
        views.sync(true, updated);
        assertEquals(1, port.layout.count(1333));
        assertEquals(0, port.layout.count(4151));
        views.sync(false, updated);
        assertEquals(2, port.releases);
        assertEquals(1, port.closes);
    }

    @Test public void activePrePotTabDoesNotReopenWhenEncounterChanges()
    {
        Port port = new Port();
        BankViews views = new BankViews(port);
        Account account = HybridTest.kit();
        Session session = new Session(DATA, new Memory());
        session.observe("a", account, true, 1, RiskTest.prices(account));
        Session.View zulrah = session.act(Session.Action.SELECT, "Zulrah");
        views.toggle(true, true, zulrah);
        Layout initial = port.layout;

        views.sync(true, session.act(Session.Action.SELECT, "Scorpia"));
        views.sync(true, session.act(Session.Action.EXCLUDE, "2434"));
        views.sync(true, session.act(Session.Action.SELECT, "Zulrah"));

        assertTrue(views.active(true));
        assertSame(initial, port.layout);
        assertEquals(1, initial.count(2434));
        assertEquals(1, port.opens);
        assertEquals(0, port.closes);
        assertEquals(0, port.releases);
    }

    @Test public void bankGearMatchesTheEquipmentSilhouette()
    {
        Layout layout = new Layout("test", BankViews.equipmentPositions(
            Map.ofEntries(Map.entry(HEAD, 101), Map.entry(CAPE, 102), Map.entry(NECK, 103),
                Map.entry(AMMUNITION, 104), Map.entry(WEAPON, 105), Map.entry(BODY, 106),
                Map.entry(SHIELD, 107), Map.entry(LEGS, 108), Map.entry(HANDS, 109),
                Map.entry(FEET, 110), Map.entry(RING, 111)),
            new LinkedHashSet<>(List.of(202, 104, 201, 203)),
            Set.of(101,102,103,104,105,106,108,109,110,111,201,202)));
        int[][] expected = {{1,101},{8,102},{9,103},{10,104},{16,105},{17,106},
            {25,108},{32,109},{33,110},{34,111},{40,202},{41,201}};
        int[] cells = new int[42];
        java.util.Arrays.fill(cells, -1);
        for (int[] cell : expected) cells[cell[0]] = cell[1];
        assertArrayEquals(cells, layout.getLayout());
        assertEquals(1, layout.count(104));
        assertEquals(0, layout.count(107)); // Offhand absent from the bank; the row doesn't collapse.
        assertEquals(0, layout.count(203));
    }

    @Test public void suppliesStartImmediatelyBelowGearOrAtTopWhenAllGearIsWorn()
    {
        int[] cells = BankViews.equipmentPositions(Map.of(WEAPON, 4151), Set.of(385), Set.of(385));
        Layout layout = new Layout("test", cells);
        assertEquals(-1, layout.getItemAtPos(16));
        assertEquals(385, layout.getItemAtPos(0));
        assertArrayEquals(new int[]{385}, cells);
        Layout partial = new Layout("test", BankViews.equipmentPositions(
            Map.of(WEAPON, 4151), Set.of(385), Set.of(4151, 385)));
        assertEquals(4151, partial.getItemAtPos(16));
        assertEquals(385, partial.getItemAtPos(24));
        assertArrayEquals(new int[]{385}, BankViews.equipmentPositions(Map.of(), Set.of(385), Set.of(385)));
    }

    @Test public void crowdedRailKeepsEveryTabWithinTheScrollArea()
    {
        for (int slots = 1; slots <= 40; slots++)
            for (int count = 0; count <= slots; count++)
            {
                int pitch = BankRail.pitch(slots * 41, count);
                assertTrue(pitch >= 13 && pitch <= 41);
                assertTrue((count + 2) * pitch <= slots * 41);
            }
    }

    @Test public void unloadingBothFiltersNeverRequestsAnotherBankScript()
    {
        Session.View v = new Session(DATA,new Memory()).observe("a",player(80,4151,12695),true,1);
        class ScriptPort implements BankViews.Port
        {
            String active;
            int released, closes;
            boolean script;
            public String active() { assertFalse("Do not inspect the closing bank",script); return active; }
            public void open(Layout l, boolean prep) { assertFalse(script); active = l.getTag(); }
            public void close()
            {
                if (script) throw new AssertionError("scripts are not reentrant");
                closes++;
                active = null;
            }
            public void release(String key) { released++; }
        }
        ScriptPort port = new ScriptPort();
        BankViews views = new BankViews(port);
        for (int i = 0; i < 100; i++)
        {
            boolean prep = i % 2 == 0;
            views.toggle(true,prep,v);
            assertTrue(views.active(prep));
            port.script = true;
            if (i % 4 < 2) port.active = null; // Bank Tags gets WidgetClosed first
            views.unload();
            views.unload();
            assertEquals(i + 1,port.released);
            assertFalse(views.active(prep));
            assertTrue(views.prepHeadings().isEmpty());
            port.active = null;
            port.script = false;
        }
        assertEquals(0,port.closes);
        views.toggle(true,false,v);
        views.toggle(true,false,v);
        assertEquals(1,port.closes);
        assertEquals(101,port.released);
    }

    @Test public void publicationAfterBankVanishesDoesNotRequestLayout()
    {
        Port port = new Port();
        BankViews views = new BankViews(port);
        Session.View v = new Session(DATA,new Memory()).observe("a",player(80,4151,12695),true,1);
        views.toggle(true,false,v);
        views.sync(true,null);
        assertEquals(0,port.closes);
        assertEquals(1,port.releases);
        views.sync(true,v);
        assertEquals(1,port.opens);
    }
}
