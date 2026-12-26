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

import java.util.HashSet;
import java.util.Set;
import java.util.function.IntPredicate;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.input.InputCodes;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Reads the members of a settings file of the showcase, leniently: a member that is missing gives its default without
 * a word, a member of another kind, outside its range or that names a value the game no longer offers gives its
 * default with a logged warning, and the game never stops on it (REQ-SAVE-007, ADR-0193).
 *
 * <p>
 * It reads a JSON object through a {@link Configuration}; the members that nothing asks for (a later version of the
 * game wrote them) are ignored. {@link #getObject(String)} gives the reader of a member that is an object; where that
 * member is missing, every value of its reader is its default. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class SettingsReader
{
    /** Message of a value that is not offered. */
    private static final String NOT_OFFERED = "Setting not read, default used: ";

    /**
     * Parses a settings document and checks its header.
     *
     * @param key The key of the document, named in an error.
     * @param data The document, in UTF-8.
     * @param format The expected {@code format} of the file.
     * @param version The newest {@code version} the game supports, from {@code 1}.
     * @param log The log of the game, given the warnings.
     * @return The reader of the document.
     * @throws DefinitionException If the document is not a JSON object, or its {@code format} is another one, or its
     *             {@code version} is above the one supported.
     */
    public static SettingsReader parse(ResourceKey key, byte[] data, String format, int version, Log log)
    {
        final Configuration configuration = new Configuration(new JsonReader().read(data, key.path()).asObject());
        configuration.checkFormat(format, version);
        return new SettingsReader(configuration, log, "");
    }

    /** The object read, {@code null} to give the default of every value. */
    private final Configuration configuration;
    /** The log of the game. */
    private final Log log;
    /** Path of the object in the file, such as {@code display.}, empty for the file. */
    private final String path;

    /**
     * Creates the reader of an object.
     *
     * @param configuration The object, {@code null} for none.
     * @param log The log of the game.
     * @param path The path of the object, empty for the file.
     */
    private SettingsReader(Configuration configuration, Log log, String path)
    {
        this.configuration = configuration;
        this.log = log;
        this.path = path;
    }

    /**
     * Returns an {@code int} member.
     *
     * @param name The member name.
     * @param defaultValue The value of a member that is missing or not offered.
     * @param min The smallest value offered.
     * @param max The largest value offered.
     * @return The value in {@code [min, max]}, or the default.
     */
    public int getInt(String name, int defaultValue, int min, int max)
    {
        return getInt(name, defaultValue, min, max, 1);
    }

    /**
     * Returns an {@code int} member among the values {@code min}, {@code min + step}, {@code min + 2 * step} up to
     * {@code max}.
     *
     * @param name The member name.
     * @param defaultValue The value of a member that is missing or not offered.
     * @param min The smallest value offered.
     * @param max The largest value offered.
     * @param step The gap between two values offered, from {@code 1}.
     * @return The value offered, or the default.
     */
    public int getInt(String name, int defaultValue, int min, int max, int step)
    {
        int result = defaultValue;
        if (configuration != null)
        {
            try
            {
                final int value = configuration.getInt(name, defaultValue);
                if (value >= min && value <= max && (value - min) % step == 0)
                {
                    result = value;
                }
                else
                {
                    notOffered(name);
                }
            }
            catch (final DefinitionException exception)
            {
                notOffered(name, exception);
            }
        }
        return result;
    }

    /**
     * Returns a {@code boolean} member.
     *
     * @param name The member name.
     * @param defaultValue The value of a member that is missing or not offered.
     * @return The value, or the default.
     */
    public boolean getBoolean(String name, boolean defaultValue)
    {
        boolean result = defaultValue;
        if (configuration != null)
        {
            try
            {
                result = configuration.getBoolean(name, defaultValue);
            }
            catch (final DefinitionException exception)
            {
                notOffered(name, exception);
            }
        }
        return result;
    }

    /**
     * Returns an enum member, written by its name.
     *
     * @param <E> The enum type.
     * @param name The member name.
     * @param type The enum type.
     * @param defaultValue The value of a member that is missing or names no value of the enum.
     * @return The value, or the default.
     */
    public <E extends Enum<E>> E getEnum(String name, Class<E> type, E defaultValue)
    {
        E result = defaultValue;
        final String text = getString(name);
        if (text != null)
        {
            E found = null;
            for (final E candidate : type.getEnumConstants())
            {
                if (candidate.name().equals(text))
                {
                    found = candidate;
                }
            }
            if (found == null)
            {
                notOffered(name);
            }
            else
            {
                result = found;
            }
        }
        return result;
    }

    /**
     * Returns a text member, such as a name the player typed (ADR-0291 decision 3): a string of at most
     * {@code maxLength} characters of the showcase font ({@link GameText#CHARACTERS}), trimmed.
     *
     * @param name The member name.
     * @param defaultValue The value of a member that is missing or not offered.
     * @param maxLength The largest number of characters offered, from {@code 1}.
     * @return The text as stored, trimmed; the default when the member is missing (without a word), or when it is not
     *         a string, is empty once trimmed, is longer than {@code maxLength} characters or holds a character the
     *         font does not have (a warning is logged for these cases).
     * @throws IllegalArgumentException If {@code maxLength} is below {@code 1}.
     * @since 11.0.0
     */
    public String getText(String name, String defaultValue, int maxLength)
    {
        Checks.positive(maxLength, "Length");
        String result = defaultValue;
        final String text = getString(name);
        if (text != null)
        {
            final String trimmed = text.trim();
            if (isText(trimmed, maxLength))
            {
                result = trimmed;
            }
            else
            {
                notOffered(name);
            }
        }
        return result;
    }

    /**
     * Returns the reader of an object member.
     *
     * @param name The member name.
     * @return The reader of the object; a reader that gives every default when the member is missing or not an object
     *         (a warning is logged for the second case).
     */
    public SettingsReader getObject(String name)
    {
        Configuration child = null;
        if (configuration != null)
        {
            try
            {
                child = configuration.getObject(name, null);
            }
            catch (final DefinitionException exception)
            {
                notOffered(name, exception);
            }
        }
        return new SettingsReader(child, log, path + name + '.');
    }

    /**
     * Returns the key codes of an array member of key names, such as {@code ["KEY_UP", "KEY_SPACE"]}; the names of
     * the notches of the mouse wheel, {@code POINTER_WHEEL_UP} and {@code POINTER_WHEEL_DOWN}, are taken too
     * (ADR-0352).
     *
     * @param name The member name.
     * @param count The number of keys expected.
     * @return The key codes, in the order of the array; {@code null} when the member is missing, or when it is not an
     *         array of {@code count} different key or wheel names (a warning is logged for that case).
     */
    public int[] getKeys(String name, int count)
    {
        return getCodes(name, count, SettingsReader::isBindable);
    }

    /**
     * Returns the codes of an array member of names of buttons of a gamepad, such as
     * {@code ["GAMEPAD_X", "GAMEPAD_AXIS_RIGHT_TRIGGER"]} (ADR-0522).
     *
     * @param name The member name.
     * @param count The number of buttons expected.
     * @return The codes, in the order of the array; {@code null} when the member is missing, or when it is not an array
     *         of {@code count} different names of {@link KeySlots#isButton(int)} (a warning is logged for that case).
     */
    public int[] getButtons(String name, int count)
    {
        return getCodes(name, count, KeySlots::isButton);
    }

    /**
     * Returns the codes of an array member of names.
     *
     * @param name The member name.
     * @param count The number of names expected.
     * @param offered Tells the codes the array may name.
     * @return The codes, {@code null} for none.
     */
    private int[] getCodes(String name, int count, IntPredicate offered)
    {
        int[] codes = null;
        final String[] names = getStrings(name, count);
        if (names != null)
        {
            codes = toCodes(names, offered);
            if (codes == null)
            {
                notOffered(name);
            }
        }
        return codes;
    }

    /**
     * Logs that a member is not offered by the game, which then keeps its default.
     *
     * @param name The member name.
     */
    public void notOffered(String name)
    {
        log.log(LogLevel.WARNING, NOT_OFFERED + path + name);
    }

    /**
     * Logs that a member could not be read.
     *
     * @param name The member name.
     * @param error The reason.
     */
    private void notOffered(String name, DefinitionException error)
    {
        log.log(LogLevel.WARNING, NOT_OFFERED + path + name, error);
    }

    /**
     * Returns a string member.
     *
     * @param name The member name.
     * @return The text, {@code null} when the member is missing or not a string (a warning is logged for the second
     *         case).
     */
    private String getString(String name)
    {
        String text = null;
        if (configuration != null)
        {
            try
            {
                text = configuration.getString(name, null);
            }
            catch (final DefinitionException exception)
            {
                notOffered(name, exception);
            }
        }
        return text;
    }

    /**
     * Returns an array member of strings.
     *
     * @param name The member name.
     * @param count The number of strings expected.
     * @return The strings, {@code null} when the member is missing, or when it is not an array of {@code count}
     *         strings (a warning is logged for that case).
     */
    private String[] getStrings(String name, int count)
    {
        String[] strings = null;
        final JsonArray array = getArray(name);
        if (array != null)
        {
            strings = toStrings(array, count);
            if (strings == null)
            {
                notOffered(name);
            }
        }
        return strings;
    }

    /**
     * Returns an array member.
     *
     * @param name The member name.
     * @return The array, {@code null} when the member is missing or not an array (a warning is logged for the second
     *         case).
     */
    private JsonArray getArray(String name)
    {
        JsonArray array = null;
        if (configuration != null)
        {
            try
            {
                array = configuration.getArray(name, null);
            }
            catch (final DefinitionException exception)
            {
                notOffered(name, exception);
            }
        }
        return array;
    }

    /**
     * Tells whether every element of an array is a string.
     *
     * @param array The array.
     * @return {@code true} if all elements are strings.
     */
    private static boolean allStrings(JsonArray array)
    {
        boolean strings = true;
        for (int i = 0; i < array.size(); i++)
        {
            strings &= array.get(i).getKind() == JsonValue.Kind.STRING;
        }
        return strings;
    }

    /**
     * Tells whether a trimmed text is offered: not empty, not too long, every character in the font.
     *
     * @param text The text, trimmed.
     * @param maxLength The largest number of characters.
     * @return {@code true} if the text is offered.
     */
    private static boolean isText(String text, int maxLength)
    {
        boolean offered = !text.isEmpty() && text.length() <= maxLength;
        for (int i = 0; offered && i < text.length(); i++)
        {
            offered = GameText.CHARACTERS.indexOf(text.charAt(i)) >= 0;
        }
        return offered;
    }

    /**
     * Reads the strings of an array.
     *
     * @param array The array.
     * @param count The number of strings expected.
     * @return The strings, {@code null} if the array has another size or an element that is not a string.
     */
    private static String[] toStrings(JsonArray array, int count)
    {
        String[] strings = null;
        if (array.size() == count && allStrings(array))
        {
            strings = new String[count];
            for (int i = 0; i < count; i++)
            {
                strings[i] = array.get(i).asString();
            }
        }
        return strings;
    }

    /**
     * Tells whether a code may be held by a slot of keys: a key, or a notch of the mouse wheel (ADR-0352).
     *
     * @param code The input code.
     * @return {@code true} for a key or a notch of the wheel.
     */
    private static boolean isBindable(int code)
    {
        return InputCodes.isKey(code) || KeySlots.isWheel(code);
    }

    /**
     * Converts names to codes.
     *
     * @param names The names.
     * @param offered Tells the codes the names may be of.
     * @return The codes, {@code null} if a name is not the one of a code offered, or two names are the same.
     */
    private static int[] toCodes(String[] names, IntPredicate offered)
    {
        final int[] codes = new int[names.length];
        final Set<String> seen = new HashSet<>();
        boolean valid = true;
        for (int i = 0; i < names.length; i++)
        {
            final boolean key = InputCodes.isName(names[i]) && offered.test(InputCodes.getCode(names[i]));
            valid &= key && seen.add(names[i]);
            if (key)
            {
                codes[i] = InputCodes.getCode(names[i]);
            }
        }
        return valid ? codes : null;
    }
}
