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

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;

/**
 * Runs {@link NameEntryExample} step by step, applying the typed characters and the key presses as the inbox delivery
 * would (REQ-DOC-001, REQ-IN-008).
 */
final class NameEntryExampleTest
{
    /** A character outside the Basic Multilingual Plane (grinning face). */
    private static final int EMOJI = 0x1F600;

    /**
     * Runs one step.
     *
     * @param field The field.
     */
    private static void step(NameEntryExample field)
    {
        field.getInput().advance();
        field.update();
    }

    /**
     * Types characters in order, with a capital and an accent, over several steps.
     */
    @Test
    void testType()
    {
        final NameEntryExample field = new NameEntryExample();
        final InputState input = field.getInput();

        step(field);
        assertEquals("", field.getName());

        input.type('M');
        input.type('é');
        step(field);
        assertEquals("Mé", field.getName());
        input.type('x');
        step(field);
        assertEquals("Méx", field.getName());
        assertEquals(3, field.getLength());
    }

    /**
     * {@code BACKSPACE} erases the last character, a character of the supplementary planes at once, and does nothing
     * on an empty field; {@code ESCAPE} clears the field.
     */
    @Test
    void testEraseAndClear()
    {
        final NameEntryExample field = new NameEntryExample();
        final InputState input = field.getInput();

        input.press(Key.BACKSPACE);
        step(field);
        input.release(Key.BACKSPACE);
        step(field);
        assertEquals(0, field.getLength());

        input.type('a');
        input.type(EMOJI);
        step(field);
        assertEquals(2, field.getLength());
        input.press(Key.BACKSPACE);
        step(field);
        assertEquals("a", field.getName());
        assertEquals(1, field.getLength());
        input.release(Key.BACKSPACE);

        input.type('b');
        input.press(Key.ESCAPE);
        step(field);
        assertEquals("", field.getName());
        assertEquals(0, field.getLength());
    }

    /**
     * The field takes {@link NameEntryExample#MAX_LENGTH} characters and ignores the following ones.
     */
    @Test
    void testMaxLength()
    {
        final NameEntryExample field = new NameEntryExample();
        final InputState input = field.getInput();

        for (int i = 0; i < NameEntryExample.MAX_LENGTH + 4; i++)
        {
            input.type(EMOJI);
        }
        step(field);

        assertEquals(NameEntryExample.MAX_LENGTH, field.getLength());
        assertEquals(NameEntryExample.MAX_LENGTH * 2, field.getName().length());
    }

    /**
     * {@code ENTER} confirms a name, not an empty field, and a confirmed name no longer changes.
     */
    @Test
    void testConfirm()
    {
        final NameEntryExample field = new NameEntryExample();
        final InputState input = field.getInput();

        input.press(Key.ENTER);
        step(field);
        assertFalse(field.isConfirmed());
        input.release(Key.ENTER);
        step(field);

        input.type('Z');
        step(field);
        input.press(Key.ENTER);
        step(field);
        assertTrue(field.isConfirmed());

        input.type('y');
        step(field);
        assertEquals("Z", field.getName());
    }
}
