package com.feralenterprises.feralgear;

import java.util.Set;

/** One standard spell family, selecting the highest castable tier. */
enum Spell
{
    SURGE("Wrath", 81, 21880, 7, 21, 95, 24),
    WAVE("Blood", 62, 565, 5, 17, 75, 20),
    BLAST("Death", 41, 560, 3, 13, 59, 16),
    BOLT("Chaos", 17, 562, 2, 9, 35, 12),
    STRIKE("Mind", 1, 558, 1, 2, 13, 8);

    /** The name of its rune, without the word itself. */
    final String catalyst;
    final int level, rune, air, low, topLevel, high;

    Spell(String catalyst, int level, int rune, int air, int low, int topLevel, int high)
    {
        this.catalyst = catalyst;
        this.level = level;
        this.rune = rune;
        this.air = air;
        this.low = low;
        this.topLevel = topLevel;
        this.high = high;
    }

    static boolean airStaff(int id)
    {
        return Set.of(1381, 1397, 1405, 11998, 12000, 20730, 20733, 20736, 20739).contains(id);
    }

    static Spell choose(Account account, int staff)
    {
        Cast wind = Cast.choose(account, staff, Cast.Element.AIR);
        return wind == null ? null : wind.spell;
    }

    int hit(int magic)
    {
        if (magic >= topLevel) return high;
        if (this == STRIKE) return magic >= 9 ? 6 : magic >= 5 ? 4 : 2;
        if (this == SURGE) return magic >= 90 ? 23 : magic >= 85 ? 22 : low;
        if (this == WAVE) return magic >= 70 ? 19 : magic >= 65 ? 18 : 17;
        return low + (magic - level) / 6;
    }
}
