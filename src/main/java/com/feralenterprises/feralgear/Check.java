package com.feralenterprises.feralgear;

import java.util.List;
import java.util.stream.Collectors;

/** One thing that stands between the player and a trip that is really ready. Reading about it changes nothing. */
final class Check
{
    enum Kind
    {
        /** The game will not let this player in, as far as the account shows. */
        BLOCKED,
        /** Something the plan asks for that the player does not have enough of. */
        SHORT,
        /** It could not be seen, so nobody can say that it is wrong. */
        UNVERIFIED,
        /** Good to do, and no reason to stay home. */
        ADVICE
    }

    final Kind kind;
    /** A few words for the panel, and the whole sentence for the list. */
    final String brief, text;
    /** About the player and not about the suggested gear, so it holds for a saved loadout as well. */
    final boolean personal;

    Check(Kind kind, String brief, String text, boolean personal)
    {
        this.kind = kind;
        this.brief = brief;
        this.text = text;
        this.personal = personal;
    }

    boolean counts()
    {
        return kind != Kind.ADVICE;
    }

    /** What still has to be settled for this page, what is certain first. */
    static List<Check> open(List<Check> all, boolean mine)
    {
        return all.stream().filter(c -> c.counts() && (!mine || c.personal))
            .sorted(java.util.Comparator.comparing(c -> c.kind)).collect(Collectors.toList());
    }

    static String count(int n)
    {
        return n + (n == 1 ? " check" : " checks");
    }

    /** "2 Prayer potions short", "Spade missing". */
    static String shortage(int n, int wanted, String what)
    {
        if (wanted == 1) return what + " missing";
        boolean plain = n == 1 || what.endsWith("s") || what.equals("Food");
        return n + " " + what + (plain ? "" : "s") + " short";
    }

    @Override public String toString()
    {
        return kind + ": " + brief;
    }
}
