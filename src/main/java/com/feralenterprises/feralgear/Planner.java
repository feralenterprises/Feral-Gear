package com.feralenterprises.feralgear;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import static com.feralenterprises.feralgear.Catalog.*;

/** Compare compatible weapon, stance and set combinations, then improve free slots. */
final class Planner
{
    enum Mode
    {
        DPS(1, 0), BALANCED(.95, 500), DEFENSIVE(.85, 0);

        final double floor, damageWeight;
        Mode(double floor, double damageWeight)
        {
            this.floor = floor;
            this.damageWeight = damageWeight;
        }
    }

    static final class Plan
    {
        final Map<Slot, Gear> equipment;
        final Attack attack;
        final Cast cast;
        final Spell spell;
        final Combat.Result result;
        final int utility;

        Plan(Map<Slot, Gear> equipment, Attack attack, Cast cast, Combat.Result result, int utility)
        {
            this.equipment = Map.copyOf(equipment);
            this.attack = attack;
            this.cast = cast;
            spell = cast == null ? null : cast.spell;
            this.result = result;
            this.utility = utility;
        }

        boolean beats(Plan other)
        {
            return other == null || result.dps > other.result.dps ||
                result.dps == other.result.dps && utility > other.utility;
        }
    }

    private final Map<Slot, List<Gear>> candidates = new EnumMap<>(Slot.class);
    private final Account account;
    private final Encounter boss;
    private final boolean task, prayer;
    private final Set<Integer> costly = new java.util.HashSet<>();
    private final int allowance;
    static final Set<Integer> FIRE_SHIELDS = Set.of(1540, 11283, 22002, 21633);
    /** Dragonfire does nothing at all after one of these, so the shield can stay home. */
    static final int[] SUPER_ANTIFIRE = {22209, 22212, 22215, 22218, 21978, 21981, 21984, 21987};
    static final Set<Integer> MASKS = Set.of(11864, 11865, 4164);
    /** Helm, body, greaves, gloves and boots. Only all five together stop a lizardman's acid. */
    static final Set<Integer> SHAYZIEN = Set.of(13379, 13381, 13380, 13377, 13378);

    Planner(Catalog catalog, Account account, Encounter boss, boolean task, boolean prayer)
    {
        this(catalog, account, boss, task, prayer, null);
    }

    Planner(Catalog catalog, Account account, Encounter boss, boolean task, boolean prayer, Risk.Policy policy)
    {
        allowance = policy == null ? Integer.MAX_VALUE : policy.data.slots(policy.options);
        this.account = account;
        this.boss = boss;
        this.task = task;
        this.prayer = prayer;
        for (Slot slot : Slot.values()) candidates.put(slot, new ArrayList<>());
        account.stock.keySet().stream().sorted().forEach(id ->
        {
            Gear gear = catalog.gear.get(id);
            if (gear == null || !gear.usable(account)) return;
            if (policy != null && gear.slot != Slot.AMMUNITION && policy.costly(id)) costly.add(id);
            candidates.get(gear.slot).add(gear);
        });
    }

    Plan best(Style selected)
    {
        return best(selected, Mode.DPS);
    }

    Plan best(Style selected, Mode mode)
    {
        Plan plan = best(selected, mode, shielded());
        // Without anything for one hand, a set without the shield is still worth showing.
        if (plan == null && shielded()) plan = best(selected, mode, false);
        // Nothing for the styles that suit this boss. One that works beats an empty page.
        if (plan == null && selected == null)
            for (Style style : Style.values())
            {
                Plan other = boss.spare.contains(style.code) ? best(style, mode) : null;
                if (other != null && other.beats(plan)) plan = other;
            }
        return plan;
    }

    /** Without a super antifire, only a dragonfire shield makes the fire bearable. */
    private boolean shielded()
    {
        return boss.checks.contains("fire") && java.util.Arrays.stream(SUPER_ANTIFIRE).noneMatch(id -> account.count(id) > 0) &&
            candidates.get(Slot.SHIELD).stream().anyMatch(shield -> FIRE_SHIELDS.contains(shield.base) && cost(shield) <= allowance);
    }

    /** The whole suit against acid, or nothing. Who asks for the most damage goes without. */
    private Map<Slot, Gear> suit(Mode mode)
    {
        Map<Slot, Gear> suit = new EnumMap<>(Slot.class);
        if (mode == Mode.DPS || !boss.checks.contains("acid")) return suit;
        for (Slot slot : new Slot[]{Slot.HEAD, Slot.BODY, Slot.LEGS, Slot.HANDS, Slot.FEET}) putFirst(suit, slot, SHAYZIEN);
        if (suit.size() < SHAYZIEN.size()) suit.clear();
        return suit;
    }

    private Plan best(Style selected, Mode mode, boolean shielded)
    {
        Map<Slot, Gear> suit = suit(mode);
        Set<Slot> locked = java.util.EnumSet.of(Slot.WEAPON, Slot.AMMUNITION);
        locked.addAll(suit.keySet());
        if (boss.checks.contains("mask")) locked.add(Slot.HEAD);
        if (shielded) locked.add(Slot.SHIELD);
        List<Plan> seeds = new ArrayList<>();
        Plan best = null;
        for (Gear weapon : candidates.get(Slot.WEAPON))
        {
            if ((weapon.base == 28792 || weapon.base == 28794 || weapon.base == 28796)
                && !boss.name.equals("Scurrius")) continue;
            if (shielded && weapon.twoHanded) continue;
            for (Attack attack : weapon.attacks)
            {
                if (selected == null ? !boss.order.contains(attack.style.code) : attack.style != selected || !boss.allows(selected)) continue;
                if (attack.style == Style.MELEE && boss.name.equals("Corporeal Beast") && !weapon.name.contains("spear") &&
                    !weapon.name.contains("halberd")) continue;
                List<Cast> casts = attack.stance.equals("cast") ? Cast.choices(account, weapon.base, boss)
                    : java.util.Collections.singletonList(null);
                List<Map<Slot, Gear>> qualified = new ArrayList<>();
                for (Gear ammo : weapon.ammo.length == 0 ? java.util.Collections.<Gear>singletonList(null) : ammo(weapon, attack))
                {
                    EnumMap<Slot, Gear> fixed = new EnumMap<>(Slot.class);
                    fixed.putAll(suit);
                    fixed.put(Slot.WEAPON, weapon);
                    if (ammo != null) fixed.put(Slot.AMMUNITION, ammo);
                    qualified.add(fixed);
                }
                if (qualified.isEmpty()) continue;
                if (boss.checks.contains("mask")) qualified = qualify(qualified, Slot.HEAD, MASKS);
                if (shielded) qualified = qualify(qualified, Slot.SHIELD, FIRE_SHIELDS);
                for (Cast spell : casts)
                for (Map<Slot, Gear> protection : qualified)
                for (Map<Slot, Gear> seed : sets(protection, attack.style))
                {
                    if (cost(seed) > allowance) continue;
                    Plan plan = improve(seed, attack, spell);
                    if (plan.beats(best)) best = plan;
                    if (mode != Mode.DPS) seeds.add(plan);
                }
            }
        }
        if (best == null || mode == Mode.DPS || best.result.dps <= 0) return best;
        double peak = best.result.dps;
        // Include the balanced winner in the defensive search, so protection never goes backwards.
        for (Mode pass : new Mode[]{Mode.BALANCED, Mode.DEFENSIVE})
        {
            Plan winner = best;
            for (Plan seed : seeds)
            {
                if (seed.result.dps < peak * pass.floor) continue;
                Plan candidate = protect(seed, pass, peak, locked);
                if (better(candidate, winner, pass, peak)) winner = candidate;
            }
            best = winner;
            if (pass == mode) break;
            seeds.add(best);
        }
        return best;
    }

    private boolean better(Plan a, Plan b, Mode mode, double peak)
    {
        double diff = a.utility - b.utility + 60 * mode.damageWeight * (a.result.dps - b.result.dps) / peak;
        return diff > 1e-9 || Math.abs(diff) <= 1e-9 && a.beats(b);
    }

    // Score whole kits after each swap. Never spend the damage allowance once per slot.
    private Plan protect(Plan seed, Mode mode, double peak, Set<Slot> locked)
    {
        Plan current = seed;
        EnumMap<Slot, Gear> gear = new EnumMap<>(Slot.class);
        gear.putAll(seed.equipment);
        Gear weapon = gear.get(Slot.WEAPON);
        for (int step = 0; step < Slot.values().length; step++)
        {
            Plan winner = current;
            int spent = cost(gear);
            for (Slot slot : Slot.values())
            {
                if (locked.contains(slot) || slot == Slot.SHIELD && weapon.twoHanded) continue;
                Gear old = gear.get(slot);
                for (Gear option : candidates.get(slot))
                {
                    if (option == old || spent - cost(old) + cost(option) > allowance) continue;
                    int score = current.utility - utility(old) + utility(option);
                    if (mode == Mode.DEFENSIVE && score < winner.utility) continue;
                    gear.put(slot, option);
                    Combat.Result result = Combat.calculate(account, boss, gear, seed.attack, seed.cast, task, prayer);
                    if (result.dps < peak * mode.floor) continue;
                    Plan candidate = new Plan(gear, seed.attack, seed.cast, result, score);
                    if (better(candidate, winner, mode, peak)) winner = candidate;
                }
                if (old == null) gear.remove(slot);
                else gear.put(slot, old);
            }
            if (winner == current) break;
            current = winner;
            gear.clear();
            gear.putAll(current.equipment);
        }
        return current;
    }

    // Compare full kits for every qualifying variant. With no coverage, keep
    // the unprotected preview and let Supplies report the missing mechanic.
    private List<Map<Slot, Gear>> qualify(List<Map<Slot, Gear>> seeds, Slot slot, Set<Integer> valid)
    {
        List<Map<Slot, Gear>> result = new ArrayList<>();
        for (Gear item : candidates.get(slot))
        {
            if (!valid.contains(item.base)) continue;
            for (Map<Slot, Gear> seed : seeds)
            {
                if (cost(seed) + cost(item) > allowance) continue;
                Map<Slot, Gear> copy = new EnumMap<>(seed);
                copy.put(slot, item);
                result.add(copy);
            }
        }
        return result.isEmpty() ? seeds : result;
    }

    /** Up to three kinds worth trying. What lasts a trip goes first, and an enchantment can beat plain strength. */
    private List<Gear> ammo(Gear weapon, Attack attack)
    {
        List<Gear> fits = new ArrayList<>();
        int most = 0;
        for (Gear option : candidates.get(Slot.AMMUNITION))
        {
            if (!weapon.accepts(option)) continue;
            fits.add(option);
            most = Math.max(most, shots(option));
        }
        int enough = most;
        fits.removeIf(option -> shots(option) < enough);
        Map<Gear, Double> damage = new java.util.HashMap<>();
        for (Gear option : fits) damage.put(option, Combat.calculate(account, boss,
            Map.of(Slot.WEAPON, weapon, Slot.AMMUNITION, option), attack, null, task, prayer).dps);
        fits.sort(java.util.Comparator.comparing((Gear option) -> -damage.get(option)).thenComparing(option -> -account.count(option.id)));
        return fits.size() > 3 ? fits.subList(0, 3) : fits;
    }

    private int shots(Gear ammo)
    {
        return Math.min(Supplies.SHOTS, account.count(ammo.id));
    }

    /** Better ammo that would not last the trip can still open the fight. */
    void compareOpening(Plan plan, Supplies supplies)
    {
        if (plan == null) return;
        Gear weapon = plan.equipment.get(Slot.WEAPON);
        if (weapon.ammo.length == 0) return;
        Gear chosen = plan.equipment.get(Slot.AMMUNITION), first = null;
        double damage = plan.result.dps;
        for (Gear item : candidates.get(Slot.AMMUNITION))
        {
            if (item == chosen || !weapon.accepts(item) || shots(item) >= shots(chosen)) continue;
            double dps = with(plan, item).result.dps;
            if (dps <= damage) continue;
            damage = dps;
            first = item;
        }
        if (first != null) supplies.notes.add(String.format(java.util.Locale.ROOT,
            "Start with your %2$d x %1$s for %3$.2f DPS. %4$s lasts longer.", first.name, account.count(first.id), damage, chosen.name));
    }

    private Plan with(Plan plan, Gear ammo)
    {
        Map<Slot, Gear> gear = new EnumMap<>(plan.equipment);
        gear.put(Slot.AMMUNITION, ammo);
        return rescore(gear, plan);
    }

    /** What this set needs next to it for one moment of the fight. */
    List<Supplies.Extra> extras(Plan plan)
    {
        List<Supplies.Extra> extras = new ArrayList<>();
        if (plan == null) return extras;
        Supplies.Extra finish = finish(plan);
        if (finish != null) extras.add(finish);
        if (!suit(Mode.BALANCED).isEmpty())
        {
            boolean on = plan.equipment.values().stream().filter(g -> SHAYZIEN.contains(g.base)).count() == SHAYZIEN.size();
            extras.add(new Supplies.Extra(null, 0, "", on ? "All of your Shayzien armour is on, because it stops their acid. Max DPS in Settings leaves it out." :
                "You own all of it. Balanced in Settings wears it, for a slower and much safer trip."));
        }
        if (boss.checks.contains("tail"))
        {
            boolean earth = plan.cast != null && plan.cast.element == Cast.Element.EARTH;
            boolean crush = java.util.Arrays.stream(plan.equipment.get(Slot.WEAPON).attacks).anyMatch(attack -> attack.type.equals("crush"));
            Gear hammer = earth || crush ? null : crusher();
            if (hammer != null) extras.add(new Supplies.Extra(hammer, 1, "For the tail", "Hit the tail with your " + hammer.name + ". Only crush and earth spells do real damage to it."));
            else if (earth) extras.add(new Supplies.Extra(null, 0, "", "Your earth spells work on the tail as well."));
        }
        return extras;
    }

    /** The best weapon there is to crush with. */
    private Gear crusher()
    {
        Gear best = null;
        double damage = 0;
        for (Gear weapon : candidates.get(Slot.WEAPON))
            for (Attack attack : weapon.attacks)
            {
                if (!attack.type.equals("crush")) continue;
                double dps = Combat.calculate(account, boss, Map.of(Slot.WEAPON, weapon), attack, null, task, prayer).dps;
                if (dps <= damage) continue;
                damage = dps;
                best = weapon;
            }
        return best;
    }

    /** Ruby bolts take a share of what is left, so near the end other bolts do more. Null when it is not worth a switch. */
    private Supplies.Extra finish(Plan plan)
    {
        if (plan.equipment.get(Slot.WEAPON).ammo.length == 0) return null;
        Gear chosen = plan.equipment.get(Slot.AMMUNITION), weapon = plan.equipment.get(Slot.WEAPON), best = null;
        if (chosen.enchantment != Enchantment.RUBY) return null;
        Combat.Result other = null;
        for (Gear item : candidates.get(Slot.AMMUNITION))
        {
            if (item.enchantment == Enchantment.RUBY || !weapon.accepts(item) || shots(item) < Supplies.SHOTS / 2) continue;
            Combat.Result result = with(plan, item).result;
            // Diamond bolts are what everyone has, so the dear ones have to earn it.
            double worth = result.dps * (item.enchantment == Enchantment.DIAMOND ? 1.05 : 1);
            if (other != null && worth <= other.dps * (best.enchantment == Enchantment.DIAMOND ? 1.05 : 1)) continue;
            other = result;
            best = item;
        }
        if (best == null) return null;
        int health = Combat.turn(boss, weapon.base, plan.result, other);
        return health * 10 < boss.hitpoints || health * 10 > boss.hitpoints * 9 ? null : new Supplies.Extra(best, 3 * Supplies.SHOTS, "For the end of the fight",
            "Ruby bolts do most while it is healthy. Go on with " + best.name.toLowerCase(java.util.Locale.ROOT) + " from about " + health + " health.");
    }

    private void putFirst(Map<Slot, Gear> gear, Slot slot, Set<Integer> ids)
    {
        for (Gear option : candidates.get(slot))
        {
            if (ids.contains(option.base))
            {
                gear.put(slot, option);
                return;
            }
        }
    }

    private List<Map<Slot, Gear>> sets(Map<Slot, Gear> fixed, Style style)
    {
        List<Map<Slot, Gear>> result = new ArrayList<>();
        result.add(fixed);
        // Salve and the task effect are alternatives. Give each a fresh search over the other slots.
        if (task && boss.traits.contains("undead"))
            for (Gear neck : candidates.get(Slot.NECK))
                if (Combat.salve(boss, neck.base, style))
                {
                    Map<Slot, Gear> seed = new EnumMap<>(fixed);
                    seed.put(Slot.NECK, neck);
                    result.add(seed);
                }
        if (fixed.containsKey(Slot.HEAD)) return result;
        int helm = style == Style.MELEE ? 11665 : style == Style.RANGED ? 11664 : 11663;
        addSet(result, fixed, helm, 8839, 8840, 8842);
        addSet(result, fixed, helm, 13072, 13073, 8842);
        addSet(result, fixed, helm, 13072, 8840, 8842);
        addSet(result, fixed, helm, 8839, 13073, 8842);
        if (Combat.obsidian(fixed.get(Slot.WEAPON).base)) addSet(result, fixed, 21298, 21301, 21304);
        int weapon = fixed.get(Slot.WEAPON).base;
        if (Combat.crystal(weapon)) addSet(result, fixed, 23971, 23975, 23979);
        // These only do something together, so one piece at a time never finds them.
        if (weapon == 4755) addSet(result, fixed, 4753, 4757, 4759);
        if (weapon == 28997) addSet(result, fixed, 29028, 29022, 29025);
        return result;
    }

    private void addSet(List<Map<Slot, Gear>> result, Map<Slot, Gear> fixed, int... ids)
    {
        EnumMap<Slot, Gear> set = new EnumMap<>(fixed);
        Slot[] slots = { Slot.HEAD, Slot.BODY, Slot.LEGS, Slot.HANDS };
        for (int i = 0; i < ids.length; i++)
        {
            putFirst(set, slots[i], Set.of(ids[i]));
            if (!set.containsKey(slots[i])) return;
        }
        result.add(set);
    }

    private int cost(Gear piece)
    {
        return piece != null && costly.contains(piece.id) ? 1 : 0;
    }

    private int cost(Map<Slot, Gear> gear)
    {
        if (costly.isEmpty()) return 0;
        int used = 0;
        for (Gear g : gear.values()) used += cost(g);
        return used;
    }

    // Start each weapon with affordable alternatives. Spend each remaining allowance
    // on the largest whole-loadout improvement, then refit the inexpensive pieces.
    private Plan improve(Map<Slot, Gear> fixed, Attack attack, Cast spell)
    {
        Plan current = fill(fixed, attack, spell);
        if (costly.isEmpty()) return current;
        Map<Slot, Gear> locked = new EnumMap<>(fixed);
        while (cost(locked) < allowance)
        {
            Map<Slot, Gear> trial = new EnumMap<>(current.equipment);
            Gear upgrade = null;
            double damage = current.result.dps;
            int score = current.utility;
            for (Slot slot : Slot.values())
            {
                if (locked.containsKey(slot) || slot == Slot.SHIELD && trial.get(Slot.WEAPON).twoHanded) continue;
                Gear old = trial.get(slot);
                for (Gear g : candidates.get(slot))
                {
                    if (cost(g) == 0) continue;
                    trial.put(slot, g);
                    double dps = Combat.calculate(account, boss, trial, attack, spell, task, prayer).dps;
                    int value = current.utility - utility(old) + utility(g);
                    if (dps > damage || dps == damage && value > score)
                    {
                        damage = dps;
                        score = value;
                        upgrade = g;
                    }
                }
                if (old == null) trial.remove(slot);
                else trial.put(slot, old);
            }
            if (upgrade == null) break;
            locked.put(upgrade.slot, upgrade);
            trial.put(upgrade.slot, upgrade);
            Plan selected = rescore(trial, current);
            Plan refit = fill(locked, attack, spell);
            current = refit.beats(selected) ? refit : selected;
        }
        return current;
    }

    private Plan fill(Map<Slot, Gear> fixed, Attack attack, Cast spell)
    {
        EnumMap<Slot, Gear> gear = new EnumMap<>(fixed);
        Gear weapon = gear.get(Slot.WEAPON);
        Combat.Result current = Combat.calculate(account, boss, gear, attack, spell, task, prayer);
        for (int pass = 0; pass < 2; pass++)
        {
            boolean changed = false;
            for (Slot slot : Slot.values())
            {
                if (fixed.containsKey(slot) || slot == Slot.SHIELD && weapon.twoHanded) continue;
                Gear old = gear.get(slot);
                Gear choice = old;
                for (Gear item : candidates.get(slot))
                {
                    if (item == old || cost(item) != 0 || slot == Slot.AMMUNITION && (item.ranged != 0 || item.base == 28991)) continue;
                    gear.put(slot, item);
                    Combat.Result test = Combat.calculate(account, boss, gear, attack, spell, task, prayer);
                    if (test.dps > current.dps || test.dps == current.dps && utility(item) > utility(choice))
                    {
                        current = test;
                        choice = item;
                    }
                }
                if (choice == null) gear.remove(slot);
                else gear.put(slot, choice);
                if (choice != old) changed = true;
            }
            if (!changed) break;
        }
        int utility = gear.values().stream().mapToInt(this::utility).sum();
        return new Plan(gear, attack, spell, current, utility);
    }

    /** Score gear exactly as given, with the attack and spell that suit it best here. */
    Plan measure(Map<Slot, Gear> gear)
    {
        Gear weapon = gear.get(Slot.WEAPON);
        Gear ammo = gear.get(Slot.AMMUNITION);
        if (weapon.ammo.length > 0 && (ammo == null || !weapon.accepts(ammo))) return null;
        int utility = gear.values().stream().mapToInt(this::utility).sum();
        Plan best = null;
        for (Attack attack : weapon.attacks)
        {
            if (!boss.allows(attack.style)) continue;
            List<Cast> casts = attack.stance.equals("cast") ? Cast.choices(account, weapon.base, boss) :
                java.util.Collections.singletonList(null);
            for (Cast cast : casts)
            {
                Plan plan = new Plan(gear, attack, cast, Combat.calculate(account, boss, gear, attack, cast, task, prayer), utility);
                if (plan.beats(best)) best = plan;
            }
        }
        return best;
    }

    Plan rescore(Map<Slot, Gear> gear, Plan basis)
    {
        return new Plan(gear, basis.attack, basis.cast,
            Combat.calculate(account, boss, gear, basis.attack, basis.cast, task, prayer),
            gear.values().stream().mapToInt(this::utility).sum());
    }

    private int utility(Gear item)
    {
        if (item == null) return 0;
        int sum = 0;
        for (int i = 0; i < boss.threats.length(); i++)
            sum += item.protection["slcrm".indexOf(boss.threats.charAt(i))];
        // Mean relevant defence plus three points per prayer bonus, in sixtieths.
        return sum * (60 / boss.threats.length()) + item.prayer * 180;
    }
}
