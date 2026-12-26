package com.feralenterprises.feralgear;

import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.AbstractAction;
import javax.swing.KeyStroke;
import com.feralenterprises.feralgear.Controls.Field;

/** Every boss as the game pictures it. Typing narrows it by name, initials or nickname. */
final class BossSheet extends Sheet
{
    private static final int COLUMNS = 3, TILE = 78, PICTURE = 50, LABEL = 18;
    private final Map<String, Tile> tiles = new LinkedHashMap<>();
    private final Map<String, String> words = new LinkedHashMap<>();
    private final Consumer<String> pick;
    private String current;
    private final List<String> recent;
    /** How many of the last bosses lead the list, or 0 while searching. */
    private int lead;
    private java.util.Set<String> kept;
    private List<String> shown = List.of();
    private int chosen = -1;
    private final Tiles grid;
    final Field query;

    BossSheet(Ui ui, String current, List<String> recent, java.util.Set<String> kept, Consumer<String> pick)
    {
        super(ui, "Choose a boss");
        this.current = current;
        this.kept = kept;
        this.recent = recent;
        this.pick = pick;
        query = new Field(ui, "Name or nickname", "", text -> filter());
        add(query);
        List<String> names = new ArrayList<>(ui.catalog.fights.keySet());
        names.sort(java.util.Comparator.comparing(BossSheet::plain));
        for (String name : names)
        {
            words.put(name, EncounterSearch.searchKey(name));
            tiles.put(name, new Tile(name));
        }
        grid = new Tiles();
        body.pad(0, 2, 8, 2).add(grid);
        query.input.addActionListener(e -> { if (chosen >= 0) pick.accept(shown.get(chosen)); });
        bind("DOWN", () -> move(COLUMNS));
        bind("UP", () -> move(-COLUMNS));
        bind("TAB", () -> move(1));
        bind("shift TAB", () -> move(-1));
        query.input.setFocusTraversalKeysEnabled(false);
        filter();
    }

    /** "The Nightmare" belongs under N. */
    private static String plain(String name)
    {
        return name.startsWith("The ") ? name.substring(4) : name;
    }

    /** What players call it, where the full name is too long for a tile. */
    static String brief(String name)
    {
        switch (name)
        {
            case "Thermonuclear smoke devil": return "Smoke devil";
            case "Crazy archaeologist": return "Crazy arch.";
            case "Deranged archaeologist": return "Deranged arch.";
            case "Grotesque Guardians": return "Grotesque Guard.";
            default: return name;
        }
    }

    private void bind(String key, Runnable action)
    {
        query.input.getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(key), key);
        query.input.getActionMap().put(key, new AbstractAction()
        {
            @Override public void actionPerformed(ActionEvent e) { action.run(); }
        });
    }

    List<String> shown()
    {
        return shown;
    }

    Tap tile(String name)
    {
        return tiles.get(name);
    }

    List<String> lines(String name)
    {
        return tiles.get(name).lines;
    }

    String chosen()
    {
        return chosen < 0 ? null : shown.get(chosen);
    }

    private void move(int by)
    {
        if (shown.isEmpty()) return;
        chosen = Math.max(0, Math.min(shown.size() - 1, chosen + by));
        scroll.reveal(tiles.get(shown.get(chosen)));
        body.repaint();
    }

    private void filter()
    {
        String key = EncounterSearch.searchKey(query.input.getText()), compact = key.replace(" ", "");
        // Exact names, initials and nicknames, then words that begin with it, then anything that contains it.
        List<String> first = new ArrayList<>(), begin = new ArrayList<>(), rest = new ArrayList<>();
        words.forEach((name, text) ->
        {
            int rank = EncounterSearch.rank(name, text, compact);
            if (rank == 0) first.add(name);
            else if (rank == 1) ((" " + text).contains(" " + key) ? begin : rest).add(name);
        });
        first.addAll(begin);
        first.addAll(rest);
        lead = 0;
        if (compact.isEmpty())
        {
            // The last few bosses are one click away at the top.
            List<String> last = new ArrayList<>(recent);
            first.removeAll(last);
            lead = last.size();
            last.addAll(first);
            shown = last;
        }
        else shown = first;
        chosen = shown.isEmpty() ? -1 : compact.isEmpty() ? Math.max(0, shown.indexOf(current)) : 0;
        // The grid itself: one row of results is as tall as another, so nothing else would tell it to lay out again.
        grid.revalidate();
        scroll.jump(0);
        repaint();
    }

    @Override void update(Session.View view)
    {
        current = view.fight.name;
        kept = view.kept;
        repaint();
    }

    @Override int fixed()
    {
        return TOP + 31;
    }

    @Override void opened()
    {
        query.input.requestFocusInWindow();
    }

    @Override public void doLayout()
    {
        super.doLayout();
        query.setBounds(Art.COLUMN + 3, TOP + 1, Art.INSIDE - 6, 24);
    }

    private static int rows(int tiles)
    {
        return (tiles + COLUMNS - 1) / COLUMNS;
    }

    private final class Tiles extends Part implements Stack.Tall
    {
        Tiles()
        {
            tiles.values().forEach(this::add);
        }

        @Override public int heightFor(int width)
        {
            return shown.isEmpty() ? 90 : lead == 0 ? rows(shown.size()) * TILE : 2 * LABEL + (rows(lead) + rows(shown.size() - lead)) * TILE;
        }

        @Override public void doLayout()
        {
            int w = getWidth();
            for (Component c : getComponents()) c.setVisible(false);
            for (int i = 0; i < shown.size(); i++)
            {
                Tile t = tiles.get(shown.get(i));
                int k = i < lead ? i : i - lead, c = k % COLUMNS, left = w * c / COLUMNS, right = w * (c + 1) / COLUMNS;
                t.setBounds(left, k / COLUMNS * TILE + (lead == 0 ? 0 : i < lead ? LABEL : 2 * LABEL + rows(lead) * TILE), right - left, TILE);
                t.setVisible(true);
            }
        }

        @Override protected void paintComponent(java.awt.Graphics graphics)
        {
            Graphics2D g = Ui.brush(graphics);
            if (lead > 0)
            {
                Type.centre(g, Type.SMALL, "Recent", getWidth() / 2, Type.middle(Type.SMALL, 0, LABEL), Ui.SOFT);
                Type.centre(g, Type.SMALL, "All the others", getWidth() / 2, Type.middle(Type.SMALL, LABEL + rows(lead) * TILE, LABEL), Ui.SOFT);
            }
            if (!shown.isEmpty())
            {
                g.dispose();
                return;
            }
            Type.centre(g, Type.PLAIN, "No boss by that name", getWidth() / 2, 40, Ui.ORANGE);
            Type.centre(g, Type.SMALL, "Try initials, or part of the name", getWidth() / 2, 56, Ui.SOFT);
            g.dispose();
        }
    }

    private final class Tile extends Tap
    {
        private final Look look;
        final List<String> lines;

        Tile(String name)
        {
            super(BossSheet.this.ui, name, () -> pick.accept(name));
            look = Look.of(name);
            hint(look.place.isEmpty() ? name : name + "\n" + look.place);
            setFocusable(false);
            List<String> wrapped = Type.wrap(Type.SMALL, brief(name), 62);
            lines = wrapped.size() <= 2 ? wrapped : List.of(wrapped.get(0), Type.fit(Type.SMALL, String.join(" ", wrapped.subList(1, wrapped.size())), 62));
        }

        @Override void draw(Graphics2D g, int w, int h)
        {
            boolean on = getText().equals(current), aimed = getText().equals(chosen()) && !query.input.getText().isEmpty();
            if (on || aimed || hot()) BossSheet.this.ui.lit(g, look -> BossSheet.this.ui.art.button(g, 0, 0, w, h, on, hot(), look));
            BufferedImage art = look.picture > 0 ? BossSheet.this.ui.art.icon(look.picture) : null;
            if (art != null) Ui.centre(g, art, 0, 2, w, PICTURE);
            else look.badge(g, (w - PICTURE) / 2, 2, PICTURE);
            // A tick on every boss with a saved loadout.
            if (kept.contains(getText()))
            {
                BufferedImage tick = BossSheet.this.ui.art.icon(Art.TICK);
                if (tick != null) g.drawImage(tick, w - 15, 3, null);
            }
            int y = Type.middle(Type.SMALL, lines.size() == 1 ? 57 : 51, 13);
            for (String line : lines)
            {
                Type.centre(g, Type.SMALL, line, w / 2, y, aimed || hot() ? Ui.WHITE : Ui.ORANGE);
                y += 11;
            }
        }
    }
}
