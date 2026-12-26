package com.feralenterprises.feralgear;

import java.awt.Color;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;

/** The chatbox under the tabs. It says one thing at a time, and a click moves on, as with anyone in the game. */
final class Chat extends Tap
{
    static final int LEAST = 112, MOST = 142;
    private static final Color TITLE = new Color(0x800000), WARN = new Color(0xA01000), BLUE = new Color(0x0000FF);

    /** One screenful. */
    private static final class Say
    {
        final String text;
        final boolean warning;

        Say(String text, boolean warning)
        {
            this.text = text;
            this.warning = warning;
        }
    }

    private String speaker = "";
    private List<Say> lines = List.of();
    private int at;
    final Tap cross;

    Chat(Ui ui, Runnable close)
    {
        super(ui, "Tips", null);
        addActionListener(e -> next());
        setToolTipText(null);
        cross = new Cross(ui, "Close the tips. Settings brings them back", close);
        setLayout(null);
        add(cross);
    }

    @Override public void doLayout()
    {
        cross.setBounds(getWidth() - 27, 6, 20, 20);
    }

    /** The cross in the corner, where every window in the game has one. */
    private static final class Cross extends Tap
    {
        Cross(Ui ui, String hint, Runnable close)
        {
            super(ui, "Close", close);
            hint(hint);
        }

        @Override void draw(Graphics2D g, int w, int h)
        {
            g.setColor(hot() || ringed() ? TITLE : new Color(0x6B5A38));
            for (int i = 0; i < 8; i++)
            {
                g.fillRect(w / 2 - 4 + i, h / 2 - 4 + i, 2, 1);
                g.fillRect(w / 2 + 3 - i, h / 2 - 4 + i, 2, 1);
            }
            if (ringed()) Ui.ring(g, 1, 1, w - 2, h - 2);
        }
    }

    /** What to check comes before what is good to know. The place is kept while the words stay the same. */
    void show(String boss, List<String> check, List<String> know)
    {
        List<Say> fresh = new ArrayList<>();
        for (String line : check) fresh.add(new Say(line, true));
        for (String line : know) fresh.add(new Say(line, false));
        boolean same = boss.equals(speaker) && fresh.size() == lines.size();
        for (int i = 0; same && i < fresh.size(); i++) same = fresh.get(i).text.equals(lines.get(i).text);
        speaker = boss;
        lines = fresh;
        if (!same) at = 0;
        describe();
    }

    /** On to the next line. Reading settles nothing. */
    void next()
    {
        if (lines.isEmpty()) return;
        at = (at + 1) % lines.size();
        describe();
    }

    private void describe()
    {
        getAccessibleContext().setAccessibleName(lines.isEmpty() ? "No tips" : text());
        getAccessibleContext().setAccessibleDescription(lines.size() > 1 ? "Click for the next one" : "");
        repaint();
    }

    String text()
    {
        return lines.isEmpty() ? "" : lines.get(at).text;
    }

    @Override void draw(Graphics2D g, int w, int h)
    {
        ui.art.paper(g, 0, 0, w, h);
        if (lines.isEmpty()) return;
        Say say = lines.get(at);
        centre(g, speaker.isEmpty() ? "Get started" : say.warning ? "Check before you go" : "Tips for " + speaker, w, Type.middle(Type.BOLD, 11, 10), TITLE, Type.BOLD);
        java.awt.Font font = Type.PLAIN;
        int foot = h - 27, room = foot - 26;
        List<String> text = Type.wrap(font, say.text, w - 34);
        if (text.size() * 15 > room)
        {
            font = Type.SMALL;
            text = Type.wrap(font, say.text, w - 34);
        }
        int lead = Type.leading(font), most = Math.max(1, room / lead);
        if (text.size() > most)
        {
            String rest = String.join(" ", text.subList(most - 1, text.size()));
            text = new ArrayList<>(text.subList(0, most - 1));
            text.add(Type.fit(font, rest, w - 34));
        }
        int y = 26 + (room - text.size() * lead) / 2;
        for (String line : text)
        {
            centre(g, line, w, Type.middle(font, y, lead), say.warning ? WARN : Color.BLACK, font);
            y += lead;
        }
        if (lines.size() > 1)
        {
            centre(g, "Click here to continue", w, Type.middle(Type.PLAIN, foot, 14), hot() ? Color.WHITE : BLUE, Type.PLAIN);
            String count = at + 1 + "/" + lines.size();
            Type.ink(g, Type.SMALL, count, 14, Type.middle(Type.SMALL, 9, 10), new Color(0x6B5A38));
        }
        if (ringed()) Ui.ring(g, 8, 8, w - 16, h - 16);
    }

    private static void centre(Graphics2D g, String text, int w, int y, Color color, java.awt.Font font)
    {
        Type.ink(g, font, text, (w - Type.width(font, text)) / 2, y, color);
    }
}
