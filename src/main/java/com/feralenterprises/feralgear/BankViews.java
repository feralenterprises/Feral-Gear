package com.feralenterprises.feralgear;

import java.util.Arrays;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.plugins.banktags.BankTagsConfig;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.runelite.client.plugins.banktags.BankTagsPlugin;
import net.runelite.client.plugins.banktags.BankTagsService;
import net.runelite.client.plugins.banktags.TagManager;
import net.runelite.client.plugins.banktags.tabs.Layout;
import static com.feralenterprises.feralgear.Catalog.Slot;
import static com.feralenterprises.feralgear.Catalog.Slot.*;

/** Temporary native bank views. Never save a layout, register a player tab or change item tags. */
final class BankViews
{
    interface Port
    {
        String active();
        void open(Layout filter, boolean prep);
        void close();
        void release(String name);
    }

    // Native open/close synchronously overwrite the remembered tab, including
    // with Remember Tab off. Restore immediately, so even a restart while our
    // filter is visible retains the player's preference.
    static void preserve(BankTagsConfig tabs, java.util.function.Supplier<Object> profile,
                         String expected, Runnable operation)
    {
        Object owner = profile.get();
        String prior = tabs.tab();
        try { operation.run(); }
        finally
        {
            if (owner == profile.get() && expected.equals(tabs.tab()) && !expected.equals(prior))
                tabs.tab(prior == null ? "" : prior);
        }
    }

    static Port connect(BankTagsService service, TagManager tags, ConfigManager manager)
    {
        BankTagsConfig config = manager.getConfig(BankTagsConfig.class);
        return new Port()
        {
            @Override public String active() { return service.getActiveTag(); }

            @Override public void open(Layout filter, boolean prep)
            {
                Set<Integer> members = new HashSet<>();
                for (int id : filter.getLayout()) if (id > 0) members.add(id);
                tags.registerTag(filter.getTag(), members::contains);
                // Private playtest only. BankTagsService 1.13.10 cannot supply an in-memory Layout.
                // Hold public submission pending maintainer guidance on this integration.
                preserve(config, manager::getProfile, filter.getTag(), () ->
                    ((BankTagsPlugin) service).openTag(filter.getTag(), filter,
                        BankTagsService.OPTION_HIDE_TAG_NAME | BankTagsService.OPTION_ITEMS_NOT_IN_LAYOUT_AT_BOTTOM));
            }

            @Override public void close() { preserve(config, manager::getProfile, "", service::closeBankTag); }
            @Override public void release(String name) { tags.unregisterTag(name); }
        };
    }

    private final Port port;
    private final String prefix = "fg-" + UUID.randomUUID().toString().substring(0, 12);
    private String registered;
    private boolean potions, saved;
    static final String SAVED = "Saved Loadout", BEST = "Best in Bank";
    private int[] contents = new int[0];
    private List<PrePotShelf.Heading> headings = List.of();

    BankViews(Port port)
    {
        this.port = port;
    }

    /** Bank Tags writes the internal tag name in the bank title. Show the tab's own name and keep any bank value. */
    String title(String shown)
    {
        if (registered == null || shown == null || !shown.contains(registered)) return shown;
        String name = potions ? "Pre-Pot" : saved ? SAVED : BEST;
        return shown.replace("Tag tab <col=ff0000>" + registered + "</col>", name).replace(registered, name);
    }

    boolean active(boolean prep)
    {
        return registered != null && prep == potions && registered.equals(port.active());
    }

    void toggle(boolean enabled, boolean prep, Session.View view)
    {
        if (!enabled) return;
        if (active(prep))
        {
            clear(true);
            return;
        }
        int[] items = positions(view, prep);
        if (items.length == 0) return;
        clear(true);
        open(prep, items, view);
    }

    private void open(boolean prep, int[] items, Session.View view)
    {
        registered = prefix + (prep ? "-pot" : "-gear");
        contents = items;
        potions = prep;
        saved = view.loadout != null;
        headings = prep ? view.shelf.headings : List.of();
        try
        {
            port.open(new Layout(registered, items.clone()), prep);
        }
        catch (RuntimeException ex)
        {
            clear(true);
            throw ex;
        }
    }

    private static final int COLUMNS = 8;
    private static final int EQUIPMENT_ROWS = 5;
    private static final Map<Slot, Integer> EQUIPMENT_CELLS = Map.ofEntries(
        Map.entry(HEAD, 1),
        Map.entry(CAPE, 8), Map.entry(NECK, 9), Map.entry(AMMUNITION, 10),
        Map.entry(WEAPON, 16), Map.entry(BODY, 17), Map.entry(SHIELD, 18),
        Map.entry(LEGS, 25),
        Map.entry(HANDS, 32), Map.entry(FEET, 33), Map.entry(RING, 34)
    );

    static int[] positions(Session.View view, boolean prep)
    {
        if (prep) return view.shelf.cells;
        if (view.loadout != null) return view.loadout;
        Set<Integer> inBank = view.bankIds(false);
        if (inBank.isEmpty()) return new int[0];
        Map<Slot, Integer> equipment = new EnumMap<>(Slot.class);
        if (view.plan != null) view.plan.equipment.forEach((slot, gear) -> equipment.put(slot, gear.id));
        Map<Slot, Integer> swap = new EnumMap<>(Slot.class);
        if (view.kit.swap != null) view.kit.swap.equipment.forEach((slot, gear) -> swap.put(slot, gear.id));
        return positions(equipment, swap, view.supplies.list(), inBank);
    }

    /**
     * Every saved item, in the bank or not. Bank Tags draws the ones that are not in the bank faded.
     * Worn gear is on the left, switch gear from the bag on the right, and the rest of the bag below.
     */
    static int[] savedPositions(Catalog data, Profile.Setup setup)
    {
        Map<Slot, Integer> worn = new EnumMap<>(Slot.class), swap = new EnumMap<>(Slot.class);
        Set<Integer> rest = new java.util.LinkedHashSet<>();
        // The recorded slot also places items the planner has no stats for, such as a ring of recoil.
        if (setup.wornSlots != null) for (int[] row : setup.wornSlots)
        {
            Slot slot = ItemGrid.WORN[row[0]];
            if (slot == null) rest.add(row[1]);
            else worn.put(slot, row[1]);
        }
        else for (int[] row : setup.gear) place(data, row[0], worn, rest);
        if (setup.packSlots != null) for (int[] row : setup.packSlots) place(data, row[1], swap, rest);
        else for (int[] row : setup.pack) place(data, row[0], swap, rest);
        Set<Integer> all = new HashSet<>(rest);
        all.addAll(worn.values());
        all.addAll(swap.values());
        return positions(worn, swap, rest, all);
    }

    private static void place(Catalog data, int id, Map<Slot, Integer> gear, Set<Integer> rest)
    {
        Catalog.Gear item = data.gear.get(id);
        if (item == null || gear.putIfAbsent(item.slot, id) != null && gear.get(item.slot) != id) rest.add(id);
    }

    static int[] equipmentPositions(Map<Slot, Integer> equipment, Set<Integer> supplies, Set<Integer> inBank)
    {
        return positions(equipment, Map.of(), supplies, inBank);
    }

    private static int[] positions(Map<Slot, Integer> equipment, Map<Slot, Integer> swap, Set<Integer> supplies, Set<Integer> inBank)
    {
        int[] cells = new int[EQUIPMENT_ROWS * COLUMNS + supplies.size()];
        Arrays.fill(cells, -1);
        Set<Integer> placed = new HashSet<>();
        int end = 0;
        for (Map.Entry<Slot, Integer> entry : equipment.entrySet())
        {
            int id = entry.getValue();
            if (!inBank.contains(id)) continue;
            int cell = EQUIPMENT_CELLS.get(entry.getKey());
            cells[cell] = id;
            placed.add(id);
            end = Math.max(end, cell + 1);
        }
        // The right-hand silhouette contains only the items needed for the switch.
        for (Map.Entry<Slot, Integer> e : swap.entrySet())
        {
            int id = e.getValue();
            if (!inBank.contains(id) || !placed.add(id)) continue;
            int cell = EQUIPMENT_CELLS.get(e.getKey()) + 4;
            cells[cell] = id;
            end = Math.max(end, cell + 1);
        }
        // The bank shows actual stacks, not one fake tile per planned unit.
        // Keep the equipment silhouette, then use the very next row for supplies.
        // If nothing is still in the bank, start supplies at the top instead.
        int firstSupply = ((end + COLUMNS - 1) / COLUMNS) * COLUMNS;
        int next = firstSupply;
        for (int id : supplies)
        {
            if (inBank.contains(id) && placed.add(id)) cells[next++] = id;
        }
        return Arrays.copyOf(cells, Math.max(end, next == firstSupply ? 0 : next));
    }

    void sync(boolean enabled, Session.View view)
    {
        if (registered == null) return;
        if (!enabled || view == null || !registered.equals(port.active()))
        {
            unload();
            return;
        }
        int[] items = positions(view, potions);
        if (!Arrays.equals(contents, items))
        {
            clear(true);
            if (items.length > 0) open(potions, items, view);
        }
    }

    List<PrePotShelf.Heading> prepHeadings()
    {
        return active(true) ? headings : List.of();
    }

    // WidgetClosed can fire inside a game script. Bank Tags owns the native
    // teardown. Unregistering our predicate is a map removal only. In particular
    // do not call closeBankTag(), which runs BankSearch.layoutBank() synchronously.
    void unload()
    {
        clear(false);
    }

    void clear(boolean mayClose)
    {
        if (registered == null) return;
        String owned = registered;
        registered = null;
        contents = new int[0];
        headings = List.of();
        try
        {
            if (mayClose && owned.equals(port.active())) port.close();
        }
        finally
        {
            port.release(owned);
        }
    }
}
