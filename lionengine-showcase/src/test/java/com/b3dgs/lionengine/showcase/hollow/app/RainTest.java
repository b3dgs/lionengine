/*
 * Copyright (C) 2013-2026 Byron 3D Games Studio (www.b3dgs.com) Pierre-Alexandre (contact@b3dgs.com)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.b3dgs.lionengine.showcase.hollow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.hollow.Tuning;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the drops of the rain of Grim Hollow: as dense in the frame as the weather asks at every zoom, never far out
 * of the frame, carried by the wind and leaning with it, coming and leaving with the fall, following the camera, and
 * the same for the same hunt (REQ-PART-010, ADR-0352).
 */
final class RainTest
{
    /** One update step at 60 steps per second, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps in ten minutes. */
    private static final int TEN_MINUTES = 10 * 60 * 60;
    /** Steps a drop takes at most to cross the frame, with a margin. */
    private static final int CROSSING = 60;
    /** Seed of the hunt. */
    private static final long SEED = 11L;
    /** Farthest a drop is out of the frame, in pixels: the reach of a drop and the fall of a step. */
    private static final double MARGIN = 24.0;
    /** Tolerance of the values. */
    private static final double DELTA = 1.0e-6;

    /** The horizontal positions of the drops in the frame. */
    private final List<Double> shownX = new ArrayList<>();
    /** The vertical positions of the drops in the frame, Y down. */
    private final List<Double> shownY = new ArrayList<>();
    /** The camera. */
    private final Camera camera = new Camera(Game.WIDTH, Game.HEIGHT, Tuning.VIEW_WIDTH);
    /** What the camera shows. */
    private final CameraView view = new CameraView();
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(Game.WIDTH, Game.HEIGHT, 1024);
    /** The weather. */
    private final Weather weather = new Weather();
    /** The game, for its images. */
    private Game game;
    /** The rain. */
    private Rain rain;

    /**
     * Creates the test.
     */
    RainTest()
    {
        super();
    }

    /**
     * Creates the game on the headless platform and starts a hunt under a clear sky.
     */
    @BeforeEach
    void start()
    {
        final RecordingBackend renderer = new RecordingBackend();
        final HeadlessPlatform platform = new HeadlessPlatform(Game.WIDTH,
                                                               Game.HEIGHT,
                                                               DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                                               new Log().getSink());
        platform.attach(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> 0L, new Log()),
                           Assets.createResources(),
                           SEED);
        rain = game.getParticles().getRain();
        camera.getZoom().setRange(PlayScene.ZOOM_MIN, PlayScene.ZOOM_MAX);
        camera.setPosition(30.0, 20.0);
        camera.snap();
        weather.reset(SEED, true);
        rain.reset(SEED);
    }

    /**
     * Closes the game.
     */
    @AfterEach
    void close()
    {
        game.close();
    }

    /**
     * Lets the weather pass, the rain with it, until the rain reaches a strength.
     *
     * @param strength The strength, from {@code 0} to {@code 1}.
     */
    private void until(double strength)
    {
        int steps = 0;
        while (Math.abs(weather.getRain() - strength) > DELTA && steps < TEN_MINUTES)
        {
            weather.update(STEP);
            rain.update(weather, camera, STEP);
            steps++;
        }
        assertEquals(strength, weather.getRain(), DELTA);
    }

    /**
     * Lets the drops fall under a weather that no longer changes.
     *
     * @param steps The steps.
     */
    private void fall(int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            rain.update(weather, camera, STEP);
        }
    }

    /**
     * Reads where the drops are in the frame, those of its margins included.
     */
    private void look()
    {
        shownX.clear();
        shownY.clear();
        view.sample(camera, 1.0);
        rain.getEmitter()
            .render(commands,
                    1.0,
                    -view.getPixelX(),
                    (double) view.getPixelY() + Game.HEIGHT,
                    1.0,
                    (buffer, emitter, index, x, y) ->
                    {
                        shownX.add(x);
                        shownY.add(y);
                    });
    }

    /**
     * Counts the drops read in a quarter of the frame.
     *
     * @param column {@code 0} for the left half, {@code 1} for the right one.
     * @param row {@code 0} for the top half, {@code 1} for the bottom one.
     * @return The drops.
     */
    private int count(int column, int row)
    {
        final double left = column * Game.WIDTH / 2.0;
        final double top = row * Game.HEIGHT / 2.0;
        int count = 0;
        for (int i = 0; i < shownX.size(); i++)
        {
            final double x = shownX.get(i) - left;
            final double y = shownY.get(i) - top;
            count += x >= 0.0 && x < Game.WIDTH / 2.0 && y >= 0.0 && y < Game.HEIGHT / 2.0 ? 1 : 0;
        }
        return count;
    }

    /**
     * Counts the drops in the frame.
     *
     * @return The drops, those of the margins left out.
     */
    private int countFrame()
    {
        look();
        return count(0, 0) + count(1, 0) + count(0, 1) + count(1, 1);
    }

    /**
     * Each quarter of the frame holds a quarter of the drops the weather asks for, on average, under a rain and a storm
     * and at every zoom, while the camera moves; none is far out of the frame, and none is refused for want of room.
     *
     * @param strength The strength of the rain.
     * @param zoom The zoom of the camera.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0.6, 1.0", "1.0, 1.0", "1.0, 0.8", "1.0, 1.953125"
    })
    void testDensity(double strength, double zoom)
    {
        camera.getZoom().set(zoom);
        camera.snap();
        until(strength);
        fall(CROSSING);

        final int[] counts = new int[4];
        final int steps = 20 * CROSSING;
        for (int i = 0; i < steps; i++)
        {
            camera.capture();
            camera.translate(i < steps / 2 ? 0.08 : -0.08, 0.05);
            fall(1);
            look();
            for (int j = 0; j < counts.length; j++)
            {
                counts[j] += count(j % 2, j / 2);
            }
            assertNear();
        }

        final double expected = Weather.DROPS * strength / counts.length;
        for (final int count : counts)
        {
            assertEquals(expected, (double) count / steps, expected * 0.15);
        }
        assertEquals(0L, rain.getEmitter().getDropped());
    }

    /**
     * Checks that no drop read is far out of the frame.
     */
    private void assertNear()
    {
        for (int i = 0; i < shownX.size(); i++)
        {
            final double x = shownX.get(i);
            final double y = shownY.get(i);
            assertTrue(x >= -MARGIN && x <= Game.WIDTH + MARGIN, () -> "x " + x);
            assertTrue(y >= -MARGIN && y <= Game.HEIGHT + MARGIN, () -> "y " + y);
        }
    }

    /**
     * The drops fall with the wind: they drift to the right in proportion to it, the fastest a fifth faster than the
     * slowest.
     */
    @Test
    void testWind()
    {
        until(1.0);
        fall(CROSSING);

        final ParticleEmitter drops = rain.getEmitter();
        assertTrue(weather.getWind() > 0.5);
        double slowest = Double.NEGATIVE_INFINITY;
        double fastest = 0.0;
        for (int i = 0; i < drops.getCount(); i++)
        {
            assertEquals(weather.getWind() * Rain.DRIFT, drops.getParticles().getVelocityX(i), 1.0);
            slowest = Math.max(slowest, drops.getParticles().getVelocityY(i));
            fastest = Math.min(fastest, drops.getParticles().getVelocityY(i));
        }
        assertEquals(-Rain.FALL * 0.9, slowest, Rain.FALL * 0.02);
        assertEquals(-Rain.FALL * 1.1, fastest, Rain.FALL * 0.02);
    }

    /**
     * Every drop is a pale streak of the same length on the layer of the sky, that leans to the side the wind blows to
     * in proportion to it.
     */
    @Test
    void testLook()
    {
        until(1.0);
        fall(CROSSING);
        view.sample(camera, 1.0);

        for (int i = 0; i <= 2; i++)
        {
            final double wind = i / 2.0;
            commands.clear();
            rain.render(commands, wind, view.getPixelX(), view.getPixelY(), 1.0);

            assertEquals(rain.getEmitter().getCount(), commands.size());
            final RenderCommand drop = new RenderCommand();
            for (int j = 0; j < commands.size(); j++)
            {
                commands.readEntry(j, drop);
                assertEquals(wind * Rain.LEAN, drop.getRotation(), DELTA);
                assertEquals(1.0, drop.getScaleX() * drop.getSourceWidth(), DELTA);
                assertEquals(Rain.LENGTH, drop.getScaleY() * drop.getSourceHeight(), DELTA);
                assertEquals(0xFFB4C8E0, drop.getTint());
                assertEquals(0.55, drop.getAlpha(), DELTA);
                assertEquals(View.SKY_LAYER, drop.getLayer());
            }
        }
    }

    /**
     * Over ten minutes the drops come and leave with the weather: enough of them fall in the frame whenever the rain is
     * heard, and none is left once the rain has ended for the time to cross the frame.
     */
    @Test
    void testShowers()
    {
        int dry = 0;
        boolean heard = false;
        for (int i = 0; i < TEN_MINUTES; i++)
        {
            weather.update(STEP);
            rain.update(weather, camera, STEP);
            dry = weather.getRain() > 0.0 ? 0 : dry + 1;
            if (weather.getRainVolume() > 0.0)
            {
                heard = true;
                assertTrue(countFrame() >= Weather.HEARD_DROPS / 4, "Step " + i);
            }
            if (dry > CROSSING)
            {
                assertEquals(0, rain.getEmitter().getCount());
            }
        }

        assertTrue(heard);
    }

    /**
     * A pause holds the drops still, but the frame stays filled where the camera still goes.
     */
    @Test
    void testPause()
    {
        until(1.0);
        fall(CROSSING);
        look();
        final List<Double> before = new ArrayList<>(shownY);

        rain.update(weather, camera, 0.0);
        look();
        assertTrue(before.containsAll(shownY));

        for (int i = 0; i < CROSSING; i++)
        {
            camera.capture();
            camera.translate(0.2, 0.0);
            rain.update(weather, camera, 0.0);
        }
        assertEquals(Weather.DROPS, countFrame(), Weather.DROPS * 0.3);
    }

    /**
     * The same hunt has the same drops, another one has others.
     */
    @Test
    void testSeed()
    {
        final List<Double> first = play(SEED);

        assertEquals(first, play(SEED));
        assertNotEquals(first, play(SEED + 1L));
    }

    /**
     * Plays the storm of the weather over again, with the drops of a hunt.
     *
     * @param seed The seed of the drops.
     * @return The horizontal positions of the drops.
     */
    private List<Double> play(long seed)
    {
        weather.reset(SEED, true);
        rain.reset(seed);
        assertEquals(0, rain.getEmitter().getCount());
        until(1.0);
        look();
        return new ArrayList<>(shownX);
    }
}
