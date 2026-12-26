package com.feralenterprises.feralgear;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.feralenterprises.feralgear.Risk.*;
import static com.feralenterprises.feralgear.Session.*;
import static com.feralenterprises.feralgear.TestAccounts.*;

public class RiskTest
{
    static Data prices(Account a)
    {
        Map<Integer, Quote> quotes = new HashMap<>();
        for (int id : a.stock.keySet())
        {
            Catalog.Gear g = DATA.gear.get(id);
            quotes.put(id, new Quote(g == null ? "Supply " + id : g.name,
                id == 892 ? 2000 : g == null ? 10000 : 500000, id, true));
        }
        return new Data(quotes, false, false, false, false, "", true);
    }

    @Test public void elevenRoutesOnly()
    {
        assertEquals(11, DATA.fights.keySet().stream().filter(Risk::applies).count());
        assertTrue(applies("King Black Dragon"));
        assertFalse(applies("Vorkath"));
    }

    @Test public void protectedSlotAllowanceIsNotAPrayerPromise()
    {
        Account a = HybridTest.kit();
        Session s = new Session(DATA, new Memory());
        Data d = prices(a);
        s.observe("a", a, true, 1, d);
        View v = s.act(Action.SELECT, "Scorpia");
        assertNotNull(v.plan);
        assertTrue(v.plan.equipment.size() <= 3);
        assertEquals(1, s.act(Action.SLOTS, "1").plan.equipment.size());
        for (Data condition : new Data[]{Data.EMPTY,
            new Data(d.quotes, true, true, false, false, "", true),
            new Data(d.quotes, false, false, true, false, "", true),
            new Data(d.quotes, false, false, false, true, "", true)})
            assertNull(s.observe("a", a, true, 1, condition).plan);
        assertNotNull(s.act(Action.GUARD, "").plan);
        View without = s.act(Action.EXCLUDE, "12899");
        assertNotEquals("without the staff, another style is better than an empty page", Catalog.Style.MAGIC, without.plan.attack.style);
        assertTrue(without.plan.equipment.values().stream().noneMatch(g -> g.base == 12899));
        assertNotNull(s.act(Action.SELECT, "Zulrah").plan);
    }

    @Test public void variantsBlockedEvenWhenLimitIsOff()
    {
        Account a = player(99, 2434, 139);
        Data d = new Data(Map.of(2434, new Quote("Four", 100, 2434, true),
            139, new Quote("Three", 75, 2434, true)), false, false, false, false, "", true);
        Options o = new Options();
        o.guard = false;
        o.toggle(2434);
        Policy p = new Policy(DATA, a, d, o);
        assertTrue(p.eligible(null).stock.isEmpty());
        assertEquals(java.util.List.of(139), new Estimate(stock(139), p).conflicts);
    }

    @Test public void stackLimitCombinesAllContainers()
    {
        Account a = new Account(levels(99), Set.of(), false, true, Map.of(2434, 12, 892, 100),
            Map.of(2434, 4), Map.of(892, 100), 1, true);
        Policy policy = new Policy(DATA, a, prices(a), new Options());
        assertEquals(10, policy.eligible(null).count(2434));
        assertEquals(50, policy.eligible(null).count(892));
        assertEquals(Map.of(2434, 4, 892, 100), carried(a));
    }

    @Test public void rankUnitsNotStacksAndFlagSpecialOrMissingPrices()
    {
        Account a = player(99, 385, 2434);
        Data d = new Data(Map.of(385, new Quote("Food", 500, 385, true),
            2434, new Quote("Potion", 700, 2434, true),
            11, new Quote("Special", 200, 11, false)), false, true, false, false, "", true);
        Policy p = new Policy(DATA, a, d, new Options());
        Estimate e = new Estimate(Map.of(385, 10, 2434, 1, 11, 1, 12, 1), p);
        assertEquals(5700, e.exposed(0));
        assertEquals(5000, e.exposed(1));
        assertEquals(4000, e.exposed(3));
        assertEquals(3500, e.exposed(4));
        assertEquals(Set.of(11, 12), Set.copyOf(e.uncertain));
    }

    @Test public void impossibleTotalsAreUnknown()
    {
        Account a = player(99, 385);
        Data d = new Data(Map.of(385, new Quote("Huge", Long.MAX_VALUE, 385, true)),
            false, false, false, false, "", true);
        Estimate e = new Estimate(stock(385, 385), new Policy(DATA, a, d, new Options()));
        assertTrue(e.overflow);
        assertEquals(-1, e.exposed(3));
    }

    @Test public void singleIronmanCopyIsCostlyAtAnyPrice()
    {
        Account a = new Account(levels(99), Set.of(), true, true, stock(4151), Map.of(), Map.of(), 1, true);
        Options options = new Options();
        options.budget = 1000000;
        assertTrue(new Policy(DATA, a, prices(a), options).costly(4151));
        assertFalse(new Policy(DATA, player(99, 4151), prices(a), options).costly(4151));
    }

    @Test public void settingsAndBlocksBelongToTheAccount()
    {
        Memory m = new Memory();
        Session s = new Session(DATA, m);
        Account a = HybridTest.kit();
        s.observe("a", a, true, 1);
        s.act(Action.BUDGET, "25000");
        s.act(Action.SLOTS, "1");
        s.act(Action.HYBRID, "");
        s.act(Action.LIMIT, "6");
        s.act(Action.EXCLUDE, "861");
        Options other = s.observe("b", a, true, 1).options;
        assertTrue(other.hybrid);
        assertEquals(100000, other.budget);
        assertEquals(0, other.excluded.length);
        Options saved = new Session(DATA, m).observe("a", a, true, 1).options;
        assertEquals(25000, saved.budget);
        assertEquals(1, saved.protectedSlots);
        assertEquals(6, saved.swapLimit);
        assertFalse(saved.hybrid);
        assertArrayEquals(new int[]{861}, saved.excluded);
    }

    @Test public void lockedAndOrdinaryPouchesShareOneBlock()
    {
        Account a = player(99, 12791, 24416, 27281, 27509);
        Options o = new Options();
        o.toggle(12791);
        Policy p = new Policy(DATA, a, prices(a), o);
        assertTrue(p.eligible(null).stock.isEmpty());
        assertTrue(lockedPouch(24416));
        assertTrue(lockedPouch(27509));
        assertFalse(lockedPouch(27281));
        assertFalse(lockedPouch(12791));
        assertEquals(4, new Estimate(a.stock, p).uncertain.size());
    }

    @Test public void lossByStackMatchesCurrentScenarioAfterUnitDeductions()
    {
        Account a = player(99, 12899, 892, 385);
        Estimate e = new Estimate(Map.of(12899, 1, 892, 100, 385, 5), new Policy(DATA, a, prices(a), new Options()));
        assertEquals(Map.of(892, 200000L, 385, 30000L), e.losses(3));
        for (int n = 0; n <= 4; n++)
            assertEquals(e.exposed(n), e.losses(n).values().stream().mapToLong(Long::longValue).sum());
    }
}
