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

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Test the typed characters: {@link TypedText}, {@link InputState#type(int)} and {@link DeviceEvents#type(int)}
 * (REQ-IN-008, ADR-0205).
 */
final class TypedTextTest
{
    /** Steps of the allocation test. */
    private static final int STEPS = 5_000;
    /** Bytes tolerated for the allocation measurement itself: far below one allocation per event. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** A character outside the Basic Multilingual Plane (grinning face). */
    private static final int EMOJI = 0x1F600;
    /** Action bound to space. */
    private static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Bindings of the tests. */
    private static final Bindings BINDINGS = new BindingsBuilder().bind(JUMP, Key.SPACE).build();

    /**
     * Control characters, surrogate halves and out of range values are not typable; letters, symbols, accents and
     * characters of the supplementary planes are.
     */
    @Test
    void testTypable()
    {
        assertTrue(TypedText.isTypable('a'));
        assertTrue(TypedText.isTypable(' '));
        assertTrue(TypedText.isTypable(0xE9));
        assertTrue(TypedText.isTypable(EMOJI));
        assertTrue(TypedText.isTypable(Character.MAX_CODE_POINT));
        assertFalse(TypedText.isTypable(0));
        assertFalse(TypedText.isTypable('\b'));
        assertFalse(TypedText.isTypable('\n'));
        assertFalse(TypedText.isTypable('\t'));
        assertFalse(TypedText.isTypable(0x7F));
        assertFalse(TypedText.isTypable(0x9F));
        assertFalse(TypedText.isTypable(0xD800));
        assertFalse(TypedText.isTypable(0xDFFF));
        assertFalse(TypedText.isTypable(-1));
        assertFalse(TypedText.isTypable(Character.MAX_CODE_POINT + 1));
    }

    /**
     * Nothing is typed before any character, and a character is seen by the next step only, once.
     */
    @Test
    void testPerStep()
    {
        final InputState state = new InputState(BINDINGS);
        final TypedText text = state.getTypedText();

        assertEquals(0, text.getCount());
        state.advance();
        assertEquals(0, text.getCount());

        state.type('h');
        assertEquals(0, text.getCount());
        state.type('i');
        state.advance();
        assertEquals(2, text.getCount());
        assertEquals('h', text.get(0));
        assertEquals('i', text.get(1));
        assertSame(text, state.getTypedText());

        state.advance();
        assertEquals(0, text.getCount());
    }

    /**
     * The characters wait while no step runs, and a replay frame takes them like the pointers.
     */
    @Test
    void testWaitAndReplay()
    {
        final InputState state = new InputState(BINDINGS);
        final ActionFrame frame = new ActionFrame(BINDINGS.getActions());

        state.type('a');
        state.advance(frame);
        assertEquals(1, state.getTypedText().getCount());
        assertEquals('a', state.getTypedText().get(0));
        state.advance(frame);
        assertEquals(0, state.getTypedText().getCount());
    }

    /**
     * Typed characters are appended in order, a character of the supplementary planes being one code point.
     */
    @Test
    void testAppendTo()
    {
        final InputState state = new InputState(BINDINGS);
        state.type('A');
        state.type(EMOJI);
        state.type(0xE9);
        state.advance();

        final StringBuilder builder = new StringBuilder("> ");

        assertSame(builder, state.getTypedText().appendTo(builder));
        assertEquals("> A" + new String(Character.toChars(EMOJI)) + "é", builder.toString());
        assertEquals(EMOJI, state.getTypedText().get(1));
        assertEquals(3, state.getTypedText().getCount());
    }

    /**
     * Characters past the capacity are dropped and counted, the first ones kept.
     */
    @Test
    void testCapacity()
    {
        final InputState state = new InputState(BINDINGS);
        final TypedText text = state.getTypedText();

        for (int i = 0; i < TypedText.CAPACITY + 3; i++)
        {
            state.type('a' + i % 26);
        }
        state.advance();

        assertEquals(TypedText.CAPACITY, text.getCount());
        assertEquals(3L, text.getDroppedCount());
        assertEquals('a', text.get(0));
        assertEquals('a' + (TypedText.CAPACITY - 1) % 26, text.get(TypedText.CAPACITY - 1));
    }

    /**
     * Invalid arguments are refused.
     */
    @Test
    void testArguments()
    {
        final InputState state = new InputState(BINDINGS);
        final InboxSpy inbox = new InboxSpy();
        final DeviceEvents events = new DeviceEvents(inbox, 1);
        final TypedText text = state.getTypedText();
        final StringBuilder none = null;

        assertThrows(IllegalArgumentException.class, () -> state.type('\n'));
        assertThrows(IllegalArgumentException.class, () -> state.type(0xD800));
        assertThrows(IllegalArgumentException.class, () -> events.type('\b'));
        assertThrows(IllegalArgumentException.class, () -> events.type(-1));
        assertThrows(IllegalArgumentException.class, () -> text.get(0));
        assertThrows(IllegalArgumentException.class, () -> text.get(-1));
        assertThrows(IllegalArgumentException.class, () -> text.appendTo(none));
        assertTrue(inbox.getPosted().isEmpty());
    }

    /**
     * A device posts typed characters, repeats included, and its keys stay independent of them.
     */
    @Test
    void testDevice()
    {
        final InboxSpy inbox = new InboxSpy();
        final DeviceEvents events = new DeviceEvents(inbox, 8);
        final InputState state = new InputState(BINDINGS);
        events.attach(state);

        assertTrue(events.press(Key.SPACE));
        assertTrue(events.type(' '));
        assertTrue(events.type(' '));
        inbox.deliverAll();
        state.advance();

        assertTrue(state.wasPressed(JUMP));
        assertEquals(2, state.getTypedText().getCount());
        assertEquals(' ', state.getTypedText().get(1));
    }

    /**
     * A detached device drops the characters, a disconnected one does not post them, and a focus loss keeps what was
     * typed.
     */
    @Test
    void testDeviceLifecycle()
    {
        final InboxSpy inbox = new InboxSpy();
        final DeviceEvents events = new DeviceEvents(inbox, 8, new PointerConversionStub(), 1, false);
        final InputState state = new InputState(BINDINGS);

        assertTrue(events.type('x'));
        assertTrue(inbox.getPosted().isEmpty());

        events.connect();
        assertTrue(events.type('y'));
        inbox.deliverAll();
        state.advance();
        assertEquals(0, state.getTypedText().getCount());

        events.attach(state);
        events.type('z');
        events.releaseAll();
        inbox.deliverAll();
        state.advance();
        assertEquals(1, state.getTypedText().getCount());
        assertEquals('z', state.getTypedText().get(0));
    }

    /**
     * A full ring or inbox drops the character and counts it.
     */
    @Test
    void testDrop()
    {
        final InboxSpy inbox = new InboxSpy();
        final DeviceEvents events = new DeviceEvents(inbox, 1);

        assertTrue(events.type('a'));
        assertFalse(events.type('b'));
        assertEquals(1L, events.getDroppedCount());
    }

    /**
     * Typing and reading characters through the inbox of a game loop allocates nothing.
     */
    @Test
    void testNoAllocation()
    {
        final Inbox inbox = new GameLoop(LoopConfig.DEFAULT, new ControllableClock(), new Log(), step ->
        {
            // No step in this test.
        }, (alpha, delta) ->
        {
            // No rendering in this test.
        }).getInbox();
        final DeviceEvents events = new DeviceEvents(inbox, DeviceEvents.DEFAULT_CAPACITY);
        final InputState state = new InputState(BINDINGS);
        events.attach(state);
        final StringBuilder builder = new StringBuilder(STEPS * 2);
        final int[] counted = new int[1];
        final Runnable round = () ->
        {
            builder.setLength(0);
            counted[0] = type(events, inbox, state, builder);
        };

        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(STEPS * 2, counted[0]);
    }

    /**
     * Types two characters per step and reads them.
     *
     * @param events The device.
     * @param inbox The inbox.
     * @param state The state.
     * @param builder The text the characters are appended to.
     * @return The number of characters read.
     */
    private static int type(DeviceEvents events, Inbox inbox, InputState state, StringBuilder builder)
    {
        int count = 0;
        for (int i = 0; i < STEPS; i++)
        {
            events.type('a');
            events.type(EMOJI);
            inbox.deliverAll();
            state.advance();
            state.getTypedText().appendTo(builder);
            count += state.getTypedText().getCount();
        }
        return count;
    }

    /**
     * Conversion of the lifecycle test: positions are not used.
     */
    private static final class PointerConversionStub implements PointerConversion
    {
        /**
         * Creates the conversion.
         */
        PointerConversionStub()
        {
            // Nothing to keep.
        }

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
    }
}
