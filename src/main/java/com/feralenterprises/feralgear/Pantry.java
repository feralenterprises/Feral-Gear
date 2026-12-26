package com.feralenterprises.feralgear;

import java.util.LinkedHashMap;
import java.util.Map;

/** What the player can leave out of the bag, a whole kind at a time. Separate from Wilderness exclusions. Never hide a rune,
 * quest item or gear variant simply because its name resembles a food or potion. */
final class Pantry
{
    static final Map<Integer,String> GROUPS = new LinkedHashMap<>();
    private static final Map<Integer,Integer> KEYS = new LinkedHashMap<>();

    private static void add(String name, int... ids)
    {
        GROUPS.put(ids[0], name);
        for (int id : ids)
            if (KEYS.put(id,ids[0]) != null) throw new IllegalArgumentException("Duplicate supply " + id);
    }

    static
    {
        add("Prayer potion",2434,139,141,143);
        add("Super restore",3024,3026,3028,3030);
        add("Sanfew serum",10925,10927,10929,10931);
        add("Super combat",12695,12697,12699,12701);
        add("Divine super combat",23685,23688,23691,23694);
        add("Super attack",2436,145,147,149);
        add("Attack potion",2428,121,123,125);
        add("Super strength",2440,157,159,161);
        add("Strength potion",113,115,117,119);
        add("Ranging potion",2444,169,171,173);
        add("Divine ranging",23733,23736,23739,23742);
        add("Bastion",22461,22464,22467,22470);
        add("Magic potion",3040,3042,3044,3046);
        add("Divine magic",23745,23748,23751,23754);
        add("Imbued heart",20724);
        add("Saturated heart",27641);
        add("Extended anti-venom+",29824,29827,29830,29833);
        add("Araxyte venom sack",29784);
        add("Anti-venom+",12913,12915,12917,12919);
        add("Anti-venom",12905,12907,12909,12911);
        add("Antidote++",5952,5954,5956,5958);
        add("Antidote+",5943,5945,5947,5949);
        add("Superantipoison",2448,181,183,185);
        add("Antipoison",2446,175,177,179);
        add("Extended super antifire",22209,22212,22215,22218);
        add("Super antifire",21978,21981,21984,21987);
        add("Stamina",12625,12627,12629,12631);
        add("Manta ray",391);
        add("Anglerfish",13441);
        add("Sea turtle",397);
        add("Dark crab",11936);
        add("Shark",385);
        add("Karambwan",3144);
        add("Monkfish",7946);
        add("Swordfish",373);
        add("Bass",365);
        add("Lobster",379);
        add("Tuna",361);
        add("Salmon",329);
        add("Trout",333);
        add("Blighted manta ray",24589);
        add("Blighted anglerfish",24592);
        add("Blighted karambwan",24595);
        add("Blighted super restore",24598,24601,24603,24605);
        add("Stymphike tartare",33628);
        add("Marlin",32352);
        add("Bluefin",32344);
        add("Tuna potato",7060);
        add("Halibut",32336);
        add("Mushroom potato",7058);
        add("Curry",2011);
        add("Ugthanki kebab",1885);
        add("Yellowfin",32328);
        add("Rainbow crab meat",31703);
        add("Jumbo squid",31564);
        add("Giant krill",32312);
        add("Potato with cheese",6705);
        add("Egg potato",7056);
        add("Swordtip squid",31556);
        add("Chilli potato",7054);
        add("Potato with butter",6703);
        add("Tuna and corn",7068);
        add("Extended antifire",11951,11953,11955,11957);
        add("Antifire",2452,2454,2456,2458);
        add("Battlemage potion",22449,22452,22455,22458);
        add("Rune pouch",12791,24416,27281,27509);
        add("Looting bag",11941,22586);
        add("Fishing explosive",6664);
        add("Blighted entangle sack",24613);
        add("Blighted ancient ice sack",24607);
        add("Lockpick",1523);
        add("Teleport to house",8013);
        add("Royal seed pod",19564);
        add("Ectophial",4251);
        add("City teleports",8007,8008,8009,8010,8011);
        add("Ring of dueling",2552,2554,2556,2558,2560,2562,2564,2566);
        add("Games necklace",3853,3855,3857,3859,3861,3863,3865,3867);
        add("Skills necklace",11968,11970,11105,11107,11109,11111);
        add("Slayer ring",11866,11867,11868,11869,11870,11871,11872,11873);
        add("Burning amulet",21166,21169,21171,21173,21175);
        add("Enchanted lyre",3691,6125,6126,6127);
        add("Zul-andra teleport",12938);
        add("Key master teleport",13249);
        add("Barrows teleport",19629);
        add("Guthixian temple teleport",29684);
        add("Drakan's medallion",22400);
        add("Pendant of Ates",29893);
        add("Giantsoul amulet",30638);
        add("Ring of shadows",28327);
        add("Ghommal's hilt",25926,25928,25930,25932,25934,25936);
    }

    static int key(int id) { return KEYS.getOrDefault(id, 0); }
    static String group(int id) { return GROUPS.get(key(id)); }
}
