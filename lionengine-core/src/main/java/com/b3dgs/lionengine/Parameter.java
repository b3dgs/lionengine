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
 * {@link #readBoolean(Configuration)}) give the same value as a primitive, and refuse a missing member without
 * default. A missing required member, a member of the wrong type, a value outside the range, not in the list of a
 * choice, or not of the form of a registry id or a color, is refused with a {@link DefinitionException} located at the
 * value (at the object for a missing member) and naming the parameter and the registry id, as {@link Configuration}
 * does (REQ-DEF-002). The member is marked as read, so that {@link Configuration#checkAllRead()} still refuses the
 * members no parameter read, except {@link Configuration#COMMENT}.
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
 * The same declaration writes the member ({@link #write(JsonWriter, Object)}) of a file a game keeps, and
 * {@link #readOr(Configuration, Object, Log)} reads it without losing the file for one bad member (ADR-0481).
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
    /** Error start: a primitive read of another type. */
    static final String ERROR_PRIMITIVE = "Primitive read of another type: ";
    /** Error start: a primitive read of a missing member without default. */
    static final String ERROR_NO_DEFAULT = "Missing member without default, test its presence first: ";

    /** Error start: a value that the parameter would refuse when read back. */
    static final String ERROR_WRITTEN = "Value refused by its parameter: ";
    /** Warning start: a value refused by a lenient read. */
    static final String WARNING_FALLBACK = "Value not read, fallback used: ";

    /** Error of a {@code null} configuration. */
    private static final String ERROR_CONFIGURATION = "Configuration must not be null";
    /** What the parameter is and its constraints. */
    private final Declaration<T> declaration;
    /** How an editor shows it. */
    private final Presentation presentation;
    /** Whether a missing member is refused. */
    private final boolean required;
    /** The default, {@code null} if none. */
    private final T defaultValue;

    /**
     * Creates a parameter from its declaration, which no longer changes.
     *
     * @param declaration What the parameter is and its constraints.
     * @param presentation How an editor shows it, {@link Presentation#NONE} for a part of another parameter.
     * @param required {@code true} if a missing member is refused.
     * @param defaultValue The default, {@code null} if none.
     */
    Parameter(Declaration<T> declaration, Presentation presentation, boolean required, T defaultValue)
    {
        this.declaration = declaration;
        this.presentation = presentation;
        this.required = required;
        this.defaultValue = defaultValue;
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
            result = convert(configuration, value, declaration.name);
        }
        return result;
    }

    /**
     * Reads the value of an {@link Type#INTEGER} or {@link Type#COLOR} parameter as a primitive.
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
        checkPrimitive(declaration.type == Type.INTEGER || declaration.type == Type.COLOR);
        return ((Number) readPresent(configuration)).intValue();
    }

    /**
     * Reads the value of a {@link Type#LONG} parameter as a primitive.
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
        checkPrimitive(declaration.type == Type.LONG);
        return ((Number) readPresent(configuration)).longValue();
    }

    /**
     * Reads the value of a {@link Type#REAL} parameter as a primitive.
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
        checkPrimitive(declaration.type == Type.REAL);
        return ((Number) readPresent(configuration)).doubleValue();
    }

    /**
     * Reads the value of a {@link Type#BOOLEAN} parameter as a primitive.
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
        checkPrimitive(declaration.type == Type.BOOLEAN);
        return ((Boolean) readPresent(configuration)).booleanValue();
    }

    /**
     * Reads the value of the parameter leniently, for a file that must not be lost for one bad member, such as the
     * settings of a player (ADR-0481): where {@link #read(Configuration)} throws a {@link DefinitionException}, this
     * gives a fallback and logs one warning.
     *
     * <p>
     * Kept: every member read without error, and the default of a missing optional member, with nothing logged.
     * Replaced by the fallback, whole: a member of the wrong type, a value the parameter refuses (outside its range,
     * not in its choices, too long...), a required member that is missing; one bad element of a list or a map, or an
     * object that is not one, replaces the member that holds it, not the rest of the file. Logged at
     * {@link LogLevel#WARNING}: the name of the parameter, with the {@link DefinitionException} that tells the source,
     * the line, the column, the path and the reason.
     * </p>
     *
     * <p>
     * A member that no parameter reads, written by a later version of the game for example, is ignored as long as the
     * game does not call {@link Configuration#checkAllRead()}, which refuses the file for it: a lenient reader does not
     * call it. The members of a nested object are read leniently through their own parameters.
     * </p>
     *
     * @param configuration The configuration of the object holding the member (never {@code null}).
     * @param fallback The value given when the member is refused, not checked; may be {@code null}.
     * @param log The log, receiving the warning (never {@code null}).
     * @return The value read, the default, or the fallback.
     * @throws IllegalArgumentException If the configuration or the log is {@code null}.
     */
    public T readOr(Configuration configuration, T fallback, Log log)
    {
        if (log == null)
        {
            throw new IllegalArgumentException("Log must not be null");
        }
        T result;
        try
        {
            result = read(configuration);
        }
        catch (final DefinitionException exception)
        {
            log.log(LogLevel.WARNING, WARNING_FALLBACK + declaration.name, exception);
            result = fallback;
        }
        return result;
    }

    /**
     * Writes the member of the parameter in the innermost open object of a writer: its name and a value that
     * {@link #read(Configuration)} reads back equal, so that a game names and bounds each value of its file once
     * (ADR-0481).
     *
     * <p>
     * A real number stays a real number ({@code 1.0}); a color is written {@code #RRGGBB} when opaque, else
     * {@code #AARRGGBB}; a range whose two numbers are the same is written as one number; an object is written as it
     * was read, its comment included. The value is checked as when read, but for the other member it may not be below
     * ({@link #getNotBelow()}) or must have as many elements as ({@link #getSameCount()}), which this call does not
     * know. The default is written as any value. Allocates: for a save, not for a frame.
     * </p>
     *
     * @param writer The writer, in an object whose member it writes (never {@code null}).
     * @param value The value; {@code null} for an optional parameter without default writes nothing, as its absence
     *            reads back.
     * @throws IllegalArgumentException If the writer is {@code null}, or the value is {@code null} for another
     *             parameter, or is one that the read would refuse, or holds a number that is not finite; nothing is
     *             written.
     * @throws IllegalStateException If the writer is not in an object, waits for a value, already has the member, or
     *             its document would exceed a limit.
     */
    public void write(JsonWriter writer, T value)
    {
        if (writer == null)
        {
            throw new IllegalArgumentException("Writer must not be null");
        }
        if (value != null || required || defaultValue != null)
        {
            final JsonValue json = ValueWriters.toJson(this, value);
            checkWritten(json);
            writer.name(declaration.name).value(json);
        }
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
        return configuration.getJson().has(declaration.name);
    }

    /**
     * Returns the name.
     *
     * @return The member name, unique in its schema.
     */
    public String getName()
    {
        return declaration.name;
    }

    /**
     * Returns the type.
     *
     * @return The type.
     */
    public Type getType()
    {
        return declaration.type;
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
        return declaration.unit;
    }

    /**
     * Returns the inclusive minimum of a number.
     *
     * @return The minimum, of the value type ({@link Integer}, {@link Long} or {@link Double}), {@code null} if none.
     */
    public Number getMin()
    {
        return declaration.min;
    }

    /**
     * Returns the inclusive maximum of a number.
     *
     * @return The maximum, of the value type, {@code null} if none.
     */
    public Number getMax()
    {
        return declaration.max;
    }

    /**
     * Returns the step of a number: the increment an editor offers; a value between two steps is not refused.
     *
     * @return The step, of the value type, positive, {@code null} if none.
     */
    public Number getStep()
    {
        return declaration.step;
    }

    /**
     * Returns the values of a choice.
     *
     * @return The accepted values, in declaration order, unmodifiable; empty for another type.
     */
    public List<String> getChoices()
    {
        return declaration.choices;
    }

    /**
     * Returns the schema of a nested object.
     *
     * @return The schema of the members of the object, {@code null} for another type, or for a registered object
     *         ({@link Schema#registeredObject(String)}), whose schema the registry of its key gives.
     */
    public Schema getSchema()
    {
        return declaration.schema;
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
        return declaration.element;
    }

    /**
     * Returns the key of a map: its type, {@link Type#TEXT} (any text), {@link Type#REGISTRY_ID}, {@link Type#CHOICE}
     * with its accepted keys ({@link #getChoices()} of the key) or {@link Type#COLOR} (ADR-0339). It is required, has
     * the name of the map and no description (ADR-0338).
     *
     * @return The key, {@code null} for another type.
     */
    public Parameter<String> getKey()
    {
        return declaration.key;
    }

    /**
     * Returns the minimum count of a list (ADR-0339).
     *
     * @return The minimum count, {@code 0} if none or for another type.
     */
    public int getMinCount()
    {
        return declaration.minCount;
    }

    /**
     * Returns the maximum count of a list (ADR-0339).
     *
     * @return The maximum count, {@link Integer#MAX_VALUE} if none or for another type.
     */
    public int getMaxCount()
    {
        return declaration.maxCount;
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
        return declaration.sameCount;
    }

    /**
     * Returns the number member of the same object this number is no less than (ADR-0339).
     *
     * @return The other number, {@code null} if none.
     */
    public Parameter<T> getNotBelow()
    {
        return declaration.notBelow;
    }

    /**
     * Tells whether a color is opaque only (ADR-0339).
     *
     * @return {@code true} if only {@code #RRGGBB} is accepted.
     */
    public boolean isOpaque()
    {
        return declaration.opaque;
    }

    /**
     * Tells whether the member named {@link Configuration#COMMENT} of a map is a comment, skipped (ADR-0339).
     *
     * @return {@code true} if skipped, {@code false} if it is an entry, as by default (ADR-0338).
     */
    public boolean isCommentSkipped()
    {
        return declaration.commentSkipped;
    }

    /**
     * Tells whether the errors about the members of a nested object name them with their path, such as
     * {@code size.start} (ADR-0339).
     *
     * @return {@code true} if named with their path, {@code false} if named alone.
     */
    public boolean hasDottedNames()
    {
        return declaration.dotted;
    }

    /**
     * Returns the minimum length of a text, a resource key or a registry id, in characters (Unicode code points)
     * (ADR-0340).
     *
     * @return The minimum length, {@code 0} if none or for another type.
     */
    public int getMinLength()
    {
        return declaration.length.min();
    }

    /**
     * Returns the maximum length of a text, a resource key or a registry id, in characters (Unicode code points)
     * (ADR-0340).
     *
     * @return The maximum length, {@link Integer#MAX_VALUE} if none or for another type.
     */
    public int getMaxLength()
    {
        return declaration.length.max();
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
        return declaration.forms;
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
        return UnionForms.formOf(declaration.forms, value);
    }

    /**
     * Returns the description.
     *
     * @return The short English description, empty for the element of a list.
     */
    public String getDescription()
    {
        return presentation.description();
    }

    /**
     * Tells whether the parameter is basic.
     *
     * @return {@code true} if shown first, and alone on a small screen, by an editor.
     */
    public boolean isBasic()
    {
        return presentation.basic();
    }

    /**
     * Tells whether the parameter is player-editable.
     *
     * @return {@code true} if a game may let its players change the value (ADR-0335).
     */
    public boolean isPlayerEditable()
    {
        return presentation.labelKey() != null;
    }

    /**
     * Returns the key of the label of a player-editable parameter.
     *
     * @return The key of the label in the strings files (ADR-0200), {@code null} if not player-editable.
     */
    public String getLabelKey()
    {
        return presentation.labelKey();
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
        final T result = convertAlone(configuration, value, member);
        if (declaration.notBelow != null)
        {
            ValueChecks.checkNotBelow(this, configuration, value, (Number) result);
        }
        return result;
    }

    /**
     * Converts and checks a value of the parameter by itself, without the number member it may not be below.
     *
     * @param configuration The configuration of the object holding the value.
     * @param value The value.
     * @param member The name the errors give: the parameter name, or the key of an entry of a map.
     * @return The value read.
     * @throws DefinitionException If the value is of the wrong type or invalid.
     */
    T convertAlone(Configuration configuration, JsonValue value, String member)
    {
        final T result = declaration.reader.read(configuration, value, member);
        ValueChecks.check(this, configuration, value, result, member);
        return result;
    }

    /**
     * Tells whether the parameter is a registered object: an object whose schema the registry of its key gives
     * ({@link Schema#registeredObject(String)}).
     *
     * @return {@code true} for a registered object.
     */
    boolean isRegistered()
    {
        return declaration.isRegistered();
    }

    /**
     * Closes the schemas of a nested object and of the element of a list.
     */
    void close()
    {
        if (declaration.schema != null)
        {
            declaration.schema.close();
        }
        if (declaration.element != null)
        {
            declaration.element.close();
        }
        final int count = declaration.forms.size();
        for (int i = 0; i < count; i++)
        {
            declaration.forms.get(i).close();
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
        return configuration.member(declaration.name, required);
    }

    /**
     * Checks that a value to write would be read back.
     *
     * @param json The value.
     * @throws IllegalArgumentException If the read would refuse it.
     */
    private void checkWritten(JsonValue json)
    {
        try
        {
            convertAlone(new Configuration(ValueWriters.createObject()), json, declaration.name);
        }
        catch (final DefinitionException exception)
        {
            throw new IllegalArgumentException(ERROR_WRITTEN + declaration.name, exception);
        }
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
            throw new IllegalStateException(ERROR_PRIMITIVE + declaration.type + ' ' + declaration.name);
        }
    }

    /**
     * Reads the value for a primitive read, which has no form for the absence of a value.
     *
     * @param configuration The configuration of the object holding the member.
     * @return The value, or the default when the member is missing (never {@code null}).
     * @throws IllegalArgumentException If the configuration is {@code null}.
     * @throws IllegalStateException If the member is missing and the parameter has no default.
     * @throws DefinitionException If the member is required and missing, of the wrong type or invalid.
     */
    private T readPresent(Configuration configuration)
    {
        final T result = read(configuration);
        if (result == null)
        {
            throw new IllegalStateException(ERROR_NO_DEFAULT + declaration.name);
        }
        return result;
    }

    /**
     * Type of a parameter: what its JSON value is and what {@link Parameter#read(Configuration)} gives.
     *
     * @since 11.0.0
     */
    public enum Type
    {
        /** A JSON integer in the {@code int} range, read as an {@link Integer}. */
        INTEGER(true),
        /** A JSON integer, read as a {@link Long}. */
        LONG(true),
        /** A JSON number, an integer being converted, read as a {@link Double}. */
        REAL(true),
        /** A JSON boolean, read as a {@link Boolean}. */
        BOOLEAN(false),
        /** Any JSON string, read as a {@link String}. */
        TEXT(false),
        /** A JSON string among the values of the parameter, read as a {@link String}. */
        CHOICE(false),
        /** A JSON string naming a resource, read as a {@link String} and resolved by the caller. */
        RESOURCE_KEY(false),
        /** A JSON string {@code namespace:name} (REQ-DEF-003), read as a {@link String}. */
        REGISTRY_ID(false),
        /** A JSON string {@code #RRGGBB} or {@code #AARRGGBB}, read packed {@code 0xAARRGGBB} as an {@link Integer}. */
        COLOR(false),
        /**
         * A JSON object whose members are the parameters of another schema, read as its {@link Configuration}; or a
         * registered object, whose schema the registry of its key gives.
         */
        OBJECT(false),
        /** A JSON array of values of one type, read as an unmodifiable {@link List}. */
        LIST(false),
        /**
         * A JSON object whose keys are data, of one kind, and whose values are of one type, read as an unmodifiable
         * {@link Map} in file order (ADR-0338).
         */
        MAP(false),
        /**
         * A JSON number, or an array of two numbers {@code [min, max]} with {@code min <= max}, read as an unmodifiable
         * {@link List} of the minimum and the maximum, a number giving it twice; the unit, range and step of its
         * {@link Parameter#getElement()} apply to both (ADR-0339).
         */
        RANGE(false),
        /**
         * A JSON value of one of the forms of the parameter ({@link Parameter#getForms()}), each a parameter of another
         * type told apart by the JSON kind of the value, read by its form; {@link Parameter#formOf(Object)} tells the
         * form of a value read (ADR-0340).
         */
        UNION(false),
        /**
         * Any JSON value (an object, an array, a number, a boolean, a text or {@code null}), read as the
         * {@link JsonValue} written, with no constraint on its content; the members of an object or an array value are
         * not checked by {@link Configuration#checkAllRead()}, the parameter reading the value whole. No default
         * (ADR-0346).
         */
        VALUE(false);

        /** Whether the type is a number with a unit, a range and a step. */
        private final boolean number;

        /**
         * Creates a type.
         *
         * @param number {@code true} for a number with a unit, a range and a step.
         */
        Type(boolean number)
        {
            this.number = number;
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
    }
}
