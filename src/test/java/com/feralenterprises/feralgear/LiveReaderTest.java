package com.feralenterprises.feralgear;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.EnumSet;
import net.runelite.api.*;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.gameval.DBTableID;
import net.runelite.api.widgets.Widget;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.feralenterprises.feralgear.TestAccounts.*;

public class LiveReaderTest
{
    private static Account shut(java.util.Map<Integer,Integer> pack, java.util.Map<Integer,Integer> worn)
    {
        return new Account(levels(90), java.util.Set.of(), false, true, null, pack, worn, 0, false);
    }

    private static <T> T mock(Class<T> type, InvocationHandler handler)
    {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler));
    }

    private boolean pin = true, bankOpen = true, carried, emptyGrid;
    private long owner = -23;
    private int count, assignment;
    private boolean failTask;
    private boolean skulled, protect, highRisk, ultimate;
    private final Item[] bank = new Item[941];
    private final Player player = mock(Player.class, (p,m,a) ->
    {
        if (m.getName().equals("getSkullIcon")) return skulled ? SkullIcon.SKULL : SkullIcon.NONE;
        if (m.getName().equals("getCombatLevel")) return 117;
        if (m.getName().equals("getPlayerComposition")) return null;
        throw new AssertionError(m.getName());
    });
    private final Widget visible = mock(Widget.class, (p,m,a) ->
    {
        if (m.getName().equals("isHidden")) return false;
        if (m.getName().equals("getDynamicChildren"))
        {
            Widget[] cells = new Widget[28];
            Arrays.fill(cells,mock(Widget.class,(o,k,b) -> 6512));
            return cells;
        }
        throw new AssertionError(m.getName());
    });
    private final Client client = mock(Client.class, (p,m,a) ->
    {
        switch (m.getName())
        {
            case "getAccountHash": return owner;
            case "getGameState": return GameState.LOGGED_IN;
            case "getLocalPlayer": return player;
            case "getWorldType": return highRisk ? EnumSet.of(WorldType.MEMBERS, WorldType.HIGH_RISK) :
                EnumSet.of(WorldType.MEMBERS);
            case "getVarpValue":
                if ((int) a[0] == VarPlayerID.SLAYER_COUNT) return count;
                if ((int) a[0] == VarPlayerID.SLAYER_TARGET) return assignment;
                return 0;
            case "getVarbitValue":
                if ((int) a[0] == VarbitID.PRAYER_PROTECTITEM) return protect ? 1 : 0;
                if ((int) a[0] == VarbitID.IRONMAN) return ultimate ? 2 : 0;
                if ((int) a[0] == VarbitID.SLAYER_TARGET_BOSSID) return 123;
                if ((int) a[0] == VarbitID.SLAYER_MASTER) return 7;
                return 0;
            case "getDBRowsByValue":
                if (failTask) throw new IllegalStateException("Unavailable");
                if ((int) a[0] == DBTableID.SlayerTask.ID)
                {
                    assertEquals(DBTableID.SlayerTask.COL_ID, a[1]);
                    return java.util.List.of(DBTableID.SlayerTask.Row.SLAYER_TARGET_BEARS);
                }
                assertEquals(DBTableID.SlayerTaskSublist.ID, a[0]);
                assertEquals(DBTableID.SlayerTaskSublist.COL_TASK_SUBTABLE_ID, a[1]);
                assertEquals(123, a[3]);
                return java.util.List.of(456);
            case "getDBTableField":
                assertEquals(456, a[0]);
                assertEquals(DBTableID.SlayerTaskSublist.COL_TASK, a[1]);
                return new Object[]{DBTableID.SlayerTask.Row.SLAYER_TASK_VETION};
            case "getRealSkillLevel": return 90;
            case "getIntStack": return new int[]{2};
            case "runScript": return null;
            case "getWidget":
                int id = (int)a[0];
                return bankOpen && (id == InterfaceID.Bankmain.UNIVERSE || id == InterfaceID.Bankmain.ITEMS) ||
                    pin && id == InterfaceID.BankpinKeypad.UNIVERSE ||
                    emptyGrid && id == InterfaceID.Bankside.ITEMS ? visible : null;
            case "getItemContainer":
                int type = (int)a[0];
                if (type == InventoryID.BANK) return mock(ItemContainer.class,(o,k,b) -> bank);
                if (type == InventoryID.WORN && carried)
                    return mock(ItemContainer.class,(o,k,b) -> new Item[]{new Item(10828,1)});
                return null;
            default: throw new AssertionError(m.getName());
        }
    });

    @Test public void activeRowsBossSublistAndUnreadableAssignments()
    {
        LiveReader reader = reader();
        count = 5;
        assignment = 13;
        assertTrue(reader.sample(owner).assignment.matches("Artio"));
        assignment = 98;
        assertTrue(reader.sample(owner).assignment.matches("Calvar'ion"));
        failTask = true;
        assertSame(Slayer.UNKNOWN, reader.sample(owner).assignment);
        count = 0;
        assertSame(Slayer.NONE, reader.sample(owner).assignment);
    }

    private LiveReader reader()
    {
        for (int i=0;i<bank.length;i++) bank[i] = new Item(50000+i,1);
        bank[0] = new Item(4151,1);
        bank[1] = new Item(385,40);
        bank[2] = new Item(12695,2);
        return new LiveReader(client, id -> false, DATA);
    }

    @Test public void unlockedBankWithoutCarriedContainers()
    {
        LiveReader reader = reader();
        assertFalse(reader.sample(owner).known);
        pin = false;
        assertFalse(reader.sample(owner).open);
        Account a = reader.sample(owner);
        assertTrue(a.known && a.open);
        assertFalse(a.packKnown || a.wornKnown);
        assertEquals(941,a.bank.size());
        Memory memory = new Memory();
        Session session = new Session(DATA,memory);
        Session.View view = session.observe("demo",a,true,12);
        assertNotNull(view.plan);
        assertTrue(view.bankIds(false).contains(4151));
        assertTrue(view.bankIds(true).contains(12695));
        int writes = memory.writes;
        session.act(Session.Action.SAVE,"");
        assertEquals(writes,memory.writes);
        pin = true;
        assertFalse(reader.sample(owner).open);
        pin = false;
        assertFalse(reader.sample(owner).open);
        assertTrue(reader.sample(owner).open);
        owner = 8;
        assertNull(reader.sample(-23));
    }

    @Test public void wornGearSavesBeforeTheInventoryIsSeenAndKeepsTheSavedBag()
    {
        LiveReader reader = reader();
        pin = false;
        carried = true;
        Session session = new Session(DATA,new Memory());
        session.observe("demo",player(90,4151),true,1);
        assertFalse(reader.sample(owner).open);
        Account a = reader.sample(owner);
        assertTrue(a.open && a.wornKnown && !a.packKnown);
        session.observe("demo",a,true,2);
        Session.View gearOnly = session.act(Session.Action.SAVE,"");
        assertEquals(1,gearOnly.saved.gear.length);
        assertEquals(0,gearOnly.saved.pack.length);
        session.observe("demo",shut(java.util.Map.of(385,1),java.util.Map.of(10828,1)),true,2);
        assertEquals(1,session.act(Session.Action.SAVE,"").saved.pack.length);
        session.observe("demo",a,true,2);
        assertEquals("an unseen bag is not an empty bag",1,session.act(Session.Action.SAVE,"").saved.pack.length);
        emptyGrid = true;
        for (int tick = 0; tick < 6; tick++) a=reader.sample(owner);
        assertTrue(a.packKnown);
        session.observe("demo",a,true,3);
        assertEquals(1,session.act(Session.Action.SAVE,"").saved.gear.length);
        emptyGrid = false;
        session.observe("demo",reader.sample(owner),true,4);
        assertEquals(1,session.act(Session.Action.SAVE,"").saved.gear.length);
    }
    @Test public void partialOpenPreservesCacheAndCompleteOpenConverges() throws Exception
    {
        LiveReader reader = reader();
        pin = false;
        Memory memory = new Memory();
        Session session = new Session(DATA, memory);
        assertFalse(session.observe("demo", reader.sample(owner), true, 1).account.known);
        Session.View initial = session.observe("demo", reader.sample(owner), true, 2);
        assertEquals(941, initial.account.bank.size());
        assertEquals(1, memory.writes);
        assertEquals(2, initial.account.recorded);

        // Native close can occur between game ticks. No closed sample is necessary
        // to reset opening evidence, and a partial reopen must not persist.
        reader.bankClosed();
        Item food = bank[1];
        bank[1] = null;
        Session.View pending = session.observe("demo", reader.sample(owner), true, 3);
        assertFalse(pending.account.open);
        assertEquals(Integer.valueOf(40), pending.account.bank.get(385));
        assertEquals(1, memory.writes);
        reader.bankClosed();
        assertEquals(Integer.valueOf(40), memory.read("demo").bank.get(385));

        // After a partial tick, the first complete but different map is pending too.
        assertFalse(session.observe("demo", reader.sample(owner), true, 4).account.open);
        bank[1] = food;
        assertFalse(session.observe("demo", reader.sample(owner), true, 5).account.open);
        Session.View complete = session.observe("demo", reader.sample(owner), true, 6);
        assertTrue(complete.account.open);
        assertEquals(941, complete.account.bank.size());
        assertEquals(6, complete.account.recorded);
        assertEquals(2, memory.writes);

        // A deposit and a withdrawal update on the next confirmed-open sample.
        bank[1] = new Item(385, 41);
        assertEquals(Integer.valueOf(41),
            session.observe("demo", reader.sample(owner), true, 7).account.bank.get(385));
        bank[1] = new Item(385, 39);
        assertEquals(Integer.valueOf(39),
            session.observe("demo", reader.sample(owner), true, 8).account.bank.get(385));
        assertEquals(Integer.valueOf(39), memory.read("demo").bank.get(385));
        assertEquals(4, memory.writes);
    }
    @Test public void statusFollowsClosedPinCheckingCachedAndConfirmedEmpty()
    {
        LiveReader reader = reader();
        Session session = new Session(DATA, new Memory());
        bankOpen = false;
        pin = false;
        assertStatus(session.observe("demo", reader.sample(owner), true, 1), "Bank not scanned");
        bankOpen = true;
        pin = true;
        assertStatus(session.observe("demo", reader.sample(owner), true, 2), "Bank not scanned");
        pin = false;
        assertStatus(session.observe("demo", reader.sample(owner), true, 3), "Checking bank…");
        assertStatus(session.observe("demo", reader.sample(owner), true, 4), "Bank open");
        bankOpen = false;
        assertStatus(session.observe("demo", reader.sample(owner), true, 5), "Bank closed");
        bankOpen = true;
        pin = true;
        assertStatus(session.observe("demo", reader.sample(owner), true, 6), "Bank closed");
        pin = false;
        Arrays.fill(bank, null);
        assertStatus(session.observe("demo", reader.sample(owner), true, 7), "Checking bank · using last scan");
        Session.View empty = session.observe("demo", reader.sample(owner), true, 8);
        assertStatus(empty, "Bank open");
        assertTrue(empty.account.known && empty.account.open && empty.account.bank.isEmpty());
        bankOpen = false;
        Session.View cachedEmpty = session.observe("demo", reader.sample(owner), true, 9);
        assertStatus(cachedEmpty, "Bank closed");
        assertTrue(cachedEmpty.account.known && !cachedEmpty.account.open && cachedEmpty.account.bank.isEmpty());
        bankOpen = true;
        assertStatus(session.observe("demo", reader.sample(owner), true, 10), "Checking bank · using last scan");
    }

    private static void assertStatus(Session.View view, String expected)
    {
        Account a = view.account;
        assertFalse("a bank being read is not open yet", a.checkingBank && a.open);
        assertEquals(expected, a.checkingBank ? a.known ? "Checking bank · using last scan" : "Checking bank…" :
            !a.known ? "Bank not scanned" : a.open ? "Bank open" : "Bank closed");
    }

    @Test public void riskStateChangesImmediatelyEvenWithUnchangedBankAndView()
    {
        Account a = player(90, 4151);
        Session s = new Session(DATA, new Memory());
        Session.View gear = s.observe("a", a, true, 1);
        Session.View v = s.act(Session.Action.SELECT, "Scorpia");
        int[] reads = {0};
        RiskReader risk = new RiskReader(client, id -> {
            reads[0]++;
            return new Risk.Quote("Test", 1200, id, true);
        });
        Risk.Data initial = risk.read(a, v);
        assertEquals(3, initial.slots(v.options));
        assertSame(initial, risk.read(a, v));
        skulled = true;
        assertEquals(0, risk.read(a, v).slots(v.options));
        protect = true;
        assertTrue(risk.read(a, v).prayer);
        skulled = false;
        highRisk = true;
        assertEquals(0, risk.read(a, v).slots(v.options));
        highRisk = false;
        ultimate = true;
        assertTrue(risk.read(a, v).ultimate);
        assertEquals(1, reads[0]);
        assertSame(Risk.Data.EMPTY, risk.read(a, gear));
        assertTrue(risk.read(a, v).known);
        assertEquals(2, reads[0]);
    }

    @Test public void priceRefreshPublishesOnlyChangesAndTracksNewExclusions()
    {
        Account a = player(90, 4151);
        Session s = new Session(DATA, new Memory());
        s.observe("a", a, true, 1);
        Session.View v = s.act(Session.Action.SELECT, "Scorpia");
        int[] reads = {0};
        RiskReader risk = new RiskReader(client, id ->
            new Risk.Quote("Test", ++reads[0] <= 2 ? 1200 : 3600, id, true));
        Risk.Data before = risk.read(a, v);
        for (int i = 0; i < 199; i++) assertSame(before, risk.read(a, v));
        assertEquals(2, reads[0]);
        Risk.Data after = risk.read(a, v);
        assertNotSame(before, after);
        assertEquals(3600, after.price(4151));
        assertEquals(1200, before.price(4151));
        Session.View blocked = s.act(Session.Action.EXCLUDE, "385");
        assertEquals(3600, risk.read(a, blocked).price(385));
        assertEquals(4, reads[0]);
        assertEquals(0, risk.read(a, v).price(385));
    }

    @Test public void idleBankReusesSnapshotButMutationsAndPinInvalidateIt()
    {
        LiveReader reader = reader();
        pin = false;
        assertFalse(reader.sample(owner).known);
        Account ready = reader.sample(owner);
        for (int tick = 0; tick < 120; tick++)
        {
            // A fresh Item instance with identical contents is still an idle tick.
            bank[940] = new Item(50940, 1);
            assertSame(ready, reader.sample(owner));
        }
        bank[940] = new Item(50940, 2);
        Account changed = reader.sample(owner);
        assertNotSame(ready, changed);
        assertEquals(1, ready.count(50940));
        assertEquals(2, changed.count(50940));
        bank[940] = new Item(385, 2);
        Account merged = reader.sample(owner);
        assertEquals(42, merged.count(385));
        assertEquals(0, merged.count(50940));
        bank[940] = null;
        assertEquals(40, reader.sample(owner).count(385));
        pin = true;
        assertFalse(reader.sample(owner).known);
        pin = false;
        assertFalse(reader.sample(owner).known);
        assertTrue(reader.sample(owner).open);
    }

    @Test public void identicalBankDoesNotMaskOtherLiveChanges()
    {
        LiveReader reader = reader();
        pin = false;
        reader.sample(owner);
        Account a = reader.sample(owner);
        count = 7;
        assignment = 13;
        Account task = reader.sample(owner);
        assertNotSame(a, task);
        assertTrue(task.assignment.matches("Artio"));
        carried = true;
        Account equipped = reader.sample(owner);
        assertTrue(equipped.wornKnown);
        assertEquals(1, equipped.count(10828));
        assertSame(equipped, reader.sample(owner));
        reader.bankClosed();
        assertFalse(reader.sample(owner).known);
        assertTrue(reader.sample(owner).open);
    }
}
