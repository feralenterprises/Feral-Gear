package com.feralenterprises.feralgear;

import java.util.Map;
import java.util.Set;
import static com.feralenterprises.feralgear.Catalog.*;

/** Sustained normal attacks. Integer truncation is significant at each bonus stage. */
final class Combat
{
    static final class Result
    {
        /** The most a normal attack does. An enchanted bolt can do more now and then. */
        final int max;
        final int ticks, roll, defence;
        final double accuracy, dps;
        /** What one attack does on average, misses included, and the same without what the bolt adds. */
        final double blow, plain;

        Result(int max, int ticks, int roll, int defence, double accuracy, double blow, double plain, double pace)
        {
            this.max = max;
            this.ticks = ticks;
            this.roll = roll;
            this.defence = defence;
            this.accuracy = accuracy;
            this.blow = blow;
            this.plain = plain;
            dps = blow / (pace * 0.6);
        }
    }

    // Weapons that do more than their numbers say.
    private static final int SCYTHE = 22325, SANGUINESTI = 22323, SHADOW = 27275, WAND = 30070, FANG = 26219, SOULREAPER = 28338,
        MACUAHUITL = 28997, COLOSSAL = 27021, TONALZTICS = 28922, DARK_BOW = 11235, OBLIGATOR = 34715, TWINFLAME = 30634,
        HARMONISED = 24423, BREACHING = 25981, AMASCUT = 30891, BARRONITE = 25641, GRANITE_HAMMER = 21742, VERAC = 4755,
        ZARYTE = 26374, ASCENSION = 34681;
    /** Torag's hammers, sulphur blades, glacial temotli and earthbound tecpatl hit twice for half. */
    private static final Set<Integer> PAIRED = Set.of(4747, 29084, 29889, 30957);
    private static final Set<Integer> DEMONBANE = Set.of(2402, 6746, 19675, 29589, 29577);
    private static final Set<Integer> KERIS = Set.of(10581, 25979, BREACHING, 27287, 27291, AMASCUT);
    /** These staves do a tenth more with ordinary spells. */
    private static final Set<Integer> SMOKE = Set.of(11998, 12000, TWINFLAME);
    private static final Set<Integer> QUIVERS = Set.of(28951, 28902, 28955);
    private static final int TOME_FIRE = 20714, TOME_WATER = 25574, TOME_EARTH = 30064, BRIMSTONE = 22975, CONFLICTION = 31106, CHAOS_GAUNTLETS = 777;

    static int base(Map<Slot, Gear> gear, Slot slot)
    {
        Gear item = gear.get(slot);
        return item == null ? 0 : item.base;
    }

    static boolean voidActive(Map<Slot, Gear> gear, Style style)
    {
        int body = base(gear, Slot.BODY), legs = base(gear, Slot.LEGS);
        return (body == 8839 || body == 13072) && (legs == 8840 || legs == 13073)
            && base(gear, Slot.HANDS) == 8842 &&
            base(gear, Slot.HEAD) == (style == Style.MELEE ? 11665 : style == Style.MAGIC ? 11663 : 11664);
    }

    static boolean obsidian(int weapon)
    {
        return weapon == 6523 || weapon == 6525 || weapon == 6527 || weapon == 6528;
    }

    static boolean crystal(int weapon)
    {
        return weapon == 25865 || weapon == 25867 || weapon == 23983;
    }

    static boolean taskHead(int head, Style style)
    {
        return head == 11865 || head == 11784 ||
            style == Style.MELEE && (head == 11864 || head == 8921);
    }

    static boolean salve(Encounter boss, int neck, Style style)
    {
        return boss.traits.contains("undead") && (neck == 12018 || neck == 12017 ||
            style == Style.MELEE && (neck == 4081 || neck == 10588));
    }

    static boolean strengthRanged(int weapon)
    {
        return weapon == 29000 || weapon == 29305;
    }

    static boolean wildernessWeapon(int weapon, Style style)
    {
        switch (style)
        {
            case MELEE: return weapon == 22545 || weapon == 27660;
            case RANGED: return weapon == 22550 || weapon == 27655;
            default: return weapon == 22555 || weapon == 27665 || weapon == 27679 || weapon == 27788;
        }
    }

    static String prayer(Style style, int level)
    {
        switch (style)
        {
            case RANGED: return level >= 44 ? "Eagle Eye" : "None";
            case MAGIC: return level >= 45 ? "Mystic Might" : "None";
            default: return level >= 34 ? "Incredible Reflexes + Ultimate Strength" : "None";
        }
    }

    static Result calculate(Account account, Encounter boss, Map<Slot, Gear> gear,
                            Attack attack, Cast spell, boolean task, boolean pray)
    {
        Gear main = gear.get(Slot.WEAPON);
        int weapon = main.base;
        int head = base(gear, Slot.HEAD);
        int neck = base(gear, Slot.NECK);
        int body = base(gear, Slot.BODY);
        int legs = base(gear, Slot.LEGS);
        boolean elite = body == 13072 && legs == 13073;
        boolean melee = attack.style == Style.MELEE;
        boolean magic = attack.style == Style.MAGIC;
        task = task && Slayer.supported(boss.name);
        boolean strengthRanged = strengthRanged(weapon);
        boolean salve = salve(boss, neck, attack.style);
        boolean enhanced = salve && (neck == 12018 || neck == 10588);
        boolean slayer = !salve && task && taskHead(head, attack.style);
        boolean wild = Risk.inWilderness(boss.name) && wildernessWeapon(weapon, attack.style);
        boolean useVoid = voidActive(gear, attack.style);
        boolean boosted = pray && !prayer(attack.style, account.levels[Account.PRAYER]).equals("None");
        int accuracyBonus = 0;
        int strengthBonus = 0;
        for (Gear part : gear.values())
        {
            accuracyBonus += part.bonuses[attack.offence];
            strengthBonus += melee || strengthRanged ? part.melee : magic ? part.magicTenths : part.ranged;
        }
        Gear ammo = gear.get(Slot.AMMUNITION);
        boolean ranged = !melee && !magic, loaded = ranged && main.ammo.length > 0 && ammo != null && main.accepts(ammo);
        if (loaded && QUIVERS.contains(base(gear, Slot.CAPE)) && (main.pattern.equals("bow") && !strengthRanged || ammo.bolts()))
        {
            accuracyBonus += 10;
            strengthBonus++;
        }
        boolean demon = boss.traits.contains("demon"), dragon = boss.traits.contains("dragon"), kalphite = boss.traits.contains("kalphite");
        int ticks = main.ticks;
        int weakRoll = 0, weakHit = 0, setRoll = 0, setHit = 0;
        boolean wand = weapon == WAND && !ranged && dragon;
        int roll;
        int max;
        if (magic)
        {
            int level = account.levels[Account.MAGIC];
            int effective = boost(level, boosted) + (spell == null ? 11 : 9);
            if (useVoid) effective = effective * 29 / 20;
            if (weapon == SHADOW)
            {
                accuracyBonus *= 3;
                strengthBonus = Math.min(1000, strengthBonus * 3);
            }
            if (salve) strengthBonus += enhanced ? 200 : 150;
            if (useVoid && elite) strengthBonus += 50;
            if (boosted) strengthBonus += 20;
            if (spell != null)
            {
                ticks = weapon == TWINFLAME ? 6 : weapon == HARMONISED ? 4 : 5;
                if (SMOKE.contains(weapon)) strengthBonus += 100;
            }
            roll = effective * Math.max(0, accuracyBonus + 64);
            boolean weak = spell != null && boss.weakness == spell.element;
            if (weak) weakRoll = roll * boss.severity / 100;
            if (spell != null && SMOKE.contains(weapon)) roll = roll * 11 / 10;
            int hit = spell == null ? poweredHit(weapon, level) : spell.spell.hit(level);
            if (spell != null && spell.spell == Spell.BOLT && base(gear, Slot.HANDS) == CHAOS_GAUNTLETS) hit += 3;
            if (spell != null && spell.element.amulet(neck)) hit += 2;
            if (weak) weakHit = hit * boss.severity / 100;
            max = hit * (1000 + strengthBonus) / 1000;
        }
        else
        {
            int aim = boost(account.levels[melee ? Account.ATTACK : Account.RANGED], boosted) + 8;
            int power = boost(account.levels[melee || strengthRanged ? Account.STRENGTH : Account.RANGED], boosted) + 8;
            // An axe that has been swinging for a while: five stacks of six percent, taken from the bare level.
            if (weapon == SOULREAPER) power += account.levels[Account.STRENGTH] * 30 / 100;
            switch (attack.stance)
            {
                case "accurate": aim += 3; break;
                case "aggressive": power += 3; break;
                case "controlled": aim++; power++; break;
                case "rapid": ticks--; break;
                default: break;
            }
            if (useVoid)
            {
                aim = aim * 11 / 10;
                power = elite && !melee ? power * 9 / 8 : power * 11 / 10;
            }
            roll = aim * Math.max(0, accuracyBonus + 64);
            max = (power * (strengthBonus + 64) + 320) / 640;
            if (crystal(weapon))
            {
                int pieces = (head == 23971 ? 1 : 0) + (body == 23975 ? 3 : 0) + (legs == 23979 ? 2 : 0);
                roll = roll * (20 + pieces) / 20;
                max = max * (40 + pieces) / 40;
            }
            if (obsidian(weapon) && head == 21298 && body == 21301 && legs == 21304)
            {
                setRoll = roll / 10;
                setHit = max / 10;
            }
        }

        if (wand && !salve) roll = roll * 7 / 4;
        if (salve || slayer)
        {
            if (enhanced) roll = roll * 6 / 5;
            else if (melee || salve && !magic) roll = roll * 7 / 6;
            else roll = roll * 23 / 20;
        }
        // Atlatl and hunter's spear use ranged accuracy but melee-style damage bonuses.
        boolean meleePower = melee || strengthRanged;
        boolean damageSalve = salve || strengthRanged && salve(boss, neck, Style.MELEE);
        boolean damageTask = !damageSalve && task && taskHead(head, meleePower ? Style.MELEE : attack.style);
        boolean rangedTask = damageTask && !meleePower && !magic;
        if (damageSalve || damageTask)
        {
            boolean full = damageSalve && (neck == 12018 || neck == 10588);
            boolean sixth = meleePower || damageSalve && !magic;
            int numerator = full ? 6 : sixth ? 7 : 23;
            int denominator = full ? 5 : sixth ? 6 : 20;
            // Ranged dragonbane and demonbane damage stack additively with the task bonus.
            if (rangedTask && weapon == 21012 && boss.traits.contains("dragon")) numerator += 5;
            if (rangedTask && weapon == 29591 && boss.traits.contains("demon")) numerator += 6;
            if (rangedTask && wild) numerator += 10;
            if (!(magic && damageSalve)) max = max * numerator / denominator;
        }
        // Obsidian armour adds a tenth of the bare roll and hit, whatever else is worn.
        roll += setRoll;
        max += setHit;
        // The Wiki calculator combines ranged task damage with the ether bonus before rounding.
        if (wild)
        {
            roll = roll * 3 / 2;
            if (!rangedTask) max = max * 3 / 2;
        }
        if (wand)
        {
            if (salve) roll = roll * 7 / 4;
            max = max * 7 / 5;
        }
        int shield = base(gear, Slot.SHIELD);
        if (spell != null && shield == TOME_WATER && spell.element == Cast.Element.WATER) roll = roll * 6 / 5;
        // Weakness adds a share of the unboosted roll and hit, after every multiplier.
        roll += weakRoll;
        max += weakHit;
        if (spell != null && shield == (spell.element == Cast.Element.FIRE ? TOME_FIRE : spell.element == Cast.Element.WATER ? TOME_WATER :
            spell.element == Cast.Element.EARTH ? TOME_EARTH : -1)) max = max * 11 / 10;
        if (dragon)
        {
            if (weapon == 22978 || weapon == 21012)
            {
                roll = roll * (weapon == 22978 ? 120 : 130) / 100;
                if (!rangedTask) max = max * (weapon == 22978 ? 120 : 125) / 100;
            }
        }
        if (demon)
        {
            int bonus = weapon == 29591 ? 30 : weapon == 19675 || weapon == 29589 ? 70 : weapon == 2402 || weapon == 6746 ? 60 : weapon == 29577 ? 5 : 0;
            if (boss.name.equals("Duke Sucellus")) bonus = bonus * 7 / 10;
            else if (boss.name.equals("Yama")) bonus = bonus * 12 / 10;
            roll = roll * (100 + bonus) / 100;
            if (!rangedTask) max = max * (100 + bonus) / 100;
        }
        if (kalphite && KERIS.contains(weapon))
        {
            if (weapon == BREACHING) roll = roll * 133 / 100;
            max = max * (weapon == AMASCUT ? 115 : 133) / 100;
        }
        if (boss.traits.contains("golem") && (weapon == BARRONITE || weapon == GRANITE_HAMMER))
        {
            if (weapon == GRANITE_HAMMER) roll = roll * 13 / 10;
            max = max * (weapon == GRANITE_HAMMER ? 130 : 115) / 100;
        }
        if (weapon == COLOSSAL) max += Math.min(10, boss.size * 2);
        if (weapon == 20997)
        {
            int scale = Math.min(250, Math.max(boss.magic, boss.spellAttack));
            roll = roll * twisted(scale, 10, 140) / 100;
            max = max * twisted(scale, 14, 250) / 100;
        }
        if (weapon == 28792 || weapon == 28794) max += 10;
        if (attack.type.equals("crush"))
        {
            int pieces = (head == 24419 ? 1 : 0) + (body == 24420 ? 2 : 0) + (legs == 24421 ? 2 : 0);
            roll = roll * (200 + pieces) / 200;
            max = max * (200 + pieces) / 200;
        }
        // The Titans hardly guard against arrows and bolts while they are out of reach.
        if (ranged && boss.name.startsWith("Royal Titans")) roll *= 6;
        int targetLevel = magic ? boss.magic : boss.defence;
        int defence = (targetLevel + 9) * Math.max(0, boss.bonuses[attack.defence] + 64);
        double accuracy = weapon == FANG && attack.type.equals("stab") ? twice(roll, defence) : once(roll, defence);
        if (magic && base(gear, Slot.HANDS) == CONFLICTION && !main.twoHanded)
        {
            double again = twice(roll, defence);
            accuracy = again / (1 + again - accuracy);
        }
        // Corp takes half from everything but magic and a spear or halberd on stab.
        boolean half = boss.name.equals("Corporeal Beast") && !magic && !(attack.type.equals("stab") &&
            (weapon == FANG || main.name.endsWith("halberd") || main.name.contains("spear") && weapon != 28988));
        // A Tormented Demon's shield takes a fifth off everything but demonbane and the abyssal weapons.
        boolean shielded = boss.name.equals("Tormented Demon") && !(ranged && weapon == 29591) &&
            !(melee && (DEMONBANE.contains(weapon) || main.name.startsWith("Abyssal")));
        Target target = new Target(boss, magic ? 0 : boss.armour, half, shielded);
        double blow, pace = ticks;
        int top = target.most(max);
        if (melee && weapon == SCYTHE)
        {
            top = 0;
            double sum = 0;
            for (int i = 0; i < Math.min(3, boss.size); i++)
            {
                top += target.most(max >> i);
                sum += target.mean(0, max >> i);
            }
            blow = accuracy * sum;
        }
        else if (melee && weapon == MACUAHUITL)
        {
            // The second hit only comes when the first one lands.
            blow = accuracy * (target.mean(0, max / 2) + accuracy * target.mean(0, max - max / 2));
            if (head == 29028 && body == 29022 && legs == 29025) pace -= accuracy / 3 + accuracy * accuracy * 2 / 9;
            top = target.most(max / 2) + target.most(max - max / 2);
        }
        else if (melee && PAIRED.contains(weapon))
        {
            blow = accuracy * (target.mean(0, max / 2) + target.mean(0, max - max / 2));
            top = target.most(max / 2) + target.most(max - max / 2);
        }
        else if (melee && weapon == FANG)
        {
            // Never a feeble hit and never the very best one.
            int low = max * 3 / 20;
            blow = accuracy * target.mean(low, max - low);
            top = target.most(max - low);
        }
        else if (melee && weapon == OBLIGATOR)
        {
            // Big targets take more, and it picks the best of a few rolls when they guard worst against crush.
            max = max * (boss.size < 2 ? 100 : boss.size == 2 ? 120 : 140) / 100;
            int rolls = 2 + (boss.bonuses[0] > boss.bonuses[2] ? 1 : 0) + (boss.bonuses[1] > boss.bonuses[2] ? 1 : 0);
            blow = accuracy * target.best(max, rolls);
            top = target.most(max);
        }
        else if (ranged && weapon == TONALZTICS)
        {
            int one = max - max / 4;
            blow = accuracy * 2 * target.mean(0, one);
            top = 2 * target.most(one);
        }
        else if (ranged && weapon == DARK_BOW)
        {
            blow = accuracy * 2 * target.mean(0, max);
            top = 2 * target.most(max);
        }
        else if (loaded && ammo.enchantment != null)
            blow = bolt(ammo.enchantment, account.levels[Account.RANGED], boosted, weapon, max, accuracy, target);
        else if (melee && obsidian(weapon) && neck == 11128)
        {
            // The berserker necklace adds a fifth to each hit.
            double sum = 0;
            for (int i = 0; i <= max; i++) sum += target.limit(Math.max(1, i * 6 / 5));
            blow = accuracy * sum / (max + 1);
            top = target.most(max * 6 / 5);
        }
        else
        {
            double hit = target.mean(0, max);
            if (weapon == SANGUINESTI)
            {
                // One hit in five does eight more.
                hit = .8 * hit + .2 * target.mean(8, max + 8);
                top = target.most(max + 8);
            }
            else if (weapon == TWINFLAME && spell != null && spell.spell != Spell.STRIKE && spell.spell != Spell.SURGE)
            {
                // A second flame does two fifths of the first.
                for (int i = 0; i <= max; i++) hit += Math.max(1, i) * 4 / 10 / (max + 1.0);
                top += max * 4 / 10;
            }
            // One stab in fifty-one does three times as much.
            if (melee && kalphite && KERIS.contains(weapon)) hit = (hit * 53 - 2.0 / (max + 1)) / 51;
            blow = accuracy * hit;
            // A quarter of the hits go straight through any armour.
            if (melee && weapon == VERAC && head == 4753 && body == 4757 && legs == 4759) blow = blow * .75 + .25 * target.mean(1, max + 1);
        }
        if (magic && base(gear, Slot.RING) == BRIMSTONE && accuracy > 0)
            blow *= .75 + .25 * once(roll, defence * 9 / 10) / once(roll, defence);
        return new Result(top, Math.max(1, ticks), roll, defence, accuracy, blow, loaded ? accuracy * target.mean(0, max) : blow, Math.max(1, pace));
    }

    /** How much health the boss has left when these bolts start to do more than ruby bolts do, or 0 when they never do. */
    static int turn(Encounter boss, int weapon, Result ruby, Result other)
    {
        double share = weapon == ZARYTE ? .22 : .2, cap = weapon == ZARYTE ? 110 : 100;
        double extra = (other.blow - .94 * ruby.plain) / .06;
        return extra <= 0 ? 0 : extra >= cap ? boss.hitpoints : (int) Math.min(boss.hitpoints, extra / share);
    }

    private static double once(double roll, double defence)
    {
        return roll > defence ? 1 - (defence + 2.0) / (2 * (roll + 1)) : roll / (2.0 * (defence + 1));
    }

    /** The better of two tries against one defence roll. */
    private static double twice(double roll, double defence)
    {
        return roll > defence ? 1 - (defence + 2) * (2 * defence + 3) / (roll + 1) / (roll + 1) / 6 :
            roll * (4 * roll + 5) / 6 / (roll + 1) / (defence + 1);
    }

    /** What one bolt does on average, with its enchantment going off now and then. */
    private static double bolt(Enchantment kind, int level, boolean boosted, int weapon, int max, double accuracy, Target target)
    {
        boolean zaryte = weapon == ZARYTE;
        double plain = target.mean(0, max), half = weapon == ASCENSION ? .5 : 1;
        boolean fiery = target.boss.traits.contains("fiery");
        switch (kind)
        {
            case RUBY: return ruby(target, zaryte, accuracy * plain);
            case DIAMOND: return .1 * half * target.mean(0, max * (zaryte ? 126 : 115) / 100) + (1 - .1 * half) * accuracy * plain;
            case ONYX: return target.boss.traits.contains("undead") ? accuracy * plain :
                accuracy * (.11 * half * target.mean(0, max * (zaryte ? 132 : 120) / 100) + (1 - .11 * half) * plain);
            case DRAGONSTONE:
                if (fiery || target.boss.traits.contains("dragon")) return accuracy * plain;
                int breath = level * 2 / (zaryte ? 9 : 10);
                return accuracy * (.94 * plain + .06 * target.mean(breath, max + breath));
            default:
                double chance = kind == Enchantment.OPAL ? .05 : .06;
                int extra = kind == Enchantment.OPAL ? level / (zaryte ? 9 : 10) : level / ((fiery ? 15 : 20) - (zaryte ? 2 : 0));
                return accuracy * ((1 - chance) * plain + chance * target.mean(extra, max + extra)) + (1 - accuracy) * chance * target.ceiling(extra + target.armour);
        }
    }

    /** A ruby bolt takes a fifth of what health is left, so it is weighed over the whole fight and not on a fresh target. */
    private static double ruby(Target target, boolean zaryte, double normal)
    {
        double share = zaryte ? .22 : .2, cap = target.ceiling(zaryte ? 110 : 100), rest = .94 * normal, hp = target.boss.hitpoints;
        if (hp <= 0 || rest <= 0) return rest;
        double full = Math.min(hp, cap / share), growth = .06 * share;
        return hp / (Math.log1p(growth * full / rest) / growth + (hp - full) / (rest + .06 * cap));
    }

    /** What reaches the boss of a hit: flat armour, Zulrah's limit, Corp's thick hide and a demon's shield. */
    private static final class Target
    {
        final Encounter boss;
        /** Taken off every hit but magic. Below zero it adds to them. */
        private final int armour;
        private final boolean half, shielded, zulrah;

        Target(Encounter boss, int armour, boolean half, boolean shielded)
        {
            this.boss = boss;
            this.armour = armour;
            this.half = half;
            this.shielded = shielded;
            zulrah = boss.name.startsWith("Zulrah");
        }

        double limit(int damage)
        {
            int left = Math.max(0, damage - armour);
            return zulrah && left > 50 ? 47.5 : half ? left / 2 : shielded ? Math.max(1, left * 4 / 5) : left;
        }

        /** An effect of its own goes through Corp's hide. */
        double ceiling(int damage)
        {
            return zulrah ? Math.min(47.5, damage) : shielded ? damage * 4 / 5 : Math.max(0, damage - armour);
        }

        int most(int damage)
        {
            int left = Math.max(0, Math.max(1, damage) - armour);
            return zulrah ? Math.min(50, left) : half ? left / 2 : shielded ? Math.max(1, left * 4 / 5) : left;
        }

        /** The average of every hit from low to high. An accurate zero counts as one. */
        double mean(int low, int high)
        {
            if (high <= 0) return 0;
            if (armour == 0 && !half && !shielded && (!zulrah || high <= 50)) return low > 0 ? (low + high) / 2.0 : high / 2.0 + 1.0 / (high + 1);
            double sum = 0;
            for (int i = low; i <= high; i++) sum += limit(Math.max(1, i));
            return sum / (high - low + 1);
        }

        /** The average of the best of a few rolls. */
        double best(int max, int rolls)
        {
            double sum = 0, below = 0;
            for (int i = 0; i <= max; i++)
            {
                double upTo = Math.pow((i + 1.0) / (max + 1), rolls);
                sum += (upTo - below) * limit(Math.max(1, i));
                below = upTo;
            }
            return sum;
        }
    }

    private static int boost(int level, boolean enabled)
    {
        return enabled ? level * 115 / 100 : level;
    }

    private static int twisted(int level, int factor, int ceiling)
    {
        int offset = 3 * level / 10 - 10 * factor;
        int percent = ceiling + (3 * level - factor) / 100 - offset * offset / 100;
        return Math.max(0, Math.min(ceiling, percent));
    }

    private static int poweredHit(int id, int level)
    {
        int third = level / 3;
        switch (id)
        {
            case 28796: return third + 5;
            case 12899: case 22292: return third - 2;
            case 22323: return third;
            case 27275: return third + 1;
            case 31113: case 27665: return third - 6;
            case 22555: return third - 8;
            case 28585: return (8 * level + 96) / 37;
            default: return third - 5;
        }
    }
}
