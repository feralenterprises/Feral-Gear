package com.feralenterprises.feralgear;

import java.util.*;
import net.runelite.client.plugins.banktags.BankTagsConfig;
import org.junit.Test;
import static com.feralenterprises.feralgear.Catalog.*;
import static com.feralenterprises.feralgear.Session.*;
import static com.feralenterprises.feralgear.TestAccounts.*;
import static org.junit.Assert.*;

public class AcceptanceTest
{
    static Account owned(Map<Integer,Integer> bank)
    {
        return new Account(levels(99), Set.of("DRAGON_SLAYER_I","DRAGON_SLAYER_II","REGICIDE"),
            false,true,bank,Map.of(),Map.of(),1,true);
    }

    private Hybrid kit(Account a, String boss, Style style, Planner.Mode mode)
    {
        return new Hybrid(DATA, a, DATA.fights.get(boss), style, mode, true, false, new Options());
    }

    @Test public void finishingToolCanBeTheOnlyWeapon()
    {
        for (int id : new int[]{1351,1359,13241})
        {
            Account a=owned(stock(id));
            Hybrid k=kit(a,"Bryophyta",Style.MELEE,Planner.Mode.DPS);
            assertNotNull(k.main);
            assertFalse(k.supplies.pack.containsKey(id));
            assertEquals(1,Risk.planned(a,k).get(id).intValue());
            assertFalse(k.supplies.missing.stream().anyMatch(s->s.contains("secateurs")));
        }
    }

    @Test public void masksAreComparedInsideProtectionRule()
    {
        for (Planner.Mode mode : Planner.Mode.values())
        for (int gear : new int[]{0,1,2})
        {
            Map<Integer,Integer> items = stock(4151,10828);
            if (gear >= 1) items.put(4164,1);
            if (gear == 2) items.put(11865,1);
            Hybrid k=kit(owned(items),"Thermonuclear smoke devil",Style.MELEE,mode);
            assertEquals(gear==0,k.supplies.missing.stream().anyMatch(s->s.contains("against the smoke")));
            if (gear>0) assertEquals(gear==2?11865:4164,k.main.equipment.get(Slot.HEAD).id);
        }
    }

    @Test public void shieldsKeepTheWarningWithoutCoverage()
    {
        for (Planner.Mode mode : Planner.Mode.values())
        for (int gear : new int[]{0,1,2})
        {
            Map<Integer,Integer> items = stock(4151,12954);
            if (gear >= 1) items.put(1540,1);
            if (gear == 2) items.put(11283,1);
            Hybrid k=kit(owned(items),"Vorkath",Style.MELEE,mode);
            assertEquals(gear==0,k.supplies.missing.stream().anyMatch(s->s.contains("dragonfire")));
            if (gear>0) assertEquals(gear==2?11283:1540,k.main.equipment.get(Slot.SHIELD).id);
        }
    }

    @Test public void zeroBonusDartsInBothDirections()
    {
        for (int darts : new int[]{1,99,100,600})
        for (Style start : new Style[]{Style.RANGED,Style.MAGIC})
        {
            Account a=owned(Map.of(29000,1,28991,darts,12899,1));
            Hybrid k=kit(a,"Zulrah",start,Planner.Mode.BALANCED);
            assertNotNull(k.swap);
            assertEquals(Math.min(300,darts),k.amount(DATA.gear.get(28991)));
            assertEquals(Math.min(300,darts),Risk.planned(a,k).get(28991).intValue());
            assertEquals(darts<100,k.supplies.missing.stream().anyMatch(s->s.contains("shots")));
        }
    }

    @Test public void sustainableStacksAndSpellTiers()
    {
        Account a=owned(Map.of(861,1,890,1000,892,1));
        Hybrid k=kit(a,"Scurrius",Style.RANGED,Planner.Mode.DPS);
        assertEquals(890,k.main.equipment.get(Slot.AMMUNITION).id);
        assertTrue(k.supplies.notes.stream().anyMatch(s->s.contains("Start with your")));
        assertEquals(Spell.BLAST,Spell.choose(owned(Map.of(21880,1,560,100)),1381));
        assertEquals(Spell.SURGE,Spell.choose(owned(Map.of(21880,1)),1381));
    }

    @Test public void comboReserveExchangesFoodWithoutInventingStock()
    {
        for (int n : new int[]{0,1,2,4,40})
        {
            Map<Integer,Integer> stock=stock(4151);
            stock.put(385,60);
            if (n>0) stock.put(3144,n);
            Account a=owned(stock);
            Hybrid k=kit(a,"Vorkath",Style.MELEE,Planner.Mode.DPS);
            assertEquals(Math.min(n,4),k.supplies.pack.getOrDefault(3144,0).intValue());
            assertEquals(28-Math.min(n,4),k.supplies.pack.get(385).intValue());
            assertFalse(kit(a,"Scurrius",Style.MELEE,Planner.Mode.DPS).supplies.pack.containsKey(3144));
            Options o=new Options(); o.toggleSupply(3144);
            assertFalse(kit(o.forPlanning(a),"Vorkath",Style.MELEE,Planner.Mode.DPS).supplies.pack.containsKey(3144));
        }
    }

    @Test public void foodBeforeOverheal()
    {
        for (int n : new int[]{11,12,28,29})
        {
            Hybrid k=kit(owned(Map.of(13441,n,4151,1)),"Vorkath",Style.MELEE,Planner.Mode.DPS);
            assertEquals(Math.min(n,28),k.supplies.pack.get(13441).intValue());
            assertEquals("one to eat at the bank, once the bag is full",n>28,k.supplies.prepot.containsKey(13441));
            assertEquals(n<12,k.supplies.missing.stream().anyMatch(s->s.contains("x Food")));
        }
    }

    @Test public void budgetClampsAtBoundaryWithAndWithoutProtection()
    {
        for (boolean guard : new boolean[]{false,true})
        for (int slots : new int[]{0,3})
        for (int n : new int[]{49,50,51,99,100,101,500})
        {
            Account a=owned(Map.of(861,1,892,n));
            Risk.Data d=new Risk.Data(Map.of(861,new Risk.Quote("Bow",500,861,true),
                892,new Risk.Quote("Arrow",2000,892,true)),false,false,false,false,"",true);
            Options o=new Options();
            o.guard=guard; o.protectedSlots=slots;
            Risk.Policy policy=new Risk.Policy(DATA,a,d,o);
            Fight f=DATA.fights.get("King Black Dragon");
            Hybrid k=policy.build(f,Style.RANGED,Planner.Mode.DPS,false,false);
            assertNotNull(k.main);
            int count=Math.min(guard?50:300,n);
            assertEquals(count,k.amount(k.main.equipment.get(Slot.AMMUNITION)));
            assertEquals(count,Risk.planned(a,k).get(892).intValue());
            assertEquals(500+2000L*count,new Risk.Estimate(Risk.planned(a,k),policy).exposed(0));
            o.toggle(892);
            assertNull(new Risk.Policy(DATA,a,d,o).build(f,Style.RANGED,Planner.Mode.DPS,false,false).main);
        }
    }

    @Test public void conditionalRepairsNeverConsumeAProtectedUnit()
    {
        Account a=player(99,24178,24180,24182,24184,24223,4151);
        Options o=new Options();
        Risk.Policy p=new Risk.Policy(DATA,a,RiskTest.prices(a),o);
        Risk.Estimate e=new Risk.Estimate(a.stock,p);
        assertEquals(930000,e.shallowRepairs);
        assertEquals(2500000,e.deepRepairs);
        assertEquals(List.of(4151),e.protectedItems(4));
        assertFalse(p.eligible(null).stock.containsKey(24178));
        o.budget=500000;
        assertTrue(p.eligible(Set.of()).stock.containsKey(24178));
        assertEquals(0,Risk.repair(6570));
        assertEquals(0,Risk.repair(27003));
    }

    @Test public void explicitControlsStickToEachFight()
    {
        Memory store=new Memory();
        Session s=new Session(DATA,store);
        s.observe("one",HybridTest.kit(),true,1);
        s.act(Action.SELECT,"Zulrah");
        s.act(Action.LIMIT,"2");
        s.act(Action.DPS,"");
        s.act(Action.HYBRID,"");
        View b=s.act(Action.SELECT,"Vorkath");
        assertEquals(Planner.Mode.BALANCED,b.mode);
        assertEquals(4,b.options.swapLimit);
        assertTrue(b.options.hybrid);
        s=new Session(DATA,store);
        assertEquals("Vorkath",s.observe("one",HybridTest.kit(),true,2).fight.name);
        View z=s.act(Action.SELECT,"Zulrah");
        assertEquals(2,z.options.swapLimit);
        assertFalse(z.options.hybrid);
        assertEquals(Planner.Mode.DPS,z.mode);
    }

    @Test public void excludeAllDosesButPreserveRestockAndAccountBoundaries()
    {
        Memory store=new Memory();
        Session s=new Session(DATA,store);
        Account a=owned(Map.of(2434,1,139,2,141,2,143,1,3024,4,11936,20,385,20,4151,1));
        s.observe("one",a,true,1);
        s.act(Action.SELECT,"Vorkath");
        s.act(Action.SUPPLY,"139");
        View v=s.act(Action.SUPPLY,"11936");
        assertTrue(v.supplies.pack.containsKey(385));
        assertTrue(v.supplies.pack.containsKey(3024));
        for (int id : new int[]{2434,139,141,143,11936}) assertFalse(v.supplies.pack.containsKey(id));
        assertTrue(v.shelf.items.contains(2434));
        s=new Session(DATA,store);
        assertEquals(2,s.observe("one",a,true,2).options.supplies.length);
        assertTrue(s.act(Action.SUPPLY,"2434").supplies.pack.containsKey(2434));
        assertTrue(s.act(Action.SUPPLY,"3024").supplies.pack.containsKey(139));
        assertEquals(0,s.observe("two",a,true,3).options.supplies.length);
    }

    @Test public void pouchIsPhysicalExactlyOnceAndNeverCreatesLooseBankRunes()
    {
        Map<Integer,Integer> bag=Map.of(27509,1);
        Pouch pouch=Pouch.read(bag,i->i+1,i->new int[]{100,20,40,15}[i],i->new int[]{0,556,557,560,562}[i]);
        Account a=new Account(levels(99),Set.of(),false,true,Map.of(1381,1,560,60),bag,Map.of(),
            1,true,null,null,true,true,false,pouch);
        Session session=new Session(DATA,new Memory());
        session.observe("one",a,true,1);
        session.act(Action.SELECT,"Zulrah");
        View v=session.act(Action.MAGIC,"");
        assertEquals(Spell.BLAST,v.plan.spell);
        assertEquals(1,v.supplies.pack.get(27509).intValue());
        assertEquals("what is in the pouch counts, and the rest goes in as well",Map.of(560,100),v.supplies.inside);
        assertEquals(Map.of(560,60),v.supplies.unfilled());
        assertFalse(v.supplies.pack.containsKey(560));
        assertTrue(v.bankIds(false).contains(560));
        assertEquals(60,v.account.count(560));
        assertFalse(v.bankIds(false).contains(27509));
        v=session.observe("one",owned(Map.of(1381,1,560,60,27509,1)),true,2);
        assertFalse(v.supplies.pack.containsKey(27509));
        assertTrue(v.supplies.missing.stream().anyMatch(s->s.contains("40 x Death rune")));
        assertSame(Pouch.NONE,Pouch.read(bag,i->1,i->3,i->560));
        assertSame(Pouch.NONE,Pouch.read(bag,i->1,i->16001,i->560));
        assertSame(Pouch.NONE,Pouch.read(Map.of(12791,1,24416,1),i->1,i->3,i->560));
    }

    @Test public void nativePreferenceSurvivesOpenCloseManualChoiceAndProfileChange()
    {
        for (boolean remember : new boolean[]{true,false})
        {
            class Config implements BankTagsConfig
            {
                String value="Slayer";
                public boolean rememberTab() {return remember;}
                public String tab() {return value;}
                public void tab(String name) {value=name;}
                public void position(int n) {}
            }
            Config c=new Config();
            Object[] profile={new Object()};
            BankViews.preserve(c,()->profile[0],"fg-temp",()->c.tab("fg-temp"));
            assertEquals("Slayer",c.tab());
            BankViews.preserve(c,()->profile[0],"",()->c.tab(""));
            assertEquals("Slayer",c.tab());
            BankViews.preserve(c,()->profile[0],"fg-temp",()->c.tab("Raids"));
            assertEquals("Raids",c.tab());
            BankViews.preserve(c,()->profile[0],"",()->{profile[0]=new Object();c.tab("");});
            assertEquals("",c.tab());
        }
    }
}
