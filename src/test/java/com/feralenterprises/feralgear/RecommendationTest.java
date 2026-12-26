package com.feralenterprises.feralgear;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.feralenterprises.feralgear.Catalog.*;
import static com.feralenterprises.feralgear.Session.*;
import static com.feralenterprises.feralgear.TestAccounts.*;
import static net.runelite.api.gameval.DBTableID.SlayerTask.Row.*;
import static net.runelite.api.gameval.DBTableID.SlayerArea.Row.*;

public class RecommendationTest
{
    private Account bank(Slayer task, int... ids)
    {
        return new Account(levels(99), Set.of("DRAGON_SLAYER_I", "DRAGON_SLAYER_II", "TROUBLED_TORTUGANS"),
            false, true, stock(ids), Map.of(), Map.of(), 1, true, null, null, true, true, false, Pouch.NONE, task);
    }

    private static Risk.Data prices(Account a)
    {
        Map<Integer, Risk.Quote> quotes = new HashMap<>();
        for (int id : a.stock.keySet())
        {
            Gear gear = DATA.gear.get(id);
            boolean standard = !Set.of(11865, 19641, 10588, 12018).contains(id);
            long price = !standard ? 0 : id == 1725 || id == 1540 ? 1000 :
                gear == null || gear.slot == Slot.AMMUNITION ? 400 : id * 3000L;
            quotes.put(id, new Risk.Quote("item " + id, price, id, standard));
        }
        return new Risk.Data(quotes, false, false, false, false, "", true);
    }

    private View select(Session s, Account a, String boss)
    {
        s.observe("a", a, true, 1, prices(a));
        return s.act(Action.SELECT, boss);
    }

    @Test public void automaticallyModelsTaskBossesAndChecksBothGuardianForms()
    {
        Account a = bank(Slayer.NONE, 11865, 26382, 21018, 27226, 4151, 12899, 861, 892);
        int n = 0;
        for (Fight fight : DATA.fights.values())
        {
            if (fight.first.slayer == 0) continue;
            View v = select(new Session(DATA, new Memory()), a, fight.name);
            assertTrue(fight.name, v.preview && !v.matched && v.task);
            assertTrue(v.supplies.missing.stream().anyMatch(t -> t.contains("task")));
            assertEquals(fight.name, 11865, Combat.base(v.plan.equipment, Slot.HEAD));
            if (fight.name.equals("Grotesque Guardians"))
            {
                assertNotNull(v.kit.swap);
                assertEquals(11865, Combat.base(v.kit.swap.equipment, Slot.HEAD));
            }
            n++;
        }
        assertEquals(8, n);
    }

    @Test public void wildernessAndLocationRestrictions()
    {
        assertTrue(new Slayer(SLAYER_TARGET_SPIDERS, 7, 0).matches("Spindel"));
        assertFalse(new Slayer(SLAYER_TARGET_SPIDERS, 7, 0).matches("Sarachnis"));
        assertTrue(new Slayer(SLAYER_TARGET_SPIDERS, 1, 0).matches("Araxxor"));
        assertFalse(new Slayer(SLAYER_TARGET_SPIDERS, 7, 0).matches("Araxxor"));
        assertTrue(new Slayer(SLAYER_TASK_VENENATIS, 7, 0).matches("Spindel"));
        assertTrue(new Slayer(SLAYER_TASK_CALLISTO, 7, 0).matches("Artio"));
        assertTrue(new Slayer(SLAYER_TASK_VETION, 7, 0).matches("Calvar'ion"));
        assertFalse(new Slayer(SLAYER_TARGET_BLACKDRAGONS, 7, 0).matches("King Black Dragon"));
        assertTrue(new Slayer(SLAYER_TARGET_BLACKDRAGONS, 1, 0).matches("King Black Dragon"));
        assertTrue(new Slayer(SLAYER_TARGET_CAVEKRAKEN, 8, SLAYERAREA_KRAKENCOVE).matches("Kraken"));
        assertFalse(new Slayer(SLAYER_TARGET_CAVEKRAKEN, 8, SLAYERAREA_ABYSS).matches("Kraken"));
        assertFalse(new Slayer(SLAYER_TARGET_HYDRAS, 8, 0).matches("Alchemical Hydra"));
        assertTrue(new Slayer(SLAYER_TARGET_HYDRAS, 8, SLAYERAREA_BRIMSTONEDUNGEON).matches("Alchemical Hydra"));
    }

    @Test public void noPhantomTasksAndNoLeakingOverrides()
    {
        int[] items = {27655, 11865, 27660, 12899};
        Account a = bank(new Slayer(SLAYER_TARGET_BEARS, 7, 0), items);
        Session s = new Session(DATA, new Memory());
        View v = select(s, a, "Artio");
        assertTrue(v.task && v.matched && !v.preview);
        assertFalse(s.act(Action.TASK, "").task);
        assertTrue(s.act(Action.SELECT, "Callisto").task);
        assertFalse(s.act(Action.SELECT, "Artio").task);
        assertFalse(s.act(Action.SELECT, "Kraken").task);
        assertFalse(s.act(Action.SELECT, "Spindel").task);
        assertTrue(s.act(Action.TASK, "").preview);
        assertFalse(s.observe("a", bank(Slayer.NONE, items), true, 1, prices(a)).task);
        assertFalse(s.act(Action.SELECT, "Hespori").task);
        assertFalse(s.act(Action.TASK, "").task);
        assertFalse(select(s, bank(Slayer.UNKNOWN, items), "Kraken").task);
        assertTrue(select(s, a, "Artio").matched);
        assertFalse(s.observe("b", bank(Slayer.NONE, items), true, 2, prices(a)).task);
    }

    @Test public void bestTwoPiecesBeatExpensiveFiller()
    {
        Account a = bank(new Slayer(SLAYER_TARGET_SCORPIONS, 7, 0),
            27665, 12899, 21018, 21021, 21024, 19641, 12002, 21780);
        Session s = new Session(DATA, new Memory());
        select(s, a, "Scorpia");
        View v = s.act(Action.SLOTS, "2");
        assertEquals(27665, Combat.base(v.plan.equipment, Slot.WEAPON));
        assertEquals(19641, v.plan.equipment.get(Slot.HEAD).id);
        assertTrue(v.bankIds(false).contains(19641));
        assertEquals(2, v.plan.equipment.size());
        assertTrue(v.supplies.notes.stream().anyMatch(t -> t.contains("ether")));
        v = s.act(Action.EXCLUDE, "19641");
        assertFalse(v.bankIds(false).contains(19641));
        assertTrue(v.supplies.notes.stream().anyMatch(t -> t.contains("never bring list")));
        assertFalse(s.act(Action.GUARD, "").bankIds(false).contains(19641));
    }

    @Test public void salveCompetesWithHelmWithoutStacking()
    {
        Account a = bank(new Slayer(SLAYER_TARGET_SKELETONS, 7, 0), 27660, 11865, 10588, 21295, 26382, 22981);
        Session s = new Session(DATA, new Memory());
        select(s, a, "Calvar'ion");
        View v = s.act(Action.SLOTS, "2");
        assertEquals(10588, Combat.base(v.plan.equipment, Slot.NECK));
        assertEquals(0, Combat.base(v.plan.equipment, Slot.HEAD));
        assertTrue(v.supplies.notes.stream().anyMatch(t -> t.contains("stack")));
        assertEquals(11865, Combat.base(s.act(Action.EXCLUDE, "10588").plan.equipment, Slot.HEAD));
    }

    @Test public void wildernessWeaponsRemainBoundToTheRightTerrainAndStyle()
    {
        Account a = bank(Slayer.NONE, 27660, 22545, 13263, 24417, 27655, 22550, 861, 892, 27665, 22555, 12899);
        for (String boss : List.of("Spindel", "Venenatis", "Calvar'ion", "Vet'ion"))
        {
            View v = select(new Session(DATA, new Memory()), a, boss);
            assertEquals(boss, "crush", v.plan.attack.type);
            assertEquals(boss, 27660, Combat.base(v.plan.equipment, Slot.WEAPON));
        }
        for (String boss : List.of("Artio", "Callisto"))
        {
            Session s = new Session(DATA, new Memory());
            select(s, a, boss);
            assertEquals(27655, Combat.base(s.act(Action.RANGED, "").plan.equipment, Slot.WEAPON));
            assertEquals(27665, Combat.base(s.act(Action.MAGIC, "").plan.equipment, Slot.WEAPON));
        }
        View kbd = select(new Session(DATA, new Memory()), a, "King Black Dragon");
        assertTrue(kbd.wild);
        assertFalse(Risk.inWilderness(kbd.fight.name));
        assertFalse(kbd.supplies.notes.stream().anyMatch(t -> t.contains("bonus included")));
        assertNull(select(new Session(DATA, new Memory()), bank(Slayer.NONE, 27652, 22547), "Artio").plan);
    }

    @Test public void allMaskAliasesKeepTheirOwnIdsAndImbueRules()
    {
        int checked = 0;
        for (Gear head : DATA.gear.values())
        {
            if (!Set.of(11865, 11864, 11784, 8921).contains(head.base)) continue;
            boolean imbued = head.base == 11865 || head.base == 11784;
            for (String name : List.of("Kraken", "Chaos Fanatic", "Spindel"))
            {
                Gear weapon = DATA.gear.get(name.equals("Kraken") ? 12899 : name.equals("Spindel") ? 27660 : 27655);
                Attack attack = weapon.attacks[0];
                Account a = player(99, head.id, weapon.id);
                Map<Slot,Gear> gear = Map.of(Slot.HEAD, head, Slot.WEAPON, weapon);
                Encounter boss = DATA.encounters.get(name);
                double base = Combat.calculate(a,boss,gear,attack,null,false,false).dps;
                double boosted = Combat.calculate(a,boss,gear,attack,null,true,false).dps;
                assertEquals(head.name, imbued || name.equals("Spindel"), boosted > base);
                if (boosted > base)
                    assertEquals(head.id, new Planner(DATA,a,boss,true,false).best(null).equipment.get(Slot.HEAD).id);
                checked++;
            }
        }
        assertTrue(checked > 250);
    }

    @Test public void everyRouteRespectsSkullBudgetAndStyleWithCompetingGear()
    {
        Account a = bank(Slayer.NONE, 11865, 26382, 12018, 10588, 22981, 12002, 11283, 1540,
            27660, 22545, 27655, 22550, 27665, 22555, 20997, 11212, 27275, 12899, 4151, 13263,
            19547, 1725, 13239, 2503, 2497, 26384, 26386, 21018, 21021, 21024, 21780, 6570);
        Map<Integer, Risk.Quote> quotes = new HashMap<>(prices(a).quotes);
        for (int id : new int[]{4151, 12899, 22550, 2503, 2497})
            quotes.put(id, new Risk.Quote("Cheap alternative", 50000, id, true));
        int routes = 0;
        for (Fight f : DATA.fights.values())
        {
            if (!Risk.applies(f.name)) continue;
            for (boolean skull : new boolean[]{true, false})
            for (boolean task : new boolean[]{true, false})
            for (int limit = 0; limit <= 3; limit++)
            {
                Risk.Data data = new Risk.Data(quotes, skull, true, false, false, "", true);
                Options o = new Options();
                o.protectedSlots = limit;
                o.toggle(26382);
                Risk.Policy policy = new Risk.Policy(DATA, a, data, o);
                double best = 0;
                for (Planner.Mode mode : Planner.Mode.values())
                {
                    Hybrid kit = policy.build(f, null, mode, task, false);
                    assertNotNull(f.name, kit.main);
                    if (mode == Planner.Mode.DPS) best = kit.main.result.dps;
                    assertTrue(f.name, best > 0 && kit.main.result.dps >= mode.floor * best);
                    assertTrue(f.allows(kit.main.attack.style));
                    assertFalse(Risk.planned(a, kit).containsKey(26382));
                    assertTrue(kit.main.equipment.values().stream()
                        .filter(g -> g.slot != Slot.AMMUNITION && policy.costly(g.id)).count() <= (skull ? 0 : limit));
                    routes++;
                }
            }
        }
        assertEquals(528, routes);
    }
}
