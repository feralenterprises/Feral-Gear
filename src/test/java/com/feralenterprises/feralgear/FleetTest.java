package com.feralenterprises.feralgear;

import java.util.*;
import org.junit.Test;
import static com.feralenterprises.feralgear.Catalog.*;
import static com.feralenterprises.feralgear.TestAccounts.*;
import static org.junit.Assert.*;

/** Reproducible property checks, including no-plan routes. No account files. */
public class FleetTest
{
    @Test public void seededRoutes()
    {
        Random r=new Random(491205);
        List<Integer> all=new ArrayList<>(DATA.gear.keySet());
        Collections.sort(all);
        int plans=0, routes=0, switches=0, wild=0;
        List<Long> times=new ArrayList<>();
        for(int i=0;i<24;i++)
        {
            int level=new int[]{1,25,45,65,78,90,99,99}[i%8];
            Map<Integer,Integer> bank=new TreeMap<>();
            for (int n=0;n<40+10*i;n++)
            {
                int id=all.get(r.nextInt(all.size()));
                bank.put(id,DATA.gear.get(id).slot==Slot.AMMUNITION ? 1+r.nextInt(220) : 1);
            }
            for (int id : new int[]{1323,4151,861,892,890,12899,1381,29000,28991,1540,4164,
                 11865,556,557,562,560,558,385,391,3144,13441,2434,139,3024,12695,22209,29824})
                if (r.nextInt(5)!=0) bank.put(id,1+r.nextInt(135));
            Account a=new Account(levels(level),Set.of("REGICIDE","DRAGON_SLAYER_I","DRAGON_SLAYER_II"),
                i%2==0,i%5!=0,bank,Map.of(),Map.of(),1,true);
            Options o=new Options();
            o.swapLimit=1+i%8;
            o.guard=i%3!=1;
            if (i%4==0) o.toggle(892);
            if (i%3==0) o.toggleSupply(385);
            Risk.Policy p=new Risk.Policy(DATA,a,RiskTest.prices(a),o);
            Account normal=o.forPlanning(a);
            for(Fight f:DATA.fights.values())
            for(Planner.Mode mode:Planner.Mode.values())
            {
                long start=System.nanoTime();
                boolean w=Risk.applies(f.name);
                Hybrid k=w?p.build(f,null,mode,i%2==0,i%3==0):
                    new Hybrid(DATA,normal,f,null,mode,i%2==0,i%3==0,o);
                times.add(System.nanoTime()-start);
                routes++;
                if (w) wild++;
                if(k.main!=null) plans++;
                if(k.swap!=null) switches++;
                String why=i+" "+f.name+" "+mode;
                Map<Integer,Integer> needs=new TreeMap<>(Risk.planned(a,k));
                k.supplies.prepot.forEach((id,n)->needs.merge(id,n,Integer::sum));
                for(Map.Entry<Integer,Integer> e:needs.entrySet())
                {
                    int id=e.getKey();
                    assertTrue(why+" over-owned "+id,e.getValue()>0 && e.getValue()<=a.count(id));
                    assertFalse(why,o.skipped(id));
                    if(w) assertFalse(why,p.excluded(id));
                    if (w && o.guard && DATA.gear.containsKey(id) && DATA.gear.get(id).slot == Slot.AMMUNITION)
                        assertTrue(why, p.data.price(id) * e.getValue() <= o.budget);
                }
                assertTrue(why,Hybrid.slots(DATA,k.supplies.pack)+Math.max(0,k.back.size()-k.bring.size())<=28);
                assertTrue(why,Math.max(k.bring.size(),k.back.size())<=o.swapLimit);
                for(Planner.Plan plan:new Planner.Plan[]{k.main,k.swap})
                {
                    if(plan==null) continue;
                    if (w && o.guard) assertTrue(why, plan.equipment.values().stream()
                        .filter(g -> g.slot != Slot.AMMUNITION && p.costly(g.id)).count() <= p.data.slots(o));
                    Gear weapon=plan.equipment.get(Slot.WEAPON);
                    assertFalse(why,weapon.twoHanded && plan.equipment.containsKey(Slot.SHIELD));
                    if(weapon.ammo.length>0) assertTrue(why,weapon.accepts(plan.equipment.get(Slot.AMMUNITION)));
                    for(Gear g:plan.equipment.values()) assertTrue(why,g.usable(a) && needs.containsKey(g.id));
                    assertTrue(why,Double.isFinite(plan.result.dps));
                }
            }
        }
        Collections.sort(times);
        assertEquals(4464,routes);
        System.out.printf(Locale.ROOT,"ROUTES=%d WILD=%d PLANS=%d NO_PLAN=%d SWITCHES=%d P50_US=%d P95_US=%d MAX_US=%d%n",
            routes,wild,plans,routes-plans,switches,times.get(routes/2)/1000,times.get(routes*95/100)/1000,times.get(routes-1)/1000);
    }
}
