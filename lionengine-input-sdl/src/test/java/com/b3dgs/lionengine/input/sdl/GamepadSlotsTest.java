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
package com.b3dgs.lionengine.input.sdl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.lwjgl.sdl.SDLGamepad;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Test {@link GamepadSlots}: slot allocation, waiting gamepads, hot-plug edges, mapping, focus loss, close and
 * allocation, without natives (REQ-IN-002, REQ-IN-004, REQ-IN-005, ADR-0099, ADR-0121).
 */
final class GamepadSlotsTest
{
    /** Jump, on the south button. */
    private static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Fire, on the east button. */
    private static final Action FIRE = new Action(1, "fire", ActionKind.DIGITAL);
    /** Vertical move, on the left stick, without dead zone. */
    private static final Action MOVE = new Action(2, "move", ActionKind.ANALOG);
    /** Bindings of the tests. */
    private static final Bindings BINDINGS = new BindingsBuilder().bind(JUMP, GamepadButton.A)
                                                                   .bind(FIRE, GamepadButton.B)
                                                                   .bindAxis(MOVE, GamepadAxis.LEFT_Y, 1, 0.0)
                                                                   .build();
    /** SDL south button. */
    private static final int SOUTH = SDLGamepad.SDL_GAMEPAD_BUTTON_SOUTH;
    /** SDL east button. */
    private static final int EAST = SDLGamepad.SDL_GAMEPAD_BUTTON_EAST;
    /** SDL left stick vertical axis. */
    private static final int LEFT_Y = SDLGamepad.SDL_GAMEPAD_AXIS_LEFTY;
    /** Events of the allocation test. */
    private static final int EVENTS = 10_000;
    /** Bytes tolerated for the allocation measurement itself: far below one allocation per event. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Tolerance of an analog value. */
    private static final double EPSILON = 1E-9;

    /**
     * Delivers the inbox and runs one step.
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
     * Creates an event.
     *
     * @param kind The kind.
     * @param id The SDL instance id.
     * @param control The SDL button or axis.
     * @param value The value.
     * @return The event.
     */
    private static SdlEvent event(int kind, int id, int control, int value)
    {
        final SdlEvent event = new SdlEvent();
        event.set(kind, id, control, value);
        return event;
    }

    /** SDL calls. */
    private final FakeSdl sdl = new FakeSdl();
    /** Inbox of the slots. */
    private final InboxSpy inbox = new InboxSpy();

    /**
     * Slots start disconnected with consecutive indices; gamepads take the lowest free slot, are opened, and keep their
     * slot while connected; a gamepad already known is ignored.
     */
    @Test
    void testLowestFreeSlot()
    {
        final GamepadSlots slots = new GamepadSlots(sdl, inbox, 3, 1);
        assertEquals(3, slots.getCount());
        for (int i = 0; i < 3; i++)
        {
            assertEquals(i + 1, slots.get(i).getIndex());
            assertFalse(slots.get(i).isConnected());
        }

        slots.handle(event(SdlEvent.ADDED, 5, 0, 0));
        slots.handle(event(SdlEvent.ADDED, 7, 0, 0));
        slots.handle(event(SdlEvent.ADDED, 7, 0, 0));
        slots.added(0);
        inbox.deliverAll();
        assertEquals(5, slots.getId(0));
        assertEquals(7, slots.getId(1));
        assertTrue(slots.get(0).isConnected());
        assertTrue(slots.get(1).isConnected());
        assertFalse(slots.get(2).isConnected());

        slots.handle(event(SdlEvent.REMOVED, 5, 0, 0));
        slots.handle(event(SdlEvent.ADDED, 9, 0, 0));
        slots.handle(event(SdlEvent.REMOVED, 42, 0, 0));
        inbox.deliverAll();
        assertEquals(9, slots.getId(0));
        assertEquals(7, slots.getId(1));
        assertTrue(slots.get(0).isConnected());
        assertEquals(List.of("open 5", "open 7", "close 1005", "open 9"), sdl.getCalls());
    }

    /**
     * Beyond the slots, gamepads wait in the order they came and take the next slot freed; a waiting gamepad removed
     * is forgotten; a gamepad that cannot be opened leaves its slot to the next one.
     */
    @Test
    void testWaiting()
    {
        final GamepadSlots slots = new GamepadSlots(sdl, inbox, 2, 1);
        for (int id = 1; id <= 5; id++)
        {
            slots.added(id);
        }
        slots.added(4);
        assertEquals(3, slots.getWaitingCount());

        slots.removed(4);
        assertEquals(2, slots.getWaitingCount());
        sdl.refuse(3);
        slots.removed(1);
        assertEquals(5, slots.getId(0));
        assertEquals(2, slots.getId(1));
        assertEquals(0, slots.getWaitingCount());

        slots.removed(2);
        inbox.deliverAll();
        assertEquals(0, slots.getId(1));
        assertFalse(slots.get(1).isConnected());
        assertEquals(List.of("open 1", "open 2", "close 1001", "open 3", "open 5", "close 1002"), sdl.getCalls());
    }

    /**
     * The waiting list holds {@link InputState#DEVICES} gamepads; more are ignored.
     */
    @Test
    void testWaitingFull()
    {
        final GamepadSlots slots = new GamepadSlots(sdl, inbox, 1, 1);
        for (int id = 1; id <= InputState.DEVICES + 2; id++)
        {
            slots.added(id);
        }
        assertEquals(InputState.DEVICES, slots.getWaitingCount());
        slots.removed(1);
        assertEquals(2, slots.getId(0));
    }

    /**
     * The attached state sees the connection, the buttons and axes of its gamepad, then the release of what it held and
     * the disconnection when the gamepad is unplugged, each at the next step; events of another gamepad, unmapped
     * buttons and other events are dropped.
     */
    @Test
    void testHotPlugAndMapping()
    {
        final GamepadSlots slots = new GamepadSlots(sdl, inbox, 2, 1);
        final InputState state = new InputState(BINDINGS);
        slots.get(1).attach(state);
        slots.added(3);
        slots.added(8);
        step(inbox, state);
        assertTrue(state.wasConnected(2));
        assertFalse(state.wasConnected(1));

        slots.handle(event(SdlEvent.BUTTON, 8, SOUTH, 1));
        slots.handle(event(SdlEvent.BUTTON, 3, EAST, 1));
        slots.handle(event(SdlEvent.BUTTON, 8, SDLGamepad.SDL_GAMEPAD_BUTTON_GUIDE, 1));
        slots.handle(event(SdlEvent.AXIS, 8, LEFT_Y, Short.MIN_VALUE));
        slots.handle(event(SdlEvent.AXIS, 8, SDLGamepad.SDL_GAMEPAD_AXIS_COUNT, 1));
        slots.handle(event(SdlEvent.BUTTON, 99, EAST, 1));
        slots.handle(event(SdlEvent.OTHER, 8, EAST, 1));
        final int pending = inbox.getPendingCount();
        step(inbox, state);
        assertEquals(3, pending);
        assertTrue(state.wasPressed(JUMP));
        assertFalse(state.isDown(FIRE));
        assertEquals(-1.0, state.getValue(MOVE), EPSILON);

        slots.handle(event(SdlEvent.BUTTON, 8, SOUTH, 0));
        slots.handle(event(SdlEvent.BUTTON, 8, SOUTH, 1));
        slots.handle(event(SdlEvent.REMOVED, 8, 0, 0));
        slots.handle(event(SdlEvent.BUTTON, 8, EAST, 1));
        step(inbox, state);
        assertTrue(state.wasDisconnected(2));
        assertFalse(state.isDown(JUMP));
        assertTrue(state.wasReleased(JUMP));
        assertFalse(state.isDown(FIRE));
        assertEquals(0.0, state.getValue(MOVE), EPSILON);
        assertFalse(slots.get(1).isConnected());
        assertEquals(2, slots.get(1).getIndex());
    }

    /**
     * Focus loss releases what the connected slots hold at the next step and drops buttons and axes until the focus
     * comes back; a button held through it counts from its next press; hot-plug goes on without the focus.
     */
    @Test
    void testFocusLost()
    {
        final GamepadSlots slots = new GamepadSlots(sdl, inbox, 2, 1);
        final InputState state = new InputState(BINDINGS);
        slots.get(0).attach(state);
        slots.added(4);
        slots.button(4, SOUTH, true);
        slots.axis(4, LEFT_Y, Short.MAX_VALUE);
        step(inbox, state);
        assertTrue(state.isDown(JUMP));
        assertEquals(1.0, state.getValue(MOVE), EPSILON);

        slots.focusLost();
        slots.button(4, EAST, true);
        slots.axis(4, LEFT_Y, Short.MIN_VALUE);
        slots.added(6);
        step(inbox, state);
        assertTrue(state.wasReleased(JUMP));
        assertFalse(state.isDown(FIRE));
        assertEquals(0.0, state.getValue(MOVE), EPSILON);
        assertTrue(slots.get(1).isConnected());

        slots.setFocused(true);
        slots.button(4, SOUTH, false);
        step(inbox, state);
        assertFalse(state.wasReleased(JUMP));
        slots.button(4, SOUTH, true);
        slots.button(4, EAST, false);
        slots.button(4, EAST, true);
        step(inbox, state);
        assertTrue(state.wasPressed(JUMP));
        assertTrue(state.wasPressed(FIRE));
    }

    /**
     * Closing disconnects every slot with a gamepad, closes the gamepads and forgets the waiting ones.
     */
    @Test
    void testCloseAll()
    {
        final GamepadSlots slots = new GamepadSlots(sdl, inbox, 1, 1);
        final InputState state = new InputState(BINDINGS);
        slots.get(0).attach(state);
        slots.added(2);
        slots.added(3);
        slots.button(2, SOUTH, true);
        step(inbox, state);

        slots.closeAll();
        step(inbox, state);
        assertTrue(state.wasDisconnected(1));
        assertTrue(state.wasReleased(JUMP));
        assertEquals(0, slots.getWaitingCount());
        assertEquals(0, slots.getId(0));
        assertEquals(List.of("open 2", "close 1002"), sdl.getCalls());
        assertEquals(0L, slots.getDroppedCount());
    }

    /**
     * Events beyond the capacity of a slot are dropped and counted.
     */
    @Test
    void testDropped()
    {
        final InboxSpy small = new InboxSpy(2);
        final GamepadSlots slots = new GamepadSlots(sdl, small, 1, 1);
        slots.added(1);
        slots.button(1, SOUTH, true);
        slots.button(1, SOUTH, false);
        slots.button(1, EAST, true);

        assertEquals(2L, slots.getDroppedCount());
    }

    /**
     * What was dropped is posted again by the gamepad thread as soon as there is room, without a new event of the
     * gamepad: the disconnection of a gamepad unplugged, then a release of a gamepad still plugged in.
     */
    @Test
    void testRecover()
    {
        final InboxSpy small = new InboxSpy(1);
        final GamepadSlots slots = new GamepadSlots(sdl, small, 1, 1);
        final InputState state = new InputState(BINDINGS);
        slots.get(0).attach(state);
        slots.added(1);
        step(small, state);
        slots.button(1, SOUTH, true);
        slots.button(1, SOUTH, false);
        slots.recover();
        step(small, state);
        assertTrue(state.isDown(JUMP));
        slots.recover();
        step(small, state);
        assertFalse(state.isDown(JUMP));

        slots.button(1, SOUTH, true);
        slots.removed(1);
        step(small, state);
        assertTrue(state.isDown(JUMP));
        assertFalse(state.wasDisconnected(1));

        slots.recover();
        step(small, state);
        assertFalse(state.isDown(JUMP));
        assertTrue(state.wasDisconnected(1));
        assertEquals(2L, slots.getDroppedCount());
        slots.recover();
        assertEquals(0, small.getPendingCount());
    }

    /**
     * Mapping, posting and delivering gamepad events through the inbox of a game loop allocates nothing, measured in
     * steady state by {@link AllocationMeasure}.
     */
    @Test
    void testNoAllocation()
    {
        final Inbox loopInbox = new GameLoop(LoopConfig.DEFAULT, new ControllableClock(), new Log(), step ->
        {
            // No step in this test.
        }, (alpha, delta) ->
        {
            // No rendering in this test.
        }).getInbox();
        final GamepadSlots slots = new GamepadSlots(sdl, loopInbox, 1, 1);
        final InputState state = new InputState(BINDINGS);
        slots.get(0).attach(state);
        slots.added(1);
        final SdlEvent press = event(SdlEvent.BUTTON, 1, SOUTH, 1);
        final SdlEvent release = event(SdlEvent.BUTTON, 1, SOUTH, 0);
        final SdlEvent axis = new SdlEvent();
        final int[] pressed = new int[1];
        final Runnable round = () ->
        {
            pressed[0] = 0;
            for (int i = 0; i < EVENTS; i++)
            {
                slots.handle(press);
                slots.handle(release);
                axis.set(SdlEvent.AXIS, 1, LEFT_Y, i % 2 == 0 ? Short.MAX_VALUE : Short.MIN_VALUE);
                slots.handle(axis);
                slots.focusLost();
                slots.setFocused(true);
                loopInbox.deliverAll();
                state.advance();
                pressed[0] += state.wasPressed(JUMP) ? 1 : 0;
            }
        };

        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(EVENTS, pressed[0]);
    }
}
