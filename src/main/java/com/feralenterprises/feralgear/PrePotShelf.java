package com.feralenterprises.feralgear;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** The TPT restock shelf, independent of encounter and combat mode. */
final class PrePotShelf
{
    static final int COLUMNS = 8;
    static final int ROW_HEIGHT = 36;
    private static final Map<String, List<Integer>> GROUPS = groups();

    static final class Heading
    {
        final String label;
        final int row;

        Heading(String label, int row)
        {
            this.label = label;
            this.row = row;
        }
    }

    final int[] cells;
    final List<Heading> headings;
    final Set<Integer> items;
    /** Items the player added, whether or not any are in the bank now. */
    final Set<Integer> extras;

    static boolean builtIn(int id)
    {
        return GROUPS.values().stream().anyMatch(ids -> ids.contains(id));
    }

    PrePotShelf(Map<Integer, Integer> bank)
    {
        this(bank, Set.of());
    }

    PrePotShelf(Map<Integer, Integer> bank, Set<Integer> extras)
    {
        this.extras = Set.copyOf(extras);
        List<Integer> slots = new ArrayList<>();
        Set<Integer> placed = new LinkedHashSet<>();
        List<Heading> sections = new ArrayList<>();

        Map<String, List<Integer>> groups = new LinkedHashMap<>();
        List<Integer> own = new ArrayList<>(extras);
        own.removeIf(PrePotShelf::builtIn);
        groups.put("My Items", own);
        groups.putAll(GROUPS);
        for (Map.Entry<String, List<Integer>> group : groups.entrySet())
        {
            List<Integer> owned = new ArrayList<>();
            for (int id : group.getValue())
            {
                if (bank.getOrDefault(id, 0) > 0 && placed.add(id)) owned.add(id);
            }
            if (owned.isEmpty()) continue;
            sections.add(new Heading(group.getKey(), slots.size() / COLUMNS));
            for (int i = 0; i < COLUMNS; i++) slots.add(-1);
            slots.addAll(owned);
            while (slots.size() % COLUMNS != 0) slots.add(-1);
        }
        cells = slots.stream().mapToInt(Integer::intValue).toArray();
        headings = List.copyOf(sections);
        items = Set.copyOf(placed);
    }

    private static Map<String, List<Integer>> groups()
    {
        Map<String, List<Integer>> result = new LinkedHashMap<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
            Objects.requireNonNull(PrePotShelf.class.getResourceAsStream("pre-pot-shelf.tsv")),
            StandardCharsets.UTF_8)))
        {
            for (String line; (line = reader.readLine()) != null; )
            {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] fields = line.split("\t");
                List<Integer> items = new ArrayList<>();
                for (int i = 1; i < fields.length; i++) items.add(Integer.parseInt(fields[i]));
                result.put(fields[0], List.copyOf(items));
            }
        }
        catch (IOException e)
        {
            throw new UncheckedIOException(e);
        }
        return Collections.unmodifiableMap(result);
    }
}
