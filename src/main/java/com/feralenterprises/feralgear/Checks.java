package com.feralenterprises.feralgear;

import java.awt.Color;
import java.awt.Graphics2D;
import java.util.List;
import java.util.stream.Collectors;

/** One line that names what is not settled, at the bank as well as on the way out. A click opens all of it. */
final class Checks extends Tap implements Stack.Tall
{
    static final int HEIGHT = 20;
    private List<Check> open = List.of();
    /** Shown while there is nothing, so the line never comes and goes. */
    private String quiet = "";

    Checks(Ui ui, Runnable list)
    {
        super(ui, "Checks", list);
    }

    /** Null means that nobody has been able to look yet. */
    void show(List<Check> next)
    {
        if (next == null || next.isEmpty())
        {
            open = List.of();
            quiet = next == null ? "Not checked yet" : "Nothing else to check";
            label(quiet);
            hint("Click for tips about this boss");
            repaint();
            return;
        }
        open = next;
        String all = next.stream().map(c -> c.brief).collect(Collectors.joining("\n"));
        label(text());
        hint(all + "\nClick for the whole list");
        getAccessibleContext().setAccessibleName(Check.count(next.size()) + ". " + all.replace("\n", ". "));
        repaint();
    }

    boolean isEmpty()
    {
        return open.isEmpty();
    }

    /** The first one by name, and how many more there are. */
    String text()
    {
        return open.isEmpty() ? "" : open.get(0).brief;
    }

    @Override public int heightFor(int width)
    {
        return HEIGHT;
    }

    @Override void draw(Graphics2D g, int w, int h)
    {
        if (open.isEmpty())
        {
            Type.centre(g, Type.SMALL, quiet, w / 2, Type.middle(Type.SMALL, 0, h), hot() ? Ui.WHITE : Ui.FAINT);
            if (ringed()) Ui.ring(g, 2, 3, w - 4, h - 6);
            return;
        }
        g.setColor(new Color(0, 0, 0, hot() ? 90 : 150));
        g.fillRect(0, 1, w, h - 2);
        g.setColor(new Color(0x9A5E00));
        g.drawRect(0, 1, w - 1, h - 3);
        Mark.warn(g, 5, 5);
        String more = open.size() > 1 ? "+" + (open.size() - 1) + " more" : "";
        int end = w - 6 - Type.width(Type.SMALL, more);
        Type.draw(g, Type.SMALL, Type.fit(Type.SMALL, text(), end - 24), 19, Type.middle(Type.SMALL, 0, h), hot() ? Ui.WHITE : Ui.AMBER);
        Type.draw(g, Type.SMALL, more, end, Type.middle(Type.SMALL, 0, h), hot() ? Ui.WHITE : Ui.SOFT);
        if (ringed()) Ui.ring(g, 2, 3, w - 4, h - 6);
    }
}
