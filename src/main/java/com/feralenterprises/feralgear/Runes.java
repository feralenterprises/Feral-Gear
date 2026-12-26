package com.feralenterprises.feralgear;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntToLongFunction;

/** What a spell costs. One smoke rune is an air and a fire rune at once, and the other combination runes work the same way. */
final class Runes
{
    static final int FIRE = 554, WATER = 555, AIR = 556, EARTH = 557, MIND = 558, DEATH = 560, CHAOS = 562, BLOOD = 565, SOUL = 566, WRATH = 21880,
        STEAM = 4694, MIST = 4695, DUST = 4696, SMOKE = 4697, MUD = 4698, LAVA = 4699;
    static final Map<Integer, String> NAMES = Map.ofEntries(Map.entry(FIRE, "Fire"), Map.entry(WATER, "Water"), Map.entry(AIR, "Air"), Map.entry(EARTH, "Earth"),
        Map.entry(MIND, "Mind"), Map.entry(DEATH, "Death"), Map.entry(CHAOS, "Chaos"), Map.entry(BLOOD, "Blood"), Map.entry(SOUL, "Soul"), Map.entry(WRATH, "Wrath"),
        Map.entry(STEAM, "Steam"), Map.entry(MIST, "Mist"), Map.entry(DUST, "Dust"), Map.entry(SMOKE, "Smoke"), Map.entry(MUD, "Mud"), Map.entry(LAVA, "Lava"));
    /** For each element, the runes that can pay for it, its own first. */
    private static final Map<Integer, int[]> PAYS = Map.of(FIRE, new int[]{FIRE, SMOKE, STEAM, LAVA}, WATER, new int[]{WATER, MIST, STEAM, MUD},
        AIR, new int[]{AIR, SMOKE, MIST, DUST}, EARTH, new int[]{EARTH, DUST, MUD, LAVA});

    private Runes() {}

    /** The cost in runes, in the order that matters: what is dearest first. */
    static Map<Integer, Integer> cost(int... runesAndAmounts)
    {
        Map<Integer, Integer> cost = new LinkedHashMap<>();
        for (int i = 0; i < runesAndAmounts.length; i += 2) if (runesAndAmounts[i + 1] > 0) cost.merge(runesAndAmounts[i], runesAndAmounts[i + 1], Integer::sum);
        return cost;
    }

    /** How often this can be paid. */
    static long casts(Map<Integer, Integer> cost, IntToLongFunction stock)
    {
        long casts = Long.MAX_VALUE;
        for (Map.Entry<Integer, Integer> e : cost.entrySet()) casts = Math.min(casts, stock.applyAsLong(e.getKey()) / e.getValue());
        return casts;
    }

    /** The same spell in the runes the player has. Plain ones when they last long enough, then the fewest new kinds, and otherwise whatever lasts longest. */
    static Map<Integer, Integer> pay(Map<Integer, Integer> cost, IntToLongFunction stock, long enough, Set<Integer> had)
    {
        List<Map<Integer, Integer>> ways = new ArrayList<>();
        ways.add(new LinkedHashMap<>());
        for (Map.Entry<Integer, Integer> e : cost.entrySet())
        {
            List<Map<Integer, Integer>> next = new ArrayList<>();
            for (Map<Integer, Integer> way : ways)
                for (int rune : PAYS.getOrDefault(e.getKey(), new int[]{e.getKey()}))
                {
                    Map<Integer, Integer> paid = new LinkedHashMap<>(way);
                    // The same rune can pay for two elements in one go.
                    paid.merge(rune, e.getValue(), Math::max);
                    next.add(paid);
                }
            ways = next;
        }
        Map<Integer, Integer> best = null;
        long most = -1;
        int kinds = 0;
        for (Map<Integer, Integer> way : ways)
        {
            long casts = Math.min(enough, casts(way, stock));
            Set<Integer> added = new LinkedHashSet<>(way.keySet());
            added.removeAll(had);
            int weight = added.size() + 10 * (int) added.stream().filter(rune -> rune >= STEAM && rune <= LAVA).count();
            if (casts < most || casts == most && weight >= kinds) continue;
            best = way;
            most = casts;
            kinds = weight;
        }
        return best;
    }
}
