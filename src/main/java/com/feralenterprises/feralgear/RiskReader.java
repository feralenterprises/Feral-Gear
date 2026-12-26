package com.feralenterprises.feralgear;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.IntFunction;
import net.runelite.api.Client;
import net.runelite.api.ItemComposition;
import net.runelite.api.SkullIcon;
import net.runelite.api.WorldType;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemVariationMapping;
import net.runelite.client.util.Text;

/** Client-thread snapshot of RuneLite's existing prices. No plugin price service or file access. */
final class RiskReader
{
    private final Client client;
    private final IntFunction<Risk.Quote> lookup;
    private Risk.Data last = Risk.Data.EMPTY;
    private int refresh;
    private Account pricedAccount;
    private Session.View pricedView;

    RiskReader(Client client, ItemManager items)
    {
        this(client, id -> quote(items, id));
    }

    RiskReader(Client client, IntFunction<Risk.Quote> lookup)
    {
        this.client = client;
        this.lookup = lookup;
    }

    private static Risk.Quote quote(ItemManager items, int id)
    {
        int family = ItemVariationMapping.map(id);
        try
        {
            ItemComposition c = items.getItemComposition(id);
            long price = items.getItemPriceWithSource(id, false);
            return new Risk.Quote(c.getName(), price, family, c.isGeTradeable() || id == 995 || id == 13204);
        }
        catch (RuntimeException unavailable)
        {
            return new Risk.Quote("Item " + id, 0, family, false);
        }
    }

    Risk.Data read(Account live, Session.View view)
    {
        if (view == null || client.getLocalPlayer() == null || !view.wild)
        {
            pricedAccount = null;
            pricedView = null;
            last = Risk.Data.EMPTY;
            return last;
        }
        boolean skull = client.getLocalPlayer().getSkullIcon() != SkullIcon.NONE;
        boolean prayer = client.getVarbitValue(VarbitID.PRAYER_PROTECTITEM) > 0;
        boolean high = client.getWorldType().contains(WorldType.HIGH_RISK);
        boolean ultimate = client.getVarbitValue(VarbitID.IRONMAN) == 2;
        Widget value = client.getWidget(InterfaceID.Deathkeep.VALUE);
        String guide = value == null || value.isHidden() || value.getText() == null ? "" : Text.removeTags(value.getText()).trim();
        if (guide.length() > 140) guide = "";
        boolean renew = refresh-- <= 0;
        if (renew) refresh = 99;
        // Skull, prayer and world state can change even when no container changed.
        boolean sameState = last.known && skull == last.skull && prayer == last.prayer &&
            high == last.highRisk && ultimate == last.ultimate && guide.equals(last.nativeGuide);
        if (!renew && sameState && pricedAccount == live && pricedView == view) return last;
        Set<Integer> ids = new HashSet<>(live.stock.keySet());
        if (!live.known) ids.addAll(view.account.bank.keySet());
        for (int id : view.options.excluded) ids.add(id);
        if (view.page == Session.Page.SAVED)
        {
            ids.addAll(Profile.items(view.saved.gear).keySet());
            ids.addAll(Profile.items(view.saved.pack).keySet());
        }
        if (!renew && last.known && last.quotes.keySet().equals(ids))
        {
            pricedAccount = live;
            pricedView = view;
            if (!sameState) last = new Risk.Data(last.quotes, skull, prayer, high, ultimate, guide, true);
            return last;
        }
        Map<Integer, Risk.Quote> quotes = new HashMap<>();
        for (int id : ids)
        {
            Risk.Quote quote = renew ? null : last.quotes.get(id);
            quotes.put(id, quote == null ? lookup.apply(id) : quote);
        }
        pricedAccount = live;
        pricedView = view;
        if (sameState && last.quotes.equals(quotes)) return last;
        last = new Risk.Data(quotes, skull, prayer, high, ultimate, guide, true);
        return last;
    }
}
