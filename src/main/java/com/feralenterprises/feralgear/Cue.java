package com.feralenterprises.feralgear;

import java.awt.Color;
import java.awt.Graphics2D;

/** The Pre-Pot drinks are further down than the window reaches. A click brings them up. */
final class Cue extends Tap
{
    static final int HEIGHT = 23;

    Cue(Ui ui, Runnable go)
    {
        super(ui, "Pre-Pot", go);
        hint("Show what to drink before you go");
        setVisible(false);
    }

    void show(int drinks)
    {
        label("Pre-Pot: " + drinks + (drinks == 1 ? " drink" : " drinks"));
    }

    @Override void draw(Graphics2D g, int w, int h)
    {
        ui.lit(g, look -> ui.art.button(g, 0, 0, w, h - 1, false, hot(), look));
        Color ink = hot() ? Ui.WHITE : Ui.ORANGE;
        int wide = Type.width(Type.PLAIN, getText()), x = (w - wide - 14) / 2;
        Type.draw(g, Type.PLAIN, getText(), x, Type.middle(Type.PLAIN, 0, h - 1), ink);
        for (int pass = 1; pass >= 0; pass--)
        {
            g.setColor(pass == 1 ? Color.BLACK : ink);
            for (int i = 0; i < 4; i++) g.fillRect(x + wide + 6 + i + pass, 9 + i + pass, 8 - 2 * i, 1);
        }
        if (ringed()) Ui.ring(g, 3, 3, w - 6, h - 7);
    }
}
