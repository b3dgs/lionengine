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
package com.b3dgs.lionengine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The value readers of the types that {@link Configuration} does not read by itself: a registry id, a list, a range and
 * a map with its keys (ADR-0331, ADR-0338, ADR-0339). {@link ValueChecks} holds the checks and the messages.
 */
final class ValueReaders
{
    /** End of the error of a key that is not a registry id. */
    private static final String EXPECTED_REGISTRY_ID = ", expected a registry id namespace:name";
    /** End of the error of a key that is not a color. */
    private static final String EXPECTED_COLOR = ", expected a color #RRGGBB or #AARRGGBB";
    /** End of the error of a range that is an array of another size. */
    private static final String ELEMENTS = " elements";

    /**
     * Reads a registry id.
     *
     * @param configuration The configuration of the object.
     * @param value The value.
     * @param name The parameter name.
     * @return The registry id.
     * @throws DefinitionException If the value is not a string, or not of the form {@code namespace:name}.
     */
    static String readRegistryId(Configuration configuration, JsonValue value, String name)
    {
        final String text = configuration.toText(value, name);
        if (!RegistryIds.isValid(text))
        {
            throw configuration.createError(value, name, ValueChecks.ERROR_REGISTRY_ID + text);
        }
        return text;
    }

    /**
     * Gives the value reader of a list.
     *
     * @param <T> The value type of an element.
     * @param item The element.
     * @return The reader.
     */
    static <T> ValueReader<List<T>> list(Parameter<T> item)
    {
        return (configuration, value, member) -> readList(item, configuration, value, member);
    }

    /**
     * Gives the value reader of a number or a range.
     *
     * @param <T> The value type of a number.
     * @param item The numbers of the range.
     * @return The reader.
     */
    static <T> ValueReader<List<T>> range(Parameter<T> item)
    {
        return (configuration, value, member) -> readRange(item, configuration, value, member);
    }

    /**
     * Reads a list.
     *
     * @param <T> The value type of an element.
     * @param item The element.
     * @param configuration The configuration of the object holding the list.
     * @param value The list value.
     * @param member The name the errors give: the parameter name, or the key of an entry of a map.
     * @return The elements, unmodifiable.
     * @throws DefinitionException If the value is not an array, or an element is of the wrong type or invalid.
     */
    private static <T> List<T> readList(Parameter<T> item, Configuration configuration, JsonValue value, String member)
    {
        final JsonArray array = configuration.toArray(value, member);
        final int count = array.size();
        final List<T> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++)
        {
            list.add(item.convert(configuration, array.get(i), member));
        }
        return Collections.unmodifiableList(list);
    }

    /**
     * Reads a number or a range (ADR-0339).
     *
     * @param <T> The value type of a number.
     * @param item The numbers of the range.
     * @param configuration The configuration of the object holding the range.
     * @param value The range value: a number, or an array of two numbers.
     * @param member The name the errors give: the parameter name, or the key of an entry of a map.
     * @return The minimum and the maximum, unmodifiable; a number gives it twice.
     * @throws DefinitionException If the value is not a number nor an array of two numbers, a number is invalid, or
     *             the minimum is above the maximum.
     */
    private static <T> List<T> readRange(Parameter<T> item, Configuration configuration, JsonValue value, String member)
    {
        final T low;
        final T high;
        if (value.getKind() == JsonValue.Kind.ARRAY)
        {
            final JsonArray array = value.asArray();
            if (array.size() != 2)
            {
                throw configuration.createError(value, member, ValueChecks.ERROR_RANGE + array.size() + ELEMENTS);
            }
            low = item.convert(configuration, array.get(0), member);
            high = item.convert(configuration, array.get(1), member);
            if (ValueChecks.compare(item.getType(), (Number) low, (Number) high) > 0)
            {
                throw configuration.createError(value,
                                                member,
                                                ValueChecks.ERROR_RANGE_ORDER
                                                        + low
                                                        + ValueChecks.VALUES_SEPARATOR
                                                        + high);
            }
        }
        else
        {
            low = item.convert(configuration, value, member);
            high = low;
        }
        return List.of(low, high);
    }

    /**
     * Reads a map: each member of the object is an entry, marked as read.
     *
     * @param <T> The value type of an entry.
     * @param map The declaration of the map: its key, and whether its comment is skipped.
     * @param item The value of an entry.
     * @param configuration The configuration of the object holding the map.
     * @param value The map value.
     * @param member The name the errors about the map give: the parameter name, or the key of an entry of a map.
     * @return The entries, in file order, unmodifiable; a color key written {@code #AARRGGBB} in upper case.
     * @throws DefinitionException If the value is not an object, a key is not of its kind or is a color given twice,
     *             or a value is of the wrong type or invalid.
     */
    static <T> Map<String, T> readMap(Declaration<?> map,
                                      Parameter<T> item,
                                      Configuration configuration,
                                      JsonValue value,
                                      String member)
    {
        final Configuration entries = configuration.nested(value, member);
        final JsonObject object = entries.getJson();
        final int count = object.size();
        final Map<String, T> read = new LinkedHashMap<>();
        final Set<String> seen = new HashSet<>();
        for (int i = 0; i < count; i++)
        {
            final String text = object.getKey(i);
            if (!map.commentSkipped || !Configuration.COMMENT.equals(text))
            {
                final JsonValue entry = entries.entry(i);
                final String key = checkKey(map.key, entries, entry, text, item.isRegistered());
                if (!seen.add(key))
                {
                    throw entries.createError(entry, text, ValueChecks.ERROR_KEY_TWICE + text);
                }
                read.put(key, item.convert(entries, entry, text));
            }
        }
        return Collections.unmodifiableMap(read);
    }

    /**
     * Checks a key of a map.
     *
     * @param parameter The key of the map.
     * @param entries The configuration of the map, for the error.
     * @param entry The value of the entry, for the error.
     * @param text The key.
     * @param registered {@code true} if the value is a registered object, the error then naming the key as its
     *            registry id.
     * @return The key read: as written, or a color written {@code #AARRGGBB} in upper case.
     * @throws DefinitionException If the key is not of its kind.
     */
    private static String checkKey(Parameter<String> parameter,
                                   Configuration entries,
                                   JsonValue entry,
                                   String text,
                                   boolean registered)
    {
        final String error = describeKeyError(parameter, text);
        if (error != null && registered)
        {
            throw new DefinitionException(error, entry, text, null);
        }
        if (error != null)
        {
            throw entries.createError(entry, text, error);
        }
        String read = text;
        if (parameter.getType() == Parameter.Type.COLOR)
        {
            read = ColorText.toKey(text);
        }
        return read;
    }

    /**
     * Describes why a key of a map is not of its kind.
     *
     * @param parameter The key of the map.
     * @param text The key.
     * @return The error description, {@code null} if the key is of its kind.
     */
    private static String describeKeyError(Parameter<String> parameter, String text)
    {
        final Parameter.Type type = parameter.getType();
        String error = null;
        if (type == Parameter.Type.REGISTRY_ID && !RegistryIds.isValid(text))
        {
            error = ValueChecks.ERROR_KEY + text + EXPECTED_REGISTRY_ID;
        }
        else if (type == Parameter.Type.CHOICE && !parameter.getChoices().contains(text))
        {
            error = ValueChecks.ERROR_KEY
                    + text
                    + ValueChecks.EXPECTED
                    + String.join(ValueChecks.VALUES_SEPARATOR, parameter.getChoices());
        }
        else if (type == Parameter.Type.COLOR && !ColorText.isColor(text))
        {
            error = ValueChecks.ERROR_KEY + text + EXPECTED_COLOR;
        }
        return error;
    }

    /**
     * Private constructor.
     */
    private ValueReaders()
    {
        throw new UnsupportedOperationException();
    }
}
