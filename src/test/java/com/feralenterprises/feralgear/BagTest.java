package com.feralenterprises.feralgear;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Test;
import static com.feralenterprises.feralgear.Catalog.*;
import static com.feralenterprises.feralgear.TestAccounts.*;
import static org.junit.Assert.*;

/** The bag is packed the way someone who does the boss every day would pack it. */
public class BagTest
{
    private static final int POUCH = 12791, DIVINE = 27281, HOUSE = 8013;

    private static Set<String> quests()
    {
        Set<String> all = new HashSet<>(Set.of("DESERT_TREASURE_I"));
        DATA.gear.values().forEach(g -> all.add(g.quest));
        DATA.encounters.values().forEach(e -> all.add(e.quest));
        return all;
    }

    /** A bank with a weapon for each style and plenty of everything else. */
    private static Map<Integer, Integer> rich()
    {
        Map<Integer, Integer> bank = stock(4151, 12954, 11865, 10828, 11832, 11834, 6585, 7462, 11840, 6570, 6737, 11773, 9185, 21012, 2503, 2497, 10499, 22109, 6733,
            4675, 21006, 4708, 4712, 4714, 6731, 1540, 11283, 11824, 13265, 19675, 952, 2347, 4162, 9419, 20754, 22374, 5329, 19685, 28357, 27281, 9065, 946);
        for (int id : new int[]{9242, 9243, 892, 21326, 554, 555, 556, 557, 560, 562, 565, 566, 21880}) bank.put(id, 5000);
        for (int id : new int[]{385, 391, 3144, 2434, 3024, 10925, 12695, 2444, 3040, 12913, 5952, 2452, 22209, 12625, 954, 24589, 24595, 24598, 24613, 6664, HOUSE}) bank.put(id, 400);
        return bank;
    }

    private static Account account(Map<Integer, Integer> bank, Map<Integer, Integer> pack, Pouch pouch)
    {
        return new Account(levels(99), quests(), false, true, bank, pack, Map.of(), 1, true, null, null, true, true, false, pouch);
    }

    private static Hybrid kit(Map<Integer, Integer> bank, String boss, Style style)
    {
        return kit(account(bank, Map.of(), Pouch.NONE), boss, style);
    }

    private static Hybrid kit(Account account, String boss, Style style)
    {
        return new Hybrid(DATA, account, DATA.fights.get(boss), style, Planner.Mode.DPS, false, false, new Options());
    }

    private static int food(Map<Integer, Integer> pack)
    {
        return pack.entrySet().stream().filter(e -> Food.heals(e.getKey(), 99) > 0).mapToInt(Map.Entry::getValue).sum();
    }

    private static int restores(Map<Integer, Integer> pack)
    {
        return Arrays.stream(new int[]{2434, 3024, 10925, 24598}).map(id -> pack.getOrDefault(id, 0)).sum();
    }

    @Test public void everyTripFillsTheWholeBagOrSaysWhyNot()
    {
        for (Fight fight : DATA.fights.values())
        {
            Hybrid kit = kit(rich(), fight.name, null);
            Supplies s = kit.supplies;
            int kept = Math.max(0, kit.back.size() - kit.bring.size()), used = Hybrid.slots(DATA, s.pack);
            assertTrue(fight.name, used + kept <= 28);
            if (used + kept < 28) assertTrue(fight.name + " " + used + " " + s.room, Set.of("Room for loot", "Food and potions are made inside").contains(s.room));
            else if (kept == 0) assertEquals(fight.name, "", s.room);
            Encounter boss = kit.target;
            if (boss.checks.contains("inside")) assertEquals(fight.name, 0, food(s.pack) + restores(s.pack));
            else assertTrue(fight.name, food(s.pack) >= boss.food);
            if (boss.potions > 0) assertTrue(fight.name, restores(s.pack) * 2 >= boss.potions && restores(s.pack) <= boss.potions);
            assertTrue(fight.name, Risk.inWilderness(fight.name) || s.pack.containsKey(HOUSE));
        }
    }

    @Test public void aSmallBagSharesWhatIsLeft()
    {
        Options many = new Options();
        many.swapLimit = 11;
        Hybrid kit = new Hybrid(DATA, account(rich(), Map.of(), Pouch.NONE), DATA.fights.get("Demonic Gorilla"), null, Planner.Mode.DPS, false, false, many);
        assertTrue(kit.bring.size() > 4);
        assertTrue(Hybrid.slots(DATA, kit.supplies.pack) + Math.max(0, kit.back.size() - kit.bring.size()) <= 28);
        assertTrue(food(kit.supplies.pack) >= 6 && restores(kit.supplies.pack) >= 3);
        assertTrue(restores(kit.supplies.pack) < DATA.encounters.get("Demonic Gorilla").potions);
    }

    @Test public void anEmptyBankLeavesSlotsAndSaysSo()
    {
        Supplies s = kit(Map.of(4151, 1, 385, 5, 2434, 2), "Cerberus", Style.MELEE).supplies;
        assertEquals("No more food in your bank", s.room);
        assertEquals(5, food(s.pack));
        assertTrue(s.missing.toString(), s.missing.contains("Still missing: 3 x Food."));
        assertTrue(s.missing.toString(), s.missing.contains("Still missing: 3 x Prayer potion."));
    }

    @Test public void oneGoodKindOfFoodBeatsAMixOfAFewBetterOnes()
    {
        Map<Integer, Integer> bank = new HashMap<>(Map.of(4151, 1, 391, 5, 385, 60, 379, 400));
        Map<Integer, Integer> pack = kit(bank, "Scurrius", Style.MELEE).supplies.pack;
        assertFalse("five manta rays are not a trip", pack.containsKey(391));
        assertEquals(28, pack.get(385).intValue());
        bank.put(385, 10);
        pack = kit(bank, "Scurrius", Style.MELEE).supplies.pack;
        assertEquals("best first when there is not enough of one", Map.of(391, 5, 385, 10, 379, 13), pack);
    }

    @Test public void thePouchComesFromTheBankWithTheRunesNextToIt()
    {
        Map<Integer, Integer> bank = rich();
        bank.keySet().removeAll(Set.of(4151, 21012, 9185, 11824, 13265, 19675));
        Hybrid kit = kit(bank, "General Graardor", Style.MAGIC);
        Supplies s = kit.supplies;
        assertEquals("Earth surge", kit.main.cast.label());
        assertEquals(DIVINE, s.pouch);
        assertEquals(1, s.pack.get(DIVINE).intValue());
        assertEquals(new LinkedHashMap<>(Map.of(21880, 500, 556, 3500, 557, 5000)), s.inside);
        for (int rune : s.inside.keySet()) assertFalse("not loose as well", s.pack.containsKey(rune));
        assertEquals("nothing is known to be in it", s.inside, s.unfilled());
        assertEquals("500 wrath, 3,500 air, 5,000 earth", s.contents());
        List<Integer> list = List.copyOf(s.list());
        int at = list.indexOf(DIVINE);
        assertEquals("the runes lie next to the pouch in the bank", Set.of(21880, 556, 557), Set.copyOf(list.subList(at + 1, at + 4)));
    }

    @Test public void whatIsInThePouchCountsWhereverItIs()
    {
        Map<Integer, Integer> bank = new HashMap<>(Map.of(21006, 1, POUCH, 1, 385, 60, 21880, 60));
        IntPouch inside = new IntPouch(21880, 90, 556, 2000);
        Account away = account(bank, Map.of(), inside.read(Map.of()));
        assertEquals("a pouch in the bank", POUCH, away.pouch.id);
        assertFalse(away.pouch.carried(away));
        assertEquals(150, away.castsAvailable(21880));
        Supplies s = kit(away, "General Graardor", Style.MAGIC).supplies;
        assertEquals(Map.of(21880, 150, 556, 1050), s.inside);
        assertEquals("90 is not enough for a trip, and there is more", Map.of(21880, 60), s.unfilled());
        assertEquals("60 wrath", s.filling());
        // In the bag it has the same runes in it.
        bank.remove(POUCH);
        Account carried = account(bank, Map.of(POUCH, 1), inside.read(Map.of(POUCH, 1)));
        assertTrue(carried.pouch.carried(carried));
        assertEquals(s.inside, kit(carried, "General Graardor", Style.MAGIC).supplies.inside);
        // Enough for a trip is enough, even when the bank has more.
        bank.put(21880, 9000);
        Account full = account(bank, Map.of(POUCH, 1), new IntPouch(21880, 100, 556, 700).read(Map.of(POUCH, 1)));
        assertEquals(Map.of(), kit(full, "General Graardor", Style.MAGIC).supplies.unfilled());
        // Without any pouch, nothing in it counts.
        assertEquals(60, account(Map.of(21880, 60), Map.of(), inside.read(Map.of())).castsAvailable(21880));
    }

    @Test public void aPouchCanBeLeftOutLikeFood()
    {
        Options o = new Options();
        o.toggleSupply(DIVINE);
        Account a = o.forPlanning(account(rich(), Map.of(), new IntPouch(21880, 90).read(Map.of())));
        Supplies s = new Hybrid(DATA, a, DATA.fights.get("General Graardor"), Style.MAGIC, Planner.Mode.DPS, false, false, o).supplies;
        assertEquals(0, s.pouch);
        assertTrue(s.inside.isEmpty());
        assertEquals(500, s.pack.get(21880).intValue());
    }

    /** What the game says is in the pouch, as its variables hold it. */
    private static final class IntPouch
    {
        private final int[] kinds, amounts;

        IntPouch(int... kindsAndAmounts)
        {
            kinds = new int[4];
            amounts = new int[4];
            for (int i = 0; i < kindsAndAmounts.length; i += 2)
            {
                kinds[i / 2] = kindsAndAmounts[i];
                amounts[i / 2] = kindsAndAmounts[i + 1];
            }
        }

        Pouch read(Map<Integer, Integer> pack)
        {
            return Pouch.read(pack, i -> kinds[i], i -> amounts[i], kind -> kind);
        }
    }

    @Test public void theBookInYourOtherHandPaysForItsRunes()
    {
        Map<Integer, Integer> bank = new HashMap<>(Map.of(21006, 1, 30064, 1, 385, 60, 21880, 200, 556, 9000, 557, 9000, 12791, 1));
        Hybrid kit = kit(bank, "General Graardor", Style.MAGIC);
        assertEquals("Earth surge", kit.main.cast.label());
        assertEquals(30064, kit.main.equipment.get(Slot.SHIELD).id);
        assertEquals(Map.of(21880, 200, 556, 1400), kit.supplies.inside);
    }

    @Test public void oneSmokeRuneIsAirAndFire()
    {
        Map<Integer, Integer> bank = new HashMap<>(Map.of(30070, 1, 1540, 1, 385, 60, 21880, 400, 556, 50, Runes.SMOKE, 3000));
        Hybrid kit = kit(bank, "Vorkath", Style.MAGIC);
        assertEquals("without a single fire rune", "Fire surge", kit.main.cast.label());
        assertEquals("ten smoke runes are the seven air runes as well", 3000, kit.supplies.pack.get(Runes.SMOKE).intValue());
        assertEquals(300, kit.supplies.pack.get(21880).intValue());
        assertFalse(kit.supplies.pack.containsKey(556));
        assertEquals(Runes.cost(Runes.WRATH, 1, Runes.AIR, 7, Runes.FIRE, 10),
            Runes.pay(Runes.cost(Runes.WRATH, 1, Runes.AIR, 7, Runes.FIRE, 10), rune -> 5000, 100, Set.of()));
    }

    @Test public void theNextSpellDownTakesOverWhenTheRunesRunOut()
    {
        Map<Integer, Integer> bank = new HashMap<>(Map.of(21006, 1, 385, 60, 21880, 150, 565, 5000, 556, 20000, 557, 20000, DIVINE, 1));
        Supplies s = kit(bank, "General Graardor", Style.MAGIC).supplies;
        assertEquals(Map.of(21880, 150, 565, 350, 556, 150 * 7 + 350 * 5, 557, 150 * 10 + 350 * 7), s.inside);
        assertTrue(s.notes.toString(), s.notes.contains("You have runes for 150 casts of Earth surge. After that, go on with Earth wave."));
        bank.put(21880, 300);
        assertFalse("enough for a trip", kit(bank, "General Graardor", Style.MAGIC).supplies.inside.containsKey(565));
    }

    @Test public void dragonfireIsNeverMetWithTheWrongShield()
    {
        Map<Integer, Integer> bank = new HashMap<>(Map.of(20997, 1, 892, 500, 9185, 1, 9143, 500, 1540, 1, 385, 60));
        Hybrid kit = kit(bank, "King Black Dragon", Style.RANGED);
        assertEquals("a two-handed bow leaves no hand for the shield", 9185, kit.main.equipment.get(Slot.WEAPON).id);
        assertEquals(1540, kit.main.equipment.get(Slot.SHIELD).id);
        assertTrue(kit.supplies.missing.toString(), kit.supplies.missing.contains("Still missing: 1 x Antifire."));
        bank.put(2452, 1);
        kit = kit(bank, "King Black Dragon", Style.RANGED);
        assertEquals(1, kit.supplies.pack.get(2452).intValue());
        assertTrue(kit.supplies.protection.contains(2452));
        bank.put(21978, 1);
        kit = kit(bank, "King Black Dragon", Style.RANGED);
        assertEquals("a super antifire is enough on its own", 20997, kit.main.equipment.get(Slot.WEAPON).id);
        assertEquals(1, kit.supplies.pack.get(21978).intValue());
        assertFalse(kit.supplies.missing.toString(), kit.supplies.checks.stream().anyMatch(c -> c.counts() && c.text.contains("dragonfire")));
        // With nothing at all the plan still shows something, and says what is wrong.
        kit = kit(Map.of(861, 1, 892, 500, 385, 60), "King Black Dragon", Style.RANGED);
        assertEquals(861, kit.main.equipment.get(Slot.WEAPON).id);
        assertTrue(kit.supplies.checks.stream().anyMatch(c -> c.counts() && c.brief.equals("No dragonfire protection")));
    }

    @Test public void rubyBoltsOpenAndDiamondBoltsFinish()
    {
        Map<Integer, Integer> bank = new HashMap<>(Map.of(9185, 1, 9242, 900, 9243, 900, 9144, 900, 385, 60));
        Hybrid kit = kit(bank, "Phantom Muspah", Style.RANGED);
        assertEquals("what they do counts, not only their strength", 9242, kit.main.equipment.get(Slot.AMMUNITION).id);
        assertEquals(300, kit.supplies.pack.get(9243).intValue());
        assertEquals("one stack in one slot", 28, Hybrid.slots(DATA, kit.supplies.pack));
        assertTrue(kit.supplies.notes.toString(), kit.supplies.notes.stream().anyMatch(n -> n.startsWith("Ruby bolts do most while it is healthy. Go on with diamond bolts (e) from about ")));
        bank.put(9242, 40);
        assertEquals("too few to last a trip", 9243, kit(bank, "Phantom Muspah", Style.RANGED).main.equipment.get(Slot.AMMUNITION).id);
    }

    @Test public void theToolsForTheWayInComeAlong()
    {
        Map<Integer, Integer> bank = rich();
        assertEquals(2, kit(bank, "Kalphite Queen", null).supplies.pack.get(954).intValue());
        assertTrue("a lantern", kit(bank, "Giant Mole", null).supplies.pack.containsKey(9065));
        Map<Integer, Integer> kree = kit(bank, "Kree'arra", Style.MAGIC).supplies.pack;
        assertTrue(kree.containsKey(9419) && (kree.containsKey(9185) || kree.containsKey(21012)));
        assertFalse("a crossbow in hand shoots it as well", kit(bank, "Kree'arra", Style.RANGED).supplies.roles.containsValue("Shoots the grapple"));
        assertEquals(100, kit(bank, "Kraken", null).supplies.pack.get(6664).intValue());
        assertTrue("a whip cuts webs", !kit(Map.of(4151, 1, 946, 1, 385, 60), "Sarachnis", null).supplies.pack.containsKey(946));
        assertTrue("a mace does not", kit(Map.of(13576, 1, 946, 1, 385, 60), "Sarachnis", null).supplies.pack.containsKey(946));
        Supplies stun = kit(bank, "The Leviathan", null).supplies;
        assertTrue(stun.notes.toString(), stun.notes.contains("You carry runes for about 30 casts of Shadow Barrage."));
        assertEquals(Set.of(566, 560, 565, 556), stun.inside.keySet());
        Supplies titans = kit(bank, "Royal Titans", null).supplies;
        assertTrue(titans.notes.toString(), titans.notes.contains("You carry runes for about 30 casts of Fire Blast and Water Blast."));
    }

    @Test public void theTailNeedsACrushWeaponUnlessTheSpellIsEarth()
    {
        Map<Integer, Integer> bank = new HashMap<>(Map.of(4151, 1, 13576, 1, 385, 60));
        Hybrid whip = kit(bank, "The Hueycoatl", Style.MELEE);
        boolean crush = Arrays.stream(whip.main.equipment.get(Slot.WEAPON).attacks).anyMatch(a -> a.type.equals("crush"));
        assertNotEquals("one of the two always crushes", crush, whip.supplies.roles.containsValue("For the tail"));
        Supplies trident = kit(Map.of(12899, 1, 13576, 1, 385, 60), "The Hueycoatl", Style.MAGIC).supplies;
        assertEquals("For the tail", trident.roles.get(13576));
        assertEquals(1, trident.pack.get(13576).intValue());
    }

    @Test public void theWildernessEatsItsOwnFoodAndTheLairDoesNot()
    {
        Account a = account(rich(), Map.of(), Pouch.NONE);
        Options free = new Options();
        free.guard = false;
        Risk.Policy policy = new Risk.Policy(DATA, a, Risk.Data.EMPTY, free);
        Map<Integer, Integer> wild = policy.build(DATA.fights.get("Callisto"), null, Planner.Mode.DPS, false, false).supplies.pack;
        assertTrue(wild.containsKey(24589) && wild.containsKey(24598) && wild.containsKey(24595));
        assertFalse(wild.containsKey(385) || wild.containsKey(391) || wild.containsKey(2434));
        assertEquals(100, wild.get(24613).intValue());
        assertFalse("no teleport works that deep", wild.containsKey(HOUSE));
        Map<Integer, Integer> lair = policy.build(DATA.fights.get("King Black Dragon"), null, Planner.Mode.DPS, false, false).supplies.pack;
        assertTrue(lair.keySet().stream().noneMatch(id -> id == 24589 || id == 24595 || id == 24598));
        assertTrue(lair.containsKey(HOUSE));
    }

    @Test public void aLootingBagCostsNothingToLose()
    {
        Map<Integer, Integer> bank = new HashMap<>(Map.of(4151, 1, 385, 60, 11941, 1));
        Account a = account(bank, Map.of(), Pouch.NONE);
        Map<Integer, Risk.Quote> prices = new HashMap<>();
        prices.put(4151, new Risk.Quote("Abyssal whip", 1500, 4151, true));
        prices.put(385, new Risk.Quote("Shark", 800, 385, true));
        prices.put(11941, new Risk.Quote("Looting bag", 0, 11941, false));
        Risk.Policy policy = new Risk.Policy(DATA, a, new Risk.Data(prices, false, false, false, false, "", true), new Options());
        Hybrid kit = policy.build(DATA.fights.get("Vet'ion"), null, Planner.Mode.DPS, false, false);
        assertEquals(1, kit.supplies.pack.get(11941).intValue());
        assertFalse(new Risk.Estimate(Risk.planned(a, kit), policy).uncertain.contains(11941));
    }

    @Test public void allOfTheShayzienArmourOrNoneOfIt()
    {
        Map<Integer, Integer> bank = stock(861, 13379, 13381, 13380, 13377, 13378, 2503, 2497, 10499, 7462);
        bank.put(892, 500);
        Account a = account(bank, Map.of(), Pouch.NONE);
        Encounter shaman = DATA.encounters.get("Lizardman Shaman");
        for (Planner.Mode mode : Planner.Mode.values())
        {
            Planner.Plan plan = new Planner(DATA, a, shaman, false, false).best(null, mode);
            long on = plan.equipment.values().stream().filter(g -> Planner.SHAYZIEN.contains(g.base)).count();
            if (mode == Planner.Mode.DPS) assertTrue(on < 5);
            else assertEquals(5, on);
        }
        bank.remove(13378);
        Planner.Plan four = new Planner(DATA, account(bank, Map.of(), Pouch.NONE), shaman, false, false).best(null, Planner.Mode.BALANCED);
        assertTrue("four pieces stop nothing", four.equipment.values().stream().anyMatch(g -> g.base == 2503));
    }

    @Test public void arrowsStayOnForBothSetsInsteadOfABlessing()
    {
        Map<Integer, Integer> bank = rich();
        bank.put(20220, 1);
        bank.put(861, 1);
        bank.remove(9185);
        bank.remove(21012);
        Hybrid kit = kit(bank, "Zulrah", null);
        assertEquals(Style.RANGED, kit.swap.attack.style);
        assertSame(kit.swap.equipment.get(Slot.AMMUNITION), kit.main.equipment.get(Slot.AMMUNITION));
        assertTrue(kit.bring.keySet().stream().noneMatch(id -> DATA.gear.get(id).slot == Slot.AMMUNITION));
    }

    @Test public void theSecondFormUsesWhicheverStyleDoesMoreWithTheFewPiecesThereIsRoomFor()
    {
        Map<Integer, Integer> bank = new HashMap<>(Map.of(4151, 1, 861, 1, 892, 900, 385, 60));
        assertEquals("nothing else to use", Style.RANGED, kit(bank, "Kalphite Queen", null).swap.attack.style);
        // The second form is weak to fire.
        bank.putAll(Map.of(1401, 1, 21880, 900, 556, 9000, 4708, 1, 4712, 1, 4714, 1));
        Hybrid kit = kit(bank, "Kalphite Queen", null);
        assertEquals("Fire surge", kit.swap.cast.label());
        assertEquals(Style.MELEE, kit.main.attack.style);
        Hybrid asked = kit(bank, "Kalphite Queen", Style.MAGIC);
        assertEquals("asked for magic, it starts with the form that magic is for", Style.MAGIC, asked.main.attack.style);
        assertEquals("Second form", asked.primary);
        assertEquals(Style.MELEE, asked.swap.attack.style);
        assertEquals(Style.RANGED, kit(bank, "Kalphite Queen", Style.RANGED).main.attack.style);
    }

    @Test public void noSwitchWhenTheFirstSetDoesAsMuchToTheOther()
    {
        Map<Integer, Integer> bank = new HashMap<>(Map.of(1381, 1, 21880, 900, 4708, 1, 4712, 1, 4714, 1, 841, 1, 882, 900, 385, 60));
        Hybrid kit = kit(bank, "Barrows", null);
        assertTrue(kit.one);
        assertNull(kit.swap);
        assertTrue(kit.supplies.notes.stream().anyMatch(n -> n.startsWith("Keep this set on for Ahrim")));
        assertTrue(kit.supplies.checks.stream().noneMatch(c -> c.brief.contains("set")));
        assertFalse("Zulrah's blue form shrugs off magic", kit(bank, "Zulrah", null).one);
    }

    @Test public void aStyleThatWorksCanAlwaysBeChosen()
    {
        for (String[] never : new String[][]{{"Kraken", "MELEE"}, {"The Leviathan", "MELEE"}, {"Kree'arra", "MELEE"}})
            assertFalse(never[0], DATA.fights.get(never[0]).allows(Style.valueOf(never[1])));
        for (String boss : List.of("Cerberus", "Shellbane gryphon", "Demonic Gorilla", "Sarachnis", "Corporeal Beast", "Royal Titans"))
            for (Style style : Style.values()) assertTrue(boss, DATA.fights.get(boss).allows(style));
        Map<Integer, Integer> bank = stock(861, 892, 385);
        bank = new HashMap<>(bank);
        bank.put(892, 900);
        assertEquals("a bow is better than an empty page", Style.RANGED, kit(bank, "Sarachnis", null).main.attack.style);
        bank.put(1333, 1);
        assertEquals("but the usual style comes first", Style.MELEE, kit(bank, "Sarachnis", null).main.attack.style);
    }

    @Test public void setsThatOnlyWorkTogetherAreTriedTogether()
    {
        Map<Integer, Integer> bank = stock(28997, 29028, 29022, 29025, 10828, 1127, 1079, 385);
        Planner.Plan plan = new Planner(DATA, account(bank, Map.of(), Pouch.NONE), DATA.encounters.get("Blood Moon"), false, false).best(Style.MELEE);
        assertEquals(29028, plan.equipment.get(Slot.HEAD).id);
        assertEquals(29022, plan.equipment.get(Slot.BODY).id);
        assertEquals(29025, plan.equipment.get(Slot.LEGS).id);
    }

    @Test public void everyKindOfFoodCanBeLeftOut()
    {
        for (int id : DATA.gear.keySet()) assertEquals("Gear is not food: " + id, 0, Food.heals(id, 99));
        for (int id = 1; id < 40000; id++) if (Food.heals(id, 99) > 0) assertNotNull("Item " + id, Pantry.group(id));
        assertEquals(22, Food.heals(13441, 99));
        assertEquals(3, Food.heals(13441, 10));
    }
}
