package com.feralenterprises.feralgear;

import java.awt.Color;
import java.awt.Graphics2D;

/** What to do next, on the game's own progress bar. It fills as the trip comes together. */
final class NextCard extends Tap implements Stack.Tall
{
    private static final int BAR = 23;
    private NextStep step;
    private double share;
    /** It was ready before, and nothing has come undone since. */
    private boolean cheered;
    /** Called when the last thing for a trip falls into place. */
    Runnable ready = () -> {};

    NextCard(Ui ui, java.util.function.Consumer<NextStep.Kind> open)
    {
        super(ui, "Next", null);
        addActionListener(e -> { if (step != null) open.accept(step.kind); });
    }

    NextStep step()
    {
        return step;
    }

    /** The step to show, and how old the look into the bank is that it relies on. */
    void update(NextStep next, boolean fresh, String seen)
    {
        step = next;
        label(next.title);
        String tip = tip(next.kind);
        if (!next.places.isEmpty()) tip = next.places + "\n" + tip;
        hint(seen.isEmpty() ? tip : tip == null ? seen : tip + "\n" + seen);
        getAccessibleContext().setAccessibleDescription(next.detail);
        ui.motion.run(this, fresh ? 0 : share, next.done, 420, t -> { share = t; repaint(); });
        // Another boss that is ready already is no news, and neither is one that was only being looked at again.
        boolean done = next.kind == NextStep.Kind.READY;
        if (done && !cheered && !fresh) ready.run();
        if (done || fresh || next.kind != NextStep.Kind.WAIT) cheered = done;
    }

    private static String tip(NextStep.Kind kind)
    {
        switch (kind)
        {
            case CHECK: return "Click for the whole list";
            case READY: case WAIT: return null;
            default: return "Click to see which ones";
        }
    }

    private Color tone()
    {
        switch (step.kind)
        {
            case FULL: case CHECK: return Ui.AMBER;
            default: return Color.WHITE;
        }
    }

    @Override public int heightFor(int width)
    {
        return BAR + 15;
    }

    @Override void draw(Graphics2D g, int w, int h)
    {
        if (step == null) return;
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, w, BAR);
        ui.art.progress(g, 1, 1, w - 2, BAR - 2, share);
        if (step.kind == NextStep.Kind.CHECK)
        {
            // Green is for a trip with nothing left.
            g.setColor(new Color(74, 44, 0, 225));
            g.fillRect(1, 1, w - 2, BAR - 2);
        }
        if (hot())
        {
            g.setColor(new Color(255, 255, 255, 34));
            g.fillRect(1, 1, w - 2, BAR - 2);
        }
        Type.centre(g, Type.PLAIN, Type.fit(Type.PLAIN, step.title, w - 8), w / 2, Type.middle(Type.PLAIN, 0, BAR), tone());
        Type.centre(g, Type.SMALL, Type.fit(Type.SMALL, step.detail, w), w / 2, Type.middle(Type.SMALL, BAR + 1, 14), Ui.SOFT);
        if (ringed()) Ui.ring(g, 0, 0, w, BAR);
    }
}
