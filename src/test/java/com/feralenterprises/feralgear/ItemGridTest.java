package com.feralenterprises.feralgear;

import java.awt.event.MouseEvent;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.feralenterprises.feralgear.TestAccounts.*;
import static com.feralenterprises.feralgear.Session.*;

public class ItemGridTest
{
    private static ItemGrid grid(View view)
    {
        Ui ui = new Ui(DATA, (action, value) -> {}, id -> null, id -> id == 385 ? "Shark" : null);
        ItemGrid grid = new ItemGrid(ui, view);
        grid.setSize(Art.INSIDE, 252);
        return grid;
    }

    /** Where the game centres each worn slot, in reading order, and the columns of the bag. */
    private static final int[][] SLOTS = {null, {95, 18}, null, {54, 57}, {95, 57}, {136, 57}, {39, 96}, {95, 96}, {151, 96}, null,
        {95, 136}, null, {39, 176}, {95, 176}, {151, 176}};

    private static String hover(ItemGrid grid, int cell)
    {
        if (grid.ids.length != 15) return hover(grid, 14 + cell % 4 * 42 + 18, cell / 4 * 36 + 18);
        return SLOTS[cell] == null ? hover(grid, 10, 10) : hover(grid, SLOTS[cell][0], SLOTS[cell][1]);
    }

    private static String hover(ItemGrid grid, int x, int y)
    {
        return grid.getToolTipText(new MouseEvent(grid, MouseEvent.MOUSE_MOVED, 0, 0, x, y, 0, false));
    }

    @Test public void kitRestoresHolesDuplicatesAndQuantitiesAfterRestart()
    {
        Memory memory = new Memory();
        Session s = new Session(DATA, memory);
        Account a = new Account(levels(99), Set.of(), false, true, Map.of(),
            Map.of(385,2,556,500), Map.of(861,1,892,100), 1, true,
            new int[][]{{0,385,1},{12,556,500},{27,385,1}}, new int[][]{{3,861,1},{13,892,100}});
        s.observe("demo", a, true, 1);
        s.act(Action.SAVE, "");
        Session restart = new Session(DATA, memory);
        View v = restart.observe("demo", a, true, 2);
        ItemGrid g = grid(v);
        g.inventory(Profile.items(v.saved.pack), v.saved.packSlots);
        assertEquals(28,g.ids.length);
        assertEquals(385,g.ids[0]);
        assertEquals(0,g.ids[1]);
        assertEquals(500,g.counts[12]);
        assertEquals(385,g.ids[27]);
        assertTrue(hover(g,0).contains("Shark"));
        assertTrue(hover(g,1).contains("empty"));
        ItemGrid worn = grid(v);
        assertTrue(worn.savedEquipment(v.saved).isEmpty());
        assertEquals(861,worn.ids[6]);
        assertEquals(892,worn.ids[5]);
        assertEquals(100,worn.counts[5]);
        assertTrue(hover(worn,6).contains("Defence"));
        assertTrue(hover(worn,5).contains("100"));
        assertNull(hover(worn,0));
        assertNull(restart.observe("other", a, true, 3).saved.packSlots);
    }

    private static void press(ItemGrid grid, int button, int from, int to)
    {
        int held = button == MouseEvent.BUTTON1 ? MouseEvent.BUTTON1_DOWN_MASK : MouseEvent.BUTTON3_DOWN_MASK;
        grid.dispatchEvent(new MouseEvent(grid, MouseEvent.MOUSE_PRESSED, 0, held, SLOTS[from][0], SLOTS[from][1], 1, false, button));
        grid.dispatchEvent(new MouseEvent(grid, MouseEvent.MOUSE_RELEASED, 0, 0, SLOTS[to][0], SLOTS[to][1], 1, false, button));
    }

    @Test public void aClickOnAnItemOpensItsWikiPage()
    {
        java.util.function.Consumer<String> browser = Wiki.browser;
        java.util.List<String> opened = new java.util.ArrayList<>();
        Wiki.browser = opened::add;
        try
        {
            ItemGrid g = grid(new Session(DATA, new Memory()).observe("owner", player(90, 4151, 861), true, 1));
            g.equip(Catalog.Slot.WEAPON, 4151, 1);
            press(g, MouseEvent.BUTTON1, 6, 6);
            assertEquals(java.util.List.of("https://oldschool.runescape.wiki/w/Special:Lookup?type=item&id=4151&name=Abyssal+whip"), opened);
            press(g, MouseEvent.BUTTON3, 6, 6);
            press(g, MouseEvent.BUTTON1, 6, 7);
            press(g, MouseEvent.BUTTON1, 7, 7);
            assertEquals("not for the other button, a drag or an empty slot", 1, opened.size());
        }
        finally
        {
            Wiki.browser = browser;
        }
    }

    @Test public void progressUsesConfirmedQuantitiesOnceAndResetsForStrips()
    {
        Session s = new Session(DATA, new Memory());
        Account live = new Account(levels(90), Set.of(), true, true, stock(385, 385, 556),
            Map.of(385, 2, 556, 79), stock(861), 1, true);
        ItemGrid g = grid(s.observe("owner", live, true, 1));
        g.equip(Catalog.Slot.WEAPON, 861, 1);
        g.equip(Catalog.Slot.HEAD, 24271, 1);
        assertEquals(2, g.used());
        assertEquals(1, g.wornCount());
        assertTrue(hover(g, 6).contains("Worn"));
        Map<Integer, Integer> items = new LinkedHashMap<>();
        items.put(556, 80);
        items.put(385, 4);
        g.inventory(items, null);
        assertEquals(5, g.used());
        assertFalse(g.packed(0));
        assertTrue(g.packed(1));
        assertTrue(g.packed(2));
        assertFalse(g.packed(3));
        assertFalse(g.packed(4));
        assertTrue(hover(g, 1).contains("Packed"));
        g.switches(items);
        assertFalse(g.packed(1));
    }

    @Test public void unconfirmedContainersDoNotShowChecks()
    {
        Session s = new Session(DATA, new Memory());
        Account waiting = new Account(levels(90), Set.of(), false, true, stock(385),
            stock(385), stock(861), 1, true, null, null, false, false);
        ItemGrid g = grid(s.observe("owner", waiting, true, 1));
        g.equip(Catalog.Slot.WEAPON, 861, 1);
        assertEquals(0, g.wornCount());
        g.inventory(stock(385), null);
        assertFalse(g.packed(0));
    }

    @Test public void suppliesKeepStacksAndReportOverflow()
    {
        ItemGrid g = grid(new Session(DATA,new Memory()).observe("demo",player(80,385),true,1));
        Map<Integer,Integer> values = new LinkedHashMap<>();
        values.put(556,500);
        values.put(2434,3);
        values.put(385,25);
        assertEquals(Map.of(385,1),g.inventory(values,null));
        assertEquals(500,g.counts[0]);
        assertEquals(3,Arrays.stream(g.ids).filter(id -> id == 2434).count());
        assertEquals(24,Arrays.stream(g.ids).filter(id -> id == 385).count());
        assertTrue(hover(g,5).contains("Short 1"));
        assertTrue(hover(g,27).contains("Short 23"));
    }

    @Test public void theBagAlwaysShowsAll28Slots()
    {
        ItemGrid g = grid(new Session(DATA,new Memory()).observe("demo",player(80,385,556),true,1));
        Map<Integer,Integer> values = new LinkedHashMap<>();
        values.put(556, 80);
        values.put(385, 5);
        assertTrue(g.inventory(values, null).isEmpty());
        assertArrayEquals(new int[]{556, 385, 385, 385, 385, 385, 0}, Arrays.copyOf(g.ids, 7));
        assertEquals(28, g.ids.length);
        assertEquals(6, g.used());
        assertEquals(80, g.counts[0]);
        assertEquals(252, g.heightFor(Art.INSIDE));
        assertTrue(hover(g, 6).contains("empty"));
        assertArrayEquals("one shark is all there is", new String[]{"Empty slot", "No more food in your bank"}, g.say(6));
        g.inventory(Map.of(), null);
        assertEquals(0, g.used());
        assertEquals(252, g.heightFor(Art.INSIDE));
        assertNull("beside the bag is not a slot", hover(g, 5, 18));
        assertNull(hover(g, 500, 18));
    }

    @Test public void theInfoLineSaysWhereAnItemIsAndWhatIsWrong()
    {
        Account a = new Account(levels(90), Set.of(), false, true, Map.of(4151,1,385,3),
            Map.of(385,1), Map.of(861,1), 1, true, new int[][]{{5,385,1}}, new int[][]{{3,861,1}});
        ItemGrid g = grid(new Session(DATA,new Memory()).observe("demo",a,true,1));
        g.equip(Catalog.Slot.WEAPON, 861, 1);
        assertEquals("Weapon. On", g.say(6)[1]);
        assertEquals(Ui.GREEN, g.signal(6));
        g.view(new Session(DATA,new Memory()).observe("demo",a,true,1));
        g.equip(Catalog.Slot.WEAPON, 4151, 1);
        assertEquals("Weapon. In bank", g.say(6)[1]);
        assertNull("still to do needs no colour", g.signal(6));
        assertEquals(6, g.nextGear());
        g.view(new Session(DATA,new Memory()).observe("demo",a,true,1));
        g.equip(Catalog.Slot.HEAD, 24271, 1);
        assertEquals(Ui.AMBER, g.signal(1));
        g.inventory(Map.of(385,3), null);
        assertEquals("In your bag", g.say(0)[1]);
        // A saved bag also checks positions: something in the wrong place gets two arrows, an empty slot is just not packed yet.
        g.inventory(Map.of(385,2), new int[][]{{0,385,1},{5,556,1}});
        assertNull(g.signal(0));
        assertEquals("a missing rune", Ui.AMBER, g.signal(5));
        assertEquals(0, g.extraCount());
        g.inventory(Map.of(385,1), new int[][]{{0,385,1}});
        assertEquals("Should be empty", g.say(5)[0]);
        assertEquals(Ui.AMBER, g.signal(5));
    }

    @Test public void theRowsNothingNeedsAreCountedAsRoom()
    {
        Account a = new Account(levels(90), Set.of(), false, true, Map.of(385,30), Map.of(385,1), Map.of(), 1, true,
            new int[][]{{27,385,1}}, new int[0][]);
        ItemGrid g = grid(new Session(DATA,new Memory()).observe("demo",a,true,1));
        g.inventory(Map.of(385,9), null);
        assertEquals(19, g.free());
        g.inventory(Map.of(385,28), null);
        assertEquals(0, g.free());
        // A saved bag with something in the way is not empty there.
        g.inventory(Map.of(385,1), new int[][]{{0,385,1}});
        assertEquals(0, g.free());
        g.plain(true);
        assertEquals("a picture of what is on now marks nothing", 27, g.free());
        assertNull(g.signal(27));
        assertEquals("", g.brief(0));
        g.plain(false);
        g.view(new Session(DATA,new Memory()).observe("demo",a,true,1));
        assertEquals("only a bag has room", 0, g.free());
    }

    @Test public void onlyChangedCellsAnimateAndProgressLightsUp()
    {
        long[] now = {1000000000L};
        Ui ui = new Ui(DATA, (action, value) -> {}, id -> null, id -> null);
        ui.motion.clock = () -> now[0];
        ui.motion.staged = true;
        Session s = new Session(DATA, new Memory());
        ItemGrid g = new ItemGrid(ui, s.observe("a", player(90, 4151, 861), true, 1));
        g.setSize(Art.INSIDE, ItemGrid.DOLL);
        g.equip(Catalog.Slot.WEAPON, 4151, 1);
        g.equip(Catalog.Slot.HEAD, 24271, 1);
        g.settle();
        g.enter();
        for (int i = 0; i < 60; i++) { now[0] += 16666667L; ui.motion.tick(); }
        assertEquals(1, g.arrived(6), 0);
        g.view(s.act(Action.SELECT, "Zulrah"));
        g.equip(Catalog.Slot.WEAPON, 861, 1);
        g.equip(Catalog.Slot.HEAD, 24271, 1);
        g.settle();
        g.enter();
        assertEquals("the new weapon drops in", 0, g.arrived(6), 0);
        assertEquals("the helmet stays", 1, g.arrived(1), 0);
        assertEquals("an empty slot stays", 1, g.arrived(4), 0);
        for (int i = 0; i < 60; i++) { now[0] += 16666667L; ui.motion.tick(); }
        assertEquals(1, g.arrived(6), 0);
    }

    @Test public void malformedSlotDataCannotChangeTotalsOrReusePositions()
    {
        Profile p = new Profile("demo");
        Profile.Setup setup = p.current();
        p.setups.put(p.selected,setup);
        setup.pack = new int[][]{{385,2}};
        for (int[][] invalid : new int[][][]{{{1,385,1}},{{1,385,1},{1,385,1}},{{28,385,2}}})
        {
            setup.packSlots = invalid;
            assertThrows(java.io.IOException.class, () -> Profile.decode(JSON,"demo",p.encode(JSON),DATA));
        }
        setup.packSlots = null;
        assertNull(readLegacy(p).current().packSlots);
    }

    private static Profile readLegacy(Profile p)
    {
        try { return Profile.decode(JSON,"demo",p.encode(JSON),DATA); }
        catch (java.io.IOException ex) { throw new AssertionError(ex); }
    }

    @Test public void savedBagChecksExactPositionsWhilePlannerCountsQuantities()
    {
        Account a = new Account(levels(90), Set.of(), false, true, Map.of(),
            Map.of(385,2,556,80), Map.of(), 1, true,
            new int[][]{{1,385,1},{9,556,80},{27,385,1}}, new int[0][]);
        ItemGrid g = grid(new Session(DATA,new Memory()).observe("demo",a,true,1));
        g.inventory(a.pack, new int[][]{{0,385,1},{9,556,79},{27,385,1}});
        assertEquals(1, g.packedCount());
        assertFalse(g.packed(0));
        assertFalse(g.packed(9));
        assertTrue(g.packed(27));
        assertEquals(1, g.extraCount());
        assertTrue(hover(g,1).contains("should be empty"));
        assertTrue(hover(g,9).contains("In this slot x 80"));
        g.inventory(a.pack, a.packSlots);
        assertEquals(3, g.packedCount());
        assertEquals(0, g.extraCount());
        g.inventory(a.pack, null);
        assertFalse(g.comparingSlots());
        assertEquals(3, g.packedCount());
    }

    @Test public void aLaterCorrectDuplicateKeepsItsCheckWhenTheFirstIsMissing()
    {
        Account a = new Account(levels(90), Set.of(), false, true, Map.of(),
            stock(385), Map.of(), 1, true, new int[][]{{1,385,1}}, new int[0][]);
        ItemGrid g = grid(new Session(DATA,new Memory()).observe("demo",a,true,1));
        g.inventory(stock(385,385), new int[][]{{0,385,1},{1,385,1}});
        assertTrue(hover(g,0).contains("Short 1"));
        assertTrue(hover(g,1).contains("Packed"));
        assertFalse(hover(g,1).contains("Short"));
    }
}
