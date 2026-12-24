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
package com.b3dgs.lionengine.showcase.fell.app.stage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.scenery.ThemeCycle;
import com.b3dgs.lionengine.testsupport.RecordedCommand;

/**
 * Tests of {@link Weather}, {@link Forecast}, {@link Lightning} and {@link Showers}: the sequence and its rules, a
 * weather held and chosen while it runs, the light, the wind, the thunder of each lightning, and the rain and the snow
 * over the whole frame.
 */
final class WeatherTest
{
    /** Seconds in a minute. */
    private static final double MINUTE = 60.0;
    /** Seconds of the cycle of the hours between the starts of two matches. */
    private static final double HOUR_STEP = 37.0;

    /** The rig. */
    private final StageRig rig = new StageRig();
    /** The weather. */
    private final Weather weather = rig.weather;

    /**
     * Creates the test.
     */
    WeatherTest()
    {
        super();
    }

    /**
     * Releases the rig.
     */
    @AfterEach
    void close()
    {
        rig.close();
    }

    /**
     * Advances the weather.
     *
     * @param seconds The time, in seconds.
     */
    private void run(double seconds)
    {
        for (int i = 0; i < Math.round(seconds / StageRig.STEP); i++)
        {
            weather.update(StageRig.STEP);
        }
        weather.sample();
    }

    /**
     * Lists the weathers of a match.
     *
     * @param seed The seed.
     * @param minutes The length of the match.
     * @param times Receives the seconds each one started to come at.
     * @return The weathers.
     */
    private List<Climate> list(long seed, int minutes, List<Double> times)
    {
        weather.choose(Stage.WEATHER_RANDOM);
        rig.hour(seed * HOUR_STEP % StageRig.PERIOD);
        weather.start(seed);
        final List<Climate> climates = new ArrayList<>();
        for (int i = 0; i < minutes * MINUTE / StageRig.STEP; i++)
        {
            if (climates.isEmpty() || climates.get(climates.size() - 1) != weather.getClimate())
            {
                climates.add(weather.getClimate());
                checkHour(weather.getClimate());
                times.add(i * StageRig.STEP);
            }
            weather.update(StageRig.STEP);
            rig.hour((seed * HOUR_STEP + i * StageRig.STEP) % StageRig.PERIOD);
        }
        return climates;
    }

    /**
     * Checks the hour a weather starts to come at: a fog in the calm hours, a dust in the others.
     *
     * @param climate The weather.
     */
    private void checkHour(Climate climate)
    {
        final ThemeCycle cycle = rig.hours.getCycle();
        final double calm = cycle.getPresence(0) + cycle.getPresence(Hours.NIGHT);
        assertTrue(climate != Climate.FOG || calm > 0.49);
        assertTrue(climate != Climate.DUST || calm < 0.51);
    }

    /**
     * The same seed gives the same weathers at the same times, another one others.
     */
    @Test
    void testSequence()
    {
        final List<Double> times = new ArrayList<>();
        final List<Double> again = new ArrayList<>();
        final List<Climate> first = list(5L, 20, times);

        assertEquals(first, list(5L, 20, again));
        assertEquals(times, again);
        assertNotEquals(times, timesOf(6L));
    }

    /**
     * Returns the times of another match.
     *
     * @param seed The seed.
     * @return The seconds.
     */
    private List<Double> timesOf(long seed)
    {
        final List<Double> times = new ArrayList<>();
        list(seed, 20, times);
        return times;
    }

    /**
     * A storm comes out of a rain and goes back to it, a snow, a fog and a dust come and go by a clear sky, each
     * lasts from half a minute to a minute and a half once it is there, the clear sky is the most frequent, and the fog
     * and the dust are rarer than the rain.
     */
    @Test
    void testRules()
    {
        final int[] counts = new int[Climate.values().length];
        for (int seed = 0; seed < 12; seed++)
        {
            final List<Double> times = new ArrayList<>();
            final List<Climate> climates = list(seed, 30, times);
            assertNotEquals(Climate.STORM, climates.get(0));
            for (int i = 0; i < climates.size(); i++)
            {
                counts[climates.get(i).ordinal()]++;
                if (i + 1 < climates.size())
                {
                    check(climates.get(i), climates.get(i + 1));
                    final double lasts = times.get(i + 1) - times.get(i);
                    assertTrue(lasts >= 30.0 + Weather.QUICK_FADE - 0.1);
                    assertTrue(lasts <= 90.0 + Weather.FADE + 0.1);
                }
            }
        }

        assertTrue(counts[Climate.CLEAR.ordinal()] > counts[Climate.RAIN.ordinal()] * 0.9);
        assertTrue(counts[Climate.CLEAR.ordinal()] > counts[Climate.SNOW.ordinal()]);
        assertTrue(counts[Climate.STORM.ordinal()] > 0);
        assertTrue(counts[Climate.FOG.ordinal()] > 0);
        assertTrue(counts[Climate.DUST.ordinal()] > 0);
        assertTrue(counts[Climate.FOG.ordinal()] < counts[Climate.RAIN.ordinal()] * 0.8);
        assertTrue(counts[Climate.DUST.ordinal()] < counts[Climate.RAIN.ordinal()] * 0.8);
    }

    /**
     * Checks that a weather may follow another one.
     *
     * @param from The first one.
     * @param to The next one.
     */
    private static void check(Climate from, Climate to)
    {
        if (from == Climate.STORM || to == Climate.STORM)
        {
            assertTrue(from == Climate.RAIN || to == Climate.RAIN);
        }
        for (final Climate lone : List.of(Climate.SNOW, Climate.FOG, Climate.DUST))
        {
            if (from == lone || to == lone)
            {
                assertTrue(from == Climate.CLEAR || to == Climate.CLEAR);
            }
        }
    }

    /**
     * A weather held comes in a few seconds and stays.
     *
     * @param kind The constant of the stage.
     * @param rain The strength of the rain.
     * @param snow The strength of the snow.
     * @param low The lowest wind.
     * @param high The highest wind.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 0.0, 0.0, 0.04, 0.1", "1, 0.6, 0.0, 0.3, 0.45", "2, 1.0, 0.0, 0.65, 1.0", "3, 0.0, 1.0, 0.46, 0.6",
        "4, 0.0, 0.0, 0.0, 0.03", "5, 0.0, 0.0, 0.6, 1.0"
    })
    void testHeld(int kind, double rain, double snow, double low, double high)
    {
        rig.weather(kind);
        double calmest = 1.0;
        double strongest = 0.0;
        for (int i = 0; i < 200; i++)
        {
            run(1.0);
            assertEquals(rain, weather.getRain(), 1.0e-9);
            assertEquals(snow, weather.getSnow(), 1.0e-9);
            calmest = Math.min(calmest, weather.getWind());
            strongest = Math.max(strongest, weather.getWind());
        }

        assertEquals(kind, weather.getAsked());
        assertEquals(kind == Stage.WEATHER_FOG ? 1.0 : 0.0, weather.getFog(), 0.0);
        assertEquals(kind == Stage.WEATHER_DUST ? 1.0 : 0.0, weather.getDust(), 0.0);
        assertTrue(calmest >= low);
        assertTrue(strongest <= high + 1.0e-9);
        assertTrue(strongest > high - 0.04);
    }

    /**
     * A weather chosen while another one runs comes by a fade, and the sequence goes on from the weather shown.
     */
    @Test
    void testChoose()
    {
        rig.hour(StageRig.DAY);
        rig.weather(Stage.WEATHER_CLEAR);
        assertEquals(CommandBuffer.NO_TINT, weather.getLight());
        weather.choose(Stage.WEATHER_STORM);
        double rain = 0.0;
        int green = 255;
        for (int i = 0; i < 6; i++)
        {
            run(Weather.QUICK_FADE / 6.0 - StageRig.STEP / 100.0);
            assertTrue(weather.getRain() > rain);
            assertTrue((weather.getLight() >> 8 & 0xFF) < green);
            rain = weather.getRain();
            green = weather.getLight() >> 8 & 0xFF;
        }
        assertEquals(1.0, rain, 1.0e-3);
        assertEquals(0x8A, (double) green, 2.0);

        weather.choose(Stage.WEATHER_RANDOM);
        assertSame(Climate.STORM, weather.getClimate());
        run(20.0);
        assertSame(Climate.STORM, weather.getClimate());
        run(50.0 + Weather.FADE);
        assertSame(Climate.RAIN, weather.getClimate());
    }

    /**
     * The light of the soldiers is that of the hour under the cover: grey in a storm by day, less so in the night,
     * pale in the snow; and white and cold in a lightning, even in the night.
     */
    @Test
    void testTint()
    {
        final String figures = "figures";
        rig.hour(StageRig.NIGHT);
        rig.weather(Stage.WEATHER_CLEAR);
        final int night = green(weather.getTint(figures));
        rig.weather(Stage.WEATHER_STORM);
        final int storm = green(weather.getTint(figures));
        assertTrue(storm < night);
        assertTrue(storm > night * 0.7);
        for (int i = 0; i < 2000 && weather.getFlash() < 1.0; i++)
        {
            run(StageRig.STEP);
        }
        assertTrue(green(weather.getTint(figures)) > 200);

        rig.hour(StageRig.DAY);
        rig.weather(Stage.WEATHER_SNOW);
        assertTrue(green(weather.getTint(figures)) > 220);
    }

    /**
     * The light goes to that of a fog, nearly the same, and to that of a dust, warm, without a jump, and comes back.
     *
     * @param kind The weather.
     * @param red The red it ends at.
     * @param blue The blue.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "4, 230, 245", "5, 240, 168"
    })
    void testFade(int kind, int red, int blue)
    {
        rig.hour(StageRig.DAY);
        rig.weather(Stage.WEATHER_CLEAR);
        weather.choose(kind);
        int last = 0xFF;
        for (int i = 0; i < Weather.QUICK_FADE / StageRig.STEP; i++)
        {
            run(StageRig.STEP);
            final int now = weather.getTint("figures") & 0xFF;
            assertTrue(now <= last && now >= last - 2);
            last = now;
        }
        assertEquals(red, (double) (weather.getTint("figures") >> 16 & 0xFF), 1.0);
        assertEquals(blue, (double) last, 1.0);
        weather.choose(Stage.WEATHER_CLEAR);
        run(Weather.QUICK_FADE + StageRig.STEP);
        assertEquals(CommandBuffer.NO_TINT, weather.getTint("figures"));
    }

    /**
     * Returns the green of a color.
     *
     * @param argb The color.
     * @return The channel.
     */
    private static int green(int argb)
    {
        return argb >> 8 & 0xFF;
    }

    /**
     * There is neither a lightning nor a thunder out of a storm.
     *
     * @param kind The weather.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        Stage.WEATHER_CLEAR, Stage.WEATHER_RAIN, Stage.WEATHER_SNOW, Stage.WEATHER_FOG, Stage.WEATHER_DUST
    })
    void testNoThunder(int kind)
    {
        rig.weather(kind);
        for (int i = 0; i < 7200; i++)
        {
            run(StageRig.STEP);
            assertEquals(0.0, weather.getFlash(), 0.0);
            assertEquals(0.0, weather.getLightning().pollThunder(), 0.0);
        }
    }

    /**
     * Each lightning of a storm is followed by one thunder, later and weaker when it is far; there are never two
     * lightnings close to each other.
     */
    @Test
    void testThunder()
    {
        rig.weather(Stage.WEATHER_STORM);
        int lightnings = 0;
        int claps = 0;
        double since = Lightning.WAIT_MIN;
        double nearest = 0.0;
        for (int i = 0; i < 18000; i++)
        {
            final boolean dark = weather.getLightning().getFlash() < 1.0;
            run(StageRig.STEP);
            since += StageRig.STEP;
            if (dark && weather.getLightning().getFlash() >= 1.0)
            {
                assertEquals(lightnings, claps);
                assertTrue(lightnings == 0 || since > Lightning.WAIT_MIN - 0.05);
                lightnings++;
                since = 0.0;
            }
            final double clap = weather.getLightning().pollThunder();
            if (clap > 0.0)
            {
                claps++;
                assertTrue(since >= Lightning.NEAREST - 0.02 && since <= Lightning.FARTHEST + 0.02);
                assertTrue(clap <= 1.0);
                assertEquals(1.0 - 0.65 * (since - 0.35) / 1.65, clap, 0.02);
                nearest = Math.max(nearest, clap);
            }
        }

        assertTrue(lightnings > 25);
        assertTrue(lightnings - claps <= 1);
        assertTrue(nearest > 0.8);
    }

    /**
     * The rain, the snow and the dust fill the frame at the closest view, at the widest, and at an end of the arena, the near
     * ones apart, over the soldiers; nothing is left once the weather is clear.
     *
     * @param kind The weather.
     * @param left The place of the left soldier.
     * @param right The place of the right one.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "2, -1.0, 1.0", "2, -5.975, 5.975", "2, 4.9, 5.975", "3, -1.0, 1.0", "3, -5.975, 5.975", "3, 4.9, 5.975",
        "5, -1.0, 1.0", "5, -5.975, 5.975", "5, 4.9, 5.975"
    })
    void testShowers(int kind, double left, double right)
    {
        final Showers showers = new Showers(StageRig.resources(),
                                            rig.pictures,
                                            weather,
                                            rig.hours.getCycle(),
                                            rig.camera.getProjection());
        rig.weather(kind);
        // The camera pulls back while it falls: no part of the view it discovers is empty.
        for (int i = 0; i < 700; i++)
        {
            rig.camera.frame(left, 0.0, right, 0.0);
            step(showers);
        }
        showers.renderBack(rig.commands, 0, 1.0);
        final int[] cells = count(rig.present());
        for (final int cell : cells)
        {
            assertTrue(cell > 4);
        }
        showers.renderFront(rig.commands, 0, 1.0);
        final List<RecordedCommand> near = rig.present();
        assertTrue(near.size() > 5);
        assertTrue(near.size() < 110);
        assertEquals(Layers.NEAR_FALL, near.get(0).getLayer());
        assertEquals(0L, showers.getDropped());

        rig.weather(Stage.WEATHER_CLEAR);
        for (int i = 0; i < 1500; i++)
        {
            step(showers);
        }
        showers.renderBack(rig.commands, 0, 1.0);
        showers.renderFront(rig.commands, 0, 1.0);
        assertTrue(rig.present().isEmpty());
        showers.release();
    }

    /**
     * Advances the weather and what falls.
     *
     * @param showers What falls.
     */
    private void step(Showers showers)
    {
        rig.camera.update(StageRig.STEP);
        rig.camera.sample(1.0);
        weather.update(StageRig.STEP);
        showers.update(StageRig.STEP);
    }

    /**
     * Counts the drops or the flakes in each part of the frame above the ground.
     *
     * @param drawn The commands.
     * @return The number in each of eight columns.
     */
    private static int[] count(List<RecordedCommand> drawn)
    {
        final int[] cells = new int[8];
        for (final RecordedCommand command : drawn)
        {
            final int layer = command.getLayer();
            assertTrue(layer == Layers.SPLASHES || layer == Layers.FAR_FALL || layer == Layers.MIDDLE_FALL);
            final int column = (int) Math.floor(command.getX() / 80.0);
            if (column >= 0 && column < cells.length && command.getY() > 0.0F && layer != Layers.SPLASHES)
            {
                cells[column]++;
            }
        }
        return cells;
    }

    /**
     * The dust stays close to the ground: nothing of it is nearer to the top of the frame than the mountains.
     */
    @Test
    void testDust()
    {
        final Showers showers = new Showers(StageRig.resources(),
                                            rig.pictures,
                                            weather,
                                            rig.hours.getCycle(),
                                            rig.camera.getProjection());
        rig.weather(Stage.WEATHER_DUST);
        for (int i = 0; i < 600; i++)
        {
            step(showers);
        }
        showers.renderBack(rig.commands, 0, 1.0);
        showers.renderFront(rig.commands, 0, 1.0);
        final List<RecordedCommand> drawn = rig.present();
        assertTrue(drawn.size() > 100);
        for (final RecordedCommand command : drawn)
        {
            assertTrue(command.getY() > 80.0F);
        }
        showers.release();
    }

    /**
     * The drops of a rain land across a band of the moor, wherever the camera is, and each one splashes where it lands.
     *
     * @param kind The rain.
     * @param away The place of the soldiers from the middle.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "RAIN_FAR, 1.0", "RAIN_MIDDLE, 1.0", "RAIN_NEAR, 1.0", "RAIN_FAR, 5.975", "RAIN_MIDDLE, 5.975"
    })
    void testLanding(Falling kind, double away)
    {
        final Projection projection = rig.camera.getProjection();
        final Fall fall = new Fall(StageRig.resources(), kind, rig.pictures.sheet("raindrop"));
        final Splashes splashes = new Splashes(StageRig.resources(), rig.pictures.sheet("splash"));
        double low = StageCamera.HEIGHT * 2.0;
        double high = 0.0;
        int landed = 0;
        for (int i = 0; i < 400; i++)
        {
            rig.camera.frame(-away, 0.0, away, 0.0);
            rig.camera.update(StageRig.STEP);
        }
        rig.camera.sample(1.0);
        for (int i = 0; i < 600; i++)
        {
            splashes.clear();
            fall.update(StageRig.STEP, projection, 0.5, 2.0);
            splashes.update(StageRig.STEP, kind.getDepth(), fall.getEmitter());
            splashes.render(rig.commands, projection, 0, CommandBuffer.NO_TINT);
            final List<RecordedCommand> drawn = rig.present();
            final int count = fall.getEmitter().getLandingCount();
            assertEquals(count, drawn.size());
            for (int j = 0; j < count; j++)
            {
                final double line = projection.toScreenY(fall.getEmitter().getLandingY(j), kind.getZ());
                final RecordedCommand splash = drawn.get(j);
                assertEquals(projection.toScreenX(fall.getEmitter().getLandingX(j), kind.getZ()), splash.getX(), 0.01);
                assertEquals(line, splash.getY() + splash.getPivotY() * splash.getScaleY(), 0.1);
                low = Math.min(low, line);
                high = Math.max(high, line);
                landed++;
            }
        }
        final double farthest = projection.toScreenY(0.0, kind.getFarthest());
        final double nearest = projection.toScreenY(0.0, kind.getNearest());
        assertTrue(landed > 20);
        assertEquals(farthest, low, (nearest - farthest) * 0.2);
        assertEquals(nearest, high, (nearest - farthest) * 0.2);
        splashes.release();
        fall.release();
    }

    /**
     * The rain splashes on the ground, the snow and the dust do not.
     */
    @Test
    void testSplashes()
    {
        final Showers showers = new Showers(StageRig.resources(),
                                            rig.pictures,
                                            weather,
                                            rig.hours.getCycle(),
                                            rig.camera.getProjection());
        rig.weather(Stage.WEATHER_RAIN);
        assertTrue(splashes(showers) > 20);
        showers.start();
        rig.weather(Stage.WEATHER_SNOW);
        assertEquals(0, splashes(showers));
        rig.weather(Stage.WEATHER_DUST);
        assertEquals(0, splashes(showers));
        showers.release();
    }

    /**
     * Counts the splashes after some time, all of them on the ground of the frame.
     *
     * @param showers What falls.
     * @return The number.
     */
    private int splashes(Showers showers)
    {
        for (int i = 0; i < 300; i++)
        {
            step(showers);
        }
        showers.renderBack(rig.commands, 0, 1.0);
        int splashes = 0;
        for (final RecordedCommand command : rig.present())
        {
            if (command.getLayer() == Layers.SPLASHES)
            {
                splashes++;
                assertTrue(command.getY() > StageCamera.HORIZON);
            }
        }
        assertFalse(showers.getDropped() > 0L);
        return splashes;
    }
}
