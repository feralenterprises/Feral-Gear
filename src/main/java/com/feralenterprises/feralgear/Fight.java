package com.feralenterprises.feralgear;

import java.util.ArrayList;
import java.util.List;
import static com.feralenterprises.feralgear.Catalog.*;

/** A single search result can use several internal targets. Never flatten their defence tables. */
final class Fight
{
    final String name;
    final List<Encounter> members = new ArrayList<>();
    Encounter first, second;
    String opening, change, hint;
    Style start, alternate;
    boolean adaptive;

    static String title(String key)
    {
        int i = key.indexOf(" · ");
        return i < 0 ? key : key.substring(0, i);
    }

    Fight(String name) { this.name = name; }

    void configure(Catalog data)
    {
        first = members.get(0);
        switch (name)
        {
            case "Zulrah":
                pair(first, Style.MAGIC, "Green / red", members.get(1), Style.RANGED, "Blue");
                hint = "Use magic on green and red, and ranged on blue. One green phase swaps its attack every time.";
                break;
            case "Phantom Muspah":
                pair(first, Style.RANGED, "Ranged form", members.get(1), Style.MAGIC, "Melee form");
                hint = "Freeze it or step back when it turns to melee. Near the end it hides behind a shield, and whatever drains prayer breaks that faster.";
                break;
            case "Kalphite Queen":
                pair(first, Style.MELEE, "First form", members.get(1), Style.RANGED, "Second form");
                hint = "Melee for the first form, ranged or magic for the second. You need one rope for each of the two holes on the way down.";
                break;
            case "Royal Titans":
                pair(first, Style.MELEE, "In reach", members.get(1), Style.RANGED, "At distance");
                hint = "Melee up close, ranged from afar. Water clears fire elementals, fire clears ice.";
                break;
            case "Grotesque Guardians":
                pair(data.switchTargets.get("Dawn"), Style.RANGED, "Dawn", first, Style.MELEE, "Dusk");
                hint = "Ranged or magic for Dawn, melee for Dusk. Only on a gargoyle task, with a rock hammer to finish them.";
                break;
            case "Barrows":
                pair(first, Style.MAGIC, "Dharok", data.switchTargets.get("Ahrim"), Style.RANGED, "Ahrim");
                hint = "Magic for the melee brothers. Ahrim is weak to ranged. The numbers are for Dharok and Ahrim.";
                break;
            case "Tormented Demon":
            case "Demonic Gorilla":
                adaptive = true;
                second = first;
                opening = "Main";
                change = "Switch";
                hint = "Switch style when it protects against yours." + (first.name.equals("Tormented Demon") ? " Its shield stops a fifth of every hit, except from demonbane and abyssal weapons." : "");
                break;
            default: break;
        }
    }

    private void pair(Encounter a, Style s, String primary, Encounter b, Style t, String swap)
    {
        first = a;
        second = b;
        start = s;
        alternate = t;
        opening = primary;
        change = swap;
    }

    boolean allows(Style style)
    {
        return first.allows(style) || second != null && second.allows(style);
    }
}
