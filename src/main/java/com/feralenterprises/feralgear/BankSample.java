package com.feralenterprises.feralgear;

import java.util.HashMap;
import java.util.Map;

/** Confirm a stable bank on opening before replacing the account cache. */
final class BankSample
{
    private boolean confirmed;
    private boolean emptyLastTick;
    private int openingOccupied;
    private int openingMinimum;
    private Map<Integer, Integer> openingItems;

    void reset()
    {
        confirmed = false;
        emptyLastTick = false;
        openingItems = null;
    }

    static final class Slots
    {
        final Map<Integer, Integer> items = new HashMap<>();
        private int occupied;
        private Map<Integer, Integer> frozen;

        private Map<Integer, Integer> snapshot()
        {
            if (frozen == null) frozen = Map.copyOf(items);
            return frozen;
        }
        final java.util.List<int[]> positions = new java.util.ArrayList<>();

        int[][] layout()
        {
            return positions.toArray(new int[0][]);
        }

        void add(int id, int quantity, boolean placeholder)
        {
            if (id <= 0) return;
            frozen = null;
            occupied++;
            if (!placeholder) Account.add(items, id, quantity);
        }
    }

    Map<Integer, Integer> accept(boolean accessible, Slots slots, int tabMinimum)
    {
        if (!accessible || slots == null || tabMinimum < 0 || slots.occupied < tabMinimum)
        {
            reset();
            return null;
        }
        if (!confirmed)
        {
            // The bank widget can become accessible before the default-tab items finish arriving.
            // Tab counts are only a lower bound, so require agreement on two valid reads.
            if (openingItems == null || openingOccupied != slots.occupied ||
                openingMinimum != tabMinimum || !openingItems.equals(slots.items))
            {
                openingItems = slots.snapshot();
                openingOccupied = slots.occupied;
                openingMinimum = tabMinimum;
                return null;
            }
            confirmed = true;
            openingItems = null;
            emptyLastTick = slots.items.isEmpty();
            return slots.snapshot();
        }
        boolean confirm = !slots.items.isEmpty() || emptyLastTick;
        emptyLastTick = slots.items.isEmpty();
        return confirm ? slots.snapshot() : null;
    }
}
