package com.feralenterprises.feralgear;

import java.util.Arrays;
import java.util.TreeSet;

/** Per-account choices. A missing options object in a v1 save gets these defaults. */
final class Options
{
    boolean hybrid = true;
    int swapLimit = 4;
    boolean guard = true;
    int budget = 100000;
    int protectedSlots = 3;
    int[] excluded = new int[0];
    int[] supplies = new int[0];
    /** True when the player turned moving scenery and transitions off. */
    boolean still;
    /** True when the player turned the click sound off. */
    boolean quiet;
    /** True when the player closed the tips at the bottom. */
    boolean hush;

    void toggleSupply(int id)
    {
        int key = Pantry.key(id);
        if (key == 0) return;
        TreeSet<Integer> values = new TreeSet<>();
        for (int n : supplies) values.add(n);
        if (!values.remove(key)) values.add(key);
        supplies = values.stream().mapToInt(Integer::intValue).toArray();
    }

    boolean skipped(int id)
    {
        if (supplies.length == 0) return false;
        int key = Pantry.key(id);
        return key > 0 && Arrays.binarySearch(supplies, key) >= 0;
    }

    Account forPlanning(Account a)
    {
        if (supplies.length == 0) return a;
        return new Account(a.levels, a.quests, a.iron, a.members, allowed(a.bank), allowed(a.pack),
            a.worn, a.recorded, a.open, null, null, a.packKnown, a.wornKnown, a.checkingBank, a.reported);
    }

    private java.util.Map<Integer,Integer> allowed(java.util.Map<Integer,Integer> source)
    {
        java.util.Map<Integer,Integer> stock = new java.util.HashMap<>(source);
        stock.keySet().removeIf(this::skipped);
        return stock;
    }

    Options copy()
    {
        Options o = new Options();
        o.hybrid = hybrid;
        o.swapLimit = swapLimit;
        o.guard = guard;
        o.budget = budget;
        o.protectedSlots = protectedSlots;
        o.excluded = excluded.clone();
        o.supplies = supplies.clone();
        o.still = still;
        o.quiet = quiet;
        o.hush = hush;
        return o;
    }

    void validate()
    {
        if (supplies == null || supplies.length > Pantry.GROUPS.size() ||
            Arrays.stream(supplies).anyMatch(n -> n <= 0 || Pantry.key(n) != n))
            throw new IllegalArgumentException("Invalid supply exclusions");
        Arrays.sort(supplies);
        if (swapLimit < 1 || swapLimit > 11 || budget < 0 || budget > 1000000000 ||
            protectedSlots < 0 || protectedSlots > 3 || excluded == null || excluded.length > 3000 ||
            Arrays.stream(excluded).anyMatch(id -> id < 1 || id > 1000000))
            throw new IllegalArgumentException("Invalid gear preferences");
    }

    void toggle(int id)
    {
        TreeSet<Integer> ids = new TreeSet<>();
        for (int other : excluded) ids.add(other);
        if (!ids.remove(id) && ids.size() < 3000) ids.add(id);
        excluded = ids.stream().mapToInt(Integer::intValue).toArray();
    }
}
