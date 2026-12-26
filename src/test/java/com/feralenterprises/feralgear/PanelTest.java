package com.feralenterprises.feralgear;

import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import org.junit.Test;
import com.feralenterprises.feralgear.Controls.Row;
import com.feralenterprises.feralgear.Controls.Segments;
import com.feralenterprises.feralgear.Controls.Words;
import com.feralenterprises.feralgear.Toolbar.Tool;
import static com.feralenterprises.feralgear.Session.*;
import static com.feralenterprises.feralgear.TestAccounts.*;
import static org.junit.Assert.*;

/** The whole panel, built and clicked off screen with a clock that only moves when told to. */
public class PanelTest
{
    private static final int WIDTH = 242, TALL = 1365;
    private static final String LONG = "Dragon hunter crossbow (ornamented) with a VeryLongUnbrokenEquipmentName";
    private static final Map<Integer, String> NAMES = Map.of(
        385, "Shark", 2434, "Prayer potion(4)", 22209, "Extended super antifire(4)",
        29824, "Extended anti-venom+(4)", 23685, "Divine super combat potion(4)",
        13441, "Anglerfish", 556, "Air rune", 557, "Earth rune", 562, "Chaos rune");

    /** Runs on the event thread, like everything that touches the panel. */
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

    private static Session example()
    {
        Session session = new Session(DATA, new Memory());
        Map<Integer, Integer> bank = stock(22978, 12018, 11283, 21295, 22981, 13239, 11832, 11834,
            24271, 11773, 23685, 22209, 29824, 13441, 4151, 2434, 2434, 2434);
        bank.put(385, 104);
        bank.put(556, 300);
        bank.put(557, 210);
        bank.put(562, 420);
        Account a = new Account(levels(99), Set.of("DRAGON_SLAYER_I", "DRAGON_SLAYER_II", "THE_FREMENNIK_EXILES"),
            true, true, bank, stock(385, 385, 385, 2434), stock(861, 892, 2503, 2497), 1, true);
        session.observe("example", a, true, 1);
        session.act(Action.SELECT, "Vorkath");
        session.act(Action.SAVE, "");
        session.act(Action.SWAP, "");
        session.act(Action.SUGGESTED, "");
        return session;
    }

    /** One panel with its own clock. Clicks go to the session unless the test only wants to record them. */
    private static final class Stage
    {
        final List<String> calls = new ArrayList<>();
        final GearPanel panel;
        final Session session;
        long now = 1000000000L;

        Stage(Session session, boolean live, boolean stress)
        {
            this.session = session;
            BufferedImage sprite = new BufferedImage(36, 32, BufferedImage.TYPE_INT_ARGB);
            GearPanel[] self = new GearPanel[1];
            self[0] = panel = new GearPanel(DATA, (action, value) ->
            {
                calls.add(value.isEmpty() ? action.name() : action.name() + " " + value);
                if (live) self[0].showView(session.actFromPanel(action, value, self[0].currentView()));
            }, id -> stress ? sprite : null, id -> stress ? LONG : NAMES.get(id));
            panel.ui.motion.clock = () -> now;
            panel.ui.motion.staged = true;
            // With peers, validate() lays out exactly what a window would and nothing more. The holder keeps it off screen.
            new javax.swing.JPanel(null).add(panel);
            panel.addNotify();
            panel.setSize(WIDTH, TALL);
        }

        Stage show(View view)
        {
            panel.showView(view);
            return pass(1.5);
        }

        /** Let time go by the way the Swing timer would. */
        Stage pass(double seconds)
        {
            for (int i = 0; i < Math.ceil(seconds * 60); i++)
            {
                now += 16666667L;
                panel.ui.motion.tick();
            }
            layout(panel);
            return this;
        }

        BufferedImage draw()
        {
            return draw(1);
        }

        BufferedImage draw(double scale)
        {
            layout(panel);
            BufferedImage image = new BufferedImage((int) (WIDTH * scale), (int) (panel.getHeight() * scale), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics();
            g.scale(scale, scale);
            panel.printAll(g);
            g.dispose();
            return image;
        }

        /** Everything visible stays inside its parent, except what scrolls. */
        Stage fits()
        {
            layout(panel);
            inside(panel);
            draw();
            return this;
        }

        Tap tap(String name)
        {
            Tap found = find(panel, name);
            assertNotNull("No control named " + name + " in " + names(panel), found);
            return found;
        }

        Stage click(String name)
        {
            Tap t = tap(name);
            assertTrue(name + " is off", t.isEnabled());
            t.doClick(0);
            return pass(.6);
        }

        Stage open(Tool tool)
        {
            panel.use(tool);
            return pass(.6);
        }

        /** The way a player changes boss: the picture, then the list. */
        Stage pick(String boss)
        {
            panel.lair.view.doClick(0);
            ((BossSheet) panel.sheet()).tile(boss).doClick(0);
            return pass(.6);
        }

        String text()
        {
            return String.join("\n", texts(panel, new ArrayList<>()));
        }

        List<String> taken()
        {
            List<String> copy = List.copyOf(calls);
            calls.clear();
            return copy;
        }
    }

    private static Stage stage(Session s, boolean live)
    {
        return new Stage(s, live, false);
    }

    private static void layout(GearPanel panel)
    {
        panel.validate();
    }

    private static void inside(Container c)
    {
        for (Component child : c.getComponents())
        {
            if (!child.isVisible()) continue;
            boolean scrolls = c instanceof Scroller;
            assertTrue(child.getClass().getSimpleName() + " " + child.getBounds() + " in " + c.getClass().getSimpleName() + " " + c.getSize(),
                child.getX() >= 0 && child.getX() + child.getWidth() <= c.getWidth() &&
                    (scrolls || child.getY() >= 0 && child.getY() + child.getHeight() <= c.getHeight()));
            assertTrue(child.getClass().getSimpleName() + " has no size", child.getWidth() > 0 && child.getHeight() > 0 || scrolls);
            if (child instanceof Words)
            {
                Words words = (Words) child;
                assertEquals(words.text, words.heightFor(words.getWidth()), words.getHeight());
                for (String line : words.lines(words.getWidth())) assertFalse(words.text, line.isBlank());
            }
            if (child instanceof Container) inside((Container) child);
        }
    }

    /** A visible control by its label, or by its hint for buttons that only show a picture. */
    private static Tap find(Container parent, String name)
    {
        for (Component child : parent.getComponents())
        {
            if (!child.isVisible()) continue;
            if (child instanceof Tap && (name.equals(((Tap) child).getText()) || name.equals(((Tap) child).getToolTipText()))) return (Tap) child;
            if (child instanceof Container)
            {
                Tap found = find((Container) child, name);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static List<String> names(Container parent)
    {
        List<String> all = new ArrayList<>();
        for (Component child : parent.getComponents())
        {
            if (!child.isVisible()) continue;
            if (child instanceof Tap) all.add(((Tap) child).getText());
            if (child instanceof Container) all.addAll(names((Container) child));
        }
        return all;
    }

    private static List<String> texts(Container parent, List<String> all)
    {
        for (Component child : parent.getComponents())
        {
            if (!child.isVisible()) continue;
            if (child instanceof Words) all.add(((Words) child).text);
            else if (child instanceof Tap)
            {
                all.add(((Tap) child).getText());
                String more = child.getAccessibleContext().getAccessibleDescription();
                if (more != null) all.add(more);
            }
            else if (child instanceof Part && child.getAccessibleContext().getAccessibleName() != null)
                all.add(child.getAccessibleContext().getAccessibleName());
            if (child instanceof Container) texts((Container) child, all);
        }
        return all;
    }

    private static <T> T first(Container parent, Class<T> type)
    {
        for (Component child : parent.getComponents())
        {
            if (!child.isVisible()) continue;
            if (type.isInstance(child)) return type.cast(child);
            if (child instanceof Container)
            {
                T found = first((Container) child, type);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void mouse(Component c, int id, int x, int y)
    {
        c.dispatchEvent(new MouseEvent(c, id, 0, 0, x, y, 0, false));
    }

    // ---- the page -------------------------------------------------------------------------------------------------

    @Test public void everyBossFitsWithLongNamesAndSpriteSpace() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = new Stage(s, false, true);
            for (String name : DATA.fights.keySet()) stage.show(s.act(Action.SELECT, name)).fits();
            // Dragging the window edge reuses the same background.
            for (int height = 900; height < 1000; height += 7)
            {
                stage.panel.setSize(WIDTH, height);
                stage.fits();
            }
            for (int height : new int[]{420, 700, 2000})
            {
                stage.panel.setSize(WIDTH, height);
                for (String name : List.of("Zulrah", "Thermonuclear smoke devil", "Callisto"))
                {
                    stage.show(s.act(Action.SELECT, name)).fits();
                    for (Tool tool : Tool.values())
                    {
                        if (tool.tab() == tool && tool != Tool.SETTINGS || tool == Tool.RISK && !stage.panel.currentView().wild) continue;
                        stage.open(tool).fits();
                        Sheet sheet = stage.panel.sheet();
                        assertTrue(tool + " at " + height, sheet.getY() >= 40 && sheet.getY() + sheet.getHeight() <= height);
                    }
                    stage.panel.browse();
                    stage.pass(.6).fits();
                    stage.panel.close();
                    stage.pass(.6);
                }
            }
        });
    }

    @Test public void gearAndBagShareOneScreenWithoutScrolling() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = stage(s, false);
            for (int height : new int[]{960, 1080, TALL})
            {
                stage.panel.setSize(WIDTH, height);
                for (String name : DATA.fights.keySet())
                {
                    View v = s.act(Action.SELECT, name);
                    stage.show(v);
                    if (v.plan == null) continue;
                    LoadoutCard card = stage.panel.card;
                    assertTrue(card.gear.isVisible() && card.bag.isVisible());
                    assertEquals(28, card.bag.ids.length);
                    assertEquals(name + " at " + height, 0, stage.panel.page.limit());
                    int foot = SwingUtilities.convertPoint(card.bag, 0, card.bag.getHeight(), stage.panel).y;
                    assertTrue(name + " bag ends at " + foot, foot <= stage.panel.page.getY() + stage.panel.page.getHeight());
                }
            }
        });
    }

    @Test public void aTallerWindowGetsMoreAndNeverScrollsForIt() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = stage(s, false).show(s.act(Action.SELECT, "Zulrah"));
            int lair = 0, chat = 0;
            boolean names = false;
            for (int height = 500; height <= 2000; height += 20)
            {
                stage.panel.setSize(WIDTH, height);
                stage.fits();
                LoadoutCard.Names list = first(stage.panel, LoadoutCard.Names.class);
                assertTrue("what was there stays, at " + height, (stage.panel.chat.isVisible() || chat == 0) && (list != null || !names));
                chat = stage.panel.chat.isVisible() ? stage.panel.chat.getHeight() : 0;
                names = list != null;
                lair = Math.max(lair, stage.panel.lair.getHeight());
                if (names) assertEquals("the names are extra", 0, stage.panel.page.limit());
            }
            assertTrue(names && chat == Chat.MOST && lair == Lair.MOST);
            // Every piece is listed, weapon first, and pointing at a name points at its slot.
            LoadoutCard.Names list = first(stage.panel, LoadoutCard.Names.class);
            assertEquals(stage.panel.card.gear.used(), list.cells().size());
            assertEquals(6, (int) list.cells().get(0));
            mouse(list, MouseEvent.MOUSE_MOVED, 40, 24 + 14 + 3);
            assertEquals((int) list.cells().get(1), stage.panel.card.gear.hover());
            mouse(list, MouseEvent.MOUSE_EXITED, 0, 0);
            assertEquals(-1, stage.panel.card.gear.hover());
        });
    }

    /** Prices for everything this account has, as if they had just been read. */
    private static Risk.Data priced(Account a)
    {
        Map<Integer, Risk.Quote> quotes = new HashMap<>();
        a.stock.keySet().forEach(id -> quotes.put(id, new Risk.Quote("Item " + id, 1000, id, true)));
        return new Risk.Data(quotes, false, false, false, false, "", true);
    }

    @Test public void nothingThePlayerClicksMovesTheBossWindow() throws Exception
    {
        swing(() ->
        {
            for (int height : new int[]{620, 1040, 1095, 1200, 1300, TALL})
                for (boolean message : new boolean[]{false, true})
                {
                    Session s = example();
                    Account a = s.act(Action.SUGGESTED, "").account;
                    Stage stage = stage(s, true).show(s.observe("example", a, !message, 2, priced(a)));
                    stage.panel.setSize(WIDTH, height);
                    stage.pass(.05);
                    Component[] parts = {stage.panel.lair, stage.panel.page, stage.panel.tools};
                    java.awt.Rectangle[] places = java.util.Arrays.stream(parts).map(Component::getBounds).toArray(java.awt.Rectangle[]::new);
                    for (String boss : new String[]{"Zulrah", "Barrows", "Cerberus", "Callisto", "Vorkath"})
                    {
                        View picked = s.act(Action.SELECT, boss);
                        // The Wilderness is planned once prices are there. Waiting for them takes no room either.
                        for (Risk.Data prices : new Risk.Data[]{Risk.Data.EMPTY, priced(a)})
                        {
                            stage.show(s.observe("example", picked.account, !message, 3, prices));
                            for (String name : new String[]{"", "Names", "Icons", "Saved gear", "Loadout"})
                            {
                                Tap tap = name.isEmpty() ? null : find(stage.panel, name);
                                if (tap != null) tap.doClick(0);
                                stage.pass(.05);
                                for (int i = 0; i < parts.length; i++)
                                    assertEquals(boss + " " + name + " at " + height + (message ? " with a message" : ""), places[i], parts[i].getBounds());
                            }
                        }
                    }
                }
        });
    }

    @Test public void aWildernessBossWaitsForPricesWithoutAFalseAlarm() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = stage(s, false).show(s.act(Action.SELECT, "Zulrah"));
            View waiting = s.act(Action.SELECT, "Callisto");
            assertTrue(waiting.pricing);
            assertNull(waiting.plan);
            assertEquals(List.of(), waiting.supplies.missing);
            stage.show(waiting);
            assertEquals("Checking prices", stage.panel.next.step().title);
            assertEquals(NextStep.Kind.WAIT, stage.panel.next.step().kind);
            assertFalse(stage.text(), stage.text().contains("Nothing") || stage.text().contains("missing"));
            assertEquals(0, stage.panel.lair.hits().length);
            // A moment later the gear is put on and the boss takes its hits.
            View known = s.observe("example", waiting.account, true, 2, priced(waiting.account));
            assertFalse(known.pricing);
            assertNotNull(known.plan);
            stage.panel.showView(known);
            ItemGrid gear = stage.panel.card.gear;
            int last = gear.ids.length - 1;
            while (gear.ids[last] == 0) last--;
            assertEquals("piece by piece", 0, gear.arrived(last), 0);
            stage.pass(1);
            assertEquals(1, gear.arrived(last), 0);
            assertEquals((int) known.plan.result.max, stage.panel.lair.hits()[stage.panel.lair.hits().length - 1]);
            int[] rolled = stage.panel.lair.hits();
            stage.show(s.observe("example", waiting.account, true, 3, priced(waiting.account)));
            assertSame("a refresh does not start the fight again", rolled, stage.panel.lair.hits());
            // Without limits there is nothing to wait for.
            s.act(Action.GUARD, "");
            View free = s.observe("example", waiting.account, true, 4);
            assertFalse(free.pricing);
            assertNotNull(free.plan);
        });
    }

    @Test public void theBossIsPickedFromItsPictureWithTheLastOnesFirst() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = stage(s, true).show(s.act(Action.SELECT, "Zulrah"));
            stage.pick("Vorkath");
            assertEquals("Vorkath", stage.panel.currentView().fight.name);
            assertNull(stage.panel.sheet());
            stage.taken();
            stage.pick("Vorkath");
            assertTrue("the current boss does nothing", stage.taken().isEmpty());
            stage.panel.lair.view.doClick(0);
            stage.pass(.6).fits();
            BossSheet list = (BossSheet) stage.panel.sheet();
            assertEquals(stage.panel.currentView().recent, list.shown().subList(0, 6));
            assertEquals("everyone once", DATA.fights.size(), Set.copyOf(list.shown()).size());
            assertEquals(DATA.fights.size(), list.shown().size());
            for (Tool tool : Toolbar.TABS) assertFalse(stage.panel.tools.tap(tool).isSelected());
            stage.panel.lair.view.doClick(0);
            stage.pass(.6);
            assertNull("the picture opens and closes the same list", stage.panel.sheet());
            assertTrue(stage.panel.tools.tap(Tool.GEAR).isSelected());
        });
    }

    @Test public void anIncompleteOrEmptyAccountGetsStepsInsteadOfGear() throws Exception
    {
        swing(() ->
        {
            Stage stage = stage(new Session(DATA, new Memory()), false);
            stage.panel.waiting("Log in on a regular world.");
            stage.pass(1).fits();
            assertEquals("Log in to start", stage.panel.next.step().title);
            assertTrue(stage.panel.chat.isVisible() && stage.panel.chat.text().startsWith("Log in on a regular world"));
            assertNotNull("the slots are there, with nothing in them", first(stage.panel, ItemGrid.Empty.class));
            stage.panel.next.doClick(0);
            stage.panel.waiting("Reading account...");
            assertTrue(stage.pass(1).fits().text().contains("Reading account..."));
            assertFalse(stage.panel.tools.isVisible());
            assertFalse(stage.panel.tools.isVisible());
            for (boolean checking : new boolean[]{false, true})
            {
                Session s = new Session(DATA, new Memory());
                Account a = new Account(levels(70), Set.of(), false, true, null, Map.of(), Map.of(), 1, false, null, null,
                    false, false, checking, Pouch.NONE);
                stage.show(s.observe("new", a, true, 1)).fits();
                assertEquals(checking ? "Checking your bank" : "Open your bank", stage.panel.next.step().title);
                stage.panel.next.doClick(0);
                assertNull(first(stage.panel, LoadoutCard.class));
                assertTrue("bosses can be browsed first", stage.panel.lair.view.isEnabled());
            }
            // Gear on but no scan yet: only what is carried is known, so the card asks for the bank.
            for (int weapon : new int[]{4151, 1127})
                for (boolean checking : new boolean[]{false, true})
                {
                    Session s = new Session(DATA, new Memory());
                    Account a = new Account(levels(70), Set.of(), false, true, null, Map.of(), stock(weapon), 1, false, null, null,
                        true, true, checking, Pouch.NONE);
                    stage.show(s.observe("worn", a, true, 1)).fits();
                    assertEquals(checking ? "Checking your bank" : "Open your bank", stage.panel.next.step().title);
                    assertTrue(visible(stage.panel.next));
                    assertFalse(stage.text().contains("Nothing you own works here"));
                    // A saved loadout that is already on needs no bank.
                    stage.show(s.act(Action.SAVE, ""));
                    assertEquals(NextStep.Kind.READY, stage.panel.next.step().kind);
                }
            // Nothing owned for this fight: the reason is on the page and Combat still opens.
            Session s = new Session(DATA, new Memory());
            s.observe("poor", player(40, 385), false, 1);
            stage.show(s.act(Action.SELECT, "Thermonuclear smoke devil")).fits();
            assertTrue(stage.text(), stage.text().contains("Nothing you own works here"));
            assertTrue(stage.text().contains("Turn on Bank Tags to see this gear in your bank."));
            assertEquals("No gear for this boss", stage.panel.next.step().title);
            stage.open(Tool.SETTINGS).fits();
        });
    }

    @Test public void theBarSaysWhenTheBankWasLastSeen() throws Exception
    {
        swing(() ->
        {
            Session s = new Session(DATA, new Memory());
            Stage stage = stage(s, false);
            for (boolean open : new boolean[]{true, false})
            {
                stage.show(s.observe("owner", new Account(levels(90), Set.of(), true, true,
                    open ? stock(4151, 385) : null, Map.of(), Map.of(), 1, open), true, 1)).fits();
                assertEquals(open ? "In your bank, on the Best in Bank tab" : "In your bank. Open it to get them", stage.panel.next.step().detail);
                assertEquals(!open, stage.panel.next.getToolTipText().contains("\nBank last seen "));
            }
        });
    }

    @Test public void theLairShowsTheBossTheWayTheGameWould() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = stage(s, false).show(s.act(Action.SELECT, "Cerberus"));
            assertEquals("Cerberus. Change boss", stage.panel.lair.view.getAccessibleContext().getAccessibleName());
            assertEquals("Level 318. 600 hitpoints. Cerberus' Lair", stage.panel.lair.view.getAccessibleContext().getAccessibleDescription());
            // The game's own nine colours, from far above the player to far below.
            int[] colours = {0xFF0000, 0xFF3000, 0xFF7000, 0xFFB000, 0xFFFF00, 0xC0FF00, 0x80FF00, 0x40FF00, 0x00FF00};
            int[] levels = {110, 109, 106, 103, 100, 97, 96, 93, 90};
            for (int i = 0; i < colours.length; i++) assertEquals("level " + levels[i], colours[i], Lair.threat(100, levels[i]).getRGB() & 0xffffff);
            assertEquals(colours[1], Lair.threat(100, 107).getRGB() & 0xffffff);
            assertEquals(colours[8], Lair.threat(100, 3).getRGB() & 0xffffff);
        });
    }

    @Test public void theLinesUnderTheGearSayHowToAttackOrWhatIsPointedAt() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            View v = s.act(Action.SUGGESTED, "");
            Stage stage = stage(s, false).show(v);
            LoadoutCard.Info info = first(stage.panel, LoadoutCard.Info.class);
            ItemGrid gear = stage.panel.card.gear;
            Stance how = Stance.of(v.plan);
            assertEquals(6, gear.nextGear());
            assertEquals(how.title, info.title);
            assertEquals(v.plan.equipment.get(Catalog.Slot.WEAPON).name, info.detail);
            mouse(gear, MouseEvent.MOUSE_MOVED, 90, 10);
            assertTrue(info.detail, info.detail.startsWith("Head"));
            mouse(gear, MouseEvent.MOUSE_EXITED, 0, 0);
            assertEquals(how.title, info.title);
            mouse(stage.panel.card.bag, MouseEvent.MOUSE_MOVED, 20, 10);
            assertNotEquals(how.title, info.title);
            // A refresh while pointing keeps the line where the pointer is.
            String shown = info.title;
            stage.show(s.observe("example", v.account, true, 2));
            assertEquals(shown, info.title);
            mouse(stage.panel.card.bag, MouseEvent.MOUSE_EXITED, 0, 0);
            // Every number explains itself in the same place, at once.
            LoadoutCard.Stats stats = first(stage.panel, LoadoutCard.Stats.class);
            Set<String> titles = new java.util.HashSet<>();
            for (int tile = 0; tile < 6; tile++)
            {
                mouse(stats, MouseEvent.MOUSE_MOVED, 20 + tile % 3 * 62, 10 + tile / 3 * 31);
                assertEquals(tile, stats.hover());
                assertEquals(stats.say(tile)[0], info.title);
                titles.add(info.title);
            }
            assertEquals(6, titles.size());
            assertTrue(titles.contains(String.format("%.2f damage per second", v.plan.result.dps)));
            mouse(stats, MouseEvent.MOUSE_EXITED, 0, 0);
            assertEquals(how.title, info.title);

            Account a = v.account;
            Map<Integer, Integer> bank = new HashMap<>(a.bank);
            bank.remove(22978);
            stage.show(s.observe("example", new Account(a.levels, a.quests, true, true, bank, a.pack, stock(22978), 2, true), true, 2));
            assertNotEquals("the weapon is on", 6, gear.nextGear());
            for (String key : new String[]{"RIGHT", "DOWN"}) gear.getActionMap().get(key).actionPerformed(null);
            assertTrue(gear.getAccessibleContext().getAccessibleName(), gear.getAccessibleContext().getAccessibleName().startsWith("Neck"));
            assertTrue(info.detail, info.detail.startsWith("Neck"));
        });
    }

    @Test public void theNextCardLeadsFromTheBankToTheTeleport() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = stage(s, true).show(s.act(Action.SELECT, "Cerberus"));
            NextCard card = stage.panel.next;
            assertEquals(NextStep.Kind.FETCH, card.step().kind);
            View v = stage.panel.currentView();
            Account a = v.account;
            Map<Integer, Integer> worn = new HashMap<>();
            v.plan.equipment.values().forEach(g -> worn.put(g.id, v.kit.amount(g)));
            Map<Integer, Integer> bank = without(a.bank, worn);
            stage.show(s.observe("example", new Account(a.levels, a.quests, a.iron, a.members, bank, a.pack, worn, 2, true), true, 2));
            assertEquals(NextStep.Kind.PACK, card.step().kind);
            assertEquals(stage.panel.card.gear.used(), stage.panel.card.gear.wornCount());
            Map<Integer, Integer> wanted = stage.panel.currentView().supplies.pack, all = new HashMap<>(bank);
            a.pack.forEach((id, n) -> all.merge(id, n, Integer::sum));
            stage.show(s.observe("example", new Account(a.levels, a.quests, a.iron, a.members, without(all, wanted), wanted, worn, 3, true), true, 3));
            // Reading what is not settled, in the chatbox or on the page, settles none of it.
            List<String> check = List.copyOf(stage.panel.currentView().supplies.missing);
            assertEquals(2, check.size());
            for (int height : new int[]{TALL, 700, 560})
            {
                stage.panel.setSize(WIDTH, height);
                stage.pass(.1);
                for (int i = 0; i < 12; i++) if (stage.panel.chat.isVisible()) stage.panel.chat.doClick(0);
                assertEquals("Packed · 2 checks", card.step().title);
                card.doClick(0);
                stage.pass(.6);
                assertTrue(stage.panel.sheet() instanceof Sheets.Tips);
                assertTrue(stage.text(), stage.text().contains(check.get(0)) && stage.text().contains(check.get(1)));
                stage.panel.close();
                assertEquals(NextStep.Kind.CHECK, card.step().kind);
                assertEquals(check, stage.panel.currentView().supplies.missing);
            }
            stage.show(s.act(Action.SELECT, "Zulrah")).show(s.act(Action.SELECT, "Cerberus"));
            assertEquals(NextStep.Kind.CHECK, card.step().kind);
            assertTrue("the card never does anything in the game", stage.taken().isEmpty());
        });
    }

    @Test public void aTripThatJustBecameReadyIsCelebratedOnce() throws Exception
    {
        swing(() ->
        {
            Session s = new Session(DATA, new Memory());
            Account on = new Account(levels(90), Set.of(), false, true, stock(385), stock(385), stock(4151), 1, true);
            Account off = new Account(levels(90), Set.of(), false, true, stock(385, 4151), stock(385), Map.of(), 1, true);
            s.observe("a", on, true, 1);
            Stage stage = stage(s, false);
            int[] parties = {0};
            Runnable lair = stage.panel.next.ready;
            stage.panel.next.ready = () -> { parties[0]++; lair.run(); };
            stage.show(s.act(Action.SAVE, ""));
            assertEquals(NextStep.Kind.READY, stage.panel.next.step().kind);
            assertEquals("it was ready to begin with", 0, parties[0]);
            stage.show(s.observe("a", off, true, 2));
            stage.panel.showView(s.observe("a", on, true, 3));
            assertEquals(1, parties[0]);
            BufferedImage party = stage.pass(.5).draw();
            stage.pass(3).show(s.observe("a", on, true, 4));
            assertEquals("a refresh is not another one", 1, parties[0]);
            assertFalse(java.util.Arrays.equals(pixels(party), pixels(stage.draw())));
        });
    }

    private static Map<Integer, Integer> without(Map<Integer, Integer> bank, Map<Integer, Integer> taken)
    {
        Map<Integer, Integer> left = new HashMap<>(bank);
        taken.forEach((id, n) -> left.computeIfPresent(id, (key, had) -> had > n ? had - n : null));
        return left;
    }

    @Test public void suggestedAndMyLoadoutAreOneClickApart() throws Exception
    {
        swing(() ->
        {
            Session s = new Session(DATA, new Memory());
            Stage stage = stage(s, true);
            stage.show(s.observe("a", shut(Map.of(), Map.of()), true, 1));
            // Nothing known yet, so there is nothing to choose between.
            assertFalse(stage.panel.tools.isVisible());
            stage.show(s.observe("a", shut(stock(385), stock(4151)), true, 2)).click("Saved gear");
            // Nothing saved: the page shows what is on now, and saving it is one click.
            assertTrue(stage.text().contains("Nothing saved yet"));
            LoadoutCard card = stage.panel.card;
            assertTrue(stage.panel.currentView().live && card.isVisible());
            assertEquals(4151, card.gear.ids[6]);
            assertEquals(385, card.bag.ids[0]);
            assertNull("there is nothing left to do", card.gear.signal(6));
            assertNull(card.bag.signal(0));
            assertNotNull("with what it can do here", stage.panel.currentView().own);
            assertEquals("and nothing to walk through", NextStep.Kind.WAIT, stage.panel.next.step().kind);
            assertFalse(stage.panel.currentView().saved.occupied());
            // What is on changes, and the page with it.
            stage.show(s.observe("a", shut(stock(385), stock(861)), true, 3));
            assertEquals(861, card.gear.ids[6]);
            stage.show(s.observe("a", shut(stock(385), stock(4151)), true, 4));
            stage.fits().click("Save this loadout");
            assertEquals(Page.SAVED, stage.panel.currentView().page);
            assertFalse(stage.panel.currentView().live);
            assertEquals(1, card.gear.used());
            assertEquals(1, card.bag.used());
            assertEquals(Ui.GREEN, card.gear.signal(6));
            assertEquals("Loadout saved.", stage.panel.lair.notice());
            stage.pass(3);
            assertEquals("it leaves by itself", "", stage.panel.lair.notice());
            stage.click("Loadout").click("Saved gear");
            assertEquals(List.of("MINE", "SAVE", "SUGGESTED", "MINE"), stage.taken());
            stage.fits();
            // With nothing on there is nothing to show yet.
            stage.show(s.observe("b", new Account(levels(90), Set.of(), false, true, stock(385), Map.of(), Map.of(), 1, true), true, 5));
            stage.click("Saved gear").fits();
            assertFalse(card.isVisible());
            assertTrue(stage.text().contains("Put something on first"));
            assertNull(find(stage.panel, "Save this loadout"));
        });
    }

    private static boolean visible(Component c)
    {
        for (; c != null; c = c.getParent()) if (!c.isVisible()) return false;
        return true;
    }

    private static Account shut(Map<Integer, Integer> pack, Map<Integer, Integer> worn)
    {
        return new Account(levels(90), Set.of(), false, true, null, pack, worn, 0, false);
    }

    @Test public void myLoadoutShowsItsOwnDamageNextToTheSuggestion() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = stage(s, true).show(s.act(Action.MINE, ""));
            View v = stage.panel.currentView();
            assertNotNull(v.own);
            assertTrue(v.own.result.dps < v.plan.result.dps);
            LoadoutCard.Stats stats = first(stage.panel, LoadoutCard.Stats.class);
            assertEquals(String.format("Suggested gear does %.2f", v.plan.result.dps), stats.say(0)[1]);
            assertTrue(stats.getAccessibleContext().getAccessibleName().contains(String.format("DPS %.2f", v.own.result.dps)));
            assertSame("the lair tries out the gear on show", v.own, stage.panel.card.plan());
            stage.click("Loadout");
            assertFalse(stats.say(0)[1].contains("Suggested gear"));
            // A bag without gear has nothing to measure.
            Session bare = new Session(DATA, new Memory());
            bare.observe("b", new Account(levels(90), Set.of(), true, true, Map.of(), stock(385), Map.of(), 1, true), true, 1);
            stage.show(bare.act(Action.SAVE, "")).fits();
            assertNull(stage.panel.currentView().own);
            assertNull(stats.say(0));
            assertEquals("No gear saved", first(stage.panel, LoadoutCard.Info.class).title);
        });
    }

    @Test public void bothSetsOfATwoStyleFightAreOneClickApart() throws Exception
    {
        swing(() ->
        {
            Session s = new Session(DATA, new Memory());
            s.observe("a", HybridTest.kit(), true, 1);
            Stage stage = stage(s, true).show(s.act(Action.SELECT, "Zulrah"));
            LoadoutCard card = stage.panel.card;
            assertNotNull(stage.panel.currentView().kit.swap);
            int main = card.gear.ids[6];
            Look green = stage.panel.ui.look();
            stage.click("Blue form");
            assertEquals(1, card.set());
            assertNotEquals(main, card.gear.ids[6]);
            assertNotSame("the panel follows Zulrah's colour", green, stage.panel.ui.look());
            assertEquals("hits in the lair come from this set", (int) card.plan().result.max,
                stage.panel.lair.hits()[stage.panel.lair.hits().length - 1]);
            assertTrue("looking at the other set asks nothing of the session", stage.taken().isEmpty());
            stage.show(s.observe("a", HybridTest.kit(), true, 2));
            assertEquals("a bank refresh keeps the set", 1, card.set());
            stage.click("Highlight both sets in my inventory");
            assertEquals(List.of("MARK"), stage.taken());
            assertTrue(stage.tap("Stop highlighting").isSelected());
            stage.click("Green / red");
            assertTrue("one switch for both sets", stage.tap("Stop highlighting").isSelected());
            stage.taken();
            stage.show(s.act(Action.SELECT, "Scurrius"));
            assertEquals(0, card.set());
            assertNull(find(stage.panel, "Blue form"));
            stage.fits();
        });
    }

    @Test public void everyItemOnTheScreenHasItsPictureAndStackSize() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = stage(s, true);
            Session rich = new Session(DATA, new Memory());
            rich.observe("a", HybridTest.kit(), true, 1);
            for (Session one : new Session[]{s, rich})
                for (String boss : DATA.fights.keySet())
                    for (Action page : new Action[]{Action.SUGGESTED, Action.MINE})
                    {
                        one.act(Action.SELECT, boss);
                        View v = one.act(page, "");
                        stage.show(v);
                        Map<Integer, Integer> ready = FeralGearPlugin.amounts(v);
                        LoadoutCard card = stage.panel.card;
                        Tap other = v.kit.swap == null || page == Action.MINE ? null : find(card, v.fight.adaptive ? v.kit.swap.attack.style.label : v.kit.secondary);
                        for (int set = 0; set < (other == null ? 1 : 2); set++)
                        {
                            if (set == 1) other.doClick(0);
                            for (ItemGrid grid : new ItemGrid[]{card.gear, card.bag, card.drinks})
                                for (int i = 0; i < grid.ids.length; i++)
                                    if (grid.ids[i] > 0) assertTrue(boss + " " + grid.label(grid.ids[i]),
                                        ready.getOrDefault(grid.ids[i], 0) >= Math.min(10000, grid.counts[i]));
                        }
                    }
        });
    }

    @Test public void theBagSwitchesBetweenSlotsAndNames() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = stage(s, true).show(s.act(Action.SUGGESTED, ""));
            Map<Integer, Integer> wanted = stage.panel.currentView().supplies.pack;
            assertEquals("the whole bag", 28, stage.panel.card.bag.used());
            assertEquals(4, stage.panel.card.bag.packedCount());
            stage.click("Names").fits();
            List<LoadoutCard.Line> lines = lines(stage);
            assertEquals(wanted.keySet(), lines.stream().map(l -> l.item.id).collect(Collectors.toSet()));
            boolean done = false;
            for (LoadoutCard.Line line : lines)
            {
                assertTrue("missing items come first", !done || line.item.packed >= line.item.need);
                done |= line.item.packed >= line.item.need;
                if (line.item.id != 385) continue;
                ((javax.swing.JMenuItem) line.getComponentPopupMenu().getComponent(0)).doClick(0);
            }
            assertTrue("the list has the same right-click as the slots", stage.panel.currentView().options.skipped(385));
            stage.panel.ui.send.accept(Action.SUPPLY, "385");
            stage.show(s.observe("example", stage.panel.currentView().account, true, 2));
            assertNotNull("a refresh keeps the list", first(stage.panel, LoadoutCard.Line.class));
            stage.click("Icons");
            assertNull(first(stage.panel, LoadoutCard.Line.class));
            stage.click("Names").show(s.act(Action.SELECT, "Zulrah"));
            assertNull("another boss starts with slots", first(stage.panel, LoadoutCard.Line.class));
            stage.show(s.act(Action.SELECT, "Vorkath"));
            stage.show(s.act(Action.MINE, "")).click("Names");
            for (LoadoutCard.Line line : lines(stage)) assertNull("a saved bag stays as it is", line.getComponentPopupMenu());
        });
    }

    private static List<LoadoutCard.Line> lines(Stage stage)
    {
        List<LoadoutCard.Line> all = new ArrayList<>();
        collect(stage.panel, LoadoutCard.Line.class, all);
        assertFalse(all.isEmpty());
        return all;
    }

    private static <T> void collect(Container parent, Class<T> type, List<T> all)
    {
        for (Component child : parent.getComponents())
        {
            if (!child.isVisible()) continue;
            if (type.isInstance(child)) all.add(type.cast(child));
            if (child instanceof Container) collect((Container) child, type, all);
        }
    }

    @Test public void everyPlanSaysWhatToPressWithThePictureToLookFor() throws Exception
    {
        Session rich = new Session(DATA, new Memory());
        rich.observe("a", HybridTest.kit(), true, 1);
        Session mage = new Session(DATA, new Memory());
        mage.observe("a", new Account(levels(90), Set.of(), false, true, Map.of(1381, 1, 1387, 1, 556, 5000, 554, 5000, 558, 500, 565, 500),
            Map.of(), Map.of(), 1, true), true, 1);
        Set<String> said = new java.util.TreeSet<>();
        for (Session s : new Session[]{example(), rich, mage})
            for (Fight fight : DATA.fights.values())
            {
                s.act(Action.SELECT, fight.name);
                for (Action style : new Action[]{Action.AUTO, Action.MELEE, Action.RANGED, Action.MAGIC})
                {
                    View v = s.act(style, "");
                    for (Planner.Plan plan : new Planner.Plan[]{v.plan, v.kit.swap})
                    {
                        if (plan == null) continue;
                        Stance how = Stance.of(plan);
                        assertTrue(how.title, how.title.matches(plan.cast != null ? "Cast [A-Z][a-z]+ [a-z]+" : "Use [A-Z][a-z]+(, [a-z]+)?"));
                        assertEquals(plan.equipment.get(Catalog.Slot.WEAPON).name, how.detail);
                        assertTrue(how.speed, how.speed.matches("[1-9][.][0-9]s"));
                        assertTrue(fight.name + " " + how.title, how.icon > 0 && Art.wanted().contains(how.icon));
                        said.add(how.title.split(" ")[0]);
                    }
                }
            }
        assertEquals(Set.of("Cast", "Use"), said);
    }

    @Test public void tooltipsAndTheRightClickMenuLookLikeTheGames() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = stage(s, true).show(s.act(Action.SUGGESTED, ""));
            ItemGrid gear = stage.panel.card.gear;
            for (javax.swing.JComponent part : new javax.swing.JComponent[]{gear, stage.panel.next, stage.panel.tools.tap(Tool.SAVED)})
            {
                javax.swing.JToolTip tip = part.createToolTip();
                assertTrue(tip instanceof Tip);
                tip.setTipText(part == gear ? gear.getToolTipText(new MouseEvent(gear, MouseEvent.MOUSE_MOVED, 0, 0, 90, 10, 0, false)) : part.getToolTipText());
                java.awt.Dimension d = tip.getPreferredSize();
                assertTrue(tip.getTipText() + " " + d, d.width > 20 && d.width <= 215 && d.height >= 20);
                tip.setSize(d);
                BufferedImage image = new BufferedImage(d.width, d.height, BufferedImage.TYPE_INT_RGB);
                tip.paint(image.createGraphics());
                assertEquals("cream", 0xFFFFA0, image.getRGB(2, 2) & 0xffffff);
                assertEquals("with a black line around it", 0, image.getRGB(0, 0) & 0xffffff);
            }
            int[] left = {0};
            javax.swing.JPopupMenu menu = ItemGrid.leaveOut("Shark", () -> left[0]++);
            assertEquals(2, menu.getComponentCount());
            assertEquals("Leave out Shark", ((javax.swing.JMenuItem) menu.getComponent(0)).getText());
            assertEquals("Cancel", ((javax.swing.JMenuItem) menu.getComponent(1)).getText());
            menu.setSize(menu.getPreferredSize());
            menu.doLayout();
            assertTrue(menu.getWidth() >= Type.width(Type.BOLD, "Leave out Shark"));
            BufferedImage image = new BufferedImage(menu.getWidth(), menu.getHeight(), BufferedImage.TYPE_INT_RGB);
            menu.printAll(image.createGraphics());
            assertEquals("the game's brown", 0x5D5447, image.getRGB(menu.getWidth() / 2, menu.getHeight() - 4) & 0xffffff);
            ((javax.swing.JMenuItem) menu.getComponent(1)).doClick(0);
            assertEquals("cancel does nothing", 0, left[0]);
            ((javax.swing.JMenuItem) menu.getComponent(0)).doClick(0);
            assertEquals(1, left[0]);
        });
    }

    // ---- the boss picker -----------------------------------------------------------------------------------------

    @Test public void thePickerFindsBossesByNameInitialsAndNickname() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = stage(s, false).show(s.act(Action.SUGGESTED, ""));
            stage.panel.browse();
            BossSheet sheet = (BossSheet) stage.pass(.6).panel.sheet();
            assertEquals(DATA.fights.keySet(), Set.copyOf(sheet.shown()));
            assertEquals("Vorkath", sheet.chosen());
            Map.of("bandos", "General Graardor", "GGs", "Grotesque Guardians", "k b d", "King Black Dragon", "Zammy", "K'ril Tsutsaroth",
                "dawn", "Grotesque Guardians", "thermy", "Thermonuclear smoke devil", "kree arra", "Kree'arra", "wh", "The Whisperer")
                .forEach((query, boss) ->
                {
                    sheet.query.input.setText(query);
                    assertEquals(query, boss, sheet.chosen());
                });
            sheet.query.input.setText("dks");
            assertEquals(3, sheet.shown().size());
            // Both fill one row, so only the grid itself can know that its tiles changed.
            for (String typed : new String[]{"gr", "graar", "gr"})
            {
                sheet.query.input.setText(typed);
                stage.pass(.2);
                assertEquals(typed, sheet.shown(), DATA.fights.keySet().stream().filter(b -> sheet.tile(b).isVisible())
                    .sorted(java.util.Comparator.comparing(b -> sheet.tile(b).getX() + 1000 * sheet.tile(b).getY())).collect(Collectors.toList()));
            }
            sheet.query.input.setText("this boss does not exist");
            stage.pass(.2).fits();
            assertNull(sheet.chosen());
            sheet.query.input.postActionEvent();
            assertTrue(stage.taken().isEmpty());
            stage.click("Clear");
            assertEquals(DATA.fights.size(), sheet.shown().size());
        });
    }

    @Test public void thePickerWorksWithoutAMouse() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = stage(s, true).show(s.act(Action.SUGGESTED, ""));
            stage.panel.browse();
            BossSheet sheet = (BossSheet) stage.pass(.6).panel.sheet();
            int from = sheet.shown().indexOf("Vorkath");
            for (String key : new String[]{"DOWN", "TAB", "UP", "shift TAB"}) sheet.query.input.getActionMap().get(key).actionPerformed(null);
            assertEquals("Vorkath", sheet.chosen());
            sheet.query.input.getActionMap().get("DOWN").actionPerformed(null);
            assertEquals(from + 3, sheet.shown().indexOf(sheet.chosen()));
            String boss = sheet.chosen();
            sheet.query.input.postActionEvent();
            stage.pass(.6);
            assertNull(stage.panel.sheet());
            assertEquals(boss, stage.panel.currentView().fight.name);
            assertEquals(List.of("SELECT " + boss), stage.taken());
            stage.panel.browse();
            stage.pass(.6);
            ((BossSheet) stage.panel.sheet()).query.input.postActionEvent();
            stage.pass(.6);
            assertTrue("picking the current boss only closes the sheet", stage.taken().isEmpty());
            stage.panel.browse();
            stage.pass(.6).panel.getActionMap().get("close").actionPerformed(null);
            stage.pass(.6);
            assertNull(stage.panel.sheet());
        });
    }

    @Test public void everyTileIsReadableAndSavedBossesAreMarked() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = stage(s, false).show(s.act(Action.SUGGESTED, ""));
            assertEquals(Set.of("Vorkath"), stage.panel.currentView().kept);
            stage.panel.browse();
            BossSheet sheet = (BossSheet) stage.pass(.6).fits().panel.sheet();
            for (String boss : DATA.fights.keySet())
            {
                assertEquals("whole words only", BossSheet.brief(boss), String.join(" ", sheet.lines(boss)));
                assertTrue(sheet.tile(boss).getWidth() >= 60 && sheet.lines(boss).size() <= 2);
            }
        });
    }

    // ---- the sheets ----------------------------------------------------------------------------------------------

    @Test public void combatShowsWhatEachStyleDoesAndKeepsUpWithTheSession() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = stage(s, true).show(s.act(Action.SUGGESTED, "")).open(Tool.SETTINGS);
            View v = stage.panel.currentView();
            Segments style = first(stage.panel.sheet(), Segments.class);
            assertEquals(4, style.notes().size());
            assertEquals("Auto names its pick", v.plan.attack.style.label, style.notes().get(0));
            assertEquals(String.format("%.2f DPS", v.plan.result.dps), style.notes().get(1 + v.plan.attack.style.ordinal()));
            stage.click("Ranged");
            assertEquals(List.of("RANGED"), stage.taken());
            assertTrue("the sheet stays open", stage.panel.sheet() instanceof Sheets.Settings);
            assertTrue(stage.tap("Ranged").isSelected());
            assertEquals(Catalog.Style.RANGED, stage.panel.currentView().style);
            stage.click("Ranged");
            assertTrue("a second click changes nothing", stage.taken().isEmpty());
            stage.click("Auto").click("Tanky").click("Count damage prayers");
            assertEquals(List.of("AUTO", "DEFENSIVE", "PRAYER"), stage.taken());
            assertTrue(((Row) stage.tap("Count damage prayers")).on());
            assertFalse("Vorkath needs one style", stage.text().contains("Most items to switch"));
            stage.fits().open(Tool.SETTINGS);
            assertNull("the same button closes the sheet", stage.panel.sheet());

            // Zulrah's phases decide the style, so there is nothing to compare, and melee cannot reach it.
            stage.show(s.act(Action.SELECT, "Zulrah")).open(Tool.SETTINGS);
            assertTrue(first(stage.panel.sheet(), Segments.class).notes().isEmpty());
            assertFalse(stage.tap("Melee").isEnabled());
            assertFalse("Zulrah can be a task", !stage.tap("On a Slayer task").isEnabled());
            stage.click("6").click("Pack a second style");
            assertEquals(List.of("LIMIT 6", "HYBRID"), stage.taken());
            assertFalse(stage.text().contains("Most items to switch"));
            stage.fits();
            stage.show(s.act(Action.SELECT, "Hespori"));
            assertNull("another boss closes the sheet", stage.panel.sheet());
            stage.open(Tool.SETTINGS);
            assertFalse(stage.tap("On a Slayer task").isEnabled());
        });
    }

    @Test public void theTipsCanBeClosedAndComeBackFromSettings() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = stage(s, true).show(s.act(Action.SELECT, "Zulrah"));
            stage.panel.setSize(WIDTH, 1365);
            stage.pass(.5);
            Chat chat = stage.panel.chat;
            int lair = stage.panel.lair.getHeight(), was = chat.getHeight();
            assertTrue(chat.isVisible() && was > 0);
            String first = chat.text();
            chat.cross.doClick(0);
            stage.pass(.1);
            assertFalse(chat.isVisible());
            assertEquals("closing is not reading on", first, chat.text());
            assertEquals("the picture does not move", lair, stage.panel.lair.getHeight());
            assertTrue(stage.panel.currentView().options.hush);
            assertEquals(List.of("TALK"), stage.taken());
            // Still closed for the next boss, and the same words are one click away.
            stage.show(s.act(Action.SELECT, "Cerberus")).pass(.5);
            assertFalse(chat.isVisible());
            stage.open(Tool.SETTINGS).fits();
            assertTrue(stage.tap("Tips for this boss").isVisible());
            assertFalse(((Row) stage.tap("Tips box")).on());
            stage.click("Tips box");
            stage.pass(.1);
            assertTrue(((Row) stage.tap("Tips box")).on());
            assertTrue(chat.isVisible());
            assertEquals(was, chat.getHeight());
            stage.fits();
        });
    }

    @Test public void tipsStartWithWhatHasToBeChecked() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = stage(s, false).show(s.act(Action.SELECT, "Zulrah"));
            View v = stage.panel.currentView();
            assertFalse(v.supplies.missing.isEmpty());
            // In the chatbox: one thing at a time, the checks first, and around again.
            Chat chat = stage.panel.chat;
            List<String> all = new ArrayList<>(v.supplies.missing);
            all.addAll(Sheets.Tips.know(v));
            for (int round = 0; round < 2; round++)
                for (String line : all)
                {
                    assertEquals(line, chat.text());
                    chat.doClick(0);
                }
            chat.doClick(0);
            stage.show(s.observe("example", v.account, true, 2));
            assertEquals("a refresh keeps the place", all.get(1), chat.text());
            stage.show(s.act(Action.SELECT, "Cerberus"));
            stage.show(s.act(Action.SELECT, "Zulrah"));
            assertEquals("another visit starts over", all.get(0), chat.text());
            // On a short window the same lines are one click away, all at once.
            stage.panel.setSize(WIDTH, 700);
            stage.pass(.1);
            assertEquals(0, chat.getHeight());
            stage.open(Tool.TIPS).fits();
            List<String> page = texts(stage.panel.sheet(), new ArrayList<>());
            assertTrue(page.indexOf("Check before you go") < page.indexOf(v.supplies.missing.get(0)));
            assertTrue(page.indexOf(v.supplies.missing.get(0)) < page.indexOf("Good to know"));
            assertTrue(page.contains(v.fight.hint));
            assertTrue(stage.taken().isEmpty());
        });
    }

    @Test public void everyTipIsAWholeSentenceThatFitsTheChatbox() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            for (Fight fight : DATA.fights.values())
            {
                View v = s.act(Action.SELECT, fight.name);
                List<String> all = new ArrayList<>(v.supplies.missing);
                all.addAll(Sheets.Tips.know(v));
                fight.members.forEach(e -> all.add(e.note));
                for (String line : all)
                {
                    assertTrue(line, line.matches("[A-Z0-9].*[.]") && !line.contains("·") && !line.contains("•"));
                    assertTrue(line, Type.wrap(Type.SMALL, line, WIDTH - 34).size() * Type.leading(Type.SMALL) <= Chat.LEAST - 53);
                }
            }
        });
    }

    /** The Plugin Hub does not accept advice about which prayer to use in a fight. */
    @Test public void nothingRecommendsACombatPrayer() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = new Stage(s, false, false);
            java.util.regex.Pattern banned = java.util.regex.Pattern.compile("(?i)protect from|pray (against|from|range|mag|melee)|overhead|deflect|piety|rigour|augury");
            for (Fight fight : DATA.fights.values())
            {
                stage.show(s.act(Action.SELECT, fight.name));
                for (Tool tool : Tool.values())
                {
                    if (tool == Tool.RISK && !Risk.applies(fight.name)) continue;
                    stage.open(tool);
                    java.util.regex.Matcher m = banned.matcher(stage.text());
                    assertFalse(fight.name + " " + tool + (m.find(0) ? ": " + m.group() : ""), m.find(0));
                }
                stage.panel.close();
                stage.pass(.4);
            }
        });
    }

    @Test public void replacingALoadoutTakesASecondClick() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Account a = s.act(Action.SUGGESTED, "").account;
            Stage stage = stage(s, true).show(s.observe("example", new Account(a.levels, a.quests, a.iron, a.members, a.bank,
                stock(385), a.worn, 2, true), true, 2)).open(Tool.SAVE);
            stage.click("Replace with what I have on").fits();
            assertTrue(stage.taken().isEmpty());
            stage.click("Keep the old one").click("Replace with what I have on").click("Replace it");
            assertEquals(List.of("SAVE"), stage.taken());
            assertEquals(stock(385), Profile.items(stage.panel.currentView().saved.pack));
            // Closing halfway forgets the question.
            stage.show(s.observe("example", a, true, 3));
            stage.click("Replace with what I have on").open(Tool.SAVE);
            assertNull(stage.panel.sheet());
            stage.open(Tool.SAVE);
            assertNull(find(stage.panel, "Replace it"));
        });
    }

    @Test public void switchGearIsSavedHighlightedAndDeletedInOnePlace() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = stage(s, true).show(s.act(Action.SELECT, "Zulrah")).open(Tool.SAVE);
            stage.click("Save as switch gear").fits();
            assertEquals(Set.of(861, 892, 2503, 2497), Profile.items(stage.panel.currentView().saved.swap).keySet());
            assertNotNull(find(stage.panel, "Stop highlighting"));
            stage.click("Stop highlighting").click("Highlight in my inventory").click("Delete switch gear");
            assertEquals(List.of("SWAP", "HIGHLIGHT", "HIGHLIGHT", "CLEAR"), stage.taken());
            assertNotNull(find(stage.panel, "Save as switch gear"));
            // With a saved loadout and switch gear, the bag has the same button.
            stage.show(s.act(Action.SELECT, "Vorkath"));
            stage.show(s.act(Action.MINE, "")).click("Highlight the gear I switch to in my inventory");
            assertEquals(List.of("HIGHLIGHT"), stage.taken());
        });
    }

    @Test public void olderLoadoutsStayWithinReach() throws Exception
    {
        swing(() ->
        {
            Session s = new Session(DATA, new Memory());
            s.observe("a", shut(stock(385), stock(861)), true, 1);
            s.act(Action.SELECT, "Zulrah · green");
            s.act(Action.SAVE, "");
            s.act(Action.SELECT, "Zulrah · blue");
            Stage stage = stage(s, true).show(s.act(Action.SAVE, ""));
            assertEquals(2, stage.panel.currentView().saves.size());
            Lair lair = stage.panel.lair;
            stage.open(Tool.SAVE).fits().click("Zulrah · green");
            assertEquals("Zulrah · green", stage.panel.currentView().saved.encounter);
            assertEquals("choosing is not saving", "", lair.notice());
            stage.show(s.observe("a", shut(stock(385), stock(4151)), true, 2)).click("Save as switch gear");
            assertEquals("Switch gear saved.", lair.notice());
            stage.click("Replace with what I have on").click("Replace it");
            assertEquals("Loadout saved.", lair.notice());
            stage.pass(3);
            assertEquals("it leaves by itself", "", lair.notice());
        });
    }

    @Test public void settingsCoverEffectsSoundAndFood() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = stage(s, true).show(s.act(Action.SUGGESTED, ""));
            ItemGrid bag = stage.panel.card.bag;
            int shark = java.util.Arrays.stream(bag.ids).boxed().collect(Collectors.toList()).indexOf(385);
            assertTrue(shark >= 0);
            assertTrue(bag.getToolTipText(new MouseEvent(bag, MouseEvent.MOUSE_MOVED, 0, 0, 14 + shark % 4 * ItemGrid.ACROSS + 5,
                shark / 4 * ItemGrid.SLOT + 5, 0, false)).contains("Right-click to leave out Shark"));
            stage.panel.ui.send.accept(Action.SUPPLY, "385");
            assertTrue(stage.panel.currentView().options.skipped(385));
            stage.pass(.5).open(Tool.SETTINGS).fits().click("Shark");
            assertFalse(stage.panel.currentView().options.skipped(385));
            assertTrue(stage.text().contains("Using everything you own"));
            stage.click("Click sound");
            assertTrue(stage.panel.currentView().options.quiet);
            assertFalse(((Row) stage.tap("Click sound")).on());
            stage.click("Boss effects");
            assertTrue(stage.panel.currentView().options.still);
            assertTrue(stage.panel.ui.motion.still());
            assertEquals(List.of("SUPPLY 385", "SUPPLY 385", "SOUND", "EFFECTS"), stage.taken());
            assertTrue(stage.text().contains("Feral Gear " + GearPanel.VERSION));
            stage.fits();
        });
    }

    @Test public void oneRowOfButtonsLeadsToEverything() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = stage(s, true);
            for (int height : new int[]{TALL, 700})
                for (String boss : List.of("Vorkath", "Callisto"))
                {
                    stage.panel.setSize(WIDTH, height);
                    stage.show(s.act(Action.SELECT, boss)).show(s.act(Action.SUGGESTED, ""));
                    assertEquals(List.of("Loadout", "Saved gear", "Settings"), names(stage.panel.tools));
                    for (Tool tool : Toolbar.TABS) assertFalse(stage.panel.tools.tap(tool).getToolTipText().isBlank());
                    stage.click("Settings").fits();
                    assertTrue(names(stage.panel.sheet()).containsAll(List.of("Auto", "Max DPS", "On a Slayer task", "Pack a second style", "Boss effects")));
                    assertEquals("risk is for the Wilderness", boss.equals("Callisto"), find(stage.panel.sheet(), "Wilderness risk") != null);
                    assertEquals("tips are on screen or here", height == 700, find(stage.panel.sheet(), "Tips for this boss") != null);
                    if (height == 700)
                    {
                        stage.click("Tips for this boss");
                        assertTrue(stage.panel.sheet() instanceof Sheets.Tips);
                        assertTrue(stage.panel.tools.tap(Tool.SETTINGS).isSelected());
                        stage.click("Settings");
                        assertTrue("and back", stage.panel.sheet() instanceof Sheets.Settings);
                    }
                    // The one that is open is red, and the same button leads back to the gear.
                    stage.click("Settings");
                    assertNull(stage.panel.sheet());
                    assertTrue(stage.panel.tools.tap(Tool.GEAR).isSelected());
                    stage.click("Saved gear");
                    assertEquals(Page.SAVED, stage.panel.currentView().page);
                    assertTrue(stage.panel.tools.tap(Tool.SAVED).isSelected() && !stage.panel.tools.tap(Tool.GEAR).isSelected());
                    stage.click("Loadout");
                    assertEquals(Page.GEAR, stage.panel.currentView().page);
                }
            stage.show(s.act(Action.SELECT, "Vorkath")).click("Saved gear").click("Change saved gear");
            assertTrue(stage.panel.sheet() instanceof Sheets.Save);
        });
    }

    @Test public void everyClickMakesTheGamesSoundAndDraggingDoesNot() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = stage(s, true).show(s.act(Action.SELECT, "Zulrah"));
            int[] clicks = {0};
            stage.panel.ui.click = () -> clicks[0]++;
            stage.click("Settings").click("Ranged").click("Loadout");
            assertEquals(3, clicks[0]);
            assertNull(stage.panel.sheet());
            Tap view = stage.panel.lair.view;
            press(view, MouseEvent.MOUSE_PRESSED, 60);
            press(view, MouseEvent.MOUSE_DRAGGED, 110);
            press(view, MouseEvent.MOUSE_RELEASED, 110);
            assertEquals("turning the boss is not a click", 3, clicks[0]);
            assertNull(stage.panel.sheet());
            press(view, MouseEvent.MOUSE_PRESSED, 60);
            press(view, MouseEvent.MOUSE_RELEASED, 60);
            assertEquals(4, clicks[0]);
            assertTrue(stage.panel.sheet() instanceof BossSheet);
        });
    }

    private static void press(Component c, int id, int x)
    {
        c.dispatchEvent(new MouseEvent(c, id, 0, id == MouseEvent.MOUSE_RELEASED ? 0 : java.awt.event.InputEvent.BUTTON1_DOWN_MASK,
            x, 120, 1, false, MouseEvent.BUTTON1));
    }

    @Test public void riskShowsOneFigureAndTheLimitsBehindIt() throws Exception
    {
        swing(() ->
        {
            Session s = new Session(DATA, new Memory());
            Account a = HybridTest.kit();
            s.observe("a", a, true, 1, RiskTest.prices(a));
            Stage stage = stage(s, true);
            for (Fight fight : DATA.fights.values())
            {
                stage.show(s.act(Action.SELECT, fight.name));
                if (!Risk.applies(fight.name)) continue;
                stage.open(Tool.RISK).fits();
                Sheets.Loss loss = first(stage.panel.sheet(), Sheets.Loss.class);
                assertNotNull(fight.name, loss);
                assertTrue(loss.state, loss.state.contains("keeps"));
                stage.click("On me now").fits().click("25k").click("1").click("Limit what I risk");
                assertFalse(stage.panel.currentView().options.guard);
                assertNull("limits hide when off", find(stage.panel, "25k"));
                stage.click("Limit what I risk").click("100k").click("3").click("Never bring").fits();
                assertTrue(stage.panel.sheet() instanceof Sheets.Never);
                stage.click("< Back to risk");
                assertTrue(stage.panel.sheet() instanceof Sheets.Danger);
            }
        });
    }

    @Test public void anExactItemNumberLeadsTheNeverBringList() throws Exception
    {
        swing(() ->
        {
            Account a = player(90, 385, 1385, 2385, 3385, 4385, 5385, 6385, 7385, 8385, 9385, 10385, 11385);
            Session s = new Session(DATA, new Memory());
            s.observe("demo", a, true, 1);
            for (int id : a.bank.keySet()) if (id != 385) s.act(Action.EXCLUDE, String.valueOf(id));
            Stage stage = stage(s, true).show(s.act(Action.SELECT, "Scorpia")).open(Tool.RISK).click("Never bring");
            Controls.Field field = first(stage.panel.sheet(), Controls.Field.class);
            field.input.setText("385");
            stage.pass(.2);
            List<Row> rows = new ArrayList<>();
            collect(stage.panel.sheet().scroll, Row.class, rows);
            assertEquals("< Back to risk", rows.get(0).getText());
            Row first = rows.get(1);
            assertTrue(first.getToolTipText(), first.getToolTipText().endsWith("Item 385"));
            assertFalse(first.on());
            stage.taken();
            first.doClick(0);
            assertEquals(List.of("EXCLUDE 385"), stage.taken());
            assertEquals("what was typed stays", "385", field.input.getText());
            field.input.setText("nothing like this");
            stage.pass(.2).fits();
            assertTrue(stage.text().contains("None of your items match."));
        });
    }

    // ---- motion and drawing --------------------------------------------------------------------------------------

    @Test public void theNextBossStepsInWithoutGoingDark() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = stage(s, false).show(s.act(Action.SELECT, "Zulrah"));
            Look before = stage.panel.ui.look();
            stage.panel.showView(s.act(Action.SELECT, "Cerberus"));
            Ui ui = stage.panel.ui;
            assertNotSame(before, ui.look());
            assertSame(before, ui.before());
            stage.pass(.05);
            assertTrue(ui.turn() > .1 && ui.turn() < .9);
            BufferedImage middle = stage.draw();
            assertTrue("never dark in between", bright(middle, stage.panel.lair) > 16);
            stage.pass(1);
            assertEquals(1, ui.turn(), 0);
            BufferedImage lit = stage.draw();
            assertTrue(bright(lit, stage.panel.lair) > 16);
            assertNotEquals("the stone takes on the new light", middle.getRGB(120, 1000), lit.getRGB(120, 1000));
            // Another set of the same boss changes the colours without going dark.
            Session two = new Session(DATA, new Memory());
            two.observe("a", HybridTest.kit(), true, 1);
            stage.show(two.act(Action.SELECT, "Zulrah"));
            stage.tap("Blue form").doClick(0);
            assertTrue(ui.turn() < 1);
            stage.pass(.23);
            assertTrue("Zulrah stays in view", bright(stage.draw(), stage.panel.lair) > 16);
            stage.pass(1);
            // The same boss again is not a change.
            stage.panel.showView(two.observe("a", stage.panel.currentView().account, true, 5));
            assertSame(Look.of("Zulrah · blue"), ui.look());
            assertEquals(1, ui.turn(), 0);
            stage.panel.showView(null);
            assertSame("logging out leaves the boss", Look.of("Zulrah · blue"), ui.look());
        });
    }

    @Test public void aPickShowsBeforeItsGearIsWorkedOut() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            View first = s.act(Action.SELECT, "Zulrah");
            Stage stage = stage(s, false).show(first);
            List<String> stones = first.recent;
            String next = stones.get(stones.indexOf("Zulrah") == 0 ? 1 : 0), other = stones.get(5).equals("Zulrah") ? stones.get(4) : stones.get(5);
            stage.taken();
            stage.pick(next);
            assertEquals(List.of("SELECT " + next), stage.taken());
            assertTrue("it is there at once", stage.panel.ui.look() == Look.of(next));
            // Something from before the click does not bring the old boss back.
            stage.show(s.observe("example", first.account, true, 2));
            assertTrue(stage.panel.ui.look() == Look.of(next));
            // Clicked again, nothing is sent twice. Changing your mind works while waiting.
            stage.pick(next);
            assertEquals(List.of(), stage.taken());
            stage.pick("Zulrah");
            assertEquals(List.of("SELECT Zulrah"), stage.taken());
            stage.show(s.act(Action.SELECT, next));
            assertTrue("the last pick wins", stage.panel.ui.look() == Look.of("Zulrah"));
            stage.show(s.act(Action.SELECT, "Zulrah"));
            assertEquals("Zulrah", stage.panel.currentView().fight.name);
            // An answer that never comes does not leave the panel stuck.
            stage.pick(other);
            stage.pass(2.1);
            stage.show(s.observe("example", first.account, true, 3));
            assertTrue(stage.panel.ui.look() != Look.of(other));
        });
    }

    /** How light the picture of the lair is, below its title. */
    private static double bright(BufferedImage image, Lair lair)
    {
        long sum = 0;
        int n = 0;
        for (int y = Lair.TOP + 40; y < lair.getHeight() - 40; y += 3)
            for (int x = 20; x < WIDTH - 20; x += 3, n++)
            {
                int c = image.getRGB(x, y);
                sum += (c >> 16 & 255) + (c >> 8 & 255) + (c & 255);
            }
        return sum / 3.0 / n;
    }

    @Test public void aNewBossTakesAFewHitsWithTheRealNumbers() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = stage(s, true);
            for (int i = 0; i < 40; i++)
            {
                stage.show(s.act(Action.SELECT, i % 2 == 0 ? "Vorkath" : "Scurrius"));
                View v = stage.panel.currentView();
                int[] hits = stage.panel.lair.hits();
                int most = (int) stage.panel.card.plan().result.max;
                assertTrue(hits.length >= 3 && hits.length <= 6);
                for (int hit : hits) assertTrue(hit >= 0 && hit <= most);
                assertEquals("the last one is the best", most, hits[hits.length - 1]);
            }
            int[] before = stage.panel.lair.hits();
            stage.show(s.observe("example", stage.panel.currentView().account, true, 9));
            assertSame("a bank refresh does not start over", before, stage.panel.lair.hits());
            stage.show(s.act(Action.EFFECTS, "")).show(s.act(Action.SELECT, "Vorkath"));
            assertEquals("quiet when effects are off", 0, stage.panel.lair.hits().length);
        });
    }

    @Test public void effectsOffMeansNothingMoves() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            s.act(Action.EFFECTS, "");
            Stage stage = stage(s, true);
            stage.panel.showView(s.act(Action.SELECT, "Cerberus"));
            Motion motion = stage.panel.ui.motion;
            assertTrue(motion.still());
            assertEquals("the colours are already there", 1, stage.panel.ui.turn(), 0);
            assertFalse("no timer is left running", motion.running());
            BufferedImage one = stage.draw();
            stage.pass(2);
            assertArrayEquals(pixels(one), pixels(stage.draw()));
            stage.panel.use(Tool.SETTINGS);
            layout(stage.panel);
            Sheet sheet = stage.panel.sheet();
            assertTrue("sheets open at once", sheet.getY() + sheet.getHeight() <= TALL);
            stage.panel.close();
            assertNull(stage.panel.sheet());
            stage.panel.showView(s.act(Action.EFFECTS, ""));
            assertFalse(motion.still());
            BufferedImage moving = stage.pass(1).draw();
            assertFalse(java.util.Arrays.equals(pixels(moving), pixels(stage.pass(1).draw())));
        });
    }

    private static int[] pixels(BufferedImage image)
    {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    @Test public void theSceneryRestsWhenNobodyLooks() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = stage(s, false).show(s.act(Action.SUGGESTED, ""));
            Motion motion = stage.panel.ui.motion;
            assertTrue(motion.running());
            motion.staged = false;
            // Not on screen: the timer has nothing left to do and stops.
            stage.pass(.1);
            assertFalse(motion.running());
            motion.staged = true;
            motion.wake();
            double before = motion.seconds();
            stage.pass(1);
            assertEquals(before + 1, motion.seconds(), .05);
            stage.panel.dispose();
            assertFalse(motion.running());
        });
    }

    @Test public void aClosedSheetLeavesNothingBehind() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = stage(s, true).show(s.act(Action.EFFECTS, ""));
            int parts = stage.panel.getComponentCount();
            BufferedImage clean = stage.draw();
            for (Tool tool : new Tool[]{Tool.TIPS, Tool.SAVE, Tool.SETTINGS})
            {
                stage.panel.use(tool);
                stage.pass(.6);
                assertEquals(parts + 1, stage.panel.getComponentCount());
                stage.panel.close();
                stage.pass(.5);
                assertEquals(parts, stage.panel.getComponentCount());
                assertArrayEquals(tool.name(), pixels(clean), pixels(stage.draw()));
            }
            // Logging out with a sheet open closes it too.
            stage.open(Tool.SETTINGS);
            stage.show(null);
            assertNull(stage.panel.sheet());
            stage.open(Tool.SETTINGS);
            assertNull("nothing opens while logged out", stage.panel.sheet());
        });
    }

    @Test public void theWheelScrollsFromAnywhereAndTheBossStaysInView() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = stage(s, false);
            stage.panel.setSize(WIDTH, 560);
            stage.show(s.act(Action.SELECT, "Zulrah")).fits();
            Scroller page = stage.panel.page;
            assertTrue(page.limit() + "", page.limit() >= 100);
            for (Component over : new Component[]{stage.panel, page})
            {
                over.dispatchEvent(new MouseWheelEvent(over, MouseEvent.MOUSE_WHEEL, 0, 0, 20, 300, 0, false,
                    MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, 3));
                stage.pass(.5);
            }
            assertEquals(Math.min(270, page.limit()), page.offset());
            page.jump(100000);
            assertEquals(page.limit(), page.offset());
            assertEquals("the boss and the buttons do not move", 0, stage.panel.lair.getY());
            assertEquals(stage.panel.lair.getHeight(), stage.panel.tools.getY());
            stage.fits();
            // The game's own scrollbar: its arrows, and its handle.
            int x = WIDTH - 12;
            mouse(page, MouseEvent.MOUSE_PRESSED, x, 4);
            stage.pass(.5);
            assertEquals(page.limit() - 45, page.offset());
            mouse(page, MouseEvent.MOUSE_PRESSED, x, page.getHeight() - 4);
            stage.pass(.5);
            assertEquals(page.limit(), page.offset());
            mouse(page, MouseEvent.MOUSE_PRESSED, x, page.getHeight() - 20);
            mouse(page, MouseEvent.MOUSE_DRAGGED, x, -200);
            assertEquals(0, page.offset());
            mouse(page, MouseEvent.MOUSE_RELEASED, x, -200);
            page.jump(100);
            stage.show(s.act(Action.SELECT, "Cerberus"));
            assertEquals("a new boss starts at the top", 0, page.offset());
            // What the keyboard reaches is always brought into view.
            for (Component part : new Component[]{stage.panel.card.drinks, stage.tap("Names"), stage.panel.card.bag})
            {
                int h = Math.min(60, part.getHeight());
                ((javax.swing.JComponent) part).scrollRectToVisible(new java.awt.Rectangle(0, part.getHeight() - h, 20, h));
                stage.pass(.5);
                int top = SwingUtilities.convertPoint(part, 0, part.getHeight() - h, stage.panel).y;
                assertTrue(part.getClass().getSimpleName() + " at " + top, top >= page.getY() && top + h <= page.getY() + page.getHeight());
            }
            // The wheel also works over an open page.
            stage.panel.browse();
            stage.pass(.3);
            stage.panel.dispatchEvent(new MouseWheelEvent(stage.panel, MouseEvent.MOUSE_WHEEL, 0, 0, 20, 20, 0, false,
                MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, 2));
            stage.pass(.5);
            assertEquals(90, stage.panel.sheet().scroll.offset());
        });
    }

    @Test public void drawsAtEveryDisplayScale() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = new Stage(s, false, true).show(s.act(Action.SELECT, "Zulrah"));
            BufferedImage plain = stage.draw();
            for (double scale : new double[]{1.25, 1.5, 1.75, 2, 3})
            {
                BufferedImage image = stage.draw(scale);
                // The same colours land in the same places.
                for (int y = 0; y + 22 <= TALL; y += 22)
                    for (int x = 0; x + 22 <= WIDTH; x += 22)
                    {
                        double[] small = average(plain, x, y, 22, 22);
                        double[] big = average(image, (int) (x * scale), (int) (y * scale), (int) (22 * scale), (int) (22 * scale));
                        for (int i = 0; i < 3; i++) assertEquals(scale + " at " + x + "," + y, small[i], big[i], 16);
                    }
            }
        });
    }

    private static double[] average(BufferedImage image, int x, int y, int w, int h)
    {
        double[] sum = new double[3];
        for (int c : image.getRGB(x, y, w, h, null, 0, w))
            for (int i = 0; i < 3; i++) sum[i] += (c >> 8 * i & 255) / (double) (w * h);
        return sum;
    }

    @Test public void aShapeThatCannotBeDrawnLeavesThePaintedPortrait() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            View still = s.act(Action.EFFECTS, "");
            int[] painted = pixels(stage(s, false).show(still).draw());
            Stage stage = stage(s, false);
            List<Look> asked = new ArrayList<>();
            stage.panel.ui.sculptor = asked::add;
            stage.show(still);
            Look look = stage.panel.ui.look();
            // Its only face belongs to a group the game does not have.
            stage.panel.shape(look, new Figure(new int[]{0}, new int[]{2}, new int[]{1}, new int[]{64}, new int[]{64}, new int[]{-1}, new byte[]{40},
                new Figure.Pose(new short[]{-50, -200, 0, 50, -200, 0, 50, 0, 0}, null, 1)));
            assertNotNull(stage.panel.ui.figure(look));
            assertArrayEquals(painted, pixels(stage.draw()));
            assertNull(stage.panel.ui.figure(look));
            assertArrayEquals(painted, pixels(stage.pass(2).draw()));
            assertEquals("asked for once", 1, java.util.Collections.frequency(asked, look));
        });
    }

    @Test public void draggingTheWindowEdgeLeavesNoPicturesBehind() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = stage(s, true).show(s.act(Action.EFFECTS, ""));
            stage.draw();
            int pieces = kept(Art.class, "made", stage.panel.ui.art);
            for (int h = 520; h < 1500; h += 7)
            {
                stage.panel.setSize(WIDTH, h);
                BufferedImage dragged = stage.draw();
                if (h % 5 > 0) continue;
                // What was kept is made again for this height, not stretched to it.
                Stage fresh = stage(s, false);
                fresh.panel.setSize(WIDTH, h);
                assertArrayEquals("at " + h, pixels(fresh.show(stage.panel.currentView()).draw()), pixels(dragged));
            }
            assertTrue("at most a scrollbar more", kept(Art.class, "made", stage.panel.ui.art) <= pieces + 12);
            assertTrue(kept(Look.class, "SCENES", null) <= 20);
        });
    }

    private static int kept(Class<?> owner, String name, Object from) throws Exception
    {
        java.lang.reflect.Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return ((Map<?, ?>) field.get(from)).size();
    }

    @Test public void nothingIsSentWithoutAClick() throws Exception
    {
        swing(() ->
        {
            Session s = example();
            Stage stage = stage(s, false);
            for (String name : DATA.fights.keySet()) stage.show(s.act(Action.SELECT, name));
            for (Action mode : new Action[]{Action.MINE, Action.SUGGESTED, Action.TASK, Action.PRAYER}) stage.show(s.act(mode, ""));
            for (Tool tool : new Tool[]{Tool.SETTINGS, Tool.TIPS, Tool.RISK, Tool.SAVE}) stage.open(tool);
            assertTrue(stage.taken().isEmpty());
        });
    }

    /** Writes one real screen for a quick look: page or boss name, then an output file. */
    public static void main(String[] args) throws Exception
    {
        BufferedImage[] image = new BufferedImage[1];
        swing(() ->
        {
            Session s = example();
            image[0] = stage(s, false).show(s.act(Action.SELECT, args.length > 0 ? args[0] : "Vorkath")).draw();
        });
        if (args.length > 1) ImageIO.write(image[0], "png", new java.io.File(args[1]));
        else ImageIO.write(image[0], "png", System.out);
    }
}
