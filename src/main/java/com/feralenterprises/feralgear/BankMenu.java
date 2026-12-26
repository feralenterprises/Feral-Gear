package com.feralenterprises.feralgear;

import java.util.Set;
import java.util.TreeSet;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntUnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.runelite.api.Client;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.gameval.InterfaceID;

/**
 * One right-click option on bank items. It edits a list on this computer and never sends an action to the game.
 */
final class BankMenu
{
    static final String ADD = "Always show in Pre-Pot";
    static final String REMOVE = "Remove from Pre-Pot";
    private static final int FILLER = 20594;
    private static final int REACH = 12;
    private static final Pattern DOSED = Pattern.compile("(.+)\\(\\d+\\)");

    private BankMenu() {}

    /** Adds the option just above Cancel, so it can never become the left-click. */
    static void attach(Client client, MenuEntry[] menu, PrePotShelf shelf, IntUnaryOperator canonical, IntConsumer click)
    {
        for (MenuEntry entry : menu)
        {
            if (entry.getParam1() != InterfaceID.Bankmain.ITEMS || entry.getItemId() <= 0) continue;
            int id = canonical.applyAsInt(entry.getItemId());
            if (id <= 0 || id == FILLER || PrePotShelf.builtIn(id)) return;
            client.getMenu().createMenuEntry(1)
                .setOption(shelf.extras.contains(id) ? REMOVE : ADD)
                .setTarget(entry.getTarget())
                .setType(MenuAction.RUNELITE)
                .onClick(e -> click.accept(id));
            return;
        }
    }

    /** The item and its other doses or charges, which the game numbers close together. Null names are skipped. */
    static Set<Integer> family(int id, IntFunction<String> name)
    {
        Set<Integer> ids = new TreeSet<>(Set.of(id));
        String base = base(name.apply(id));
        if (base == null) return ids;
        for (int other = Math.max(1, id - REACH); other <= id + REACH; other++)
            if (base.equals(base(name.apply(other)))) ids.add(other);
        return ids;
    }

    private static String base(String name)
    {
        if (name == null) return null;
        Matcher m = DOSED.matcher(name);
        return m.matches() ? m.group(1) : null;
    }
}
