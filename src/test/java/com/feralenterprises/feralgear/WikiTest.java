package com.feralenterprises.feralgear;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import static com.feralenterprises.feralgear.Catalog.*;
import static com.feralenterprises.feralgear.TestAccounts.*;
import static org.junit.Assert.*;

@RunWith(Parameterized.class)
public class WikiTest
{
    @Parameterized.Parameters(name = "{0} · {1} · level {2} · {5}")
    public static List<String[]> cases() throws Exception
    {
        try (BufferedReader input = new BufferedReader(new InputStreamReader(
            WikiTest.class.getResourceAsStream("/wiki.tsv"), StandardCharsets.UTF_8)))
        {
            return input.lines().map(s -> java.util.Arrays.copyOf(s.split("\t"), 13)).collect(Collectors.toList());
        }
    }

    private final String boss, stance, ids;
    private final Cast cast;
    private final int level, max, attack, defence;
    private final boolean pray, task;
    private final double accuracy, dps;

    public WikiTest(String name, String mode, String level, String pray, String task, String ids,
                    String max, String attack, String defence, String accuracy, String dps,
                    String element, String tier)
    {
        cast = element == null ? null : new Cast(Spell.valueOf(tier), Cast.Element.valueOf(element));
        this.boss = name;
        this.stance = mode;
        this.level = Integer.parseInt(level);
        this.pray = Boolean.parseBoolean(pray);
        this.task = Boolean.parseBoolean(task);
        this.ids = ids;
        this.max = Integer.parseInt(max);
        this.attack = Integer.parseInt(attack);
        this.defence = Integer.parseInt(defence);
        this.accuracy = Double.parseDouble(accuracy);
        this.dps = Double.parseDouble(dps);
    }

    @Test public void matchesWikiCalculator()
    {
        Map<Slot, Gear> equipment = new EnumMap<>(Slot.class);
        for (String id : ids.split(","))
        {
            Gear item = DATA.gear.get(Integer.parseInt(id));
            assertNotNull(id, item);
            equipment.put(item.slot, item);
        }
        Combat.Result result = Combat.calculate(player(level), DATA.encounters.get(boss), equipment,
            new Attack(stance), cast, task, pray);
        assertEquals("max hit", max, result.max);
        assertEquals("attack roll", attack, result.roll);
        assertEquals("defence roll", defence, result.defence);
        assertEquals("accuracy", accuracy, result.accuracy, 1e-9);
        assertEquals("DPS", dps, result.dps, 1e-9);
    }
}
