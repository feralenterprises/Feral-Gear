package com.feralenterprises.feralgear;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import static com.feralenterprises.feralgear.Catalog.*;
import static com.feralenterprises.feralgear.Catalog.Slot.*;
import static com.feralenterprises.feralgear.Planner.Plan;

/** One starting loadout and at most one reversible, owned switch. */
final class Hybrid
{
    /** The least food a set for a second style has to leave room for. */
    private static final int LEAST_FOOD = 6;
    /** What a trip takes of ammo, where nobody can take it from you. */
    private static final int STACK = 3 * Supplies.SHOTS;
    private static final java.util.Set<Integer> UNCHARGED = java.util.Set.of(
        22542, 22547, 22552, 27652, 27657, 27662, 27676, 27785);
    final Fight fight;
    final Encounter target, other;
    final String primary, secondary;
    /** One set does best on both forms, so there is nothing to switch to. */
    final boolean one;
    final Plan main, swap;
    final Map<Integer, Integer> bring, back;
    final Supplies supplies;
    private final Map<Integer, Integer> projectiles = new LinkedHashMap<>();

    Hybrid(Catalog data, Account a, Fight fight, Style style, Planner.Mode mode, boolean task,
           boolean prayer, Options options)
    {
        this(data, a, fight, style, mode, task, prayer, options, null);
    }

    Hybrid(Catalog data, Account a, Fight fight, Style style, Planner.Mode mode, boolean task,
           boolean prayer, Options options, Risk.Policy policy)
    {
        this.fight = fight;
        // Asked for a style that only the other form is weak to, the plan starts with that form.
        boolean reverse = style != null && !fight.adaptive && fight.second != null && style != fight.start && fight.second.order.contains(style.code);
        Encounter first = reverse ? fight.second : fight.first;
        Encounter second = reverse ? fight.first : fight.second;
        // Out of reach of melee, whatever does the most to that form is the set to start with.
        Style initial = style != null ? style : fight.start == Style.MELEE ? Style.MELEE : null;
        Planner original = new Planner(data, a, first, task, prayer, policy);
        Plan base = original.best(initial, mode);
        List<Plan> sets = new ArrayList<>();
        Planner next = null;
        boolean paired = second != null && options.hybrid;
        if (second != null && !fight.adaptive && (paired || base == null && style == null))
        {
            next = new Planner(data, a, second, task, prayer, policy);
            for (Style option : Style.values())
                if (reverse ? option == fight.start : option != fight.start && second.order.contains(option.code)) add(sets, next.best(option, mode));
            if (base == null && !sets.isEmpty() && style == null)
            {
                base = sets.stream().reduce((x, y) -> y.beats(x) ? y : x).get();
                sets.clear();
                reverse = true;
                first = fight.second;
                second = fight.first;
                original = next;
                next = new Planner(data, a, second, task, prayer, policy);
            }
        }
        else if (paired && fight.adaptive && base != null)
        {
            next = original;
            for (Style option : Style.values())
                if (option != base.attack.style && first.order.contains(option.code)) add(sets, next.best(option, mode));
        }
        target = first;
        other = second;
        primary = reverse ? fight.change : fight.opening;
        secondary = reverse ? fight.opening : fight.change;
        Style supplyStyle = base == null ? initial : base.attack.style;
        if (supplyStyle == null)
            for (Style s : Style.values()) if (first.order.startsWith(s.code)) supplyStyle = s;
        boolean guarded = policy != null;
        Supplies single = null;
        Plan chosen = null, startingGear = base;
        // What the second set does counts with the few pieces there is room for, not with all of them.
        if (paired && base != null) for (Plan option : sets)
        {
            // Arrows can stay on while casting or using melee.
            Plan from = shareAmmo(original, startingGear, option), to = shareAmmo(next, option, from);
            List<Supplies.Extra> extras = original.extras(from);
            if (to.attack.style != from.attack.style) extras.addAll(next.extras(to));
            int space = Supplies.BAG - LEAST_FOOD - new Supplies(a, target, from, supplyStyle, to, 0, extras, guarded).essentials;
            Plan set = compact(next, from, to, mode, options.swapLimit, space);
            if (set == null || !set.beats(chosen)) continue;
            int switching = Math.max(changes(set.equipment, from.equipment), changes(from.equipment, set.equipment));
            Supplies packed = new Supplies(a, target, from, supplyStyle, set, switching, extras, guarded);
            if (packed.slots() + switching > Supplies.BAG) continue;
            chosen = set;
            single = packed;
            base = from;
        }
        // A set that does as much to both forms saves the switch.
        Plan same = paired && base != null && !fight.adaptive ? next.measure(startingGear.equipment) : null;
        one = same != null && same.attack.style != Style.MELEE && !(chosen != null && chosen.result.dps > same.result.dps);
        if (one)
        {
            chosen = null;
            base = startingGear;
            single = null;
        }
        if (single == null) single = new Supplies(a, target, base, supplyStyle, null, 0, original.extras(base), guarded);
        if (one) single.notes.add(fight.name.equals("Royal Titans") ? "Stay at a distance with this set all the way. Walking up with another set would do less." :
            String.format(java.util.Locale.ROOT, "Keep this set on for %s as well. It does %.2f DPS there, and a switch would do less.", secondary, same.result.dps));
        if (paired && !one && base != null && !sets.isEmpty() && chosen == null)
            single.flag(Check.Kind.SHORT, "Second set does not fit",
                "The second set does not fit. Allow more items to switch in Settings.", false);
        if (paired && !one && base != null && sets.isEmpty())
            single.flag(Check.Kind.SHORT, "Second gear set missing", (fight.adaptive ? "You have no gear for a second style." :
                "You have no " + (reverse ? fight.start : fight.alternate).label + " gear for " + secondary + ".") +
                " To go with one set, turn off the second style in Settings.", false);
        main = base;
        swap = chosen;
        recordAmmo(a, main, guarded);
        recordAmmo(a, swap, guarded);
        original.compareOpening(main, single);
        if (swap != null) next.compareOpening(swap, single);
        bring = difference(swap, main);
        back = difference(main, swap);
        if (swap != null)
        {
            Map<Integer, Integer> items = new LinkedHashMap<>(single.pack);
            single.pack.clear();
            single.pack.putAll(bring);
            for (int id : items.keySet()) single.pack.merge(id, items.get(id), Math::max);
            int free = back.size() - bring.size();
            boolean shield = main.equipment.containsKey(SHIELD) && swap.equipment.get(WEAPON).twoHanded;
            if (free > 0)
            {
                single.notes.add((shield ? "Your second weapon is two-handed, so keep " : "Keep ") + free + (free == 1 ? " slot" : " slots") +
                    " free for " + (shield && free == 1 ? "your shield." : "the gear you take off."));
                if (single.room.isEmpty()) single.room = "For the gear you take off";
            }
            for (Gear g : main.equipment.values())
                if (!swap.equipment.containsKey(g.slot) && !(g.slot == SHIELD && swap.equipment.get(WEAPON).twoHanded))
                    single.notes.add("Take off " + g.name + " for the switch.");
            if (shield && free <= 0) single.notes.add("Your second weapon is two-handed, so your shield goes in your bag.");
        }
        else if (second != null && !options.hybrid) single.notes.add("This plan has gear for one form only. Turn on a second style in Settings for the other.");
        if (Risk.applies(fight.name))
        {
            if (main != null && Risk.inWilderness(fight.name) &&
                Combat.wildernessWeapon(main.equipment.get(WEAPON).base, main.attack.style))
                single.notes.add("The Wilderness weapon bonus is counted, so check its ether. Loaded ether is not in the risk numbers.");
            if (fight.name.equals("King Black Dragon"))
                single.notes.add("Your risk limits cover the way there. Wilderness weapons get no bonus inside the lair.");
            if (Risk.inWilderness(fight.name) && a.stock.keySet().stream().anyMatch(UNCHARGED::contains))
                single.notes.add("Wilderness weapons without ether are left out. Charge one and open your bank to compare.");
            if (policy != null && policy.account.pouch.id > 0 && single.pack.keySet().stream().anyMatch(Runes.NAMES::containsKey))
                single.notes.add("Your runes go loose, because a rune pouch is worth more than your Wilderness limits allow.");
        }
        supplies = single;
    }

    private static void add(List<Plan> plans, Plan plan)
    {
        if (plan != null) plans.add(plan);
    }

    private static Plan shareAmmo(Planner planner, Plan kit, Plan from)
    {
        Gear ammo = from.equipment.get(AMMUNITION);
        // A blessing is worth less than a slot in the bag and a click in the fight.
        if (kit.attack.style == Style.RANGED || ammo == null || from.equipment.get(WEAPON).ammo.length == 0 || from.equipment.get(WEAPON).base == 12926)
            return kit;
        Map<Slot, Gear> gear = new EnumMap<>(kit.equipment);
        gear.put(AMMUNITION, ammo);
        return planner.rescore(gear, kit);
    }

    static int slots(Catalog data, Map<Integer, Integer> pack)
    {
        int slots = 0;
        for (Map.Entry<Integer, Integer> e : pack.entrySet())
            slots += Supplies.stackable(data, e.getKey()) ? 1 : e.getValue();
        return slots;
    }

    private void recordAmmo(Account stock, Plan plan, boolean guarded)
    {
        if (plan == null || plan.equipment.get(WEAPON).ammo.length == 0) return;
        Gear g = plan.equipment.get(AMMUNITION);
        int on = stock.worn.getOrDefault(g.id, 0);
        // Enough for a trip is enough, however much of it is on.
        projectiles.put(g.id, Math.min(stock.count(g.id), guarded ? Supplies.SHOTS : on >= Supplies.SHOTS ? on : STACK));
    }

    int amount(Gear gear)
    {
        return projectiles.getOrDefault(gear.id, 1);
    }

    private Map<Integer, Integer> difference(Plan to, Plan from)
    {
        Map<Integer, Integer> out = new LinkedHashMap<>();
        if (to == null || from == null) return out;
        for (Slot s : Slot.values())
        {
            Gear g = to.equipment.get(s);
            if (g != null && g != from.equipment.get(s)) out.put(g.id, amount(g));
        }
        return out;
    }

    // Enumerate the small set of changing slots, rescoring actual mixed sets rather than
    // adding up isolated bonuses. Charge both directions for two-handers and offhands.
    private static Plan compact(Planner planner, Plan main, Plan ideal, Planner.Mode mode, int limit, int space)
    {
        Map<Slot, Gear> fixed = new EnumMap<>(main.equipment);
        Gear weapon = ideal.equipment.get(WEAPON);
        fixed.put(WEAPON, weapon);
        if (weapon.twoHanded) fixed.remove(SHIELD);
        if (weapon.ammo.length > 0) fixed.put(AMMUNITION, ideal.equipment.get(AMMUNITION));
        List<Slot> optional = new ArrayList<>();
        for (Slot slot : Slot.values())
            if (slot != WEAPON && !(slot == AMMUNITION && weapon.ammo.length > 0) &&
                !(slot == SHIELD && weapon.twoHanded) && ideal.equipment.get(slot) != fixed.get(slot))
                optional.add(slot);
        List<Plan> choices = new ArrayList<>();
        double peak = 0;
        for (int mask = 0; mask < (1 << optional.size()); mask++)
        {
            if (Integer.bitCount(mask) > limit) continue;
            Map<Slot, Gear> gear = new EnumMap<>(fixed);
            for (int i = 0; i < optional.size(); i++)
            {
                if ((mask & (1 << i)) == 0) continue;
                Slot slot = optional.get(i);
                if (ideal.equipment.containsKey(slot)) gear.put(slot, ideal.equipment.get(slot));
                else gear.remove(slot);
            }
            int forward = changes(gear, main.equipment);
            int reverse = changes(main.equipment, gear);
            if (Math.max(forward, reverse) > Math.min(limit, space)) continue;
            Plan trial = planner.rescore(gear, ideal);
            if (trial.result.dps <= 0) continue;
            choices.add(trial);
            peak = Math.max(peak, trial.result.dps);
        }
        Plan best = null;
        double value = -1e20;
        for (Plan trial : choices)
        {
            if (trial.result.dps < peak * mode.floor) continue;
            double score = mode == Planner.Mode.DPS ? trial.result.dps :
                trial.utility / 60.0 + mode.damageWeight * trial.result.dps / peak;
            if (score > value || score == value && best != null &&
                changes(trial.equipment, main.equipment) < changes(best.equipment, main.equipment))
            {
                best = trial;
                value = score;
            }
        }
        return best;
    }

    private static int changes(Map<Slot, Gear> to, Map<Slot, Gear> from)
    {
        int n = 0;
        for (Slot slot : to.keySet()) if (to.get(slot) != from.get(slot)) n++;
        return n;
    }
}
