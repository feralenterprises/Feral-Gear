package com.feralenterprises.feralgear;

import java.util.*;
import static net.runelite.api.gameval.ItemID.BH_RUNE_POUCH;
import static net.runelite.api.gameval.ItemID.BH_RUNE_POUCH_TROUVER;
import static net.runelite.api.gameval.ItemID.DIVINE_RUNE_POUCH;
import static net.runelite.api.gameval.ItemID.DIVINE_RUNE_POUCH_TROUVER;
import static com.feralenterprises.feralgear.Catalog.*;

/** Conservative estimates only. A quote never proves a specific death outcome. */
final class Risk
{
    private static final Set<String> WILD = Set.of("Chaos Fanatic", "Crazy archaeologist", "Scorpia",
        "Chaos Elemental", "Vet'ion", "Calvar'ion", "Venenatis", "Spindel", "Callisto", "Artio",
        "King Black Dragon");

    static boolean applies(String name) { return WILD.contains(name); }

    static boolean inWilderness(String name)
    {
        return applies(name) && !name.equals("King Black Dragon");
    }

    // Unprotected PvP death, ordinary non-ornamented locked IDs only.
    // https://oldschool.runescape.wiki/w/(broken) and /w/(mangled)
    static int repair(int id)
    {
        switch (id)
        {
            case 24177: case 24179: return 180000;
            case 24178: case 24180: return 250000;
            case 24182: return 120000;
            case 24183: case 24184: case 24185: return 160000;
            case 24223: return 150000;
            default: return 0;
        }
    }

    static final int DEEP_REPAIR = 500000;

    static boolean lockedPouch(int id)
    {
        return id == BH_RUNE_POUCH_TROUVER || id == DIVINE_RUNE_POUCH_TROUVER;
    }

    /** Costs nothing to lose, because any monster in the Wilderness can drop another one. */
    static boolean free(int id)
    {
        return id == 11941 || id == 22586;
    }

    static boolean pouch(int id)
    {
        return lockedPouch(id) || id == BH_RUNE_POUCH || id == DIVINE_RUNE_POUCH;
    }

    static final class Quote
    {
        final String name;
        final long price;
        final int family;
        final boolean standard;

        Quote(String name, long price, int family, boolean standard)
        {
            this.name = name;
            this.price = Math.max(0, price);
            this.family = family;
            this.standard = standard;
        }

        @Override public boolean equals(Object other)
        {
            if (!(other instanceof Quote)) return false;
            Quote q = (Quote) other;
            return price == q.price && family == q.family && standard == q.standard && Objects.equals(name, q.name);
        }

        @Override public int hashCode() { return Objects.hash(name, price, family, standard); }
    }

    static final class Data
    {
        static final Data EMPTY = new Data(Map.of(), false, false, false, false, "", false);
        final Map<Integer, Quote> quotes;
        final boolean skull, prayer, highRisk, ultimate, known;
        final String nativeGuide;

        Data(Map<Integer, Quote> quotes, boolean skull, boolean prayer, boolean highRisk,
             boolean ultimate, String nativeGuide, boolean known)
        {
            this.quotes = Map.copyOf(quotes);
            this.skull = skull;
            this.prayer = prayer;
            this.highRisk = highRisk;
            this.ultimate = ultimate;
            this.nativeGuide = nativeGuide;
            this.known = known;
        }

        long price(int id)
        {
            Quote q = quotes.get(id);
            return q == null ? 0 : q.price;
        }

        String label(int id)
        {
            Quote q = quotes.get(id);
            return q == null ? "Item " + id : q.name;
        }

        int family(int id)
        {
            Quote q = quotes.get(id);
            if (pouch(id)) return BH_RUNE_POUCH;
            return q == null ? id : q.family;
        }

        int slots(Options o)
        {
            return !known || skull || highRisk || ultimate ? 0 : o.protectedSlots;
        }
    }

    static final class Policy
    {
        final Data data;
        final Options options;
        final Account account;
        private final Catalog catalog;
        private final Set<Integer> families = new HashSet<>();
        private final Set<Integer> bases = new HashSet<>();

        Policy(Catalog catalog, Account account, Data data, Options options)
        {
            this.catalog = catalog;
            this.data = data;
            this.account = account;
            this.options = options;
            for (int id : options.excluded)
            {
                families.add(data.family(id));
                Gear g = catalog.gear.get(id);
                if (g != null) bases.add(g.base);
            }
        }

        boolean excluded(int id)
        {
            Gear g = catalog.gear.get(id);
            return families.contains(data.family(id)) || g != null && bases.contains(g.base);
        }

        boolean costly(int id)
        {
            Quote q = data.quotes.get(id);
            if (repair(id) > 0) return DEEP_REPAIR > options.budget;
            return q == null || !q.standard || q.price == 0 || q.price > options.budget ||
                account.iron && account.count(id) <= 1;
        }

        Map<Integer, Integer> filter(Map<Integer, Integer> source, Set<Integer> reserved)
        {
            Map<Integer, Integer> result = new HashMap<>();
            for (Map.Entry<Integer, Integer> e : source.entrySet())
            {
                int id = e.getKey();
                if (excluded(id) || options.skipped(id)) continue;
                if (options.excluded.length > 0 && !data.quotes.containsKey(id)) continue;
                int amount = e.getValue();
                if (free(id))
                {
                    result.put(id, amount);
                    continue;
                }
                if (options.guard)
                {
                    Gear gear = catalog.gear.get(id);
                    if (gear != null && gear.slot != Slot.AMMUNITION)
                    {
                        // Never spend an assumed protected slot on a fee-only item.
                        if (repair(id) > 0 && costly(id)) continue;
                        if (costly(id) && reserved != null && !reserved.contains(id)) continue;
                    }
                    else
                    {
                        Quote q = data.quotes.get(id);
                        if (q == null || !q.standard || q.price <= 0) continue;
                        amount = (int) Math.min(amount, options.budget / q.price);
                    }
                }
                if (amount > 0) result.put(id, amount);
            }
            return result;
        }

        Account eligible(Set<Integer> reserved)
        {
            Account a = account;
            // Cap the combined stock once. Splitting the same stack across containers must not raise its limit.
            return new Account(a.levels, a.quests, a.iron, a.members, filter(a.stock, reserved),
                Map.of(), Map.of(), a.recorded, a.open);
        }

        /** Compares gear inside the same limits as the plan itself. */
        Planner planner(Catalog.Encounter target, boolean task, boolean prayer)
        {
            return new Planner(catalog, usable(), target, task, prayer, options.guard ? this : null);
        }

        private Account usable()
        {
            return eligible(options.guard && data.slots(options) == 0 ? Set.of() : null);
        }

        Hybrid build(Fight fight, Style style, Planner.Mode mode, boolean task, boolean prayer)
        {
            int slots = data.slots(options);
            Account usable = usable();
            Hybrid kit = new Hybrid(catalog, usable, fight, style, mode, task, prayer, options,
                options.guard ? this : null);
            if (options.guard && data.known)
            {
                long used = kit.main == null ? 0 : kit.main.equipment.values().stream()
                    .filter(g -> g.slot != Slot.AMMUNITION && costly(g.id)).count();
                kit.supplies.notes.add("Uses " + used + " of " + slots + " expensive items allowed. Risk shows what you could lose.");
                if (slots == 0 && options.protectedSlots > 0)
                    kit.supplies.notes.add("You are skulled, on a high-risk world or an Ultimate Ironman, so nothing expensive is used.");
            }
            return kit;
        }
    }

    static Map<Integer, Integer> planned(Account a, Hybrid kit)
    {
        Map<Integer, Integer> amounts = new TreeMap<>(kit.supplies.pack);
        kit.supplies.inside.forEach((id, n) -> Account.add(amounts, id, n));
        if (kit.main != null)
            for (Gear gear : kit.main.equipment.values())
                amounts.merge(gear.id, kit.amount(gear), Integer::sum);
        return amounts;
    }

    static Map<Integer, Integer> carried(Account a)
    {
        Map<Integer, Integer> result = new TreeMap<>(a.worn);
        a.pack.forEach((id, n) -> Account.add(result, id, n));
        if (a.pouch.carried(a)) a.pouch.runes.forEach((id, n) -> Account.add(result, id, n));
        return result;
    }

    static final class Estimate
    {
        final Map<Integer, Integer> amounts;
        final List<Integer> uncertain = new ArrayList<>();
        final List<Integer> ranked = new ArrayList<>();
        final List<Integer> conflicts = new ArrayList<>();
        final Data data;
        long total, shallowRepairs, deepRepairs;
        boolean overflow;

        Estimate(Map<Integer, Integer> amounts, Policy policy)
        {
            this.amounts = Map.copyOf(amounts);
            data = policy.data;
            for (Map.Entry<Integer, Integer> e : amounts.entrySet())
            {
                int id = e.getKey();
                if (policy.excluded(id)) conflicts.add(id);
                Quote item = data.quotes.get(id);
                if (free(id)) continue;
                if (repair(id) > 0)
                {
                    shallowRepairs += (long) repair(id) * e.getValue();
                    deepRepairs += (long) DEEP_REPAIR * e.getValue();
                    continue;
                }
                if (item == null || item.price == 0 || !item.standard || pouch(id))
                {
                    uncertain.add(id);
                    continue;
                }
                try { total = Math.addExact(total, Math.multiplyExact(item.price, e.getValue().longValue())); }
                catch (ArithmeticException ex) { overflow = true; }
                for (int i = 0; i < Math.min(4, e.getValue()); i++) ranked.add(id);
            }
            ranked.sort(Comparator.comparingLong((Integer id) -> data.price(id)).reversed().thenComparingInt(id -> id));
        }

        long exposed(int keep)
        {
            if (overflow) return -1;
            long result = total;
            for (int id : protectedItems(keep)) result -= data.price(id);
            return result;
        }

        Map<Integer, Long> losses(int keep)
        {
            if (overflow) return Map.of();
            Map<Integer, Integer> remaining = new TreeMap<>(amounts);
            for (int id : protectedItems(keep)) remaining.merge(id, -1, Integer::sum);
            Map<Integer, Long> lost = new LinkedHashMap<>();
            remaining.entrySet().stream()
                .filter(e -> e.getValue() > 0 && repair(e.getKey()) == 0 && !uncertain.contains(e.getKey()))
                .sorted(Comparator.comparingLong((Map.Entry<Integer, Integer> e) ->
                    data.price(e.getKey()) * e.getValue()).reversed())
                .forEach(e -> lost.put(e.getKey(), data.price(e.getKey()) * e.getValue()));
            return lost;
        }

        List<Integer> protectedItems(int keep)
        {
            return ranked.subList(0, Math.min(keep, ranked.size()));
        }
    }
}
