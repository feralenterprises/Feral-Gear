package com.feralenterprises.feralgear;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.IntConsumer;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import com.feralenterprises.feralgear.Controls.Column;
import com.feralenterprises.feralgear.Controls.Segments;
import com.feralenterprises.feralgear.Session.Action;
import com.feralenterprises.feralgear.Session.Page;

/** The worn gear screen, its numbers and the bag, one under the other as the player knows them. */
final class LoadoutCard extends Part implements Stack.Tall
{
    static final int SETS = 27, STATS = 61, INFO = 34, HEAD = 22;
    private final Ui ui;
    final ItemGrid gear, bag, drinks;
    private final Stats stats;
    private final Info info;
    private final Words drinkHead;
    private Segments sets;
    /** The two styles the buttons were made for. */
    private String styles = "";
    private final Small mark;
    final BagHead bagHead;
    private final Column list;
    private final Names names;
    private Session.View view;
    /** 0 shows the gear you leave with, 1 the set for the second attack style. */
    private int set;
    private boolean listed;
    private boolean mine;
    /** Room for every piece by name under the bag. */
    private boolean tall;
    private Planner.Plan plan;
    Runnable setChanged = () -> {};

    LoadoutCard(Ui ui, Session.View first)
    {
        this.ui = ui;
        gear = new ItemGrid(ui, first);
        bag = new ItemGrid(ui, first);
        drinks = new ItemGrid(ui, first);
        stats = new Stats(ui);
        info = new Info(ui);
        drinkHead = new Words("Pre-Pot: drink before you go");
        mark = new Small(ui, "Highlight", () -> ui.send(marks()));
        bagHead = new BagHead(ui, i ->
        {
            listed = i == 1;
            fill(false);
        });
        list = new Column(0);
        names = new Names();
        for (ItemGrid grid : new ItemGrid[]{gear, bag, drinks}) grid.hovered = this::inspect;
        stats.hovered = this::inspect;
        for (JComponent c : new JComponent[]{mark, gear, stats, info, bagHead, bag, list, drinkHead, drinks, names}) add(c);
    }

    int set()
    {
        return set;
    }

    /** The gear being shown, for the lair to try out. */
    Planner.Plan plan()
    {
        return plan;
    }

    /** What the panel should be lit for: Zulrah's blue form has its own light. */
    String target()
    {
        Hybrid kit = view.kit;
        return set == 1 && kit.other != null ? kit.other.name : view.boss.name;
    }

    void tall(boolean room)
    {
        if (tall == room) return;
        tall = room;
        names.setVisible(tall && gear.used() > 0);
        revalidate();
    }

    /** How tall the names are now, and how tall they would be with room for them. */
    int extra(boolean room)
    {
        return room ? gear.used() > 0 ? names.heightFor(getWidth()) : 0 : names.isVisible() ? names.heightFor(getWidth()) : 0;
    }

    /** How much a list of names is taller than the bag it replaces. */
    int longer()
    {
        return bagHeight(getWidth()) - bag.heightFor(getWidth());
    }

    /** What the highlight button lights up in the inventory. */
    private Action marks()
    {
        return mine ? Action.HIGHLIGHT : Action.MARK;
    }

    private boolean paired()
    {
        return !mine && view.kit.swap != null;
    }

    void update(Session.View next, boolean fresh)
    {
        view = next;
        mine = next.page == Page.SAVED;
        boolean waited = plan == null;
        if (fresh || !paired()) set = 0;
        if (fresh)
        {
            listed = false;
            if (sets != null) remove(sets);
            sets = null;
        }
        String shown = paired() ? view.kit.main.attack.style + " " + view.kit.swap.attack.style : "";
        if (sets != null && !shown.equals(styles))
        {
            remove(sets);
            sets = null;
        }
        styles = shown;
        if (paired() && sets == null)
        {
            Hybrid kit = view.kit;
            Catalog.Style one = kit.main.attack.style, two = kit.swap.attack.style;
            // A phase can have a colour in its name, so it says which style goes with it.
            sets = new Segments(ui, "Gear set", view.fight.adaptive ? 24 : 32, set, this::show, new int[]{Art.style(one), Art.style(two)}, 2,
                view.fight.adaptive ? one.label : phase(kit.primary), view.fight.adaptive ? two.label : phase(kit.secondary));
            sets.styles(one, two);
            if (!view.fight.adaptive) sets.notes(List.of(one.label, two.label));
            sets.parts.get(0).hint(kit.main.attack.style.label + " set");
            sets.parts.get(1).hint(kit.swap.attack.style.label + " set");
            add(sets);
        }
        // Gear that was waited for is put on piece by piece as well.
        fill(fresh || waited && next.plan != null);
    }

    /** "Blue" alone would read as Magic. */
    private static String phase(String name)
    {
        return name.equals("Blue") ? "Blue form" : name;
    }

    void brief(boolean on)
    {
        bag.brief(on);
    }

    private void show(int index)
    {
        set = index;
        fill(false);
        gear.enter();
        setChanged.run();
    }

    private void fill(boolean fresh)
    {
        Profile.Setup saved = view.mine;
        gear.view(view);
        bag.view(view);
        gear.plain(view.live);
        bag.plain(view.live);
        plan = mine ? view.own : set == 1 ? view.kit.swap : view.plan;
        if (mine) gear.savedEquipment(saved);
        else if (plan != null) plan.equipment.forEach((slot, item) -> gear.equip(slot, item.id, view.kit.amount(item)));
        Set<Integer> bring = paired() ? view.kit.bring.keySet() : Set.of();
        gear.second(set == 1 ? bring : Set.of());
        bag.second(bring);
        // Leaving food out changes the suggestion. A saved bag stays exactly as it was saved.
        IntConsumer leave = mine ? null : id -> ui.send.accept(Action.SUPPLY, String.valueOf(id));
        bag.exclusions(leave);
        drinks.exclusions(leave);
        if (mine) bag.inventory(Profile.items(saved.pack), saved.packSlots);
        else bag.inventory(view.supplies.pack, null);
        // Protection first. What is optional says so when you point at it.
        Map<Integer, Integer> before = new LinkedHashMap<>();
        view.supplies.prepot.forEach((id, n) -> { if (view.supplies.protection.contains(id)) before.put(id, n); });
        view.supplies.prepot.forEach(before::putIfAbsent);
        drinks.view(view);
        drinks.strip(before);
        for (ItemGrid grid : new ItemGrid[]{gear, bag, drinks}) grid.settle();
        if (fresh)
        {
            gear.enter();
            bag.enter();
        }

        stats.show(plan, view, mine);
        mark.setVisible(sets != null || mine && saved.swap.length > 0);
        mark.light(view.marking == marks());
        mark.hint(view.marking == marks() ? "Stop highlighting" : mine ? "Highlight the gear I switch to in my inventory" : "Highlight both sets in my inventory");
        bagHead.show(listed, bag.used() > 0);
        bag.setVisible(!listed);
        list.setVisible(listed);
        list.removeAll();
        if (listed) lines(leave);
        drinkHead.setVisible(!before.isEmpty() && !mine);
        drinks.setVisible(!before.isEmpty() && !mine);
        names.setVisible(tall && gear.used() > 0);
        inspect();
        revalidate();
        repaint();
    }

    /** What is still missing comes first. */
    private void lines(IntConsumer leave)
    {
        List<Trip.Supply> items = new Trip(view.account, mine ? Profile.items(view.mine.pack) : view.supplies.pack).items;
        // A pouch that is full enough needs no list of its own.
        if (!mine && !view.supplies.unfilled().isEmpty()) view.supplies.inside.forEach((id, n) ->
            items.add(new Trip.Supply(view.account, id, n, view.account.pouch.runes.getOrDefault(id, 0))));
        items.sort(java.util.Comparator.comparing(item -> item.packed >= item.need));
        for (Trip.Supply item : items) list.add(new Line(ui, item, bag.label(item.id), view.account, leave));
    }

    /** Blink whatever is still missing. */
    void call()
    {
        gear.call();
        bag.call();
    }

    private void inspect()
    {
        for (ItemGrid grid : new ItemGrid[]{gear, bag, drinks})
        {
            int i = grid.hover();
            if (i < 0 || !grid.isVisible() || i >= grid.ids.length) continue;
            String[] say = grid.say(i);
            if (grid == drinks) say[1] = (view.supplies.protection.contains(grid.ids[i]) ? "Protection. " : "Optional boost. ") +
                Trip.location(view.account, grid.ids[i], grid.counts[i], true);
            Color signal = grid == drinks ? null : grid.signal(i);
            info.set(say[0], say[1], signal == null ? Ui.SOFT : signal);
            names.repaint();
            return;
        }
        names.repaint();
        if (plan != null && stats.hover() >= 0)
        {
            String[] say = stats.say(stats.hover());
            info.set(say[0], say[1], Ui.SOFT);
        }
        else if (plan != null)
        {
            Stance how = Stance.of(plan);
            info.set(how.title, how.detail, Ui.SOFT, how.icon);
        }
        else if (view.pricing && !mine) info.set("One moment", "Checking prices and your skull", Ui.SOFT);
        else if (gear.used() == 0) info.set(view.live ? "Nothing on" : mine ? "No gear saved" : "Nothing to wear",
            view.live ? "Only your bag would be saved" : mine ? "Only your bag was saved" : "Change the style in Settings", Ui.SOFT);
        else info.set("No damage to show", "No weapon here that works", Ui.SOFT);
    }

    private int head()
    {
        return sets == null ? 0 : sets.heightFor(0) + 5;
    }

    /** A short list leaves the rest of the bag's room free, so what is under it stays where it is. */
    private int bagHeight(int inner)
    {
        return Math.max(bag.heightFor(inner), listed ? list.heightFor(inner) : 0);
    }

    @Override public int heightFor(int width)
    {
        return head() + ItemGrid.DOLL + 5 + STATS + 3 + INFO + HEAD + bagHeight(width) +
            (drinks.isVisible() ? 18 + drinks.heightFor(width) : 0) + (names.isVisible() ? names.heightFor(width) : 0);
    }

    @Override public void doLayout()
    {
        int w = getWidth(), y = 0;
        if (sets != null) sets.setBounds(2, 0, w - 4, sets.heightFor(0));
        y += head();
        gear.setBounds(0, y, w, ItemGrid.DOLL);
        // A corner the game leaves empty.
        mark.setBounds(w - 67, y + 1, 64, 20);
        y += ItemGrid.DOLL + 5;
        stats.setBounds(2, y, w - 4, STATS);
        y += STATS + 3;
        info.setBounds(0, y, w, INFO);
        y += INFO;
        bagHead.setBounds(0, y, w, HEAD);
        y += HEAD;
        int h = bagHeight(w);
        bag.setBounds(0, y, w, h);
        list.setBounds(0, y, w, h);
        y += h;
        if (drinks.isVisible())
        {
            drinkHead.setBounds(0, y + 3, w, 15);
            drinks.setBounds(0, y + 18, w, drinks.heightFor(w));
            y += 18 + drinks.heightFor(w);
        }
        names.setBounds(0, y, w, names.heightFor(w));
    }

    /** A small button in a corner of the gear screen. */
    static final class Small extends Tap
    {
        private boolean on;

        Small(Ui ui, String name, Runnable click)
        {
            super(ui, name, click);
        }

        void light(boolean lit)
        {
            on = lit;
            setSelected(lit);
            repaint();
        }

        @Override void draw(Graphics2D g, int w, int h)
        {
            ui.lit(g, look -> ui.art.button(g, 0, 0, w, h, on, hot(), look));
            Type.centre(g, Type.SMALL, getText(), w / 2, Type.middle(Type.SMALL, 0, h), hot() ? Ui.WHITE : Ui.ORANGE);
            if (ringed()) Ui.ring(g, 2, 2, w - 4, h - 4);
        }
    }

    /** Names the bag, with the two ways to look at it. */
    static final class BagHead extends Part
    {
        final Segments ways;

        BagHead(Ui ui, IntConsumer pick)
        {
            ways = new Segments(ui, "Show the inventory as", 18, 0, pick, "Icons", "Names");
            ways.parts.get(0).hint("Show the bag as it is packed");
            ways.parts.get(1).hint("Show every item by name, what is missing first");
            add(ways);
            getAccessibleContext().setAccessibleName("Inventory");
        }

        void show(boolean names, boolean any)
        {
            ways.choose(names ? 1 : 0);
            ways.setVisible(any);
        }

        @Override public void doLayout()
        {
            ways.setBounds(getWidth() - 100, 1, 98, 18);
        }

        @Override protected void paintComponent(Graphics graphics)
        {
            Graphics2D g = Ui.brush(graphics);
            Type.draw(g, Type.BOLD, "Inventory", 5, Type.middle(Type.BOLD, 0, 20), Ui.ORANGE);
            g.dispose();
        }
    }

    /** A small orange line above the drinks. */
    private static final class Words extends Part
    {
        private final String text;

        Words(String text)
        {
            this.text = text;
            getAccessibleContext().setAccessibleName(text);
        }

        @Override protected void paintComponent(Graphics graphics)
        {
            Graphics2D g = Ui.brush(graphics);
            Type.centre(g, Type.SMALL, text, getWidth() / 2, Type.middle(Type.SMALL, 0, getHeight()), Ui.ORANGE);
            g.dispose();
        }
    }

    /** Two lines between the gear and the bag: how to attack, with the picture to click, or whatever is pointed at. */
    static final class Info extends Part
    {
        String title = "", detail = "";
        private final Ui ui;
        private Color tone = Ui.SOFT;
        private int icon;

        Info(Ui ui)
        {
            this.ui = ui;
        }

        void set(String title, String detail, Color tone)
        {
            set(title, detail, tone, 0);
        }

        void set(String title, String detail, Color tone, int icon)
        {
            this.title = title;
            this.detail = detail;
            this.tone = tone;
            this.icon = icon;
            getAccessibleContext().setAccessibleName(title + ". " + detail);
            repaint();
        }

        @Override protected void paintComponent(Graphics graphics)
        {
            Graphics2D g = Ui.brush(graphics);
            BufferedImage art = icon == 0 ? null : ui.art.icon(icon);
            int from = art == null ? 0 : art.getWidth() + 6, room = getWidth() - 4 - from;
            Font font = Type.width(Type.PLAIN, title) <= room ? Type.PLAIN : Type.SMALL;
            String first = Type.fit(font, title, room), second = Type.fit(Type.SMALL, detail, room);
            int wide = Math.max(Type.width(font, first), Type.width(Type.SMALL, second)), x = (getWidth() - from - wide) / 2;
            if (art != null) g.drawImage(art, x, (getHeight() - art.getHeight()) / 2, null);
            Type.centre(g, font, first, x + from + wide / 2, Type.middle(font, 2, 14), Ui.NAME);
            Type.centre(g, Type.SMALL, second, x + from + wide / 2, Type.middle(Type.SMALL, 16, 13), tone);
            g.dispose();
        }
    }

    /** Six figures on stone tiles, like levels in the skills tab. Pointing at one says what it means. */
    static final class Stats extends Part
    {
        private static final String[] LABELS = {"DPS", "Max hit", "Accuracy", "Defence", "Prayer", "Speed"};
        private static final String[] NAMES = {"DPS", "Max hit", "Accuracy", "Defence", "Prayer", "Attack speed"};
        private final Ui ui;
        private String[] shown = {"-", "-", "-", "-", "-", "-"};
        private String[][] says = new String[6][];
        private int hover = -1;
        /** How this gear compares with the suggestion, only on the player's own loadout. */
        private double gain;
        Runnable hovered = () -> {};

        Stats(Ui ui)
        {
            this.ui = ui;
            MouseAdapter pointer = new MouseAdapter()
            {
                @Override public void mouseMoved(MouseEvent e) { point(tile(e.getX(), e.getY())); }
                @Override public void mouseExited(MouseEvent e) { point(-1); }
            };
            addMouseListener(pointer);
            addMouseMotionListener(pointer);
        }

        void show(Planner.Plan plan, Session.View view, boolean mine)
        {
            gain = 0;
            says = new String[6][];
            if (plan == null)
            {
                java.util.Arrays.fill(shown = new String[6], "-");
                getAccessibleContext().setAccessibleName("No damage estimate");
                repaint();
                return;
            }
            int prayer = plan.equipment.values().stream().mapToInt(g -> g.prayer).sum();
            Stance how = Stance.of(plan);
            shown = new String[]{String.format(Locale.ROOT, "%.2f", plan.result.dps), String.valueOf(plan.result.max),
                String.format(Locale.ROOT, "%.0f%%", plan.result.accuracy * 100), bonus(plan.utility / 60.0 - 3 * prayer), bonus(prayer), how.speed};
            if (mine && view.plan != null) gain = plan.result.dps - view.plan.result.dps;
            if (Math.abs(gain) < .005) gain = 0;
            String boost = view.prayer ? Combat.prayer(plan.attack.style, view.account.levels[Account.PRAYER]) : "None";
            says[0] = new String[]{shown[0] + " damage per second", gain != 0 ?
                String.format(Locale.ROOT, "Suggested gear does %.2f", view.plan.result.dps) :
                "No potions" + (boost.equals("None") ? " or prayers" : ", with " + boost.replace(" + ", " and "))};
            says[1] = new String[]{"Hits up to " + shown[1], "The most one attack can do"};
            says[2] = new String[]{"Hits " + shown[2] + " of the time", "The rest are zeros"};
            says[3] = new String[]{"Defence " + shown[3], "All pieces together"};
            says[4] = new String[]{"Prayer " + shown[4], "All pieces together"};
            says[5] = new String[]{"Attacks every " + how.speed.replace("s", " seconds"), how.title};
            StringBuilder spoken = new StringBuilder(how.title);
            for (int i = 0; i < shown.length; i++) spoken.append(". ").append(NAMES[i]).append(' ').append(shown[i]);
            getAccessibleContext().setAccessibleName(spoken.toString());
            repaint();
        }

        private static String bonus(double v)
        {
            return Math.round(v) == 0 ? "0" : String.format(Locale.ROOT, "%+.0f", v);
        }

        /** What one figure means, or null while there are none. */
        String[] say(int tile)
        {
            return says[tile];
        }

        int hover()
        {
            return says[0] == null ? -1 : hover;
        }

        void point(int tile)
        {
            if (hover == tile) return;
            hover = tile;
            hovered.run();
            repaint();
        }

        private int tile(int x, int y)
        {
            int c = x * 3 / Math.max(1, getWidth()), r = y / 31;
            return x < 0 || y < 0 || c > 2 || r > 1 ? -1 : r * 3 + c;
        }

        @Override protected void paintComponent(Graphics graphics)
        {
            Graphics2D g = Ui.brush(graphics);
            int w = getWidth();
            for (int i = 0; i < 6; i++)
            {
                int c = i % 3, x = w * c / 3, wide = w * (c + 1) / 3 - x, y = i / 3 * 31;
                boolean hot = i == hover();
                ui.lit(g, look -> ui.art.button(g, x, y, wide, 30, false, hot, look));
                // What it is above, how much below.
                boolean compared = i == 0 && gain != 0;
                int middle = x + wide / 2;
                String name = compared ? "DPS " + String.format(Locale.ROOT, "%+.1f", gain) : LABELS[i];
                Type.centre(g, Type.SMALL, name, middle, Type.middle(Type.SMALL, y + 3, 11), !compared ? Ui.ORANGE : gain < 0 ? Ui.RED : Ui.GREEN);
                Type.centre(g, Type.PLAIN, shown[i], middle, Type.middle(Type.PLAIN, y + 14, 13), Ui.YELLOW);
            }
            g.dispose();
        }
    }

    /** Every piece by name in the colours of the quest list. Shown when the window is tall enough. */
    final class Names extends Part implements Stack.Tall
    {
        private static final int HEAD = 24, ROW = 14;

        Names()
        {
            MouseAdapter pointer = new MouseAdapter()
            {
                @Override public void mouseMoved(MouseEvent e)
                {
                    List<Integer> cells = cells();
                    int i = (e.getY() - HEAD) / ROW;
                    gear.point(e.getY() < HEAD || i >= cells.size() ? -1 : cells.get(i));
                }

                @Override public void mouseExited(MouseEvent e) { gear.point(-1); }

                @Override public void mouseClicked(MouseEvent e)
                {
                    if (SwingUtilities.isLeftMouseButton(e) && e.getY() >= HEAD) gear.wiki(gear.hover());
                }
            };
            setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
            addMouseListener(pointer);
            addMouseMotionListener(pointer);
        }

        /** Filled slots, weapon first, as a player would read them out. */
        List<Integer> cells()
        {
            List<Integer> cells = new ArrayList<>();
            for (int i : new int[]{6, 8, 5, 1, 3, 4, 7, 10, 12, 13, 14}) if (i < gear.ids.length && gear.ids[i] > 0) cells.add(i);
            return cells;
        }

        @Override public int heightFor(int width)
        {
            return HEAD + cells().size() * ROW;
        }

        @Override protected void paintComponent(Graphics graphics)
        {
            Graphics2D g = Ui.brush(graphics);
            String title = view.live ? "What you have on" : "What to wear";
            int w = getWidth(), y = HEAD, wide = Type.width(Type.BOLD, title), side = (w - wide) / 2 - 10;
            Ui.groove(g, 5, 13, side - 2);
            Ui.groove(g, w - side - 3, 13, side - 2);
            Type.centre(g, Type.BOLD, title, w / 2, Type.middle(Type.BOLD, 3, 20), Ui.ORANGE);
            for (int i : cells())
            {
                if (i == gear.hover())
                {
                    g.setColor(new Color(255, 255, 255, 26));
                    g.fillRect(2, y, w - 4, ROW);
                }
                Color state = gear.signal(i);
                String where = gear.brief(i);
                int base = Type.middle(Type.SMALL, y, ROW), end = w - 7 - Type.width(Type.SMALL, where);
                Type.draw(g, Type.SMALL, Type.fit(Type.SMALL, gear.label(gear.ids[i]), end - 13), 6, base, state == null ? Ui.WHITE : state);
                Type.draw(g, Type.SMALL, where, end, base, state == null ? Ui.FAINT : state);
                y += ROW;
            }
            g.dispose();
        }
    }

    /** One item by name, for players who do not know every sprite. */
    static final class Line extends Part implements Stack.Tall
    {
        final Trip.Supply item;
        private final Ui ui;
        private final String name;
        private final Account account;

        Line(Ui ui, Trip.Supply item, String name, Account account, IntConsumer leave)
        {
            this.ui = ui;
            this.item = item;
            this.name = name;
            this.account = account;
            String group = leave == null ? null : Pantry.group(item.id);
            if (group != null) setComponentPopupMenu(ItemGrid.leaveOut(group, () -> leave.accept(item.id)));
            setToolTipText(name + "\n" + item.source + (group == null ? "" : "\nRight-click to leave out"));
            getAccessibleContext().setAccessibleName(name + ", " + count() + ", " + item.source);
            setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter()
            {
                @Override public void mouseClicked(MouseEvent e)
                {
                    if (!SwingUtilities.isLeftMouseButton(e)) return;
                    ui.click.run();
                    Wiki.open(item.id, name);
                }
            });
        }

        private String count()
        {
            return (item.packed < 0 ? "?" : String.valueOf(Math.min(item.packed, item.need))) + "/" + item.need;
        }

        @Override public int heightFor(int width)
        {
            return 36;
        }

        @Override protected void paintComponent(Graphics graphics)
        {
            Graphics2D g = Ui.brush(graphics);
            int w = getWidth(), h = getHeight();
            boolean done = item.packed >= item.need, gone = !done && account.count(item.id) < item.need;
            BufferedImage sprite = ui.icons.apply(item.id);
            if (sprite != null) Ui.shade(g, gone ? .5 : 1, () -> g.drawImage(sprite, 4, 2, null));
            if (done) Mark.tick(g, 31, h - 11, Ui.GREEN);
            else if (gone) Mark.warn(g, 4, h - 12);
            Color tone = done ? Ui.GREEN : gone ? Ui.AMBER : Ui.WHITE;
            String count = count();
            int end = w - 8 - Type.width(Type.PLAIN, count), room = end - 54;
            Type.draw(g, Type.PLAIN, count, end, Type.middle(Type.PLAIN, 0, h), done ? Ui.GREEN : gone ? Ui.AMBER : Ui.YELLOW);
            List<String> lines = Type.wrap(Type.SMALL, name, room);
            if (lines.size() > 2) lines = List.of(lines.get(0), Type.fit(Type.SMALL, String.join(" ", lines.subList(1, lines.size())), room));
            int y = (h - lines.size() * 13) / 2;
            for (String line : lines)
            {
                Type.draw(g, Type.SMALL, line, 46, Type.middle(Type.SMALL, y, 13), tone);
                y += 13;
            }
            g.dispose();
        }
    }
}
