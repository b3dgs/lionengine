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
 * Tests of the text composed by an input method and of the erasing: {@link Composition}, {@link TypedText}, {@link
 * InputState} and {@link DeviceEvents} (REQ-IN-018, ADR-0550).
 */
final class CompositionTest
{
    /** Bindings of the tests. */
    private static final Bindings BINDINGS = new BindingsBuilder().bind(new Action(0, "jump", ActionKind.DIGITAL),
                                                                        Key.SPACE)
                                                                  .build();
    /** A character outside the Basic Multilingual Plane (grinning face). */
    private static final int EMOJI = 0x1F600;

    /** Inbox of the device. */
    private final InboxSpy inbox = new InboxSpy();
    /** Device. */
    private final DeviceEvents events = new DeviceEvents(inbox);
    /** State the device is attached to. */
    private final InputState state = new InputState(BINDINGS);

    /**
     * Attaches the device.
     */
    @BeforeEach
    void prepare()
    {
        events.attach(state);
    }

    /**
     * Delivers what is posted and advances one step.
     */
    private void step()
    {
        inbox.deliverAll();
        state.advance();
    }

    /**
     * The step sees the last text composed, until it changes, and the text typed at the same time as it is emptied.
     */
    @Test
    void testCompose()
    {
        final Composition composition = state.getComposition();
        assertFalse(composition.isActive());
        assertEquals("", composition.getText());

        events.compose("k", 1);
        events.compose("ka", 1);
        assertFalse(composition.isActive());
        step();
        assertTrue(composition.isActive());
        assertEquals("ka", composition.getText());
        assertEquals(1, composition.getCaret());
        step();
        assertEquals("ka", composition.getText());

        events.type(0x304B);
        events.compose("", 0);
        step();
        assertFalse(composition.isActive());
        assertEquals(1, state.getTypedText().getCount());
        assertSame(composition, state.getComposition());
    }

    /**
     * The caret stays in the text.
     */
    @Test
    void testCaret()
    {
        state.compose("ab", 5);
        state.advance();
        assertEquals(2, state.getComposition().getCaret());
        state.compose("ab", -1);
        state.advance();
        assertEquals(0, state.getComposition().getCaret());
    }

    /**
     * A focus loss, a disconnection, a detachment and a drop leave no composition behind.
     */
    @Test
    void testEnded()
    {
        events.compose("a", 1);
        events.releaseAll();
        step();
        assertFalse(state.getComposition().isActive());

        events.compose("a", 1);
        events.disconnect();
        events.compose("b", 1);
        step();
        assertFalse(state.getComposition().isActive());

        events.connect();
        events.compose("a", 1);
        step();
        assertTrue(state.getComposition().isActive());
        events.detach();
        state.advance();
        assertFalse(state.getComposition().isActive());
    }

    /**
     * A device empties only the text it composes itself.
     */
    @Test
    void testOtherDevice()
    {
        final DeviceEvents other = new DeviceEvents(inbox, 1, true);
        other.attach(state);
        events.compose("a", 1);
        other.releaseAll();
        step();
        assertTrue(state.getComposition().isActive());
    }

    /**
     * A change the inbox rejects is counted, and the next event empties the composition the state still had.
     */
    @Test
    void testDropped()
    {
        final InboxSpy small = new InboxSpy(1);
        final DeviceEvents device = new DeviceEvents(small);
        device.attach(state);
        assertTrue(device.compose("a", 1));
        assertFalse(device.compose("", 0));
        assertEquals(1L, device.getDroppedCount());
        small.deliverAll();
        device.press(Key.A);
        small.deliverAll();
        state.advance();
        assertFalse(state.getComposition().isActive());
    }

    /**
     * Characters typed then erased before the same step show nowhere; the others are erased from the text of the game,
     * a character of the supplementary planes counting for one.
     */
    @Test
    void testErase()
    {
        final StringBuilder text = new StringBuilder("ab").appendCodePoint(EMOJI);
        events.type('x');
        events.erase(1);
        events.type('c');
        step();
        assertEquals(0, state.getTypedText().getErasedCount());
        assertSame(text, state.getTypedText().applyTo(text));
        assertEquals("ab" + new String(Character.toChars(EMOJI)) + 'c', text.toString());

        events.type('d');
        events.erase(4);
        events.type('e');
        step();
        assertEquals(3, state.getTypedText().getErasedCount());
        assertEquals("ae", state.getTypedText().applyTo(text).toString());

        step();
        assertEquals(0, state.getTypedText().getErasedCount());
        events.erase(9);
        step();
        assertEquals("", state.getTypedText().applyTo(text).toString());
    }

    /**
     * Invalid arguments are refused.
     */
    @Test
    void testArguments()
    {
        assertThrows(IllegalArgumentException.class, () -> state.erase(0));
        assertThrows(IllegalArgumentException.class, () -> state.compose(null, 0));
        assertThrows(IllegalArgumentException.class, () -> events.erase(-1));
        assertThrows(IllegalArgumentException.class, () -> events.compose(null, 0));
        final TypedText text = state.getTypedText();
        assertThrows(IllegalArgumentException.class, () -> text.applyTo(null));
    }
}
