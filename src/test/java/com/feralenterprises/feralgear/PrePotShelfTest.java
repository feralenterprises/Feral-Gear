package com.feralenterprises.feralgear;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.Test;
import static com.feralenterprises.feralgear.TestAccounts.*;
import static org.junit.Assert.*;

public class PrePotShelfTest
{
    @Test public void sameOwnedShelfForDifferentBossesAndModes()
    {
        Session session = new Session(DATA, new Memory());
        Session.View first = session.observe("a", player(99, 2552, 8013, 385, 12695, 2444, 3040, 22209, 2434, 1377, 4151), true, 1);
        Session.View scurrius = session.act(Session.Action.SELECT, "Scurrius");
        Session.View alternateBoss = session.act(Session.Action.SELECT, "King Black Dragon");
        Session.View alternateMode = session.act(Session.Action.DEFENSIVE, "");
        for (Session.View view : List.of(scurrius, alternateBoss, alternateMode))
        {
            assertArrayEquals(BankViews.positions(first, true), BankViews.positions(view, true));
            assertEquals(Set.of(2552, 8013, 385, 12695, 2444, 3040, 22209, 2434, 1377), view.bankIds(true));
        }
    }

    @Test public void wildernessExclusionsDoNotChangeTheBankRestockTab()
    {
        Account account = HybridTest.kit();
        Session session = new Session(DATA, new Memory());
        session.observe("a", account, true, 1, RiskTest.prices(account));
        Session.View ordinary = session.act(Session.Action.SELECT, "Zulrah");
        int[] stock = BankViews.positions(ordinary, true);
        assertTrue(ordinary.bankIds(true).contains(2434));

        session.act(Session.Action.SELECT, "Scorpia");
        Session.View wild = session.act(Session.Action.EXCLUDE, "2434");
        assertTrue(wild.wild);
        assertTrue(wild.risk.excluded(2434));
        assertFalse(wild.risk.eligible(null).stock.containsKey(2434));
        assertFalse(wild.supplies.pack.containsKey(2434));
        assertArrayEquals(stock, BankViews.positions(wild, true));

        Session.View back = session.act(Session.Action.SELECT, "Zulrah");
        assertArrayEquals(stock, BankViews.positions(back, true));
        assertEquals(ordinary.shelf.headings.stream().map(h -> h.label).collect(Collectors.toList()),
            wild.shelf.headings.stream().map(h -> h.label).collect(Collectors.toList()));
    }

    @Test public void headingsReserveFullRowsAndOnlyBankedStockAppears()
    {
        PrePotShelf shelf = new PrePotShelf(Map.of(2552, 2, 385, 50, 3040, 1, 2434, 15, 12695, 0, 4151, 1));
        assertEquals(List.of("Teleports", "Food & Overheal", "Magic Boosts", "Restoration"),
            shelf.headings.stream().map(h -> h.label).collect(Collectors.toList()));
        assertEquals(List.of(0, 2, 4, 6), shelf.headings.stream().map(h -> h.row).collect(Collectors.toList()));
        for (PrePotShelf.Heading h : shelf.headings)
        {
            int start = h.row * 8;
            for (int i = start; i < start + 8; i++) assertEquals(-1, shelf.cells[i]);
            assertTrue(shelf.cells[start + 8] > 0);
        }
        assertEquals(4L, Arrays.stream(shelf.cells).filter(id -> id > 0).count());
        assertEquals(0, new PrePotShelf(Map.of(4151, 1)).cells.length);
    }

    @Test public void theMasterScrollBookLeadsTheTeleports()
    {
        for (int book : new int[]{21389, 21387})
        {
            java.util.List<Integer> shown = Arrays.stream(new PrePotShelf(Map.of(book, 1, 2552, 1)).cells).filter(id -> id > 0).boxed()
                .collect(java.util.stream.Collectors.toList());
            assertEquals(java.util.List.of(book, 2552), shown);
        }
    }

    @Test public void bankedRecoilRingsAreOnTheShelf()
    {
        PrePotShelf shelf = new PrePotShelf(Map.of(2550, 12, 1377, 1));
        assertEquals("Special Preparation", shelf.headings.get(0).label);
        assertEquals(2550, shelf.cells[8]);
        assertFalse(new PrePotShelf(Map.of(1377, 1)).items.contains(2550));
    }

    @Test public void addedItemsLeadTheShelfAndSurviveARestart()
    {
        Memory store = new Memory();
        Session session = new Session(DATA, store);
        session.observe("a", player(99, 2550, 4151, 20754), true, 1);
        Session.View view = session.act(Session.Action.SHELF, "20754,4151");
        assertEquals("My Items", view.shelf.headings.get(0).label);
        assertEquals(Set.of(20754, 4151, 2550), view.bankIds(true));
        assertEquals("already on the shelf", 1, Arrays.stream(session.act(Session.Action.SHELF, "2550").shelf.cells)
            .filter(id -> id == 2550).count());

        Session again = new Session(DATA, store);
        assertTrue(again.observe("a", player(99, 4151), true, 2).shelf.items.contains(4151));
        assertTrue("kept while none are banked", again.act(Session.Action.SUGGESTED, "").shelf.extras.contains(20754));
        assertFalse(again.act(Session.Action.UNSHELF, "4151").shelf.items.contains(4151));
        assertTrue("another character has its own list",
            again.observe("b", player(99, 4151), true, 3).shelf.extras.isEmpty());
        for (String bad : List.of("", "x", "-4", "0", "4151,"))
            assertFalse(bad, again.act(Session.Action.SHELF, bad.equals("4151,") ? "4151,q" : bad).shelf.items.contains(4151));
    }

    private static <T> T fake(Class<T> type, java.lang.reflect.InvocationHandler handler)
    {
        return type.cast(java.lang.reflect.Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler));
    }

    private static String clicked(int widget, int id, Set<Integer> extras, List<Integer> clicks)
    {
        String[] option = {null};
        java.util.function.Consumer<?>[] action = {null};
        net.runelite.api.MenuEntry row = fake(net.runelite.api.MenuEntry.class, (p, m, a) ->
        {
            switch (m.getName())
            {
                case "getParam1": return widget;
                case "getItemId": return id;
                case "getTarget": return "Item";
                case "setOption": option[0] = (String) a[0]; return p;
                case "setType": assertEquals(net.runelite.api.MenuAction.RUNELITE, a[0]); return p;
                case "setTarget": return p;
                case "onClick": action[0] = (java.util.function.Consumer<?>) a[0]; return p;
                default: throw new AssertionError(m.getName());
            }
        });
        net.runelite.api.Menu menu = fake(net.runelite.api.Menu.class, (p, m, a) ->
        {
            assertEquals("createMenuEntry", m.getName());
            assertEquals("above Cancel, never the left-click", 1, a[0]);
            return row;
        });
        net.runelite.api.Client client = fake(net.runelite.api.Client.class, (p, m, a) ->
        {
            assertEquals("only the menu is touched", "getMenu", m.getName());
            return menu;
        });
        BankMenu.attach(client, new net.runelite.api.MenuEntry[]{row, row}, new PrePotShelf(Map.of(), extras),
            n -> n, clicks::add);
        if (action[0] != null) action[0].accept(null);
        return option[0];
    }

    @Test public void bankRightClickOffersAddOrRemoveOnlyWhereItApplies()
    {
        int bank = net.runelite.api.gameval.InterfaceID.Bankmain.ITEMS;
        List<Integer> clicks = new java.util.ArrayList<>();
        assertEquals(BankMenu.ADD, clicked(bank, 4151, Set.of(), clicks));
        assertEquals(BankMenu.REMOVE, clicked(bank, 4151, Set.of(4151), clicks));
        assertEquals(List.of(4151, 4151), clicks);
        assertNull("built in already", clicked(bank, 2550, Set.of(), clicks));
        assertNull("bank filler", clicked(bank, 20594, Set.of(), clicks));
        assertNull("not a bank item", clicked(bank + 1, 4151, Set.of(), clicks));
        assertNull("empty space", clicked(bank, -1, Set.of(), clicks));
    }

    @Test public void oneDoseBringsTheOtherDoses()
    {
        Map<Integer, String> names = Map.of(100, "Odd brew(4)", 102, "Odd brew(3)", 104, "Odd brew(2)",
            106, "Other brew(1)", 108, "Whip", 400, "Odd brew(1)");
        assertEquals(Set.of(100, 102, 104), BankMenu.family(102, names::get));
        assertEquals(Set.of(108), BankMenu.family(108, names::get));
        assertEquals(Set.of(5), BankMenu.family(5, names::get));
    }

    @Test public void scrollingClipsHeadingsToTheBankViewport()
    {
        BufferedImage image = new BufferedImage(600, 240, BufferedImage.TYPE_INT_ARGB);
        Rectangle viewport = new Rectangle(14, 20, 465, 61);
        PrePotShelf shelf = new PrePotShelf(Map.of(2552, 2, 385, 50));
        Graphics2D g = image.createGraphics();
        PrePotHeadings.draw(g, viewport, 42, shelf.headings);
        g.dispose();
        int painted = 0;
        for (int y = 0; y < image.getHeight(); y++)
            for (int x = 0; x < image.getWidth(); x++)
                if (image.getRGB(x,y) != 0)
                {
                    assertTrue(viewport.contains(x,y));
                    painted++;
                }
        assertTrue(painted > 0);
        assertEquals(0, image.getRGB(14 + 51, 23)); // Scrolled first heading is above the visible area.
    }
}
