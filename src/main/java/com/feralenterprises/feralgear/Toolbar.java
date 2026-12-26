package com.feralenterprises.feralgear;

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** The one row under the boss: what to use, what you saved, and settings. */
final class Toolbar extends Part
{
    /** The first three are on the row. The others open from the page they belong to. */
    enum Tool
    {
        GEAR("Loadout", "The best gear you own for this boss"),
        SAVED("Saved gear", "The gear and bag you saved for this boss"),
        SETTINGS("Settings", "Attack style, goal, extras and this panel"),
        SAVE("", ""), RISK("", ""), TIPS("", "");

        final String label, hint;

        Tool(String label, String hint)
        {
            this.label = label;
            this.hint = hint;
        }

        /** The one that is red while this is open. */
        Tool tab()
        {
            return this == SAVE ? SAVED : this == RISK || this == TIPS ? SETTINGS : this;
        }
    }

    static final Tool[] TABS = {Tool.GEAR, Tool.SAVED, Tool.SETTINGS};
    static final int HEIGHT = 34;
    private static final int RAIL = 6;
    private final Ui ui;
    private final Map<Tool, Tap> taps = new EnumMap<>(Tool.class);
    private Tool open = Tool.GEAR;

    Toolbar(Ui ui, Consumer<Tool> pick)
    {
        this.ui = ui;
        for (Tool tool : TABS)
        {
            Tap tap = new Tap(ui, tool.label, () -> pick.accept(tool))
            {
                @Override void draw(Graphics2D g, int w, int h)
                {
                    ui.lit(g, look -> ui.art.button(g, 0, 0, w, h, open != null && open.tab() == tool, hot(), look));
                    java.awt.Font font = Type.width(Type.PLAIN, getText()) <= w - 6 ? Type.PLAIN : Type.SMALL;
                    Type.centre(g, font, getText(), w / 2, Type.middle(font, 0, h), hot() ? Ui.WHITE : Ui.ORANGE);
                    if (ringed()) Ui.ring(g, 3, 3, w - 6, h - 6);
                }
            };
            tap.hint(tool.hint);
            taps.put(tool, tap);
            add(tap);
        }
    }

    Tap tap(Tool tool)
    {
        return taps.get(tool);
    }

    /** Null while the list of bosses is open. */
    void open(Tool tool)
    {
        open = tool;
        taps.forEach((t, tap) -> tap.setSelected(tool != null && tool.tab() == t));
        repaint();
    }

    Tool open()
    {
        return open;
    }

    @Override public void doLayout()
    {
        List<Tap> shown = new ArrayList<>();
        for (Tap t : taps.values()) if (t.isVisible()) shown.add(t);
        int w = getWidth() - 6, n = shown.size();
        for (int i = 0; i < n; i++)
        {
            int left = 3 + (w + 2) * i / n, right = 3 + (w + 2) * (i + 1) / n - 2;
            shown.get(i).setBounds(left, RAIL + 1, right - left, HEIGHT - RAIL - 3);
        }
    }

    @Override protected void paintComponent(Graphics graphics)
    {
        Graphics2D g = Ui.brush(graphics);
        ui.lit(g, look -> ui.art.shelf(g, getWidth(), HEIGHT, look));
        g.dispose();
    }
}
