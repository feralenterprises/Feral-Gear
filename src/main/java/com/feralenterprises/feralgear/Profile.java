package com.feralenterprises.feralgear;

import com.google.gson.Gson;
import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/** Versioned data transfer objects. Collections on disk are bounded arrays. */
final class Profile
{
    static final class Setup
    {
        String encounter;
        int[][] gear;
        int[][] pack;
        int[][] swap;
        // Optional for old saves. Each occupied slot is [position, item ID, quantity].
        int[][] packSlots, wornSlots;
        // True when the player went back to the suggested gear for this fight.
        boolean suggested;

        Setup(String encounter)
        {
            this.encounter = encounter;
            gear = pack = swap = new int[0][];
        }

        /** Worn gear or a bag was saved, not only a switch. */
        boolean occupied()
        {
            return gear.length + pack.length > 0;
        }

        /** Take over what has been seen. An unseen half keeps whatever was there before. */
        void wear(Account account)
        {
            if (account.wornKnown)
            {
                gear = rows(account.worn);
                wornSlots = account.wornSlots;
            }
            if (account.packKnown)
            {
                pack = rows(account.pack);
                packSlots = account.packSlots;
            }
        }

        boolean sameKit(Setup other)
        {
            return encounter.equals(other.encounter) && Arrays.deepEquals(gear, other.gear)
                && Arrays.deepEquals(pack, other.pack) && Arrays.deepEquals(packSlots, other.packSlots)
                && Arrays.deepEquals(wornSlots, other.wornSlots);
        }

        boolean sameSwap(Setup other)
        {
            return encounter.equals(other.encounter) && Arrays.deepEquals(swap, other.swap);
        }

        Setup copy()
        {
            Setup copy = new Setup(encounter);
            copy.gear = gear;
            copy.pack = pack;
            copy.swap = swap;
            copy.packSlots = packSlots;
            copy.wornSlots = wornSlots;
            copy.suggested = suggested;
            return copy;
        }
    }

    static final class Tuning
    {
        Planner.Mode mode;
        int limit;
        boolean hybrid;
        // Optional. The attack style picked for this boss, or null for the best one.
        Catalog.Style style;

        Tuning(Planner.Mode mode, Options options, Catalog.Style style)
        {
            this.mode = mode;
            this.style = style;
            limit = options.swapLimit;
            hybrid = options.hybrid;
        }
    }

    private static final class Record
    {
        int schema;
        String owner;
        String selected;
        Planner.Mode mode;
        long recorded;
        int[][] bank;
        Setup[] setups;
        Options options;
        Map<String,Tuning> tuning;
        // Optional. Items the player added to the Pre-Pot shelf.
        int[] shelf;
        // Optional. Bosses last looked at, newest first, and in the places they have on the panel.
        String[] recent, stones;
    }

    static final int RECENT = 6;
    final java.util.List<String> recent = new java.util.ArrayList<>(), stones = new java.util.ArrayList<>();

    void visit(String boss)
    {
        recent.remove(boss);
        recent.add(0, boss);
        while (recent.size() > RECENT) recent.remove(RECENT);
    }

    static final int SHELF_LIMIT = 200;
    final java.util.Set<Integer> shelf = new java.util.LinkedHashSet<>();

    Options options = new Options();
    final Map<String,Tuning> tuning = new TreeMap<>();
    private Tuning defaults;
    /** The style to start this fight with, or null for the best one. */
    Catalog.Style style;

    void tune()
    {
        tuning.put(Fight.title(selected), new Tuning(mode, options, style));
    }

    void restoreTuning()
    {
        if (defaults == null) defaults = new Tuning(mode, options, null);
        Tuning t = tuning.getOrDefault(Fight.title(selected), defaults);
        mode = t.mode;
        options.swapLimit = t.limit;
        options.hybrid = t.hybrid;
        style = t.style;
    }
    final String owner;
    final Map<String, Setup> setups = new TreeMap<>();
    Planner.Mode mode = Planner.Mode.BALANCED;
    String selected = "Scurrius";
    Map<Integer, Integer> bank;
    long recorded;

    Profile(String owner)
    {
        this.owner = owner;
    }

    Setup current()
    {
        Setup saved = setups.get(selected);
        return saved == null ? new Setup(selected) : saved;
    }

    static int[][] rows(Map<Integer, Integer> items)
    {
        return new TreeMap<>(items).entrySet().stream()
            .map(e -> new int[]{e.getKey(), e.getValue()}).toArray(int[][]::new);
    }

    static Map<Integer, Integer> items(int[][] rows)
    {
        Map<Integer, Integer> result = new LinkedHashMap<>();
        for (int[] row : rows)
        {
            if (row == null || row.length != 2 || row[0] <= 0 || row[0] > 1000000 || row[1] <= 0 ||
                result.put(row[0], row[1]) != null) throw new IllegalArgumentException("Invalid item entry");
        }
        return result;
    }

    private static void checkSlots(int[][] slots, int capacity, int[][] totals)
    {
        if (slots == null) return;
        boolean[] seen = new boolean[capacity];
        Map<Integer, Integer> counts = new TreeMap<>();
        for (int[] row : slots)
        {
            if (row == null || row.length != 3 || row[0] < 0 || row[0] >= capacity ||
                seen[row[0]] || row[1] <= 0 || row[2] <= 0) throw new IllegalArgumentException("Invalid slot");
            seen[row[0]] = true;
            counts.merge(row[1], row[2], Math::addExact);
        }
        if (!counts.equals(items(totals))) throw new IllegalArgumentException("Slot totals disagree");
    }

    String encode(Gson gson)
    {
        Record data = new Record();
        data.schema = 1;
        data.tuning = tuning;
        data.shelf = shelf.isEmpty() ? null : shelf.stream().mapToInt(Integer::intValue).toArray();
        data.recent = recent.isEmpty() ? null : recent.toArray(new String[0]);
        data.stones = stones.isEmpty() ? null : stones.toArray(new String[0]);
        data.options = options == null ? null : options.copy();
        if (defaults != null && data.options != null)
        {
            data.options.swapLimit = defaults.limit;
            data.options.hybrid = defaults.hybrid;
        }
        data.owner = owner;
        data.selected = selected;
        data.mode = defaults == null ? mode : defaults.mode;
        data.recorded = recorded;
        data.bank = bank == null ? null : rows(bank);
        data.setups = setups.values().toArray(new Setup[0]);
        return gson.toJson(data);
    }

    static Profile decode(Gson gson, String owner, String json, Catalog catalog) throws IOException
    {
        try
        {
            Record data = gson.fromJson(json, Record.class);
            if (data == null || data.schema != 1 || !owner.equals(data.owner) ||
                !catalog.encounters.containsKey(data.selected) || data.setups == null ||
                data.setups.length > catalog.encounters.size() || data.recorded < 0 ||
                (data.bank == null) != (data.recorded == 0) || data.bank != null && data.bank.length > 3000)
                throw new IllegalArgumentException("Invalid account record");
            Profile profile = new Profile(owner);
            if (data.options != null)
            {
                data.options.validate();
                profile.options = data.options;
            }
            profile.selected = data.selected;
            if (data.mode != null) profile.mode = data.mode;
            if (data.tuning != null) data.tuning.forEach((boss, value) ->
            {
                if (!catalog.fights.containsKey(boss) || value == null || value.mode == null ||
                    value.limit < 1 || value.limit > 11) throw new IllegalArgumentException("Invalid fight settings");
                profile.tuning.put(boss, value);
            });
            if (data.shelf != null)
            {
                if (data.shelf.length > SHELF_LIMIT || Arrays.stream(data.shelf).anyMatch(id -> id < 1 || id > 1000000))
                    throw new IllegalArgumentException("Invalid shelf items");
                for (int id : data.shelf) profile.shelf.add(id);
            }
            // A boss that was renamed or removed is only a shortcut. Drop it and keep the save.
            for (int i = 0; i < 2; i++)
            {
                String[] names = i == 0 ? data.recent : data.stones;
                if (names != null) Arrays.stream(names).filter(boss -> boss != null && catalog.fights.containsKey(boss))
                    .distinct().limit(RECENT).forEach((i == 0 ? profile.recent : profile.stones)::add);
            }
            profile.restoreTuning();
            profile.recorded = data.recorded;
            profile.bank = data.bank == null ? null : Map.copyOf(items(data.bank));
            for (Setup setup : data.setups)
            {
                checkSlots(setup.packSlots, 28, setup.pack);
                checkSlots(setup.wornSlots, 14, setup.gear);
                if (!catalog.encounters.containsKey(setup.encounter) || items(setup.gear).size() > 14 ||
                    items(setup.pack).size() > 28 || items(setup.swap).size() > 14 ||
                    profile.setups.put(setup.encounter, setup) != null)
                    throw new IllegalArgumentException("Invalid setup");
            }
            return profile;
        }
        catch (RuntimeException ex)
        {
            throw new IOException("Unreadable profile", ex);
        }
    }
}
