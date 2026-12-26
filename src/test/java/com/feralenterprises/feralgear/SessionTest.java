package com.feralenterprises.feralgear;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import org.junit.Test;
import static com.feralenterprises.feralgear.Session.*;
import static com.feralenterprises.feralgear.TestAccounts.*;
import static org.junit.Assert.*;

public class SessionTest
{
    private final Memory store = new Memory();
    private final Session session = new Session(DATA, store);

    static Account closed(Map<Integer, Integer> pack, Map<Integer, Integer> worn)
    {
        return new Account(levels(90), Set.of(), false, true, null, pack, worn, 0, false);
    }

    @Test public void missingAndEmptyAreDistinct()
    {
        View missing = session.observe("a", closed(Map.of(), Map.of()), false, 1);
        assertFalse(missing.account.known);
        assertNull(missing.plan);
        View empty = session.observe("a", player(90), false, 2);
        assertTrue(empty.account.known);
        assertTrue(empty.account.bank.isEmpty());
        assertNull(empty.plan);
    }

    @Test public void updatesWhenOpenAndKeepsLastBankOnCloseAndRestart()
    {
        session.observe("a", player(90, 4151), true, 10);
        session.observe("a", player(90, 4151, 6585), true, 11);
        session.observe("a", player(90, 4151, 6585), true, 12);
        View closed = session.observe("a", closed(Map.of(), Map.of()), true, 13);
        assertEquals(2, store.writes);
        assertEquals(11, closed.account.recorded);
        assertFalse(closed.account.open);
        View after = new Session(DATA, store).observe("a", closed(Map.of(), Map.of()), true, 14);
        assertEquals(stock(4151, 6585), after.account.bank);
        assertNotNull(after.plan);
    }

    @Test public void bankGuardRejectsPinIncompleteAndTransientEmpty()
    {
        BankSample read = new BankSample();
        BankSample.Slots slots = new BankSample.Slots();
        slots.add(4151, 1, false);
        slots.add(20594, 1, false);
        slots.add(1333, 0, false);
        slots.add(500, 5, true);
        assertNull(read.accept(false, slots, 0));
        assertNull(read.accept(true, slots, 5));
        assertNull(read.accept(true, slots, 4));
        assertEquals(stock(4151), read.accept(true, slots, 4));
        assertNull(read.accept(true, new BankSample.Slots(), 0));
        assertEquals(stock(4151), read.accept(true, slots, 4));
        assertNull(read.accept(true, new BankSample.Slots(), 0));
        assertEquals(Map.of(), read.accept(true, new BankSample.Slots(), 0));
        assertNull(read.accept(true, null, 0));
        assertNull(read.accept(true, new BankSample.Slots(), 0));
        assertEquals(Map.of(), read.accept(true, new BankSample.Slots(), 0));
    }

    @Test public void switchClearsPrivateStateAndRestoresOriginal()
    {
        session.observe("one", player(90, 4151), true, 1);
        session.act(Action.SELECT, "Vorkath");
        session.act(Action.TASK, "");
        View two = session.observe("two", closed(Map.of(), Map.of()), false, 2);
        assertFalse(two.account.known);
        assertFalse(two.task);
        assertEquals("Scurrius", two.boss.name);
        session.logout();
        assertNull(session.act(Action.SAVE, ""));
        View restored = session.observe("one", closed(Map.of(), Map.of()), false, 3);
        assertEquals("Vorkath", restored.boss.name);
        assertEquals(stock(4151), restored.account.bank);
    }

    @Test public void setupRoundTripAndSwapDisappearsWhenEquipped()
    {
        session.observe("one", closed(stock(385, 385), stock(4151, 6585)), true, 1);
        session.act(Action.SAVE, "");
        session.act(Action.SWAP, "");
        View swap = session.observe("one", closed(stock(4151, 6585), stock(1333)), true, 2);
        assertEquals(Set.of(4151, 6585), swap.switches);
        assertEquals("all in the colour of the weapon", Map.of(4151, Ui.style(Catalog.Style.MELEE), 6585, Ui.style(Catalog.Style.MELEE)), swap.marks());
        View worn = session.observe("one", closed(stock(6585), stock(4151)), true, 3);
        assertEquals(Set.of(6585), worn.switches);
        session.logout();
        View saved = session.observe("one", closed(Map.of(), Map.of()), true, 4);
        assertEquals(stock(385, 385), Profile.items(saved.saved.pack));
        assertEquals(stock(4151, 6585), Profile.items(saved.saved.gear));
        assertEquals(stock(4151, 6585), Profile.items(saved.saved.swap));
        assertTrue(saved.switches.isEmpty());
        assertEquals(0, session.act(Action.SELECT, "Vorkath").saved.gear.length);
    }

    @Test public void damagedOrWrongAccountRecordIsPreserved()
    {
        String valid = new Profile("other").encode(JSON);
        for (String broken : new String[]{"{", "null", "{}", valid, valid.replace("other","a").replace("Scurrius","unknown")})
        {
            session.logout();
            store.files.put("a", broken);
            View view = session.observe("a", player(90, 4151), true, 10);
            assertFalse(view.notice.isEmpty());
            assertNotNull(view.plan);
            session.act(Action.SAVE, "");
            assertEquals(broken, store.files.get("a"));
        }
        assertEquals(0, store.writes);
    }

    @Test public void invalidQuantitiesAndDuplicateEntriesAreRejected()
    {
        Profile p = new Profile("a");
        p.bank = stock(4151);
        p.recorded = 2;
        String valid = p.encode(JSON);
        for (String invalid : new String[]{"[4151,0]", "[4151,1],[4151,3]", "[1]", "null"})
        {
            assertThrows(IOException.class, () -> Profile.decode(JSON, "a",
                valid.replace("[4151,1]", invalid), DATA));
        }
    }

    private static final class FlakyStore implements Store
    {
        final Memory disk = new Memory();
        int attempts;
        boolean fail = true;

        public Profile read(String owner) throws IOException { return disk.read(owner); }

        public void write(Profile p) throws IOException
        {
            attempts++;
            if (fail) throw new IOException("Busy");
            disk.write(p);
        }
    }

    @Test public void failedWriteRetriesWhenIdleWithoutChangingScanTime() throws Exception
    {
        FlakyStore flaky = new FlakyStore();
        Session s = new Session(DATA, flaky);
        Account bank = player(90, 4151);
        assertTrue(s.observe("a", bank, true, 17).notice.contains("Retrying"));
        assertFalse(s.retryDue(18));
        s.observe("a", bank, true, 18);
        assertEquals(1, flaky.attempts);
        assertTrue(s.retryDue(Long.MAX_VALUE));
        flaky.fail = false;
        assertTrue(s.observe("a", bank, true, Long.MAX_VALUE).notice.isEmpty());
        assertFalse(s.retryDue(Long.MAX_VALUE));
        assertEquals(17, flaky.read("a").recorded);
        assertEquals(stock(4151), flaky.read("a").bank);
        s.logout();
        assertEquals(2, flaky.attempts);
    }

    @Test public void retryStaysWithOriginalOwnerAndNeverWritesOverUnreadableData() throws Exception
    {
        FlakyStore flaky = new FlakyStore();
        Session s = new Session(DATA, flaky);
        s.observe("a", closed(stock(385), stock(4151)), true, 1);
        s.act(Action.SAVE, "");
        flaky.fail = false;
        flaky.disk.files.put("b", "broken");
        s.observe("b", player(90, 6585), true, 2);
        assertEquals(stock(385), Profile.items(flaky.read("a").current().pack));
        assertFalse(s.retryDue(Long.MAX_VALUE));
        s.logout();
        assertEquals("broken", flaky.disk.files.get("b"));
        assertEquals(2, flaky.attempts);
    }

    @Test public void queuedSaveCannotSilentlyUseDifferentInventoryPositions()
    {
        Account first = new Account(levels(90), Set.of(), false, true, null, stock(385,385), stock(4151),
            0, false, new int[][]{{0,385,1},{27,385,1}}, new int[][]{{3,4151,1}});
        Account moved = new Account(levels(90), Set.of(), false, true, null, stock(385,385), stock(4151),
            0, false, new int[][]{{1,385,1},{27,385,1}}, new int[][]{{3,4151,1}});
        View original = session.observe("a", first, true, 1);
        View saved = session.actFromPanel(Action.SAVE, "", original);
        assertEquals(1, store.writes);
        session.observe("a", moved, true, 2);
        View stale = session.actFromPanel(Action.SAVE, "", saved);
        assertTrue(stale.notice.contains("gear changed"));
        assertEquals(1, store.writes);
        assertEquals(0, stale.saved.packSlots[0][0]);
        View updated = session.actFromPanel(Action.SAVE, "", stale);
        assertEquals(1, updated.saved.packSlots[0][0]);
        assertEquals(27, updated.saved.packSlots[1][0]);
        assertEquals(2, store.writes);
    }

    @Test public void pendingSwapAndClearCannotChangeAnotherBossOrNewerRecord()
    {
        View first = session.observe("a", closed(stock(385), stock(4151)), true, 1);
        View saved = session.actFromPanel(Action.SWAP, "", first);
        session.observe("a", closed(stock(385), stock(1333)), true, 2);
        View blocked = session.actFromPanel(Action.SWAP, "", saved);
        assertEquals(stock(4151), Profile.items(blocked.saved.swap));
        session.actFromPanel(Action.SWAP, "", blocked);
        assertEquals(stock(1333), Profile.items(session.actFromPanel(Action.CLEAR, "", saved).saved.swap));
        session.act(Action.SELECT, "Vorkath");
        int before = store.writes;
        for (Action action : new Action[]{Action.CLEAR, Action.SAVE, Action.SWAP})
            assertTrue(session.actFromPanel(action, "", saved).notice.contains("gear changed"));
        assertEquals(before, store.writes);
    }

    @Test public void savingShowsTheSavedLoadoutInThePanelAndTheBank()
    {
        session.observe("a", closed(stock(385), stock(4151)), true, 1);
        View before = session.act(Action.SUGGESTED, "");
        assertEquals(Page.GEAR, before.page);
        assertNull(before.loadout);
        View saved = session.act(Action.SAVE, "");
        assertEquals(Page.SAVED, saved.page);
        assertNotNull(saved.loadout);
        View back = session.act(Action.SUGGESTED, "");
        assertEquals(Page.GEAR, back.page);
        assertNull(back.loadout);
        // Saving switch gear does not change what the bank shows.
        assertEquals(Page.GEAR, session.act(Action.SWAP, "").page);
    }

    @Test public void quickSwitchKeepsItsPlacesAndRemembersTheLastSix()
    {
        View first = session.observe("a", closed(Map.of(), stock(4151)), true, 1);
        assertEquals("a new player gets popular bosses", 6, Set.copyOf(first.recent).size());
        assertTrue(first.recent.contains(first.fight.name));
        java.util.List<String> dock = first.recent;
        for (String boss : dock)
            assertEquals("switching between them moves nothing", dock, session.act(Action.SELECT, boss).recent);
        // Another boss takes the place of the one used longest ago.
        java.util.List<String> next = session.act(Action.SELECT, "Skotizo").recent;
        assertEquals(6, next.size());
        assertEquals("Skotizo", next.get(0));
        assertEquals(dock.subList(1, 6), next.subList(1, 6));
        next = session.act(Action.SELECT, "Kraken").recent;
        assertEquals("Kraken", next.get(1));
        assertEquals(Set.of("Kraken", "Skotizo", dock.get(2), dock.get(3), dock.get(4), dock.get(5)), Set.copyOf(next));
        session.logout();
        assertEquals("nothing moves after logging in again", next, session.observe("a", closed(Map.of(), stock(4151)), true, 2).recent);
        Session again = new Session(DATA, store);
        assertEquals("or after a restart", next, again.observe("a", closed(Map.of(), stock(4151)), true, 2).recent);
        // The one used longest ago is still known, so the next boss takes its place and no other.
        java.util.List<String> moved = new java.util.ArrayList<>(next);
        moved.set(2, "Obor");
        assertEquals(moved, again.act(Action.SELECT, "Obor").recent);
        assertEquals("Zulrah's forms are one boss", 1, again.act(Action.SELECT, "Zulrah · blue").recent.stream()
            .filter(name -> name.startsWith("Zulrah")).count());
        assertFalse("another account starts fresh", again.observe("b", closed(Map.of(), Map.of()), true, 3).recent.contains("Kraken"));
    }

    @Test public void eachBossRemembersItsAttackStyle() throws Exception
    {
        session.observe("a", closed(Map.of(), stock(4151)), true, 1);
        session.act(Action.SELECT, "Vorkath");
        assertEquals(Catalog.Style.MELEE, session.act(Action.MELEE, "").style);
        assertNull("only for that boss", session.act(Action.SELECT, "Obor").style);
        assertEquals(Catalog.Style.MELEE, session.act(Action.SELECT, "Vorkath").style);
        View later = new Session(DATA, store).observe("a", closed(Map.of(), stock(4151)), true, 2);
        assertEquals("and after a restart", Catalog.Style.MELEE, later.style);
        assertNull(session.act(Action.AUTO, "").style);
        session.act(Action.SELECT, "Obor");
        assertNull(session.act(Action.SELECT, "Vorkath").style);
    }

    @Test public void unknownRecentBossesAreDroppedAndOldSavesStillLoad() throws Exception
    {
        session.observe("a", closed(Map.of(), stock(4151)), true, 1);
        session.act(Action.SELECT, "Kraken");
        String json = store.files.get("a");
        assertTrue(json, json.contains("Kraken"));
        store.files.put("a", json.replace("\"recent\":[\"Kraken\"", "\"recent\":[\"Some future boss\",\"Kraken\""));
        Profile p = store.read("a");
        assertEquals("Kraken", p.recent.get(0));
        assertFalse(p.recent.contains("Some future boss"));
        // One that is gone from the stones leaves a place for another. The rest stay where they were.
        java.util.List<String> before = session.act(Action.SELECT, "Kraken").recent;
        store.files.put("a", store.files.get("a").replace("\"" + before.get(3) + "\"", "\"Some future boss\""));
        java.util.List<String> after = new Session(DATA, store).observe("a", closed(Map.of(), stock(4151)), true, 2).recent;
        assertEquals(6, Set.copyOf(after).size());
        assertEquals(before.subList(0, 3), after.subList(0, 3));
        assertFalse(after.contains("Some future boss"));
        com.google.gson.JsonObject old = JSON.fromJson(json, com.google.gson.JsonObject.class);
        old.remove("recent");
        old.remove("stones");
        old.getAsJsonObject("options").remove("still");
        old.getAsJsonObject("options").remove("quiet");
        old.getAsJsonObject("options").remove("hush");
        store.files.put("a", old.toString());
        View view = new Session(DATA, store).observe("a", closed(Map.of(), stock(4151)), true, 2);
        assertTrue(view.notice, view.notice.isEmpty());
        assertEquals("Kraken", view.fight.name);
        assertFalse(view.options.still || view.options.quiet || view.options.hush);
        assertEquals(6, view.recent.size());
    }

    @Test public void closedTipsStayClosedForThisAccount()
    {
        assertFalse(session.observe("a", player(90, 4151), true, 1).options.hush);
        assertTrue(session.act(Action.TALK, "").options.hush);
        Session again = new Session(DATA, store);
        assertTrue(again.observe("a", player(90, 4151), true, 2).options.hush);
        assertFalse(again.observe("b", player(90, 4151), true, 3).options.hush);
        assertFalse(session.act(Action.TALK, "").options.hush);
    }

    @Test public void theSoundStaysOffForThisAccount()
    {
        assertFalse(session.observe("a", player(90, 4151), true, 1).options.quiet);
        assertTrue(session.act(Action.SOUND, "").options.quiet);
        Session again = new Session(DATA, store);
        assertTrue(again.observe("a", player(90, 4151), true, 2).options.quiet);
        assertFalse(again.observe("b", player(90, 4151), true, 3).options.quiet);
        assertFalse(session.act(Action.SOUND, "").options.quiet);
    }

    @Test public void withoutASavedLoadoutTheirOwnPageShowsWhatIsOnNow()
    {
        Account on = closed(stock(385), stock(4151));
        View gear = session.observe("a", on, true, 1);
        assertFalse("the suggestion is not theirs", gear.live);
        assertNull(gear.own);
        View mine = session.act(Action.MINE, "");
        assertTrue(mine.live);
        assertEquals(on.worn, Profile.items(mine.mine.gear));
        assertEquals(on.pack, Profile.items(mine.mine.pack));
        assertEquals("measured like a saved one", 4151, mine.own.equipment.get(Catalog.Slot.WEAPON).id);
        assertFalse("and nothing is saved by looking", mine.saved.occupied());
        assertNull("so the bank does not lay it out", mine.loadout);
        assertEquals(1333, session.observe("a", closed(Map.of(), stock(1333)), true, 2).own.equipment.get(Catalog.Slot.WEAPON).id);
        View saved = session.act(Action.SAVE, "");
        assertFalse(saved.live);
        assertTrue(saved.mine.sameKit(saved.saved));
        View changed = session.observe("a", on, true, 3);
        assertEquals("from then on it stays as saved", 1333, changed.own.equipment.get(Catalog.Slot.WEAPON).id);
        // Nothing seen yet is nothing to show.
        View empty = session.observe("b", closed(Map.of(), Map.of()), true, 4);
        assertFalse(session.act(Action.MINE, "").live);
        assertFalse(empty.mine.occupied());
    }

    @Test public void effectsStayOffForThisAccount()
    {
        session.observe("a", player(90, 4151), true, 1);
        assertTrue(session.act(Action.EFFECTS, "").options.still);
        Session again = new Session(DATA, store);
        assertTrue(again.observe("a", player(90, 4151), true, 2).options.still);
        assertFalse(again.observe("b", player(90, 4151), true, 3).options.still);
        assertTrue(again.observe("a", player(90, 4151), true, 4).options.still);
        assertFalse(again.act(Action.EFFECTS, "").options.still);
    }

    @Test public void everyStyleIsComparedInsideTheSameRules()
    {
        Account a = new Account(levels(90), Set.of(), false, true, Map.of(4151, 1, 861, 1, 892, 500, 1381, 1, 556, 500, 558, 500),
            Map.of(), Map.of(), 1, true);
        View v = session.observe("a", a, true, 1);
        assertEquals("Scurrius", v.fight.name);
        double best = java.util.Arrays.stream(v.styles).max().getAsDouble();
        assertEquals("Auto takes the best one", best, v.plan.result.dps, 1e-9);
        for (Catalog.Style s : Catalog.Style.values())
        {
            View only = session.act(Action.valueOf(s.name()), "");
            assertEquals(s.name(), v.styles[s.ordinal()], only.plan == null ? 0 : only.plan.result.dps, 1e-9);
            assertArrayEquals("the comparison does not depend on the choice", v.styles, only.styles, 1e-9);
        }
        assertNull("Zulrah's phases decide the style", session.act(Action.SELECT, "Zulrah").styles);
    }

    @Test public void theSavedLoadoutIsMeasuredAsItIs()
    {
        session.observe("a", closed(Map.of(), stock(4151, 1127)), true, 1);
        View v = session.act(Action.SAVE, "");
        assertEquals(stock(4151, 1127).keySet(), v.own.equipment.values().stream().map(g -> g.id).collect(java.util.stream.Collectors.toSet()));
        assertTrue(v.own.result.dps > 0);
        // A bow without its arrows cannot attack, so there is no number to show.
        session.observe("a", closed(Map.of(), stock(861)), true, 2);
        assertNull(session.act(Action.SAVE, "").own);
        session.observe("a", closed(Map.of(), stock(861, 892)), true, 3);
        assertNotNull(session.act(Action.SAVE, "").own);
    }
}
