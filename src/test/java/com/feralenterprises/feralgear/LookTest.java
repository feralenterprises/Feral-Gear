package com.feralenterprises.feralgear;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Test;
import static com.feralenterprises.feralgear.TestAccounts.*;
import static org.junit.Assert.*;

/** Colours, stone, pictures and lettering, for every boss. */
public class LookTest
{
    /** Relative luminance as WCAG defines it. */
    private static double luminance(Color c)
    {
        double[] part = {c.getRed() / 255.0, c.getGreen() / 255.0, c.getBlue() / 255.0};
        for (int i = 0; i < 3; i++) part[i] = part[i] <= .04045 ? part[i] / 12.92 : Math.pow((part[i] + .055) / 1.055, 2.4);
        return .2126 * part[0] + .7152 * part[1] + .0722 * part[2];
    }

    private static double contrast(Color text, Color behind)
    {
        double a = luminance(text), b = luminance(behind);
        return (Math.max(a, b) + .05) / (Math.min(a, b) + .05);
    }

    private static Color average(BufferedImage image)
    {
        long r = 0, g = 0, b = 0;
        int n = 0;
        for (int y = 0; y < image.getHeight(); y++)
            for (int x = 0; x < image.getWidth(); x++)
            {
                int c = image.getRGB(x, y);
                if (c >>> 24 < 128) continue;
                r += c >> 16 & 255;
                g += c >> 8 & 255;
                b += c & 255;
                n++;
            }
        return new Color((int) (r / n), (int) (g / n), (int) (b / n));
    }

    private static int[] pixels(BufferedImage image)
    {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    @Test public void everyBossHasItsOwnPictureSceneryColoursAndFacts()
    {
        Set<String> lairs = new HashSet<>();
        for (Fight fight : DATA.fights.values())
        {
            Look look = Look.of(fight.name);
            assertNotSame(fight.name + " has no look", Look.CAMP, look);
            for (String file : new String[]{look.scene, "portraits/" + look.portrait + ".png"})
                assertNotNull(fight.name + " " + file, Look.class.getResource("/feralgear/" + file));
            lairs.add(look.tone + " " + look.spark + " " + look.scene + " " + look.air);
            assertTrue(fight.name + " level and hitpoints", look.level >= 30 && look.level <= 1300 && look.health >= 58 && look.health <= 3500);
            assertTrue(fight.name + " number in the game", look.npc > 0 && look.stand > 0);
            assertFalse(fight.name + " place", look.place.isBlank());
        }
        assertTrue("bosses should not look alike: " + lairs.size(), lairs.size() >= DATA.fights.size() - 8);
        assertNotSame("Zulrah's blue form is blue", Look.of(DATA.fights.get("Zulrah"), "Zulrah · blue"), Look.of("Zulrah"));
        assertNotEquals("Dawn and Ahrim are shown as themselves", Look.of("Grotesque Guardians").npc,
            Look.of(DATA.fights.get("Grotesque Guardians"), "Dawn").npc);
        assertNotEquals(Look.of("Barrows").npc, Look.of(DATA.fights.get("Barrows"), "Ahrim").npc);
        assertSame(Look.CAMP, Look.of("Nobody"));
    }

    @Test public void lettersCanBeReadOnEveryBossesStone()
    {
        assertEquals(21, contrast(Color.WHITE, Color.BLACK), 1e-9);
        assertEquals(4.54, contrast(new Color(0x767676), Color.WHITE), .01);
        Art art = new Art();
        for (Fight fight : DATA.fights.values())
        {
            Look look = Look.of(fight.name);
            Color wall = average(art.stone(Art.WALL, look));
            for (Color c : new Color[]{Ui.WHITE, Ui.YELLOW, Ui.SOFT, Ui.GREEN, Ui.AMBER, Ui.ORANGE, Ui.NAME})
                assertTrue(fight.name + " " + c + " " + contrast(c, wall), contrast(c, wall) >= 4.2);
            for (Color c : new Color[]{Ui.FAINT, Ui.RED}) assertTrue(fight.name + " " + c + " " + contrast(c, wall), contrast(c, wall) >= 3);
        }
    }

    /** Every piece has a plain stand-in of the same size, so nothing moves when the game's own arrives. */
    @Test public void drawnStoneStandsInUntilTheGameAnswers()
    {
        Map<Integer, int[]> sizes = new HashMap<>();
        for (int id : new int[]{Art.TILE, Art.RED, Art.DOWN, Art.ACROSS, Art.TOP, Art.RIGHT, Art.DIVIDER}) sizes.put(id, new int[]{36, 36});
        for (int id : Art.CORNERS) sizes.put(id, new int[]{25, 30});
        sizes.put(Art.TITLE, new int[]{88, 60});
        sizes.put(Art.WALL, new int[]{190, 261});
        for (int id : new int[]{Art.LEFT_COLUMN, Art.RIGHT_COLUMN}) sizes.put(id, new int[]{26, 261});
        sizes.put(Art.PAPER, new int[]{519, 142});
        for (int id : new int[]{Art.DONE, Art.TODO}) sizes.put(id, new int[]{1, 27});
        for (int id : new int[]{Art.UP, Art.BELOW}) sizes.put(id, new int[]{16, 16});
        for (int id : new int[]{Art.THUMB, Art.THUMB_MIDDLE, Art.THUMB_END, Art.TRACK}) sizes.put(id, new int[]{16, 5});
        for (int id : new int[]{Art.BOX, Art.TICKED}) sizes.put(id, new int[]{18, 18});
        Art art = new Art();
        sizes.forEach((id, size) ->
        {
            assertTrue(id + " is asked for", Art.wanted().contains(id));
            BufferedImage plain = art.stone(id, Look.CAMP);
            assertArrayEquals("piece " + id, size, new int[]{plain.getWidth(), plain.getHeight()});
        });
        for (int id : Art.wanted()) assertTrue(id > 0);
        for (int id : Art.WORN) assertNull("a picture of an item is never made up", art.icon(id));

        BufferedImage page = new BufferedImage(242, 400, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = Ui.brush(page.createGraphics());
        art.hall(g, 242, 400, Look.CAMP);
        int[] drawn = pixels(page);
        for (int i = 0; i < drawn.length; i++) assertEquals("no holes at " + i, 255, drawn[i] >>> 24);
        // The game answers, and everything made from the stand-in is made again.
        BufferedImage real = new BufferedImage(190, 261, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(((java.awt.image.DataBufferInt) real.getRaster().getDataBuffer()).getData(), 0xff808080);
        art.put(Map.of(Art.WALL, real));
        art.hall(g, 242, 400, Look.CAMP);
        assertNotEquals(drawn[200 * 242 + 120], page.getRGB(120, 200));
        art.forget();
        art.hall(g, 242, 400, Look.CAMP);
        assertEquals(drawn[200 * 242 + 120], page.getRGB(120, 200));
    }

    @Test public void aBossLightsTheStoneWithoutHidingIt()
    {
        BufferedImage stone = new BufferedImage(3, 1, BufferedImage.TYPE_INT_ARGB);
        stone.setRGB(0, 0, 0xff202020);
        stone.setRGB(1, 0, 0xffa0a0a0);
        BufferedImage red = Art.grade(stone, new Color(200, 40, 40), .5);
        assertEquals("what was clear stays clear", 0, red.getRGB(2, 0) >>> 24);
        int dark = red.getRGB(0, 0), light = red.getRGB(1, 0);
        assertTrue((light >> 16 & 255) > (light & 255) && (light >> 16 & 255) > (dark >> 16 & 255));
        assertArrayEquals("no light, no change", pixels(stone), pixels(Art.grade(stone, Color.RED, 0)));
        // One pixel around an item, and nothing over it.
        BufferedImage item = new BufferedImage(5, 5, BufferedImage.TYPE_INT_ARGB);
        item.setRGB(2, 2, 0xffffffff);
        BufferedImage rim = Art.outline(item, Color.GREEN);
        int marked = 0;
        for (int c : pixels(rim)) if (c != 0) marked++;
        assertEquals(4, marked);
        assertEquals(0, rim.getRGB(3, 3));
        Art art = new Art();
        assertNull("an item that is still loading has no outline", art.rim(new BufferedImage(36, 32, BufferedImage.TYPE_INT_ARGB), Color.GREEN));
        assertSame(art.rim(item, Ui.GREEN), art.rim(item, Ui.GREEN));
    }

    @Test public void theLetteringIsTheGamesOwnAndNeverOverflows()
    {
        Set<String> texts = new HashSet<>(DATA.fights.keySet());
        DATA.gear.values().forEach(g -> texts.add(g.name));
        DATA.fights.values().forEach(f ->
        {
            if (f.hint != null) texts.add(f.hint);
            f.members.forEach(e -> texts.add(e.note));
            texts.add(Look.of(f.name).place);
        });
        texts.add("Grubs à la mode – 1,000 × “quoted” ‘text’ … → −5");
        for (Font font : new Font[]{Type.BOLD, Type.PLAIN, Type.SMALL})
        {
            assertTrue(font.getFontName(), font.getFontName().toLowerCase().contains("runescape"));
            assertTrue("three dots", font.canDisplay('…'));
            for (String text : texts)
            {
                assertEquals(text, -1, font.canDisplayUpTo(Type.clean(text)));
                for (int room : new int[]{0, 1, 12, 60, 190})
                {
                    // An ellipsis needs room for itself and one letter.
                    if (room > 30) assertTrue(text, Type.width(font, Type.fit(font, text, room)) <= room);
                    List<String> lines = Type.wrap(font, text, room);
                    if (room >= 12) for (String line : lines) assertTrue(line, Type.width(font, line) <= room || line.length() == 1);
                    assertEquals(text.replaceAll("\\s", ""), String.join("", lines).replaceAll("\\s", ""));
                }
            }
        }
    }

    @Test public void picturesAreSharedAndLetGo()
    {
        BufferedImage image = new BufferedImage(230, 180, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        Look.of("Zulrah").scenery(g, 230, 180);
        int before = image.getRGB(20, 40);
        assertNotEquals(0, before & 0xffffff);
        Look.forget();
        Look.of("Zulrah").scenery(g, 230, 180);
        assertEquals(before, image.getRGB(20, 40));
        // Bosses without an icon of their own in the game get one made from their portrait.
        for (String boss : DATA.fights.keySet())
        {
            Look look = Look.of(boss);
            BufferedImage badge = new BufferedImage(50, 50, BufferedImage.TYPE_INT_ARGB);
            look.badge(badge.createGraphics(), 0, 0, 50);
            assertTrue(boss, Arrays.stream(pixels(badge)).filter(c -> c >>> 24 > 200).count() > 200);
        }
        g.dispose();
        assertSame(Look.crest(), Look.crest());
    }

    @Test public void theAirMovesAndDrawsTheSameTwice()
    {
        for (Look.Air air : Look.Air.values())
        {
            Look look = DATA.fights.keySet().stream().map(Look::of).filter(l -> l.air == air).findFirst().orElse(null);
            if (look == null) continue;
            int[][] seen = new int[3][];
            for (int i = 0; i < 3; i++)
            {
                BufferedImage image = new BufferedImage(230, 200, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = Ui.brush(image.createGraphics());
                for (boolean far : new boolean[]{true, false}) Air.paint(g, look, 230, 200, i == 2 ? 9 : 3, far);
                seen[i] = pixels(image);
            }
            assertTrue(air + " draws something", Arrays.stream(seen[0]).anyMatch(c -> c != 0));
            assertArrayEquals(air + " only depends on the time", seen[0], seen[1]);
            assertFalse(air + " moves", Arrays.equals(seen[0], seen[2]));
        }
        BufferedImage image = new BufferedImage(230, 200, BufferedImage.TYPE_INT_ARGB);
        Air.cheer(image.createGraphics(), 230, 200, .6);
        assertTrue("fireworks", Arrays.stream(pixels(image)).filter(c -> c != 0).count() > 60);
        BufferedImage over = new BufferedImage(230, 200, BufferedImage.TYPE_INT_ARGB);
        Air.cheer(over.createGraphics(), 230, 200, 2.4);
        assertTrue("and gone", Arrays.stream(pixels(over)).allMatch(c -> c == 0));
    }
}
