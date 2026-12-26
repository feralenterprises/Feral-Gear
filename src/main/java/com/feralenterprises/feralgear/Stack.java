package com.feralenterprises.feralgear;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.LayoutManager;

/** Full-width rows, one under another. A row may need a different height at a different width. */
final class Stack implements LayoutManager
{
    interface Tall
    {
        int heightFor(int width);
    }

    private final int gap;

    Stack(int gap)
    {
        this.gap = gap;
    }

    static int height(Component c, int width)
    {
        return c instanceof Tall ? ((Tall) c).heightFor(width) : c.getPreferredSize().height;
    }

    int heightFor(Container parent, int width)
    {
        Insets in = parent.getInsets();
        int inner = width - in.left - in.right, total = 0, shown = 0;
        for (Component c : parent.getComponents())
        {
            if (!c.isVisible()) continue;
            total += height(c, inner);
            shown++;
        }
        return total + Math.max(0, shown - 1) * gap + in.top + in.bottom;
    }

    @Override public void layoutContainer(Container parent)
    {
        Insets in = parent.getInsets();
        int w = parent.getWidth() - in.left - in.right, y = in.top;
        for (Component c : parent.getComponents())
        {
            if (!c.isVisible()) continue;
            int h = height(c, w);
            c.setBounds(in.left, y, w, h);
            y += h + gap;
        }
    }

    @Override public Dimension preferredLayoutSize(Container parent)
    {
        int w = parent.getWidth() > 0 ? parent.getWidth() : 242;
        return new Dimension(w, heightFor(parent, w));
    }

    @Override public Dimension minimumLayoutSize(Container parent)
    {
        return preferredLayoutSize(parent);
    }

    @Override public void addLayoutComponent(String name, Component comp) {}

    @Override public void removeLayoutComponent(Component comp) {}
}
