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
package com.b3dgs.lionengine.showcase.colonnade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.SilentAudioBackend;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.FakeDevice;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs the demo on the headless platform with the recording renderer: the real code, driven by input events applied to
 * its input state as the desktop adapter does (REQ-DEPTH-002, REQ-DEPTH-003, REQ-DEPTH-004, REQ-DOC-001, ADR-0304).
 */
final class GameTest
{
    /** Duration of a frame, in nanoseconds: one update step per frame. */
    private static final long FRAME = 16_666_667L;
    /** Frames of a second. */
    private static final int SECOND = 60;

    /** Time of the clock of the loop. */
    private final long[] now = new long[1];
    /** The platform. */
    private HeadlessPlatform platform;
    /** The renderer. */
    private RecordingBackend renderer;
    /** The demo. */
    private Game game;

    /**
     * Creates the test.
     */
    GameTest()
    {
        super();
    }

    /**
     * Creates and starts the demo.
     */
    @BeforeEach
    void start()
    {
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        new Log().getSink());
        renderer = new RecordingBackend();
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()));
        game.attach(new SilentAudioBackend());
        game.start();
        frames(2);
    }

    /**
     * Releases the demo if a test left it open.
     */
    @AfterEach
    void close()
    {
        if (game != null)
        {
            game.close();
        }
    }

    /**
     * Runs frames, one update step each.
     *
     * @param count The number of frames.
     */
    private void frames(int count)
    {
        for (int i = 0; i < count; i++)
        {
            now[0] += FRAME;
            platform.iterate();
        }
    }

    /**
     * Counts the commands of a render layer in the last frame.
     *
     * @param layer The render layer.
     * @return The number of its commands.
     */
    private int count(int layer)
    {
        int count = 0;
        for (final RecordedCommand command : renderer.getLastFrame())
        {
            if (command.getLayer() == layer)
            {
                count++;
            }
        }
        return count;
    }

    /**
     * A frame draws the sky and the ground first, at the size of the frame, then the two lines of mountains, then the
     * objects of the walk.
     */
    @Test
    void testFrame()
    {
        final List<RecordedCommand> frame = renderer.getLastFrame();
        final RecordedCommand backdrop = frame.get(0);

        assertEquals(Scenery.BACKDROP_LAYER, backdrop.getLayer());
        assertEquals(Game.WIDTH, backdrop.getSourceWidth());
        assertEquals(Game.HEIGHT, backdrop.getSourceHeight());
        assertEquals(0.0f, backdrop.getX() - backdrop.getPivotX());
        assertEquals(0.0f, backdrop.getY() - backdrop.getPivotY());
        assertEquals(1, count(Scenery.BACKDROP_LAYER));
        assertTrue(count(Scenery.RIDGE_LAYER) >= 1);
        assertTrue(count(Scenery.HILLS_LAYER) >= 1);
        assertEquals(game.getScene().getColonnade().getLayer().getDrawn(), count(Colonnade.OBJECTS_LAYER));
        assertTrue(count(Colonnade.OBJECTS_LAYER) > Colonnade.PILLARS / 2);
        assertEquals(Scenery.RIDGE_LAYER, frame.get(1).getLayer());
        assertEquals(Colonnade.OBJECTS_LAYER, frame.get(frame.size() - 1).getLayer());
    }

    /**
     * The mountains stand at the horizon, the near line lower than the far one for a camera above the floor.
     */
    @Test
    void testMountainsAtTheirDistance()
    {
        RecordedCommand ridge = null;
        RecordedCommand hills = null;
        for (final RecordedCommand command : renderer.getLastFrame())
        {
            if (command.getLayer() == Scenery.RIDGE_LAYER)
            {
                ridge = command;
            }
            else if (command.getLayer() == Scenery.HILLS_LAYER)
            {
                hills = command;
            }
        }
        final float horizon = Game.HEIGHT / 2.0f;
        final float ridgeFoot = ridge.getY() - ridge.getPivotY() + ridge.getSourceHeight();
        final float hillsFoot = hills.getY() - hills.getPivotY() + hills.getSourceHeight();

        assertTrue(ridgeFoot >= horizon && ridgeFoot < horizon + 4.0f, () -> "Ridge foot " + ridgeFoot);
        assertTrue(hillsFoot > ridgeFoot && hillsFoot < horizon + 8.0f, () -> "Hills foot " + hillsFoot);
    }

    /**
     * The wet ground shows, between the scenery and the objects, a texture of the world seen from under the ground: its
     * mountains stand as high above the horizon as they stand under it in the frame, and the grid turns it over.
     */
    @Test
    void testReflection()
    {
        final Reflection reflection = game.getScene().getReflection();
        RecordedCommand water = null;
        for (final RecordedCommand command : renderer.getLastFrame())
        {
            if (command.getLayer() == Reflection.LAYER)
            {
                water = command;
            }
        }
        final List<RecordedCommand> drawing = renderer.getDrawing(reflection.getTexture());
        final RecordedCommand backdrop = drawing.get(0);

        assertEquals(1, count(Reflection.LAYER));
        assertEquals(reflection.getTexture(), water.getTexture());
        assertTrue(drawing.size() > Colonnade.PILLARS);
        assertEquals(renderer.getLastFrame().get(0).getTexture(), backdrop.getTexture());

        final float horizon = Game.HEIGHT / 2.0f;
        final int last = 2 * Reflection.ROWS;
        assertEquals(horizon, water.getMesh().getY(0));
        assertEquals(horizon, water.getMesh().getV(0));
        assertEquals(Game.HEIGHT, water.getMesh().getY(last));
        assertEquals(0.0f, water.getMesh().getV(last));
        assertTrue(water.getMesh().getColor(0) >>> 24 > water.getMesh().getColor(last) >>> 24);
        final float foot = foot(renderer.getLastFrame(), Scenery.HILLS_LAYER) - horizon;
        assertEquals(foot, horizon - foot(drawing, Scenery.HILLS_LAYER), 1.0f);
        assertTrue(foot > 0.0f, () -> "Foot of the hills " + foot);
    }

    /**
     * Returns the row the picture of a layer ends at.
     *
     * @param commands The commands drawn.
     * @param layer The layer.
     * @return The row, in pixels from the top.
     */
    private static float foot(List<RecordedCommand> commands, int layer)
    {
        for (final RecordedCommand command : commands)
        {
            if (command.getLayer() == layer)
            {
                return command.getY() - command.getPivotY() + command.getSourceHeight();
            }
        }
        throw new AssertionError("Nothing on layer " + layer);
    }

    /**
     * With no key the walk goes on by itself, and the camera of the projection is where the walker is, between the
     * start and the end of its last step.
     */
    @Test
    void testWalksByItself()
    {
        final Walk walk = game.getScene().getWalk();
        final double start = walk.getZ();
        frames(2 * SECOND);

        assertEquals(start + 2.0 * Walk.START_SPEED, walk.getZ(), 1.0e-6);
        final double cameraZ = game.getScene().getProjection().getCameraZ();
        assertTrue(cameraZ >= walk.getZ(0.0) - 1.0e-9 && cameraZ <= walk.getZ(1.0) + 1.0e-9, () -> "Camera at " + cameraZ);
        assertTrue(game.getFrameTimes().getCount() > 0L);
    }

    /**
     * The keys change the speed and move the walker across the walk.
     */
    @Test
    void testKeys()
    {
        final Walk walk = game.getScene().getWalk();
        game.getInput().press(Key.UP);
        frames(SECOND);
        game.getInput().release(Key.UP);

        assertTrue(walk.getSpeed() > Walk.START_SPEED + 1.0);

        game.getInput().press(Key.DOWN);
        frames(10 * SECOND);
        game.getInput().release(Key.DOWN);

        assertEquals(0.0, walk.getSpeed(), 1.0e-9);

        game.getInput().press(Key.RIGHT);
        frames(5 * SECOND);
        game.getInput().release(Key.RIGHT);

        assertTrue(walk.getX(1.0) > Walk.MAX_STEER - Walk.SWAY - 1.0e-9);
        assertTrue(game.getScene().getProjection().getCameraX() > 1.0);
    }

    /**
     * A finger put on the frame and moved up and to the right walks faster, to the right.
     */
    @Test
    void testFinger()
    {
        final Walk walk = game.getScene().getWalk();
        game.getInput().setPointer(0, 300.0, 200.0, true);
        game.getInput().press(PointerButton.LEFT);
        frames(1);
        game.getInput().setPointer(0, 400.0, 100.0, true);
        frames(5 * SECOND);

        assertEquals(Walk.MAX_SPEED, walk.getSpeed(), 1.0e-9);
        assertTrue(walk.getX(1.0) > Walk.MAX_STEER - Walk.SWAY - 1.0e-9);
    }

    /**
     * The first gamepad plays; a machine without gamepads plays too.
     */
    @Test
    void testGamepad()
    {
        final InputState other = new InputState(new BindingsBuilder().build());
        final FakeDevice pad = new FakeDevice(game.getInbox(), other, 1, false);
        game.attachGamepads(List.of());
        game.attachGamepads(List.<InputDevice>of(pad));
        pad.connect();
        pad.axis(GamepadAxis.LEFT_Y, -1.0);
        frames(5 * SECOND);

        assertEquals(Walk.MAX_SPEED, game.getScene().getWalk().getSpeed(), 1.0e-9);
    }

    /**
     * A long walk keeps drawing: the objects come back ahead of the walker.
     */
    @Test
    void testLongWalk()
    {
        game.getInput().press(Key.UP);
        frames(60 * SECOND);

        assertTrue(game.getScene().getWalk().getZ() > 8.0 * Colonnade.LENGTH);
        assertTrue(count(Colonnade.OBJECTS_LAYER) > Colonnade.PILLARS / 2);
    }

    /**
     * The escape key ends the demo: the loop is stopped, and no more frame is drawn.
     */
    @Test
    void testQuit()
    {
        game.getInput().press(Key.ESCAPE);
        frames(1);
        final int drawn = renderer.getFrameCount();

        assertThrows(IllegalStateException.class, () -> frames(1));
        assertEquals(drawn, renderer.getFrameCount());
    }

    /**
     * Closing the demo releases its images.
     */
    @Test
    void testClose()
    {
        final List<RecordedCommand> frame = renderer.getLastFrame();
        final int texture = frame.get(0).getTexture();

        assertTrue(renderer.isAlive(texture));

        game.close();
        game = null;

        assertFalse(renderer.isAlive(texture));
        for (final RecordedCommand command : frame)
        {
            assertFalse(renderer.isAlive(command.getTexture()));
        }
    }
}
