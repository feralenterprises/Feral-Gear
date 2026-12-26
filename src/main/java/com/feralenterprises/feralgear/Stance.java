package com.feralenterprises.feralgear;

import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import net.runelite.api.gameval.SpriteID.Combaticons;
import net.runelite.api.gameval.SpriteID.Combaticons2;
import net.runelite.api.gameval.SpriteID.Combaticons3;
import net.runelite.api.gameval.SpriteID.Magicon;
import net.runelite.api.gameval.SpriteID.Magicon2;

/** What to press in the combat tab or cast, with the picture the game uses for it. */
final class Stance
{
    /** Strike to surge, each as wind, water, earth and fire. */
    private static final int[][] SPELLS = {
        {Magicon.WIND_STRIKE, Magicon.WATER_STRIKE, Magicon.EARTH_STRIKE, Magicon.FIRE_STRIKE},
        {Magicon.WIND_BOLT, Magicon.WATER_BOLT, Magicon.EARTH_BOLT, Magicon.FIRE_BOLT},
        {Magicon.WIND_BLAST, Magicon.WATER_BLAST, Magicon.EARTH_BLAST, Magicon.FIRE_BLAST},
        {Magicon.WIND_WAVE, Magicon.WATER_WAVE, Magicon.EARTH_WAVE, Magicon.FIRE_WAVE},
        {Magicon2.WIND_SURGE, Magicon2.WATER_SURGE, Magicon2.EARTH_SURGE, Magicon2.FIRE_SURGE}};
    /** Weapon class, attack type and stance, as far as each one matters, and the picture in the combat tab. */
    private static final Object[][] MOVES = {
        {"sword", "stab", Combaticons.SWORD_STAB}, {"sword", "accurate", Combaticons.SWORD_CHOP}, {"sword", "", Combaticons.SWORD_SLASH},
        {"dagger", "slash", Combaticons.SWORD_SLASH}, {"dagger", "", Combaticons.SWORD_STAB},
        {"axe", "crush", Combaticons.AXE_SMASH}, {"axe", "accurate", Combaticons.AXE_CHOP}, {"axe", "", Combaticons.AXE_HACK},
        {"mace", "stab", Combaticons.MACE_SPIKE}, {"mace", "accurate", Combaticons.MACE_POUND}, {"mace", "", Combaticons.MACE_PUMMEL},
        {"hammer", "accurate", Combaticons2.HAMMER_POUND}, {"hammer", "", Combaticons2.HAMMER_PUMMEL},
        {"bludgeon", "", Combaticons2.HAMMER_PUMMEL}, {"bulwark", "", Combaticons.UNARMED_PUNCH},
        {"spear", "slash", Combaticons.SPEAR_SWIPE}, {"spear", "crush", Combaticons.SPEAR_POUND}, {"spear", "", Combaticons.SPEAR_LUNGE},
        {"halberd", "slash", Combaticons3.HALBERD_SWIPE}, {"halberd", "", Combaticons3.HALBERD_JAB},
        {"pickaxe", "crush", Combaticons3.PICKAXE_SMASH}, {"pickaxe", "accurate", Combaticons3.PICKAXE_SPIKE}, {"pickaxe", "", Combaticons3.PICKAXE_IMPALE},
        {"whip", "accurate", Combaticons3.WHIP_FLICK}, {"whip", "", Combaticons3.WHIP_LASH},
        {"flail", "accurate", Combaticons.SWORD_CHOP}, {"flail", "", Combaticons.SWORD_SLASH},
        {"battlestaff", "slash", Combaticons.SPEAR_SWIPE}, {"battlestaff", "", Combaticons.SPEAR_LUNGE},
        {"staff", "accurate", Combaticons2.STAFF_BASH}, {"staff", "", Combaticons2.STAFF_POUND},
        {"crossbow", "", Combaticons2.CROSSBOW_RAPID}, {"bow", "", Combaticons2.BOW_RAPID}, {"thrown", "", Combaticons2.MAGIC_RAPID},
        {"powered", "", Combaticons2.MAGIC_ACCURATE}};

    final int icon;
    /** "Cast Fire surge" or "Use Rapid", with what, and how often. */
    final String title, detail, speed;

    private Stance(int icon, String title, String detail, String speed)
    {
        this.icon = icon;
        this.title = title;
        this.detail = detail;
        this.speed = speed;
    }

    static Stance of(Planner.Plan plan)
    {
        Catalog.Gear weapon = plan.equipment.get(Catalog.Slot.WEAPON);
        String speed = String.format(Locale.ROOT, "%.1fs", plan.result.ticks * .6);
        if (plan.cast != null)
            return new Stance(SPELLS[Spell.STRIKE.ordinal() - plan.spell.ordinal()][plan.cast.element.ordinal()],
                "Cast " + plan.cast.label(), weapon.name, speed);
        Catalog.Attack a = plan.attack;
        String type = Supplies.readable(a.type), stance = a.stance.toLowerCase(Locale.ROOT);
        return new Stance(move(weapon.pattern, a), a.style != Catalog.Style.MELEE ? "Use " + Supplies.readable(a.stance) :
            "Use " + type + (stance.equalsIgnoreCase(type) ? "" : ", " + stance), weapon.name, speed);
    }

    private static int move(String pattern, Catalog.Attack a)
    {
        for (Object[] m : MOVES)
            if (m[0].equals(pattern) && (m[1].equals("") || m[1].equals(a.type) || m[1].equals(a.stance))) return (int) m[2];
        return Art.SWORDS;
    }

    static Set<Integer> icons()
    {
        Set<Integer> ids = new TreeSet<>();
        for (Object[] m : MOVES) ids.add((int) m[2]);
        for (int[] tier : SPELLS) for (int id : tier) ids.add(id);
        return ids;
    }
}
