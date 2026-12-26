package com.feralenterprises.feralgear;

import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.JComponent;

/** One scrolling column between the stone pillars. The game's own scrollbar sits on the right pillar, and only when there is more to see. */
final class Scroller extends Part
{
    private static final int BAR = 16, STEP = 45;
    private final Ui ui;
    private final JComponent content;
    private double at, goal;
    private int grab = -1;
    /** Room kept free at the edges when something is brought into view. */
    int above = 6, below = 6;

    Scroller(Ui ui, JComponent content)
    {
        this.ui = ui;
        this.content = content;
        add(content);
        addMouseWheelListener(this::wheel);
        MouseAdapter bar = new MouseAdapter()
        {
            @Override public void mousePressed(MouseEvent e)
            {
                if (limit() == 0 || e.getX() < left()) return;
                int y = e.getY(), h = getHeight();
                if (y < BAR) glide(goal - STEP);
                else if (y >= h - BAR) glide(goal + STEP);
                else
                {
                    grab = y >= BAR + thumb() && y < BAR + thumb() + length() ? y - BAR - thumb() : length() / 2;
                    mouseDragged(e);
                }
            }

            @Override public void mouseDragged(MouseEvent e)
            {
                if (grab >= 0) jump((e.getY() - grab - BAR) * limit() / (double) Math.max(1, groove() - length()));
            }

            @Override public void mouseReleased(MouseEvent e)
            {
                grab = -1;
            }
        };
        addMouseListener(bar);
        addMouseMotionListener(bar);
    }

    void wheel(java.awt.event.MouseWheelEvent e)
    {
        if (limit() > 0) glide(goal + e.getPreciseWheelRotation() * STEP * Math.max(1, e.getScrollAmount()) / 3.0);
    }

    /** Told whenever something else has come into sight. */
    Runnable moved = () -> {};

    private int left()
    {
        return getWidth() - Art.COLUMN + 5;
    }

    private int groove()
    {
        return Math.max(1, getHeight() - 2 * BAR);
    }

    private int length()
    {
        return Math.max(20, groove() * getHeight() / Math.max(1, content.getHeight()));
    }

    private int thumb()
    {
        return limit() == 0 ? 0 : (int) Math.round((groove() - length()) * at / limit());
    }

    int limit()
    {
        return Math.max(0, content.getHeight() - getHeight());
    }

    int offset()
    {
        return (int) Math.round(at);
    }

    void jump(double to)
    {
        ui.motion.stop(this);
        goal = Math.max(0, Math.min(limit(), to));
        move(goal);
    }

    void glide(double to)
    {
        double next = Math.max(0, Math.min(limit(), to));
        if (next == goal && !ui.motion.busy(this)) return;
        goal = next;
        ui.motion.run(this, at, goal, Motion.QUICK, this::move);
    }

    private void move(double to)
    {
        at = to;
        content.setLocation(Art.COLUMN, -offset());
        moved.run();
        repaint();
    }

    @Override public void doLayout()
    {
        int wide = Math.max(0, getWidth() - 2 * Art.COLUMN), h = Stack.height(content, wide);
        // The handle shows how much there is, so it changes with it.
        if (h != content.getHeight()) repaint();
        content.setSize(wide, h);
        double kept = Math.max(0, Math.min(limit(), at));
        if (kept != at || goal > limit())
        {
            goal = Math.min(goal, limit());
            at = kept;
            ui.motion.stop(this);
        }
        content.setLocation(Art.COLUMN, -offset());
        moved.run();
    }

    /** Bring a part of the content into view, clear of the edges. */
    void reveal(Component part)
    {
        scrollRectToVisible(javax.swing.SwingUtilities.convertRectangle(part.getParent(), part.getBounds(), this));
    }

    /** Children report in this component's space, which already moved by the offset. */
    @Override public void scrollRectToVisible(Rectangle r)
    {
        if (r.y < above) glide(at + r.y - above);
        else if (r.y + r.height > getHeight() - below) glide(at + r.y + r.height - getHeight() + below);
    }

    @Override protected void paintComponent(Graphics graphics)
    {
        if (limit() == 0) return;
        Graphics2D g = Ui.brush(graphics);
        ui.art.scrollbar(g, left(), 0, getHeight(), thumb(), length());
        g.dispose();
    }

    /** What scrolls past an edge goes behind the stone instead of being cut. */
    @Override protected void paintChildren(Graphics graphics)
    {
        super.paintChildren(graphics);
        if (limit() == 0) return;
        Graphics2D g = Ui.brush(graphics);
        for (int i = 0; i < 6; i++)
        {
            g.setColor(new java.awt.Color(0, 0, 0, 120 - 20 * i));
            if (offset() > 0) g.fillRect(Art.COLUMN, i, Art.INSIDE, 1);
            if (offset() < limit()) g.fillRect(Art.COLUMN, getHeight() - 1 - i, Art.INSIDE, 1);
        }
        g.dispose();
    }
}
