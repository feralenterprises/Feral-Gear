package com.feralenterprises.feralgear;

import java.util.Map;
import java.util.Set;
import org.junit.Test;
import static com.feralenterprises.feralgear.TestAccounts.*;
import static org.junit.Assert.*;

public class TripTest
{
    private Account sample(boolean open)
    {
        return new Account(levels(90), Set.of(), true, true, Map.of(385, 30, 556, 200, 22978, 1),
            Map.of(385, 2, 556, 19, 861, 1), stock(892), 1000, open);
    }

    @Test public void checklistTracksPartialFoodAndRunesWithoutCountingBankStockAsPacked()
    {
        Trip.Supply food = new Trip.Supply(sample(true), 385, 12);
        assertEquals(2, food.packed);
        assertEquals("10 in bank", food.source);
        assertEquals("Packed", new Trip.Supply(sample(true), 385, 1).source);
        assertEquals("1 in last scan", new Trip.Supply(sample(false), 556, 20).source);
    }

    @Test public void inspectorDistinguishesCarriedWornBankedAndMissing()
    {
        Account a = sample(true);
        assertEquals("In inventory", Trip.location(a, 861, 1, true));
        assertEquals("Equipped", Trip.location(a, 892, 1, true));
        assertEquals("In bank", Trip.location(a, 22978, 1, true));
        assertEquals("In last bank scan", Trip.location(sample(false), 22978, 1, true));
        assertEquals("Not enough found", Trip.location(a, 4151, 1, true));
    }

    @Test public void partialAmmoAcrossThreeContainers()
    {
        Account a = new Account(levels(90), Set.of(), false, true, Map.of(892,40),
            Map.of(892,10),Map.of(892,50),1,true);
        assertEquals("40 from bank",Trip.location(a,892,100,true));
        assertEquals("In inventory",Trip.location(a,892,60,true));
        assertEquals("Equipped",Trip.location(a,892,50,true));
    }

    @Test public void unknownContainersNeverClaimProgress()
    {
        Account a = new Account(levels(30), Set.of(), false, true, null, stock(385), stock(861),
            1, false, null, null, false, false);
        assertEquals("Checking inventory", new Trip.Supply(a, 385, 1).source);
        assertEquals("Open bank to check", Trip.location(a, 861, 1, true));
    }
}
