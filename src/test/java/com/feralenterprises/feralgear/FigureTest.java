package com.feralenterprises.feralgear;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.runelite.api.Animation;
import net.runelite.api.Client;
import net.runelite.api.Model;
import net.runelite.api.ModelData;
import net.runelite.api.NPCComposition;
import net.runelite.api.TextureProvider;
import org.junit.Test;
import static org.junit.Assert.*;

/** Bosses in the round: taking their shape from the game, and drawing it. */
public class FigureTest
{
    /** Colours as the game writes them: hue, saturation, light. */
    private static final int RED = 0 << 10 | 7 << 7 | 64, GREEN = 21 << 10 | 7 << 7 | 64, BLUE = 42 << 10 | 7 << 7 | 64;

    /** Upright squares facing the camera or away from it, one behind the other. */
    private static final class Shape
    {
        final List<Integer> a = new ArrayList<>(), b = new ArrayList<>(), c = new ArrayList<>(), tone = new ArrayList<>(), end = new ArrayList<>();
        final List<Short> at = new ArrayList<>();

        /** From left to right, from the ground up to a height, at a distance. Towards the camera when front. */
        Shape wall(int left, int right, int height, int depth, boolean front, int colour)
        {
            int v = at.size() / 3;
            for (int[] p : new int[][]{{left, -height}, {right, -height}, {right, 0}, {left, 0}}) for (int n : new int[]{p[0], p[1], depth}) at.add((short) n);
            int[][] faces = front ? new int[][]{{0, 2, 1}, {0, 3, 2}} : new int[][]{{0, 1, 2}, {0, 2, 3}};
            for (int[] f : faces)
            {
                a.add(v + f[0]);
                b.add(v + f[1]);
                c.add(v + f[2]);
                tone.add(colour);
                end.add(-1);
            }
            return this;
        }

        short[] corners()
        {
            short[] all = new short[at.size()];
            for (int i = 0; i < all.length; i++) all[i] = at.get(i);
            return all;
        }

        Figure make(byte[] order, byte[] clear)
        {
            return make(order, new Figure.Pose(corners(), clear, 10));
        }

        Figure make(byte[] order, Figure.Pose... poses)
        {
            return new Figure(ints(a), ints(b), ints(c), ints(tone), ints(tone), ints(end), order, poses);
        }
    }

    private static int[] ints(List<Integer> all)
    {
        return all.stream().mapToInt(i -> i).toArray();
    }

    private static final int W = 120, H = 140;
    /** All of them draw on the same one, as they do in the panel. */
    private static final Figure.Easel EASEL = new Figure.Easel();

    private static Rectangle box()
    {
        return new Rectangle(10, 10, 100, 120);
    }

    private static BufferedImage draw(Figure figure, double seconds, double turn)
    {
        return figure.draw(EASEL, W, H, box(), seconds, 0, turn);
    }

    /** Which of the three colours is strongest at a point, or a space where nothing was drawn. */
    private static char at(BufferedImage image, int x, int y)
    {
        int c = image.getRGB(x, y), r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
        return c >>> 24 < 100 ? ' ' : r > g && r > b ? 'R' : g > b ? 'G' : 'B';
    }

    /** The part of the picture that was drawn on. */
    private static Rectangle drawn(BufferedImage image)
    {
        Rectangle all = null;
        for (int y = 0; y < image.getHeight(); y++)
            for (int x = 0; x < image.getWidth(); x++)
                if (image.getRGB(x, y) >>> 24 > 8)
                {
                    Rectangle one = new Rectangle(x, y, 1, 1);
                    all = all == null ? one : all.union(one);
                }
        return all;
    }

    @Test public void standsOnTheGroundAsLargeAsFits()
    {
        for (int[] size : new int[][]{{50, 300}, {300, 100}, {100, 100}, {8, 9}, {4000, 9000}})
        {
            Figure figure = new Shape().wall(-size[0], size[0], size[1], 0, true, RED).make(null, (byte[]) null);
            Rectangle at = box();
            BufferedImage image = figure.draw(EASEL, W, H, at, 0, 0, 0);
            Rectangle seen = drawn(image);
            assertTrue(seen + " in " + box(), new Rectangle(8, 8, 104, 124).contains(seen));
            assertTrue("it fills one direction", seen.width >= 97 || seen.height >= 117);
            assertEquals("on the ground", 130, seen.y + seen.height, 2);
            assertTrue("and says where it stands", at.x >= seen.x - 2 && at.x <= seen.x + 2 && Math.abs(at.width - seen.width) <= 3);
        }
    }

    @Test public void aShapeWithNothingToSeeIsNoTrouble()
    {
        Figure figure = new Shape().wall(-50, 50, 200, 0, false, RED).make(null, (byte[]) null);
        assertNull(drawn(draw(figure, 0, 0)));
        Figure flat = new Shape().wall(-50, 50, 0, 0, true, RED).make(null, (byte[]) null);
        assertNull(drawn(draw(flat, 3, 1)));
    }

    @Test public void bossesCanShareWhatTheyAreDrawnOn()
    {
        Figure red = new Shape().wall(-50, 50, 200, 0, true, RED).make(null, (byte[]) null), blue = new Shape().wall(-20, 20, 60, 0, true, BLUE).make(null, (byte[]) null);
        Figure.Easel shared = new Figure.Easel();
        for (int[] size : new int[][]{{120, 140}, {60, 70}, {240, 280}, {120, 140}})
            for (Figure figure : new Figure[]{red, blue, red, blue})
            {
                Rectangle at = new Rectangle(size[0] / 12, size[0] / 12, size[0] * 5 / 6, size[0]), alone = new Rectangle(at);
                BufferedImage image = figure.draw(shared, size[0], size[1], at, 0, 0, 0);
                BufferedImage own = figure.draw(new Figure.Easel(), size[0], size[1], alone, 0, 0, 0);
                assertEquals(alone, at);
                assertEquals(size[0], image.getWidth());
                assertArrayEquals("nothing of the one before is left", own.getRGB(0, 0, size[0], size[1], null, 0, size[0]),
                    image.getRGB(0, 0, size[0], size[1], null, 0, size[0]));
            }
    }

    @Test public void turningShowsTheOtherSideWithoutChangingItsSize()
    {
        Figure figure = new Shape().wall(-50, 50, 200, -5, true, RED).wall(-50, 50, 200, 5, false, BLUE).make(null, (byte[]) null);
        assertEquals('R', at(draw(figure, 0, 0), 60, 70));
        BufferedImage back = draw(figure, 0, Math.PI);
        assertEquals('B', at(back, 60, 70));
        int front = drawn(draw(figure, 0, 0)).height;
        for (double turn = 0; turn < 7; turn += .4) if (drawn(draw(figure, 0, turn)) != null)
            assertEquals("a little nearer or further at " + turn, front, drawn(draw(figure, 0, turn)).height, 18);
    }

    @Test public void whatIsNearCoversWhatIsFarUnlessTheGameOrdersIt()
    {
        Shape both = new Shape().wall(-50, 50, 200, 40, true, RED).wall(-50, 50, 200, -40, true, GREEN);
        assertEquals("the near one", 'G', at(draw(both.make(null, (byte[]) null), 0, 0), 60, 80));
        // The far wall belongs on top, as with a crest on a shield.
        assertEquals('R', at(draw(both.make(new byte[]{5, 5, 0, 0}, (byte[]) null), 0, 0), 60, 80));
        // Groups ten and eleven slip in by distance: far ones go behind the first groups and near ones do not.
        assertEquals('G', at(draw(both.make(new byte[]{10, 10, 1, 1}, (byte[]) null), 0, 0), 60, 80));
        assertEquals('G', at(draw(both.make(new byte[]{1, 1, 10, 10}, (byte[]) null), 0, 0), 60, 80));
    }

    @Test public void hiddenFacesStayHiddenAndClearOnesLetLightThrough()
    {
        Shape both = new Shape().wall(-50, 50, 200, 40, true, RED).wall(-50, 50, 200, -40, true, GREEN);
        assertEquals('R', at(draw(both.make(null, new byte[]{0, 0, -1, -1}), 0, 0), 60, 80));
        both.end.set(2, -2);
        both.end.set(3, -2);
        assertEquals("the game's own mark for a face nobody sees", 'R', at(draw(both.make(null, (byte[]) null), 0, 0), 60, 80));
        both.end.set(2, -1);
        both.end.set(3, -1);
        int half = draw(both.make(null, new byte[]{0, 0, (byte) 128, (byte) 128}), 0, 0).getRGB(60, 80);
        assertEquals(255, half >>> 24);
        assertTrue("both colours show", (half >> 16 & 255) > 50 && (half >> 8 & 255) > 50);
        int alone = draw(new Shape().wall(-50, 50, 200, 0, true, RED).make(null, new byte[]{(byte) 128, (byte) 128}), 0, 0).getRGB(60, 80);
        assertEquals(127, alone >>> 24, 3);
        // Parts under the floor are covered in the game, so they are not drawn and do not make the boss smaller.
        Shape deep = new Shape().wall(-50, 50, 200, 0, true, RED);
        int tall = drawn(draw(deep.make(null, (byte[]) null), 0, 0)).height;
        deep.wall(-50, 50, -900, 0, true, GREEN);
        for (int i = 4; i < 8; i++) deep.at.set(i * 3 + 1, (short) (i < 6 ? 900 : 1800));
        assertEquals(tall, drawn(draw(deep.make(null, (byte[]) null), 0, 0)).height, 1);
    }

    @Test public void movementRunsSmoothlyAndStartsOver()
    {
        Shape small = new Shape().wall(-50, 50, 100, 0, true, RED), large = new Shape().wall(-50, 50, 200, 0, true, RED);
        Figure figure = small.make(null, new Figure.Pose(small.corners(), null, 25), new Figure.Pose(large.corners(), null, 25));
        assertTrue(figure.moves());
        // Half a second up, half a second down.
        int[] tall = new int[5];
        for (int i = 0; i < 5; i++) tall[i] = drawn(draw(figure, i * .25, 0)).height;
        assertTrue(Arrays.toString(tall), tall[0] < tall[1] && tall[1] < tall[2] && tall[3] < tall[2] && Math.abs(tall[3] - tall[1]) <= 1);
        assertEquals(tall[0], tall[4], 1);
        assertEquals("a day later it is still in step", tall[1], drawn(draw(figure, 86400.25, 0)).height, 1);
    }

    // ---- the game ------------------------------------------------------------------------------------------------

    /** Answers the few questions a sculptor asks, and keeps count. */
    private static final class Fake
    {
        int missing, asleep, asked, frames = 3, wide = 128, tall = 256;
        boolean smooth, broken;
        List<String> log = new ArrayList<>();
        final float[] x = {-50, 50, 50}, y = {-200, -200, 0}, z = {0, 0, 0};
        short[] cloth;

        @SuppressWarnings("unchecked")
        private static <T> T like(Class<T> type, InvocationHandler h)
        {
            return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, h);
        }

        private Model model(float up)
        {
            float[] moved = y.clone();
            for (int i = 0; i < 3; i++) moved[i] += up;
            return like(Model.class, (p, m, v) ->
            {
                switch (m.getName())
                {
                    case "getVerticesCount": return 3;
                    case "getVerticesX": return x;
                    case "getVerticesY": return moved;
                    case "getVerticesZ": return z;
                    case "getFaceCount": return 1;
                    case "getFaceIndices1": return new int[]{0};
                    case "getFaceIndices2": return new int[]{2};
                    case "getFaceIndices3": return new int[]{1};
                    case "getFaceColors1": case "getFaceColors2": return new int[]{cloth == null ? RED : 64};
                    case "getFaceColors3": return new int[]{-1};
                    case "getFaceTextures": return cloth;
                    case "getFaceTransparencies": case "getFaceRenderPriorities": return null;
                    default: throw new UnsupportedOperationException(m.getName());
                }
            });
        }

        private ModelData data()
        {
            ModelData[] self = new ModelData[1];
            return self[0] = like(ModelData.class, (p, m, v) ->
            {
                switch (m.getName())
                {
                    case "cloneColors": case "shallowCopy": log.add(m.getName()); return self[0];
                    case "recolor": log.add("recolor " + v[0] + ">" + v[1]); return self[0];
                    case "light": log.add("light " + Arrays.toString(v)); return model(0);
                    default: throw new UnsupportedOperationException(m.getName());
                }
            });
        }

        Client client()
        {
            return like(Client.class, (p, m, v) ->
            {
                switch (m.getName())
                {
                    case "getNpcDefinition":
                        if (broken) throw new IllegalStateException("no such boss");
                        return like(NPCComposition.class, (q, n, w) ->
                        {
                            switch (n.getName())
                            {
                                case "getModels": return new int[]{7, 8};
                                case "getColorToReplace": return new short[]{10, 20};
                                case "getColorToReplaceWith": return new short[]{11, 21};
                                case "getWidthScale": return wide;
                                case "getHeightScale": return tall;
                                default: throw new UnsupportedOperationException(n.getName());
                            }
                        });
                    case "loadModelData":
                        asked++;
                        if (missing > 0 && (int) v[0] == 8)
                        {
                            missing--;
                            return null;
                        }
                        return data();
                    case "mergeModels": log.add("merge " + ((Object[]) v[0]).length); return data();
                    case "loadAnimation": return like(Animation.class, (q, n, w) ->
                    {
                        switch (n.getName())
                        {
                            case "isMayaAnim": return smooth;
                            case "getNumFrames": return frames;
                            case "getFrameLengths": return new int[]{5, 5, 5};
                            default: throw new UnsupportedOperationException(n.getName());
                        }
                    });
                    case "applyTransformations":
                        if (asleep > 0) return model(0);
                        return model(-10 * (1 + (int) v[2]));
                    case "getTextureProvider": return like(TextureProvider.class, (q, n, w) -> BLUE);
                    default: throw new UnsupportedOperationException(m.getName());
                }
            });
        }

        /** Every tick until it is done, or a limit. */
        int run(List<Figure> made, int most)
        {
            Sculptor sculptor = new Sculptor(client(), Look.of("Zulrah"), (look, figure) -> made.add(figure));
            for (int tick = 1; tick <= most; tick++)
            {
                if (sculptor.work()) return tick;
                if (asleep > 0) asleep--;
            }
            return -1;
        }
    }

    @Test public void theShapeIsPutTogetherTheWayTheGameDoesIt()
    {
        Fake game = new Fake();
        List<Figure> made = new ArrayList<>();
        assertTrue(game.run(made, 10) > 0);
        assertEquals(1, made.size());
        assertTrue(made.get(0).moves() && made.get(0).faces() == 1);
        Look look = Look.of("Zulrah");
        assertEquals(List.of("merge 2", "cloneColors", "recolor 10>11", "recolor 20>21",
            "light " + Arrays.toString(new Object[]{64 + look.ambient, 850 + look.contrast, -30, -50, -30})), game.log);
        assertEquals('R', at(made.get(0).draw(EASEL, W, H, box(), 0, 0, 0), 70, 40));
        // Cloth takes the average colour of its texture, as dark or light as the game lit it.
        game.cloth = new short[]{3};
        made.clear();
        game.run(made, 10);
        assertEquals('B', at(made.get(0).draw(EASEL, W, H, box(), 0, 0, 0), 70, 40));
    }

    @Test public void waitsForWhatTheGameIsStillFetching()
    {
        Fake game = new Fake();
        game.missing = 30;
        List<Figure> made = new ArrayList<>();
        assertTrue(game.run(made, 60) > 30);
        assertNotNull(made.get(0));
        // A movement that is not there yet leaves the shape at rest. That is not mistaken for a boss that stands still.
        game = new Fake();
        game.asleep = 40;
        made.clear();
        assertTrue(game.run(made, 90) > 40);
        assertEquals("caught moving", 3, moments(made.get(0)));
        // The newer kind of movement has no frames of its own, only time.
        game = new Fake();
        game.smooth = true;
        game.frames = 60;
        made.clear();
        assertTrue("a few moments per tick", game.run(made, 20) >= 3);
        assertEquals(20, moments(made.get(0)));
    }

    private static int moments(Figure figure)
    {
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int i = 0; i < 600; i++) seen.add(Arrays.hashCode(figure.draw(EASEL, W, H, box(), i / 50.0, 0, 0).getRGB(0, 0, W, H, null, 0, W)));
        // Between two moments there are more, so this counts how often the picture changes direction or place at all.
        return seen.size() <= 1 ? 1 : figure.poses();
    }

    @Test public void givesUpQuietlyOnce()
    {
        Fake broken = new Fake();
        broken.broken = true;
        List<Figure> made = new ArrayList<>();
        assertEquals("at once", 1, broken.run(made, 10));
        assertEquals(Arrays.asList((Figure) null), made);
        Fake slow = new Fake();
        slow.missing = Integer.MAX_VALUE;
        made.clear();
        int ticks = slow.run(made, 2000);
        assertTrue("after some seconds: " + ticks, ticks > 200 && ticks < 1000);
        assertEquals(Arrays.asList((Figure) null), made);
        // A movement that never comes still leaves a figure, standing still.
        Fake rigid = new Fake();
        rigid.asleep = Integer.MAX_VALUE;
        made.clear();
        assertTrue(rigid.run(made, 400) > 0);
        assertNotNull(made.get(0));
    }

    @Test public void thePanelAsksOnceAndKeepsThePortraitUntilThen() throws Exception
    {
        javax.swing.SwingUtilities.invokeAndWait(() ->
        {
            Ui ui = new Ui(TestAccounts.DATA, (action, value) -> {}, id -> null, id -> null);
            Look boss = Look.of("Zulrah");
            assertNull("no game, no question", ui.figure(boss));
            List<Look> asked = new ArrayList<>();
            ui.sculptor = asked::add;
            assertNull(ui.figure(boss));
            assertNull(ui.figure(boss));
            assertEquals(List.of(boss), asked);
            assertTrue(ui.sculpting(boss));
            ui.figure(boss, null);
            assertFalse("the game has none, so the portrait stays", ui.sculpting(boss));
            assertNull(ui.figure(boss));
            assertEquals("and it is not asked again", 1, asked.size());
            Look other = Look.of("Vorkath");
            Figure figure = new Shape().wall(-5, 5, 9, 0, true, RED).make(null, (byte[]) null);
            ui.figure(other);
            ui.figure(other, figure);
            assertSame(figure, ui.figure(other));
            // Only a dozen are kept. One that was pushed out is asked for again.
            int n = 0;
            for (String name : TestAccounts.DATA.fights.keySet()) if (Look.of(name) != other && n++ < 12)
            {
                ui.figure(Look.of(name));
                ui.figure(Look.of(name), figure);
            }
            asked.clear();
            assertNull(ui.figure(other));
            assertEquals(List.of(other), asked);
            ui.forget();
            assertNull(ui.figure(Look.of("Scurrius")));
            assertEquals("after a goodbye nothing is asked", 1, asked.size());
        });
    }
}
