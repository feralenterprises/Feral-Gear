package com.feralenterprises.feralgear;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** One standard spell: a tier and an element. Every element in a tier shares its maximum hit. */
final class Cast
{
    enum Element
    {
        AIR("Wind", 556, 0, Set.of()),
        WATER("Water", 555, 25574, Set.of(1383, 1395, 1403, 6562, 6563, 11787, 11789, 20730, 20733, 21006)),
        EARTH("Earth", 557, 30064, Set.of(1385, 1399, 1407, 3053, 3054, 6562, 6563, 20736, 20739)),
        FIRE("Fire", 554, 20714, Set.of(1387, 1393, 1401, 3053, 3054, 11787, 11789, 11998, 12000));

        final String label;
        final int rune;
        /** The book that gives its runes for free, or 0. */
        final int tome;
        final Set<Integer> staves;

        Element(String label, int rune, int tome, Set<Integer> staves)
        {
            this.tome = tome;
            this.label = label;
            this.rune = rune;
            this.staves = staves;
        }

        /** The amulet of this element, or the one of all four. */
        boolean amulet(int neck)
        {
            return neck == 34428 || neck == 34407 + 6 * ordinal();
        }

        boolean free(int staff)
        {
            return this == AIR ? Spell.airStaff(staff) : staves.contains(staff);
        }
    }

    // Rows are strike, bolt, blast, wave, surge. Columns are wind, water, earth, fire.
    private static final int[][] LEVEL = {{1, 5, 9, 13}, {17, 23, 29, 35}, {41, 47, 53, 59}, {62, 65, 70, 75}, {81, 85, 90, 95}};
    private static final int[][] AIR = {{1, 1, 1, 2}, {2, 2, 2, 3}, {3, 3, 3, 4}, {5, 5, 5, 5}, {7, 7, 7, 7}};
    private static final int[][] OWN = {{0, 1, 2, 3}, {0, 2, 3, 4}, {0, 3, 4, 5}, {0, 7, 7, 7}, {0, 10, 10, 10}};

    final Spell spell;
    final Element element;
    final int level, air, own;

    Cast(Spell spell, Element element)
    {
        this.spell = spell;
        this.element = element;
        int row = Spell.values().length - 1 - spell.ordinal();
        level = LEVEL[row][element.ordinal()];
        air = AIR[row][element.ordinal()];
        own = OWN[row][element.ordinal()];
    }

    /** The same element one tier down, or null under the lowest. */
    Cast below()
    {
        return spell.ordinal() + 1 < Spell.values().length ? new Cast(Spell.values()[spell.ordinal() + 1], element) : null;
    }

    String label()
    {
        return element.label + " " + Supplies.readable(spell.name()).toLowerCase(java.util.Locale.ROOT);
    }

    /** The best wind spell, plus the best spell of the boss's weakness when it is a different element. */
    static List<Cast> choices(Account account, int staff, Catalog.Encounter boss)
    {
        List<Cast> casts = new ArrayList<>();
        Cast wind = choose(account, staff, Element.AIR);
        if (wind != null) casts.add(wind);
        if (boss.weakness != null && boss.weakness != Element.AIR)
        {
            Cast weak = choose(account, staff, boss.weakness);
            if (weak != null) casts.add(weak);
        }
        return casts;
    }

    static Cast choose(Account account, int staff, Element element)
    {
        Cast fallback = null;
        for (Spell spell : Spell.values())
        {
            Cast cast = new Cast(spell, element);
            if (spell.level > 59 && !account.members || account.levels[Account.MAGIC] < cast.level) continue;
            if (!cast.stocked(account, staff, 1)) continue;
            if (fallback == null) fallback = cast;
            if (cast.stocked(account, staff, Supplies.SHOTS)) return cast;
        }
        return fallback;
    }

    /** The runes for one cast, without what the staff or the book in the other hand gives for free. */
    java.util.Map<Integer, Integer> cost(int staff, int book)
    {
        return Runes.cost(spell.rune, 1, Element.AIR.rune, Element.AIR.free(staff) ? 0 : air,
            element.rune, element == Element.AIR || element.free(staff) || book > 0 && book == element.tome ? 0 : own);
    }

    private boolean stocked(Account account, int staff, int casts)
    {
        java.util.Map<Integer, Integer> cost = Runes.pay(cost(staff, 0), account::castsAvailable, casts, Set.of());
        return Runes.casts(cost, account::castsAvailable) >= casts;
    }
}
