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
package com.b3dgs.lionengine.showcase.demos.colonnade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.demos.DemoFixture;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.testsupport.RecordedCommand;

/**
 * Tests the demo Moonlit Colonnade: the walk, what is drawn and its reflection (ADR-0304).
 */
final class ColonnadeDemoTest
{
    /** Tolerance of the comparisons. */
    private static final double DELTA = 1.0e-6;
    /** Steps of a length of the walk at its largest speed. */
    private static final int LAP = 360;
    /** The bytes a round may allocate: nothing. */
    private static final long NOTHING = 1L;

    /** The demo played. */
    private final DemoFixture fixture = new DemoFixture();
    /** What is tested. */
    private ColonnadeDemo demo;

    /**
     * Creates the test.
     */
    ColonnadeDemoTest()
    {
        super();
    }

    /**
     * Starts the walk.
     */
    @BeforeEach
    void open()
    {
        demo = fixture.open(ColonnadeDemo::new);
        fixture.step();
    }

    /**
     * Releases the demo.
     */
    @AfterEach
    void close()
    {
        fixture.close();
    }

    /**
     * Returns the commands of a layer of the last frame.
     *
     * @param layer The layer.
     * @return The commands.
     */
    private List<RecordedCommand> read(int layer)
    {
        return fixture.getFrame().stream().filter(command -> command.getLayer() == layer).toList();
    }

    /**
     * Returns where the foot of the first image of a layer is.
     *
     * @param commands What is drawn.
     * @param layer The layer.
     * @return The place under the image, in pixels.
     */
    private static float foot(List<RecordedCommand> commands, int layer)
    {
        final RecordedCommand command = commands.stream().filter(one -> one.getLayer() == layer).findFirst().orElseThrow();
        return command.getY() - command.getPivotY() + command.getSourceHeight();
    }

    /**
     * Test the picture: the night behind, the mountains on the horizon, then every object of the walk.
     */
    @Test
    void testFrame()
    {
        final float horizon = DemoKit.HEIGHT / 2.0f;
        final float ridge = foot(fixture.getFrame(), Scenery.RIDGE_LAYER);
        final float hills = foot(fixture.getFrame(), Scenery.HILLS_LAYER);

        assertEquals(1, read(Scenery.BACKDROP_LAYER).size());
        assertEquals(DemoKit.WIDTH, read(Scenery.BACKDROP_LAYER).get(0).getSourceWidth());
        assertTrue(ridge >= horizon && ridge < horizon + 4.0f, () -> "Ridge foot " + ridge);
        assertTrue(hills > ridge && hills < horizon + 8.0f, () -> "Hills foot " + hills);
        assertEquals(demo.getColonnade().getLayer().getDrawn(), read(Colonnade.OBJECTS_LAYER).size());
        assertTrue(read(Colonnade.OBJECTS_LAYER).size() > Colonnade.PILLARS / 2);
    }

    /**
     * Test the reflection: the scene drawn into a texture, shown upside down under the horizon.
     */
    @Test
    void testReflection()
    {
        final Reflection reflection = demo.getReflection();
        final List<RecordedCommand> water = read(Reflection.LAYER);
        final List<RecordedCommand> drawing = fixture.getRenderer().getDrawing(reflection.getTexture());
        final float horizon = DemoKit.HEIGHT / 2.0f;
        final int last = 2 * Reflection.ROWS;

        assertEquals(1, water.size());
        assertEquals(reflection.getTexture(), water.get(0).getTexture());
        assertTrue(drawing.size() > Colonnade.PILLARS);
        assertEquals(horizon, water.get(0).getMesh().getY(0));
        assertEquals(horizon, water.get(0).getMesh().getV(0));
        assertEquals(DemoKit.HEIGHT, water.get(0).getMesh().getY(last));
        assertEquals(0.0f, water.get(0).getMesh().getV(last));

        final float foot = foot(fixture.getFrame(), Scenery.HILLS_LAYER) - horizon;

        assertEquals(foot, horizon - foot(drawing, Scenery.HILLS_LAYER), 1.0f);
        assertTrue(foot > 0.0f, () -> "Foot of the hills " + foot);
    }

    /**
     * Test the walk: it goes on by itself, and the keys change its speed and its side.
     */
    @Test
    void testWalk()
    {
        final Walk walk = demo.getWalk();
        final double start = walk.getZ();
        fixture.play(2.0);

        assertEquals(start + 2.0 * Walk.START_SPEED, walk.getZ(), DELTA);
        assertEquals(walk.getZ(), demo.getProjection().getCameraZ(), DELTA);

        fixture.press(Key.DOWN);
        fixture.play(10.0);
        fixture.release(Key.DOWN);

        assertEquals(0.0, walk.getSpeed(), DELTA);

        fixture.press(Key.RIGHT);
        fixture.play(5.0);

        assertTrue(walk.getX(1.0) > Walk.MAX_STEER - Walk.SWAY - DELTA);
    }

    /**
     * Test a finger: held above and right of where it was put, it steers and speeds up.
     */
    @Test
    void testFinger()
    {
        fixture.point(300.0, 200.0);
        fixture.press(PointerButton.LEFT);
        fixture.step();
        fixture.point(400.0, 100.0);
        fixture.play(5.0);

        assertEquals(Walk.MAX_SPEED, demo.getWalk().getSpeed(), DELTA);
        assertTrue(demo.getWalk().getX(1.0) > Walk.MAX_STEER - Walk.SWAY - DELTA);
    }

    /**
     * Test a whole length of the walk at its largest speed, each object coming back: nothing is allocated.
     */
    @Test
    void testAllocation()
    {
        fixture.press(Key.UP);
        fixture.play(3.0);
        final CommandBuffer commands = fixture.getKit().getGame().getCommands();
        final Runnable round = () ->
        {
            for (int i = 0; i < LAP; i++)
            {
                demo.update(DemoFixture.STEP);
                commands.clear();
                demo.compose(commands, 1.0);
            }
        };

        assertEquals(0L, AllocationMeasure.steadyState(round, NOTHING));
    }
}
