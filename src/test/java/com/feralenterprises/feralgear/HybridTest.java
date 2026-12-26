package com.feralenterprises.feralgear;

import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.feralenterprises.feralgear.Catalog.*;
import static com.feralenterprises.feralgear.Session.*;
import static com.feralenterprises.feralgear.TestAccounts.*;

public class HybridTest
{
    static Account kit()
    {
        Map<Integer,Integer> bank = stock(12899, 6889, 861, 2503, 2497, 4708, 12002, 29824, 4151,
            2434, 2434, 2434, 2434, 19547, 4712, 4714);
        bank.put(385, 100);
        bank.put(892, 300);
        return new Account(levels(99), Set.of("REGICIDE"), false, true, bank, Map.of(), Map.of(), 1, true);
    }

    static Session session()
    {
        Session s = new Session(DATA, new Memory());
        s.observe("a", kit(), true, 1);
        return s;
    }

    @Test public void pickerHasOneEntryPerFightAndEightSwitchRules()
    {
        assertEquals(66, DATA.encounters.size());
        assertEquals(62, DATA.fights.size());
        Session s = session();
        int pairs = 0;
        for (Fight f : DATA.fights.values())
        {
            assertFalse(f.name.contains(" · "));
            if (f.second == null) continue;
            pairs++;
            Hybrid hybrid = s.act(Action.SELECT, f.name).kit;
            assertNotNull(f.name, hybrid.main);
            assertNotNull(f.name, hybrid.swap);
            assertNotEquals(hybrid.main.attack.style, hybrid.swap.attack.style);
            assertTrue(hybrid.swap.result.dps > 0);
            assertTrue(hybrid.bring.size() <= 4 && hybrid.back.size() <= 4);
            assertTrue(Hybrid.slots(DATA, hybrid.supplies.pack) +
                Math.max(0, hybrid.back.size() - hybrid.bring.size()) <= 28);
        }
        assertEquals(8, pairs);
    }

    @Test public void oneTripOneAmmoStackAndNoDuplicateBankCells()
    {
        Session s = session();
        View v = s.act(Action.SELECT, "Zulrah");
        assertEquals(Style.MAGIC, v.plan.attack.style);
        assertEquals(Style.RANGED, v.kit.swap.attack.style);
        assertSame(v.plan.equipment.get(Slot.AMMUNITION), v.kit.swap.equipment.get(Slot.AMMUNITION));
        assertFalse(v.kit.swap.equipment.containsKey(Slot.SHIELD));
        assertFalse(v.supplies.pack.containsKey(892));
        assertTrue(v.kit.bring.containsKey(861));
        assertEquals(Integer.valueOf(3), v.supplies.pack.get(2434));
        assertEquals(Integer.valueOf(300), Risk.planned(v.account, v.kit).get(892));
        int[] cells = BankViews.positions(v, false);
        for (int id : v.bankIds(false)) assertEquals("Item " + id, 1, Arrays.stream(cells).filter(i -> i == id).count());
        assertEquals(Style.MAGIC, s.act(Action.RANGED, "").kit.swap.attack.style);
        View shortSwap = s.act(Action.LIMIT, "2");
        assertNotNull(shortSwap.kit.swap);
        assertTrue(shortSwap.kit.bring.size() <= 2 && shortSwap.kit.back.size() <= 2);
        View single = s.act(Action.HYBRID, "");
        assertNull(single.kit.swap);
        assertFalse(single.bankIds(false).contains(12899));
    }

    @Test public void onlyAvailableStyleStillGetsOneCard()
    {
        Session s = new Session(DATA, new Memory());
        s.observe("a", player(99, 861, 892), false, 1);
        View v = s.act(Action.SELECT, "Zulrah");
        assertEquals("Zulrah", v.fight.name);
        assertEquals(Style.RANGED, v.plan.attack.style);
        assertNull(v.kit.swap);
        assertTrue(v.supplies.missing.stream().anyMatch(t -> t.contains("Magic")));
        assertNull(s.act(Action.MAGIC, "").plan);
    }

    @Test public void manualMarksFollowInventoryAndStopOnRetune()
    {
        Session s = new Session(DATA, new Memory());
        Account a = kit();
        s.observe("a", new Account(a.levels, a.quests, false, true, a.bank,
            stock(861), stock(12899), 1, true), true, 1);
        assertFalse(s.act(Action.SELECT, "Zulrah").highlight);
        View lit = s.act(Action.MARK, "");
        assertEquals(Set.of(861), lit.switches);
        assertEquals("ranged is green", Map.of(861, Ui.style(Style.RANGED)), lit.marks());
        View changed = s.observe("a", new Account(a.levels, a.quests, false, true, a.bank,
            stock(12899), stock(861), 1, true), true, 1);
        assertEquals("after switching, the way back lights up by itself", Set.of(12899), changed.switches);
        assertEquals("magic is blue", Map.of(12899, Ui.style(Style.MAGIC)), changed.marks());
        View neither = s.observe("a", new Account(a.levels, a.quests, false, true, a.bank,
            stock(12899, 861), Map.of(), 1, true), true, 1);
        assertEquals("each in its own colour", Map.of(12899, Ui.style(Style.MAGIC), 861, Ui.style(Style.RANGED)), neither.marks());
        assertFalse(s.act(Action.RANGED, "").highlight);
    }

    @Test public void oldPhaseRecordsRemainSeparatelySelectable() throws Exception
    {
        Memory memory = new Memory();
        Profile p = new Profile("a");
        p.selected = "Zulrah · blue";
        p.options = null;
        for (String key : Set.of("Zulrah · green", "Zulrah · blue"))
        {
            Profile.Setup saved = new Profile.Setup(key);
            saved.gear = Profile.rows(stock(key.endsWith("blue") ? 861 : 12899));
            p.setups.put(key, saved);
        }
        memory.write(p);
        Session s = new Session(DATA, memory);
        View v = s.observe("a", kit(), true, 1);
        assertEquals("Zulrah", v.fight.name);
        assertEquals(2, v.saves.size());
        assertTrue(v.options.hybrid);
        assertEquals(stock(861), Profile.items(v.saved.gear));
        assertEquals(stock(12899), Profile.items(s.act(Action.LEGACY, "Zulrah · green").saved.gear));
        assertEquals(2, memory.read("a").setups.size());
    }
}
