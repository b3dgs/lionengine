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

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LoopDriver;
import com.b3dgs.lionengine.input.FakeDevice;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.Player;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Test {@link PlayersExample}: two players, focus loss, hot-plug and replay, then the same wiring in a game loop at
 * several rates (REQ-IN-005, REQ-MP-001, ADR-0099).
 */
final class PlayersExampleTest
{
    /** Nanoseconds per second. */
    private static final long NANOS = 1_000_000_000L;
    /** Tolerance of the positions, in meters. */
    private static final double TOLERANCE = 1.0E-9;
    /** Frames per half second. */
    private static final int FRAMES = 10;

    /**
     * The script gives the expected runners, and the replay ends exactly where player 1 ended.
     */
    @Test
    void testRun()
    {
        final PlayersExample.Result result = PlayersExample.run(new Log());

        assertEquals(1, result.first().getJumps());
        assertEquals(3.0, result.first().getX(), TOLERANCE);
        assertEquals(1, result.second().getJumps());
        assertEquals(-25.0 * PlayersExample.SPEED / 60.0, result.second().getX(), TOLERANCE);
        assertEquals(2, result.plugs());
        assertEquals(40, result.gamepadSteps());
        assertEquals(result.first().getJumps(), result.replay().getJumps());
        assertEquals(Double.doubleToLongBits(result.first().getX()), Double.doubleToLongBits(result.replay().getX()));
    }

    /**
     * Plays half a second in the loop.
     *
     * @param loop The loop.
     * @param clock The clock.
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
     * Two players in a game loop at several rates: each reads only its devices, the keyboard focus loss releases only
     * the keyboard, and the gamepad plug edges are seen once.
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
        final Player first = new Player(PlayersExample.KEYBOARD);
        final Player second = new Player(PlayersExample.GAMEPAD);
        final Runner one = new Runner(first.getState());
        final Runner two = new Runner(second.getState());
        final int[] plugs = new int[1];
        final GameLoop loop = new GameLoop(new LoopConfig(rate, 0.25, 1.0, 0.000_25, 64, LoopDriver.UNCAPPED), clock, new Log(), step ->
        {
            first.getState().advance();
            second.getState().advance();
            plugs[0] += second.getState().wasConnected(PlayersExample.GAMEPAD_INDEX) ? 1 : 0;
            one.update(step);
            two.update(step);
        }, (alpha, delta) ->
        {
            // No rendering in this test.
        });
        final FakeDevice keyboard = new FakeDevice(loop.getInbox(), first.getState());
        final FakeDevice gamepad = new FakeDevice(loop.getInbox(),
                                                  second.getState(),
                                                  PlayersExample.GAMEPAD_INDEX,
                                                  false);
        first.assign(keyboard);
        second.assign(gamepad);
        assertEquals(List.of(keyboard), first.getDevices());
        loop.iterate();

        keyboard.press(Key.D);
        keyboard.tap(Key.W);
        gamepad.press(GamepadButton.A);
        gamepad.connect();
        gamepad.tap(GamepadButton.A);
        gamepad.axis(GamepadAxis.LEFT_X, 1.0);
        play(loop, clock);
        keyboard.focusLost();
        play(loop, clock);
        gamepad.disconnect();
        play(loop, clock);

        assertEquals(1, one.getJumps());
        assertEquals(1, two.getJumps());
        assertEquals(PlayersExample.SPEED / 2.0, one.getX(), PlayersExample.SPEED / rate);
        assertEquals(PlayersExample.SPEED, two.getX(), PlayersExample.SPEED / rate);
        assertEquals(1, plugs[0]);
        assertFalse(gamepad.isConnected());
        assertTrue(second.isAssigned(gamepad));
    }

    /**
     * The right trigger of player 2 jumps past its threshold, as the button.
     */
    @Test
    void testTrigger()
    {
        final InputState state = new InputState(PlayersExample.GAMEPAD);
        state.setAxis(GamepadAxis.RIGHT_TRIGGER, PlayersExample.TRIGGER / 2.0);
        state.advance();
        assertFalse(state.isDown(PlayersExample.JUMP));

        state.setAxis(GamepadAxis.RIGHT_TRIGGER, 1.0);
        state.advance();
        assertTrue(state.wasPressed(PlayersExample.JUMP));
    }
}
