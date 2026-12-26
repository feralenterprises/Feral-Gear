package com.feralenterprises.feralgear;

import java.awt.Graphics;
import java.awt.Graphics2D;
import com.feralenterprises.feralgear.Controls.Column;

/** What one tab shows between the pillars. */
abstract class Sheet extends Part
{
    static final int TOP = 32;
    final Ui ui;
    final String title;
    final Column body = new Column(0).pad(0, 3, 10, 3);
    final Scroller scroll;

    Sheet(Ui ui, String title)
    {
        this.ui = ui;
        this.title = title;
        scroll = new Scroller(ui, body);
        add(scroll);
        getAccessibleContext().setAccessibleName(title);
    }

    /** Refresh from the session without rebuilding what the player is touching. */
    abstract void update(Session.View view);

    /** Where the part that scrolls begins. */
    int fixed()
    {
        return TOP;
    }

    void opened() {}

    @Override public void doLayout()
    {
        scroll.setBounds(0, fixed(), getWidth(), Math.max(0, getHeight() - fixed()));
    }

    @Override protected void paintComponent(Graphics graphics)
    {
        Graphics2D g = Ui.brush(graphics);
        Type.centre(g, Type.BOLD, title, getWidth() / 2, Type.middle(Type.BOLD, 6, 20), Ui.ORANGE);
        Ui.groove(g, Art.COLUMN + 6, 27, Art.INSIDE - 12);
        g.dispose();
    }
}
