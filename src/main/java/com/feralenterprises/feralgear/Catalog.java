package com.feralenterprises.feralgear;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

final class Catalog
{
    enum Slot { WEAPON, AMMUNITION, SHIELD, HEAD, NECK, CAPE, BODY, LEGS, HANDS, FEET, RING }
    enum Style
    {
        MELEE("M", "Melee"), RANGED("R", "Ranged"), MAGIC("A", "Magic");

        final String code;
        final String label;

        Style(String code, String label)
        {
            this.code = code;
            this.label = label;
        }
    }

    /** Bolts that can do something extra to a boss. */
    enum Enchantment { OPAL, PEARL, DIAMOND, DRAGONSTONE, ONYX, RUBY }

    static final class Attack
    {
        final String type, stance;
        final int offence, defence;
        final Style style;

        Attack(String specification)
        {
            String[] parts = specification.split("-");
            type = parts[0];
            stance = parts[1];
            defence = List.of("stab", "slash", "crush", "ranged", "light", "heavy", "magic").indexOf(type);
            if (defence < 0) throw new IllegalArgumentException(specification);
            style = defence < 3 ? Style.MELEE : defence == 6 ? Style.MAGIC : Style.RANGED;
            offence = style == Style.MAGIC ? 4 : Math.min(3, defence);
        }
    }

    static final class Gear
    {
        final int id, base, prayer, defence, ticks, melee, ranged, magicTenths;
        /** Its class in the combat tab, such as "whip". */
        final String pattern;
        final String name, quest;
        final Slot slot;
        final boolean members, twoHanded;
        final int[] requirements, bonuses, ammo, protection;
        final Attack[] attacks;
        /** Null for ammo without one, and for one that does nothing extra here. */
        final Enchantment enchantment;

        Gear(int id, int base, String name, String[] stats, Map<String, Attack[]> stances)
        {
            this.id = id;
            this.base = base;
            this.name = name;
            slot = Slot.valueOf(stats[2].toUpperCase(java.util.Locale.ROOT));
            members = stats[3].isEmpty();
            if (!members && !stats[3].equals("f2p")) throw new IllegalArgumentException(name);
            quest = stats[4].isEmpty() ? "-" : stats[4];
            requirements = new int[]{1, 1, 1, 1, 1, 1, 1, 1, 0};
            for (int i = 0; i < requirements.length; i++)
                if (!stats[5 + i].isEmpty()) requirements[i] = Integer.parseInt(stats[5 + i]);
            bonuses = vector(stats, 14);
            melee = value(stats[19]);
            ranged = value(stats[20]);
            magicTenths = stats[21].isEmpty() ? 0 : (int) Math.round(Double.parseDouble(stats[21]) * 10);
            prayer = value(stats[22]);
            protection = vector(stats, 23);
            defence = Arrays.stream(protection).sum();
            ticks = value(stats[28]);
            twoHanded = stats[29].equals("2");
            pattern = stats[30];
            attacks = stances.get(pattern);
            if (attacks == null || (slot == Slot.WEAPON) != (attacks.length > 0))
                throw new IllegalArgumentException("Invalid stance for " + name);
            ammo = stats[31].isEmpty() ? new int[0] : numbers(stats[31]);
            Enchantment found = null;
            if (slot == Slot.AMMUNITION && name.endsWith("bolts (e)"))
                for (Enchantment e : Enchantment.values())
                    if (name.toUpperCase(java.util.Locale.ROOT).startsWith(e.name() + " ")) found = e;
            enchantment = found;
        }

        boolean bolts()
        {
            return slot == Slot.AMMUNITION && name.toLowerCase(java.util.Locale.ROOT).contains("bolt");
        }

        /** The style this piece helps most, or null for one that helps none. */
        Style leaning()
        {
            int[] help = {Math.max(bonuses[0], Math.max(bonuses[1], bonuses[2])) + melee, bonuses[3] + ranged, bonuses[4] + magicTenths / 10};
            int best = 0;
            for (int i = 1; i < 3; i++) if (help[i] > help[best]) best = i;
            return help[best] > 0 ? Style.values()[best] : null;
        }

        private static int value(String field)
        {
            return field.isEmpty() ? 0 : Integer.parseInt(field);
        }

        private static int[] vector(String[] row, int start)
        {
            return Arrays.stream(row, start, start + 5).mapToInt(Gear::value).toArray();
        }

        boolean usable(Account account)
        {
            if (members && !account.members || !account.completed(quest)) return false;
            for (int i = 0; i < requirements.length; i++)
            {
                if (account.levels[i] < requirements[i]) return false;
            }
            return true;
        }

        boolean accepts(Gear projectile)
        {
            for (int allowed : ammo)
            {
                if (allowed == projectile.base || allowed == projectile.id) return true;
            }
            return false;
        }
    }

    static final class Encounter
    {
        int foodCheck;
        /** The styles that suit it, the usual one first. Then those that also work, for who asks for them. */
        final String order, spare;
        final String name, quest, note, traits, threats;
        final int slayer, food, potions, defence, magic, spellAttack, size, armour, severity, hitpoints;
        final Cast.Element weakness;
        final List<String> checks;
        final int[] bonuses;

        Encounter(String[] row)
        {
            name = row[0];
            order = row[1].replaceAll("[a-z]", "");
            spare = row[1].replaceAll("[A-Z]", "").toUpperCase(java.util.Locale.ROOT);
            slayer = Integer.parseInt(row[2]);
            quest = row[3];
            food = Integer.parseInt(row[4]);
            potions = Integer.parseInt(row[5]);
            checks = row[6].equals("-") ? List.of() : List.of(row[6].split(","));
            note = row[7];
            defence = Integer.parseInt(row[8]);
            magic = Integer.parseInt(row[9]);
            spellAttack = Integer.parseInt(row[10]);
            bonuses = numbers(row[11]);
            size = Integer.parseInt(row[12]);
            traits = row[13];
            armour = Integer.parseInt(row[14]);
            threats = row[15];
            String[] weak = row.length > 16 ? row[16].split(" ") : new String[]{"-"};
            weakness = weak.length == 2 ? Cast.Element.valueOf(weak[0].toUpperCase(java.util.Locale.ROOT)) : null;
            severity = weak.length == 2 ? Integer.parseInt(weak[1]) : 0;
            hitpoints = Integer.parseInt(row[17]);
        }

        boolean allows(Style style)
        {
            return order.contains(style.code) || spare.contains(style.code);
        }
    }

    final Map<Integer, Gear> gear = new LinkedHashMap<>();
    final Map<String, Encounter> encounters = new LinkedHashMap<>();

    final Map<String, Encounter> switchTargets = new LinkedHashMap<>();
    final Map<String, Fight> fights = new LinkedHashMap<>();

    Catalog()
    {
        loadGear();
        read("/encounters.tsv", row -> encounters.put(row[0], new Encounter(row)));
        read("/switch-targets.tsv", row -> switchTargets.put(row[0], new Encounter(row)));
        for (Encounter e : encounters.values())
            fights.computeIfAbsent(Fight.title(e.name), Fight::new).members.add(e);
        fights.values().forEach(fight -> fight.configure(this));
        read("/food-checks.tsv", row ->
        {
            Fight fight = fights.get(row[0]);
            int hit = Integer.parseInt(row[1]);
            if (fight == null || hit <= 0 || fight.first.foodCheck > 0) throw new IllegalArgumentException(row[0]);
            for (Encounter e : fight.members) e.foodCheck = hit;
        });
    }

    private void loadGear()
    {
        Map<String, Attack[]> stances = new LinkedHashMap<>();
        stances.put("", new Attack[0]);
        read("/stances.tsv", row -> stances.put(row[0],
            Arrays.stream(row[1].split(",")).map(Attack::new).toArray(Attack[]::new)));

        // Only the stats are shared. Different rows retain their own base ID and name.
        Map<Integer, String[]> templates = new LinkedHashMap<>();
        read("/gear.tsv", row ->
        {
            int[] ids = numbers(row[0]);
            String[] stats;
            if (row[2].startsWith("#"))
            {
                stats = templates.get(Integer.parseInt(row[2].substring(1)));
                if (stats == null || row.length != 3) throw new IllegalArgumentException(row[1]);
            }
            else
            {
                if (row.length > 32) throw new IllegalArgumentException(row[1]);
                stats = Arrays.copyOf(row, 32);
                Arrays.fill(stats, row.length, stats.length, "");
                templates.put(ids[0], stats);
            }
            for (int id : ids)
                if (gear.put(id, new Gear(id, ids[0], row[1], stats, stances)) != null)
                    throw new IllegalArgumentException("Duplicate item " + id);
        });
    }

    private static int[] numbers(String field)
    {
        if (field.equals("-")) return new int[0];
        return Arrays.stream(field.split(",")).mapToInt(Integer::parseInt).toArray();
    }

    private static void read(String resource, Consumer<String[]> accept)
    {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                Catalog.class.getResourceAsStream(resource), StandardCharsets.UTF_8)))
        {
            reader.readLine();
            String line;
            while ((line = reader.readLine()) != null) accept.accept(line.split("\t"));
        }
        catch (IOException ex)
        {
            throw new IllegalStateException("Unreadable gear data", ex);
        }
    }
}
