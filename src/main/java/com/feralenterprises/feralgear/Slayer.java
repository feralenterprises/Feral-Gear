package com.feralenterprises.feralgear;

import java.util.Objects;
import static net.runelite.api.gameval.DBTableID.SlayerTask.Row.*;
import static net.runelite.api.gameval.DBTableID.SlayerArea.Row.*;

/** An active assignment is identified by its game database row, never by the item being worn. */
final class Slayer
{
    static final Slayer NONE = new Slayer(0, 0, 0);
    static final Slayer UNKNOWN = new Slayer(-1, 0, 0);
    private static final int KRYSTILIA = 7, KONAR = 8;
    final int target, master, area;

    Slayer(int target, int master, int area)
    {
        this.target = target;
        this.master = master;
        this.area = area;
    }

    @Override public boolean equals(Object other)
    {
        if (!(other instanceof Slayer)) return false;
        Slayer that = (Slayer) other;
        return target == that.target && master == that.master && area == that.area;
    }

    @Override public int hashCode() { return Objects.hash(target, master, area); }

    static boolean supported(String name)
    {
        switch (Fight.title(name))
        {
            case "Yama": case "Hespori": case "The Hueycoatl": case "Corporeal Beast": case "Nex":
            case "The Nightmare": case "Phosani's Nightmare": case "Doom of Mokhaiotl": case "Mad Angel":
            case "Eclipse Moon": case "Blue Moon": case "Blood Moon": case "The Mimic":
                return false;
            default: return true;
        }
    }

    boolean suggest(Fight fight)
    {
        return matches(fight.name) || target == 0 && fight.first.slayer > 0;
    }

    boolean matches(String name)
    {
        if (target <= 0 || master == KRYSTILIA && !Risk.inWilderness(name)) return false;
        switch (target)
        {
            case SLAYER_TASK_CALLISTO: return bear(name);
            case SLAYER_TASK_VENENATIS: return spider(name);
            case SLAYER_TASK_VETION: return skeleton(name);
            case SLAYER_TASK_CHAOSELEMENTAL: return name.equals("Chaos Elemental");
            case SLAYER_TASK_CHAOSFANATIC: return name.equals("Chaos Fanatic");
            case SLAYER_TASK_CRAZYARCHAEOLOGIST: return name.equals("Crazy archaeologist");
            case SLAYER_TASK_SCORPIA: return name.equals("Scorpia");
            case SLAYER_TASK_KBD: return name.equals("King Black Dragon");
            case SLAYER_TASK_ARAXXOR: return name.equals("Araxxor");
            case SLAYER_TASK_ABYSSALSIRE: return name.equals("Abyssal Sire");
            case SLAYER_TASK_SMOKEDEVILBOSS: return name.equals("Thermonuclear smoke devil");
            case SLAYER_TASK_CAVEKRAKENBOSS: return name.equals("Kraken");
            case SLAYER_TASK_CERBERUS: return name.equals("Cerberus");
            case SLAYER_TASK_GROTESQUEGUARDIANS: return name.equals("Grotesque Guardians");
            case SLAYER_TASK_HYDRABOSS: return name.equals("Alchemical Hydra");
            case SLAYER_TASK_GRYPHONBOSS: return name.equals("Shellbane gryphon");
            case SLAYER_TASK_KREEARRA: return name.equals("Kree'arra");
            case SLAYER_TASK_ZILYANA: return name.equals("Commander Zilyana");
            case SLAYER_TASK_GRAARDOR: return name.equals("General Graardor");
            case SLAYER_TASK_KRILTSUTSAROTH: return name.equals("K'ril Tsutsaroth");
            case SLAYER_TASK_DAGANNOTHKINGS: return name.startsWith("Dagannoth ");
            case SLAYER_TASK_MOLE: return name.equals("Giant Mole");
            case SLAYER_TASK_KQ: return name.equals("Kalphite Queen");
            case SLAYER_TASK_ZULRAH: return name.equals("Zulrah");
            case SLAYER_TASK_BARROWSBROTHERS: return name.equals("Barrows");
            case SLAYER_TASK_VORKATH: return name.equals("Vorkath");
            case SLAYER_TASK_SARACHNIS: return name.equals("Sarachnis");
            case SLAYER_TASK_MUSPAH: return name.equals("Phantom Muspah");
            case SLAYER_TASK_VARDORVIS: return name.equals("Vardorvis");
            case SLAYER_TASK_DUKESUCELLUS: return name.equals("Duke Sucellus");
            case SLAYER_TASK_WHISPERER: return name.equals("The Whisperer");
            case SLAYER_TASK_LEVIATHAN: return name.equals("The Leviathan");
            case SLAYER_TASK_MAGGOT_KING: return name.equals("Maggot King");
            default: break;
        }
        if ((master == KONAR || area != 0) && !matchesArea(name)) return false;
        switch (target)
        {
            case SLAYER_TARGET_BEARS: return bear(name);
            case SLAYER_TARGET_SKELETONS: return skeleton(name);
            case SLAYER_TARGET_SPIDERS: return spider(name) || name.equals("Sarachnis") || name.equals("Araxxor");
            case SLAYER_TARGET_SCORPIONS: return name.equals("Scorpia");
            case SLAYER_TARGET_HYDRAS: return name.equals("Alchemical Hydra");
            case SLAYER_TARGET_CAVEKRAKEN: return name.equals("Kraken");
            case SLAYER_TARGET_HELLHOUNDS: return name.equals("Cerberus");
            case SLAYER_TARGET_SMOKEDEVIL: return name.equals("Thermonuclear smoke devil");
            case SLAYER_TARGET_GARGOYLES: return name.equals("Grotesque Guardians");
            case SLAYER_TARGET_ABYSSALDEMONS: return name.equals("Abyssal Sire");
            case SLAYER_TARGET_ARAXYTES: return name.equals("Araxxor");
            case SLAYER_TARGET_GRYPHONS: return name.equals("Shellbane gryphon");
            case SLAYER_TARGET_BLACKDRAGONS: return name.equals("King Black Dragon");
            case SLAYER_TARGET_BLUEDRAGONS: case SLAYER_TARGET_ZOMBIES: return name.equals("Vorkath");
            case SLAYER_TARGET_DAGANNOTH: return name.startsWith("Dagannoth ");
            case SLAYER_TARGET_KALPHITE: return name.equals("Kalphite Queen");
            case SLAYER_TARGET_AVIANSIES: return name.equals("Kree'arra");
            case SLAYER_TARGET_GREATERDEMONS: return name.equals("Tormented Demon") ||
                name.equals("K'ril Tsutsaroth") || name.equals("Skotizo");
            case SLAYER_TARGET_BLACKDEMONS: return name.equals("Demonic Gorilla") || name.equals("Skotizo");
            case SLAYER_TARGET_LIZARDMEN: return name.equals("Lizardman Shaman");
            case SLAYER_TARGET_RATS: return name.equals("Scurrius");
            case SLAYER_TARGET_COWS: return name.equals("Brutus");
            case SLAYER_TARGET_MOSSGIANTS: return name.equals("Bryophyta");
            case SLAYER_TARGET_HILLGIANTS: return name.equals("Obor");
            case SLAYER_TARGET_LESSER_NAGUA: return name.equals("Amoxliatl");
            default: return false;
        }
    }

    private boolean matchesArea(String name)
    {
        switch (area)
        {
            case SLAYERAREA_WATERBIRTHISLAND: return name.startsWith("Dagannoth ");
            case SLAYERAREA_KRAKENCOVE: return name.equals("Kraken");
            case SLAYERAREA_BRIMSTONEDUNGEON: return name.equals("Alchemical Hydra");
            case SLAYERAREA_ABYSS: return name.equals("Abyssal Sire");
            case SLAYERAREA_GODWARS: return name.equals("Kree'arra") || name.equals("K'ril Tsutsaroth");
            case SLAYERAREA_SMOKEDEVILDUNGEON: return name.equals("Thermonuclear smoke devil");
            case SLAYERAREA_KALPHITELAIR: return name.equals("Kalphite Queen");
            default: return false;
        }
    }

    private static boolean bear(String n) { return n.equals("Artio") || n.equals("Callisto"); }
    private static boolean spider(String n) { return n.equals("Venenatis") || n.equals("Spindel"); }
    private static boolean skeleton(String n) { return n.equals("Vet'ion") || n.equals("Calvar'ion"); }
}
