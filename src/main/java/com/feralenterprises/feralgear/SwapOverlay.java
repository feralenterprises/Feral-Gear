package com.feralenterprises.feralgear;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.Map;
import net.runelite.api.widgets.WidgetItem;
import net.runelite.client.ui.overlay.WidgetItemOverlay;

/** Lights up gear in the inventory, in the colour of the style it is for. */
final class SwapOverlay extends WidgetItemOverlay
{
    volatile Map<Integer, Color> marks = Map.of();

    SwapOverlay()
    {
        showOnInventory();
    }

    @Override
    public void renderItemOverlay(Graphics2D graphics, int id, WidgetItem item)
    {
        Color color = marks.get(id);
        if (color == null) return;
        Rectangle r = item.getCanvasBounds();
        Graphics2D g = (Graphics2D) graphics.create();
        g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 55));
        g.fillRoundRect(r.x, r.y, r.width, r.height, 6, 6);
        g.setColor(color);
        g.drawRoundRect(r.x, r.y, r.width - 1, r.height - 1, 6, 6);
        // The sign of the style as well, for anyone who cannot tell the colours apart.
        for (Catalog.Style style : Catalog.Style.values())
            if (Ui.style(style).equals(color)) Mark.style(g, style, r.x + r.width - 10, r.y + 2);
        g.dispose();
    }
}
