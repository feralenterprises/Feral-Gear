package com.feralenterprises.feralgear;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.IntUnaryOperator;
import net.runelite.api.Client;
import net.runelite.api.gameval.VarbitID;

/** The rune pouch and what is in it. The game tells its contents wherever the pouch is. No bank, save or withdrawal authority. */
final class Pouch
{
    private static final int[] TYPES = {VarbitID.RUNE_POUCH_TYPE_1, VarbitID.RUNE_POUCH_TYPE_2,
        VarbitID.RUNE_POUCH_TYPE_3, VarbitID.RUNE_POUCH_TYPE_4};
    private static final int[] COUNTS = {VarbitID.RUNE_POUCH_QUANTITY_1, VarbitID.RUNE_POUCH_QUANTITY_2,
        VarbitID.RUNE_POUCH_QUANTITY_3, VarbitID.RUNE_POUCH_QUANTITY_4};
    /** The divine ones first, because they hold a kind more. */
    private static final int[] BEST = {27281, 27509, 12791, 24416};
    static final Pouch NONE = new Pouch(0, Map.of());
    /** 0 while no pouch is carried. The contents can be known all the same. */
    final int id;
    final Map<Integer,Integer> runes;

    private Pouch(int id, Map<Integer,Integer> runes)
    {
        this.id = id;
        this.runes = Map.copyOf(runes);
    }

    static Pouch sample(Client client, Map<Integer,Integer> pack)
    {
        try
        {
            return read(pack, i -> client.getVarbitValue(TYPES[i]), i -> client.getVarbitValue(COUNTS[i]),
                type -> client.getEnum(net.runelite.api.EnumID.RUNEPOUCH_RUNE).getIntValue(type));
        }
        catch (RuntimeException unreadable) { return NONE; }
    }

    static int capacity(int id)
    {
        return id == 27281 || id == 27509 ? 4 : id == 0 ? 0 : 3;
    }

    static Pouch read(Map<Integer,Integer> pack, IntUnaryOperator types, IntUnaryOperator counts,
                      IntUnaryOperator lookup)
    {
        int id = 0;
        for (int item : pack.keySet())
        {
            if (!Risk.pouch(item)) continue;
            if (id != 0 || pack.get(item) != 1) return NONE;
            id = item;
        }
        Map<Integer,Integer> contents = new LinkedHashMap<>();
        for (int i = 0; i < (id == 0 ? TYPES.length : capacity(id)); i++)
        {
            int type = types.applyAsInt(i), n = counts.applyAsInt(i);
            if (type == 0 && n == 0) continue;
            if (type < 1 || n < 1 || n > 16000) return NONE;
            int rune = lookup.applyAsInt(type);
            if (!(rune >= 554 && rune <= 566 || rune >= 4694 && rune <= 4699 ||
                rune == 9075 || rune == 21880) || contents.put(rune, n) != null) return NONE;
        }
        return id == 0 && contents.isEmpty() ? NONE : new Pouch(id, contents);
    }

    /** The pouch to plan with: the one that is carried, or else the best one in the bank, with what is known to be in it. */
    Pouch among(Map<Integer,Integer> pack, Map<Integer,Integer> bank)
    {
        if (id > 0) return pack.getOrDefault(id, 0) == 1 ? this : NONE;
        for (int item : BEST)
        {
            if (bank.getOrDefault(item, 0) + pack.getOrDefault(item, 0) != 1) continue;
            Map<Integer,Integer> inside = new HashMap<>();
            for (int rune : runes.keySet()) if (inside.size() < capacity(item)) inside.put(rune, runes.get(rune));
            return new Pouch(item, inside);
        }
        return NONE;
    }

    boolean carried(Account account)
    {
        return id > 0 && account.packKnown && account.pack.getOrDefault(id, 0) > 0;
    }
}
