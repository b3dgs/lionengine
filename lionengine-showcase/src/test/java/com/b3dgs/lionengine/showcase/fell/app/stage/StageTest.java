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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link Stage} as the scenes use it: a match, its hours, its camera, the frame it draws, and that a step and a
 * frame allocate nothing.
 */
final class StageTest
{
    /** Seed of the matches. */
    private static final long SEED = 11L;
    /** First layer given to the stage. */
    private static final int BACK = 2;
    /** First layer over the soldiers. */
    private static final int FRONT = BACK + Stage.BACK_LAYERS + 3;
    /** Steps of an allocation round. */
    private static final int STEPS = 600;

    /** The backend. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(StageCamera.WIDTH, StageCamera.HEIGHT, 2048);
    /** The stage. */
    private final Stage stage = new Stage(StageRig.resources(), backend);

    /**
     * Creates the test.
     */
    StageTest()
    {
        super();
        backend.keepLastFrames(1);
    }

    /**
     * Releases the stage.
     */
    @AfterEach
    void close()
    {
        stage.release();
    }

    /**
     * Holds the soldiers at two places.
     *
     * @param left The place of the left one.
     * @param right The place of the right one.
     * @param steps The number of steps.
     */
    private void hold(double left, double right, int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            stage.frame(left, 0.0, right, 0.0);
            stage.update(StageRig.STEP);
        }
        stage.sample(1.0);
    }

    /**
     * A match starts at the hour of its seed, always the same one, at the closest view.
     */
    @Test
    void testStart()
    {
        stage.start(SEED);
        final double hour = stage.getHour();
        hold(-5.0, 5.0, 60);
        assertNotEquals(hour, stage.getHour(), 1.0e-6);
        stage.start(SEED + 1L);
        final double other = stage.getHour();
        stage.start(SEED);

        assertEquals(hour, stage.getHour(), 0.0);
        assertNotEquals(hour, other, 0.01);
        assertEquals(320.0, stage.getOriginX(), 1.0e-9);
        assertEquals(298.0, stage.getGroundY(), 1.0e-9);
        assertEquals(64.0, stage.getPixelsPerMeter(), 1.0e-9);
    }

    /**
     * The place given to the caller follows the camera: both soldiers are in the frame, their feet on the ground of the
     * depth of the fight, smaller when they are far apart.
     */
    @Test
    void testPlace()
    {
        stage.start(SEED);
        hold(-5.975, 5.975, STEPS);

        final double scale = stage.getPixelsPerMeter();
        assertEquals(64.0 * 0.576, scale, 0.5);
        assertEquals(196.0 + 1.59375 * scale, stage.getGroundY(), 1.0e-6);
        assertTrue(stage.getOriginX() - 5.975 * scale > 0.0);
        assertTrue(stage.getOriginX() + 5.975 * scale < StageCamera.WIDTH);
    }

    /**
     * A frame between two steps is between their two places.
     */
    @Test
    void testSample()
    {
        stage.start(SEED);
        hold(-1.0, 1.0, 1);
        hold(0.5, 2.5, 5);
        final double after = stage.getOriginX();
        stage.sample(0.0);
        final double before = stage.getOriginX();
        stage.sample(0.5);

        assertTrue(before > after);
        assertEquals((before + after) / 2.0, stage.getOriginX(), 1.0e-6);
    }

    /**
     * Through a cycle of four minutes, the night comes and goes, and the light of the soldiers with it: white by day,
     * darker and blue in the night.
     */
    @Test
    void testHours()
    {
        stage.setWeather(Stage.WEATHER_CLEAR);
        stage.start(SEED);
        double most = 0.0;
        double least = 1.0;
        for (int second = 0; second < 240; second++)
        {
            stage.update(1.0);
            final double night = stage.getNight();
            final int tint = stage.getFigureTint();
            most = Math.max(most, night);
            least = Math.min(least, night);
            assertTrue(stage.getHour() >= 0.0 && stage.getHour() < 1.0);
            if (night >= 1.0)
            {
                assertEquals(0xFF859EE0, tint);
            }
            if (Math.abs(stage.getHour() - StageRig.DAY / StageRig.PERIOD) < 0.05)
            {
                assertEquals(CommandBuffer.NO_TINT, tint);
                assertEquals(0.0, night, 0.0);
            }
        }

        assertEquals(1.0, most, 0.0);
        assertEquals(0.0, least, 0.0);
    }

    /**
     * What is behind the soldiers is drawn on the layers of the back, the rest on those of the front, and nothing else;
     * the picture of a near thing is never in the back.
     */
    @Test
    void testRender()
    {
        for (int seed = 0; seed < 12; seed++)
        {
            stage.start(seed);
            hold(-5.0, 5.0, 30);
            stage.renderBack(commands, BACK);
            final int back = commands.size();
            stage.renderFront(commands, FRONT);
            assertTrue(commands.size() > back);
            backend.present(commands);
            commands.clear();
            check(backend.getLastFrame(), back);
        }
    }

    /**
     * Checks the layers of a frame.
     *
     * @param drawn The commands, from the back to the front.
     * @param back The number of commands behind the soldiers.
     */
    private static void check(List<RecordedCommand> drawn, int back)
    {
        for (int i = 0; i < drawn.size(); i++)
        {
            final int layer = drawn.get(i).getLayer();
            if (i < back)
            {
                assertTrue(layer < BACK + Stage.BACK_LAYERS);
                assertTrue(layer >= BACK || layer == Integer.MIN_VALUE);
            }
            else
            {
                assertTrue(layer >= FRONT && layer < FRONT + Stage.FRONT_LAYERS);
                for (int j = 0; j < back; j++)
                {
                    assertFalse(layer == FRONT && drawn.get(j).getTexture() == drawn.get(i).getTexture());
                }
            }
        }
    }

    /**
     * A strong blow shakes the view and scatters the crows, which caw; the last blow brings the camera close.
     */
    @Test
    void testBlow()
    {
        stage.start(SEED);
        hold(1.0, 2.0, 200);
        while (!Double.isNaN(stage.pollCaw()))
        {
            stage.update(StageRig.STEP);
        }
        final double origin = stage.getOriginX();
        stage.shake(1.0);
        assertFalse(Double.isNaN(stage.pollCaw()));
        stage.closeUp(1.5, 1.0);
        hold(1.0, 2.0, 4);
        assertNotEquals(origin, stage.getOriginX(), 1.0e-3);
        hold(1.0, 2.0, 45);
        assertTrue(stage.getPixelsPerMeter() > 80.0);
        hold(1.0, 2.0, STEPS);
        assertEquals(64.0, stage.getPixelsPerMeter(), 1.0e-3);
    }

    /**
     * The weather chosen is that of the matches to come and of the one that runs, without a jump of the hour; the
     * scenes hear it.
     */
    @Test
    void testWeather()
    {
        assertEquals(Stage.WEATHER_RANDOM, stage.getWeather());
        stage.setWeather(Stage.WEATHER_CLEAR);
        stage.start(SEED);
        hold(-1.0, 1.0, 300);
        final double hour = stage.getHour();
        stage.setWeather(Stage.WEATHER_STORM);
        assertEquals(hour, stage.getHour(), 0.0);
        assertEquals(0.0, stage.getRain(), 0.0);
        hold(-1.0, 1.0, 200);
        assertEquals(1.0, stage.getRain(), 0.0);
        assertTrue(stage.getWind() > 0.6);
        double thunder = 0.0;
        for (int i = 0; i < 1800; i++)
        {
            hold(-1.0, 1.0, 1);
            thunder = Math.max(thunder, stage.pollThunder());
        }
        assertTrue(thunder > 0.0);
        stage.start(SEED);
        hold(-1.0, 1.0, 200);
        assertEquals(1.0, stage.getRain(), 0.0);
        assertThrows(IllegalArgumentException.class, () -> stage.setWeather(6));
        assertThrows(IllegalArgumentException.class, () -> stage.setWeather(-2));
        assertEquals(Stage.WEATHER_STORM, stage.getWeather());
    }

    /**
     * The battle far away is heard once it starts, whatever the weather, and takes the ardour the scenes give.
     */
    @Test
    void testBattle()
    {
        stage.setWeather(Stage.WEATHER_FOG);
        stage.start(SEED);
        assertEquals(0.0, stage.getBattle(), 0.0);
        assertEquals(Stage.CRY_NONE, stage.pollCry());
        hold(-1.0, 1.0, 1200);
        assertTrue(stage.getBattle() > 0.1);
        stage.setMood(1.0, 0.0);
        stage.pollCry();
        hold(-1.0, 1.0, 600);
        stage.setMood(0.2, 0.2);
        hold(-1.0, 1.0, 1200);
        assertEquals(0.0, stage.getBattle(), 0.01);
        assertThrows(IllegalArgumentException.class, () -> stage.setMood(-0.1, 0.5));
        assertThrows(IllegalArgumentException.class, () -> stage.setMood(0.5, 1.1));
        assertThrows(IllegalArgumentException.class, () -> stage.setMood(Double.NaN, 0.5));
    }

    /**
     * A step and a time that are not positive are refused.
     */
    @Test
    void testRefusals()
    {
        assertThrows(IllegalArgumentException.class, () -> stage.update(0.0));
        assertThrows(IllegalArgumentException.class, () -> stage.closeUp(0.0, 0.0));
    }

    /**
     * Every file is released, once.
     */
    @Test
    void testRelease()
    {
        stage.start(SEED);
        stage.renderBack(commands, BACK);
        final int texture = commands.size() > 0 ? texture() : 0;
        assertTrue(backend.isAlive(texture));
        stage.release();
        stage.release();

        assertFalse(backend.isAlive(texture));
    }

    /**
     * Presents the frame.
     *
     * @return The texture of its last entry.
     */
    private int texture()
    {
        backend.present(commands);
        commands.clear();
        return backend.getLastFrame().getLast().getTexture();
    }

    /**
     * Steps and frames of a match allocate nothing, from the day to the night: the camera, the hours, the crows, the
     * torches, a blow and a close-up, under each weather.
     *
     * @param kind The weather.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        Stage.WEATHER_CLEAR, Stage.WEATHER_RAIN, Stage.WEATHER_STORM, Stage.WEATHER_SNOW,
        Stage.WEATHER_FOG, Stage.WEATHER_DUST
    })
    void testAllocation(int kind)
    {
        stage.setWeather(kind);
        final Runnable round = () ->
        {
            stage.start(SEED);
            for (int i = 0; i < STEPS; i++)
            {
                final double away = 1.0 + 5.0 * i / STEPS;
                stage.frame(-away, 0.2, away, 0.0);
                if (i == STEPS / 2)
                {
                    stage.shake(1.0);
                    stage.closeUp(away, 0.5);
                }
                stage.update(i % 8 == 0 ? StageRig.PERIOD / STEPS : StageRig.STEP);
                stage.sample(0.5);
                stage.pollCaw();
                commands.clear();
                stage.renderBack(commands, BACK);
                stage.renderFront(commands, FRONT);
            }
        };

        assertEquals(0L, AllocationMeasure.steadyState(round, 1L));
    }
}
