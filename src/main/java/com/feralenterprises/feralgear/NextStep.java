package com.feralenterprises.feralgear;

import java.util.List;
import java.util.Map;

/** The one thing to do next, in the order a trip is prepared. */
final class NextStep
{
    enum Kind { WAIT, FETCH, WEAR, LOST, FULL, PACK, CHECK, READY }

    final Kind kind;
    final String title, detail;
    /** Where everything that is still to do lies, for the hint. */
    final String places;
    /** Share of the gear and bag that is already done. */
    final double done;

    private NextStep(Kind kind, String title, String detail, double done)
    {
        this(kind, title, detail, done, "");
    }

    private NextStep(Kind kind, String title, String detail, double done, String places)
    {
        this.places = places;
        this.kind = kind;
        this.title = title;
        this.detail = detail;
        this.done = kind == Kind.READY ? 1 : Math.min(.99, done);
    }

    /** Before the first scan the suggestion only knows what the player carries, so nothing can be called ready. */
    static NextStep scan(Account a)
    {
        return a.checkingBank ? new NextStep(Kind.WAIT, "Checking your bank", "One moment", 0) :
            new NextStep(Kind.FETCH, "Open your bank", "So all your gear can be seen", 0);
    }

    static NextStep login()
    {
        return new NextStep(Kind.WAIT, "Log in to start", "Your gear shows up here", 0);
    }

    /** Nothing the player owns works here. The note under it says what could be done about that. */
    static NextStep stuck()
    {
        return new NextStep(Kind.WAIT, "No gear for this boss", "See the note under this line", 0);
    }

    /** The player's own page before anything has been saved. */
    static NextStep unsaved(boolean live)
    {
        return new NextStep(Kind.WAIT, "Nothing saved yet", live ? "This is what you have on now" : "Put on the gear you like first", 0);
    }

    /** The plan for a Wilderness boss is a moment away. */
    static NextStep prices()
    {
        return new NextStep(Kind.WAIT, "Checking prices", "One moment", 0);
    }

    /** What is left to settle never goes away by reading it, so the trip is only ready without any.
      * The tab is the name of the one in the bank that shows these items, or null without Bank Tags. */
    static NextStep of(Account a, Map<Integer, Integer> gear, Map<Integer, Integer> pack, boolean overflow, List<Check> checks, String tab)
    {
        return of(a, gear, pack, "", overflow, checks, tab);
    }

    /** The runes are what the pouch still lacks, in words. */
    static NextStep of(Account a, Map<Integer, Integer> gear, Map<Integer, Integer> pack, String runes, boolean overflow, List<Check> checks, String tab)
    {
        int wear = 0, fetch = 0, lost = 0;
        for (Map.Entry<Integer, Integer> e : gear.entrySet())
        {
            int left = e.getValue() - a.worn.getOrDefault(e.getKey(), 0);
            if (left <= 0) continue;
            left -= a.packKnown ? a.pack.getOrDefault(e.getKey(), 0) : 0;
            if (left <= 0) wear++;
            else if (!a.known || a.bank.getOrDefault(e.getKey(), 0) >= left) fetch++;
            else lost++;
        }
        long left = pack.entrySet().stream().filter(e -> a.pack.getOrDefault(e.getKey(), 0) < e.getValue()).count();
        int parts = gear.size() + pack.size() + (runes.isEmpty() ? 0 : 1);
        double done = parts == 0 ? 0 : (gear.size() - wear - fetch - lost + (a.packKnown ? pack.size() - left : 0)) / (double) parts;
        if (!a.wornKnown) return new NextStep(Kind.WAIT, "Checking your gear", "One moment", done);
        String places = places(fetch, wear, lost, a.known);
        String where = !a.open ? "In your bank. Open it to get them" : tab != null ? "In your bank, on the " + tab + " tab" : "In your bank. Point at one for its name";
        if (fetch > 0) return new NextStep(Kind.FETCH, "Show " + fetch + " missing " + pieces(fetch), where, done, places);
        if (wear > 0) return new NextStep(Kind.WEAR, "Show " + wear + " " + pieces(wear) + " to put on", "Already in your bag", done, places);
        if (lost > 0) return new NextStep(Kind.LOST, "Show " + lost + " " + pieces(lost) + " not found", "Not in your bank or bag", done, places);
        if (!a.packKnown) return new NextStep(Kind.WAIT, "Open your inventory", "So it can be checked", done);
        if (overflow) return new NextStep(Kind.FULL, "Too much for one bag", "Right-click food to leave it out", done);
        long none = pack.entrySet().stream().filter(e -> a.pack.getOrDefault(e.getKey(), 0) < e.getValue() && a.count(e.getKey()) < e.getValue()).count();
        if (left > 0) return new NextStep(Kind.PACK, "Show " + left + (left == 1 ? " item" : " items") + " to pack",
            none == left ? "Not enough in your bank or bag" : where, done, none == 0 || none == left ? "" : none + " of them cannot be found.");
        if (!runes.isEmpty()) return new NextStep(Kind.PACK, "Fill your rune pouch", runes, done, "Put in " + runes + ".");
        if (!checks.isEmpty()) return new NextStep(Kind.CHECK, "Packed · " + Check.count(checks.size()), "Click to see what is left", done);
        return new NextStep(Kind.READY, "Ready to go", "Everything is on and packed", 1);
    }

    private static String pieces(int n)
    {
        return n == 1 ? "piece" : "pieces";
    }

    private static String places(int bank, int bag, int lost, boolean known)
    {
        java.util.List<String> parts = new java.util.ArrayList<>();
        if (bank > 0) parts.add(bank + (known ? " in your bank" : " not seen yet"));
        if (bag > 0) parts.add(bag + " already in your bag");
        if (lost > 0) parts.add(lost + " not found");
        return parts.size() < 2 ? "" : String.join(", ", parts) + ".";
    }
}
