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
package com.b3dgs.lionengine.showcase.ridge.app.input;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.showcase.ridge.Cart;
import com.b3dgs.lionengine.showcase.ridge.Crop;
import com.b3dgs.lionengine.showcase.ridge.Fixtures;
import com.b3dgs.lionengine.showcase.ridge.Landscape;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Phase;
import com.b3dgs.lionengine.showcase.ridge.Tuning;

/**
 * Tests what each binding asks the cart that plays, on a match between two persons.
 */
final class ControlsTest
{
    /** Seed of the match. */
    private static final long SEED = 3L;

    /** The rules. */
    private final Fixtures fixtures = new Fixtures();
    /** The input. */
    private final Controls controls = new Controls();
    /** The match, aiming. */
    private Match match;
    /** The cart that plays. */
    private Cart cart;

    /**
     * Starts a match and waits for its first aim.
     */
    @BeforeEach
    void create()
    {
        match = fixtures.start(SEED, Landscape.FIELDS);
        fixtures.play(match, Phase.AIM);
        cart = match.getCart(match.getPlayer());
        // From the middle of its range, the barrel turns both ways
        fixtures.getCommand().setAngle(Tuning.ANGLE_MOST / 2.0);
        fixtures.step(match);
    }

    /**
     * Releases the data.
     */
    @AfterEach
    void close()
    {
        fixtures.close();
    }

    /**
     * Plays steps with what the input asks.
     *
     * @param steps The number of steps.
     */
    private void play(int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            controls.advance();
            controls.read(fixtures.getCommand(), match.getPouch(match.getCrew()), match.getCrop());
            fixtures.step(match);
        }
    }

    /**
     * Holds a code for some steps, then releases it.
     *
     * @param code The code.
     * @param steps The number of steps.
     */
    private void hold(int code, int steps)
    {
        controls.getInput().getState().press(code);
        play(steps);
        controls.getInput().getState().release(code);
        play(1);
    }

    /**
     * Each key and button that drives to the right spends fuel facing right, and those to the left facing left.
     */
    @Test
    void testDrive()
    {
        for (final int code : new int[] {Key.RIGHT, Key.D, GamepadButton.DPAD_RIGHT})
        {
            final double fuel = cart.getFuel();
            hold(code, 4);
            assertTrue(cart.getFuel() < fuel, "Code " + code);
        }
        final double x = cart.getX(1.0);
        for (final int code : new int[] {Key.LEFT, Key.A, GamepadButton.DPAD_LEFT})
        {
            final double fuel = cart.getFuel();
            hold(code, 8);
            assertTrue(cart.getFuel() < fuel, "Code " + code);
        }
        assertTrue(cart.getX(1.0) < x);
    }

    /**
     * Each key and button that turns the barrel up turns it counter-clockwise, and those down clockwise.
     */
    @Test
    void testTurn()
    {
        for (final int code : new int[] {Key.UP, Key.W, GamepadButton.DPAD_UP})
        {
            final double angle = cart.getAngle();
            hold(code, 4);
            assertTrue(cart.getAngle() > angle, "Code " + code);
        }
        for (final int code : new int[] {Key.DOWN, Key.S, GamepadButton.DPAD_DOWN})
        {
            final double angle = cart.getAngle();
            hold(code, 4);
            assertTrue(cart.getAngle() < angle, "Code " + code);
        }
    }

    /**
     * The stick drives and turns beyond a part of its way; up turns the barrel up.
     */
    @Test
    void testStick()
    {
        final InputState state = controls.getInput().getState();
        final double angle = cart.getAngle();
        final double fuel = cart.getFuel();
        state.setAxis(GamepadAxis.LEFT_Y, -0.3);
        play(3);
        assertEquals(angle, cart.getAngle());
        state.setAxis(GamepadAxis.LEFT_Y, -1.0);
        play(3);
        assertTrue(cart.getAngle() > angle);
        state.setAxis(GamepadAxis.LEFT_Y, 0.0);
        state.setAxis(GamepadAxis.LEFT_X, 1.0);
        play(3);
        assertTrue(cart.getFuel() < fuel);
        assertEquals(Device.GAMEPAD, controls.getDevice());
    }

    /**
     * Each button that charges holds the power while it is down and shoots when it is released.
     *
     * @param code The code.
     */
    @ParameterizedTest
    @ValueSource(ints = {Key.SPACE, PointerButton.LEFT, GamepadButton.A})
    void testCharge(int code)
    {
        controls.getInput().getState().press(code);
        play(20);
        assertTrue(match.isCharging());
        assertTrue(match.getPower() > 0.0);
        controls.getInput().getState().release(code);
        play(1);
        assertEquals(Phase.FLIGHT, match.getPhase());
    }

    /**
     * Each button that changes the crop goes to the next one or to the one before, around.
     */
    @Test
    void testCrop()
    {
        for (final int code : new int[] {Key.E, PointerButton.WHEEL_DOWN, GamepadButton.RIGHT_SHOULDER})
        {
            final Crop crop = match.getCrop();
            hold(code, 2);
            assertEquals(Crop.get(crop.ordinal() + 1), match.getCrop(), "Code " + code);
        }
        for (final int code : new int[] {Key.Q, PointerButton.WHEEL_UP, GamepadButton.LEFT_SHOULDER, Key.Q})
        {
            final Crop crop = match.getCrop();
            hold(code, 2);
            assertEquals(Crop.get(Math.floorMod(crop.ordinal() - 1, Crop.COUNT)), match.getCrop(), "Code " + code);
        }
        assertEquals(Crop.BEAN, match.getCrop());
    }

    /**
     * The whole map is asked for while a button is held; the pause, the confirmation and the way back are read once.
     */
    @Test
    void testOthers()
    {
        final InputState state = controls.getInput().getState();
        for (final int code : new int[] {Key.TAB, PointerButton.RIGHT, GamepadButton.Y})
        {
            state.press(code);
            controls.advance();
            controls.advance();
            assertTrue(controls.isOverview(), "Code " + code);
            state.release(code);
            controls.advance();
            assertFalse(controls.isOverview());
        }
        state.press(Key.P);
        state.press(Key.ENTER);
        state.press(Key.ESCAPE);
        controls.advance();
        assertTrue(controls.wasPause() && controls.wasConfirm() && controls.wasBack());
        controls.advance();
        assertFalse(controls.wasPause() || controls.wasConfirm() || controls.wasBack());
        state.release(Key.P);
        controls.advance();
        state.press(GamepadButton.START);
        controls.advance();
        assertTrue(controls.wasPause());
        assertEquals(Device.GAMEPAD, controls.getDevice());
        state.press(Key.TAB);
        controls.advance();
        assertEquals(Device.KEYBOARD, controls.getDevice());
    }

    /**
     * The pointer points once it moved only.
     */
    @Test
    void testPointer()
    {
        controls.advance();
        controls.advance();
        assertFalse(controls.isPointing());
        controls.getInput().getState().setPointer(0, 120.0, 80.0, true);
        controls.advance();
        assertTrue(controls.isPointing());
        assertEquals(120.0, controls.getPointerX());
        assertEquals(80.0, controls.getPointerY());
        controls.advance();
        assertFalse(controls.isPointing());
    }

    /**
     * The actions are those of the bindings, each with its own rank, and the menu has all of its own.
     */
    @Test
    void testActions()
    {
        final List<Integer> ranks = Controls.getActions().stream().map(Action::id).sorted().toList();
        assertEquals(14, ranks.size());
        assertEquals(13, ranks.getLast());
        assertNotNull(Controls.getMenuActions().confirm());
    }
}
