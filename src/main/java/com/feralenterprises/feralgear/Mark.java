package com.feralenterprises.feralgear;

import java.awt.Color;
import java.awt.Graphics2D;

/**
 * Small signs with a shape of their own, so nothing depends on telling two colours apart. A tick is on or packed, a
 * triangle is not enough of it, two arrows are the wrong slot. Sword, bow and hat go with red, green and blue.
 */
final class Mark
{
    private static final String[] TICK = {"......##", ".....##.", "#...##..", "##.##...", ".###....", "..#....."};
    private static final String[] WARN = {"....#....", "...###...", "...#.#...", "..##.##..", "..##.##..", ".#######.", ".###.###.", "#########"};
    private static final String[] MOVE = {"..#......", ".##......", "########.", ".##......", "..#...#..", "......##.", ".########", "......##.", "......#.."};
    private static final String[] SWORD = {".......##", "......##.", ".....##..", "....##...", "#..##....", ".###.....", "..##.....", ".#..#....", "#........"};
    private static final String[] BOW = {"...###...", ".....##..", "......##.", ".......#.", "#########", ".......#.", "......##.", ".....##..", "...###..."};
    private static final String[] HAT = {"......##.", "....###..", "...###...", "...####..", "..#####..", "..#####..", ".#######.", "#########", "........."};
    static final int SIZE = 9;

    private Mark()
    {
    }

    static void tick(Graphics2D g, int x, int y, Color color)
    {
        draw(g, TICK, x, y, color);
    }

    static void warn(Graphics2D g, int x, int y)
    {
        draw(g, WARN, x, y, Ui.AMBER);
    }

    static void move(Graphics2D g, int x, int y)
    {
        draw(g, MOVE, x, y, Ui.WHITE);
    }

    static void style(Graphics2D g, Catalog.Style style, int x, int y)
    {
        draw(g, style == Catalog.Style.MELEE ? SWORD : style == Catalog.Style.RANGED ? BOW : HAT, x, y, Ui.style(style));
    }

    /** With a black edge all around, so it shows on any item. */
    private static void draw(Graphics2D g, String[] rows, int x, int y, Color color)
    {
        g.setColor(Color.BLACK);
        each(rows, (c, r) -> g.fillRect(x + c - 1, y + r - 1, 3, 3));
        g.setColor(color);
        each(rows, (c, r) -> g.fillRect(x + c, y + r, 1, 1));
    }

    private static void each(String[] rows, java.util.function.BiConsumer<Integer, Integer> at)
    {
        for (int r = 0; r < rows.length; r++)
            for (int c = 0; c < rows[r].length(); c++) if (rows[r].charAt(c) == '#') at.accept(c, r);
    }
}
