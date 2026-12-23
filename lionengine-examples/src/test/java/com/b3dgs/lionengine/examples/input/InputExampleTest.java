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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LoopDriver;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.FakeDevice;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StreamProvider;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Runs {@link InputExample} (REQ-DOC-001, REQ-IN-001, REQ-IN-003, REQ-IN-004, ADR-0040, ADR-0096, ADR-0098): the
 * bindings file, and the hero driven by a game loop on a controllable clock with a fake device, at 30, 60 and 120 steps
 * per second.
 */
final class InputExampleTest
{
    /** Nanoseconds per second. */
    private static final long NANOS = 1_000_000_000L;
    /** Tolerance on the walked distance, in meters: the loop step is a whole number of nanoseconds. */
    private static final double TOLERANCE = 1.0E-6;
    /** Frames per half second, below the lag cap of the loop. */
    private static final int FRAMES = 10;

    /**
     * Loads a bindings file.
     *
     * @param json The file.
     * @return The bindings.
     */
    private static Bindings load(String json)
    {
        return InputExample.load(json.getBytes(StandardCharsets.UTF_8), "bindings.json");
    }

    /**
     * The example file binds buttons to each digital action and the right trigger to "fire", and keys with signs and
     * the stick to "move".
     */
    @Test
    void testLoad()
    {
        final Bindings bindings = load(InputExample.BINDINGS);

        assertEquals(InputExample.ACTIONS, bindings.getActions());
        assertArrayEquals(new int[]
        {
            Key.SPACE, Key.UP, GamepadButton.A
        }, bindings.getCodes(InputExample.JUMP));
        assertArrayEquals(new int[]
        {
            Key.CONTROL_LEFT, PointerButton.LEFT, GamepadButton.X, GamepadAxis.RIGHT_TRIGGER
        }, bindings.getCodes(InputExample.FIRE));
        assertArrayEquals(new int[]
        {
            Key.LEFT, Key.A, GamepadButton.DPAD_LEFT, Key.RIGHT, Key.D, GamepadButton.DPAD_RIGHT, GamepadAxis.LEFT_X
        }, bindings.getCodes(InputExample.MOVE));
    }

    /**
     * Plays half a second in frames of 50 ms.
     *
     * @param loop The loop.
     * @param clock The clock of the loop.
     */
    private static void play(GameLoop loop, ControllableClock clock)
    {
        for (int i = 0; i < FRAMES; i++)
        {
            clock.advance(NANOS / 2 / FRAMES);
            loop.iterate();
        }
    }

    /**
     * A misspelled code name fails with its position.
     */
    @Test
    void testTypo()
    {
        final String json = InputExample.BINDINGS.replace("\"-KEY_A\"", "\"-KEY_Q_\"");
        final DefinitionException error = assertThrows(DefinitionException.class, () -> load(json));

        assertEquals("Unknown input code name: KEY_Q_ (bindings.json:8:27, $.actions.move[1], move)",
                     error.getMessage());
    }

    /**
     * The file is loaded by its key through the resources; a missing one is a resource error (ADR-0163).
     */
    @Test
    void testLoadFromResources()
    {
        final ResourceKey key = new ResourceKey("input/bindings.json");
        final StreamProvider provider = new StreamProvider();
        provider.register(key, () -> new ByteArrayInputStream(InputExample.BINDINGS.getBytes(StandardCharsets.UTF_8)));
        final Resources resources = new Resources(provider);
        final ResourceKey missing = new ResourceKey("input/missing.json");

        assertEquals(InputExample.ACTIONS, InputExample.load(resources, key).getActions());
        assertEquals(ResourceException.Reason.MISSING,
                     assertThrows(ResourceException.class, () -> InputExample.load(resources, missing)).getReason());
    }

    /**
     * The scripted run: the tap inside one step jumps once, right held for 30 steps of 1/60 s walks 2 m, the stick
     * pushed to 0.5 after the dead zone for 12 steps walks 0.4 m more, the click aims at the pointer.
     */
    @Test
    void testRun()
    {
        final Hero hero = InputExample.run(new Log());

        assertEquals(1, hero.getJumps());
        assertEquals(1, hero.getShots());
        assertEquals(2.4, hero.getX(), TOLERANCE);
        assertEquals(160.5, hero.getAimX());
        assertEquals(90.25, hero.getAimY());
    }

    /**
     * Through the loop, whatever the step rate: a held key jumps once, a tap inside one step jumps once, a held
     * direction walks the same distance, the stick held back walks back at its value, two codes of one action do not
     * double the shots, which aim at the pointer.
     *
     * @param rate The steps per second.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testLoop(int rate)
    {
        final ControllableClock clock = new ControllableClock();
        final InputState input = new InputState(load(InputExample.BINDINGS));
        final Hero hero = new Hero(input);
        final GameLoop loop = new GameLoop(new LoopConfig(rate, 0.25, 1.0, 0.000_25, 64, LoopDriver.UNCAPPED), clock, new Log(), hero,
                                           (alpha, delta) ->
                                           {
                                               // No rendering in this test.
                                           });
        final FakeDevice keyboard = new FakeDevice(loop.getInbox(), input);
        loop.iterate();

        keyboard.press(Key.SPACE);
        keyboard.press(Key.RIGHT);
        play(loop, clock);
        keyboard.release(Key.RIGHT);
        keyboard.tap(Key.UP);
        keyboard.move(0, 12.0, 34.0);
        keyboard.press(PointerButton.LEFT);
        keyboard.press(GamepadButton.X);
        keyboard.axis(GamepadAxis.LEFT_X, -0.575);
        play(loop, clock);

        assertEquals(1, hero.getJumps());
        assertEquals(1, hero.getShots());
        assertEquals(InputExample.SPEED / 4, hero.getX(), TOLERANCE);
        assertEquals(12.0, hero.getAimX());
        assertEquals(34.0, hero.getAimY());
    }
}
