package com.feralenterprises.feralgear;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.Random;

/** The boss at home, in a window like the game's own. A newly picked boss takes a few of the player's hits. */
final class Lair extends Part
{
    static final String ACT = "Change boss";
    static final int LEAST = 104, BEST = 178, MOST = 292, EDGE = 6, BAND = 22, TOP = EDGE + BAND + EDGE;
    private static final BufferedImage SHADOW = shadow();
    private final Ui ui;
    final Tap view;
    private String name = "";
    /** The player's combat level, which decides the colour of the boss's. */
    private int own;
    private boolean browsing;

    /** Which way a boss faces at rest, a little past the words. */
    private static final double FACING = .52;
    private final Figure.Easel easel = new Figure.Easel();
    private double spin, came = -10, arrived = -10;
    private int pressed, dragged = -1;
    /** Rolled once from the plan's own accuracy and highest hit, and shown at its real speed. */
    private int[] hits = new int[0];
    private int most;
    private double begun, every, party = -10;
    private int crossX, crossY;
    private double cross = 4;
    private String notice = "";
    private double noticed;

    Lair(Ui ui, Runnable browse)
    {
        this.ui = ui;
        view = new Tap(ui, ACT, browse)
        {
            @Override void draw(Graphics2D g, int w, int h)
            {
                if (ringed()) Ui.ring(g, EDGE + 2, TOP + 2, w - 2 * EDGE - 4, h - TOP - EDGE - 4);
            }
        };
        view.getModel().addChangeListener(e -> repaint());
        view.addMouseListener(new MouseAdapter()
        {
            @Override public void mousePressed(MouseEvent e)
            {
                pressed = e.getX();
                dragged = -1;
            }

            @Override public void mouseReleased(MouseEvent e)
            {
                if (!view.isEnabled() || dragged >= 0 || !view.contains(e.getPoint())) return;
                crossX = e.getX();
                crossY = e.getY();
                // The four pictures of the game's own red click.
                ui.motion.beat("cross", 0, 4, 400, t -> { cross = t; repaint(); });
            }
        });
        view.addMouseMotionListener(new java.awt.event.MouseMotionAdapter()
        {
            @Override public void mouseDragged(MouseEvent e)
            {
                if (dragged < 0 && Math.abs(e.getX() - pressed) < 4) return;
                if (dragged < 0) dragged = pressed;
                // Turning the boss is not a click.
                view.getModel().setArmed(false);
                view.getModel().setPressed(false);
                spin += (dragged - e.getX()) * .014;
                dragged = e.getX();
                repaint();
            }
        });
        add(view);
    }

    /** How wide a boss may be. It stands to the right, clear of the words. */
    static int figure(int scene)
    {
        return Math.min(204, scene - 22);
    }

    /** The game's own shape came after the lights went on, so it fades in. */
    void arrive()
    {
        arrived = ui.motion.seconds();
        repaint();
    }

    /** Another lair is about to be shown. */
    void enter()
    {
        came = ui.motion.seconds();
    }

    /** The boss by name, seen by a player of this combat level, or by nobody yet. */
    void show(String boss, Look look, int level)
    {
        if (!boss.equals(name))
        {
            name = boss;
            spin = 0;
        }
        own = level;
        browsing = level > 0;
        view.setEnabled(browsing);
        view.getAccessibleContext().setAccessibleName(boss + ". " + ACT);
        view.getAccessibleContext().setAccessibleDescription(!browsing ? "" : (look.level > 0 ? "Level " + look.level + ". " : "") +
            (look.health > 0 ? look.health + " hitpoints. " : "") + look.place);
        repaint();
    }

    /** The colour the game gives a level, from green for the weak to red for the strong. */
    static Color threat(int own, int theirs)
    {
        int more = theirs - own;
        return new Color(more > 9 ? 0xFF0000 : more > 6 ? 0xFF3000 : more > 3 ? 0xFF7000 : more > 0 ? 0xFFB000 :
            more < -9 ? 0x00FF00 : more < -6 ? 0x40FF00 : more < -3 ? 0x80FF00 : more < 0 ? 0xC0FF00 : 0xFFFF00);
    }

    /** A few hits with this gear, ending on the highest it can do. */
    void fight(Planner.Plan plan)
    {
        most = plan == null ? 0 : (int) plan.result.max;
        if (most <= 0 || ui.motion.still())
        {
            hits = new int[0];
            return;
        }
        every = Math.max(1.2, plan.result.ticks * .6);
        Random dice = new Random();
        hits = new int[(int) Math.max(3, Math.min(6, Math.round(11 / every)))];
        for (int i = 0; i < hits.length - 1; i++)
            hits[i] = dice.nextDouble() < plan.result.accuracy ? Math.max(1, dice.nextInt(most + 1)) : 0;
        hits[hits.length - 1] = most;
        begun = ui.motion.seconds() + 1;
    }

    int[] hits()
    {
        return hits;
    }

    /** Fireworks for a trip that is ready. */
    void cheer()
    {
        party = ui.motion.seconds();
    }

    /** A short message in the game's black box. */
    void say(String words)
    {
        notice = words;
        ui.motion.beat("notice", 0, 1, 2600, t -> { noticed = t; repaint(); });
    }

    String notice()
    {
        return noticed > 0 && noticed < 1 ? notice : "";
    }

    @Override public void doLayout()
    {
        view.setBounds(0, 0, getWidth(), getHeight());
        // Everything in the picture that moves by itself.
        ui.motion.scenery(this, new Rectangle(EDGE, TOP, getWidth() - 2 * EDGE, getHeight() - TOP - EDGE));
    }

    @Override protected void paintComponent(Graphics graphics)
    {
        Graphics2D g = Ui.brush(graphics);
        int w = getWidth(), h = getHeight(), sw = w - 2 * EDGE, sh = h - TOP - EDGE;
        double turn = ui.turn();
        boolean same = ui.before().portrait.equals(ui.look().portrait);
        Graphics2D s = (Graphics2D) g.create(EDGE, TOP, sw, sh);
        if (turn >= 1) scene(s, ui.look(), sw, sh, 0, true);
        else
        {
            // The same boss in another light only changes colour. Another one walks on and pushes it out.
            scene(s, ui.before(), sw, sh, same ? 0 : 1, false);
            if (same) Ui.shade(s, turn, () -> scene(s, ui.look(), sw, sh, 0, false));
            else
            {
                Ui.shade(s, turn, () -> ui.look().scenery(s, sw, sh));
                cast(s, ui.before(), sw, sh, -turn);
                cast(s, ui.look(), sw, sh, 1 - turn);
            }
        }
        s.dispose();

        ui.lit(g, look -> ui.art.window(g, w, h, BAND, look));
        Type.centre(g, Type.BOLD, Type.fit(Type.BOLD, name, w - 24), w / 2, Type.middle(Type.BOLD, EDGE, BAND), Ui.ORANGE);
        if (browsing) Ui.centre(g, ui.art.icon(Art.GLASS), w - EDGE - 22, EDGE, 20, BAND);
        words(g, h, ui.look());
        Ui.centre(g, cross < 4 ? ui.art.icon(Art.CROSS + (int) cross) : null, crossX - 8, crossY - 8, 16, 16);
        g.dispose();
    }

    private void words(Graphics2D g, int h, Look look)
    {
        int x = EDGE + 5, y = Type.middle(Type.PLAIN, TOP + 3, 14);
        String said = notice();
        if (!said.isEmpty())
        {
            int wide = Type.width(Type.PLAIN, said) + 11;
            g.setColor(Color.BLACK);
            g.fillRect(x - 1, TOP + 4, wide, 19);
            g.setColor(Color.WHITE);
            g.drawRect(x - 1, TOP + 4, wide - 1, 18);
            Type.draw(g, Type.PLAIN, said, x + 4, Type.middle(Type.PLAIN, TOP + 4, 19), Color.WHITE);
        }
        else if (browsing && view.hot())
        {
            // The way the game says what a click will do.
            Type.draw(g, Type.PLAIN, "Change", x, y, Color.WHITE);
            Type.draw(g, Type.PLAIN, "boss", x + Type.width(Type.PLAIN, "Change "), y, Ui.YELLOW);
            if (ui.figure(ui.look()) != null) Type.draw(g, Type.SMALL, "Drag to turn it", x, y + 13, Ui.SOFT);
        }
        else if (browsing)
        {
            // Red on a red cave is hard to read, so it gets a dark ground.
            if (look.level > 0) plate(g, x, "Level " + look.level);
            if (look.level > 0) Type.draw(g, Type.PLAIN, "Level " + look.level, x, y, threat(own, look.level));
            if (look.health > 0) Type.draw(g, Type.SMALL, String.format(java.util.Locale.ROOT, "%,d HP", look.health), x, y + 13, Ui.SOFT);
        }
        if (!browsing) return;
        // What a click does is written on the picture, not only under the pointer.
        boolean hot = view.hot();
        int wide = Type.width(Type.PLAIN, ACT) + 10, left = getWidth() - EDGE - wide - 2, top = h - EDGE - 20;
        g.setColor(new Color(0, 0, 0, 170));
        g.fillRect(left, top, wide, 17);
        g.setColor(hot ? Ui.YELLOW : new Color(150, 130, 90));
        g.drawRect(left, top, wide - 1, 16);
        Type.draw(g, Type.PLAIN, ACT, left + 5, Type.middle(Type.PLAIN, top, 17), hot ? Color.WHITE : Ui.YELLOW);
        java.awt.Font font = Type.width(Type.PLAIN, look.place) <= left - x - 4 ? Type.PLAIN : Type.SMALL;
        Type.draw(g, font, Type.fit(font, look.place, left - x - 4), x, h - EDGE - 5, Color.WHITE);
    }

    private static void plate(Graphics2D g, int x, String words)
    {
        g.setColor(new Color(0, 0, 0, 150));
        g.fillRect(x - 3, TOP + 2, Type.width(Type.PLAIN, words) + 6, 16);
    }

    private void scene(Graphics2D g, Look look, int w, int h, double away, boolean settled)
    {
        double time = ui.motion.seconds();
        look.scenery(g, w, h);
        if (away != 0) return;
        Air.paint(g, look, w, h, time, true);
        Rectangle at = stand(g, look, w, h, time);
        Air.paint(g, look, w, h, time, false);
        if (settled) blows(g, at, time - begun);
        double cheer = time - party;
        if (cheer >= 0 && cheer < 2.4) Air.cheer(g, w, h, cheer);
    }

    /** One boss on its way in or out. */
    private void cast(Graphics2D g, Look look, int w, int h, double away)
    {
        Graphics2D c = (Graphics2D) g.create();
        c.translate((int) Math.round(away * w), 0);
        stand(c, look, w, h, ui.motion.seconds());
        c.dispose();
    }

    private Rectangle stand(Graphics2D g, Look look, int w, int h, double time)
    {
        Figure figure = ui.figure(look);
        if (figure == null && ui.sculpting(look) && time - came < 1.2) return new Rectangle(w - 120, h - 100, 90, 90);
        if (figure == null) return paint(g, look, w, h, time);
        Rectangle box = new Rectangle(w - 8 - figure(w), 12, figure(w), h - 19);
        // Swaying a little shows that it is really there, even when it stands still.
        double sway = ui.motion.still() ? 0 : .09 * Math.sin(time * .42);
        int s = Look.scale(g);
        Rectangle fine = new Rectangle(box.x * s, box.y * s, box.width * s, box.height * s);
        BufferedImage picture;
        try
        {
            picture = figure.draw(easel, w * s, h * s, fine, time, FACING, FACING + spin + sway);
        }
        catch (RuntimeException odd)
        {
            // A game update can bring a shape that this does not know how to draw.
            ui.drop(look);
            org.slf4j.LoggerFactory.getLogger(Lair.class).debug("Feral Gear could not draw {}", look.name, odd);
            return paint(g, look, w, h, time);
        }
        box.setBounds(fine.x / s, fine.y / s, fine.width / s, fine.height / s);
        g.drawImage(SHADOW, box.x - 4, h - 17, box.width + 8, 16, null);
        double here = ui.motion.still() ? 1 : Math.min(1, .2 + (time - arrived) / .3);
        Ui.shade(g, here, () -> g.drawImage(picture, 0, 0, w, h, null));
        return box;
    }

    /** The painted portrait, for a boss the game has not shown yet. */
    private Rectangle paint(Graphics2D g, Look look, int w, int h, double time)
    {
        // A slow breath, one and a half percent taller.
        double breath = ui.motion.still() ? 0 : .015 * Motion.wave(time, 4.6);
        int wide = Math.min(180, w - 50), x = w - 8 - wide, foot = h - 7;
        Graphics2D p = (Graphics2D) g.create();
        p.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        Rectangle at = look.figure(nothing(p), x, 16, wide, h - 23);
        p.drawImage(SHADOW, at.x - 6, foot - 8, at.width + 12, 15, null);
        p.translate(0, foot);
        p.scale(1, 1 + breath);
        p.translate(0, -foot);
        look.figure(p, x, 16, wide, h - 23);
        p.dispose();
        return at;
    }

    /** The same scale with nothing to draw on, to measure a figure before its shadow is laid. */
    private static Graphics2D nothing(Graphics2D like)
    {
        Graphics2D g = (Graphics2D) like.create();
        g.setClip(0, 0, 0, 0);
        return g;
    }

    private void blows(Graphics2D g, Rectangle at, double time)
    {
        if (hits.length == 0 || time < 0) return;
        int i = (int) (time / every), dealt = 0;
        for (int k = 0; k <= Math.min(i, hits.length - 1); k++) dealt += hits[k];
        int x = at.x + at.width / 2, y = at.y + at.height * 2 / 5, health = ui.look().health;
        if (health > 0 && time < hits.length * every + 1.5)
        {
            BufferedImage full = ui.art.icon(Art.HEALTH), lost = ui.art.icon(Art.HURT);
            int left = (int) Math.ceil(60 * Math.max(0, 1 - dealt / (double) health)), top = Math.max(4, at.y - 9);
            if (full != null && lost != null)
            {
                g.drawImage(lost, x - 30, top, null);
                g.drawImage(full, x - 30, top, x - 30 + left, top + 5, 0, 0, left, 5, null);
            }
        }
        if (i >= hits.length || time - i * every > 1.2) return;
        BufferedImage splat = ui.art.icon(hits[i] == 0 ? Art.MISS : hits[i] == most ? Art.MOST : Art.HIT);
        if (splat == null) return;
        g.drawImage(splat, x - 12, y - 12, null);
        Type.centre(g, Type.SMALL, String.valueOf(hits[i]), x, Type.middle(Type.SMALL, y - 12, 23), Color.WHITE);
    }

    private static BufferedImage shadow()
    {
        BufferedImage out = new BufferedImage(120, 30, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.scale(1, .25);
        g.setPaint(new RadialGradientPaint(60, 60, 60, new float[]{0, .55f, 1},
            new Color[]{new Color(0, 0, 0, 150), new Color(0, 0, 0, 90), new Color(0, 0, 0, 0)}));
        g.fillRect(0, 0, 120, 120);
        g.dispose();
        return out;
    }
}
