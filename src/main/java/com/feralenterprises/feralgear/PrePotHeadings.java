package com.feralenterprises.feralgear;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.List;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/** Paint labels only within this plugin's active shelf and the native bank's scrolling viewport. */
final class PrePotHeadings extends Overlay
{
    private final Client client;
    private final BankViews views;

    PrePotHeadings(Client client, BankViews views)
    {
        this.client = client;
        this.views = views;
        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ABOVE_WIDGETS);
    }

    @Override public Dimension render(Graphics2D graphics)
    {
        List<PrePotShelf.Heading> headings = views.prepHeadings();
        if (headings.isEmpty()) return null;
        Widget items = client.getWidget(InterfaceID.Bankmain.ITEMS);
        if (items == null || items.isHidden()) return null;
        draw(graphics, items.getBounds(), items.getScrollY(), headings);
        return null;
    }

    static void draw(Graphics2D graphics, Rectangle bounds, int scrollY, List<PrePotShelf.Heading> headings)
    {
        Graphics2D g = (Graphics2D) graphics.create();
        try
        {
            g.clip(bounds);
            g.setFont(net.runelite.client.ui.FontManager.getRunescapeBoldFont());
            int x = bounds.x + 51;
            int right = Math.min(x + PrePotShelf.COLUMNS * 48 - 10, bounds.x + bounds.width - 6);
            for (PrePotShelf.Heading heading : headings)
            {
                int y = bounds.y + heading.row * PrePotShelf.ROW_HEIGHT - scrollY;
                if (y + PrePotShelf.ROW_HEIGHT <= bounds.y || y >= bounds.y + bounds.height) continue;
                g.setColor(new Color(0, 0, 0, 210));
                g.drawString(heading.label, x + 1, y + 24);
                g.setColor(new Color(0xffd67d));
                g.drawString(heading.label, x, y + 23);
                int rule = x + g.getFontMetrics().stringWidth(heading.label) + 9;
                if (rule < right)
                {
                    g.setColor(new Color(0xa98b60));
                    g.drawLine(rule, y + 18, right, y + 18);
                }
            }
        }
        finally
        {
            g.dispose();
        }
    }
}
