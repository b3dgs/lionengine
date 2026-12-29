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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;

/**
 * Tests of what the player does to a text in a step: {@link TextEdits}, {@link InputState} and {@link DeviceEvents}
 * (REQ-IN-021, ADR-0593).
 */
final class TextEditsTest
{
    /** Action bound to an arrow. */
    private static final Action MOVE = new Action(0, "move", ActionKind.DIGITAL);
    /** Bindings of the tests. */
    private static final Bindings BINDINGS = new BindingsBuilder().bind(MOVE, Key.LEFT).build();
    /** Text on the clipboard. */
    private static final String CLIPBOARD = "one two";

    /** Inbox of the device. */
    private final InboxSpy inbox = new InboxSpy();
    /** Device. */
    private final DeviceEvents events = new DeviceEvents(inbox);
    /** State the device is attached to. */
    private final InputState state = new InputState(BINDINGS);
    /** Edits of the state. */
    private final TextEdits edits = state.getTextEdits();
    /** What the clipboard holds. */
    private String clipboard = CLIPBOARD;

    /**
     * Attaches the device.
     */
    @BeforeEach
    void prepare()
    {
        events.attach(state);
    }

    /**
     * Delivers what is posted, advances one step and gives its edits as a text.
     *
     * @return The kinds, a {@code +} after those that select, separated by spaces.
     */
    private String step()
    {
        inbox.deliverAll();
        state.advance();
        final StringBuilder builder = new StringBuilder();
        for (int i = 0; i < edits.getCount(); i++)
        {
            builder.append(i == 0 ? "" : " ").append(edits.getKind(i)).append(edits.isSelecting(i) ? "+" : "");
        }
        return builder.toString();
    }

    /**
     * Presses keys together, gives the edits of the step, then releases them.
     *
     * @param codes The input codes.
     * @return The edits of the step.
     */
    private String press(int... codes)
    {
        for (final int code : codes)
        {
            events.press(code);
        }
        final String result = step();
        for (final int code : codes)
        {
            events.release(code);
        }
        step();
        return result;
    }

    /**
     * Gives the device an azerty layout for its first letter, and the clipboard.
     */
    private void setSource()
    {
        events.setTextSource(new TextSource()
        {
            @Override
            public String getKeyCharacter(int code)
            {
                return switch (code)
                {
                    case Key.Q -> "a";
                    case Key.A -> "q";
                    case Key.C -> "c";
                    case Key.X -> "X";
                    case Key.V -> "v";
                    default -> null;
                };
            }

            @Override
            public String getClipboardText()
            {
                return clipboard;
            }
        });
    }

    /**
     * Characters, erasing and moves keep the order of the player, belong to one step and are given with their values.
     */
    @Test
    void testOrder()
    {
        events.type('a');
        events.press(Key.LEFT);
        events.type(0x1F600);
        events.erase(2);
        assertEquals(0, edits.getCount());

        assertEquals("TYPE LEFT TYPE ERASE", step());
        assertEquals('a', edits.getValue(0));
        assertEquals(0, edits.getValue(1));
        assertEquals(0x1F600, edits.getValue(2));
        assertEquals(2, edits.getValue(3));
        assertEquals("", edits.getText(0));
        assertSame(edits, state.getTextEdits());
        assertEquals("", step());
    }

    /**
     * Each key does what the systems do with it, with the modifiers of each of them.
     */
    @Test
    void testKeys()
    {
        assertEquals("LEFT", press(Key.LEFT));
        assertEquals("RIGHT+", press(Key.SHIFT_LEFT, Key.RIGHT));
        assertEquals("WORD_LEFT", press(Key.CONTROL_LEFT, Key.LEFT));
        assertEquals("WORD_RIGHT+", press(Key.CONTROL_RIGHT, Key.SHIFT_RIGHT, Key.RIGHT));
        assertEquals("WORD_LEFT", press(Key.ALT_RIGHT, Key.LEFT));
        assertEquals("START", press(Key.SUPER_LEFT, Key.LEFT));
        assertEquals("END+", press(Key.SUPER_RIGHT, Key.SHIFT_LEFT, Key.RIGHT));
        assertEquals("START", press(Key.HOME));
        assertEquals("END", press(Key.END));
        assertEquals("DELETE", press(Key.DELETE));
        assertEquals("ACCEPT", press(Key.ENTER));
        assertEquals("ACCEPT", press(Key.NUMPAD_ENTER));
        assertEquals("CANCEL", press(Key.ESCAPE));
        assertEquals("CANCEL", press(Key.BACK));
        assertEquals("", press(Key.UP, Key.SPACE, Key.F1));
    }

    /**
     * A held arrow edits again at each repeat of the system, by a press or a repeat, without a press for the actions.
     */
    @Test
    void testRepeat()
    {
        events.press(Key.LEFT);
        events.press(Key.HOME);
        assertEquals("LEFT START", step());
        assertTrue(state.wasPressed(MOVE));

        assertTrue(events.repeat(Key.LEFT));
        assertTrue(events.press(Key.LEFT));
        assertTrue(events.repeat(Key.HOME));
        assertTrue(events.repeat(Key.RIGHT));
        assertEquals("LEFT LEFT", step());
        assertFalse(state.wasPressed(MOVE));

        state.repeat(Key.HOME);
        assertEquals("", step());
        assertThrows(IllegalArgumentException.class, () -> events.repeat(InputState.NO_CODE));
        assertThrows(IllegalArgumentException.class, () -> state.repeat(GamepadAxis.LEFT_X));
    }

    /**
     * The keys of a text being composed belong to the input method.
     */
    @Test
    void testComposing()
    {
        events.compose("ka", 1);
        events.press(Key.LEFT);
        events.press(Key.ENTER);
        assertEquals("", step());

        events.compose("", 0);
        events.type(0x304B);
        events.repeat(Key.LEFT);
        assertEquals("TYPE LEFT", step());
    }

    /**
     * The commands follow the letters of the layout, with control or a system key, never with alt or alone.
     */
    @Test
    void testCommands()
    {
        assertEquals("SELECT_ALL", press(Key.CONTROL_LEFT, Key.A));
        assertEquals("", press(Key.CONTROL_LEFT, Key.V));

        setSource();
        assertEquals("SELECT_ALL", press(Key.CONTROL_LEFT, Key.Q));
        assertEquals("", press(Key.CONTROL_LEFT, Key.A));
        assertEquals("COPY", press(Key.SUPER_LEFT, Key.C));
        assertEquals("CUT", press(Key.CONTROL_RIGHT, Key.X));
        assertEquals("", press(Key.C));
        assertEquals("", press(Key.CONTROL_LEFT, Key.ALT_RIGHT, Key.C));
        assertEquals("", press(Key.CONTROL_LEFT, Key.Z));
        assertThrows(IllegalArgumentException.class, () -> events.setTextSource(null));
    }

    /**
     * A paste gives the whole text once, and its characters as typed ones, as far as they fit.
     */
    @Test
    void testPaste()
    {
        setSource();
        clipboard = "a\n" + "b".repeat(TypedText.CAPACITY);
        events.press(Key.CONTROL_LEFT);
        events.press(Key.V);
        assertEquals("PASTE", step());
        assertEquals(clipboard, edits.getText(0));
        assertEquals(TypedText.CAPACITY, state.getTypedText().getCount());
        assertEquals('a', state.getTypedText().get(0));
        assertEquals('b', state.getTypedText().get(1));
        assertEquals(0, state.getTypedText().getDroppedCount());

        clipboard = null;
        events.release(Key.V);
        events.press(Key.V);
        assertEquals("", step());
        assertThrows(IllegalArgumentException.class, () -> events.paste(null));
        assertThrows(IllegalArgumentException.class, () -> state.paste(null));
    }

    /**
     * A disconnected device pastes nothing, and entries past the capacity are dropped.
     */
    @Test
    void testLimits()
    {
        for (int i = 0; i <= TextEdits.CAPACITY; i++)
        {
            state.type('a');
        }
        state.advance();
        assertEquals(TextEdits.CAPACITY, edits.getCount());

        events.disconnect();
        assertTrue(events.paste(CLIPBOARD));
        assertTrue(events.repeat(Key.LEFT));
        assertEquals("", step());
        assertThrows(IllegalArgumentException.class, () -> edits.getKind(0));
        assertThrows(IllegalArgumentException.class, () -> edits.getValue(-1));
    }

    /**
     * An edit applied to the state by hand is a command without a value.
     */
    @Test
    void testStateEdit()
    {
        state.edit(TextEdit.COPY);
        assertEquals("COPY", step());
        assertThrows(IllegalArgumentException.class, () -> state.edit(TextEdit.TYPE));
        assertThrows(IllegalArgumentException.class, () -> state.edit(TextEdit.PASTE));
        assertThrows(IllegalArgumentException.class, () -> state.edit(TextEdit.ERASE));
        assertThrows(IllegalArgumentException.class, () -> state.edit(null));
    }
}
