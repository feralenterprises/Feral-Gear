package com.feralenterprises.feralgear;

import java.awt.Component;
import java.awt.Container;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.SwingUtilities;
import net.runelite.api.gameval.DBTableID;
import org.junit.Test;
import com.feralenterprises.feralgear.Session.Action;
import com.feralenterprises.feralgear.Session.View;
import static com.feralenterprises.feralgear.TestAccounts.*;
import static org.junit.Assert.*;

/** Whether a trip is called ready only when it is, and whether what is missing stays in sight. */
public class ReadyTest
{
    private static final Slayer HOUNDS = new Slayer(DBTableID.SlayerTask.Row.SLAYER_TARGET_HELLHOUNDS, 5, 0);
    private static final Slayer RATS = new Slayer(DBTableID.SlayerTask.Row.SLAYER_TARGET_RATS, 5, 0);

    private interface Script { void run() throws Exception; }

    private static void swing(Script script) throws Exception
    {
        Throwable[] failure = new Throwable[1];
        SwingUtilities.invokeAndWait(() ->
        {
            try { script.run(); }
            catch (Throwable ex) { failure[0] = ex; }
        });
        if (failure[0] instanceof Error) throw (Error) failure[0];
        if (failure[0] != null) throw (Exception) failure[0];
    }

    private static Map<Integer, Integer> bank(int prayers)
    {
        Map<Integer, Integer> bank = stock(4151, 12954, 7462, 6585, 11840, 11283, 6733, 21795, 11832, 11834, 22978);
        bank.put(385, 100);
        bank.put(556, 300);
        bank.put(557, 210);
        bank.put(562, 420);
        bank.put(22209, 3);
        bank.put(12695, 5);
        if (prayers > 0) bank.put(2434, prayers);
        return bank;
    }

    private static Set<String> quests()
    {
        Set<String> all = new HashSet<>();
        DATA.gear.values().forEach(g -> all.add(g.quest));
        DATA.encounters.values().forEach(e -> all.add(e.quest));
        return all;
    }

    private static Account account(Map<Integer, Integer> bank, Map<Integer, Integer> pack, Map<Integer, Integer> worn, Slayer task)
    {
        return new Account(levels(99), quests(), false, true, bank, pack, worn, 1, true, null, null, true, true, false, Pouch.NONE, task);
    }

    /** The suggested gear on and everything there is packed. */
    private static Account packed(View v, Map<Integer, Integer> bank, Slayer task)
    {
        Map<Integer, Integer> worn = new HashMap<>(), left = new HashMap<>(bank);
        v.plan.equipment.values().forEach(g -> worn.put(g.id, v.kit.amount(g)));
        Map<Integer, Integer> pack = new HashMap<>(v.supplies.pack);
        for (Map<Integer, Integer> taken : List.of(worn, pack)) taken.forEach((id, n) ->
            left.computeIfPresent(id, (k, have) -> have > n ? have - n : null));
        return account(left, pack, worn, task);
    }

    private static final class Table
    {
        final Session session = new Session(DATA, new Memory());
        final List<String> sent = new ArrayList<>();
        final GearPanel panel;
        long now = 1000000000L;
        int parties, turn = 1;

        Table(int height)
        {
            GearPanel[] self = new GearPanel[1];
            self[0] = panel = new GearPanel(DATA, (action, value) ->
            {
                sent.add(action.name());
                self[0].showView(session.actFromPanel(action, value, self[0].currentView()));
            }, id -> null, id -> "Item " + id);
            panel.ui.motion.clock = () -> now;
            panel.ui.motion.staged = true;
            Runnable cheer = panel.next.ready;
            panel.next.ready = () -> { parties++; cheer.run(); };
            new javax.swing.JPanel(null).add(panel);
            panel.addNotify();
            panel.setSize(242, height);
        }

        Table see(String owner, Account a)
        {
            return show(session.observe(owner, a, true, turn++));
        }

        Table show(View v)
        {
            panel.showView(v);
            return pass();
        }

        Table pass()
        {
            for (int i = 0; i < 90; i++)
            {
                now += 16666667L;
                panel.ui.motion.tick();
            }
            lay(panel);
            lay(panel);
            return this;
        }

        NextStep step()
        {
            return panel.next.step();
        }

        View view()
        {
            return panel.currentView();
        }
    }

    private static void lay(Container c)
    {
        c.doLayout();
        for (Component x : c.getComponents()) if (x instanceof Container) lay((Container) x);
    }

    private static Table cerberus(int height, Slayer task)
    {
        Table t = new Table(height).see("a", account(bank(3), Map.of(), Map.of(), task));
        return t.show(t.session.act(Action.SELECT, "Cerberus"));
    }

    @Test public void onlyPotionsAndATaskMakeCerberusReady() throws Exception
    {
        for (int height : new int[]{560, 700, 1365}) swing(() ->
        {
            Table t = cerberus(height, Slayer.NONE);
            assertEquals(NextStep.Kind.FETCH, t.step().kind);
            assertTrue("in sight while the bank is open", t.panel.checks.isShowing() || t.panel.checks.isVisible());
            assertEquals("No Slayer task", t.panel.checks.text());
            t.see("a", packed(t.view(), bank(3), Slayer.NONE));
            assertEquals("Packed · 2 checks", t.step().title);
            for (int i = 0; i < 20; i++)
            {
                t.panel.chat.doClick(0);
                t.panel.next.doClick(0);
                t.panel.checks.doClick(0);
                t.panel.close();
                t.see("a", t.view().account);
            }
            assertEquals("Packed · 2 checks", t.step().title);
            assertEquals(0, t.parties);
            assertTrue(t.view().supplies.missing.contains("Still missing: 2 x Prayer potion."));
            // A task settles one of them, two potions the other.
            t.see("a", packed(t.view(), bank(3), HOUNDS));
            assertEquals("Packed · 1 check", t.step().title);
            assertEquals("2 Prayer potions short", t.panel.checks.text());
            Account rich = account(bank(5), t.view().account.pack, t.view().account.worn, HOUNDS);
            t.see("a", rich);
            assertEquals(NextStep.Kind.PACK, t.step().kind);
            t.see("a", packed(t.view(), bank(5), HOUNDS));
            assertEquals("Ready to go", t.step().title);
            assertTrue(t.panel.checks.isEmpty());
            assertEquals(1, t.parties);
            for (int i = 0; i < 5; i++) t.see("a", t.view().account);
            assertEquals("a refresh is not another party", 1, t.parties);
        });
    }

    @Test public void aTaskThatWasNotSeenIsNotCalledMissing() throws Exception
    {
        swing(() ->
        {
            Table t = cerberus(700, Slayer.UNKNOWN);
            Check task = t.view().supplies.checks.get(t.view().supplies.checks.size() - 1);
            assertEquals(Check.Kind.UNVERIFIED, task.kind);
            assertEquals("Check Slayer task", task.brief);
            assertFalse(task.text, task.text.contains("none"));
            assertEquals("what is certain comes first", "2 Prayer potions short", t.panel.checks.text());
            assertEquals(Check.Kind.BLOCKED, last(cerberus(700, RATS)).kind);
            assertEquals("Not your Slayer task", last(cerberus(700, RATS)).brief);
            assertEquals("No Slayer task", last(cerberus(700, Slayer.NONE)).brief);
        });
    }

    private static Check last(Table t)
    {
        List<Check> all = t.view().supplies.checks;
        return all.get(all.size() - 1);
    }

    @Test public void goodAdviceDoesNotHoldACompleteTripBack() throws Exception
    {
        swing(() ->
        {
            Map<Integer, Integer> bank = bank(40);
            bank.remove(11283);
            Table t = new Table(1365).see("a", account(bank, Map.of(), Map.of(), Slayer.NONE));
            t.show(t.session.act(Action.SELECT, "Vorkath"));
            assertTrue(t.view().supplies.checks.toString(), t.view().supplies.checks.stream().anyMatch(c -> c.kind == Check.Kind.ADVICE));
            List<Check> real = Check.open(t.view().supplies.checks, false);
            if (!real.isEmpty())
            {
                // An antidote is all this bank lacks for Vorkath.
                bank.put(12905, 5);
                t.see("a", account(bank, Map.of(), Map.of(), Slayer.NONE));
            }
            assertEquals(List.of(), Check.open(t.view().supplies.checks, false));
            t.see("a", packed(t.view(), bank, Slayer.NONE));
            assertEquals("Ready to go", t.step().title);
            assertTrue("the advice is still there to read", Sheets.Tips.know(t.view()).get(0).contains("super antifire"));
        });
    }

    @Test public void aSavedLoadoutIsNotShortOfWhatOnlyTheSuggestionWants() throws Exception
    {
        swing(() ->
        {
            Table t = new Table(700).see("a", account(Map.of(), stock(385), stock(4151), Slayer.NONE));
            t.show(t.session.act(Action.SELECT, "Cerberus")).show(t.session.act(Action.SAVE, "")).show(t.session.act(Action.MINE, ""));
            assertEquals("Packed · 1 check", t.step().title);
            assertEquals("No Slayer task", t.panel.checks.text());
            t.see("a", account(Map.of(), stock(385), stock(4151), HOUNDS));
            assertEquals("Ready to go", t.step().title);
            t.show(t.session.act(Action.SUGGESTED, ""));
            assertNotEquals(NextStep.Kind.READY, t.step().kind);
            assertTrue(t.panel.checks.text(), t.panel.checks.text().endsWith("short"));
        });
    }

    @Test public void nothingIsLeftOverFromAnotherBossOrPlayer() throws Exception
    {
        swing(() ->
        {
            Table t = cerberus(700, Slayer.NONE);
            t.show(t.session.act(Action.SELECT, "Scurrius"));
            assertFalse(t.panel.checks.text(), t.panel.checks.text().contains("Slayer"));
            t.see("b", account(bank(40), Map.of(), Map.of(), HOUNDS));
            t.show(t.session.act(Action.SELECT, "Cerberus"));
            assertEquals(List.of(), Check.open(t.view().supplies.checks, false));
            assertTrue(t.panel.checks.isEmpty());
            t.see("b", packed(t.view(), bank(40), HOUNDS));
            assertEquals(1, t.parties);
            // Looking at the bag again after a hop is not a new trip.
            Account a = t.view().account;
            t.see("b", new Account(a.levels, a.quests, a.iron, true, a.bank, a.pack, a.worn, 1, true, null, null, true, false, false, Pouch.NONE, HOUNDS));
            assertEquals(NextStep.Kind.WAIT, t.step().kind);
            t.see("b", a);
            assertEquals(NextStep.Kind.READY, t.step().kind);
            assertEquals(1, t.parties);
            t.show(null);
            assertFalse("logged out, nothing about the player stays", t.panel.checks.getParent().isVisible());
            assertEquals("Log in to start", t.step().title);
        });
    }

    @Test public void iconsAndNamesAreTheSameBag() throws Exception
    {
        swing(() ->
        {
            Table t = cerberus(700, Slayer.NONE);
            LoadoutCard card = t.panel.card;
            Map<Integer, Integer> pack = new HashMap<>(t.view().supplies.pack);
            int[] ids = card.bag.ids.clone();
            String saved = t.view().saved.encounter;
            card.bagHead.ways.parts.get(1).doClick(0);
            t.pass();
            assertFalse(card.bag.isVisible());
            card.bagHead.ways.parts.get(0).doClick(0);
            t.pass();
            assertTrue(card.bag.isVisible());
            assertArrayEquals(ids, card.bag.ids);
            assertEquals(pack, t.view().supplies.pack);
            assertEquals(saved, t.view().saved.encounter);
            assertEquals("nothing was asked of the session", List.of(), t.sent);
        });
    }

    @Test public void drinksBelowTheEdgeHaveAWayDown() throws Exception
    {
        for (int height : new int[]{560, 700, 900, 1040, 1365}) swing(() ->
        {
            Table t = new Table(height).see("a", account(bank(4), Map.of(), Map.of(), Slayer.NONE));
            t.show(t.session.act(Action.SELECT, "Vorkath"));
            ItemGrid drinks = t.panel.card.drinks;
            int foot = SwingUtilities.convertPoint(drinks, 0, drinks.getHeight(), t.panel.page).y;
            assertTrue(drinks.used() > 0);
            assertEquals(height + ": " + foot + " of " + t.panel.page.getHeight(), foot > t.panel.page.getHeight() + 2, t.panel.cue.isVisible());
            if (height <= 700) assertTrue(t.panel.cue.isVisible());
            if (!t.panel.cue.isVisible()) return;
            t.panel.cue.doClick(0);
            t.pass();
            foot = SwingUtilities.convertPoint(drinks, 0, drinks.getHeight(), t.panel.page).y;
            assertTrue(foot <= t.panel.page.getHeight() + 2);
            assertFalse(t.panel.cue.isVisible());
        });
    }

    @Test public void redGreenAndBlueStayWithTheirStylesAndTheTickIsNotAColour() throws Exception
    {
        swing(() ->
        {
            for (Catalog.Style style : Catalog.Style.values())
            {
                java.awt.Color c = Ui.style(style);
                int most = Math.max(c.getRed(), Math.max(c.getGreen(), c.getBlue()));
                assertEquals(most, style == Catalog.Style.MELEE ? c.getRed() : style == Catalog.Style.RANGED ? c.getGreen() : c.getBlue());
            }
            // Drawn in one colour, every sign still has its own shape.
            Set<String> shapes = new HashSet<>();
            for (int i = 0; i < 6; i++)
            {
                BufferedImage m = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
                java.awt.Graphics2D g = m.createGraphics();
                if (i < 3) Mark.style(g, Catalog.Style.values()[i], 3, 3);
                else if (i == 3) Mark.tick(g, 3, 3, Ui.GREEN);
                else if (i == 4) Mark.warn(g, 3, 3);
                else Mark.move(g, 3, 3);
                g.dispose();
                StringBuilder shape = new StringBuilder();
                for (int p = 0; p < 256; p++)
                {
                    int rgb = m.getRGB(p % 16, p / 16);
                    shape.append(rgb >>> 24 == 0 ? '.' : (rgb & 0xFFFFFF) == 0 ? 'o' : '#');
                }
                shapes.add(shape.toString());
            }
            assertEquals(6, shapes.size());
        });
    }

    @Test public void bandosIsFoundThroughThePicture() throws Exception
    {
        swing(() ->
        {
            Table t = cerberus(700, Slayer.NONE);
            t.panel.lair.view.doClick(0);
            ((BossSheet) t.panel.sheet()).query.input.setText("bandos");
            t.pass();
            ((BossSheet) t.panel.sheet()).query.input.postActionEvent();
            t.pass();
            assertEquals("General Graardor", t.view().fight.name);
            assertEquals(List.of("SELECT"), t.sent);
        });
    }
}
