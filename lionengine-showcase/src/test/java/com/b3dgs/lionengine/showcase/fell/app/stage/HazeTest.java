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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.testsupport.RecordedCommand;

/**
 * Tests {@link Haze}, and what the fog and the dust change on the moor.
 */
final class HazeTest
{
    /** The rig. */
    private final StageRig rig = new StageRig();
    /** The haze. */
    private final Haze haze = new Haze(rig.pictures, rig.weather, rig.hours.getCycle(), rig.camera.getProjection());

    /**
     * Creates the test.
     */
    HazeTest()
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
     * Sets the soldiers and waits for the camera.
     *
     * @param left The place of the left soldier.
     * @param right The place of the right one.
     */
    private void view(double left, double right)
    {
        for (int i = 0; i < 400; i++)
        {
            rig.camera.frame(left, 0.0, right, 0.0);
            rig.camera.update(StageRig.STEP);
            haze.update(StageRig.STEP);
        }
        rig.camera.sample(1.0);
    }

    /**
     * Draws the haze behind the soldiers, then before them.
     *
     * @return The commands.
     */
    private List<RecordedCommand> draw()
    {
        haze.renderBack(rig.commands, 0);
        haze.renderFront(rig.commands, Layers.MOTES + 1);
        return rig.present();
    }

    /**
     * Returns the alpha a command is drawn with.
     *
     * @param command The command.
     * @return The alpha, in {@code [0, 1]}.
     */
    private static double alpha(RecordedCommand command)
    {
        return command.getAlpha() * (command.getTint() >>> 24) / 255.0;
    }

    /**
     * There is no haze under a clear sky; a fog and a dust cover the width of the frame at every view, thicker with
     * the distance, and what is before the soldiers is thin and under their knees.
     *
     * @param kind The weather.
     * @param left The place of the left soldier.
     * @param right The place of the right one.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "4, -1.0, 1.0", "4, -5.975, 5.975", "4, 4.9, 5.975", "5, -1.0, 1.0", "5, -5.975, 5.975", "5, 4.9, 5.975"
    })
    void testDepth(int kind, double left, double right)
    {
        view(left, right);
        assertTrue(draw().isEmpty());

        rig.weather(kind);
        final double knees = rig.camera.getProjection().toScreenY(0.5, 0.0);
        final int[] layers =
        {
            Layers.FAR_HAZE, Layers.MIDDLE_HAZE, Layers.LOW_HAZE, Layers.MOTES + 1 + Layers.NEAR_HAZE
        };
        final double[] last = new double[layers.length];
        final double[] first = new double[layers.length];
        final double[] strengths = new double[layers.length];
        Arrays.fill(first, StageCamera.WIDTH);
        for (final RecordedCommand command : draw())
        {
            int index = 0;
            while (layers[index] != command.getLayer())
            {
                index++;
            }
            final double x = command.getX() - command.getPivotX() * command.getScaleX();
            first[index] = Math.min(first[index], x);
            last[index] = Math.max(last[index], x + command.getSourceWidth() * command.getScaleX());
            strengths[index] = Math.max(strengths[index], alpha(command));
            if (index == layers.length - 1)
            {
                assertTrue(command.getY() - command.getPivotY() * command.getScaleY() > knees);
            }
        }
        for (int i = 0; i < layers.length; i++)
        {
            assertTrue(first[i] <= 0.0);
            assertTrue(last[i] >= StageCamera.WIDTH);
            assertTrue(i == 0 || strengths[i] <= strengths[i - 1]);
        }
        assertTrue(strengths[0] > 0.8);
        assertTrue(strengths[layers.length - 1] < 0.25);
    }

    /**
     * The haze comes and goes with its weather, without a jump, and has the color of the hour; one that turns into the
     * other goes through the colors between them.
     */
    @Test
    void testFade()
    {
        rig.hour(StageRig.DAY);
        rig.weather.choose(Stage.WEATHER_FOG);
        double before = 0.0;
        for (int i = 0; i < Weather.QUICK_FADE / StageRig.STEP; i++)
        {
            rig.weather.update(StageRig.STEP);
            final List<RecordedCommand> drawn = draw();
            final double now = drawn.isEmpty() ? 0.0 : alpha(drawn.get(0));
            assertTrue(now >= before && now - before < 0.02);
            before = now;
        }
        assertEquals(1.0, before, 1.0e-3);
        final int fog = draw().get(0).getTint();
        rig.hour(StageRig.NIGHT);
        assertNotEquals(fog, draw().get(0).getTint());

        rig.hour(StageRig.DAY);
        rig.weather.choose(Stage.WEATHER_DUST);
        int blue = fog & 0xFF;
        for (int i = 0; i < Weather.QUICK_FADE / StageRig.STEP; i++)
        {
            rig.weather.update(StageRig.STEP);
            final RecordedCommand veil = draw().get(0);
            assertTrue((veil.getTint() & 0xFF) <= blue);
            assertTrue(alpha(veil) > 0.8);
            blue = veil.getTint() & 0xFF;
        }
        assertTrue(blue < (fog & 0xFF) - 60);
    }

    /**
     * The banks drift slowly in a fog, and fast with the gusts of a dust.
     */
    @Test
    void testDrift()
    {
        rig.weather(Stage.WEATHER_FOG);
        final double slow = drift();
        assertTrue(slow > 0.0 && slow < 30.0);
        rig.weather(Stage.WEATHER_DUST);
        assertTrue(drift() > 150.0);
    }

    /**
     * Measures the drift of the near bank.
     *
     * @return The pixels it moves by in half a second.
     */
    private double drift()
    {
        final double from = nearX();
        for (int i = 0; i < 30; i++)
        {
            haze.update(StageRig.STEP);
        }
        final double width = 1024.0;
        return (nearX() - from + width) % width;
    }

    /**
     * Returns the place of the near bank.
     *
     * @return The column of the first of its pictures.
     */
    private double nearX()
    {
        final List<RecordedCommand> drawn = draw();
        for (final RecordedCommand command : drawn)
        {
            if (command.getLayer() == Layers.MOTES + 1 + Layers.NEAR_HAZE)
            {
                return command.getX() + 1024.0;
            }
        }
        throw new AssertionError("No bank");
    }

    /**
     * The far things of the moor fade in a fog, down to a shape, and those beside the soldiers do not.
     */
    @Test
    void testMoor()
    {
        final Moor moor = new Moor(rig.pictures, rig.camera, rig.weather);
        view(-1.0, 1.0);
        rig.weather(Stage.WEATHER_FOG);
        moor.renderBack(rig.commands, 0, rig.hours.getCycle(), 0.0);
        double least = 1.0;
        double most = 0.0;
        for (final RecordedCommand command : rig.present())
        {
            if (command.getLayer() == Layers.PROPS)
            {
                least = Math.min(least, command.getAlpha());
                most = Math.max(most, command.getAlpha());
            }
        }
        assertEquals(1.0, most, 0.0);
        assertTrue(least > 0.15 && least < 0.6);
    }

    /**
     * The tufts roll with the dust and with nothing else.
     */
    @Test
    void testTufts()
    {
        final Motes motes = new Motes(rig.pictures,
                                      rig.hours.getCycle(),
                                      rig.camera.getProjection(),
                                      rig.weather);
        rig.hour(StageRig.DAY);
        rig.weather(Stage.WEATHER_FOG);
        motes.renderBack(rig.commands, 0, 1.0, 1.0);
        final int still = turned();
        rig.weather(Stage.WEATHER_DUST);
        motes.renderBack(rig.commands, 0, 1.0, 1.0);
        assertEquals(0, still);
        assertEquals(3, turned());
    }

    /**
     * Counts the tufts drawn.
     *
     * @return The number.
     */
    private int turned()
    {
        int tufts = 0;
        for (final RecordedCommand command : rig.present())
        {
            if (command.getSourceWidth() == 22 && command.getSourceHeight() == 22)
            {
                tufts++;
            }
        }
        return tufts;
    }
}
