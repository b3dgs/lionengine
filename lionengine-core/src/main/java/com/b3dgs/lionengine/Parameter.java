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
 * A map (ADR-0338) is a JSON object whose keys are data, of one kind ({@link #getKey()}): free text, registry ids, one
 * of a list, or colors (ADR-0339). Every entry has the value type of {@link #getElement()}; every member of the object
 * is an entry, a member named {@link Configuration#COMMENT} included unless the map skips it. A key not of its kind and
 * an invalid value are refused at the value of the entry, naming its key as the parameter. The value of a map keyed by
 * registry ids may be a registered object ({@link Schema#registeredObject(String)}): the parameter object of its key,
 * whose schema is the one the
 * registry of the format gives for that id; an invalid key is then refused naming it as the registry id, as a
 * {@link Registry} refuses it.
 * </p>
 *
 * <p>
 * Constraints of ADR-0339: a list may declare its count ({@link #getMinCount()}, {@link #getMaxCount()}) and the
 * count of another list member of the same object ({@link #getSameCount()}); a number may be no less than another
 * number member of the same object ({@link #getNotBelow()}); a number or a range ({@link Type#RANGE}) is a number or
 * two numbers {@code [min, max]}; a color may be opaque only ({@link #isOpaque()}); a map may skip its
 * {@link Configuration#COMMENT} member ({@link #isCommentSkipped()}) and be keyed by colors; a nested object may name
 * its members with their path in the errors ({@link #hasDottedNames()}); an optional parameter may have no default, its
 * absence told by {@link #isPresent(Configuration)}. Each is refused at the value it concerns, naming its parameter.
 * </p>
 *
 * <p>
 * Types and constraints of ADR-0340: a union ({@link Type#UNION}) is a value of one of its forms
 * ({@link #getForms()}), told apart by the JSON kind of the value, its form told by {@link #formOf(Object)}; a text, a
 * resource key or a registry id may declare a minimum and a maximum length ({@link #getMinLength()},
 * {@link #getMaxLength()}), in characters.
 * </p>
 *
 * <p>
 * A free value ({@link Type#VALUE}, ADR-0346) is any JSON value, read as the {@link JsonValue} written, with no
 * constraint on its content; it counts as read, its own members, if any, being data of the value.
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
    /** Error start: a key of a map given twice in two forms. */
    static final String ERROR_KEY_TWICE = "Key given twice: ";
    /** Error start: a color with alpha where an opaque one is expected. */
    static final String ERROR_OPAQUE = "Invalid color, expected #RRGGBB: ";
    /** Error start: a list of fewer elements than its minimum count. */
    static final String ERROR_MIN_COUNT = "Fewer elements than ";
    /** Error start: a list of more elements than its maximum count. */
    static final String ERROR_MAX_COUNT = "More elements than ";
    /** Error start: a list of another count than its other list. */
    static final String ERROR_SAME_COUNT = "Not as many elements as ";
    /** Error start: a number below another member. */
    static final String ERROR_NOT_BELOW = "Below the value of ";
    /** Error start: a range that is not a number nor two numbers. */
    static final String ERROR_RANGE = "Expected a number or an array of two numbers [min, max], found ";
    /** Error start: a range whose minimum is above its maximum. */
    static final String ERROR_RANGE_ORDER = "Minimum above the maximum: ";
    /** Error start: a primitive read of a missing member without default. */
    static final String ERROR_NO_DEFAULT = "Missing member without default, test its presence first: ";
    /** Error start: a text shorter than its minimum length. */
    static final String ERROR_MIN_LENGTH = "Shorter than the minimum length ";
    /** Error start: a text longer than its maximum length. */
    static final String ERROR_MAX_LENGTH = "Longer than the maximum length ";

    /** Error of a {@code null} configuration. */
    private static final String ERROR_CONFIGURATION = "Configuration must not be null";
    /** Middle of the error of a choice. */
    private static final String EXPECTED = ", expected one of ";
    /** End of the error of a key that is not a registry id. */
    private static final String EXPECTED_REGISTRY_ID = ", expected a registry id namespace:name";
    /** End of the error of a key that is not a color. */
    private static final String EXPECTED_COLOR = ", expected a color #RRGGBB or #AARRGGBB";
    /** End of the error of a range that is an array of another size. */
    private static final String ELEMENTS = " elements";
    /** Separator of the values of a choice and of a range in an error. */
    private static final String VALUES_SEPARATOR = ", ";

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
    /** The minimum count of a list. */
    private final int minCount;
    /** The maximum count of a list, {@link Integer#MAX_VALUE} if none. */
    private final int maxCount;
    /** The list member of the same object of the same count, {@code null} if none. */
    private final Parameter<?> sameCount;
    /** The number member of the same object this one is no less than, {@code null} if none. */
    private final Parameter<T> notBelow;
    /** Whether a color is opaque only. */
    private final boolean opaque;
    /** Whether the comment member of a map is a comment. */
    private final boolean commentSkipped;
    /** Whether the members of a nested object are named with their path in the errors. */
    private final boolean dotted;
    /** The length bounds of a text, in characters. */
    private final LengthRange length;
    /** The forms of a union, empty for another type. */
    private final List<Parameter<?>> forms;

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
        minCount = builder.minCount;
        maxCount = builder.maxCount;
        sameCount = builder.sameCount;
        notBelow = builder.notBelow;
        opaque = builder.opaque;
        commentSkipped = builder.commentSkipped;
        dotted = builder.dotted;
        length = builder.length;
        forms = builder.forms;
    }

    /**
     * Reads the value of the parameter.
     *
     * @param configuration The configuration of the object holding the member (never {@code null}).
     * @return The value, or the default when the member is missing ({@code null} for an optional parameter without
     *         default); a {@link Configuration} for a nested object, the same instance as
     *         {@link Configuration#getObject(String)}; an unmodifiable {@link List} for a list; an unmodifiable
     *         {@link Map} in file order for a map; the {@link JsonValue} written for a free value, {@link JsonNull} for
     *         a written {@code null}.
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
     * @throws IllegalStateException If the type is another one, or the member is missing and the parameter has no
     *             default.
     * @throws DefinitionException If the member is required and missing, of the wrong type or invalid.
     */
    public int readInt(Configuration configuration)
    {
        checkPrimitive(type == Type.INTEGER || type == Type.COLOR);
        final JsonValue value = member(configuration);
        final int result;
        if (value == null)
        {
            result = ((Number) checkDefault()).intValue();
        }
        else if (type == Type.COLOR)
        {
            result = ColorText.toColor(configuration, value, name);
            ValueChecks.checkOpaque(this, configuration, value, name);
        }
        else
        {
            result = configuration.toInt(value, name);
            ValueChecks.checkRange(this, configuration, value, result, name);
            if (notBelow != null)
            {
                ValueChecks.checkNotBelow(this, configuration, value, Integer.valueOf(result));
            }
        }
        return result;
    }

    /**
     * Reads the value of a {@link Type#LONG} parameter, without boxing.
     *
     * @param configuration The configuration of the object holding the member (never {@code null}).
     * @return The value, or the default when the member is missing.
     * @throws IllegalArgumentException If the configuration is {@code null}.
     * @throws IllegalStateException If the type is another one, or the member is missing and the parameter has no
     *             default.
     * @throws DefinitionException If the member is required and missing, of the wrong type or invalid.
     */
    public long readLong(Configuration configuration)
    {
        checkPrimitive(type == Type.LONG);
        final JsonValue value = member(configuration);
        final long result;
        if (value == null)
        {
            result = ((Number) checkDefault()).longValue();
        }
        else
        {
            result = configuration.toLong(value, name);
            ValueChecks.checkRange(this, configuration, value, result, name);
            if (notBelow != null)
            {
                ValueChecks.checkNotBelow(this, configuration, value, Long.valueOf(result));
            }
        }
        return result;
    }

    /**
     * Reads the value of a {@link Type#REAL} parameter, without boxing.
     *
     * @param configuration The configuration of the object holding the member (never {@code null}).
     * @return The value, or the default when the member is missing.
     * @throws IllegalArgumentException If the configuration is {@code null}.
     * @throws IllegalStateException If the type is another one, or the member is missing and the parameter has no
     *             default.
     * @throws DefinitionException If the member is required and missing, of the wrong type or invalid.
     */
    public double readDouble(Configuration configuration)
    {
        checkPrimitive(type == Type.REAL);
        final JsonValue value = member(configuration);
        final double result;
        if (value == null)
        {
            result = ((Number) checkDefault()).doubleValue();
        }
        else
        {
            result = configuration.toDouble(value, name);
            ValueChecks.checkRange(this, configuration, value, result, name);
            if (notBelow != null)
            {
                ValueChecks.checkNotBelow(this, configuration, value, Double.valueOf(result));
            }
        }
        return result;
    }

    /**
     * Reads the value of a {@link Type#BOOLEAN} parameter, without boxing.
     *
     * @param configuration The configuration of the object holding the member (never {@code null}).
     * @return The value, or the default when the member is missing.
     * @throws IllegalArgumentException If the configuration is {@code null}.
     * @throws IllegalStateException If the type is another one, or the member is missing and the parameter has no
     *             default.
     * @throws DefinitionException If the member is required and missing, or not a boolean.
     */
    public boolean readBoolean(Configuration configuration)
    {
        checkPrimitive(type == Type.BOOLEAN);
        final JsonValue value = member(configuration);
        final boolean result;
        if (value == null)
        {
            result = ((Boolean) checkDefault()).booleanValue();
        }
        else
        {
            result = configuration.toBoolean(value, name);
        }
        return result;
    }

    /**
     * Tells whether the member of the parameter is written in an object, for an optional parameter whose absence has a
     * meaning (ADR-0339). Marks nothing as read: read the member through the parameter afterwards.
     *
     * @param configuration The configuration of the object holding the member (never {@code null}).
     * @return {@code true} if the member is written, whatever its value.
     * @throws IllegalArgumentException If the configuration is {@code null}.
     */
    public boolean isPresent(Configuration configuration)
    {
        if (configuration == null)
        {
            throw new IllegalArgumentException(ERROR_CONFIGURATION);
        }
        return configuration.getJson().has(name);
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
     * Returns the minimum count of a list (ADR-0339).
     *
     * @return The minimum count, {@code 0} if none or for another type.
     */
    public int getMinCount()
    {
        return minCount;
    }

    /**
     * Returns the maximum count of a list (ADR-0339).
     *
     * @return The maximum count, {@link Integer#MAX_VALUE} if none or for another type.
     */
    public int getMaxCount()
    {
        return maxCount;
    }

    /**
     * Returns the list member of the same object this list has as many elements as (ADR-0339).
     *
     * <p>
     * The other list has its own value type: the wildcard is its declared type, whose description needs no type
     * argument.
     * </p>
     *
     * @return The other list, {@code null} if none.
     */
    @SuppressWarnings("java:S1452")
    public Parameter<?> getSameCount()
    {
        return sameCount;
    }

    /**
     * Returns the number member of the same object this number is no less than (ADR-0339).
     *
     * @return The other number, {@code null} if none.
     */
    public Parameter<T> getNotBelow()
    {
        return notBelow;
    }

    /**
     * Tells whether a color is opaque only (ADR-0339).
     *
     * @return {@code true} if only {@code #RRGGBB} is accepted.
     */
    public boolean isOpaque()
    {
        return opaque;
    }

    /**
     * Tells whether the member named {@link Configuration#COMMENT} of a map is a comment, skipped (ADR-0339).
     *
     * @return {@code true} if skipped, {@code false} if it is an entry, as by default (ADR-0338).
     */
    public boolean isCommentSkipped()
    {
        return commentSkipped;
    }

    /**
     * Tells whether the errors about the members of a nested object name them with their path, such as
     * {@code size.start} (ADR-0339).
     *
     * @return {@code true} if named with their path, {@code false} if named alone.
     */
    public boolean hasDottedNames()
    {
        return dotted;
    }

    /**
     * Returns the minimum length of a text, a resource key or a registry id, in characters (Unicode code points)
     * (ADR-0340).
     *
     * @return The minimum length, {@code 0} if none or for another type.
     */
    public int getMinLength()
    {
        return length.min();
    }

    /**
     * Returns the maximum length of a text, a resource key or a registry id, in characters (Unicode code points)
     * (ADR-0340).
     *
     * @return The maximum length, {@link Integer#MAX_VALUE} if none or for another type.
     */
    public int getMaxLength()
    {
        return length.max();
    }

    /**
     * Returns the forms of a union (ADR-0340): each a parameter of the name of the union, of its own type and
     * constraints, whose JSON kind (a number, a string, a boolean, an object, an array) no other form has.
     *
     * <p>
     * The forms have their own value types: the wildcard is the declared type of each, whose description needs no type
     * argument.
     * </p>
     *
     * @return The forms, in declaration order, unmodifiable; empty for another type.
     */
    @SuppressWarnings("java:S1452")
    public List<Parameter<?>> getForms()
    {
        return forms;
    }

    /**
     * Tells the form of a value read through this union (ADR-0340): the forms of a union are of distinct JSON kinds and
     * read as distinct Java types ({@link Integer} for an integer or a color, {@link Long}, {@link Double},
     * {@link Boolean}, {@link String} for the texts, {@link Configuration} for an object, {@link List} for a list or a
     * range, {@link Map} for a map), so the value tells it.
     *
     * @param value The value read through this parameter, or a value of a map or a list of this union; may be
     *            {@code null}.
     * @return The index of its form in {@link #getForms()}, {@code -1} for {@code null}, a value of no form, or a
     *         parameter that is not a union.
     */
    public int formOf(Object value)
    {
        return UnionForms.formOf(forms, value);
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
            ValueChecks.checkRange(this, configuration, value, ((Number) result).doubleValue(), member);
        }
        else if (type.isNumber())
        {
            ValueChecks.checkRange(this, configuration, value, ((Number) result).longValue(), member);
        }
        else if (type == Type.CHOICE)
        {
            ValueChecks.checkChoice(this, configuration, value, (String) result, member);
        }
        else if (type == Type.COLOR)
        {
            ValueChecks.checkOpaque(this, configuration, value, member);
        }
        else if (type == Type.LIST)
        {
            ValueChecks.checkCount(this, configuration, value, ((List<?>) result).size(), member);
        }
        else if (dotted)
        {
            ((Configuration) result).prefixMembers(configuration, member);
        }
        else if (result instanceof final String text)
        {
            ValueChecks.checkLength(this, configuration, value, text, member);
        }
        if (notBelow != null)
        {
            ValueChecks.checkNotBelow(this, configuration, value, (Number) result);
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
     * Reads a number or a range whose numbers are this parameter (ADR-0339).
     *
     * @param configuration The configuration of the object holding the range.
     * @param value The range value: a number, or an array of two numbers.
     * @param member The name the errors give: the parameter name, or the key of an entry of a map.
     * @return The minimum and the maximum, unmodifiable; a number gives it twice.
     * @throws DefinitionException If the value is not a number nor an array of two numbers, a number is invalid, or
     *             the minimum is above the maximum.
     */
    List<T> readRange(Configuration configuration, JsonValue value, String member)
    {
        final T low;
        final T high;
        if (value.getKind() == JsonValue.Kind.ARRAY)
        {
            final JsonArray array = value.asArray();
            if (array.size() != 2)
            {
                throw configuration.createError(value, member, ERROR_RANGE + array.size() + ELEMENTS);
            }
            low = convert(configuration, array.get(0), member);
            high = convert(configuration, array.get(1), member);
            if (ParameterBuilder.compare(type, (Number) low, (Number) high) > 0)
            {
                throw configuration.createError(value, member, ERROR_RANGE_ORDER + low + VALUES_SEPARATOR + high);
            }
        }
        else
        {
            low = convert(configuration, value, member);
            high = low;
        }
        return List.of(low, high);
    }

    /**
     * Reads a map whose value is this parameter: each member of the object is an entry, marked as read.
     *
     * @param configuration The configuration of the object holding the map.
     * @param value The map value.
     * @param member The name the errors about the map give: the parameter name, or the key of an entry of a map.
     * @param keys The key of the map.
     * @param skipComment {@code true} if a member named {@link Configuration#COMMENT} is a comment, not an entry.
     * @return The entries, in file order, unmodifiable; a color key written {@code #AARRGGBB} in upper case.
     * @throws DefinitionException If the value is not an object, a key is not of its kind or is a color given twice,
     *             or a value is of the wrong type or invalid.
     */
    Map<String, T> readMap(Configuration configuration,
                           JsonValue value,
                           String member,
                           Parameter<String> keys,
                           boolean skipComment)
    {
        final Configuration entries = configuration.nested(value, member);
        final JsonObject object = entries.getJson();
        final int count = object.size();
        final Map<String, T> map = new LinkedHashMap<>();
        final Set<String> seen = new HashSet<>();
        for (int i = 0; i < count; i++)
        {
            final String text = object.getKey(i);
            if (!skipComment || !Configuration.COMMENT.equals(text))
            {
                final JsonValue entry = entries.entry(i);
                final String read = keys.checkKey(entries, entry, text, isRegistered());
                if (!seen.add(read))
                {
                    throw entries.createError(entry, text, ERROR_KEY_TWICE + text);
                }
                map.put(read, convert(entries, entry, text));
            }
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
        final int count = forms.size();
        for (int i = 0; i < count; i++)
        {
            forms.get(i).close();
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
            throw new IllegalArgumentException(ERROR_CONFIGURATION);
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
     * @return The key read: as written, or a color written {@code #AARRGGBB} in upper case.
     * @throws DefinitionException If the key is not of its kind.
     */
    private String checkKey(Configuration entries, JsonValue entry, String text, boolean registered)
    {
        final String error = describeKeyError(text);
        if (error != null && registered)
        {
            throw new DefinitionException(error, entry, text, null);
        }
        if (error != null)
        {
            throw entries.createError(entry, text, error);
        }
        String read = text;
        if (type == Type.COLOR)
        {
            read = ColorText.toKey(text);
        }
        return read;
    }

    /**
     * Describes why a key of a map, this parameter being its key, is not of its kind.
     *
     * @param text The key.
     * @return The error description, {@code null} if the key is of its kind.
     */
    private String describeKeyError(String text)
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
        else if (type == Type.COLOR && !ColorText.isColor(text))
        {
            error = ERROR_KEY + text + EXPECTED_COLOR;
        }
        return error;
    }

    /**
     * Returns the default, for a primitive read of a missing member.
     *
     * @return The default.
     * @throws IllegalStateException If the parameter has no default.
     */
    private T checkDefault()
    {
        if (defaultValue == null)
        {
            throw new IllegalStateException(ERROR_NO_DEFAULT + name);
        }
        return defaultValue;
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
        MAP(false, true),
        /**
         * A JSON number, or an array of two numbers {@code [min, max]} with {@code min <= max}, read as an unmodifiable
         * {@link List} of the minimum and the maximum, a number giving it twice; the unit, range and step of its
         * {@link Parameter#getElement()} apply to both (ADR-0339).
         */
        RANGE(false, true),
        /**
         * A JSON value of one of the forms of the parameter ({@link Parameter#getForms()}), each a parameter of another
         * type told apart by the JSON kind of the value, read by its form; {@link Parameter#formOf(Object)} tells the
         * form of a value read (ADR-0340).
         */
        UNION(false, true),
        /**
         * Any JSON value (an object, an array, a number, a boolean, a text or {@code null}), read as the
         * {@link JsonValue} written, with no constraint on its content; the members of an object or an array value are
         * not checked by {@link Configuration#checkAllRead()}, the parameter reading the value whole. No default
         * (ADR-0346).
         */
        VALUE(false, true);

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
