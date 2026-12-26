package com.feralenterprises.feralgear;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.WorldType;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.DBTableID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.game.ItemManager;

/** Reads client state on the client thread. No widgets are used as item sources. */
final class LiveReader
{
    private static final Skill[] SKILLS = { Skill.ATTACK, Skill.STRENGTH, Skill.DEFENCE, Skill.RANGED,
        Skill.MAGIC, Skill.PRAYER, Skill.HITPOINTS, Skill.SLAYER };
    private static final Set<WorldType> TEMPORARY = EnumSet.of(WorldType.SEASONAL, WorldType.TOURNAMENT_WORLD,
        WorldType.BETA_WORLD, WorldType.DEADMAN, WorldType.NOSAVE_MODE, WorldType.QUEST_SPEEDRUNNING);
    private final Client client;
    private final java.util.function.IntPredicate placeholderTest;
    // The client may reuse its array. Keep our own copy of the immutable Item values.
    private Item[] bankContents;
    private BankSample.Slots bankSlots;
    private Account last;
    private int stableTicks;
    private final Set<Quest> gates = EnumSet.noneOf(Quest.class);
    private final BankSample samples = new BankSample();
    private Set<String> completed = Set.of();
    private int refresh;
    private final Map<Integer, Boolean> placeholders = new HashMap<>();

    LiveReader(Client client, ItemManager items, Catalog catalog)
    {
        this(client, id -> items.getItemComposition(id).getPlaceholderTemplateId() > 0, catalog);
    }

    LiveReader(Client client, java.util.function.IntPredicate placeholderTest, Catalog catalog)
    {
        this.client = client;
        this.placeholderTest = placeholderTest;
        catalog.encounters.values().forEach(b -> gate(b.quest));
        catalog.gear.values().forEach(g -> gate(g.quest));
        gate("DESERT_TREASURE_I");
    }

    private void gate(String name)
    {
        if (!name.equals("-")) gates.add(Quest.valueOf(name));
    }

    static long identity(Client client)
    {
        if (client.getGameState() != GameState.LOGGED_IN || client.getLocalPlayer() == null ||
            client.getWorldType().stream().anyMatch(TEMPORARY::contains)) return -1;
        return client.getAccountHash();
    }

    private boolean visible(int id)
    {
        Widget widget = client.getWidget(id);
        return widget != null && !widget.isHidden();
    }

    boolean banking()
    {
        return visible(InterfaceID.Bankmain.UNIVERSE) && !visible(InterfaceID.BankpinKeypad.UNIVERSE)
            && (visible(InterfaceID.Bankmain.ITEMS) || visible(InterfaceID.Bankmain.BANKTAGS_DISPLAY_ITEMS));
    }

    void bankClosed()
    {
        samples.reset();
        bankContents = null;
        bankSlots = null;
        last = null;
    }

    Account sample(long owner)
    {
        int[] levels = new int[9];
        for (int i = 0; i < SKILLS.length; i++)
        {
            levels[i] = client.getRealSkillLevel(SKILLS[i]);
            if (levels[i] < 1) return null;
        }
        levels[Account.COMBAT] = client.getLocalPlayer().getCombatLevel();
        BankSample.Slots inventory = slots(InventoryID.INV);
        BankSample.Slots worn = slots(InventoryID.WORN);
        // RuneLite can omit an empty carried container throughout the login.
        // Missing carried items must never veto a valid, independently observed bank.
        if (stableTicks < 8) stableTicks++;
        boolean packKnown = inventory != null || stableTicks >= 8 &&
            (emptyGrid(InterfaceID.Inventory.ITEMS) || emptyGrid(InterfaceID.Bankside.ITEMS));
        boolean wornKnown = worn != null || stableTicks >= 8 && bareAppearance();
        if (inventory == null) inventory = new BankSample.Slots();
        if (worn == null) worn = new BankSample.Slots();
        if (refresh-- <= 0)
        {
            Set<String> finished = new HashSet<>();
            for (Quest quest : gates)
            {
                if (quest.getState(client) == QuestState.FINISHED) finished.add(quest.name());
            }
            completed = finished;
            refresh = 49;
        }
        boolean open = banking();
        int minimum = 0;
        if (open)
        {
            for (int id = VarbitID.BANK_TAB_1; id <= VarbitID.BANK_TAB_9; id++)
                minimum += client.getVarbitValue(id);
        }
        BankSample.Slots observed = open ? slots(InventoryID.BANK) : null;
        if (observed == null && bankContents != null) bankClosed();
        // Even a cache hit must pass the PIN, tab count and opening stability checks.
        Map<Integer, Integer> bank = samples.accept(open, observed, minimum);
        Pouch pouch = Pouch.sample(client, inventory.items);
        Slayer task = assignment();
        if (identity(client) != owner) return null;
        boolean iron = client.getVarbitValue(VarbitID.IRONMAN) > 0;
        boolean members = client.getWorldType().contains(WorldType.MEMBERS);
        boolean checking = open && bank == null;
        int[][] packLayout = inventory.layout(), wornLayout = worn.layout();
        if (last != null && last.known == (bank != null) && last.checkingBank == checking &&
            (bank == null || last.bank.equals(bank)) && last.iron == iron && last.members == members &&
            last.packKnown == packKnown && last.wornKnown == wornKnown && last.assignment.equals(task) &&
            last.reported.id == pouch.id && last.reported.runes.equals(pouch.runes) &&
            Arrays.equals(last.levels, levels) && last.quests.equals(completed) &&
            Arrays.deepEquals(last.packSlots, packLayout) && Arrays.deepEquals(last.wornSlots, wornLayout))
            return last;
        last = new Account(levels, completed, iron, members, bank, inventory.items, worn.items, 0,
            bank != null, packLayout, wornLayout, packKnown, wornKnown, checking, pouch, task);
        return last;
    }

    // The boss target is a sublist index. Ordinary targets and areas use separate ID columns.
    private Slayer assignment()
    {
        try
        {
            if (client.getVarpValue(VarPlayerID.SLAYER_COUNT) <= 0) return Slayer.NONE;
            int target = client.getVarpValue(VarPlayerID.SLAYER_TARGET);
            int row;
            if (target == 98)
            {
                int boss = row(DBTableID.SlayerTaskSublist.ID, DBTableID.SlayerTaskSublist.COL_TASK_SUBTABLE_ID,
                    client.getVarbitValue(VarbitID.SLAYER_TARGET_BOSSID));
                if (boss < 0) return Slayer.UNKNOWN;
                Object[] field = client.getDBTableField(boss, DBTableID.SlayerTaskSublist.COL_TASK, 0);
                if (field == null || field.length != 1 || !(field[0] instanceof Integer)) return Slayer.UNKNOWN;
                row = (Integer) field[0];
            }
            else row = row(DBTableID.SlayerTask.ID, DBTableID.SlayerTask.COL_ID, target);
            if (row <= 0) return Slayer.UNKNOWN;
            int area = client.getVarpValue(VarPlayerID.SLAYER_AREA);
            if (area > 0) area = row(DBTableID.SlayerArea.ID, DBTableID.SlayerArea.COL_AREA_ID, area);
            return new Slayer(row, client.getVarbitValue(VarbitID.SLAYER_MASTER), area);
        }
        catch (RuntimeException unavailable)
        {
            return Slayer.UNKNOWN;
        }
    }

    private int row(int table, int column, int value)
    {
        java.util.List<Integer> rows = client.getDBRowsByValue(table, column, 0, value);
        return rows != null && rows.size() == 1 ? rows.get(0) : -1;
    }

    private boolean emptyGrid(int id)
    {
        Widget grid = client.getWidget(id);
        if (grid == null || grid.isHidden()) return false;
        Widget[] cells = grid.getDynamicChildren();
        if (cells == null || cells.length != 28) return false;
        for (Widget cell : cells)
            if (cell == null || cell.getItemId() != -1 && cell.getItemId() != 6512) return false;
        return true;
    }

    private boolean bareAppearance()
    {
        net.runelite.api.Player player = client.getLocalPlayer();
        if (player == null || player.getPlayerComposition() == null) return false;
        int[] ids = player.getPlayerComposition().getEquipmentIds();
        if (ids == null || ids.length < 12) return false;
        for (int id : ids) if (id >= net.runelite.api.PlayerComposition.ITEM_OFFSET) return false;
        return true;
    }

    private BankSample.Slots slots(int inventory)
    {
        ItemContainer container = client.getItemContainer(inventory);
        if (container == null) return null;
        Item[] snapshot = container.getItems();
        if (snapshot == null) return null;
        if (inventory == InventoryID.BANK && Arrays.equals(snapshot, bankContents)) return bankSlots;
        BankSample.Slots result = new BankSample.Slots();
        for (int index = 0; index < snapshot.length; index++)
        {
            Item item = snapshot[index];
            if (item == null || item.getId() <= 0) continue;
            int id = item.getId();
            boolean placeholder = inventory == InventoryID.BANK && item.getQuantity() > 0 &&
                placeholders.computeIfAbsent(id, placeholderTest::test);
            result.add(id, item.getQuantity(), placeholder);
            if (inventory != InventoryID.BANK && id != 20594 && item.getQuantity() > 0)
                result.positions.add(new int[]{index, id, item.getQuantity()});
        }
        if (inventory == InventoryID.BANK)
        {
            bankContents = snapshot.clone();
            bankSlots = result;
        }
        return result;
    }
}
