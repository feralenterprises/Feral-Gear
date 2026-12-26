package com.feralenterprises.feralgear;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** A snapshot. A missing bank and a verified empty bank have different meanings. */
final class Account
{
    static final int ATTACK = 0, STRENGTH = 1, RANGED = 3, MAGIC = 4, PRAYER = 5, SLAYER = 7, COMBAT = 8;

    /** The rune pouch to plan with, carried or in the bank. */
    final Pouch pouch;
    /** The pouch as the game reported it, before the bank was looked at. */
    final Pouch reported;
    final Slayer assignment;
    final int[] levels;
    final Set<String> quests;
    final boolean iron, members, open, known, checkingBank;
    final Map<Integer, Integer> bank, worn, pack, stock;
    final boolean packKnown, wornKnown;
    final long recorded;
    final int[][] packSlots, wornSlots;

    Account(int[] levels, Set<String> quests, boolean iron, boolean members,
            Map<Integer, Integer> bank, Map<Integer, Integer> pack, Map<Integer, Integer> worn,
            long recorded, boolean open)
    {
        this(levels, quests, iron, members, bank, pack, worn, recorded, open, null, null);
    }

    Account(int[] levels, Set<String> quests, boolean iron, boolean members,
            Map<Integer, Integer> bank, Map<Integer, Integer> pack, Map<Integer, Integer> worn,
            long recorded, boolean open, int[][] packSlots, int[][] wornSlots)
    {
        this(levels, quests, iron, members, bank, pack, worn, recorded, open, packSlots, wornSlots, true, true);
    }

    Account(int[] levels, Set<String> quests, boolean iron, boolean members,
            Map<Integer, Integer> bank, Map<Integer, Integer> pack, Map<Integer, Integer> worn,
            long recorded, boolean open, int[][] packSlots, int[][] wornSlots, boolean packKnown, boolean wornKnown)
    {
        this(levels, quests, iron, members, bank, pack, worn, recorded, open, packSlots, wornSlots,
            packKnown, wornKnown, false, Pouch.NONE);
    }

    Account(int[] levels, Set<String> quests, boolean iron, boolean members,
            Map<Integer, Integer> bank, Map<Integer, Integer> pack, Map<Integer, Integer> worn,
            long recorded, boolean open, int[][] packSlots, int[][] wornSlots, boolean packKnown, boolean wornKnown,
            boolean checkingBank, Pouch pouch)
    {
        this(levels, quests, iron, members, bank, pack, worn, recorded, open, packSlots, wornSlots,
            packKnown, wornKnown, checkingBank, pouch, Slayer.NONE);
    }

    Account(int[] levels, Set<String> quests, boolean iron, boolean members,
            Map<Integer, Integer> bank, Map<Integer, Integer> pack, Map<Integer, Integer> worn,
            long recorded, boolean open, int[][] packSlots, int[][] wornSlots, boolean packKnown, boolean wornKnown,
            boolean checkingBank, Pouch pouch, Slayer assignment)
    {
        this.assignment = assignment;
        reported = pouch;
        this.checkingBank = checkingBank && !open;
        this.packSlots = packSlots;
        this.wornSlots = wornSlots;
        this.packKnown = packKnown;
        this.wornKnown = wornKnown;
        this.levels = levels.clone();
        this.quests = Set.copyOf(quests);
        this.iron = iron;
        this.members = members;
        known = bank != null;
        this.bank = known ? Map.copyOf(bank) : Map.of();
        this.pack = Map.copyOf(pack);
        this.worn = Map.copyOf(worn);
        this.pouch = pouch.among(packKnown ? this.pack : Map.of(), this.bank);
        this.recorded = recorded;
        this.open = open;
        Map<Integer, Integer> all = new HashMap<>(this.bank);
        pack.forEach((id, n) -> add(all, id, n));
        worn.forEach((id, n) -> add(all, id, n));
        stock = Map.copyOf(all);
    }

    static void add(Map<Integer, Integer> amounts, int id, int quantity)
    {
        if (id > 0 && quantity > 0 && id != 20594)
        {
            amounts.merge(id, quantity, (a, b) -> (int) Math.min(Integer.MAX_VALUE, (long) a + b));
        }
    }

    boolean sameInventory(Account other)
    {
        return packKnown == other.packKnown && pack.equals(other.pack) &&
            java.util.Arrays.deepEquals(packSlots, other.packSlots);
    }

    /** Something worn or carried has been seen, so there is a loadout to save. */
    boolean savable()
    {
        return wornKnown && !worn.isEmpty() || packKnown && !pack.isEmpty();
    }

    boolean sameEquipment(Account other)
    {
        return wornKnown == other.wornKnown && worn.equals(other.worn) &&
            java.util.Arrays.deepEquals(wornSlots, other.wornSlots);
    }

    boolean completed(String quest)
    {
        return quest.equals("-") || quests.contains(quest);
    }

    long castsAvailable(int rune)
    {
        return (long) count(rune) + pouch.runes.getOrDefault(rune, 0);
    }

    int count(int id)
    {
        return stock.getOrDefault(id, 0);
    }
}
