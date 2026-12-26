package com.feralenterprises.feralgear;

import java.util.Map;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.feralenterprises.feralgear.TestAccounts.*;

public class NextStepTest
{
    private static final Check SHORT = new Check(Check.Kind.SHORT, "2 Prayer potions short", "Still missing: 2 x Prayer potion.", false);
    private static final Map<Integer, Integer> GEAR = Map.of(4151, 1, 6585, 1), PACK = Map.of(385, 2);

    private static Account at(boolean open, Map<Integer, Integer> bank, Map<Integer, Integer> pack, Map<Integer, Integer> worn)
    {
        return new Account(levels(99), Set.of(), false, true, bank, pack, worn, 1, open);
    }

    private static NextStep step(Account a, boolean over, int checks)
    {
        return NextStep.of(a, GEAR, PACK, over, java.util.Collections.nCopies(checks, SHORT), "Best in Bank");
    }

    private static String next(Account a, int warnings)
    {
        NextStep s = step(a, false, warnings);
        return s.title + ". " + s.detail;
    }

    @Test public void eachStepLeadsToTheNextUntilReady()
    {
        Account[] trip = {
            at(false, stock(4151, 6585, 385, 385), Map.of(), Map.of()), at(true, stock(4151, 6585, 385, 385), Map.of(), Map.of()),
            at(true, stock(6585, 385, 385), Map.of(), stock(4151)), at(true, stock(385, 385), stock(6585), stock(4151)),
            at(true, stock(385), stock(385), stock(4151, 6585)), at(true, Map.of(), stock(385, 385), stock(4151, 6585))};
        String[] say = {"Show 2 missing pieces. In your bank. Open it to get them", "Show 2 missing pieces. In your bank, on the Best in Bank tab",
            "Show 1 missing piece. In your bank, on the Best in Bank tab", "Show 1 piece to put on. Already in your bag",
            "Show 1 item to pack. In your bank, on the Best in Bank tab", "Ready to go. Everything is on and packed"};
        double done = -1;
        for (int i = 0; i < trip.length; i++)
        {
            NextStep s = step(trip[i], false, 0);
            assertEquals(say[i], s.title + ". " + s.detail);
            assertTrue("the ring never goes back", s.done >= done);
            done = s.done;
        }
        assertEquals(1, done, 0);
        NextStep left = step(trip[5], false, 2);
        assertEquals("Packed · 2 checks", left.title);
        assertEquals(NextStep.Kind.CHECK, left.kind);
        assertTrue("not finished while something is not settled", left.done < 1);
        assertEquals("Packed · 1 check", step(trip[5], false, 1).title);
        assertEquals("packing comes first", NextStep.Kind.PACK, step(trip[4], false, 2).kind);
        assertEquals("without bank tabs there is no tab to name", "In your bank. Point at one for its name",
            NextStep.of(trip[1], GEAR, PACK, false, java.util.List.of(), null).detail);
    }

    @Test public void lostGearAndUnseenBagsAreNotCalledReady()
    {
        assertEquals("Show 1 piece not found. Not in your bank or bag", next(at(true, stock(385), Map.of(), stock(4151)), 0));
        assertEquals("1 in your bank, 1 already in your bag.", step(at(true, stock(4151), stock(6585), Map.of()), false, 0).places);
        assertEquals("Show 2 items to pack".replace("2 items", "1 item") + ". Not enough in your bank or bag",
            next(at(true, Map.of(), Map.of(), stock(4151, 6585)), 0));
        Account unseen = new Account(levels(99), Set.of(), false, true, stock(385, 385), Map.of(), stock(4151, 6585),
            1, true, null, null, false, true);
        assertEquals(NextStep.Kind.WAIT, step(unseen, false, 0).kind);
        assertTrue(next(unseen, 0).startsWith("Open your inventory"));
        assertEquals(NextStep.Kind.FULL, step(at(true, Map.of(), stock(385, 385), stock(4151, 6585)), true, 0).kind);
    }

    @Test public void theChosenGearIsRememberedForEachBoss()
    {
        Memory store = new Memory();
        Session s = new Session(DATA, store);
        Account a = at(true, stock(1333), stock(385), stock(4151));
        s.observe("a", a, true, 1);
        s.act(Session.Action.SELECT, "Vorkath");
        s.act(Session.Action.SAVE, "");
        s.act(Session.Action.SELECT, "Zulrah");
        s.act(Session.Action.SAVE, "");
        assertEquals(Session.Page.GEAR, s.act(Session.Action.SUGGESTED, "").page);
        assertEquals("Vorkath still uses its loadout", Session.Page.SAVED, s.act(Session.Action.SELECT, "Vorkath").page);
        assertNotNull(s.act(Session.Action.MINE, "").loadout);

        Session again = new Session(DATA, store);
        assertEquals("opens on the loadout after a restart", Session.Page.SAVED, again.observe("a", a, true, 2).page);
        Session.View zulrah = again.act(Session.Action.SELECT, "Zulrah");
        assertEquals(Session.Page.GEAR, zulrah.page);
        assertNull(zulrah.loadout);
    }
}
