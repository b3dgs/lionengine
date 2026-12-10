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
package com.b3dgs.lionengine.input;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.InboxSpy;

/**
 * Contract suite of the mouse wheel of an {@link InputDevice} (REQ-IN-009, ADR-0351).
 *
 * <p>
 * Published in the {@code input-api} test JAR: every device that reads a mouse wheel binds it by extending this class,
 * creating a device on an inbox and emitting its platform wheel events, on the calling thread, as its platform thread
 * would. The suite checks that a whole notch gives a press and a release of {@link PointerButton#WHEEL_UP} or
 * {@link PointerButton#WHEEL_DOWN} in one step, that the first-button-pressed query sees it, that the notches before
 * one step give one press edge, that fractions of a notch add up in one direction and are dropped by a turn in the
 * other, and that a detached device posts nothing. The wheel codes are bound to two plain actions: the engine gives
 * them no meaning of their own.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class WheelDeviceContract
{
    /** Action bound to a notch turned up. */
    private static final Action UP = new Action(0, "up", ActionKind.DIGITAL);
    /** Action bound to a notch turned down. */
    private static final Action DOWN = new Action(1, "down", ActionKind.DIGITAL);
    /** State of an action not touched by a step. */
    private static final String NOTHING = "- - -";
    /** State of an action whose code was pressed and released before a step. */
    private static final String NOTCH = "- P R";

    /**
     * Creates a device, detached, posting to an inbox.
     *
     * @param inbox The inbox.
     * @return The device.
     */
    protected abstract InputDevice createDevice(Inbox inbox);

    /**
     * Emits the platform event of a turn of the wheel, as the platform thread of the device would.
     *
     * @param device The device.
     * @param notches The notches turned, positive toward the player (down), negative away from the player (up), a
     *            fraction for a part of a notch.
     */
    protected abstract void wheel(InputDevice device, double notches);

    /**
     * Creates a state with the wheel codes bound to two actions.
     *
     * @return The state.
     */
    private static InputState state()
    {
        return new InputState(new BindingsBuilder().bind(UP, PointerButton.WHEEL_UP)
                                                   .bind(DOWN, PointerButton.WHEEL_DOWN)
                                                   .build());
    }

    /**
     * Delivers the inbox and runs one step of a state.
     *
     * @param inbox The inbox.
     * @param state The state.
     */
    private static void step(InboxSpy inbox, InputState state)
    {
        inbox.deliverAll();
        state.advance();
    }

    /**
     * Returns the state of an action as text: down, pressed, released.
     *
     * @param state The state.
     * @param action The action.
     * @return The text, for example {@code "- P R"}.
     */
    private static String edges(InputState state, Action action)
    {
        return (state.isDown(action) ? "D" : "-")
               + (state.wasPressed(action) ? " P" : " -")
               + (state.wasReleased(action) ? " R" : " -");
    }

    /**
     * Creates a device attached to a state.
     *
     * @param inbox The inbox.
     * @param state The state.
     * @return The device.
     */
    private InputDevice attached(InboxSpy inbox, InputState state)
    {
        final InputDevice device = createDevice(inbox);
        device.attach(state);
        return device;
    }

    /**
     * A notch turned down is a press and a release of {@link PointerButton#WHEEL_DOWN} in one step, which the
     * first-button-pressed query returns; the next step sees nothing.
     */
    @Test
    void testNotchDown()
    {
        final InboxSpy inbox = new InboxSpy();
        final InputState state = state();
        final InputDevice device = attached(inbox, state);

        wheel(device, 1.0);
        step(inbox, state);
        assertEquals(NOTCH, edges(state, DOWN));
        assertEquals(NOTHING, edges(state, UP));
        assertEquals(PointerButton.WHEEL_DOWN, state.getPressedCode());

        step(inbox, state);
        assertEquals(NOTHING, edges(state, DOWN));
        assertEquals(InputState.NO_CODE, state.getPressedCode());
    }

    /**
     * A notch turned up is a press and a release of {@link PointerButton#WHEEL_UP} in one step.
     */
    @Test
    void testNotchUp()
    {
        final InboxSpy inbox = new InboxSpy();
        final InputState state = state();
        final InputDevice device = attached(inbox, state);

        wheel(device, -1.0);
        step(inbox, state);
        assertEquals(NOTCH, edges(state, UP));
        assertEquals(NOTHING, edges(state, DOWN));
        assertEquals(PointerButton.WHEEL_UP, state.getPressedCode());
    }

    /**
     * The notches turned before one step give one press edge, and the notches of the next step another one.
     */
    @Test
    void testNotchesOfOneStep()
    {
        final InboxSpy inbox = new InboxSpy();
        final InputState state = state();
        final InputDevice device = attached(inbox, state);

        wheel(device, 1.0);
        wheel(device, 3.0);
        step(inbox, state);
        assertEquals(NOTCH, edges(state, DOWN));

        wheel(device, 1.0);
        step(inbox, state);
        assertEquals(NOTCH, edges(state, DOWN));
    }

    /**
     * Fractions of a notch add up in one direction until a whole notch; a turn in the other direction drops them.
     */
    @Test
    void testFractions()
    {
        final InboxSpy inbox = new InboxSpy();
        final InputState state = state();
        final InputDevice device = attached(inbox, state);

        wheel(device, 0.5);
        step(inbox, state);
        assertEquals(NOTHING, edges(state, DOWN));

        wheel(device, 0.5);
        step(inbox, state);
        assertEquals(NOTCH, edges(state, DOWN));

        wheel(device, 0.75);
        wheel(device, -0.5);
        step(inbox, state);
        assertEquals(NOTHING, edges(state, DOWN));
        assertEquals(NOTHING, edges(state, UP));

        wheel(device, -0.5);
        step(inbox, state);
        assertEquals(NOTCH, edges(state, UP));
        assertEquals(NOTHING, edges(state, DOWN));
    }

    /**
     * Ten tenths of a notch make one notch, whatever the rounding of their sum.
     */
    @Test
    void testTenths()
    {
        final InboxSpy inbox = new InboxSpy();
        final InputState state = state();
        final InputDevice device = attached(inbox, state);

        for (int i = 0; i < 9; i++)
        {
            wheel(device, -0.1);
        }
        step(inbox, state);
        assertEquals(NOTHING, edges(state, UP));

        wheel(device, -0.1);
        step(inbox, state);
        assertEquals(NOTCH, edges(state, UP));
    }

    /**
     * A detached device gives no notch to a state.
     */
    @Test
    void testDetached()
    {
        final InboxSpy inbox = new InboxSpy();
        final InputState state = state();
        final InputDevice device = createDevice(inbox);

        wheel(device, 1.0);
        step(inbox, state);
        assertEquals(NOTHING, edges(state, DOWN));
        assertEquals(InputState.NO_CODE, state.getPressedCode());
    }
}
