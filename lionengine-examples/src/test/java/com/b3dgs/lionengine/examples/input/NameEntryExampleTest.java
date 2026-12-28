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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.FakeHardwareKeyboard;
import com.b3dgs.lionengine.platform.FakeTextEntry;
import com.b3dgs.lionengine.platform.HardwareKeyboard;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.TextEntry;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Runs {@link NameEntryExample} step by step, applying the typed characters and the key presses as the inbox delivery
 * would, on a headless platform without the hardware keyboard capability, as a desktop, and with a fake one plugged in
 * and out (REQ-DOC-001, REQ-IN-008, REQ-IN-018, REQ-PLATFORM-005).
 */
final class NameEntryExampleTest
{
    /** A character outside the Basic Multilingual Plane (grinning face). */
    private static final int EMOJI = 0x1F600;

    /**
     * Creates a headless platform.
     *
     * @param keyboard The hardware keyboard capability, {@code null} for none.
     * @return The platform.
     */
    private static HeadlessPlatform platform(HardwareKeyboard keyboard)
    {
        final HeadlessPlatform platform = new HeadlessPlatform(320,
                                                               240,
                                                               new DisplayRequest(ScreenMode.WINDOWED,
                                                                                  null,
                                                                                  null,
                                                                                  ScalingPolicy.INTEGER,
                                                                                  Collections.emptyList()),
                                                               new Log().getSink());
        if (keyboard != null)
        {
            platform.setCapability(HardwareKeyboard.class, keyboard);
        }
        return platform;
    }

    /**
     * Creates a field on a platform without the hardware keyboard capability.
     *
     * @return The field.
     */
    private static NameEntryExample create()
    {
        return new NameEntryExample(platform(null));
    }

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
        final NameEntryExample field = create();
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
     * Erasing takes the last character, a character of the supplementary planes at once, and does nothing on an
     * empty field; {@code ESCAPE} clears the field.
     */
    @Test
    void testEraseAndClear()
    {
        final NameEntryExample field = create();
        final InputState input = field.getInput();

        input.erase(1);
        step(field);
        assertEquals(0, field.getLength());

        input.type('a');
        input.type(EMOJI);
        step(field);
        assertEquals(2, field.getLength());
        input.erase(1);
        step(field);
        assertEquals("a", field.getName());
        assertEquals(1, field.getLength());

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
        final NameEntryExample field = create();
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
        final NameEntryExample field = create();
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

    /**
     * Without the capability the platform always has a keyboard: the field is offered.
     */
    @Test
    void testOfferedWithoutCapability()
    {
        assertTrue(create().isOffered());
    }

    /**
     * With the capability, the field is offered only while a keyboard is attached: unplugged, a step ignores what was
     * typed and keeps the name; plugged in again, the typing goes on.
     */
    @Test
    void testKeyboard()
    {
        final FakeHardwareKeyboard keyboard = new FakeHardwareKeyboard(false);
        final NameEntryExample field = new NameEntryExample(platform(keyboard));
        final InputState input = field.getInput();
        assertFalse(field.isOffered());

        input.type('a');
        step(field);
        assertEquals("", field.getName());

        keyboard.setAttached(true);
        assertTrue(field.isOffered());
        input.type('b');
        step(field);
        assertEquals("b", field.getName());

        keyboard.setAttached(false);
        input.type('c');
        input.press(Key.ENTER);
        step(field);
        assertEquals("b", field.getName());
        assertFalse(field.isConfirmed());
        input.release(Key.ENTER);
        step(field);

        keyboard.setAttached(true);
        input.press(Key.ENTER);
        step(field);
        assertTrue(field.isConfirmed());
        assertEquals("b", field.getName());
    }

    /**
     * With a text entry the field is offered without a keyboard, follows what is composed, and ends the entry with the
     * confirmation.
     */
    @Test
    void testTextEntry()
    {
        final HeadlessPlatform platform = platform(new FakeHardwareKeyboard(false));
        final FakeTextEntry entry = new FakeTextEntry();
        platform.setCapability(TextEntry.class, entry);
        final NameEntryExample field = new NameEntryExample(platform);
        final InputState input = field.getInput();
        assertTrue(field.isOffered());
        step(field);
        assertTrue(entry.isStarted());

        input.compose("ka", 2);
        step(field);
        assertEquals("ka", field.getComposition().getText());
        assertEquals("", field.getName());

        input.compose("", 0);
        input.type('\u304b');
        input.press(Key.ENTER);
        step(field);
        assertFalse(field.getComposition().isActive());
        assertEquals("\u304b", field.getName());
        assertTrue(field.isConfirmed());
        assertFalse(entry.isStarted());
    }

    /**
     * A field needs a platform.
     */
    @Test
    void testArguments()
    {
        assertThrows(IllegalArgumentException.class, () -> new NameEntryExample(null));
    }
}
