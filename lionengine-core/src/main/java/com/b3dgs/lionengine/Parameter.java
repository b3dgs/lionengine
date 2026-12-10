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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One parameter of a {@link Schema}: its declaration and the read of its value (ADR-0331, REQ-EDIT-002).
 *
 * <p>
 * Declared once, through a {@link ParameterBuilder} started by the {@link Schema} of a factory or a format:
 * </p>
 *
 * <ul>
 * <li>its <b>name</b>, the member of the JSON object, unique in its schema;</li>
 * <li>its <b>type</b> ({@link Type});</li>
 * <li><b>required</b>, or its <b>default</b> (a required parameter has none);</li>
 * <li>for a number, its inclusive <b>range</b>, its <b>step</b> and its <b>unit</b>, declared, never converted;</li>
 * <li>a short English <b>description</b>;</li>
 * <li>its <b>flags</b>: <i>basic</i>, shown first and alone on a small screen; <i>player-editable</i>, a value a game
 * may let its players change (ADR-0335), with the key of its label in the strings files (ADR-0200).</li>
 * </ul>
 *
 * <p>
 * {@link #read(Configuration)} gives the value of the member, or the default when it is missing; the primitive reads
 * ({@link #readInt(Configuration)}, {@link #readLong(Configuration)}, {@link #readDouble(Configuration)},
 * {@link #readBoolean(Configuration)}) give the same without boxing. A missing required member, a member of the wrong
 * type, a value outside the range, not in the list of a choice, or not of the form of a registry id or a color, is
 * refused with a {@link DefinitionException} located at the value (at the object for a missing member) and naming the
 * parameter and the registry id, as {@link Configuration} does (REQ-DEF-002). The member is marked as read, so that
 * {@link Configuration#checkAllRead()} still refuses the members no parameter read, except
 * {@link Configuration#COMMENT}.
 * </p>
 *
 * <p>
 * A map (ADR-0338) is a JSON object whose keys are data, of one kind ({@link #getKey()}): free text, registry ids, or
 * one of a list. Every entry has the value type of {@link #getElement()}; every member of the object is an entry, a
 * member named {@link Configuration#COMMENT} included. A key not of its kind and an invalid value are refused at the
 * value of the entry, naming its key as the parameter. The value of a map keyed by registry ids may be a registered
 * object ({@link Schema#registeredObject(String)}): the parameter object of its key, whose schema is the one the
 * registry of the format gives for that id; an invalid key is then refused naming it as the registry id, as a
 * {@link Registry} refuses it.
 * </p>
 *
 * <p>
 * Immutable: built at startup, never per frame; any thread may read it and read through it, each configuration on the
 * thread that reads the definition. It keeps no reference to the configurations it reads.
 * </p>
 *
 * @param <T> The value type, see {@link ParameterBuilder}.
 * @since 11.0.0
 */
public final class Parameter<T>
{
    /** Error start: a value below the minimum. */
    static final String ERROR_MIN = "Below the minimum ";
    /** Error start: a value above the maximum. */
    static final String ERROR_MAX = "Above the maximum ";
    /** Error start: a value not in the list of a choice. */
    static final String ERROR_CHOICE = "Unknown value ";
    /** Error start: a text that is not a registry id. */
    static final String ERROR_REGISTRY_ID = "Invalid registry id: ";
    /** Error start: a text that is not a color. */
    static final String ERROR_COLOR = "Invalid color, expected #RRGGBB or #AARRGGBB: ";
    /** Error start: a primitive read of another type. */
    static final String ERROR_PRIMITIVE = "Primitive read of another type: ";
    /** Error start: a key of a map that is not of its kind. */
    static final String ERROR_KEY = "Invalid key ";

    /** Separator between a bound and the value in an error. */
    private static final String FOUND = ": ";
    /** Middle of the error of a choice. */
    private static final String EXPECTED = ", expected one of ";
    /** End of the error of a key that is not a registry id. */
    private static final String EXPECTED_REGISTRY_ID = ", expected a registry id namespace:name";
    /** Separator of the values of a choice in an error. */
    private static final String VALUES_SEPARATOR = ", ";
    /** Length of a color without alpha, {@code #RRGGBB}. */
    private static final int RGB_LENGTH = 7;
    /** Length of a color with alpha, {@code #AARRGGBB}. */
    private static final int ARGB_LENGTH = 9;
    /** Radix of the digits of a color. */
    private static final int HEXADECIMAL = 16;
    /** Alpha of a color written without alpha: opaque. */
    private static final int OPAQUE = 0xFF000000;
    /** First character of a color. */
    private static final char HASH = '#';

    /**
     * Reads a registry id.
     *
     * @param configuration The configuration of the object.
     * @param value The value.
     * @param name The parameter name.
     * @return The registry id.
     * @throws DefinitionException If the value is not a string, or not of the form {@code namespace:name}.
     */
    static String toRegistryId(Configuration configuration, JsonValue value, String name)
    {
        final String text = configuration.toText(value, name);
        if (!Registry.isValidId(text))
        {
            throw configuration.createError(value, name, ERROR_REGISTRY_ID + text);
        }
        return text;
    }

    /**
     * Reads a color.
     *
     * @param configuration The configuration of the object.
     * @param value The value.
     * @param name The parameter name.
     * @return The color, packed {@code 0xAARRGGBB}.
     * @throws DefinitionException If the value is not a string, or not {@code #RRGGBB} or {@code #AARRGGBB}.
     */
    static int toColor(Configuration configuration, JsonValue value, String name)
    {
        final String text = configuration.toText(value, name);
        if (!isColor(text))
        {
            throw configuration.createError(value, name, ERROR_COLOR + text);
        }
        final int digits = (int) Long.parseLong(text.substring(1), HEXADECIMAL);
        final int color;
        if (text.length() == RGB_LENGTH)
        {
            color = OPAQUE | digits;
        }
        else
        {
            color = digits;
        }
        return color;
    }

    /**
     * Tells whether a text is a color, {@code #RRGGBB} or {@code #AARRGGBB}.
     *
     * @param text The text.
     * @return {@code true} if it is a color.
     */
    private static boolean isColor(String text)
    {
        final int length = text.length();
        boolean color = (length == RGB_LENGTH || length == ARGB_LENGTH) && text.charAt(0) == HASH;
        for (int i = 1; color && i < length; i++)
        {
            color = Character.digit(text.charAt(i), HEXADECIMAL) >= 0;
        }
        return color;
    }

    /** The name. */
    private final String name;
    /** The type. */
    private final Type type;
    /** The value reader of the type. */
    private final ValueReader<T> reader;
    /** Whether a missing member is refused. */
    private final boolean required;
    /** The default, {@code null} if none. */
    private final T defaultValue;
    /** The unit. */
    private final Unit unit;
    /** The minimum, {@code null} if none. */
    private final Number min;
    /** The maximum, {@code null} if none. */
    private final Number max;
    /** The step, {@code null} if none. */
    private final Number step;
    /** The values of a choice, empty for another type. */
    private final List<String> choices;
    /** The schema of a nested object, {@code null} for another type. */
    private final Schema schema;
    /** The element of a list or the value of a map, {@code null} for another type. */
    private final Parameter<?> element;
    /** The key of a map, {@code null} for another type. */
    private final Parameter<String> key;
    /** The description, empty for the element of a list. */
    private final String description;
    /** The basic flag. */
    private final boolean basic;
    /** The key of the label of a player-editable parameter, {@code null} if not player-editable. */
    private final String labelKey;

    /**
     * Creates a parameter from its declaration.
     *
     * @param builder The declaration.
     * @param required {@code true} if a missing member is refused.
     * @param defaultValue The default, {@code null} if none.
     */
    Parameter(ParameterBuilder<T> builder, boolean required, T defaultValue)
    {
        name = builder.name;
        type = builder.type;
        reader = builder.reader;
        this.required = required;
        this.defaultValue = defaultValue;
        unit = builder.unit;
        min = builder.min;
        max = builder.max;
        step = builder.step;
        choices = builder.values;
        schema = builder.nested;
        element = builder.element;
        key = builder.key;
        if (builder.description == null)
        {
            description = "";
        }
        else
        {
            description = builder.description;
        }
        basic = builder.basic;
        labelKey = builder.labelKey;
    }

    /**
     * Reads the value of the parameter.
     *
     * @param configuration The configuration of the object holding the member (never {@code null}).
     * @return The value, or the default when the member is missing ({@code null} for an optional parameter without
     *         default); a {@link Configuration} for a nested object, the same instance as
     *         {@link Configuration#getObject(String)}; an unmodifiable {@link List} for a list; an unmodifiable
     *         {@link Map} in file order for a map.
     * @throws IllegalArgumentException If the configuration is {@code null}.
     * @throws DefinitionException If the member is required and missing, of the wrong type or invalid.
     */
    public T read(Configuration configuration)
    {
        final JsonValue value = member(configuration);
        T result = defaultValue;
        if (value != null)
        {
            result = convert(configuration, value, name);
        }
        return result;
    }

    /**
     * Reads the value of an {@link Type#INTEGER} or {@link Type#COLOR} parameter, without boxing.
     *
     * @param configuration The configuration of the object holding the member (never {@code null}).
     * @return The value, or the default when the member is missing.
     * @throws IllegalArgumentException If the configuration is {@code null}.
     * @throws IllegalStateException If the type is another one.
     * @throws DefinitionException If the member is required and missing, of the wrong type or invalid.
     */
    public int readInt(Configuration configuration)
    {
        checkPrimitive(type == Type.INTEGER || type == Type.COLOR);
        final JsonValue value = member(configuration);
        final int result;
        if (value == null)
        {
            result = ((Number) defaultValue).intValue();
        }
        else if (type == Type.COLOR)
        {
            result = toColor(configuration, value, name);
        }
        else
        {
            result = configuration.toInt(value, name);
            checkRange(configuration, value, result, name);
        }
        return result;
    }

    /**
     * Reads the value of a {@link Type#LONG} parameter, without boxing.
     *
     * @param configuration The configuration of the object holding the member (never {@code null}).
     * @return The value, or the default when the member is missing.
     * @throws IllegalArgumentException If the configuration is {@code null}.
     * @throws IllegalStateException If the type is another one.
     * @throws DefinitionException If the member is required and missing, of the wrong type or invalid.
     */
    public long readLong(Configuration configuration)
    {
        checkPrimitive(type == Type.LONG);
        final JsonValue value = member(configuration);
        final long result;
        if (value == null)
        {
            result = ((Number) defaultValue).longValue();
        }
        else
        {
            result = configuration.toLong(value, name);
            checkRange(configuration, value, result, name);
        }
        return result;
    }

    /**
     * Reads the value of a {@link Type#REAL} parameter, without boxing.
     *
     * @param configuration The configuration of the object holding the member (never {@code null}).
     * @return The value, or the default when the member is missing.
     * @throws IllegalArgumentException If the configuration is {@code null}.
     * @throws IllegalStateException If the type is another one.
     * @throws DefinitionException If the member is required and missing, of the wrong type or invalid.
     */
    public double readDouble(Configuration configuration)
    {
        checkPrimitive(type == Type.REAL);
        final JsonValue value = member(configuration);
        final double result;
        if (value == null)
        {
            result = ((Number) defaultValue).doubleValue();
        }
        else
        {
            result = configuration.toDouble(value, name);
            checkRange(configuration, value, result, name);
        }
        return result;
    }

    /**
     * Reads the value of a {@link Type#BOOLEAN} parameter, without boxing.
     *
     * @param configuration The configuration of the object holding the member (never {@code null}).
     * @return The value, or the default when the member is missing.
     * @throws IllegalArgumentException If the configuration is {@code null}.
     * @throws IllegalStateException If the type is another one.
     * @throws DefinitionException If the member is required and missing, or not a boolean.
     */
    public boolean readBoolean(Configuration configuration)
    {
        checkPrimitive(type == Type.BOOLEAN);
        final JsonValue value = member(configuration);
        final boolean result;
        if (value == null)
        {
            result = ((Boolean) defaultValue).booleanValue();
        }
        else
        {
            result = configuration.toBoolean(value, name);
        }
        return result;
    }

    /**
     * Returns the name.
     *
     * @return The member name, unique in its schema.
     */
    public String getName()
    {
        return name;
    }

    /**
     * Returns the type.
     *
     * @return The type.
     */
    public Type getType()
    {
        return type;
    }

    /**
     * Tells whether the parameter is required.
     *
     * @return {@code true} if a missing member is refused, {@code false} if it gives the default.
     */
    public boolean isRequired()
    {
        return required;
    }

    /**
     * Returns the default.
     *
     * @return The default, {@code null} for a required parameter or an optional one without default.
     */
    public T getDefault()
    {
        return defaultValue;
    }

    /**
     * Returns the unit of a number.
     *
     * @return The unit, {@link Unit#NONE} for another type or a number without unit; the unit of a list or a map of
     *         numbers is the one of its {@link #getElement()}.
     */
    public Unit getUnit()
    {
        return unit;
    }

    /**
     * Returns the inclusive minimum of a number.
     *
     * @return The minimum, of the value type ({@link Integer}, {@link Long} or {@link Double}), {@code null} if none.
     */
    public Number getMin()
    {
        return min;
    }

    /**
     * Returns the inclusive maximum of a number.
     *
     * @return The maximum, of the value type, {@code null} if none.
     */
    public Number getMax()
    {
        return max;
    }

    /**
     * Returns the step of a number: the increment an editor offers; a value between two steps is not refused.
     *
     * @return The step, of the value type, positive, {@code null} if none.
     */
    public Number getStep()
    {
        return step;
    }

    /**
     * Returns the values of a choice.
     *
     * @return The accepted values, in declaration order, unmodifiable; empty for another type.
     */
    public List<String> getChoices()
    {
        return choices;
    }

    /**
     * Returns the schema of a nested object.
     *
     * @return The schema of the members of the object, {@code null} for another type, or for a registered object
     *         ({@link Schema#registeredObject(String)}), whose schema the registry of its key gives.
     */
    public Schema getSchema()
    {
        return schema;
    }

    /**
     * Returns the element of a list or the value of a map: the type, unit, range, step, values and schema of each
     * element or entry value. It is required and has the name of the list or the map; the errors about an element name
     * the list, those about the value of an entry name its key.
     *
     * <p>
     * The element has its own value type: the wildcard is its declared type, whose description needs no type
     * argument.
     * </p>
     *
     * @return The element, {@code null} for another type.
     */
    @SuppressWarnings("java:S1452")
    public Parameter<?> getElement()
    {
        return element;
    }

    /**
     * Returns the key of a map: its type, {@link Type#TEXT} (any text), {@link Type#REGISTRY_ID} or
     * {@link Type#CHOICE} with its accepted keys ({@link #getChoices()} of the key). It is required, has the name of
     * the map and no description (ADR-0338).
     *
     * @return The key, {@code null} for another type.
     */
    public Parameter<String> getKey()
    {
        return key;
    }

    /**
     * Returns the description.
     *
     * @return The short English description, empty for the element of a list.
     */
    public String getDescription()
    {
        return description;
    }

    /**
     * Tells whether the parameter is basic.
     *
     * @return {@code true} if shown first, and alone on a small screen, by an editor.
     */
    public boolean isBasic()
    {
        return basic;
    }

    /**
     * Tells whether the parameter is player-editable.
     *
     * @return {@code true} if a game may let its players change the value (ADR-0335).
     */
    public boolean isPlayerEditable()
    {
        return labelKey != null;
    }

    /**
     * Returns the key of the label of a player-editable parameter.
     *
     * @return The key of the label in the strings files (ADR-0200), {@code null} if not player-editable.
     */
    public String getLabelKey()
    {
        return labelKey;
    }

    /**
     * Converts and checks a value of the parameter: a member, an element of a list or the value of an entry of a map.
     *
     * @param configuration The configuration of the object holding the value.
     * @param value The value.
     * @param member The name the errors give: the parameter name, or the key of an entry of a map.
     * @return The value read.
     * @throws DefinitionException If the value is of the wrong type or invalid.
     */
    T convert(Configuration configuration, JsonValue value, String member)
    {
        final T result = reader.read(configuration, value, member);
        if (type == Type.REAL)
        {
            checkRange(configuration, value, ((Number) result).doubleValue(), member);
        }
        else if (type.isNumber())
        {
            checkRange(configuration, value, ((Number) result).longValue(), member);
        }
        else if (type == Type.CHOICE)
        {
            checkChoice(configuration, value, (String) result, member);
        }
        return result;
    }

    /**
     * Reads a list whose element is this parameter.
     *
     * @param configuration The configuration of the object holding the list.
     * @param value The list value.
     * @param member The name the errors give: the parameter name, or the key of an entry of a map.
     * @return The elements, unmodifiable.
     * @throws DefinitionException If the value is not an array, or an element is of the wrong type or invalid.
     */
    List<T> readList(Configuration configuration, JsonValue value, String member)
    {
        final JsonArray array = configuration.toArray(value, member);
        final int count = array.size();
        final List<T> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++)
        {
            list.add(convert(configuration, array.get(i), member));
        }
        return Collections.unmodifiableList(list);
    }

    /**
     * Reads a map whose value is this parameter: each member of the object is an entry, marked as read.
     *
     * @param configuration The configuration of the object holding the map.
     * @param value The map value.
     * @param member The name the errors about the map give: the parameter name, or the key of an entry of a map.
     * @param keys The key of the map.
     * @return The entries, in file order, unmodifiable.
     * @throws DefinitionException If the value is not an object, a key is not of its kind, or a value is of the wrong
     *             type or invalid.
     */
    Map<String, T> readMap(Configuration configuration, JsonValue value, String member, Parameter<String> keys)
    {
        final Configuration entries = configuration.nested(value, member);
        final JsonObject object = entries.getJson();
        final int count = object.size();
        final Map<String, T> map = new LinkedHashMap<>();
        for (int i = 0; i < count; i++)
        {
            final String text = object.getKey(i);
            final JsonValue entry = entries.entry(i);
            keys.checkKey(entries, entry, text, isRegistered());
            map.put(text, convert(entries, entry, text));
        }
        return Collections.unmodifiableMap(map);
    }

    /**
     * Tells whether the parameter is a registered object: an object whose schema the registry of its key gives
     * ({@link Schema#registeredObject(String)}).
     *
     * @return {@code true} for a registered object.
     */
    boolean isRegistered()
    {
        return type == Type.OBJECT && schema == null;
    }

    /**
     * Closes the schemas of a nested object and of the element of a list.
     */
    void close()
    {
        if (schema != null)
        {
            schema.close();
        }
        if (element != null)
        {
            element.close();
        }
    }

    /**
     * Finds the member of the parameter and marks it as read.
     *
     * @param configuration The configuration of the object holding the member.
     * @return The value, {@code null} if missing and optional.
     * @throws IllegalArgumentException If the configuration is {@code null}.
     * @throws DefinitionException If the member is missing and required.
     */
    private JsonValue member(Configuration configuration)
    {
        if (configuration == null)
        {
            throw new IllegalArgumentException("Configuration must not be null");
        }
        return configuration.member(name, required);
    }

    /**
     * Checks that a primitive read suits the type.
     *
     * @param valid {@code true} if the read suits the type.
     * @throws IllegalStateException If the read does not suit the type.
     */
    private void checkPrimitive(boolean valid)
    {
        if (!valid)
        {
            throw new IllegalStateException(ERROR_PRIMITIVE + type + ' ' + name);
        }
    }

    /**
     * Checks a key of a map, this parameter being its key.
     *
     * @param entries The configuration of the map, for the error.
     * @param entry The value of the entry, for the error.
     * @param text The key.
     * @param registered {@code true} if the value is a registered object, the error then naming the key as its
     *            registry id.
     * @throws DefinitionException If the key is not of its kind.
     */
    private void checkKey(Configuration entries, JsonValue entry, String text, boolean registered)
    {
        String error = null;
        if (type == Type.REGISTRY_ID && !Registry.isValidId(text))
        {
            error = ERROR_KEY + text + EXPECTED_REGISTRY_ID;
        }
        else if (type == Type.CHOICE && !choices.contains(text))
        {
            error = ERROR_KEY + text + EXPECTED + String.join(VALUES_SEPARATOR, choices);
        }
        if (error != null && registered)
        {
            throw new DefinitionException(error, entry, text, null);
        }
        if (error != null)
        {
            throw entries.createError(entry, text, error);
        }
    }

    /**
     * Checks the range of an integer.
     *
     * @param configuration The configuration, for the error.
     * @param value The value, for the error.
     * @param number The integer.
     * @param member The name the error gives.
     * @throws DefinitionException If the integer is outside the range.
     */
    private void checkRange(Configuration configuration, JsonValue value, long number, String member)
    {
        if (min != null && number < min.longValue())
        {
            throw configuration.createError(value, member, ERROR_MIN + min + FOUND + number);
        }
        if (max != null && number > max.longValue())
        {
            throw configuration.createError(value, member, ERROR_MAX + max + FOUND + number);
        }
    }

    /**
     * Checks the range of a real number. The comparisons are those of {@code <} and {@code >}: {@code -0.0} is not
     * below {@code 0.0}.
     *
     * @param configuration The configuration, for the error.
     * @param value The value, for the error.
     * @param number The real number.
     * @param member The name the error gives.
     * @throws DefinitionException If the number is outside the range.
     */
    private void checkRange(Configuration configuration, JsonValue value, double number, String member)
    {
        if (min != null && number < min.doubleValue())
        {
            throw configuration.createError(value, member, ERROR_MIN + min + FOUND + number);
        }
        if (max != null && number > max.doubleValue())
        {
            throw configuration.createError(value, member, ERROR_MAX + max + FOUND + number);
        }
    }

    /**
     * Checks that a text is one of the values of the choice.
     *
     * @param configuration The configuration, for the error.
     * @param value The value, for the error.
     * @param text The text.
     * @param member The name the error gives.
     * @throws DefinitionException If the text is not one of the values.
     */
    private void checkChoice(Configuration configuration, JsonValue value, String text, String member)
    {
        if (!choices.contains(text))
        {
            throw configuration.createError(value,
                                            member,
                                            ERROR_CHOICE + text + EXPECTED + String.join(VALUES_SEPARATOR, choices));
        }
    }

    /**
     * Type of a parameter: what its JSON value is and what {@link Parameter#read(Configuration)} gives.
     *
     * @since 11.0.0
     */
    public enum Type
    {
        /** A JSON integer in the {@code int} range, read as an {@link Integer}. */
        INTEGER(true, false),
        /** A JSON integer, read as a {@link Long}. */
        LONG(true, false),
        /** A JSON number, an integer being converted, read as a {@link Double}. */
        REAL(true, false),
        /** A JSON boolean, read as a {@link Boolean}. */
        BOOLEAN(false, false),
        /** Any JSON string, read as a {@link String}. */
        TEXT(false, true),
        /** A JSON string among the values of the parameter, read as a {@link String}. */
        CHOICE(false, true),
        /** A JSON string naming a resource, read as a {@link String} and resolved by the caller. */
        RESOURCE_KEY(false, true),
        /** A JSON string {@code namespace:name} (REQ-DEF-003), read as a {@link String}. */
        REGISTRY_ID(false, true),
        /** A JSON string {@code #RRGGBB} or {@code #AARRGGBB}, read packed {@code 0xAARRGGBB} as an {@link Integer}. */
        COLOR(false, false),
        /**
         * A JSON object whose members are the parameters of another schema, read as its {@link Configuration}; or a
         * registered object, whose schema the registry of its key gives.
         */
        OBJECT(false, true),
        /** A JSON array of values of one type, read as an unmodifiable {@link List}. */
        LIST(false, true),
        /**
         * A JSON object whose keys are data, of one kind, and whose values are of one type, read as an unmodifiable
         * {@link Map} in file order (ADR-0338).
         */
        MAP(false, true);

        /** Whether the type is a number with a unit, a range and a step. */
        private final boolean number;
        /** Whether an optional parameter of the type may have no default. */
        private final boolean nullable;

        /**
         * Creates a type.
         *
         * @param number {@code true} for a number with a unit, a range and a step.
         * @param nullable {@code true} if an optional parameter of the type may have no default.
         */
        Type(boolean number, boolean nullable)
        {
            this.number = number;
            this.nullable = nullable;
        }

        /**
         * Tells whether the type is a number.
         *
         * @return {@code true} for a number with a unit, a range and a step.
         */
        boolean isNumber()
        {
            return number;
        }

        /**
         * Tells whether an optional parameter of the type may have no default.
         *
         * @return {@code true} if the default may be {@code null}.
         */
        boolean isNullable()
        {
            return nullable;
        }
    }
}
