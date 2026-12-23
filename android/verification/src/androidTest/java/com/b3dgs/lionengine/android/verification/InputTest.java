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
package com.b3dgs.lionengine.android.verification;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.InboxEvent;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionFrame;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputCodes;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.Player;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.input.PointerConversion;

/**
 * Runs the pure logic of {@code input-api} on Android API 26 (ADR-0044, ADR-0096, ADR-0097, ADR-0098, ADR-0099): the
 * code names both ways and their refusal, the bindings built in code and read from a definition file with its errors,
 * the per-step edges (press, hold, release, a tap inside one step, edges waiting without a step, several codes per
 * action, key repeat ignored), the rebinding, the device events (detached at creation, key repeat not posted, the ring
 * of reused events and its drops, detach releasing the held codes), the analog values (key signs, the largest
 * magnitude, the radial dead zone with its rescale, a trigger, signs and dead zones read from a file) and the pointer
 * positions (converted at delivery, flagged outside, exit and detach), and focus loss, hot-plug, two players and the
 * replay of recorded frames. Expected values are the ones of the JVM tests of {@code lionengine-input-api}
 * (InputCodesTest, BindingsBuilderTest, BindingsTest, InputStateTest, InputStateAnalogTest, InputStatePointerTest,
 * DeviceEventsTest, DeviceEventsAnalogTest, DeviceEventsFocusTest, InputStateRecordingTest, PlayerTest,
 * InputDeviceContract).
 */
@RunWith(AndroidJUnit4.class)
public final class InputTest
{
    /** Digital action bound to space and W. */
    private static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Digital action bound to space and the left pointer button. */
    private static final Action FIRE = new Action(1, "fire", ActionKind.DIGITAL);
    /** Analog action. */
    private static final Action MOVE = new Action(2, "move", ActionKind.ANALOG);
    /** Tolerance of the analog values. */
    private static final double EPSILON = 1E-12;
    /** Conversion of a device whose positions are in logical-frame pixels already. */
    private static final PointerConversion LOGICAL = new PointerConversion()
    {
        @Override
        public boolean contains(double deviceX, double deviceY)
        {
            return true;
        }

        @Override
        public double toLogicalX(double deviceX)
        {
            return deviceX;
        }

        @Override
        public double toLogicalY(double deviceY)
        {
            return deviceY;
        }
    };
    /** Bindings file. */
    private static final String FILE = "{\n"
                                       + "  \"format\": \"lionengine.bindings\",\n"
                                       + "  \"version\": 1,\n"
                                       + "  \"actions\": {\n"
                                       + "    \"jump\": [\"KEY_SPACE\", \"KEY_W\"],\n"
                                       + "    \"fire\": [\"POINTER_LEFT\", \"KEY_SPACE\"],\n"
                                       + "    \"move\": []\n"
                                       + "  }\n"
                                       + "}";

    /**
     * Creates the test.
     */
    public InputTest()
    {
        super();
    }

    /**
     * Reads a bindings file.
     *
     * @param json The file content.
     * @return The bindings.
     */
    private static Bindings read(String json)
    {
        return Bindings.read(new JsonReader().read(json.getBytes(StandardCharsets.UTF_8), "bindings.json"),
                             Arrays.asList(JUMP, FIRE, MOVE));
    }

    /**
     * Returns the state of an action in the current step: {@code D}own, {@code P}ressed, {@code R}eleased.
     *
     * @param state The input state.
     * @param action The action.
     * @return The state, {@code "-"} when nothing is set.
     */
    private static String state(InputState state, Action action)
    {
        final StringBuilder text = new StringBuilder();
        if (state.isDown(action))
        {
            text.append('D');
        }
        if (state.wasPressed(action))
        {
            text.append('P');
        }
        if (state.wasReleased(action))
        {
            text.append('R');
        }
        return text.length() == 0 ? "-" : text.toString();
    }

    /**
     * Advances one step and returns the state of an action.
     *
     * @param state The input state.
     * @param action The action.
     * @return The state in the new step.
     */
    private static String step(InputState state, Action action)
    {
        state.advance();
        return state(state, action);
    }

    /**
     * Code names both ways, and their refusal.
     */
    @Test
    public void testCodes()
    {
        assertEquals("KEY_SPACE", InputCodes.getName(Key.SPACE));
        assertEquals("POINTER_LEFT", InputCodes.getName(PointerButton.LEFT));
        assertEquals("GAMEPAD_LEFT_SHOULDER", InputCodes.getName(GamepadButton.LEFT_SHOULDER));
        assertEquals(0x0100, InputCodes.getCode("KEY_A"));
        assertEquals(0x0300, GamepadButton.A);
        assertTrue(InputCodes.isCode(Key.ALT_RIGHT));
        assertEquals("KEY_BACK", InputCodes.getName(Key.BACK));
        assertEquals("KEY_MINUS", InputCodes.getName(Key.MINUS));
        assertEquals("KEY_NUMPAD_SUBTRACT", InputCodes.getName(Key.NUMPAD_SUBTRACT));
        assertEquals("POINTER_WHEEL_DOWN", InputCodes.getName(PointerButton.WHEEL_DOWN));
        assertFalse(InputCodes.isCode(0x0173));
        assertFalse(InputCodes.isName("key_space"));
        assertThrows(IllegalArgumentException.class, () -> InputCodes.getCode("SPACE"));
        assertThrows(IllegalArgumentException.class, () -> InputCodes.getName(0));
    }

    /**
     * Bindings built in code and read from a file, with its errors.
     */
    @Test
    public void testBindings()
    {
        final Bindings built = new BindingsBuilder().bind(JUMP, Key.SPACE).bind(JUMP, Key.W).declare(MOVE).build();
        final Bindings bindings = read(FILE);

        assertArrayEquals(built.getCodes(JUMP), bindings.getCodes(JUMP));
        assertArrayEquals(new int[]
        {
            PointerButton.LEFT, Key.SPACE
        }, bindings.getCodes(FIRE));
        assertEquals(List.of(JUMP, FIRE, MOVE), bindings.getActions());
        final String unknown = FILE.replace("\"KEY_W\"", "\"KEY_Q_\"");
        final DefinitionException error = assertThrows(DefinitionException.class, () -> read(unknown));
        assertEquals("Unknown input code name: KEY_Q_ (bindings.json:5:27, $.actions.jump[1], jump)",
                     error.getMessage());
        final String negative = FILE.replace("\"KEY_W\"", "\"-KEY_W\"");
        final DefinitionException sign = assertThrows(DefinitionException.class, () -> read(negative));
        assertEquals("A button of a digital action takes the sign 1 only: jump"
                     + " (bindings.json:5:27, $.actions.jump[1], jump)",
                     sign.getMessage());
        final String axis = FILE.replace("\"KEY_W\"", "\"-GAMEPAD_AXIS_LEFT_TRIGGER\"");
        assertThrows(DefinitionException.class, () -> read(axis));
        final String twice = FILE.replace("\"KEY_W\"", "\"KEY_SPACE\"");
        assertThrows(DefinitionException.class, () -> read(twice));
        final String version = FILE.replace("\"version\": 1", "\"version\": 2");
        assertThrows(DefinitionException.class, () -> read(version));
    }

    /**
     * Per-step edges: press, hold, release, tap, waiting edges, several codes, repeat.
     */
    @Test
    public void testEdges()
    {
        final InputState state = new InputState(read(FILE));

        state.press(Key.W);
        assertEquals("DP", step(state, JUMP));
        state.press(Key.W);
        assertEquals("D", step(state, JUMP));
        state.press(Key.SPACE);
        assertEquals("D", step(state, JUMP));
        assertEquals("DP", state(state, FIRE));
        state.release(Key.W);
        assertEquals("D", step(state, JUMP));
        state.release(Key.SPACE);
        assertEquals("R", step(state, JUMP));
        assertEquals("R", state(state, FIRE));
        assertEquals("-", step(state, JUMP));
        state.release(Key.SPACE);
        state.press(Key.W);
        state.release(Key.W);
        assertEquals("-", state(state, JUMP));
        assertEquals("PR", step(state, JUMP));
        assertEquals("-", step(state, JUMP));
        assertThrows(IllegalArgumentException.class, () -> state.isDown(MOVE));
        assertThrows(IllegalArgumentException.class, () -> state.press(0));
    }

    /**
     * Rebinding keeps the held codes and emits the edges at the next step.
     */
    @Test
    public void testRebinding()
    {
        final InputState state = new InputState(read(FILE));
        state.press(Key.W);
        state.advance();
        state.setBindings(new BindingsBuilder().bind(JUMP, Key.SPACE).bind(FIRE, Key.W).build());

        assertEquals("DP", state(state, JUMP));
        assertEquals("R", step(state, JUMP));
        assertEquals("DP", state(state, FIRE));
    }

    /**
     * Device events: detached at creation, key repeat not posted, the ring of reused events and its drops, detach
     * releasing the held codes.
     */
    @Test
    public void testDeviceEvents()
    {
        final ListInbox inbox = new ListInbox();
        final DeviceEvents events = new DeviceEvents(inbox, 2, LOGICAL, 0, true);
        final InputState state = new InputState(new BindingsBuilder().bind(JUMP, Key.SPACE).build());

        assertFalse(events.isAttached());
        assertTrue(events.press(Key.SPACE));
        inbox.deliverAll();
        assertEquals("-", step(state, JUMP));

        events.attach(state);
        assertTrue(events.release(Key.SPACE));
        assertTrue(events.press(Key.SPACE));
        assertTrue(events.press(Key.SPACE));
        assertFalse(events.release(Key.SPACE));
        assertEquals(1L, events.getDroppedCount());
        inbox.deliverAll();
        assertEquals("DP", step(state, JUMP));

        events.detach();
        assertFalse(events.isAttached());
        assertEquals("R", step(state, JUMP));
        assertThrows(IllegalArgumentException.class, () -> events.attach(null));
    }

    /**
     * Analog values: key signs, the first binding on a tie, the radial dead zone of a stick with its rescale, the
     * largest magnitude, a trigger, and signs and dead zones read from a file.
     */
    @Test
    public void testAnalog()
    {
        final String file = FILE.replace("\"move\": []",
                                         "\"move\": [\"-KEY_LEFT\", \"KEY_RIGHT\", "
                                                           + "{\"code\": \"GAMEPAD_AXIS_LEFT_X\", \"deadZone\": 0.2}, "
                                                           + "\"GAMEPAD_AXIS_RIGHT_TRIGGER\"]");
        final InputState state = new InputState(read(file));

        state.advance();
        assertEquals(0.0, state.getValue(MOVE), 0.0);
        state.press(Key.LEFT);
        state.press(Key.RIGHT);
        state.advance();
        assertEquals(-1.0, state.getValue(MOVE), 0.0);
        state.release(Key.LEFT);
        state.release(Key.RIGHT);
        state.setAxis(GamepadAxis.LEFT_X, 0.12);
        state.setAxis(GamepadAxis.LEFT_Y, 0.16);
        state.advance();
        assertEquals(0.0, state.getValue(MOVE), 0.0);
        state.setAxis(GamepadAxis.LEFT_X, 0.3);
        state.setAxis(GamepadAxis.LEFT_Y, 0.4);
        state.advance();
        assertEquals(0.225, state.getValue(MOVE), EPSILON);
        state.setAxis(GamepadAxis.LEFT_X, -0.6);
        state.setAxis(GamepadAxis.LEFT_Y, 0.0);
        state.setAxis(GamepadAxis.RIGHT_TRIGGER, 0.15);
        state.advance();
        assertEquals(-0.5, state.getValue(MOVE), EPSILON);
        state.setAxis(GamepadAxis.RIGHT_TRIGGER, 1.0);
        state.advance();
        assertEquals(1.0, state.getValue(MOVE), EPSILON);
        state.setAxis(GamepadAxis.LEFT_X, 1.0);
        state.setAxis(GamepadAxis.LEFT_Y, 1.0);
        state.setAxis(GamepadAxis.RIGHT_TRIGGER, 0.0);
        state.advance();
        assertEquals(0.7071067811865475, state.getValue(MOVE), EPSILON);
        assertThrows(IllegalArgumentException.class, () -> state.getValue(JUMP));
        assertThrows(IllegalArgumentException.class, () -> state.press(GamepadAxis.LEFT_X));
    }

    /**
     * Pointer positions: converted at their delivery with the conversion current then, flagged outside beyond the
     * frame, kept outside at exit and at detach; axes set back to 0 at detach.
     */
    @Test
    public void testPointer()
    {
        final ListInbox inbox = new ListInbox();
        final double[] scale =
        {
            1.0
        };
        final DeviceEvents events = new DeviceEvents(inbox, new PointerConversion()
        {
            @Override
            public boolean contains(double deviceX, double deviceY)
            {
                return deviceX >= 10.0 && deviceY >= 10.0 && deviceX < 110.0 && deviceY < 110.0;
            }

            @Override
            public double toLogicalX(double deviceX)
            {
                return (deviceX - 10.0) / scale[0];
            }

            @Override
            public double toLogicalY(double deviceY)
            {
                return (deviceY - 10.0) / scale[0];
            }
        });
        final InputState state = new InputState(new BindingsBuilder().bindAxis(MOVE, GamepadAxis.RIGHT_TRIGGER, 1, 0.0)
                                                                     .build());
        events.attach(state);

        assertFalse(state.isPointerInside(0));
        assertTrue(events.move(0, 30.0, 50.0));
        assertTrue(events.axis(GamepadAxis.RIGHT_TRIGGER, 0.25));
        scale[0] = 2.0;
        inbox.deliverAll();
        state.advance();
        assertEquals(10.0, state.getPointerX(0), 0.0);
        assertEquals(20.0, state.getPointerY(0), 0.0);
        assertTrue(state.isPointerInside(0));
        assertEquals(0.25, state.getValue(MOVE), 0.0);

        events.move(0, 5.0, 50.0);
        inbox.deliverAll();
        state.advance();
        assertEquals(-2.5, state.getPointerX(0), 0.0);
        assertFalse(state.isPointerInside(0));

        events.move(0, 30.0, 50.0);
        events.exit(0);
        inbox.deliverAll();
        state.advance();
        assertEquals(10.0, state.getPointerX(0), 0.0);
        assertFalse(state.isPointerInside(0));

        events.move(0, 30.0, 50.0);
        inbox.deliverAll();
        state.advance();
        assertTrue(state.isPointerInside(0));
        events.detach();
        state.advance();
        assertFalse(state.isPointerInside(0));
        assertEquals(0.0, state.getValue(MOVE), 0.0);
        assertThrows(IllegalArgumentException.class, () -> events.move(InputState.POINTERS, 0.0, 0.0));
    }

    /**
     * Focus loss, hot-plug, two players and the replay of recorded frames (ADR-0099): {@code releaseAll}, a gamepad
     * slot keeping its index, connection edges, players with their own devices and bindings, record and replay.
     */
    @Test
    public void testFocusPlayersAndRecording()
    {
        final ListInbox inbox = new ListInbox();
        final Player first = new Player(new BindingsBuilder().bind(JUMP, Key.W).declare(FIRE).declare(MOVE).build());
        final Player second = new Player(new BindingsBuilder().bind(JUMP, GamepadButton.A)
                                                              .declare(FIRE)
                                                              .bindAxis(MOVE, GamepadAxis.LEFT_X, 1, 0.0)
                                                              .build());
        final DeviceEvents keyboard = new DeviceEvents(inbox);
        final DeviceEvents gamepad = new DeviceEvents(inbox, 3, false);
        first.assign(keyboard);
        second.assign(gamepad);
        final InputState one = first.getState();
        final InputState two = second.getState();
        final ActionFrame[] frames = new ActionFrame[4];

        assertEquals(0, keyboard.getIndex());
        assertTrue(keyboard.isConnected());
        assertEquals(3, gamepad.getIndex());
        assertFalse(gamepad.isConnected());
        assertTrue(gamepad.press(GamepadButton.A));
        keyboard.press(Key.W);
        gamepad.connect();
        gamepad.axis(GamepadAxis.LEFT_X, 0.5);
        inbox.deliverAll();
        frames[0] = advance(one, two);
        assertEquals("DP", state(one, JUMP));
        assertEquals("-", state(two, JUMP));
        assertTrue(two.wasConnected(3));
        assertTrue(gamepad.isConnected());
        assertEquals(0.5, two.getValue(MOVE), 0.0);

        keyboard.releaseAll();
        gamepad.press(GamepadButton.A);
        inbox.deliverAll();
        frames[1] = advance(one, two);
        assertEquals("R", state(one, JUMP));
        assertEquals("DP", state(two, JUMP));
        assertTrue(keyboard.isAttachedTo(one));

        keyboard.press(Key.W);
        gamepad.disconnect();
        inbox.deliverAll();
        frames[2] = advance(one, two);
        assertEquals("DP", state(one, JUMP));
        assertEquals("R", state(two, JUMP));
        assertTrue(two.wasDisconnected(3));
        assertEquals(0.0, two.getValue(MOVE), 0.0);
        assertEquals(3, gamepad.getIndex());

        second.assign(keyboard);
        frames[3] = advance(one, two);
        assertEquals("R", state(one, JUMP));
        assertFalse(first.isAssigned(keyboard));
        assertEquals(Arrays.asList(gamepad, keyboard), second.getDevices());

        final InputState replay = new InputState(one.getBindings());
        final ActionFrame check = new ActionFrame(one.getBindings().getActions());
        final String[] expected =
        {
            "DP", "R", "DP", "R"
        };
        for (int i = 0; i < frames.length; i++)
        {
            replay.advance(frames[i]);
            assertEquals(expected[i], state(replay, JUMP));
            replay.capture(check);
            assertEquals(frames[i], check);
        }
    }

    /**
     * Advances two states and records the first one.
     *
     * @param one The first state.
     * @param two The second state.
     * @return The frame of the first state.
     */
    private static ActionFrame advance(InputState one, InputState two)
    {
        one.advance();
        two.advance();
        final ActionFrame frame = new ActionFrame(one.getBindings().getActions());
        one.capture(frame);
        return frame;
    }

    /**
     * Unbounded inbox delivering on the calling thread.
     */
    private static final class ListInbox implements Inbox
    {
        /** Events waiting for the delivery. */
        private final List<InboxEvent> pending = new ArrayList<>();

        /**
         * Creates the inbox.
         */
        ListInbox()
        {
            super();
        }

        @Override
        public boolean post(InboxEvent event)
        {
            return pending.add(event);
        }

        @Override
        public void deliverAll()
        {
            final List<InboxEvent> events = new ArrayList<>(pending);
            pending.clear();
            for (int i = 0; i < events.size(); i++)
            {
                events.get(i).deliver();
            }
        }

        @Override
        public long getDroppedCount()
        {
            return 0L;
        }
    }

    /**
     * The first button pressed in a step is reported once, bound or not; a held key reports nothing more (key capture,
     * REQ-IN-006).
     */
    @Test
    public void testPressedCode()
    {
        final InputState state = new InputState(read(FILE));
        assertEquals(InputState.NO_CODE, state.getPressedCode());

        state.press(Key.Q);
        state.press(Key.SPACE);
        state.advance();
        assertEquals(Key.Q, state.getPressedCode());

        state.advance();
        assertEquals(InputState.NO_CODE, state.getPressedCode());
    }
}
