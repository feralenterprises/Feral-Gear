package com.feralenterprises.feralgear;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Everything worth eating at a boss, and how much each heals. */
final class Food
{
    static final int KARAMBWAN = 3144, BLIGHTED_KARAMBWAN = 24595;
    private static final int ANGLERFISH = 13441, BLIGHTED_ANGLERFISH = 24592, BLIGHTED_MANTA = 24589;
    /** Only the Wilderness lets you eat these. */
    static final Set<Integer> BLIGHTED = Set.of(BLIGHTED_MANTA, BLIGHTED_ANGLERFISH, BLIGHTED_KARAMBWAN);
    /** Without a membership this is all there is. */
    private static final Set<Integer> FREE = Set.of(373, 379, 361, 329, 333);
    private static final Map<Integer, Integer> HEALS = new HashMap<>();

    static
    {
        // The heal, then everything that heals so much.
        int[][] table = {{26, 33628}, {24, 32352}, {22, 391, BLIGHTED_MANTA, 11936, 32344, 7060}, {21, 397}, {20, 385, 32336, 7058},
            {19, 2011, 1885, 32328, 31703}, {18, KARAMBWAN, BLIGHTED_KARAMBWAN}, {17, 31564, 32312}, {16, 7946, 6705, 7056},
            {15, 31556}, {14, 373, 7054, 6703}, {13, 365, 7068}, {12, 379}, {10, 361}, {9, 329}, {7, 333}};
        for (int[] row : table) for (int i = 1; i < row.length; i++) HEALS.put(row[i], row[0]);
    }

    private Food() {}

    static int heals(int id, int hitpoints)
    {
        if (id == ANGLERFISH || id == BLIGHTED_ANGLERFISH)
            return hitpoints / 10 + (hitpoints > 92 ? 13 : hitpoints > 74 ? 8 : hitpoints > 49 ? 6 : hitpoints > 24 ? 4 : 2);
        return HEALS.getOrDefault(id, 0);
    }

    static boolean karambwan(int id)
    {
        return id == KARAMBWAN || id == BLIGHTED_KARAMBWAN;
    }

    /** What the player owns, best first. What can only be eaten here goes before the rest, and then what there is most of. */
    static List<Integer> owned(Map<Integer, Integer> stock, int hitpoints, boolean members, boolean wild)
    {
        List<Integer> kinds = new ArrayList<>();
        for (int id : stock.keySet())
            if (heals(id, hitpoints) > 0 && (members || FREE.contains(id)) && (wild || !BLIGHTED.contains(id))) kinds.add(id);
        kinds.sort(Comparator.comparing((Integer id) -> -heals(id, hitpoints)).thenComparing(id -> !BLIGHTED.contains(id))
            .thenComparing(id -> -stock.get(id)).thenComparing(id -> id));
        return kinds;
    }
}
