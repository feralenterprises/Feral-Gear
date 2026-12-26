package com.feralenterprises.feralgear;

import java.util.Map;
import java.util.Set;
import org.junit.Test;
import static com.feralenterprises.feralgear.Catalog.*;
import static com.feralenterprises.feralgear.TestAccounts.*;
import static org.junit.Assert.*;

public class PlannerTest
{
    private Planner.Plan plan(Account a, String name, Style style)
    {
        return new Planner(DATA, a, DATA.encounters.get(name), false, false).best(style);
    }

    @Test public void earlyAccountUsesOwnedLevelOneGear()
    {
        Account a = new Account(levels(1), Set.of(), false, false, stock(1323, 4151, 1333, 1725),
            Map.of(), Map.of(), 1, true);
        assertEquals(1323, plan(a, "Obor", Style.MELEE).equipment.get(Slot.WEAPON).id);
    }

    @Test public void midAccountHonoursQuestAndLevelGates()
    {
        Map<Integer, Integer> bank = stock(1333, 4587, 4151, 1127);
        Account mid = new Account(levels(65), Set.of(), false, true, bank, Map.of(), Map.of(), 1, true);
        Planner.Plan result = plan(mid, "Scurrius", Style.MELEE);
        assertEquals(1333, result.equipment.get(Slot.WEAPON).id);
        assertFalse(result.equipment.containsKey(Slot.BODY));
        Account unlocked = new Account(levels(65), Set.of("MONKEY_MADNESS_I", "DRAGON_SLAYER_I"),
            false, true, bank, Map.of(), Map.of(), 1, true);
        assertEquals(4587, plan(unlocked, "Scurrius", Style.MELEE).equipment.get(Slot.WEAPON).id);
    }

    @Test public void maxedAccountPicksLanceSalveAndProtection()
    {
        Account max = new Account(levels(99), Set.of("DRAGON_SLAYER_I", "DRAGON_SLAYER_II"), false, true,
            stock(4151, 22978, 22322, 12018, 6585, 11283, 11832, 21295), Map.of(), Map.of(), 1, true);
        Planner.Plan result = plan(max, "Vorkath", Style.MELEE);
        assertEquals(22978, result.equipment.get(Slot.WEAPON).id);
        assertEquals(12018, result.equipment.get(Slot.NECK).id);
        assertEquals(11283, result.equipment.get(Slot.SHIELD).id);
        assertEquals("stab", result.attack.type);
    }

    @Test public void ironmanNeverFillsGapsWithMarketItems()
    {
        Account iron = new Account(levels(99), Set.of(), true, true, stock(9185, 11212),
            stock(385, 385, 385), stock(1333), 1, true);
        assertNull(plan(iron, "Scurrius", Style.RANGED));
        Planner.Plan result = plan(iron, "Scurrius", null);
        for (Gear g : result.equipment.values()) assertTrue(iron.count(g.id) > 0);
        Supplies supply = new Supplies(iron, DATA.encounters.get("Scurrius"), result, Style.MELEE);
        assertEquals(Map.of(385, 3), supply.pack);
        assertTrue(supply.missing.contains("Still missing: 3 x Food."));
        assertTrue(supply.prepot.isEmpty());
    }

    @Test public void incompatibleArrowsAndOffhandAreExcluded()
    {
        Planner.Plan result = plan(player(90, 861, 892, 11212, 22322), "Zulrah · blue", null);
        assertEquals(892, result.equipment.get(Slot.AMMUNITION).id);
        assertFalse(result.equipment.containsKey(Slot.SHIELD));
        assertNull(plan(player(99, 861, 11212), "Zulrah · blue", null));
    }

    @Test public void magicUsesOwnedRunesOrPoweredStaff()
    {
        assertNull(plan(player(80, 1381), "Zulrah · green", null));
        assertEquals(Spell.BLAST, plan(player(80, 1381, 560), "Zulrah · green", null).spell);
        assertNull(plan(player(80, 11908), "Zulrah · green", null));
        assertNotNull(plan(player(80, 11907), "Zulrah · green", null));
    }

    @Test public void suppliesCombineFoodAndRespectProtection()
    {
        Account a = player(99, 12926, 29784, 385, 3144, 2434, 20724, 1523);
        Supplies p = new Supplies(a, DATA.encounters.get("Scorpia"), null, Style.MAGIC);
        assertTrue(p.prepot.keySet().containsAll(Set.of(20724,29784)));
        assertEquals(1, p.pack.get(1523).intValue());
        assertTrue(p.missing.contains("Still missing: 8 x Food."));
        assertFalse(p.missing.stream().anyMatch(text -> text.contains("Poison")));
        assertFalse(new Supplies(a, DATA.encounters.get("Zulrah · green"), null, Style.MAGIC)
            .prepot.containsKey(29784));
    }

    @Test public void catalogueAndEveryEncounterArePlannable()
    {
        assertTrue(DATA.gear.size() > 2800);
        assertEquals(66, DATA.encounters.size());
        Account a = player(99, 4151, 12954, 12899, 861, 892, 11865, 11832, 11834, 11840, 11824);
        for (Encounter boss : DATA.encounters.values())
        {
            if (!boss.quest.equals("-")) net.runelite.api.Quest.valueOf(boss.quest);
            Planner.Plan best = plan(a, boss.name, null);
            assertNotNull(boss.name, best);
            assertTrue(boss.name, best.result.dps > 0);
            new Supplies(a, boss, best, best.attack.style);
        }
        for (Gear g : DATA.gear.values())
        {
            if (!g.quest.equals("-")) net.runelite.api.Quest.valueOf(g.quest);
            assertEquals(9, g.requirements.length);
            assertEquals(5, g.bonuses.length);
        }
    }

    @Test public void voidSetIsConsideredTogether()
    {
        Planner.Plan bare = plan(player(99, 861, 892), "Zulrah · blue", null);
        Planner.Plan set = plan(player(99, 861, 892, 11664, 13072, 13073, 8842), "Zulrah · blue", null);
        assertTrue(set.result.dps > bare.result.dps);
        assertTrue(set.result.max > bare.result.max);
    }

    private static Account caster(int level, Object... stock)
    {
        Map<Integer, Integer> bank = new java.util.HashMap<>();
        for (int i = 0; i < stock.length; i += 2) bank.put((Integer) stock[i], (Integer) stock[i + 1]);
        return new Account(levels(level), Set.of(), false, true, bank, Map.of(), Map.of(), 1, true);
    }

    @Test public void dragonWandCastsTheElementTheBossIsWeakTo()
    {
        Account a = caster(99, 30070, 1, 21880, 150, 556, 9000, 554, 9000, 555, 9000, 557, 9000);
        for (String[] want : new String[][]{{"Vorkath", "Fire surge"}, {"The Hueycoatl", "Earth surge"},
            {"King Black Dragon", "Water surge"}, {"Alchemical Hydra", "Earth surge"}})
        {
            Planner.Plan result = plan(a, want[0], Style.MAGIC);
            assertNotNull(want[0], result);
            assertEquals(want[1], result.cast.label());
        }
        Planner.Plan result = plan(a, "Vorkath", Style.MAGIC);
        Supplies kit = new Supplies(a, DATA.encounters.get("Vorkath"), result, Style.MAGIC);
        assertEquals("ten for each of the 150 casts there are wrath runes for", 1500, kit.pack.get(554).intValue());
        assertEquals(150, kit.pack.get(21880).intValue());
    }

    @Test public void theElementNeedsItsOwnLevelAndRunes()
    {
        assertEquals("Wind surge", plan(caster(94, 30070, 1, 21880, 150, 556, 9000, 554, 9000),
            "Vorkath", Style.MAGIC).cast.label());
        assertEquals("Wind surge", plan(caster(99, 30070, 1, 21880, 150, 556, 9000),
            "Vorkath", Style.MAGIC).cast.label());
        // The best surge is not reachable, but a weaker fire spell beats nothing.
        assertEquals("Fire blast", plan(caster(70, 30070, 1, 560, 500, 556, 9000, 554, 9000),
            "Vorkath", Style.MAGIC).cast.label());
        // A fire staff brings its own fire runes.
        assertEquals("Fire blast", plan(caster(70, 1387, 1, 560, 500, 556, 9000),
            "Zulrah · green", Style.MAGIC).cast.label());
    }

    @Test public void magicIsSelectableAtEveryDragon()
    {
        for (Encounter boss : DATA.encounters.values())
            if (boss.traits.contains("dragon")) assertTrue(boss.name, boss.order.contains("A"));
    }
}
