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
package com.b3dgs.lionengine.examples.input;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.input.FakeDevice;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.SceneManager;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test {@link TouchTargets} headless, with a fake device posting logical-frame positions as an adapter would after
 * its conversion: a touch on the target scores, a touch beside it does not, the cursor follows the keys and the
 * stick, a key hits at the cursor, each pointer is drawn, and the textures are released with the scene (REQ-IN-002,
 * REQ-IN-004, REQ-DOC-001, ADR-0122).
 */
final class TouchTargetsTest
{
    /** Steps per second of the default loop configuration. */
    private static final int RATE = 60;
    /** Nanoseconds per step. */
    private static final long STEP_NANOS = 1_000_000_000L / RATE;
    /** Tolerance on positions, in pixels: the step is rounded to whole nanoseconds, so steps move slightly more. */
    private static final double EPSILON = 1.0E-4;
    /** Commands of a frame without pointer and score: the target and the cursor. */
    private static final int BASE_COMMANDS = 2;

    /** Clock of the loop. */
    private final ControllableClock clock = new ControllableClock();
    /** Renderer recording the frames. */
    private final RecordingBackend backend = new RecordingBackend();
    /** Input state of the scene. */
    private final InputState state = new InputState(TouchTargets.bindings());
    /** Commands of the frame. */
    private final CommandBuffer commands = new CommandBuffer(TouchTargets.WIDTH, TouchTargets.HEIGHT, 4);
    /** Scene under test. */
    private final TouchTargets targets = new TouchTargets(state, backend.getTextureStore(), commands);
    /** Scenes. */
    private final SceneManager scenes = new SceneManager();
    /** Loop of the game. */
    private final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, clock, new Log(), scenes, (alpha, delta) ->
    {
        commands.clear();
        scenes.render(alpha, delta);
        backend.present(commands);
    });
    /** Device of the test. */
    private final FakeDevice device = new FakeDevice(loop.getInbox(), state);

    /**
     * Creates the test: the scene active after a first iteration.
     */
    TouchTargetsTest()
    {
        scenes.switchTo(targets);
        loop.iterate();
    }

    /**
     * Runs one iteration of one step.
     */
    private void step()
    {
        clock.advance(STEP_NANOS);
        loop.iterate();
    }

    /**
     * Returns the commands of the last frame using a texture of a side.
     *
     * @param side The side of the texture, in pixels.
     * @return The number of commands.
     */
    private long count(int side)
    {
        final List<RecordedCommand> frame = backend.getLastFrame();
        return frame.stream().filter(command -> command.getSourceWidth() == side).count();
    }

    /**
     * A touch on the target scores, moves the target and the cursor; a touch beside the new target does not score.
     */
    @Test
    void testTouch()
    {
        assertEquals(32.0, targets.getTargetX());
        assertEquals(40.0, targets.getTargetY());
        assertEquals(TouchTargets.WIDTH / 2.0, targets.getCursorX());

        device.move(0, 40.0, 50.0);
        device.press(PointerButton.LEFT);
        step();
        assertEquals(1, targets.getScore());
        assertEquals(40.0, targets.getCursorX());
        assertEquals(50.0, targets.getCursorY());
        assertEquals(256.0, targets.getTargetX());
        assertEquals(48.0, targets.getTargetY());

        device.release(PointerButton.LEFT);
        device.move(0, 250.0, 60.0);
        device.press(PointerButton.LEFT);
        step();
        assertEquals(1, targets.getScore());
        assertEquals(250.0, targets.getCursorX());
    }

    /**
     * Without a pointer inside the frame, the keys move the cursor and a key hits at the cursor.
     */
    @Test
    void testKeys()
    {
        device.move(0, 40.0, 50.0);
        device.tap(PointerButton.LEFT);
        step();
        device.exit(0);
        device.press(Key.RIGHT);
        for (int i = 0; i < RATE * 2; i++)
        {
            step();
        }
        device.release(Key.RIGHT);
        step();
        assertEquals(40.0 + 2.0 * TouchTargets.SPEED, targets.getCursorX(), EPSILON);
        assertEquals(50.0, targets.getCursorY(), EPSILON);

        device.tap(Key.SPACE);
        step();
        assertEquals(2, targets.getScore());
        assertEquals(144.0, targets.getTargetX());
    }

    /**
     * The left stick moves the cursor at its deflection beyond the dead zone; the cursor stays inside the frame.
     */
    @Test
    void testStick()
    {
        device.axis(GamepadAxis.LEFT_Y, -1.0);
        for (int i = 0; i < RATE * 2; i++)
        {
            step();
        }
        assertEquals(0.0, targets.getCursorY(), EPSILON);
        assertEquals(TouchTargets.WIDTH / 2.0, targets.getCursorX(), EPSILON);
    }

    /**
     * Each pointer inside the frame is drawn as a marker centered on it, and each point as a dot.
     */
    @Test
    void testMarkersAndDots()
    {
        step();
        assertEquals(BASE_COMMANDS, backend.getLastFrame().size());

        device.move(0, 40.0, 50.0);
        device.tap(PointerButton.LEFT);
        device.move(3, 100.0, 120.0);
        step();
        assertEquals(2L, count(TouchTargets.MARKER));
        assertEquals(1L, count(4));
        final RecordedCommand marker = backend.getLastFrame()
                                              .stream()
                                              .filter(command -> command.getSourceWidth() == TouchTargets.MARKER)
                                              .reduce((first, second) -> second)
                                              .orElseThrow();
        assertEquals(97.0F, marker.getX());
        assertEquals(117.0F, marker.getY());

        device.exit(3);
        device.exit(0);
        step();
        assertEquals(0L, count(TouchTargets.MARKER));
    }

    /**
     * Clearing the scenes releases the textures of the scene.
     */
    @Test
    void testRelease()
    {
        step();
        final int texture = backend.getLastFrame().get(0).getTexture();
        assertTrue(backend.isAlive(texture));

        scenes.clear();
        assertFalse(backend.isAlive(texture));
    }
}
