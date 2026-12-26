package com.feralenterprises.feralgear;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import static com.feralenterprises.feralgear.Catalog.*;

/** What goes in the bag and what to drink before leaving. The whole bag is filled, with nothing but what the player owns.
  * Deficits are text, never proposed purchases. */
final class Supplies
{
    static final int BAG = 28;
    /** What a trip needs at the least of anything that is shot or cast. */
    static final int SHOTS = 100;
    /** Runes and ammo take one slot however many there are, so take plenty where nobody can kill you for them. */
    private static final int CASTS = 500, ENOUGH = 300, UTILITY = 30, SACKS = 100;
    /** A fight with this many slots left over gets all the restores it could want. A smaller bag gets its share. */
    private static final int ROOMY = 18;
    final Map<Integer, Integer> pack = new LinkedHashMap<>();
    final Set<Integer> protection = new HashSet<>();
    final Map<Integer, Integer> prepot = new LinkedHashMap<>();
    final List<String> missing = new ArrayList<>();
    /** The same, with what kind of problem each one is. */
    final List<Check> checks = new ArrayList<>();
    final List<String> notes = new ArrayList<>();
    final Map<Integer, String> labels = new HashMap<>();
    /** What an item is for, where the picture alone does not tell. */
    final Map<Integer, String> roles = new HashMap<>();
    /** What the rune pouch should hold. It is packed like any other item, and takes one slot. */
    final Map<Integer, Integer> inside = new LinkedHashMap<>();
    /** Why the last slots stay empty, or nothing when they do not. */
    String room = "";
    /** The rune pouch in this bag, or 0. */
    final int pouch;
    private final Account account;
    /** Fought in the Wilderness itself, and packed within the player's limits for it. */
    private final boolean wild, guarded;
    private final Map<Integer, Integer> left;
    private final Map<Integer, Integer> contained;
    /** Every rune that is wanted, and what the pouch has to hold before it counts as filled. */
    private final Map<Integer, Integer> runes = new LinkedHashMap<>(), least = new HashMap<>();
    private final Set<Integer> weaponBases = new HashSet<>();
    private final List<String> spells = new ArrayList<>();
    /** Runes that only come along when the pouch has room after everything else. */
    private final List<Runnable> spare = new ArrayList<>();
    /** Slots taken by everything but food and restores. */
    final int essentials;
    /** More bolts or arrows in the bag. They take one slot, like runes. */
    private final Set<Integer> ammo = new HashSet<>();

    private static final int HITPOINTS = 6;
    private static final int EXPLOSIVE = 6664, ENTANGLE_SACK = 24613, ICE_SACK = 24607;
    private static final Set<Integer> STACKS = Set.of(EXPLOSIVE, ENTANGLE_SACK, ICE_SACK);

    private static final int[] SUPER_COMBAT = {23685,23688,23691,23694,12695,12697,12699,12701}, ATTACK = {2436,145,147,149,2428,121,123,125},
        STRENGTH = {2440,157,159,161,113,115,117,119}, RANGING = {23733,23736,23739,23742,2444,169,171,173,22461,22464,22467,22470},
        MAGIC = {27641,20724,23745,23748,23751,23754,3040,3042,3044,3046,22449,22452,22455,22458};
    private static final int[] ANTIVENOM = {29824,29827,29830,29833,12913,12915,12917,12919,12905,12907,12909,12911},
        ANTIPOISON = {5952,5954,5956,5958,5943,5945,5947,5949,2448,181,183,185,2446,175,177,179,12913,12915,12917,12919,12905,12907,12909,12911,
            29824,29827,29830,29833,29784,10925,10927,10929,10931},
        ANTIFIRE = {11951,11953,11955,11957,2452,2454,2456,2458};
    /** Full bottles first, and only what is needed of the half-empty ones. */
    private static final int[] PRAYER = {2434,3024,10925,139,3026,10927,141,3028,10929,143,3030,10931},
        RESTORE = {3024,10925,2434,3026,10927,139,3028,10929,141,3030,10931,143}, SERUM = {10925,10927,10929,10931,3024,3026,3028,3030},
        BLIGHTED = {24598,24601,24603,24605};

    /** Any of these can shoot a grapple. */
    private static final int[] CROSSBOWS = {9185,21902,21012,11785,26374,9183,9181,9179,9177,9174};
    private static final int[] SEED_POD = {19564}, HOUSE = {8013}, DUELING = {2552,2554,2556,2558,2560,2562,2564,2566},
        AWAY = {8013,19564,2552,2554,2556,2558,2560,2562,2564,2566,4251,8007,8010,8009,8011,8008};
    private static final int[] SLAYER_RING = {11866,11867,11868,11869,11870,11871,11872,11873};
    private static final int[] SHADOWS = {28327}, HILT = {25936,25934,25932,25930,25928,25926}, GIANTS = {30638}, LYRE = {6127,6126,6125,3691}, MEDALLION = {22400};
    /** Items that take you to the fight, only where the game's own map of teleports says so. */
    private static final Map<String, int[]> THERE = Map.ofEntries(
        Map.entry("Corporeal Beast", new int[]{3853,3855,3857,3859,3861,3863,3865,3867}), Map.entry("Zulrah", new int[]{12938,772,9084}),
        Map.entry("Cerberus", new int[]{13249}), Map.entry("Barrows", new int[]{19629}), Map.entry("Ahrim", new int[]{19629}), Map.entry("Hespori", new int[]{11968,11970,11105,11107,11109,11111}),
        Map.entry("Grotesque Guardians", SLAYER_RING), Map.entry("Dawn", SLAYER_RING), Map.entry("King Black Dragon", new int[]{21166,21169,21171,21173,21175}),
        Map.entry("The Nightmare", MEDALLION), Map.entry("Phosani's Nightmare", MEDALLION), Map.entry("Araxxor", MEDALLION),
        Map.entry("The Hueycoatl", new int[]{29893}), Map.entry("Tormented Demon", new int[]{29684}), Map.entry("Kalphite Queen", new int[]{13136}),
        Map.entry("The Whisperer", SHADOWS), Map.entry("Vardorvis", SHADOWS), Map.entry("The Leviathan", SHADOWS), Map.entry("Duke Sucellus", SHADOWS),
        Map.entry("General Graardor", HILT), Map.entry("Kree'arra", HILT), Map.entry("Commander Zilyana", HILT), Map.entry("K'ril Tsutsaroth", HILT), Map.entry("Nex", HILT),
        Map.entry("Obor", GIANTS), Map.entry("Bryophyta", GIANTS), Map.entry("Royal Titans", GIANTS), Map.entry("Alchemical Hydra", new int[]{22947,22945}),
        Map.entry("Dagannoth Rex", LYRE), Map.entry("Dagannoth Prime", LYRE), Map.entry("Dagannoth Supreme", LYRE), Map.entry("Vorkath", LYRE));
    /** Where the way back is a better one than home. */
    private static final Map<String, int[]> BACK = Map.of("Demonic Gorilla", SEED_POD, "Thermonuclear smoke devil", DUELING);

    static boolean stackable(Catalog data, int id)
    {
        Gear item = data.gear.get(id);
        return Runes.NAMES.containsKey(id) || STACKS.contains(id) || item != null && item.slot == Slot.AMMUNITION;
    }

    Supplies(Account account, Encounter boss, Planner.Plan plan, Style style)
    {
        this(account, boss, plan, style, null, 0, List.of(), Risk.applies(boss.name));
    }

    /** Something that goes along for one moment of the fight. Without an item there is only something to say. */
    static final class Extra
    {
        final Gear item;
        final int amount;
        final String role, note;

        Extra(Gear item, int amount, String role, String note)
        {
            this.item = item;
            this.amount = amount;
            this.role = role;
            this.note = note;
        }
    }

    /** The switch needs room of its own, and the extras go in before the food. */
    Supplies(Account account, Encounter boss, Planner.Plan plan, Style style, Planner.Plan second, int switching, List<Extra> extras, boolean guarded)
    {
        this.account = account;
        left = new HashMap<>(account.stock);
        contained = account.pouch.runes;
        wild = Risk.inWilderness(boss.name);
        this.guarded = guarded;
        // A pouch is worth more than the limits allow, so the runes go loose.
        pouch = guarded ? 0 : account.pouch.id;
        if (!account.completed(boss.quest))
        {
            String quest = net.runelite.api.Quest.valueOf(boss.quest).getName();
            flag(Check.Kind.BLOCKED, "Quest: " + quest, "You need to finish " + quest + " first.", true);
        }
        if (account.levels[Account.SLAYER] < boss.slayer) flag(Check.Kind.BLOCKED, "Needs " + boss.slayer + " Slayer", "You need " + boss.slayer + " Slayer.", true);
        if (!account.members && !Set.of("Obor", "Bryophyta", "Brutus").contains(boss.name))
            notes.add("This boss is only on members' worlds.");
        Set<Style> styles = new LinkedHashSet<>();
        styles.add(style);
        for (Planner.Plan current : new Planner.Plan[]{plan, second})
        {
            if (current == null) continue;
            Gear weapon = current.equipment.get(Slot.WEAPON);
            weaponBases.add(weapon.base);
            styles.add(current.attack.style);
            // What is worn cannot be in the bag as well.
            for (Gear item : current.equipment.values()) left.computeIfPresent(item.id, (id, n) -> item.slot == Slot.AMMUNITION ? 0 : n - 1);
            cast(current);
            if (weapon.base == 12926) notes.add("Load the darts from this plan and check your scales.");
            if (weapon.ammo.length > 0)
            {
                Gear ammo = current.equipment.get(Slot.AMMUNITION);
                int available = account.count(ammo.id);
                if (available < SHOTS) flag(Check.Kind.SHORT, "Only " + available + " " + ammo.name,
                    "You have " + available + " x " + ammo.name + ". The plan counts on " + SHOTS + " shots.", false);
            }
        }
        for (String check : boss.checks) tool(check, boss, plan, second);
        spare.forEach(Runnable::run);
        place();
        for (Extra extra : extras)
        {
            notes.add(extra.note);
            if (extra.item == null) continue;
            if (extra.item.slot == Slot.AMMUNITION) ammo.add(extra.item.id);
            take(pack, extra.item.name, guarded ? Math.min(extra.amount, SHOTS) : extra.amount, extra.item.id);
            roles.put(extra.item.id, extra.role);
        }
        travel(boss, plan);
        // An easy fight does not need them, and inside the Moons' dungeon you make better ones.
        if (boss.checks.contains("snack") || boss.checks.contains("inside")) styles.clear();
        if (account.members) for (Style s : styles) boost(s);
        else if (styles.contains(Style.MELEE)) sip("Strength", false, 113, 115, 117, 119);
        Planner.Plan exposed = second != null && !protectedHead(second) ? second : plan;
        for (String check : boss.checks) potion(check, exposed, plan);
        essentials = slots();
        fill(boss, switching);
    }

    /** How many slots are taken. */
    int slots()
    {
        int n = 0;
        for (Map.Entry<Integer, Integer> e : pack.entrySet())
            n += Runes.NAMES.containsKey(e.getKey()) || STACKS.contains(e.getKey()) || ammo.contains(e.getKey()) ? 1 : e.getValue();
        return n;
    }

    /** Restores first, by what this boss asks for, and food in all that is left. */
    private void fill(Encounter boss, int switching)
    {
        int free = Math.max(0, BAG - switching - slots());
        if (boss.checks.contains("inside"))
        {
            room = "Food and potions are made inside";
            return;
        }
        List<Integer> food = Food.owned(left, account.levels[HITPOINTS], account.members, wild);
        int loot = boss.checks.contains("snack") ? Math.max(0, free - boss.food) : boss.checks.contains("chest") ? Math.min(3, free) : 0;
        free -= loot;
        int bottles = account.members ? free >= ROOMY ? boss.potions : Math.round(boss.potions * free / (float) ROOMY) : 0;
        int filled = bottles == 0 ? 0 : restores(boss, bottles);
        int eat = eat(food, free - filled, boss.foodCheck), wanted = Math.min(boss.food, free - filled);
        if (eat < wanted) flag(Check.Kind.SHORT, Check.shortage(wanted - eat, wanted, "Food"), "Still missing: " + (wanted - eat) + " x Food.", false);
        // Out of food, so a few more potions are worth more than an empty slot.
        int open = free - filled - eat;
        if (open > 0 && filled == bottles && bottles > 0) open -= pour(Math.min(open, bottles), wild ? join(BLIGHTED, PRAYER) : PRAYER);
        room = loot > 0 ? "Room for loot" : open == 0 ? "" : account.known ? "No more food in your bank" : "Open your bank to fill it";
        if (account.members) sip("Anglerfish", false, 13441);
    }

    /** How many bottles went in. */
    private int restores(Encounter boss, int bottles)
    {
        boolean drained = boss.checks.contains("restore");
        int got = 0;
        // One serum for what only a serum helps against, or a restore when there is none.
        if (drained)
        {
            got = 1 - take(pack, "Sanfew serum", 1, SERUM);
            if (got == 0) flag(Check.Kind.SHORT, "Sanfew serum missing", "Still missing: 1 x Sanfew serum.", false);
        }
        int[] order = drained ? RESTORE : PRAYER;
        got += pour(bottles - got, wild ? join(BLIGHTED, order) : order);
        int needed = (bottles + 1) / 2;
        if (got < needed) flag(Check.Kind.SHORT, Check.shortage(needed - got, needed, "Prayer potion"), "Still missing: " + (needed - got) + " x Prayer potion.", false);
        return got;
    }

    /** One kind when there is enough of it, so the bag is not a mix. */
    private int pour(int amount, int[] order)
    {
        for (int i = 0; i < order.length; i++)
        {
            // A few sips less in each bottle is a worse bag than two kinds of full ones.
            if (i >= (wild ? 7 : 3)) break;
            if (left.getOrDefault(order[i], 0) >= amount) return amount - take(pack, "Prayer potion", amount, order[i]);
        }
        return amount - take(pack, "Prayer potion", amount, order);
    }

    private static int[] join(int[] first, int[] second)
    {
        int[] all = Arrays.copyOf(first, first.length + second.length);
        System.arraycopy(second, 0, all, first.length, second.length);
        return all;
    }

    /** One kind of food when there is enough of a good one, otherwise the best of what there is. */
    private int eat(List<Integer> kinds, int amount, int hit)
    {
        if (amount <= 0 || kinds.isEmpty()) return 0;
        int hitpoints = account.levels[HITPOINTS], best = Food.heals(kinds.get(0), hitpoints), got = 0;
        List<Integer> order = kinds;
        for (int id : kinds)
        {
            if (Food.heals(id, hitpoints) < best - 2) break;
            // Karambwans go with other food, so they only stand alone when they are the best there is.
            if (Food.karambwan(id) && Food.heals(id, hitpoints) < best) continue;
            if (left.getOrDefault(id, 0) < amount) continue;
            order = List.of(id);
            break;
        }
        for (int id : order)
        {
            if (got == amount) break;
            got += amount - got - take(pack, "Food", amount - got, id);
        }
        combo(kinds, amount, hit, hitpoints);
        return got;
    }

    // TPT reserve heuristic. Exchange food slots, never increase a trip's size.
    private void combo(List<Integer> kinds, int total, int hit, int hitpoints)
    {
        int fish = wild && left.getOrDefault(Food.BLIGHTED_KARAMBWAN, 0) > 0 ? Food.BLIGHTED_KARAMBWAN : Food.KARAMBWAN;
        int spare = left.getOrDefault(fish, 0);
        if (hit <= 0 || spare == 0 || total < 8) return;
        int primary = 0;
        for (int id : kinds) if (primary == 0 && !Food.karambwan(id) && pack.containsKey(id)) primary = id;
        int heal = Food.heals(primary, hitpoints);
        if (heal < 20 || hit * 2 < heal * 3) return;
        int n = Math.min(spare, Math.min(4, total / 4) - pack.getOrDefault(fish, 0));
        n = Math.min(n, pack.get(primary) - 1);
        if (n <= 0) return;
        pack.merge(primary, -n, Integer::sum);
        left.merge(primary, n, Integer::sum);
        take(pack, "Combo food", n, fish);
        notes.add("Eat a karambwan right after other food to heal twice. Right-click one to leave them out.");
    }

    private void travel(Encounter boss, Planner.Plan plan)
    {
        if (!account.members) return;
        String fight = Fight.title(boss.name);
        int[] there = THERE.get(fight), back = BACK.get(fight);
        if (there != null && !worn(plan, there)) role("Takes you there", there);
        if (wild) return;
        if (back == null || !role("Takes you there and back", back)) role("Your way home", AWAY);
    }

    /** Takes one of these when the player has it. */
    private boolean role(String why, int... ids)
    {
        for (int id : ids)
        {
            if (left.getOrDefault(id, 0) == 0) continue;
            take(pack, why, 1, id);
            roles.putIfAbsent(id, why);
            return true;
        }
        return false;
    }

    private void boost(Style style)
    {
        if (style == Style.MELEE && !sip("Super combat", false, SUPER_COMBAT))
        {
            sip("Attack", false, ATTACK);
            sip("Strength", false, STRENGTH);
        }
        if (style == Style.RANGED) sip("Ranging", false, RANGING);
        if (style == Style.MAGIC) sip("Magic", false, MAGIC);
    }

    /** One for the bag, and a sip before leaving so the one in the bag stays full. False when the player has none. */
    private boolean sip(String label, boolean protect, int... ids)
    {
        for (int id : ids)
        {
            if (account.count(id) == 0) continue;
            // The best food is only worth eating at the bank when the bag has enough of it.
            boolean food = Food.heals(id, account.levels[HITPOINTS]) > 0;
            if (food && left.getOrDefault(id, 0) == 0) return false;
            if (!food && left.getOrDefault(id, 0) > 0) take(pack, label, 1, id);
            labels.put(id, label);
            prepot.put(id, 1);
            if (protect) protection.add(id);
            if (!food) roles.putIfAbsent(id, protect ? "Protection" : "Boost");
            return true;
        }
        if (protect) flag(Check.Kind.SHORT, label + " missing", "Still missing: 1 x " + label + ".", false);
        return false;
    }

    private static boolean protectedHead(Planner.Plan plan)
    {
        Gear head = plan == null ? null : plan.equipment.get(Slot.HEAD);
        return head != null && Set.of(12931,13197,13199).contains(head.base);
    }

    private void potion(String key, Planner.Plan exposed, Planner.Plan plan)
    {
        switch (key)
        {
            case "venom": if (!protectedHead(exposed)) sip("Anti-venom", true, ANTIVENOM); break;
            case "poison": if (!protectedHead(exposed)) sip("Antipoison", true, ANTIPOISON); break;
            case "stamina": sip("Stamina", false, 12625, 12627, 12629, 12631); break;
            case "fire":
                Gear shield = plan == null ? null : plan.equipment.get(Slot.SHIELD);
                boolean shielded = shield != null && Planner.FIRE_SHIELDS.contains(shield.base);
                if (Arrays.stream(Planner.SUPER_ANTIFIRE).anyMatch(id -> account.count(id) > 0))
                {
                    sip("Super antifire", true, Planner.SUPER_ANTIFIRE);
                    if (!shielded) flag(Check.Kind.ADVICE, "Drink a super antifire", "Drink your super antifire before you fight. This set has no dragonfire shield.", false);
                }
                else
                {
                    if (!shielded) flag(Check.Kind.SHORT, "No dragonfire protection",
                        "Its dragonfire goes right through this set. Bring a super antifire, or a dragonfire shield and an antifire.", false);
                    sip(shielded ? "Antifire" : "Super antifire", true, ANTIFIRE);
                }
                break;
            default: break;
        }
    }

    private void tool(String key, Encounter boss, Planner.Plan plan, Planner.Plan second)
    {
        switch (key)
        {
            case "crumble": utility("Crumble Undead", 39, Runes.CHAOS, 1, Runes.EARTH, 2, Runes.AIR, 2); break;
            case "shadow": shadow(); break;
            case "blast": blast(); break;
            case "spade": need("Spade", 952); break;
            case "giant": need("Giant key", 20754); break;
            case "moss": need("Mossy key", 22374); break;
            case "axe": tool("Axe or secateurs", 5329,7409,1351,1349,1353,1355,1357,1359,6739,13241); break;
            case "hammer": tool("Hammer", 2347,25644); break;
            case "rock": tool("Rock hammer", 4162,21742); break;
            case "grapple":
                need("Mith grapple", 9419);
                if (weaponBases.stream().noneMatch(base -> Arrays.stream(CROSSBOWS).anyMatch(id -> id == base)))
                {
                    if (role("Shoots the grapple", CROSSBOWS)) break;
                    flag(Check.Kind.SHORT, "Crossbow missing", "You need a crossbow to shoot the grapple across.", false);
                }
                break;
            case "rope": request("Rope", 2, 954); break;
            case "light":
                if (!worn(plan, 13137, 13138, 13139, 13140, 5013, 9804, 9805, 20720) &&
                    !role("Your light", 13140, 13139, 13138, 13137, 9065, 4702, 4550, 5013, 4539, 4534, 4531, 4524, 9804, 9805, 20720, 33))
                    flag(Check.Kind.SHORT, "Light source missing", "It is dark down there and you have nothing that gives light.", false);
                break;
            case "web":
                if (none(plan, second, weapon -> Arrays.stream(weapon.attacks).anyMatch(a -> a.type.equals("slash")))) role("Cuts the webs", 946);
                break;
            case "floor":
                if (!worn(plan, 23037, 22951, 21643)) role("For the hot floor", 22951, 23037, 21643);
                break;
            case "bind":
                if (account.levels[Account.MAGIC] >= 79 && account.count(ENTANGLE_SACK) > 0) stack("Freezes with Entangle", ENTANGLE_SACK, SACKS);
                else if (account.levels[Account.MAGIC] >= 58 && account.count(ICE_SACK) > 0) stack("Freezes with ice spells", ICE_SACK, SACKS);
                break;
            case "bag": role("Holds your loot", 11941, 22586); break;
            case "blackstone": need("Blackstone fragment", 28357, 28356); break;
            case "totem": need("Dark totem", 19685); break;
            case "lockpick": role("Gets you into the axe hut to hide", 1523); break;
            case "explosive": if (account.count(EXPLOSIVE) > 0) stack("Wakes it right away", EXPLOSIVE, 100); break;
            case "mask":
                Gear head = plan == null ? null : plan.equipment.get(Slot.HEAD);
                if (head == null || !Planner.MASKS.contains(head.base)) flag(Check.Kind.SHORT, "Face mask missing",
                    "Wear a face mask or a Slayer helmet against the smoke.", false);
                break;
            case "venom": case "poison": case "fire": case "stamina": case "restore": case "inside": case "snack": case "chest": case "tail": case "acid": break;
            default: throw new IllegalArgumentException(key);
        }
    }

    private static boolean none(Planner.Plan plan, Planner.Plan second, java.util.function.Predicate<Gear> fits)
    {
        for (Planner.Plan p : new Planner.Plan[]{plan, second}) if (p != null && fits.test(p.equipment.get(Slot.WEAPON))) return false;
        return true;
    }

    private static boolean worn(Planner.Plan plan, int... ids)
    {
        return plan != null && plan.equipment.values().stream().anyMatch(g -> Arrays.stream(ids).anyMatch(id -> id == g.id || id == g.base));
    }

    private void stack(String why, int id, int amount)
    {
        take(pack, why, amount, id);
        roles.put(id, why);
    }

    /** The spell this set attacks with. */
    private void cast(Planner.Plan plan)
    {
        Cast cast = plan.cast;
        if (cast == null) return;
        int staff = plan.equipment.get(Slot.WEAPON).base;
        Gear shield = plan.equipment.get(Slot.SHIELD);
        int book = shield == null ? 0 : shield.base;
        Map<Integer, Integer> cost = Runes.pay(cast.cost(staff, book), this::available, SHOTS, runes.keySet());
        // No more of one rune than the others allow.
        int casts = (int) Math.min(guarded ? SHOTS : CASTS, Runes.casts(cost, this::available));
        for (int rune : cost.keySet()) want(rune, Math.max(casts, SHOTS) * cost.get(rune), SHOTS * cost.get(rune), true);
        if (pouch > 0 && casts > 0 && casts < ENOUGH) spare.add(() -> takeOver(cast, casts, staff, book));
    }

    /** Too few for a whole trip. The next spell down can go on, as long as its runes fit in the pouch as well. */
    private void takeOver(Cast cast, int casts, int staff, int book)
    {
        // Anything under a blast is not worth the runes at a boss.
        for (Cast next = cast.below(); next != null && next.spell.ordinal() <= Spell.BLAST.ordinal(); next = next.below())
        {
            Map<Integer, Integer> then = Runes.pay(next.cost(staff, book), rune -> available(rune) - runes.getOrDefault(rune, 0), SHOTS, runes.keySet());
            if (Runes.casts(then, rune -> available(rune) - runes.getOrDefault(rune, 0)) < SHOTS) continue;
            Set<Integer> kinds = new HashSet<>(runes.keySet());
            kinds.addAll(then.keySet());
            if (kinds.size() > Pouch.capacity(pouch)) return;
            for (int rune : then.keySet()) want(rune, (CASTS - casts) * then.get(rune), rune == next.spell.rune ? SHOTS : 0, false);
            notes.add("You have runes for " + casts + " casts of " + cast.label() + ". After that, go on with " + next.label() + ".");
            return;
        }
    }

    /** In the bank, in the bag and in the pouch if it comes along. */
    private long available(int rune)
    {
        return account.stock.getOrDefault(rune, 0) + (pouch > 0 ? (long) contained.getOrDefault(rune, 0) : 0);
    }

    /** A spell for one moment of the fight, as far as the player can cast it at all. */
    private boolean utility(String name, int level, int... runesAndAmounts)
    {
        if (account.levels[Account.MAGIC] < level) return false;
        Map<Integer, Integer> cost = Runes.pay(Runes.cost(runesAndAmounts), this::available, UTILITY, runes.keySet());
        if (Runes.casts(cost, this::available) < 10) return false;
        for (int rune : cost.keySet()) want(rune, UTILITY * cost.get(rune), 10 * cost.get(rune), false);
        spells.add(name);
        return true;
    }

    private void shadow()
    {
        if (!account.completed("DESERT_TREASURE_I")) return;
        if (!utility("Shadow Barrage", 88, Runes.SOUL, 3, Runes.DEATH, 4, Runes.BLOOD, 2, Runes.AIR, 4) &&
            !utility("Shadow Blitz", 76, Runes.SOUL, 2, Runes.DEATH, 2, Runes.BLOOD, 2, Runes.AIR, 2) &&
            !utility("Shadow Burst", 64, Runes.SOUL, 2, Runes.DEATH, 2, Runes.CHAOS, 4, Runes.AIR, 1))
            utility("Shadow Rush", 52, Runes.SOUL, 1, Runes.DEATH, 2, Runes.CHAOS, 2, Runes.AIR, 1);
    }

    /** Water for the fire elementals and fire for the ice ones. */
    private void blast()
    {
        if (!utility("Fire Blast", 59, Runes.DEATH, 1, Runes.FIRE, 5, Runes.AIR, 4)) utility("Fire Bolt", 35, Runes.CHAOS, 1, Runes.FIRE, 4, Runes.AIR, 3);
        if (!utility("Water Blast", 47, Runes.DEATH, 1, Runes.WATER, 3, Runes.AIR, 3)) utility("Water Bolt", 23, Runes.CHAOS, 1, Runes.WATER, 2, Runes.AIR, 2);
    }

    /** Without enough of a rune, the plan says how much is missing. */
    private void want(int rune, int amount, int needed, boolean vital)
    {
        long available = available(rune);
        if (vital && available < needed) flag(Check.Kind.SHORT, Check.shortage((int) (needed - available), needed, Runes.NAMES.get(rune) + " rune"),
            "Still missing: " + (needed - available) + " x " + Runes.NAMES.get(rune) + " rune.", false);
        if (available == 0) return;
        runes.merge(rune, (int) Math.min(available, amount), (a, b) -> (int) Math.min(available, (long) a + b));
        least.merge(rune, (int) Math.min(available, needed), (a, b) -> (int) Math.min(available, (long) a + b));
    }

    /** Runes go in the pouch as far as it has room for their kinds, and what is left goes in the bag. */
    private void place()
    {
        boolean use = pouch > 0 && (runes.size() > 1 || runes.keySet().stream().anyMatch(contained::containsKey));
        int room = use ? Pouch.capacity(pouch) : 0;
        if (use)
        {
            pack.put(pouch, 1);
            labels.put(pouch, "Rune pouch");
            left.merge(pouch, -1, Integer::sum);
        }
        for (int rune : runes.keySet())
        {
            labels.put(rune, Runes.NAMES.get(rune) + " rune");
            if (room-- > 0) inside.put(rune, runes.get(rune));
            else take(pack, Runes.NAMES.get(rune) + " rune", runes.get(rune), rune);
        }
        if (use)
        {
            notes.add("Your rune pouch holds " + contents() + ".");
            // The game has no room for another kind until one is taken out.
            Set<Integer> kinds = new HashSet<>(contained.keySet());
            kinds.addAll(inside.keySet());
            if (kinds.size() > Pouch.capacity(pouch)) notes.add("Empty your rune pouch before you fill it. It holds other runes now.");
        }
        if (!spells.isEmpty()) notes.add("You carry runes for about " + UTILITY + " casts of " + String.join(" and ", spells) + ".");
    }

    /** "500 wrath, 3,500 air", most important first. */
    String contents()
    {
        return list(inside);
    }

    private static String list(Map<Integer, Integer> runes)
    {
        List<String> parts = runes.entrySet().stream().map(e -> String.format(java.util.Locale.ROOT, "%,d %s", e.getValue(),
            Runes.NAMES.get(e.getKey()).toLowerCase(java.util.Locale.ROOT))).collect(Collectors.toList());
        return String.join(", ", parts);
    }

    /** Runes that still have to go in the pouch, or nothing once it holds enough for a trip. */
    Map<Integer, Integer> unfilled()
    {
        Map<Integer, Integer> add = new LinkedHashMap<>();
        if (inside.keySet().stream().noneMatch(rune -> contained.getOrDefault(rune, 0) < least.get(rune))) return add;
        inside.forEach((rune, amount) ->
        {
            int more = amount - contained.getOrDefault(rune, 0);
            if (more > 0) add.put(rune, more);
        });
        return add;
    }

    /** Everything to take out of the bank for the bag, with the runes for the pouch right behind it. */
    Set<Integer> list()
    {
        Set<Integer> all = new LinkedHashSet<>();
        for (int id : pack.keySet())
        {
            all.add(id);
            if (id == pouch) all.addAll(unfilled().keySet());
        }
        return all;
    }

    /** What to put in the pouch, in words, or nothing. */
    String filling()
    {
        return list(unfilled());
    }

    static String readable(String code)
    {
        String text = code.replace('_', ' ').toLowerCase(java.util.Locale.ROOT);
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    /** Something that is not in order. It stays until the account or the plan changes. */
    void flag(Check.Kind kind, String brief, String text, boolean personal)
    {
        checks.add(new Check(kind, brief, text, personal));
        missing.add(text);
    }

    /** Nothing has been looked for yet. */
    void unread()
    {
        checks.clear();
        missing.clear();
    }

    private void tool(String label, int... ids)
    {
        for (int id : ids)
        {
            if (!weaponBases.contains(id)) continue;
            notes.add("No " + label.toLowerCase(java.util.Locale.ROOT) + " needed. Your weapon does that job.");
            return;
        }
        need(label, ids);
    }

    private void need(String label, int... ids)
    {
        request(label, 1, ids);
    }

    private void request(String label, int amount, int... ids)
    {
        int shortage = take(pack, label, amount, ids);
        if (shortage > 0) flag(Check.Kind.SHORT, Check.shortage(shortage, amount, label), "Still missing: " + shortage + " x " + label + ".", false);
    }

    /** How many could not be found. */
    private int take(Map<Integer, Integer> target, String label, int amount, int... ids)
    {
        for (int id : ids)
        {
            if (amount <= 0) break;
            int have = left.getOrDefault(id, 0);
            if (have <= 0) continue;
            int used = Math.min(have, amount);
            left.put(id, have - used);
            labels.put(id, label);
            target.merge(id, used, Integer::sum);
            amount -= used;
        }
        return amount;
    }
}
