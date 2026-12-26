package com.feralenterprises.feralgear;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.image.BufferedImage;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.IntFunction;
import javax.swing.AbstractAction;
import javax.swing.KeyStroke;
import net.runelite.client.ui.PluginPanel;
import com.feralenterprises.feralgear.Controls.Capsule;
import com.feralenterprises.feralgear.Controls.Column;
import com.feralenterprises.feralgear.Controls.Words;
import com.feralenterprises.feralgear.Controls.Words.Tone;
import com.feralenterprises.feralgear.Session.Action;
import com.feralenterprises.feralgear.Session.Page;
import com.feralenterprises.feralgear.Session.View;
import com.feralenterprises.feralgear.Toolbar.Tool;

/**
 * The game's own screen folded into one column: the boss in its lair, one row of buttons, the side panel with
 * gear and bag, and the chatbox. The parts are built once and updated in place, so a bank
 * refresh never moves what the player is pointing at.
 */
final class GearPanel extends PluginPanel
{
    static final String VERSION = "0.10.0";
    /** The gear, the bag and the drinks with both sets, and the list of names. What is left over goes to the lair. */
    static final int NEED = 748, NAMES = 178;
    /** Below this height every row counts. */
    static final int SHORT = 860;
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("MMM d, HH:mm");

    private static final String LOGIN = "Log in on a regular world.";
    private static final List<String> START = List.of("Log in on a regular world, then open your bank once, so your gear can be seen.",
        "Click the picture at the top to pick a boss. You get the best gear you own and a packed bag.", "Nothing here moves items or clicks for you.");

    final Ui ui;
    private View view;
    final Lair lair;
    final Toolbar tools;
    final Chat chat;
    /** The player closed the chatbox. */
    private boolean hushed;
    final Column notices = new Column(2), guide = new Column(0);
    final NextCard next;
    /** What is not settled yet, right under the next step. */
    final Checks checks;
    /** Holds both. It does not scroll, so what is wrong stays in sight. */
    private final Column head;
    /** The way to the drinks while they are out of sight. */
    final Cue cue;
    LoadoutCard card;
    private final Column inner;
    /** Stands in for the gear until there is some to show. */
    private final ItemGrid.Empty empty;
    final Scroller page;
    private Sheet sheet;
    /** The page that is open over the gear, or null. */
    private Tool open;
    /** Who had the keyboard before the boss list opened, usually the game. */
    private Component typist;
    /** Set by the plugin. Without it everything is prepared when first shown. */
    boolean ahead;
    private String warmed = "";
    /** The boss that was clicked, until its gear is there, and how long to wait for that. */
    private String picked;
    private long patience;
    private javax.swing.SwingWorker<Void, Void> warming;

    GearPanel(Catalog catalog, BiConsumer<Action, String> send, IntFunction<BufferedImage> icons, IntFunction<String> names)
    {
        super(false);
        ui = new Ui(catalog, send, icons, names);
        setLayout(null);
        setBackground(Color.BLACK);
        lair = new Lair(ui, this::browse);
        tools = new Toolbar(ui, this::use);
        chat = new Chat(ui, this::hush);
        next = new NextCard(ui, this::follow);
        next.ready = lair::cheer;
        checks = new Checks(ui, () -> { if (open != Tool.TIPS) use(Tool.TIPS); });
        head = new Column(0).with(edged(next), edged(checks));
        inner = new Column(Ui.GAP).pad(7, 0, 6, 0);
        empty = new ItemGrid.Empty(ui);
        inner.with(notices, guide, empty);
        page = new Scroller(ui, inner);
        cue = new Cue(ui, () -> page.reveal(card.drinks));
        page.moved = this::cue;
        for (Component c : new Component[]{lair, tools, cue, head, page, chat}) add(c);
        // The wheel works over the whole panel, not only over the part that moves.
        addMouseWheelListener(e -> (sheet == null ? page : sheet.scroll).wheel(e));
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke("ESCAPE"), "close");
        getActionMap().put("close", new AbstractAction()
        {
            @Override public void actionPerformed(ActionEvent e) { close(); }
        });
        addHierarchyListener(e ->
        {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) == 0) return;
            ui.motion.wake();
            if (view != null) warm(view);
        });
        showView(null);
    }

    /** Buttons and bars keep two pixels from the pillars. */
    private static Column edged(Component part)
    {
        return new Column(0).pad(0, 2, 0, 2).with(part);
    }

    @Override public Dimension getPreferredSize()
    {
        return new Dimension(PANEL_WIDTH + SCROLLBAR_WIDTH, 300);
    }

    @Override public Dimension getMinimumSize()
    {
        return new Dimension(PANEL_WIDTH + SCROLLBAR_WIDTH, 200);
    }

    View currentView()
    {
        return view;
    }

    Sheet sheet()
    {
        return sheet;
    }

    /** The game's own pieces have arrived. */
    void art(Map<Integer, BufferedImage> found)
    {
        ui.art.put(found);
        repaint();
    }

    /** The shape of a boss, or null when the game has none. */
    void shape(Look look, Figure figure)
    {
        ui.figure(look, figure);
        if (look == ui.look()) lair.arrive();
    }

    void waiting(String message)
    {
        show(null, message);
    }

    void showView(View next)
    {
        show(next, LOGIN);
    }

    void dispose()
    {
        ui.motion.dispose();
        if (warming != null) warming.cancel(false);
        Look.forget();
        ui.forget();
    }

    private void show(View fresh, String message)
    {
        // A view from just before the click would bring the old boss back for a moment.
        if (fresh != null && picked != null && !picked.equals(fresh.fight.name) && ui.motion.clock.getAsLong() < patience) return;
        picked = null;
        View old = view;
        view = fresh;
        if (fresh == null)
        {
            shut();
            // The last boss stays, so logging in changes nothing but the gear.
            lair.show("Feral Gear", ui.look(), 0);
            // Asked for now, so it is there when the player looks.
            ui.figure(ui.look());
            lair.fight(null);
            for (Component c : new Component[]{tools, guide}) c.setVisible(false);
            if (card != null) card.setVisible(false);
            empty.setVisible(true);
            next.getParent().setVisible(true);
            next.update(NextStep.login(), true, "");
            checks.getParent().setVisible(false);
            notices.removeAll();
            if (!message.equals(LOGIN)) warn(message, Tone.SOFT);
            notices.setVisible(notices.getComponentCount() > 0);
            chat.show("", List.of(), START);
            hushed = false;
            // Nobody is logged in, so there is nobody to remember it for.
            chat.cross.setVisible(false);
            settle(true);
            return;
        }
        boolean changed = old == null || old.fight != fresh.fight, turned = changed || old.page != fresh.page;
        ui.motion.still(fresh.options.still);
        Account a = fresh.account;
        // Without a saved loadout the page shows what is on now, ready to be saved.
        boolean mine = fresh.page == Page.SAVED, unsaved = mine && !fresh.saved.occupied(), bare = unsaved && !fresh.live;
        boolean blank = !mine && !a.known && a.stock.isEmpty();
        lair.show(fresh.fight.name, Look.of(fresh.fight.name), a.levels[Account.COMBAT]);
        if (old == null) ui.again();
        empty.setVisible(blank);
        chat.cross.setVisible(true);
        hushed = fresh.options.hush;
        if (blank) chat.show("", List.of(), START.subList(1, 3));
        else chat.show(fresh.fight.name, Check.open(fresh.supplies.checks, mine).stream().map(c -> c.text)
            .collect(java.util.stream.Collectors.toList()), Sheets.Tips.know(fresh));
        notice(fresh, blank);
        guide.removeAll();
        if (unsaved) invite(fresh);
        else if (mine) guide.add(new Column(0).pad(0, 2, 0, 2).with(new Capsule(ui, "Change saved gear", Capsule.Kind.PLAIN, () -> use(Tool.SAVE))));
        guide.setVisible(mine);

        if (card == null)
        {
            card = new LoadoutCard(ui, fresh);
            card.setChanged = this::turn;
            inner.add(card);
        }
        card.setVisible(!blank && !bare);
        next.getParent().setVisible(true);
        tools.setVisible(!blank);
        boolean waited = card.plan() == null;
        if (card.isVisible()) card.update(fresh, turned);
        if (next.getParent().isVisible()) next.update(step(fresh), turned, seen(a));
        // Known as soon as the plan is, so it can be fixed while the bank is open.
        checks.show(!mine && (!a.known || fresh.pricing) ? null : Check.open(fresh.supplies.checks, mine));
        checks.getParent().setVisible(!blank);
        wear(Look.of(fresh.fight, card.isVisible() ? card.target() : fresh.boss.name));
        if (turned || waited && card.plan() != null) lair.fight(card.isVisible() ? card.plan() : null);
        if (sheet != null)
        {
            if (changed) close();
            else sheet.update(fresh);
        }
        mark();
        // Another saved record is not a new save.
        if (old != null && !changed && fresh.saved.encounter.equals(old.saved.encounter))
        {
            if (fresh.saved.occupied() && !fresh.saved.sameKit(old.saved)) lair.say("Loadout saved.");
            else if (!fresh.saved.sameSwap(old.saved)) lair.say(fresh.saved.swap.length > 0 ? "Switch gear saved." : "Switch gear deleted.");
        }
        settle(changed);
        warm(fresh);
        // The last few bosses are fetched ahead, so a click shows them at once.
        for (String boss : fresh.recent) ui.figure(Look.of(boss));
    }

    /** Red marks what is open. */
    private void mark()
    {
        tools.open(sheet instanceof BossSheet ? null : open != null ? open : view != null && view.page == Page.SAVED ? Tool.SAVED : Tool.GEAR);
    }

    /** Prepare the pictures of the last few bosses, on Swing's own background thread. */
    private void warm(View v)
    {
        int w = lair.getWidth() - 2 * Lair.EDGE, h = lair.getHeight() - Lair.TOP - Lair.EDGE;
        if (!ahead || !isShowing() || w <= 0 || h <= 0) return;
        double zoom = getGraphicsConfiguration().getDefaultTransform().getScaleX();
        String want = v.recent + " " + w + "x" + h + "@" + zoom;
        if (want.equals(warmed)) return;
        warmed = want;
        if (warming != null) warming.cancel(false);
        List<String> first = v.recent;
        warming = new javax.swing.SwingWorker<>()
        {
            @Override protected Void doInBackground()
            {
                for (String boss : first) if (!isCancelled()) Look.of(boss).warm(zoom, w, h);
                return null;
            }
        };
        warming.execute();
    }

    private void settle(boolean top)
    {
        if (top) page.jump(0);
        inner.revalidate();
        page.revalidate();
        revalidate();
        repaint();
    }

    private NextStep step(View v)
    {
        boolean mine = v.page == Page.SAVED;
        if (mine && !v.saved.occupied()) return NextStep.unsaved(v.live);
        if (!mine && !v.account.known) return NextStep.scan(v.account);
        if (!mine && v.pricing) return NextStep.prices();
        if (!mine && v.plan == null) return NextStep.stuck();
        Map<Integer, Integer> gear, pack;
        if (mine)
        {
            gear = Profile.items(v.saved.gear);
            pack = Profile.items(v.saved.pack);
        }
        else
        {
            gear = new java.util.LinkedHashMap<>();
            v.plan.equipment.values().forEach(item -> gear.put(item.id, v.kit.amount(item)));
            pack = v.supplies.pack;
        }
        boolean over = !mine && Hybrid.slots(ui.catalog, pack) > 28;
        // What the suggestion lacks says nothing about the player's own loadout. Quests, levels and tasks hold for both.
        return NextStep.of(v.account, gear, pack, mine ? "" : v.supplies.filling(), over, Check.open(v.supplies.checks, mine),
            !v.tags ? null : v.loadout != null ? BankViews.SAVED : BankViews.BEST);
    }

    /** How old the plan's idea of the bank is, or nothing while the bank is open. */
    private static String seen(Account a)
    {
        return !a.known || a.open ? "" : "Bank last seen " + WHEN.withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(a.recorded));
    }

    private void notice(View v, boolean blank)
    {
        notices.removeAll();
        Account a = v.account;
        if (!v.notice.isEmpty()) warn(v.notice, Tone.WARN);
        if (!blank && a.known && !a.checkingBank && a.bank.isEmpty()) warn("Your bank is empty. Using what you carry.", Tone.SOFT);
        if (!blank && !v.tags) warn("Turn on Bank Tags to see this gear in your bank.", Tone.SOFT);
        if (!blank && a.known && v.plan == null && v.page == Page.GEAR && !v.pricing)
            warn(v.wild ? "Nothing fits your Wilderness limits. Raise them in Settings, or check your ammo and levels." :
                "Nothing you own works here. Check ammo, runes, levels and quests, or set the style to Auto in Settings.", Tone.WARN);
        notices.setVisible(notices.getComponentCount() > 0);
    }

    private void warn(String text, Tone tone)
    {
        notices.add(new Words(ui, text, Type.SMALL, tone).pad(1, 6, 1).centred());
    }

    private void invite(View v)
    {
        Sheets.Journal paper = new Sheets.Journal(ui);
        paper.add(new Sheets.Entry(v.live ? "Save what you have on, or change it first." :
            "Put on the gear you like and pack your bag. It shows here, ready to save.", Sheets.Entry.STEP));
        guide.add(new Column(0).pad(0, 2, 2, 2).with(paper));
        String partial = Sheets.Save.partial(v.account);
        if (partial != null) guide.add(new Words(ui, partial, Type.SMALL, Tone.WARN).pad(2, 6, 4).centred());
        if (v.live) guide.add(new Column(0).pad(0, 2, 2, 2).with(new Capsule(ui, "Save this loadout", Capsule.Kind.MAIN, () -> ui.send(Action.SAVE))));
    }

    /** The other set of a fight: its own light where the boss changes colour, and its own hits. */
    private void turn()
    {
        wear(Look.of(view.fight, card.target()));
        lair.fight(card.plan());
        settle(false);
    }

    private void wear(Look next)
    {
        if (next == ui.look()) return;
        lair.enter();
        ui.wear(next, this::repaint);
    }

    /** The bar points at what it talks about. */
    private void follow(NextStep.Kind kind)
    {
        if (kind == NextStep.Kind.CHECK) use(Tool.TIPS);
        else if (kind != NextStep.Kind.READY && card != null && card.isVisible())
        {
            // Bring what blinks into sight first.
            if (kind == NextStep.Kind.PACK || kind == NextStep.Kind.FULL) page.reveal(card.bagHead);
            else page.glide(0);
            card.call();
        }
    }

    private void pick(String boss)
    {
        close();
        if (view == null) return;
        String now = picked != null ? picked : view.fight.name;
        if (boss.equals(now)) return;
        // The click shows at once. The gear follows as soon as it is worked out.
        picked = boss;
        patience = ui.motion.clock.getAsLong() + 2_000_000_000L;
        lair.show(boss, Look.of(boss), view.account.levels[Account.COMBAT]);
        lair.fight(null);
        wear(Look.of(boss));
        mark();
        ui.send.accept(Action.SELECT, boss);
    }

    void browse()
    {
        if (view == null) return;
        if (sheet instanceof BossSheet) close();
        else present(new BossSheet(ui, view.fight.name, view.recent, view.kept, this::pick), null);
    }

    void use(Tool pick)
    {
        if (view == null) return;
        if (pick == Tool.GEAR || pick == Tool.SAVED)
        {
            close();
            boolean mine = pick == Tool.SAVED;
            if (mine == (view.page == Page.SAVED)) return;
            // Red at once. The page follows.
            tools.open(pick);
            ui.send(mine ? Action.MINE : Action.SUGGESTED);
        }
        // Clicking the button that is open goes back to the gear, as with the game's own tabs.
        else if (open == pick) close();
        else present(make(pick), pick);
    }

    private Sheet make(Tool pick)
    {
        switch (pick)
        {
            case TIPS: return new Sheets.Tips(ui, view);
            case SAVE: return new Sheets.Save(ui, view);
            case RISK: return new Sheets.Danger(ui, view, () -> present(new Sheets.Never(ui, view, () -> present(make(Tool.RISK), Tool.RISK)), Tool.RISK));
            default:
                Sheets.Settings all = new Sheets.Settings(ui, view, VERSION, () -> use(Tool.RISK), () -> use(Tool.TIPS));
                all.tips(!chat.isVisible());
                return all;
        }
    }

    private void present(Sheet fresh, Tool from)
    {
        if (sheet != null) remove(sheet);
        else typist = typing();
        sheet = fresh;
        page.setVisible(false);
        head.setVisible(false);
        cue.setVisible(false);
        add(sheet);
        open = from;
        mark();
        revalidate();
        validate();
        sheet.opened();
        repaint();
    }

    void close()
    {
        if (sheet == null) return;
        Sheet leaving = sheet;
        Component owner = typing();
        boolean ours = owner != null && javax.swing.SwingUtilities.isDescendingFrom(owner, leaving);
        shut();
        // Give the keyboard back to whoever had it. If the player already moved on, leave it alone.
        Window window = javax.swing.SwingUtilities.getWindowAncestor(this);
        Component previous = typist;
        typist = null;
        if (ours && window != null && window.isFocused() &&
            (previous == null || !previous.isShowing() ||
                javax.swing.SwingUtilities.getWindowAncestor(previous) != window || !previous.requestFocusInWindow()))
            requestFocusInWindow();
    }

    private Component typing()
    {
        // Only inspect the window containing this panel, never global keyboard state.
        Window window = javax.swing.SwingUtilities.getWindowAncestor(this);
        return window == null || !window.isFocused() ? null : window.getFocusOwner();
    }

    private void shut()
    {
        if (sheet != null) remove(sheet);
        sheet = null;
        page.setVisible(true);
        head.setVisible(true);
        open = null;
        mark();
        revalidate();
        repaint();
    }

    /** Gone at once, and still gone next time. */
    private void hush()
    {
        if (view == null || hushed) return;
        hushed = true;
        revalidate();
        repaint();
        ui.send(Action.TALK);
    }

    @Override public void doLayout()
    {
        int w = getWidth(), h = getHeight(), scene = Lair.BEST, talk = 0;
        boolean geared = card != null && card.isVisible();
        int steps = head.heightFor(Art.INSIDE);
        if (card != null) card.brief(h < SHORT);
        int content = steps + inner.heightFor(Art.INSIDE) - (geared ? card.extra(false) : 0), longer = geared ? card.longer() : 0;
        // The lair makes room for a message above the gear. Nothing the player clicks moves it, so a longer list scrolls.
        int need = NEED + (notices.isVisible() ? notices.heightFor(Art.INSIDE) + Ui.GAP : 0);
        boolean bare = empty.isVisible();
        // Without gear the lair takes whatever is left.
        int spare = h - (bare ? content : Toolbar.HEIGHT + need) - scene;
        boolean names = false;
        if (spare < 0) scene = Math.max(Lair.LEAST, scene + spare);
        else
        {
            // A taller window first gets the chatbox, then every piece by name, then a larger lair.
            if (spare >= Chat.LEAST) spare -= talk = Chat.LEAST;
            names = !bare && spare >= NAMES;
            if (names) spare -= NAMES;
            int more = bare ? Math.max(0, spare - (talk > 0 ? Chat.MOST - Chat.LEAST : 0)) : Math.min(spare, Lair.MOST - scene);
            scene += more;
            if (talk > 0) talk += Math.min(spare - more, Chat.MOST - Chat.LEAST);
        }
        // Closed, it leaves its room to the page. The picture stays as it was.
        if (hushed) talk = 0;
        lair.setBounds(0, 0, w, scene);
        tools.setBounds(0, scene, w, Toolbar.HEIGHT);
        int top = scene + (tools.isVisible() ? Toolbar.HEIGHT : 0), foot = h - talk;
        chat.setVisible(talk > 0);
        chat.setBounds(0, h - talk, w, talk);
        head.setBounds(Art.COLUMN, top + 5, Art.INSIDE, steps);
        page.setBounds(0, top + 5 + steps, w, Math.max(0, foot - top - 5 - steps));
        // The names are extra, so by themselves they never make the page scroll.
        if (card != null) card.tall(names && content - steps - longer + card.extra(true) <= page.getHeight());
        page.invalidate();
        cue.setBounds(Art.COLUMN + 2, foot - Cue.HEIGHT, Art.INSIDE - 4, Cue.HEIGHT);
        if (sheet instanceof Sheets.Settings) ((Sheets.Settings) sheet).tips(talk == 0);
        if (sheet != null) sheet.setBounds(0, top, w, Math.max(0, foot - top));
    }

    /** Says that there are drinks further down, only while there are and they cannot be seen. */
    private void cue()
    {
        boolean below = sheet == null && page.isVisible() && card != null && card.isVisible() && card.drinks.isVisible() &&
            // Counted from the end, because this can be asked before the parts have their places.
            inner.getHeight() - 6 - card.extra(false) - page.offset() > page.getHeight() + 2;
        if (below) cue.show((int) java.util.Arrays.stream(card.drinks.ids).filter(id -> id > 0).count());
        cue.setVisible(below);
    }

    @Override protected void paintComponent(Graphics graphics)
    {
        Graphics2D g = Ui.brush(graphics);
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, getWidth(), getHeight());
        int top = head.getY() - 5, tall = page.getY() + page.getHeight() - top;
        g.translate(0, top);
        ui.lit(g, look -> ui.art.hall(g, getWidth(), tall, look));
        g.dispose();
    }
}
