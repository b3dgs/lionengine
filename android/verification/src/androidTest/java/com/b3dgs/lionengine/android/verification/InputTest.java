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
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputCodes;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;

/**
 * Runs the pure logic of {@code input-api} on Android API 21 (ADR-0044, ADR-0096, ADR-0097): the code names both ways
 * and their refusal, the bindings built in code and read from a definition file with its errors, the per-step edges
 * (press, hold, release, a tap inside one step, edges waiting without a step, several codes per action, key repeat
 * ignored), the rebinding, and the device events (detached at creation, key repeat not posted, the ring of reused
 * events and its drops, detach releasing the held codes). Expected values are the ones of the JVM tests of
 * {@code lionengine-input-api} (InputCodesTest, BindingsBuilderTest, BindingsTest, InputStateTest, DeviceEventsTest,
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
        assertFalse(InputCodes.isCode(0x0145));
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
        final String analog = FILE.replace("\"move\": []", "\"move\": [\"KEY_A\"]");
        assertThrows(DefinitionException.class, () -> read(analog));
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
        final DeviceEvents events = new DeviceEvents(inbox, 2);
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
}
