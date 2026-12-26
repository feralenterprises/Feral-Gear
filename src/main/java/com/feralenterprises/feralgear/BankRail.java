package com.feralenterprises.feralgear;

import java.util.Arrays;
import java.util.function.Consumer;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.JavaScriptCallback;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetType;
import net.runelite.client.plugins.banktags.tabs.TabSprites;

/**
 * Two temporary background/icon pairs in Bank Tags' own scrolling widget container.
 * Bank Tags owns the first four controls and every player pair. Its rebuild replaces
 * the pairs and its scroll handler lays them out again. Reconcile before rendering.
 */
final class BankRail
{
    private final Client client;
    private final Consumer<Boolean> toggle;
    private final Widget[] owned = new Widget[4];
    private Widget parent;
    private int start;
    private Widget failedRoot, failedControl;
    private Widget[] original;
    private final java.util.Map<Widget, int[]> geometry = new java.util.IdentityHashMap<>();

    private void remember(Widget widget)
    {
        geometry.put(widget, new int[]{widget.getOriginalX(), widget.getOriginalY(),
            widget.getOriginalWidth(), widget.getOriginalHeight()});
    }
    private String gearLabel, prepLabel, gearAction = BankViews.BEST;
    private int weapon, potion;
    private BankViews filters;

    BankRail(Client client, Consumer<Boolean> toggle)
    {
        this.client = client;
        this.toggle = toggle;
    }

    void update(Session.View view, BankViews views)
    {
        String name = "<col=ffb83e>" + view.fight.name + "</col>";
        gearLabel = name + (view.loadout == null && view.bankIds(false).isEmpty() ? " (no bank matches)" : "");
        prepLabel = "<col=ffb83e>Pre-Pot</col>" + (view.bankIds(true).isEmpty() ? " (no bank matches)" : "");
        String action = view.loadout == null ? BankViews.BEST : BankViews.SAVED;
        if (!action.equals(gearAction))
        {
            gearAction = action;
            for (int i = 2; i < 4; i++) if (owned[i] != null) owned[i].setAction(0, action);
        }
        weapon = view.plan == null ? 1127 : view.plan.equipment.get(Catalog.Slot.WEAPON).id;
        potion = 12695;
        filters = views;
        layout();
    }

    static int pitch(int height, int visible)
    {
        return Math.min(41, height / (visible + 2));
    }

    private boolean attached(Widget[] children)
    {
        if (parent == null || children == null || children.length != start + 4) return false;
        for (int i = 0; i < start; i++) if (children[i] != original[i]) return false;
        for (int i = 0; i < 4; i++) if (children[start + i] != owned[i]) return false;
        return true;
    }

    private static boolean rail(Widget[] c)
    {
        if (c == null || c.length < 4 || c.length % 2 != 0) return false;
        for (Widget w : c) if (w == null) return false;
        if (c[1].getSpriteId() != TabSprites.UP_ARROW.getSpriteId() ||
            c[2].getSpriteId() != TabSprites.DOWN_ARROW.getSpriteId() ||
            c[3].getSpriteId() != TabSprites.NEW_TAB.getSpriteId()) return false;
        for (int i = 4; i < c.length; i += 2)
        {
            int sprite = c[i].getSpriteId();
            if (sprite != TabSprites.TAB_BACKGROUND.getSpriteId() &&
                sprite != TabSprites.TAB_BACKGROUND_ACTIVE.getSpriteId()) return false;
        }
        return true;
    }

    void layout()
    {
        if (filters == null) return;
        Widget root = client.getWidget(InterfaceID.Bankmain.ITEMS_CONTAINER);
        Widget[] c = root == null ? null : root.getChildren();
        if (failedRoot != null && root == failedRoot &&
            (c == null || c.length == 0 || c[0] == failedControl)) return;
        if (root == null) { detach(); return; }
        failedRoot = failedControl = null;
        try { reconcile(root, c); }
        catch (RuntimeException error)
        {
            failedRoot = root;
            failedControl = c == null || c.length == 0 ? null : c[0];
            detach();
            throw error;
        }
    }

    private void reconcile(Widget root, Widget[] c)
    {
        if (root != parent || !attached(c))
        {
            detach();
            c = root.getChildren();
        }
        if (root == null || root.isHidden() || !rail(c) || c[0].getHeight() < 41)
        {
            detach();
            return;
        }
        // A resize can briefly leave a full tab strip in a one-row viewport.
        // Check the space before allocating widgets, including on the very first frame.
        int nativeEnd = parent == null ? c.length : start;
        int visible = 0;
        for (int i = 4; i < nativeEnd; i += 2) if (!c[i].isSelfHidden()) visible++;
        int step = pitch(c[0].getHeight(), visible);
        if (step < 8) { detach(); return; }
        if (parent == null)
        {
            parent = root;
            start = c.length;
            original = c.clone();
            for (int i = 4; i < start; i++) remember(c[i]);
            for (int i = 0; i < 4; i++)
            {
                boolean prep = i < 2;
                int index = i;
                Widget w = root.createChild(-1, WidgetType.GRAPHIC);
                owned[i] = w;
                w.setHasListener(true).setClickMask(1 << 1);
                w.setAction(0, prep ? "Pre-Pot" : gearAction);
                w.setOnOpListener((JavaScriptCallback) event ->
                {
                    if (owned[index] == w && event.getSource() == w && event.getOp() == 1 && parent != null &&
                        attached(parent.getChildren()) && !w.isHidden()) toggle.accept(prep);
                });
                if (i % 2 != 0) w.setItemQuantity(-1).setBorderType(1);
            }
        }
        int top = c[0].getOriginalY() + 1;
        // Keep every player tab reachable, including on an already full rail.
        int y = top;
        for (int i = 0; i < 4; i += 2)
        {
            boolean prep = i == 0;
            Widget bg = owned[i], icon = owned[i+1];
            int sprite = (filters.active(prep) ? TabSprites.TAB_BACKGROUND_ACTIVE :
                TabSprites.TAB_BACKGROUND).getSpriteId();
            if (bg.getSpriteId() != sprite) bg.setSpriteId(sprite);
            int item = prep ? potion : weapon;
            if (icon.getItemId() != item) icon.setItemId(item);
            if (bg.isSelfHidden()) bg.setHidden(false);
            if (icon.isSelfHidden()) icon.setHidden(false);
            String name = prep ? prepLabel : gearLabel;
            if (!name.equals(bg.getName())) bg.setName(name);
            if (!name.equals(icon.getName())) icon.setName(name);
            position(bg, icon, y, step);
            y += step;
        }
        for (int i = 4; i < start; i += 2)
        {
            if (c[i].isSelfHidden()) continue;
            position(c[i], c[i+1], y, step);
            y += step;
        }
    }

    private static void position(Widget bg, Widget icon, int y, int step)
    {
        int h = Math.min(32, step - 4);
        int w = h * 36 / 32;
        place(bg, 1, y, 39, step - 1);
        place(icon, 4 + (36 - w) / 2, y + (step - 1 - h) / 2, w, h);
    }

    private static void place(Widget widget, int x, int y, int width, int height)
    {
        if (widget.getOriginalX() != x || widget.getOriginalY() != y ||
            widget.getOriginalWidth() != width || widget.getOriginalHeight() != height)
            widget.setPos(x, y).setSize(width, height).revalidate();
    }

    private void detach()
    {
        if (parent == null) return;
        Widget[] c = parent.getChildren();
        // Bank Tags can replace a control in place. Never put the old control back.
        // Trim only our exact trailing widgets (including a failed partial append).
        boolean ours = c != null && c.length > start && c.length <= start + 4;
        boolean intact = ours;
        for (int i = 0; intact && i < start; i++) intact = c[i] == original[i];
        for (int i = start; ours && i < c.length; i++)
            ours = c[i] == owned[i-start] || (intact && owned[i-start] == null && i == c.length - 1);
        if (ours) parent.setChildren(intact ? original : Arrays.copyOf(c, start));
        for (Widget w : owned)
        {
            if (w == null) continue;
            try
            {
                w.setHidden(true).setHasListener(false).setClickMask(0);
                w.setOnOpListener((Object[]) null);
            }
            catch (RuntimeException discarded) { /* Detached listeners also check identity. */ }
        }
        if (ours)
        {
            for (int i = 4; i < start; i++)
            {
                Widget w = c[i];
                int[] p = geometry.get(w);
                if (p == null) continue;
                try { place(w, p[0], p[1], p[2], p[3]); }
                catch (RuntimeException discarded) { /* Continue restoring the remaining widgets. */ }
            }
        }
        forgetWidgets();
    }

    private void forgetWidgets()
    {
        geometry.clear();
        original = null;
        Arrays.fill(owned, null);
        parent = null;
    }

    // The client is destroying this tree. Never revalidate or mutate it here.
    void unload()
    {
        forgetWidgets();
        failedRoot = failedControl = null;
        filters = null;
        gearLabel = prepLabel = null;
    }

    void clear()
    {
        detach();
        failedRoot = failedControl = null;
        filters = null;
        gearLabel = prepLabel = null;
    }
}
