package com.feralenterprises.feralgear;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** The few controls every tab is built from: the game's stone buttons, tick boxes and lines of text. */
final class Controls
{
    private Controls() {}

    /** Transparent holder that stacks its rows. */
    static class Column extends Part implements Stack.Tall
    {
        private final Stack stack;

        Column(int gap)
        {
            stack = new Stack(gap);
            setLayout(stack);
        }

        Column pad(int top, int left, int bottom, int right)
        {
            setBorder(new EmptyBorder(top, left, bottom, right));
            return this;
        }

        Column with(Component... rows)
        {
            for (Component row : rows) if (row != null) add(row);
            return this;
        }

        @Override public int heightFor(int width)
        {
            return stack.heightFor(this, width);
        }
    }

    /** Wrapped text. */
    static final class Words extends Part implements Stack.Tall
    {
        enum Tone
        {
            TITLE(Ui.ORANGE), TEXT(Ui.WHITE), SOFT(Ui.SOFT), FAINT(Ui.FAINT), WARN(Ui.AMBER), GOOD(Ui.GREEN), BAD(Ui.RED);

            final Color color;

            Tone(Color color)
            {
                this.color = color;
            }
        }

        final String text;
        private final Ui ui;
        private final Font font;
        private final Tone tone;
        private final int icon;
        private boolean centred;

        Words(Ui ui, String text, Font font, Tone tone)
        {
            this(ui, text, font, tone, 0);
        }

        /** With a small picture from the game in front of the first line. */
        Words(Ui ui, String text, Font font, Tone tone, int icon)
        {
            this.ui = ui;
            this.text = text;
            this.font = font;
            this.tone = tone;
            this.icon = icon;
            getAccessibleContext().setAccessibleName(text);
        }

        Words pad(int top, int side, int bottom)
        {
            setBorder(new EmptyBorder(top, side, bottom, side));
            return this;
        }

        Words centred()
        {
            centred = true;
            return this;
        }

        List<String> lines(int width)
        {
            Insets in = getInsets();
            return Type.wrap(font, text, width - in.left - in.right - (icon == 0 ? 0 : 20));
        }

        @Override public int heightFor(int width)
        {
            Insets in = getInsets();
            return in.top + in.bottom + Math.max(icon == 0 ? 0 : 16, lines(width).size() * Type.leading(font));
        }

        @Override protected void paintComponent(Graphics graphics)
        {
            Graphics2D g = Ui.brush(graphics);
            Insets in = getInsets();
            int lead = Type.leading(font), y = in.top, x = in.left;
            if (icon != 0)
            {
                Ui.centre(g, ui.art.icon(icon), x, y - 1, 16, 16);
                x += 20;
            }
            for (String line : lines(getWidth()))
            {
                int base = Type.middle(font, y, lead);
                if (centred) Type.centre(g, font, line, getWidth() / 2, base, tone.color);
                else Type.draw(g, font, line, x, base, tone.color);
                y += lead;
            }
            g.dispose();
        }
    }

    /** An orange heading with a line cut into the stone on both sides. */
    static final class Heading extends Part implements Stack.Tall
    {
        final String text;

        Heading(String text)
        {
            this.text = text;
            getAccessibleContext().setAccessibleName(text);
        }

        @Override public int heightFor(int width)
        {
            return 24;
        }

        @Override protected void paintComponent(Graphics graphics)
        {
            Graphics2D g = Ui.brush(graphics);
            int w = getWidth(), wide = Type.width(Type.BOLD, text), left = (w - wide) / 2 - 7;
            Ui.groove(g, 2, 14, left - 2);
            Ui.groove(g, w - left, 14, left - 2);
            Type.centre(g, Type.BOLD, text, w / 2, Type.middle(Type.BOLD, 4, 20), Ui.ORANGE);
            g.dispose();
        }
    }

    /** An explanation below a control. */
    static Words caption(Ui ui, String text)
    {
        return new Words(ui, text, Type.SMALL, Words.Tone.SOFT).pad(3, 4, 4).centred();
    }

    /** Pick one of a few stone buttons. The chosen one is red. */
    static final class Segments extends Part implements Stack.Tall
    {
        private final Ui ui;
        private final int height, columns;
        final List<Tap> parts = new ArrayList<>();
        private int chosen;
        private final int[] icons;
        /** A second, smaller line under each label. */
        private List<String> notes = List.of();
        /** What each part stands for in the colours of the attack styles, as a line along its foot and in its note. */
        private Catalog.Style[] styles;

        Segments(Ui ui, String group, int height, int chosen, IntConsumer pick, String... labels)
        {
            this(ui, group, height, chosen, pick, null, labels.length, labels);
        }

        Segments(Ui ui, String group, int height, int chosen, IntConsumer pick, int[] icons, int columns, String... labels)
        {
            this.ui = ui;
            this.height = height;
            this.chosen = chosen;
            this.icons = icons;
            this.columns = columns;
            getAccessibleContext().setAccessibleName(group);
            for (int i = 0; i < labels.length; i++)
            {
                int index = i;
                Tap part = new Tap(ui, labels[i], () ->
                {
                    if (this.chosen == index) return;
                    choose(index);
                    pick.accept(index);
                })
                {
                    @Override void draw(Graphics2D g, int w, int h) { slab(g, this, index, w, h); }
                };
                parts.add(part);
                add(part);
            }
            mark();
        }

        private void slab(Graphics2D g, Tap part, int i, int w, int h)
        {
            boolean on = i == chosen;
            ui.lit(g, look -> ui.art.button(g, 0, 0, w, h, on, part.hot(), look));
            BufferedImage icon = icons == null ? null : ui.art.icon(icons[i]);
            int left = icons == null ? 0 : 27, room = w - left - (icons == null ? 8 : 4);
            if (icon != null) Ui.centre(g, icon, 5, 0, 26, h);
            if (styles != null)
            {
                g.setColor(Color.BLACK);
                g.fillRect(4, h - 5, w - 8, 3);
                g.setColor(Ui.style(styles[i]));
                g.fillRect(4, h - 5, w - 8, 2);
            }
            Font font = Type.width(Type.PLAIN, part.getText()) <= room ? Type.PLAIN : Type.SMALL;
            Color tone = part.hot() ? Ui.WHITE : Ui.ORANGE;
            boolean noted = i < notes.size() && !notes.get(i).isEmpty();
            int x = left + (w - left) / 2, y = noted ? Type.middle(font, 0, h / 2 + 3) : Type.middle(font, 0, h);
            Type.centre(g, font, Type.fit(font, part.getText(), room), x, y, tone);
            if (noted) Type.centre(g, Type.SMALL, notes.get(i), x, Type.middle(Type.SMALL, h / 2 - (styles == null ? 0 : 3), h / 2 - 1), styles == null ? Ui.YELLOW : Ui.style(styles[i]));
            if (part.ringed()) Ui.ring(g, 3, 3, w - 6, h - 6);
        }

        private void mark()
        {
            for (int i = 0; i < parts.size(); i++)
            {
                parts.get(i).setSelected(i == chosen);
                parts.get(i).getAccessibleContext().setAccessibleDescription(i == chosen ? "Selected" : parts.get(i).getToolTipText());
            }
        }

        int chosen()
        {
            return chosen;
        }

        void styles(Catalog.Style... of)
        {
            styles = of;
            repaint();
        }

        void notes(List<String> lines)
        {
            if (notes.equals(lines)) return;
            notes = lines;
            repaint();
        }

        List<String> notes()
        {
            return notes;
        }

        /** Used for a click and when the session answers with something else. */
        void choose(int index)
        {
            if (index == chosen) return;
            chosen = index;
            mark();
            repaint();
        }

        private int rows()
        {
            return (parts.size() + columns - 1) / columns;
        }

        @Override public int heightFor(int width)
        {
            return rows() * (height + 2) - 2;
        }

        @Override public Dimension getPreferredSize()
        {
            return new Dimension(186, heightFor(186));
        }

        @Override public void doLayout()
        {
            int w = getWidth();
            for (int i = 0; i < parts.size(); i++)
            {
                int c = i % columns, left = (w + 2) * c / columns, right = (w + 2) * (c + 1) / columns - 2;
                parts.get(i).setBounds(left, i / columns * (height + 2), right - left, height);
            }
        }
    }

    /** One line of a tab: a tick box, a door to another tab, or something to do. */
    static final class Row extends Tap implements Stack.Tall
    {
        private String under, value = "";
        private final boolean toggles, opens;
        private boolean on;

        private Row(Ui ui, String title, String under, boolean toggles, boolean opens, boolean on, Runnable click)
        {
            super(ui, title, null);
            this.under = under;
            this.toggles = toggles;
            this.opens = opens;
            this.on = on;
            describe();
            addActionListener(e ->
            {
                if (toggles) set(!this.on);
                click.run();
            });
        }

        static Row toggle(Ui ui, String title, String under, boolean on, Runnable click)
        {
            return new Row(ui, title, under, true, false, on, click);
        }

        static Row open(Ui ui, String title, String value, Runnable click)
        {
            Row row = new Row(ui, title, "", false, true, false, click);
            row.value = value;
            row.describe();
            return row;
        }

        static Row act(Ui ui, String title, String under, Runnable click)
        {
            return new Row(ui, title, under, false, false, false, click);
        }

        boolean on()
        {
            return on;
        }

        void set(boolean next)
        {
            if (on == next) return;
            on = next;
            describe();
            repaint();
        }

        void say(String line)
        {
            if (line.equals(under)) return;
            under = line;
            describe();
            revalidate();
            repaint();
        }

        void value(String text)
        {
            value = text;
            describe();
            repaint();
        }

        private void describe()
        {
            setSelected(on);
            getAccessibleContext().setAccessibleDescription((toggles ? on ? "On. " : "Off. " : value.isEmpty() ? "" : value + ". ") + under);
        }

        private int inset()
        {
            return toggles ? 26 : 4;
        }

        private List<String> title(int width)
        {
            return Type.wrap(Type.PLAIN, getText(), width - inset() - 6 - (opens ? Type.width(Type.PLAIN, value) + 22 : 0));
        }

        private List<String> below(int width)
        {
            return under.isEmpty() ? List.of() : Type.wrap(Type.SMALL, under, width - inset() - 6);
        }

        @Override public int heightFor(int width)
        {
            return Math.max(toggles ? 24 : 20, 6 + title(width).size() * 15 + below(width).size() * 13);
        }

        @Override void draw(Graphics2D g, int w, int h)
        {
            List<String> title = title(w), lines = below(w);
            int tall = title.size() * 15 + lines.size() * 13, y = (h - tall) / 2;
            if (hot())
            {
                g.setColor(new Color(255, 255, 255, 18));
                g.fillRect(0, 0, w, h);
            }
            if (toggles) ui.art.box(g, 3, Math.max(3, y - 1), on);
            Color tone = hot() ? Ui.WHITE : Ui.ORANGE;
            for (String line : title)
            {
                Type.draw(g, Type.PLAIN, line, inset(), Type.middle(Type.PLAIN, y, 15), tone);
                y += 15;
            }
            for (String line : lines)
            {
                Type.draw(g, Type.SMALL, line, inset(), Type.middle(Type.SMALL, y, 13), Ui.SOFT);
                y += 13;
            }
            if (opens)
            {
                int base = Type.middle(Type.PLAIN, 0, h);
                Type.right(g, Type.PLAIN, ">", w - 5, base, tone);
                Type.right(g, Type.PLAIN, value, w - 18, base, Ui.YELLOW);
            }
            if (ringed()) Ui.ring(g, 0, 0, w, h);
        }
    }

    /** A stone button as wide as the tab. The one that keeps something is green and the one that ends something is red, as in a trade. */
    static final class Capsule extends Tap implements Stack.Tall
    {
        enum Kind { MAIN, PLAIN, DANGER }
        private final Kind kind;

        Capsule(Ui ui, String text, Kind kind, Runnable click)
        {
            super(ui, text, click);
            this.kind = kind;
            setPreferredSize(new Dimension(180, 28));
        }

        @Override public int heightFor(int width)
        {
            return 28;
        }

        @Override void draw(Graphics2D g, int w, int h)
        {
            ui.lit(g, look -> ui.art.button(g, 0, 0, w, h, false, hot(), look));
            Color tone = hot() ? Ui.WHITE : kind == Kind.MAIN ? Ui.GREEN : kind == Kind.DANGER ? Ui.RED : Ui.ORANGE;
            Font font = Type.width(Type.PLAIN, getText()) <= w - 12 ? Type.PLAIN : Type.SMALL;
            Type.centre(g, font, Type.fit(font, getText(), w - 12), w / 2, Type.middle(font, 0, h), tone);
            if (ringed()) Ui.ring(g, 3, 3, w - 6, h - 6);
        }
    }

    /** A line to type in, with the game's magnifying glass and its asterisk for a cursor. */
    static final class Field extends Part implements Stack.Tall
    {
        final JTextField input;
        private final Ui ui;
        private final Tap clear;

        Field(Ui shared, String hint, String text, Consumer<String> changed)
        {
            ui = shared;
            input = new JTextField(text)
            {
                @Override protected void paintComponent(Graphics graphics)
                {
                    Graphics2D g = Ui.brush(graphics);
                    int y = Type.middle(Type.PLAIN, 0, getHeight());
                    if (getText().isEmpty())
                    {
                        Type.draw(g, Type.PLAIN, isFocusOwner() ? "*" : "", 0, y, Ui.YELLOW);
                        Type.draw(g, Type.PLAIN, hint, isFocusOwner() ? 9 : 0, y, Ui.FAINT);
                    }
                    else
                    {
                        String shown = getText();
                        while (shown.length() > 1 && Type.width(Type.PLAIN, shown + "*") > getWidth()) shown = shown.substring(1);
                        Type.draw(g, Type.PLAIN, shown, 0, y, Ui.WHITE);
                        if (isFocusOwner()) Type.draw(g, Type.PLAIN, "*", Type.width(Type.PLAIN, shown) + 1, y, Ui.YELLOW);
                    }
                    g.dispose();
                }
            };
            input.setOpaque(false);
            input.setBorder(new EmptyBorder(0, 0, 0, 0));
            input.setFont(Type.PLAIN);
            input.getCaret().setBlinkRate(0);
            input.getCaret().setVisible(false);
            input.getAccessibleContext().setAccessibleName(hint);
            input.addCaretListener(e ->
            {
                // The line is typed at its end, like every other line in the game.
                int end = input.getText().length();
                if (e.getDot() != end || e.getMark() != end) javax.swing.SwingUtilities.invokeLater(() -> input.setCaretPosition(input.getText().length()));
            });
            input.addFocusListener(new java.awt.event.FocusAdapter()
            {
                @Override public void focusGained(java.awt.event.FocusEvent e) { repaint(); }
                @Override public void focusLost(java.awt.event.FocusEvent e) { repaint(); }
            });
            clear = new Tap(ui, "Clear", () -> { input.setText(""); input.requestFocusInWindow(); })
            {
                @Override void draw(Graphics2D g, int w, int h)
                {
                    Type.centre(g, Type.PLAIN, "x", w / 2, Type.middle(Type.PLAIN, 0, h) - 1, hot() ? Ui.WHITE : Ui.ORANGE);
                }
            };
            clear.setVisible(!text.isEmpty());
            add(input);
            add(clear);
            input.getDocument().addDocumentListener(new DocumentListener()
            {
                private void edit()
                {
                    clear.setVisible(!input.getText().isEmpty());
                    repaint();
                    changed.accept(input.getText());
                }

                @Override public void insertUpdate(DocumentEvent e) { edit(); }
                @Override public void removeUpdate(DocumentEvent e) { edit(); }
                @Override public void changedUpdate(DocumentEvent e) { edit(); }
            });
        }

        @Override public int heightFor(int width)
        {
            return 24;
        }

        @Override public Dimension getPreferredSize()
        {
            return new Dimension(186, 24);
        }

        @Override public void doLayout()
        {
            input.setBounds(24, 2, getWidth() - 44, getHeight() - 4);
            clear.setBounds(getWidth() - 20, 2, 18, getHeight() - 4);
        }

        @Override protected void paintComponent(Graphics graphics)
        {
            Graphics2D g = Ui.brush(graphics);
            int w = getWidth(), h = getHeight();
            g.setColor(new Color(0, 0, 0, 120));
            g.fillRect(0, 0, w, h);
            g.setColor(new Color(0, 0, 0, 170));
            g.drawRect(0, 0, w - 1, h - 1);
            g.setColor(new Color(255, 255, 255, 30));
            g.drawLine(1, h - 1, w - 1, h - 1);
            Ui.centre(g, ui.art.icon(Art.GLASS), 2, 0, 20, h);
            g.dispose();
        }
    }
}
