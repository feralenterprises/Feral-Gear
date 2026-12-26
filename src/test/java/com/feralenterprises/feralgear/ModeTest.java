package com.feralenterprises.feralgear;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;
import org.junit.Test;
import static com.feralenterprises.feralgear.Catalog.*;
import static com.feralenterprises.feralgear.TestAccounts.*;
import static org.junit.Assert.*;

/** Independent roll enumeration for the ordinary weapons used by this account. */
public class ModeTest
{
    static Account example()
    {
        return player(99, 4151, 11824, 861, 892, 12899, 12954, 1540, 11283, 11865, 10828,
            11832, 11834, 11840, 7462, 1127, 1079, 2503, 2497, 6570, 10551, 4708, 4712,
            4714, 11773, 4736, 4738, 4720, 4722, 6733, 6731, 6585, 1725, 1704, 10499,
            13239, 11826, 11828, 11830, 19547, 19544, 21003, 22326, 22328, 22330,
            12695, 2444, 3040, 2434, 385);
    }

    private static void verify(Account a, Encounter boss, Planner.Plan plan)
    {
        Gear weapon = plan.equipment.get(Slot.WEAPON);
        assertTrue(boss.order.contains(plan.attack.style.code));
        if (weapon.twoHanded) assertFalse(plan.equipment.containsKey(Slot.SHIELD));
        if (weapon.ammo.length > 0) assertTrue(weapon.accepts(plan.equipment.get(Slot.AMMUNITION)));
        int aim = 64, power = 64, spell = 1000, prayers = 0, protection = 0;
        boolean magic = weapon.base == 12899;
        for (Gear piece : plan.equipment.values())
        {
            assertTrue(piece.usable(a) && a.count(piece.id) > 0);
            aim += piece.bonuses[plan.attack.offence];
            power += weapon.base == 861 ? piece.ranged : piece.melee;
            spell += piece.magicTenths;
            prayers += piece.prayer;
            for (char c : boss.threats.toCharArray()) protection += piece.protection["slcrm".indexOf(c)];
        }
        assertEquals(protection * 60 / boss.threats.length() + prayers * 180, plan.utility);
        int level = plan.attack.stance.equals("accurate") ? 110 :
            plan.attack.stance.equals("controlled") ? 108 : 107;
        int attack = level * Math.max(0, aim);
        int defence = (9 + (magic ? boss.magic : boss.defence)) * Math.max(0, 64 + boss.bonuses[plan.attack.defence]);
        int max = magic ? 31 * spell / 1000 : (int) Math.round(power *
            (plan.attack.stance.equals("aggressive") ? 110 : plan.attack.stance.equals("controlled") ? 108 : 107) / 640.0);
        assertTrue(max <= 50);
        long wins = 0;
        for (int roll = 1; roll <= attack; roll++) wins += Math.min(roll, defence + 1);
        double hitChance = wins / ((attack + 1.0) * (defence + 1));
        long damage = 0;
        for (int hit = 0; hit <= max; hit++) damage += landed(boss, magic, hit);
        int ticks = weapon.base == 861 ? 3 : weapon.base == 21003 ? 6 : 4;
        assertEquals(attack, plan.result.roll);
        assertEquals(defence, plan.result.defence);
        assertEquals(landed(boss, magic, max), plan.result.max);
        assertEquals(hitChance, plan.result.accuracy, 1e-10);
        assertEquals(hitChance * damage / (max + 1) / (ticks * .6), plan.result.dps, 1e-10);
    }

    /** What is left of a hit that lands: magic goes past flat armour, and a Tormented Demon's shield takes a fifth. */
    private static int landed(Encounter boss, boolean magic, int hit)
    {
        int left = Math.max(0, Math.max(1, hit) - (magic ? 0 : boss.armour));
        return boss.name.equals("Tormented Demon") ? Math.max(1, left * 4 / 5) : left;
    }

    private static void matrix(boolean report)
    {
        Account a = example();
        int count = 0, changed = 0;
        for (Encounter boss : DATA.encounters.values())
        {
            Planner planner = new Planner(DATA, a, boss, false, false);
            Planner.Plan peak = planner.best(null);
            int last = Integer.MIN_VALUE;
            for (Planner.Mode mode : Planner.Mode.values())
            {
                Planner.Plan plan = planner.best(null, mode);
                assertNotNull(boss.name, plan);
                verify(a, boss, plan);
                assertTrue(plan.result.dps > 0 && plan.result.dps <= peak.result.dps);
                assertTrue(plan.result.dps >= peak.result.dps * mode.floor);
                assertTrue(plan.utility >= last);
                if (plan.utility > peak.utility) changed++;
                last = plan.utility;
                count++;
                if (report)
                {
                    String kit = Arrays.stream(Slot.values()).filter(plan.equipment::containsKey)
                        .map(slot -> Integer.toString(plan.equipment.get(slot).id)).collect(Collectors.joining(" "));
                    System.out.printf(Locale.ROOT, "%s,%s,%s,%s,%s,%.6f,%.4f,%d,%.4f,%.2f,%s,OK%n",
                        boss.name, mode, plan.attack.style, plan.attack.type, plan.attack.stance,
                        plan.result.dps, plan.result.accuracy, plan.result.max, plan.result.dps / peak.result.dps,
                        plan.utility / 60.0, kit);
                }
            }
        }
        assertEquals(198, count);
        assertTrue(changed > 0);
    }

    @Test public void verifyEveryMode() { matrix(false); }

    @Test public void modeSurvivesRestartAndDoesNotCrossAccounts()
    {
        Memory memory = new Memory();
        Session s = new Session(DATA, memory);
        assertEquals(Planner.Mode.BALANCED, s.observe("one", example(), true, 1).mode);
        s.act(Session.Action.DEFENSIVE, "");
        assertEquals(Planner.Mode.BALANCED, s.observe("two", example(), true, 2).mode);
        Session restart = new Session(DATA, memory);
        assertEquals(Planner.Mode.DEFENSIVE, restart.observe("one", example(), true, 3).mode);
    }

    public static void main(String[] args)
    {
        System.out.println("Encounter,Mode,Style,Attack,Stance,DPS,Accuracy,Max hit,DPS fraction,Protection score,Item IDs,Math check");
        matrix(true);
    }
}
