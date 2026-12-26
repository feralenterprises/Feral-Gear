package com.feralenterprises.feralgear;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Quantity progress for the requested supplies. Inventory slots are counted separately. */
final class Trip
{
    final List<Supply> items = new ArrayList<>();

    Trip(Account account, Map<Integer, Integer> request)
    {
        for (Map.Entry<Integer, Integer> entry : request.entrySet())
        {
            Supply item = new Supply(account, entry.getKey(), entry.getValue());
            items.add(item);
        }
    }

    static final class Supply
    {
        final int id, need, packed;
        final String source;

        /** A rune for the pouch. */
        Supply(Account account, int id, int need, int packed)
        {
            this.id = id;
            this.need = need;
            this.packed = packed;
            source = packed >= need ? "In your rune pouch" : "For your rune pouch. " + location(account, id, need - packed, false);
        }

        Supply(Account account, int id, int need)
        {
            this.id = id;
            this.need = need;
            packed = account.packKnown ? account.pack.getOrDefault(id, 0) : -1;
            source = packed < 0 ? "Checking inventory" : packed >= need ? "Packed" :
                location(account, id, need - packed, false);
        }
    }

    static String location(Account a, int id, int left, boolean gear)
    {
        if (gear && a.wornKnown && a.worn.getOrDefault(id, 0) >= left) return "Equipped";
        if (gear)
        {
            int needed = left - (a.wornKnown ? a.worn.getOrDefault(id, 0) : 0);
            int packed = a.packKnown ? a.pack.getOrDefault(id, 0) : 0;
            if (packed >= needed) return "In inventory";
            if (a.known && needed - packed < left && a.bank.getOrDefault(id, 0) >= needed - packed)
                return (needed - packed) + (a.open ? " from bank" : " in last scan");
        }
        if (!gear && a.wornKnown && a.worn.getOrDefault(id, 0) >= left) return "Worn";
        if (!a.known) return "Open bank to check";
        if (a.bank.getOrDefault(id, 0) < left) return "Not enough found";
        if (gear) return a.open ? "In bank" : "In last bank scan";
        return left + (a.open ? " in bank" : " in last scan");
    }
}
