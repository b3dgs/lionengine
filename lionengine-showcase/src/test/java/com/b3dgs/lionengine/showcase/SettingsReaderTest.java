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
package com.b3dgs.lionengine.showcase;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Tests {@link SettingsReader}: the header of a settings file, and the lenient reading of each kind of member, a value
 * that is missing giving its default without a word and a value that is not offered giving it with a warning
 * (REQ-SAVE-007, ADR-0193).
 */
final class SettingsReaderTest
{
    /** Format of the documents of the tests. */
    private static final String FORMAT = "showcase.test.settings";
    /** Key of the documents of the tests. */
    private static final ResourceKey KEY = new ResourceKey("test/settings.json");

    /** The saves, whose log keeps the warnings. */
    private final SettingsFixture saves = new SettingsFixture();

    /**
     * Parses a document of the tests, with the header it needs.
     *
     * @param members The members after the header, such as {@code "a": 1}, empty for none.
     * @return The reader of the document.
     */
    private SettingsReader read(String members)
    {
        final String separator = members.isEmpty() ? "" : ", ";
        final String text = "{\"format\": \"" + FORMAT + "\", \"version\": 1" + separator + members + "}";
        return SettingsReader.parse(KEY, text.getBytes(StandardCharsets.UTF_8), FORMAT, 1, saves.getLog());
    }

    /**
     * A document of the expected format and of a supported version is read; another format, a newer version, a root
     * that is not an object and a text that is not JSON are refused with a {@link DefinitionException}.
     */
    @Test
    void testHeader()
    {
        assertEquals(7, read("\"a\": 7").getInt("a", 0, 0, 9));

        final byte[] other = "{\"format\": \"showcase.other.settings\", \"version\": 1}".getBytes(StandardCharsets.UTF_8);
        final byte[] newer = ("{\"format\": \"" + FORMAT + "\", \"version\": 2}").getBytes(StandardCharsets.UTF_8);
        final byte[] array = "[1, 2]".getBytes(StandardCharsets.UTF_8);
        final byte[] cut = "{\"format\": ".getBytes(StandardCharsets.UTF_8);
        assertRefused(other);
        assertRefused(newer);
        assertRefused(array);
        assertRefused(cut);
        assertEquals(0, saves.getWarnings());
    }

    /**
     * An {@code int} is read inside its range and its step; a member that is missing gives the default silently, one
     * that is outside the range, off the step, not an integer or not a number gives it with a warning.
     */
    @Test
    void testInt()
    {
        final SettingsReader reader = read("\"in\": 5, \"low\": -1, \"high\": 11, \"text\": \"5\", \"real\": 5.5,"
                                           + " \"step\": 30, \"off\": 25");

        assertEquals(5, reader.getInt("in", 3, 0, 10));
        assertEquals(3, reader.getInt("missing", 3, 0, 10));
        assertEquals(0, saves.getWarnings());
        assertEquals(3, reader.getInt("low", 3, 0, 10));
        assertEquals(3, reader.getInt("high", 3, 0, 10));
        assertEquals(3, reader.getInt("text", 3, 0, 10));
        assertEquals(3, reader.getInt("real", 3, 0, 10));
        assertEquals(4, saves.getWarnings());
        assertEquals(30, reader.getInt("step", 10, 10, 60, 10));
        assertEquals(10, reader.getInt("off", 10, 10, 60, 10));
        assertEquals(5, saves.getWarnings());
        assertTrue(saves.getMessages().get(0).endsWith("low"), saves.getMessages().toString());
    }

    /**
     * A {@code boolean} is read; a missing member gives the default, another kind gives it with a warning.
     */
    @Test
    void testBoolean()
    {
        final SettingsReader reader = read("\"yes\": true, \"no\": false, \"text\": \"true\"");

        assertTrue(reader.getBoolean("yes", false));
        assertFalse(reader.getBoolean("no", true));
        assertTrue(reader.getBoolean("missing", true));
        assertEquals(0, saves.getWarnings());
        assertFalse(reader.getBoolean("text", false));
        assertEquals(1, saves.getWarnings());
    }

    /**
     * An enum is read by its name; a missing member gives the default, a name the enum lacks or another kind gives it
     * with a warning.
     */
    @Test
    void testEnum()
    {
        final SettingsReader reader = read("\"day\": \"EVENING\", \"bad\": \"NOON\", \"number\": 1, \"low\": \"evening\"");

        assertEquals(Time.EVENING, reader.getEnum("day", Time.class, Time.MORNING));
        assertEquals(Time.MORNING, reader.getEnum("missing", Time.class, Time.MORNING));
        assertEquals(0, saves.getWarnings());
        assertEquals(Time.MORNING, reader.getEnum("bad", Time.class, Time.MORNING));
        assertEquals(Time.MORNING, reader.getEnum("number", Time.class, Time.MORNING));
        assertEquals(Time.MORNING, reader.getEnum("low", Time.class, Time.MORNING));
        assertEquals(3, saves.getWarnings());
    }

    /**
     * A text member is read trimmed (ADR-0291 decision 3); missing, it gives the default without a word; not a string,
     * empty, too long or with a character outside the font, it gives the default with a warning.
     */
    @Test
    void testText()
    {
        final SettingsReader reader = read("\"name\": \"  MARSH KING \", \"accent\": \"\\u00c9TOILE 2\", \"number\": 1, "
                                           + "\"object\": {}, \"empty\": \"   \", \"long\": \"ABCDEFGHIJKLM\", "
                                           + "\"lower\": \"player\", \"twelve\": \"ABCDEFGHIJKL\"");

        assertEquals("MARSH KING", reader.getText("name", "PLAYER", 12));
        assertEquals(new String(new char[]
        {
            (char) 0xC9
        }) + "TOILE 2", reader.getText("accent", "PLAYER", 12));
        assertEquals("ABCDEFGHIJKL", reader.getText("twelve", "PLAYER", 12));
        assertEquals("PLAYER", reader.getText("missing", "PLAYER", 12));
        assertEquals(0, saves.getWarnings());
        assertEquals("PLAYER", reader.getText("number", "PLAYER", 12));
        assertEquals("PLAYER", reader.getText("object", "PLAYER", 12));
        assertEquals("PLAYER", reader.getText("empty", "PLAYER", 12));
        assertEquals("PLAYER", reader.getText("long", "PLAYER", 12));
        assertEquals("PLAYER", reader.getText("lower", "PLAYER", 12));
        assertEquals(5, saves.getWarnings());
        assertThrows(IllegalArgumentException.class, () -> reader.getText("name", "PLAYER", 0));
    }

    /**
     * An object member gives a reader of its own, whose warnings name its path; a missing object, or a member that is
     * not an object, gives a reader whose every value is its default.
     */
    @Test
    void testObject()
    {
        final SettingsReader reader = read("\"inner\": {\"a\": 4, \"b\": 99}, \"scalar\": 1");

        final SettingsReader inner = reader.getObject("inner");
        assertEquals(4, inner.getInt("a", 0, 0, 10));
        assertEquals(1, inner.getInt("b", 1, 0, 10));
        assertEquals(1, saves.getWarnings());
        assertTrue(saves.getMessages().get(0).endsWith("inner.b"), saves.getMessages().toString());

        assertEquals(2, reader.getObject("missing").getInt("a", 2, 0, 10));
        assertEquals(1, saves.getWarnings());
        assertEquals(2, reader.getObject("scalar").getInt("a", 2, 0, 10));
        assertEquals(2, saves.getWarnings());
    }

    /**
     * An array of key names gives the key codes in order; a missing member gives none silently; an array of another
     * size, a name that is not a key, a repeated key or an element that is not a string gives none with a warning.
     */
    @Test
    void testKeys()
    {
        final SettingsReader reader = read("\"keys\": [\"KEY_LEFT\", \"KEY_SPACE\"], \"short\": [\"KEY_LEFT\"],"
                                           + " \"unknown\": [\"KEY_LEFT\", \"KEY_NOPE\"],"
                                           + " \"pointer\": [\"KEY_LEFT\", \"POINTER_LEFT\"],"
                                           + " \"twice\": [\"KEY_LEFT\", \"KEY_LEFT\"], \"number\": [\"KEY_LEFT\", 2],"
                                           + " \"scalar\": \"KEY_LEFT\"");

        assertArrayEquals(new int[]
        {
            Key.LEFT, Key.SPACE
        }, reader.getKeys("keys", 2));
        assertNull(reader.getKeys("missing", 2));
        assertEquals(0, saves.getWarnings());
        assertNull(reader.getKeys("short", 2));
        assertNull(reader.getKeys("unknown", 2));
        assertNull(reader.getKeys("pointer", 2));
        assertNull(reader.getKeys("twice", 2));
        assertNull(reader.getKeys("number", 2));
        assertNull(reader.getKeys("scalar", 2));
        assertEquals(6, saves.getWarnings());
    }

    /**
     * An array of names of buttons of a gamepad gives their codes; a key, a direction, the start button or a stick
     * moved is not offered (ADR-0522).
     */
    @Test
    void testButtons()
    {
        final SettingsReader reader = read("\"good\": [\"GAMEPAD_RIGHT_STICK\", \"GAMEPAD_AXIS_LEFT_TRIGGER\"],"
                                           + " \"key\": [\"KEY_A\"], \"pad\": [\"GAMEPAD_DPAD_UP\"],"
                                           + " \"start\": [\"GAMEPAD_START\"], \"axis\": [\"GAMEPAD_AXIS_LEFT_X\"]");

        assertArrayEquals(new int[]
        {
            GamepadButton.RIGHT_STICK, GamepadAxis.LEFT_TRIGGER
        }, reader.getButtons("good", 2));
        assertNull(reader.getButtons("missing", 1));
        assertEquals(0, saves.getWarnings());
        for (final String name : new String[] {"key", "pad", "start", "axis"})
        {
            assertNull(reader.getButtons(name, 1));
        }
        assertEquals(4, saves.getWarnings());
    }

    /**
     * The notches of the mouse wheel are taken beside the keys, as a slot of keys may hold one (ADR-0352).
     */
    @Test
    void testWheelKeys()
    {
        final SettingsReader reader = read("\"keys\": [\"POINTER_WHEEL_UP\", \"KEY_MINUS\", \"POINTER_WHEEL_DOWN\"]");

        assertArrayEquals(new int[]
        {
            PointerButton.WHEEL_UP, Key.MINUS, PointerButton.WHEEL_DOWN
        }, reader.getKeys("keys", 3));
        assertEquals(0, saves.getWarnings());
    }

    /**
     * Members nothing asks for are ignored, so that a file of a later version of the game still reads.
     */
    @Test
    void testUnknownMembersIgnored()
    {
        final SettingsReader reader = read("\"known\": 1, \"later\": {\"x\": [1, 2]}");

        assertEquals(1, reader.getInt("known", 0, 0, 9));
        assertEquals(0, saves.getWarnings());
    }

    /**
     * The values of a choice of the tests.
     */
    private enum Time
    {
        /** Early. */
        MORNING,
        /** Late. */
        EVENING
    }

    /**
     * Checks that a document is refused as a whole.
     *
     * @param data The document.
     */
    private void assertRefused(byte[] data)
    {
        final Log log = saves.getLog();
        assertThrows(DefinitionException.class, () -> SettingsReader.parse(KEY, data, FORMAT, 1, log));
    }
}
