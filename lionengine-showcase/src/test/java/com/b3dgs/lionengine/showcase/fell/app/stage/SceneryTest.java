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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.testsupport.RecordedCommand;

/**
 * Tests of {@link Hours}, {@link Landscape}, {@link Moor} and {@link Motes}: the cycle, the colors of the hour and what
 * they are given to, the shadows, the near things that fade, the leaves and the fireflies.
 */
final class SceneryTest
{
    /** Leaves behind the soldiers. */
    private static final int LEAVES = 6;
    /** Fireflies. */
    private static final int FIREFLIES = 9;

    /** The rig. */
    private final StageRig rig = new StageRig();

    /**
     * Creates the test.
     */
    SceneryTest()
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
     * The four hours follow each other in four minutes, over one background.
     */
    @Test
    void testCycle()
    {
        assertEquals(StageRig.PERIOD, rig.hours.getCycle().getPeriod(), 0.0);
        assertFalse(rig.hours.getCycle().getBackground().isClosed());
        final double[] seconds =
        {
            StageRig.DAWN, StageRig.DAY, StageRig.DUSK, StageRig.NIGHT
        };
        for (int i = 0; i < seconds.length; i++)
        {
            rig.hour(seconds[i]);
            assertEquals(1.0, rig.hours.getCycle().getPresence(i), 0.0);
            assertEquals(seconds[i] / StageRig.PERIOD, rig.hours.getPosition(), 1.0e-9);
        }
    }

    /**
     * By day the stars have the very color of the sky behind them; in the night they do not.
     */
    @Test
    void testStars()
    {
        final Landscape landscape = new Landscape(rig.pictures, rig.hours, rig.camera, rig.weather);
        rig.hour(StageRig.DAY);
        assertTrue(isSky(landscape, 0));
        assertTrue(isSky(landscape, 60));
        rig.hour(StageRig.NIGHT);
        assertFalse(isSky(landscape, 0));
    }

    /**
     * Compares the brightest star of a line with the sky.
     *
     * @param landscape The land.
     * @param line The line, the first one of a band.
     * @return {@code true} if they have the same color.
     */
    private boolean isSky(Landscape landscape, int line)
    {
        rig.hours.resolve(rig.weather.getLight(), false);
        landscape.render(rig.commands, 0, 1.0);
        final List<RecordedCommand> drawn = rig.present();
        int sky = 0;
        int palette = CommandBuffer.NO_RASTER;
        for (final RecordedCommand command : drawn)
        {
            if (command.getLayer() < 0 && Math.round(command.getY()) <= line)
            {
                sky = command.getTint();
            }
            if (command.getLayer() == Layers.STARS)
            {
                palette = command.getLinePalette();
            }
        }
        final int colors = rig.backend.getLineColors(palette).length / StageCamera.HEIGHT;
        final int star = rig.backend.getLineColors(palette)[line * colors];
        return (star & 0xFFFFFF) == (sky & 0xFFFFFF);
    }

    /**
     * The far layers take the colors of the hour, the ground its tint; the ground is between the hills and the forest.
     */
    @Test
    void testLand()
    {
        final Landscape landscape = new Landscape(rig.pictures, rig.hours, rig.camera, rig.weather);
        rig.hour(StageRig.DUSK);
        rig.hours.resolve(rig.weather.getLight(), false);
        landscape.render(rig.commands, 3, 1.0);
        int ground = 0;
        for (final RecordedCommand command : rig.present())
        {
            final int layer = command.getLayer() - 3;
            if (layer == Layers.GROUND)
            {
                ground++;
                assertEquals(rig.hours.getCycle().getTintColor("ground"), command.getTint());
                assertEquals(CommandBuffer.NO_RASTER, command.getIndexMap());
            }
            else if (command.getLayer() >= 0)
            {
                assertNotEquals(CommandBuffer.NO_RASTER, command.getIndexMap());
                assertTrue(layer <= Layers.BATTLE);
            }
        }
        assertEquals(1, ground);
    }

    /**
     * The shadows are long and to the right at dawn, short by day, long and to the left at dusk.
     */
    @Test
    void testShadows()
    {
        final Moor moor = new Moor(rig.pictures, rig.camera, rig.weather);
        final RecordedCommand dawn = shadow(moor, StageRig.DAWN);
        final RecordedCommand day = shadow(moor, StageRig.DAY);
        final RecordedCommand dusk = shadow(moor, StageRig.DUSK);

        assertTrue(dawn.getScaleX() > 2.0F * day.getScaleX());
        assertEquals(dawn.getScaleX(), dusk.getScaleX(), 1.0e-6F);
        assertTrue(dawn.getX() > day.getX());
        assertTrue(dusk.getX() < day.getX());
    }

    /**
     * Draws the things behind the soldiers at an hour.
     *
     * @param moor The moor.
     * @param second The second of the cycle.
     * @return The first shadow.
     */
    private RecordedCommand shadow(Moor moor, double second)
    {
        rig.hour(second);
        moor.renderBack(rig.commands, 0, rig.hours.getCycle(), 0.0);
        final RecordedCommand first = rig.present().get(0);
        assertEquals(Layers.SHADOWS, first.getLayer());
        return first;
    }

    /**
     * The near things are drawn while the soldiers fight, fade when the camera comes close, and are gone near a blow.
     */
    @Test
    void testNear()
    {
        final Moor moor = new Moor(rig.pictures, rig.camera, rig.weather);
        assertEquals(1.0F, near(moor).get(0).getAlpha(), 0.0F);

        rig.camera.closeUp(0.0, 10.0);
        boolean faded = false;
        for (int i = 0; i < 120; i++)
        {
            rig.camera.update(StageRig.STEP);
            rig.camera.sample(1.0);
            final List<RecordedCommand> drawn = near(moor);
            faded |= !drawn.isEmpty() && drawn.get(0).getAlpha() < 0.8F;
        }

        assertTrue(faded);
        assertTrue(near(moor).isEmpty());
    }

    /**
     * Draws the near things.
     *
     * @param moor The moor.
     * @return The commands.
     */
    private List<RecordedCommand> near(Moor moor)
    {
        moor.renderFront(rig.commands, 0);
        return rig.present();
    }

    /**
     * Leaves float by day and fireflies in the night, both while the night falls.
     */
    @Test
    void testMotes()
    {
        final Motes motes = new Motes(rig.pictures, rig.hours.getCycle(), rig.camera.getProjection(), rig.weather);
        assertEquals(LEAVES, motes(motes, StageRig.DAY));
        assertEquals(FIREFLIES, motes(motes, StageRig.NIGHT));
        assertEquals(LEAVES + FIREFLIES, motes(motes, 150.0));

        motes.renderFront(rig.commands, 0, 1.0);
        assertEquals(2, rig.present().size());
        rig.hour(StageRig.NIGHT);
        motes.renderFront(rig.commands, 0, 1.0);
        assertTrue(rig.present().isEmpty());
    }

    /**
     * Neither leaves nor fireflies float in the snow.
     */
    @Test
    void testMotesInSnow()
    {
        final Motes motes = new Motes(rig.pictures, rig.hours.getCycle(), rig.camera.getProjection(), rig.weather);
        rig.weather(Stage.WEATHER_SNOW);
        assertEquals(0, motes(motes, StageRig.DAY));
        final int clear = FIREFLIES;
        rig.weather(Stage.WEATHER_STORM);
        assertTrue(motes(motes, StageRig.NIGHT) < clear);
    }

    /**
     * The colors of the landscape go under the light of the weather; a lightning gives them those of the day, under
     * its own light, whatever the hour, and the hour takes them back.
     */
    @Test
    void testLight()
    {
        final Landscape landscape = new Landscape(rig.pictures, rig.hours, rig.camera, rig.weather);
        rig.hour(StageRig.NIGHT);
        final int[] night = colors(landscape, 0xFFFFFFFF, false);
        final int[] dark = colors(landscape, 0xFF804020, false);
        final int[] again = colors(landscape, 0xFFFFFFFF, false);
        final int[] flash = colors(landscape, 0xFFFFFFFF, true);
        final int[] pale = colors(landscape, 0xFF808080, true);
        final int[] after = colors(landscape, 0xFFFFFFFF, false);
        rig.hour(StageRig.DAY);
        final int[] day = colors(landscape, 0xFFFFFFFF, false);

        assertArrayEquals(night, again);
        assertArrayEquals(night, after);
        assertTrue(sum(night) > 0L);
        assertEquals(sum(night) * 0x40 / 255.0, (double) sum(dark), night.length);
        assertTrue(sum(flash) > sum(night) * 2.0);
        assertEquals(sum(flash) * 0x80 / 255.0, (double) sum(pale), flash.length);
        assertArrayEquals(day, flash);
    }

    /**
     * The light of the weather leaves the sky and the tints of the hour as they are: a cover, a fog or a dust comes
     * before the sky, and what is lit by the hour alone, such as the rain, still shows.
     */
    @Test
    void testUnlit()
    {
        final Landscape landscape = new Landscape(rig.pictures, rig.hours, rig.camera, rig.weather);
        rig.hour(StageRig.DUSK);
        final List<Integer> clear = sky(landscape, 0xFFFFFFFF);
        final int tint = rig.hours.getCycle().getTintColor(Motes.PARTICLES);

        assertTrue(clear.size() > 20);
        assertEquals(clear, sky(landscape, 0xFF404040));
        assertEquals(tint, rig.hours.getCycle().getTintColor(Motes.PARTICLES));
    }

    /**
     * Returns the colors of the bands of the sky.
     *
     * @param landscape The land.
     * @param light The light of the weather.
     * @return The colors, from the top.
     */
    private List<Integer> sky(Landscape landscape, int light)
    {
        rig.hours.resolve(light, false);
        landscape.render(rig.commands, 0, 1.0);
        final List<Integer> colors = new ArrayList<>();
        for (final RecordedCommand command : rig.present())
        {
            if (command.getLayer() < 0)
            {
                colors.add(command.getTint());
            }
        }
        return colors;
    }

    /**
     * Returns the colors the mountains are drawn with.
     *
     * @param landscape The land.
     * @param light The light of the weather.
     * @param lightning Whether a lightning lights the moor.
     * @return The colors of every line.
     */
    private int[] colors(Landscape landscape, int light, boolean lightning)
    {
        rig.hours.resolve(light, lightning);
        landscape.render(rig.commands, 0, 1.0);
        int palette = 0;
        for (final RecordedCommand command : rig.present())
        {
            if (command.getLayer() == Layers.MOUNTAINS)
            {
                palette = command.getLinePalette();
            }
        }
        return rig.backend.getLineColors(palette).clone();
    }

    /**
     * Adds the greens of colors.
     *
     * @param colors The colors.
     * @return The sum.
     */
    private static long sum(int... colors)
    {
        long sum = 0L;
        for (final int color : colors)
        {
            sum += color >> 8 & 0xFF;
        }
        return sum;
    }

    /**
     * Draws the motes behind the soldiers.
     *
     * @param motes The motes.
     * @param second The second of the cycle.
     * @return The number of commands.
     */
    private int motes(Motes motes, double second)
    {
        rig.hour(second);
        motes.renderBack(rig.commands, 0, 1.0, 1.0);
        return rig.present().size();
    }
}
