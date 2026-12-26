package com.feralenterprises.feralgear;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.IntConsumer;
import javax.swing.AbstractAction;
import javax.swing.JPopupMenu;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import static com.feralenterprises.feralgear.Catalog.*;
import static com.feralenterprises.feralgear.Catalog.Slot.*;

/** The game's own worn gear screen or its bag of 28, at the same size. Cells never move, so a late sprite cannot shift anything. */
final class ItemGrid extends Part implements Stack.Tall
{
    private static final Slot[] BODY_MAP = {
        null, HEAD, null, CAPE, NECK, AMMUNITION, WEAPON, Slot.BODY, SHIELD,
        null, LEGS, null, HANDS, FEET, RING
    };
    static final Slot[] WORN = {
        HEAD, CAPE, NECK, WEAPON, Slot.BODY, SHIELD, null, LEGS, null, HANDS, FEET, null, RING, AMMUNITION
    };
    /** Where the game puts its worn slots, in the order of the map. */
    private static final int[] LEFT = {0, 77, 0, 36, 77, 118, 21, 77, 133, 0, 77, 0, 21, 77, 133},
        TOP = {0, 0, 0, 39, 39, 39, 78, 78, 78, 0, 118, 0, 158, 158, 158};
    static final int SLOT = 36, ACROSS = 42, DOLL = 194;

    private final Ui ui;
    private Session.View view;
    private int columns;
    /** Leaves out the rows that nothing needs, where every row counts. */
    private boolean brief;
    int[] ids = new int[0], counts = new int[0];
    private int hover = -1;
    private boolean equipped;
    // Only exact saved inventories compare positions. Suggested packs count quantities.
    private int[][] liveSlots;
    private boolean inventory, switches;
    /** Pieces that belong to the second attack style. */
    private Set<Integer> second = Set.of();
    /** Shows what is on now, so there is nothing left to do and nothing to mark. */
    private boolean plain;

    /** How far each cell has turned to its finished look, and what was in it at the time. */
    private double[] lit = new double[0];
    private int[] litIds = new int[0], left = new int[0];
    private boolean seen;
    private double enter = 1, call;
    /** The item each cell is replacing, or -1 where nothing changes. */
    private int[] swapped = new int[0];
    Runnable hovered = () -> {};
    private IntConsumer leaveOut;

    ItemGrid(Ui ui, Session.View view)
    {
        this.ui = ui;
        this.view = view;
        setFocusable(true);
        getAccessibleContext().setAccessibleName("Items. Use arrows to inspect slots.");
        addFocusListener(new java.awt.event.FocusAdapter()
        {
            @Override public void focusGained(java.awt.event.FocusEvent e)
            {
                if (hover < 0 && e.getCause() != java.awt.event.FocusEvent.Cause.MOUSE_EVENT) move(1);
            }

            @Override public void focusLost(java.awt.event.FocusEvent e) { focus(-1); }
        });
        for (String key : new String[]{"LEFT", "RIGHT", "UP", "DOWN"})
        {
            getInputMap().put(KeyStroke.getKeyStroke(key), key);
            getActionMap().put(key, new AbstractAction()
            {
                @Override public void actionPerformed(java.awt.event.ActionEvent e)
                {
                    move(key.equals("LEFT") ? -1 : key.equals("RIGHT") ? 1 : key.equals("UP") ? -columns : columns);
                }
            });
        }
        getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "wiki");
        getActionMap().put("wiki", new AbstractAction()
        {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { wiki(hover); }
        });
        setToolTipText("");
        configure(3, 15);
        MouseAdapter tracking = new MouseAdapter()
        {
            @Override public void mouseMoved(MouseEvent event) { focus(cell(event)); }
            @Override public void mouseExited(MouseEvent event) { focus(-1); }
            private int pressed = -1;

            @Override public void mousePressed(MouseEvent event)
            {
                pressed = SwingUtilities.isLeftMouseButton(event) ? cell(event) : -1;
                menu(event);
            }

            @Override public void mouseReleased(MouseEvent event)
            {
                menu(event);
                if (SwingUtilities.isLeftMouseButton(event) && contains(event.getPoint()) && cell(event) == pressed) wiki(pressed);
                pressed = -1;
            }
        };
        addMouseListener(tracking);
        addMouseMotionListener(tracking);
    }

    /** Start over with newer data. The pointer and the lights stay where they are. */
    void view(Session.View next)
    {
        view = next;
        configure(3, 15);
    }

    void exclusions(IntConsumer exclude)
    {
        leaveOut = exclude;
    }

    /** A click on an item opens its page. */
    void wiki(int i)
    {
        if (i < 0 || i >= ids.length || ids[i] <= 0) return;
        ui.click.run();
        Wiki.open(ids[i], label(ids[i]));
    }

    private void menu(MouseEvent event)
    {
        if (leaveOut == null || !event.isPopupTrigger()) return;
        int index = cell(event);
        if (index < 0) return;
        int id = ids[index];
        String name = Pantry.group(id);
        if (name == null) return;
        leaveOut(name, () -> leaveOut.accept(id)).show(this, event.getX(), event.getY());
    }

    static JPopupMenu leaveOut(String group, Runnable leave)
    {
        return new Choices().with("Leave out", group, leave).with("Cancel", "", () -> {});
    }

    private void configure(int cols, int cells)
    {
        columns = cols;
        liveSlots = null;
        inventory = false;
        switches = false;
        equipped = cols == 3 && cells == 15;
        ids = new int[cells];
        counts = new int[cells];
    }

    private void put(int cell, int id, int quantity)
    {
        ids[cell] = id;
        counts[cell] = quantity;
    }

    void equip(Slot slot, int id, int amount)
    {
        for (int i = 0; i < BODY_MAP.length; i++)
            if (slot == BODY_MAP[i]) { put(i, id, amount); return; }
    }

    Map<Integer, Integer> savedEquipment(Profile.Setup setup)
    {
        Map<Integer, Integer> extra = new LinkedHashMap<>();
        if (setup.wornSlots != null)
        {
            for (int[] row : setup.wornSlots)
            {
                Slot slot = WORN[row[0]];
                if (slot == null) extra.merge(row[1], row[2], Integer::sum);
                else equip(slot, row[1], row[2]);
            }
        }
        else Profile.items(setup.gear).forEach((id, n) ->
        {
            Gear gear = ui.catalog.gear.get(id);
            if (gear == null) extra.put(id, n);
            else equip(gear.slot, id, n);
        });
        return extra;
    }

    void switches(Map<Integer, Integer> items)
    {
        strip(items);
        switches = true;
    }

    void strip(Map<Integer, Integer> items)
    {
        configure(Math.max(1, Math.min(4, items.size())), items.size());
        equipped = false;
        int i = 0;
        for (Map.Entry<Integer, Integer> entry : items.entrySet()) put(i++, entry.getKey(), entry.getValue());
    }

    /** All 28 slots. Returns whatever does not fit. */
    Map<Integer, Integer> inventory(Map<Integer, Integer> items, int[][] positions)
    {
        configure(4, 28);
        inventory = true;
        Map<Integer, Integer> overflow = new LinkedHashMap<>();
        if (positions != null)
        {
            for (int[] row : positions) put(row[0], row[1], row[2]);
            if (view.account.packKnown && view.account.packSlots != null)
            {
                liveSlots = new int[28][];
                for (int[] row : view.account.packSlots) liveSlots[row[0]] = row;
            }
            return overflow;
        }
        int i = 0;
        for (Map.Entry<Integer, Integer> entry : items.entrySet())
        {
            int id = entry.getKey(), left = entry.getValue();
            boolean stack = Supplies.stackable(ui.catalog, id);
            while (left > 0 && i < 28)
            {
                int n = stack ? left : 1;
                put(i++, id, n);
                left -= n;
            }
            if (left > 0) overflow.put(id, left);
        }
        return overflow;
    }

    /** Pieces to put on during the fight. They lie on stone, like anything that can be worn. */
    void second(Set<Integer> pieces)
    {
        second = pieces;
    }

    void plain(boolean on)
    {
        plain = on;
    }

    /** Call after filling the grid. A cell that was just finished lights up instead of blinking. */
    void settle()
    {
        double[] next = new double[ids.length];
        for (int i = 0; i < ids.length; i++)
            next[i] = seen && i < litIds.length && litIds[i] == ids[i] ? lit[i] : finished(i) ? 1 : 0;
        lit = next;
        left = litIds;
        litIds = ids.clone();
        seen = true;
        if (hover >= ids.length) hover = -1;
        for (int i = 0; i < ids.length; i++)
        {
            int cell = i;
            Object key = java.util.List.of(System.identityHashCode(this), i);
            double end = finished(i) ? 1 : 0;
            if (next[i] == end) ui.motion.stop(key);
            else ui.motion.run(key, next[i], end, Motion.NORMAL + 80, t ->
            {
                if (cell < lit.length) lit[cell] = t;
                repaint();
            });
        }
        repaint();
    }

    /** After settling on another set: what changed is put on piece by piece, and what stays does not move. */
    void enter()
    {
        int[] was = left;
        swapped = new int[ids.length];
        for (int i = 0; i < ids.length; i++) swapped[i] = i < was.length ? was[i] == ids[i] ? -1 : was[i] : 0;
        ui.motion.beat(java.util.List.of(System.identityHashCode(this), "enter"), 0, 1, 8 * ids.length, t -> { enter = t; repaint(); });
    }

    /** 1 once a cell shows its new item. */
    double arrived(int i)
    {
        if (enter >= 1 || i >= swapped.length || swapped[i] < 0) return 1;
        return enter * ids.length >= i ? 1 : 0;
    }

    /** Point at everything that still has to be done. */
    void call()
    {
        ui.motion.beat(java.util.List.of(System.identityHashCode(this), "call"), 1, 0, 1500, t -> { call = t; repaint(); });
    }

    String label(int id)
    {
        return ui.name(id, view);
    }

    String role(int i)
    {
        if (!equipped) return "Slot " + (i + 1);
        return BODY_MAP[i] == AMMUNITION ? "Ammo" : Supplies.readable(BODY_MAP[i].name());
    }

    private int shortBy(int i)
    {
        int remaining = view.account.count(ids[i]);
        if (liveSlots == null) return shortage(i, remaining);
        if (packed(i)) return 0;
        // Reserve correctly placed duplicates before assigning shortages to empty slots.
        for (int j = 0; j < ids.length; j++)
            if (ids[j] == ids[i] && (j <= i || packed(j))) remaining -= counts[j];
        return Math.max(0, -remaining);
    }

    private int shortage(int i, int remaining)
    {
        for (int j = 0; j <= i; j++) if (ids[j] == ids[i]) remaining -= counts[j];
        return Math.max(0, -remaining);
    }

    int used()
    {
        return (int) Arrays.stream(ids).filter(id -> id > 0).count();
    }

    int packedCount()
    {
        int n = 0;
        for (int i = 0; i < ids.length; i++) if (packed(i)) n++;
        return n;
    }

    int wornCount()
    {
        int n = 0;
        for (int i = 0; i < ids.length; i++) if (worn(i)) n++;
        return n;
    }

    private boolean worn(int i)
    {
        return equipped && view.account.wornKnown && ids[i] > 0 &&
            view.account.worn.getOrDefault(ids[i], 0) >= counts[i];
    }

    // Match quantities once in display order. A single shark must not mark the whole row packed.
    boolean packed(int i)
    {
        if (!inventory || !view.account.packKnown || ids[i] == 0) return false;
        if (liveSlots != null)
        {
            int[] here = liveSlots[i];
            return here != null && here[1] == ids[i] && here[2] == counts[i];
        }
        return shortage(i, view.account.pack.getOrDefault(ids[i], 0)) == 0 && !unfilled(ids[i]);
    }

    private boolean finished(int i)
    {
        return worn(i) || packed(i) || switches && view.switches.contains(ids[i]);
    }

    boolean comparingSlots() { return liveSlots != null; }

    private boolean unexpected(int i)
    {
        return liveSlots != null && ids[i] == 0 && liveSlots[i] != null;
    }

    /** Something else is in this slot, or the wrong amount. An empty slot is simply not packed yet. */
    private boolean misplaced(int i)
    {
        return liveSlots != null && ids[i] > 0 && liveSlots[i] != null && !packed(i);
    }

    int extraCount()
    {
        int extras = 0;
        for (int i = 0; i < ids.length; i++) if (unexpected(i)) extras++;
        return extras;
    }

    int hover()
    {
        return hover;
    }

    /** Aimed at from somewhere else, such as the list of names. */
    void point(int cell)
    {
        focus(cell);
    }

    /** Where a piece is, in one or two words. */
    String brief(int i)
    {
        if (plain) return "";
        if (worn(i)) return "on";
        if (shortBy(i) > 0) return view.account.known ? "missing" : "?";
        return view.account.packKnown && view.account.pack.getOrDefault(ids[i], 0) >= counts[i] ? "in bag" : "in bank";
    }

    int nextGear()
    {
        if (!equipped) return -1;
        int weapon = 6;
        if (ids[weapon] > 0 && !worn(weapon)) return weapon;
        for (int i = 0; i < ids.length; i++)
            if (ids[i] > 0 && !worn(i)) return i;
        return -1;
    }

    /** Where the bag starts, so it sits in the middle. */
    private int margin()
    {
        return (getWidth() - (columns * ACROSS - 6)) / 2;
    }

    private int left(int i)
    {
        return equipped ? LEFT[i] : margin() + i % columns * ACROSS;
    }

    private int top(int i)
    {
        return equipped ? TOP[i] : i / columns * SLOT;
    }

    void brief(boolean on)
    {
        brief = on;
    }

    /** A saved bag is about exact slots, so all of them stay. */
    private boolean comparing()
    {
        return liveSlots != null || plain;
    }

    @Override public int heightFor(int width)
    {
        if (equipped) return DOLL;
        int rows = (ids.length + columns - 1) / columns, free = brief && comparing() ? 0 : free();
        return !brief || free / columns < 2 ? rows * SLOT : (ids.length - free + columns - 1) / columns * SLOT + 18;
    }

    @Override public Dimension getPreferredSize()
    {
        return new Dimension(Art.INSIDE, heightFor(Art.INSIDE));
    }

    private void move(int delta)
    {
        int i = hover < 0 ? (delta > 0 ? 0 : ids.length - 1) : hover + delta;
        while (i >= 0 && i < ids.length)
        {
            if (!equipped || BODY_MAP[i] != null)
            {
                focus(i);
                scrollRectToVisible(new java.awt.Rectangle(left(i), top(i), SLOT, SLOT));
                return;
            }
            i += delta;
        }
    }

    private void focus(int cell)
    {
        if (hover == cell) return;
        hover = cell;
        setCursor(java.awt.Cursor.getPredefinedCursor(cell >= 0 && ids[cell] > 0 ? java.awt.Cursor.HAND_CURSOR : java.awt.Cursor.DEFAULT_CURSOR));
        if (cell >= 0)
        {
            String details = tooltip(cell).replace("\n", ". ");
            getAccessibleContext().setAccessibleDescription(details);
            getAccessibleContext().setAccessibleName(role(cell) + " " +
                (ids[cell] == 0 ? "empty" : label(ids[cell]) + " x" + counts[cell]));
        }
        hovered.run();
        repaint();
    }

    private int cell(MouseEvent event)
    {
        int x = event.getX(), y = event.getY();
        if (equipped)
        {
            for (int i = 0; i < ids.length; i++)
                if (BODY_MAP[i] != null && x >= LEFT[i] && x < LEFT[i] + SLOT && y >= TOP[i] && y < TOP[i] + SLOT) return i;
            return -1;
        }
        // The space between two items belongs to both, so the pointer never falls through.
        int from = margin() - 3;
        if (x < from || y < 0 || (x - from) / ACROSS >= columns) return -1;
        int i = y / SLOT * columns + (x - from) / ACROSS;
        return i < ids.length ? i : -1;
    }

    @Override public String getToolTipText(MouseEvent event)
    {
        int i = cell(event);
        return i < 0 ? null : tooltip(i);
    }

    private String tooltip(int i)
    {
        int id = ids[i];
        if (unexpected(i)) return role(i) + " should be empty. Move the item in this slot.";
        if (id == 0) return role(i) + " (empty)" + (suggested() && !view.supplies.room.isEmpty() ? "\n" + view.supplies.room : "");
        StringBuilder tip = new StringBuilder(label(id)).append(" x ").append(counts[i])
            .append("\n").append(role(i)).append(". You own ").append(view.account.count(id)).append('.');
        if (Risk.repair(id) > 0) tip.append("\nLocked. Check PvP repair fees.");
        if (worn(i)) tip.append("\nWorn");
        if (packed(i)) tip.append("\nPacked");
        if (suggested() && id == view.supplies.pouch) tip.append(unfilled(id) ? "\nPut in " + view.supplies.filling() : "\nHolds " + view.supplies.contents());
        else if (suggested() && view.supplies.roles.containsKey(id)) tip.append("\n").append(view.supplies.roles.get(id));
        if (liveSlots != null && !packed(i))
        {
            int[] here = liveSlots[i];
            if (here == null) tip.append("\nCurrently empty");
            else if (here[1] == id) tip.append("\nIn this slot x ").append(here[2]);
            else tip.append("\nDifferent item in this slot");
        }
        if (switches && view.switches.contains(id)) tip.append("\nHighlighted");
        if (shortBy(i) > 0) tip.append("\nShort ").append(shortBy(i));
        if (leaveOut != null && Pantry.group(id) != null) tip.append("\nRight-click to leave out ").append(Pantry.group(id));
        Gear gear = ui.catalog.gear.get(id);
        if (gear != null)
        {
            tip.append("\nStab / Slash / Crush / Ranged / Magic")
                .append("\nAttack ").append(stats(gear.bonuses))
                .append("\nDefence ").append(stats(gear.protection))
                .append("\nPrayer ").append(gear.prayer);
            if (gear.melee != 0) tip.append(", strength ").append(gear.melee);
            if (gear.ranged != 0) tip.append(", ranged strength ").append(gear.ranged);
            if (gear.magicTenths != 0) tip.append(", magic damage ").append(gear.magicTenths / 10.0).append("%");
        }
        return tip.toString();
    }

    private static String stats(int[] values)
    {
        return Arrays.stream(values).mapToObj(Integer::toString)
            .collect(java.util.stream.Collectors.joining(" / "));
    }

    /** What the line between the gear and the bag says about one cell. */
    String[] say(int i)
    {
        int id = ids[i];
        if (unexpected(i)) return new String[]{"Should be empty", "Move the item in slot " + (i + 1)};
        if (id == 0) return new String[]{equipped ? role(i) : "Empty slot", equipped ? "Nothing here" : suggested() && !view.supplies.room.isEmpty() ? view.supplies.room : "Slot " + (i + 1)};
        if (suggested() && id == view.supplies.pouch)
            return new String[]{label(id), unfilled(id) ? "Put in " + view.supplies.filling() : "Holds " + view.supplies.contents()};
        String amount = counts[i] > 1 ? " x " + String.format(java.util.Locale.ROOT, "%,d", counts[i]) : "";
        String use = equipped ? role(i) : second.contains(id) ? "Switch gear" : suggested() ? view.supplies.roles.getOrDefault(id, "") : "";
        return new String[]{label(id) + amount, use.isEmpty() ? where(i) : use + ". " + where(i)};
    }

    /** Where the item is now, in a few words. */
    String where(int i)
    {
        int id = ids[i];
        if (worn(i)) return "On";
        if (packed(i)) return "In your bag";
        if (liveSlots != null && shortBy(i) == 0 && liveSlots[i] != null)
            return liveSlots[i][1] == id ? "You have " + liveSlots[i][2] + " in this slot" : "Something else is in this slot";
        return Trip.location(view.account, id, counts[i], equipped);
    }

    /** Green when done, amber when it cannot be found, yellow in the wrong place. Null means still to do.
      * In the grid each of them has its own sign as well. */
    Color signal(int i)
    {
        if (plain) return null;
        if (ids[i] == 0) return unexpected(i) ? Ui.AMBER : null;
        return finished(i) ? Ui.GREEN : shortBy(i) > 0 ? Ui.AMBER : misplaced(i) ? Ui.YELLOW : null;
    }

    @Override protected void paintComponent(Graphics graphics)
    {
        Graphics2D g = Ui.brush(graphics);
        if (equipped) ui.lit(g, look -> joints(g, ui, look));
        for (int i = 0; i < ids.length; i++)
        {
            if (equipped && BODY_MAP[i] == null) continue;
            Graphics2D c = (Graphics2D) g.create();
            c.translate(left(i), top(i));
            paint(c, i);
            c.dispose();
        }
        room(g);
        g.dispose();
    }

    /** How much of the bag is left, in the rows that nothing needs. */
    private void room(Graphics2D g)
    {
        int free = free(), first = (ids.length - free + columns - 1) / columns, rows = ids.length / Math.max(1, columns) - first, tall = Math.min(rows * SLOT, getHeight() - first * SLOT);
        if (free == 0 || view.pricing && used() == 0) return;
        String why = suggested() ? view.supplies.room : "";
        if (rows == 0)
        {
            // The end of a row is only big enough for a short reason.
            int wide = free * ACROSS - 6;
            if (Type.width(Type.SMALL, why) + 6 > wide || why.isEmpty()) return;
            Type.centre(g, Type.SMALL, why, margin() + (columns - free) * ACROSS + wide / 2, Type.middle(Type.SMALL, (first - 1) * SLOT, SLOT), Ui.FAINT);
            return;
        }
        Type.centre(g, Type.SMALL, why.isEmpty() ? free + " free" : why, getWidth() / 2, Type.middle(Type.SMALL, first * SLOT, tall), Ui.FAINT);
    }

    /** A bag that Gear filled, so it knows why something is in it and why something is not. */
    private boolean suggested()
    {
        return inventory && liveSlots == null && !plain && view.page == Session.Page.GEAR;
    }

    /** The pouch is only packed with its runes in it. */
    private boolean unfilled(int id)
    {
        return id > 0 && id == view.supplies.pouch && suggested() && !view.supplies.unfilled().isEmpty();
    }

    /** Empty slots after the last item of a bag, or 0 when something in them is in the way. */
    int free()
    {
        if (!inventory) return 0;
        int last = ids.length;
        while (last > 0 && ids[last - 1] == 0 && (plain || !unexpected(last - 1))) last--;
        for (int i = last; i < ids.length; i++) if (!plain && unexpected(i)) return 0;
        return ids.length - last;
    }

    /** The worn gear screen and its numbers with nothing in them, until there is an account to show. */
    static final class Empty extends Part implements Stack.Tall
    {
        private static final int BAG = DOLL + 5 + LoadoutCard.STATS + 32;
        private final Ui ui;

        Empty(Ui ui)
        {
            this.ui = ui;
            getAccessibleContext().setAccessibleName("No gear yet");
        }

        @Override public int heightFor(int width)
        {
            return BAG + 7 * SLOT;
        }

        @Override protected void paintComponent(Graphics graphics)
        {
            Graphics2D g = Ui.brush(graphics);
            ui.lit(g, look -> joints(g, ui, look));
            for (int i = 0; i < BODY_MAP.length; i++)
            {
                if (BODY_MAP[i] == null) continue;
                int x = LEFT[i], y = TOP[i];
                ui.lit(g, look -> ui.art.button(g, x, y, SLOT, SLOT, false, false, look));
                Ui.centre(g, ui.art.icon(Art.WORN[BODY_MAP[i].ordinal()]), x, y, SLOT, SLOT);
            }
            LoadoutCard.Stats none = new LoadoutCard.Stats(ui);
            none.setSize(getWidth() - 4, LoadoutCard.STATS);
            Graphics2D n = (Graphics2D) g.create(2, DOLL + 5, getWidth() - 4, LoadoutCard.STATS);
            none.paintComponent(n);
            n.dispose();
            Type.centre(g, Type.BOLD, "Your bag", getWidth() / 2, Type.middle(Type.BOLD, BAG - 26, 20), Ui.ORANGE);
            Ui.shade(g, .4, () ->
            {
                for (int i = 0; i < 28; i++)
                {
                    int x = (getWidth() - 4 * ACROSS + 6) / 2 + i % 4 * ACROSS, y = BAG + i / 4 * SLOT;
                    ui.lit(g, look -> ui.art.button(g, x + 1, y + 1, SLOT - 2, SLOT - 2, false, false, look));
                }
            });
            g.dispose();
        }
    }

    /** The chains between slots on the game's own screen. */
    private static void joints(Graphics2D g, Ui ui, Look look)
    {
        ui.art.joint(g, true, 92, 30, 134, look);
        ui.art.joint(g, false, 66, 54, 58, look);
        ui.art.joint(g, false, 51, 93, 88, look);
        ui.art.joint(g, false, 51, 173, 88, look);
    }

    private void paint(Graphics2D g, int i)
    {
        boolean here = arrived(i) >= 1, hot = i == hover;
        // Until its turn comes, a slot still shows what was in it before.
        int id = here ? ids[i] : Math.max(0, swapped[i]);
        boolean stone = equipped || inventory && second.contains(id);
        if (stone) ui.lit(g, look -> ui.art.button(g, 0, 0, SLOT, SLOT, false, hot, look));
        else if (hot)
        {
            g.setColor(new Color(255, 255, 255, 22));
            g.fillRect(-2, 0, SLOT + 4, SLOT - 1);
        }
        Color state = here ? signal(i) : null;
        if (id == 0)
        {
            if (equipped) Ui.centre(g, ui.art.icon(Art.WORN[BODY_MAP[i].ordinal()]), 0, 0, SLOT, SLOT);
            if (equipped && ui.art.icon(Art.WORN[BODY_MAP[i].ordinal()]) == null)
                Type.centre(g, Type.SMALL, Type.fit(Type.SMALL, role(i), SLOT - 2), SLOT / 2, Type.middle(Type.SMALL, 0, SLOT), Ui.FAINT);
            if (state != null) cross(g, state);
            return;
        }
        double fresh = i < lit.length ? lit[i] : 1;
        boolean lacks = here && !plain && !finished(i) && shortBy(i) > 0, moved = here && !plain && !lacks && misplaced(i);
        // Asked for what is missing, the slots that still need something blink.
        boolean blink = call > 0 && !finished(i) && (int) (call * 7) % 2 == 0;
        int x = 0, y = stone ? 2 : 1;
        BufferedImage sprite = ui.icons.apply(id);
        if (sprite == null) Type.centre(g, Type.SMALL, Type.fit(Type.SMALL, label(id), SLOT), SLOT / 2, Type.middle(Type.SMALL, 0, SLOT),
            state == null ? Ui.SOFT : state);
        else
        {
            if (blink)
            {
                BufferedImage rim = ui.art.rim(sprite, Color.WHITE);
                if (rim != null) g.drawImage(rim, x - 1, y - 1, null);
            }
            // The game fades what is not there, like a placeholder in the bank.
            Ui.shade(g, lacks ? .5 : 1, () -> g.drawImage(sprite, x, y, null));
        }
        if (counts[i] > 1 && here) amount(g, counts[i], y);
        // A sign of its own for each, so green stays the colour of Ranged.
        if (state == Ui.GREEN) Mark.tick(g, SLOT - 11, SLOT - 9, Look.mix(Color.WHITE, Ui.GREEN, fresh));
        else if (moved) Mark.move(g, SLOT - 12, SLOT - 12);
        else if (lacks)
        {
            Mark.warn(g, 2, SLOT - 11);
            Type.draw(g, Type.SMALL, String.valueOf(shortBy(i)), 14, SLOT - 3, Ui.AMBER);
        }
        boolean paired = second.contains(id) && view.kit.swap != null;
        if (paired) Mark.style(g, view.kit.swap.attack.style, SLOT - 11, 3);
        if (view.wild && Risk.repair(id) > 0) lock(g, SLOT - 10, paired ? 14 : 2);
    }

    /** This slot should be empty and is not. */
    private static void cross(Graphics2D g, Color color)
    {
        for (int k = 0; k < 9; k++)
            for (int side = 0; side < 2; side++)
            {
                int x = side == 0 ? 13 + k : 21 - k;
                g.setColor(Color.BLACK);
                g.fillRect(x + 1, 13 + k, 2, 1);
                g.setColor(color);
                g.fillRect(x, 12 + k, 2, 1);
            }
    }

    private static void lock(Graphics2D g, int x, int y)
    {
        g.setColor(Color.BLACK);
        g.fillRect(x, y + 3, 9, 7);
        g.fillRect(x + 1, y, 7, 4);
        g.setColor(Ui.AMBER);
        g.fillRect(x + 1, y + 4, 7, 5);
        g.fillRect(x + 2, y + 1, 1, 3);
        g.fillRect(x + 6, y + 1, 1, 3);
        g.fillRect(x + 3, y + 1, 3, 1);
        g.setColor(Color.BLACK);
        g.fillRect(x + 4, y + 5, 1, 2);
    }

    /** Stack sizes the way the game writes them, in its own colours. */
    private static void amount(Graphics2D g, int count, int y)
    {
        String text = count >= 10000000 ? count / 1000000 + "M" : count >= 100000 ? count / 1000 + "K" : Integer.toString(count);
        Type.draw(g, Type.SMALL, text, 0, y + 9, count >= 10000000 ? new Color(0x00FF80) : count >= 100000 ? Color.WHITE : Color.YELLOW);
    }
}
