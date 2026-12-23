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
 * Declaration of a {@link Parameter} in progress, started by a method of {@link Schema} named after its type
 * (ADR-0331, REQ-EDIT-002).
 *
 * <p>
 * The optional calls describe the parameter, in any order: {@link #description(String)} (required), the
 * {@link #unit(Unit)}, the range ({@link #min(Object)}, {@link #max(Object)}, inclusive) and the {@link #step(Object)}
 * of a number, and the flags {@link #basic()} and {@link #playerEditable(String)}. {@link #list()} turns the
 * declaration into the one of a list of values of this type, {@link #map(Parameter.Type, String...)} into the one of a
 * map whose values are of this type (ADR-0338), {@link #orRange()} into a number or a range of two numbers. Then
 * {@link #defaultValue(Object)} declares an optional parameter, {@link #optional()} an optional one without default, or
 * {@link #required()} a required one: each adds the parameter to its schema and ends the declaration.
 * </p>
 *
 * <p>
 * Constraints of ADR-0339: the count of a list ({@link #minCount(int)}, {@link #maxCount(int)}, and
 * {@link #sameCount(Parameter)}, the count of another list member of the same object), a number no less than another
 * number member of the same object ({@link #notBelow(Parameter)}), an opaque color ({@link #opaque()}), a map whose
 * {@link Configuration#COMMENT} member is a comment ({@link #skipComment()}), and a nested object whose members are
 * named with their path in the errors ({@link #dottedNames()}).
 * </p>
 *
 * <p>
 * Constraints of ADR-0340: the length of a text, a resource key or a registry id ({@link #minLength(int)},
 * {@link #maxLength(int)}); {@link #form()} ends the declaration of a form of a union, given to
 * {@link Schema#union(String, Parameter...)}.
 * </p>
 *
 * <p>
 * Only the declarations the documents state are checked here: the arguments and a range whose bounds are crossed. That
 * a range holds the default is checked by the completeness suite of the {@code core} test JAR (ADR-0331 decision 6).
 * Used at startup, on one thread.
 * </p>
 *
 * @param <T> The value type: {@link Integer} for {@link Parameter.Type#INTEGER} and {@link Parameter.Type#COLOR},
 *            {@link Long}, {@link Double}, {@link Boolean}, {@link String} for the texts, {@link Configuration} for a
 *            nested object, a {@link List} of the element type for a list, a {@link Map} of {@link String} keys to
 *            the value type for a map, {@link Object} for a union (the value type of its form), {@link JsonValue} for
 *            a free value.
 * @since 11.0.0
 */
public final class ParameterBuilder<T>
{
    /** Error start: a call after the end of the declaration. */
    static final String ERROR_DECLARED = "Parameter already declared: ";
    /** Error start: a unit, range or step for a type that is not a number. */
    static final String ERROR_NOT_NUMBER = "Unit, range and step are for a number, not ";
    /** Error start: a declaration without description. */
    static final String ERROR_DESCRIPTION = "Parameter without description: ";
    /** Error start: a minimum above the maximum. */
    static final String ERROR_RANGE = "Minimum above the maximum: ";
    /** Error start: an invalid default. */
    static final String ERROR_DEFAULT = "Invalid default of ";
    /** Error end: a {@code null} default. */
    static final String ERROR_NO_NULL = ": null, use optional()";
    /** Error start: a key kind of a map that is not text, registry id or choice, or its keys misplaced. */
    static final String ERROR_KEY_KIND = "Invalid key kind ";
    /** Error start: a registered object outside a map keyed by registry ids. */
    static final String ERROR_REGISTERED = "A registered object is the value of a map keyed by registry ids: ";
    /** Error start: a constraint declared on another type. */
    static final String ERROR_TYPE = "Constraint not of the type ";
    /** Error start: an invalid count of a list. */
    static final String ERROR_COUNT = "Invalid count of ";
    /** Error start: an invalid other member of a constraint. */
    static final String ERROR_OTHER = "Invalid other member of ";
    /** Error start: an invalid length of a text. */
    static final String ERROR_LENGTH = "Invalid length of ";
    /** Error start: a constraint between two members kept by an element of a list, a range or a map. */
    static final String ERROR_MEMBER_ONLY = "A constraint between members is for a member, not an element: ";

    /** Separator of the parts of an error. */
    private static final String SEPARATOR = ": ";

    /**
     * Checks and copies the values of a choice.
     *
     * @param values The values.
     * @return The values, immutable.
     * @throws IllegalArgumentException If the values are {@code null}, empty, contain {@code null} or a value twice.
     */
    static List<String> choices(String... values)
    {
        if (values == null || values.length == 0)
        {
            throw new IllegalArgumentException("A choice needs at least one value");
        }
        for (int i = 0; i < values.length; i++)
        {
            if (values[i] == null || indexOf(values, values[i]) < i)
            {
                throw new IllegalArgumentException("Null or repeated value of a choice: " + values[i]);
            }
        }
        return List.of(values);
    }

    /**
     * Returns the first index of a value.
     *
     * @param values The values.
     * @param value The value.
     * @return The first index of the value.
     */
    private static int indexOf(String[] values, String value)
    {
        int index = 0;
        while (!value.equals(values[index]))
        {
            index++;
        }
        return index;
    }

    /** The schema receiving the parameter. */
    private final Schema schema;
    /** What the parameter is and its constraints. */
    private final Declaration<T> declaration;
    /** How an editor shows it. */
    private Presentation presentation = Presentation.NONE;
    /** Whether the declaration ended. */
    private boolean declared;

    /**
     * Starts the declaration of a parameter of a type without values, schema or element.
     *
     * @param schema The schema receiving the parameter.
     * @param name The parameter name.
     * @param type The type.
     * @param reader The value reader of the type.
     * @throws IllegalArgumentException If the name is {@code null} or empty.
     */
    ParameterBuilder(Schema schema, String name, Parameter.Type type, ValueReader<T> reader)
    {
        this(schema, name, type, reader, List.of(), null, null);
    }

    /**
     * Starts the declaration of a parameter.
     *
     * @param schema The schema receiving the parameter.
     * @param name The parameter name.
     * @param type The type.
     * @param reader The value reader of the type.
     * @param values The values of a choice, empty for another type.
     * @param nested The schema of a nested object, {@code null} for another type.
     * @param element The element of a list or the value of a map, {@code null} for another type.
     * @throws IllegalArgumentException If the name is {@code null} or empty.
     */
    ParameterBuilder(Schema schema,
                     String name,
                     Parameter.Type type,
                     ValueReader<T> reader,
                     List<String> values,
                     Schema nested,
                     Parameter<?> element)
    {
        this(schema, new Declaration<>(name, type, reader, values, nested, element));
    }

    /**
     * Starts the declaration of a parameter.
     *
     * @param schema The schema receiving the parameter.
     * @param declaration What the parameter is, changed by the calls that follow.
     */
    ParameterBuilder(Schema schema, Declaration<T> declaration)
    {
        this.schema = schema;
        this.declaration = declaration;
    }

    /**
     * Gives the short English description of the parameter, shown by an editor; required before the end of the
     * declaration.
     *
     * @param text The description (never {@code null} or blank).
     * @return This builder.
     * @throws IllegalArgumentException If the description is {@code null} or blank.
     * @throws IllegalStateException If the declaration ended.
     */
    public ParameterBuilder<T> description(String text)
    {
        checkOpen();
        if (text == null || text.isBlank())
        {
            throw new IllegalArgumentException(ERROR_DESCRIPTION + declaration.name);
        }
        presentation = presentation.withDescription(text);
        return this;
    }

    /**
     * Gives the unit of a number, {@link Unit#NONE} by default. The value is read in this unit, never converted.
     *
     * @param numberUnit The unit (never {@code null}).
     * @return This builder.
     * @throws IllegalArgumentException If the unit is {@code null}.
     * @throws IllegalStateException If the declaration ended, or the type is not a number.
     */
    public ParameterBuilder<T> unit(Unit numberUnit)
    {
        checkNumber();
        if (numberUnit == null)
        {
            throw new IllegalArgumentException("Unit must not be null");
        }
        declaration.unit = numberUnit;
        return this;
    }

    /**
     * Gives the inclusive minimum of a number: a smaller value is refused when read.
     *
     * @param value The minimum (never {@code null}).
     * @return This builder.
     * @throws IllegalArgumentException If the minimum is {@code null} or above the maximum.
     * @throws IllegalStateException If the declaration ended, or the type is not a number.
     */
    public ParameterBuilder<T> min(T value)
    {
        final Number number = checkBound(value);
        checkRange(number, declaration.max);
        declaration.min = number;
        return this;
    }

    /**
     * Gives the inclusive maximum of a number: a larger value is refused when read.
     *
     * @param value The maximum (never {@code null}).
     * @return This builder.
     * @throws IllegalArgumentException If the maximum is {@code null} or below the minimum.
     * @throws IllegalStateException If the declaration ended, or the type is not a number.
     */
    public ParameterBuilder<T> max(T value)
    {
        final Number number = checkBound(value);
        checkRange(declaration.min, number);
        declaration.max = number;
        return this;
    }

    /**
     * Gives the step of a number: the increment an inspector, a slider or a stepper offers. A value between two steps
     * is not refused.
     *
     * @param value The step, positive (never {@code null}).
     * @return This builder.
     * @throws IllegalArgumentException If the step is {@code null}, zero or negative.
     * @throws IllegalStateException If the declaration ended, or the type is not a number.
     */
    public ParameterBuilder<T> step(T value)
    {
        checkNumber();
        final Number number = (Number) value;
        if (number == null || ValueChecks.compare(declaration.type, number, Integer.valueOf(0)) <= 0)
        {
            throw new IllegalArgumentException("Step must be positive: " + value);
        }
        declaration.step = number;
        return this;
    }

    /**
     * Flags the parameter as basic: shown first, and alone on a small screen, by an editor.
     *
     * @return This builder.
     * @throws IllegalStateException If the declaration ended.
     */
    public ParameterBuilder<T> basic()
    {
        checkOpen();
        presentation = presentation.asBasic();
        return this;
    }

    /**
     * Flags the parameter as player-editable: a value a game may let its players change (ADR-0335), shown with the
     * label of the strings files under a key (ADR-0200).
     *
     * @param key The key of the label in the strings files (never {@code null} or empty).
     * @return This builder.
     * @throws IllegalArgumentException If the key is {@code null} or empty.
     * @throws IllegalStateException If the declaration ended.
     */
    public ParameterBuilder<T> playerEditable(String key)
    {
        checkOpen();
        if (key == null || key.isEmpty())
        {
            throw new IllegalArgumentException("Label key of " + declaration.name + " must not be null or empty");
        }
        presentation = presentation.withLabelKey(key);
        return this;
    }

    /**
     * Gives the minimum count of a list (ADR-0339): a list of fewer elements is refused when read, located at the list.
     *
     * @param count The minimum count, zero or positive, not above the maximum count.
     * @return This builder.
     * @throws IllegalArgumentException If the count is negative or above the maximum count.
     * @throws IllegalStateException If the declaration ended, or this is not a list.
     */
    public ParameterBuilder<T> minCount(int count)
    {
        checkType(Parameter.Type.LIST);
        if (count < 0 || count > declaration.maxCount)
        {
            throw new IllegalArgumentException(ERROR_COUNT + declaration.name + SEPARATOR + count);
        }
        declaration.minCount = count;
        return this;
    }

    /**
     * Gives the maximum count of a list (ADR-0339): a list of more elements is refused when read, located at the list.
     * The same minimum and maximum give an exact count.
     *
     * @param count The maximum count, not below the minimum count.
     * @return This builder.
     * @throws IllegalArgumentException If the count is below the minimum count.
     * @throws IllegalStateException If the declaration ended, or this is not a list.
     */
    public ParameterBuilder<T> maxCount(int count)
    {
        checkType(Parameter.Type.LIST);
        if (count < declaration.minCount)
        {
            throw new IllegalArgumentException(ERROR_COUNT + declaration.name + SEPARATOR + count);
        }
        declaration.maxCount = count;
        return this;
    }

    /**
     * Declares that this list has as many elements as another list member of the same object, such as one duration
     * per frame (ADR-0339). When both are present, a list of another count is refused when this one is read, located
     * at this list and naming it.
     *
     * @param list The other list, a member of the same schema, declared before (never {@code null}).
     * @return This builder.
     * @throws IllegalArgumentException If the other is {@code null}, not a list, or not a member of the schema.
     * @throws IllegalStateException If the declaration ended, or this is not a list.
     */
    public ParameterBuilder<T> sameCount(Parameter<?> list)
    {
        checkType(Parameter.Type.LIST);
        if (list == null || list.getType() != Parameter.Type.LIST || !schema.contains(list))
        {
            throw new IllegalArgumentException(ERROR_OTHER + declaration.name);
        }
        declaration.sameCount = list;
        return this;
    }

    /**
     * Declares that this number is no less than another number member of the same object, such as a last frame not
     * before the first (ADR-0339). The other is its value when present, its default otherwise; a value below it is
     * refused when this one is read, located at this value and naming it.
     *
     * @param number The other number, of the same type, a member of the same schema, declared before (never
     *            {@code null}).
     * @return This builder.
     * @throws IllegalArgumentException If the other is {@code null}, of another type, or not a member of the schema.
     * @throws IllegalStateException If the declaration ended, or this is not a number.
     */
    public ParameterBuilder<T> notBelow(Parameter<T> number)
    {
        checkNumber();
        if (number == null || number.getType() != declaration.type || !schema.contains(number))
        {
            throw new IllegalArgumentException(ERROR_OTHER + declaration.name);
        }
        declaration.notBelow = number;
        return this;
    }

    /**
     * Gives the minimum length of a text, a resource key or a registry id, in characters (Unicode code points)
     * (ADR-0340): a shorter value is refused when read, located at the value; {@code 1} refuses an empty text. Given
     * before {@link #list()} or {@link #map(Parameter.Type, String...)}, it applies to each element or entry value.
     *
     * @param length The minimum length, zero or positive, not above the maximum length.
     * @return This builder.
     * @throws IllegalArgumentException If the length is negative or above the maximum length.
     * @throws IllegalStateException If the declaration ended, or this is not a text, a resource key or a registry id.
     */
    public ParameterBuilder<T> minLength(int length)
    {
        checkText();
        if (length < 0 || length > declaration.length.max())
        {
            throw new IllegalArgumentException(ERROR_LENGTH + declaration.name + SEPARATOR + length);
        }
        declaration.length = declaration.length.withMin(length);
        return this;
    }

    /**
     * Gives the maximum length of a text, a resource key or a registry id, in characters (Unicode code points)
     * (ADR-0340): a longer value is refused when read, located at the value. Given before {@link #list()} or
     * {@link #map(Parameter.Type, String...)}, it applies to each element or entry value.
     *
     * @param length The maximum length, positive, not below the minimum length.
     * @return This builder.
     * @throws IllegalArgumentException If the length is not positive or below the minimum length.
     * @throws IllegalStateException If the declaration ended, or this is not a text, a resource key or a registry id.
     */
    public ParameterBuilder<T> maxLength(int length)
    {
        checkText();
        if (length < 1 || length < declaration.length.min())
        {
            throw new IllegalArgumentException(ERROR_LENGTH + declaration.name + SEPARATOR + length);
        }
        declaration.length = declaration.length.withMax(length);
        return this;
    }

    /**
     * Declares a color opaque only (ADR-0339): {@code #RRGGBB}, read {@code 0xFFRRGGBB}; a {@code #AARRGGBB} is
     * refused when read.
     *
     * @return This builder.
     * @throws IllegalStateException If the declaration ended, or this is not a color.
     */
    public ParameterBuilder<T> opaque()
    {
        checkType(Parameter.Type.COLOR);
        declaration.opaque = true;
        return this;
    }

    /**
     * Declares that a member named {@link Configuration#COMMENT} of this map is a comment, skipped, not an entry
     * (ADR-0339). By default every member of a map is an entry (ADR-0338).
     *
     * @return This builder.
     * @throws IllegalStateException If the declaration ended, or this is not a map.
     */
    public ParameterBuilder<T> skipComment()
    {
        checkType(Parameter.Type.MAP);
        declaration.commentSkipped = true;
        return this;
    }

    /**
     * Declares that the errors about the members of this nested object name each with the name of the object and a
     * dot, such as {@code size.start} for the member {@code start} of the object {@code size}, after the prefix of the
     * object holding it if any (ADR-0339). By default an error names the member alone.
     *
     * @return This builder.
     * @throws IllegalStateException If the declaration ended, or this is not a nested object of a schema.
     */
    public ParameterBuilder<T> dottedNames()
    {
        checkType(Parameter.Type.OBJECT);
        if (declaration.schema == null)
        {
            throw new IllegalStateException(ERROR_REGISTERED + declaration.name);
        }
        declaration.dotted = true;
        return this;
    }

    /**
     * Turns the declaration of a number into the one of a number or a range (ADR-0339): a JSON number, or an array of
     * two numbers {@code [min, max]} with {@code min <= max}, read as an unmodifiable {@link List} of the minimum and
     * the maximum (a number {@code n} gives {@code [n, n]}). The unit, range and step declared so far apply to both
     * numbers; the description and the flags, given before or after, are those of the range. A value that is not a
     * number nor an array of two numbers, or a minimum above the maximum, is refused at the value; a number outside the
     * range at the number.
     *
     * @return The builder of the range, of the same name and schema; this builder ends.
     * @throws IllegalStateException If the declaration ended, or this is not a number.
     */
    public ParameterBuilder<List<T>> orRange()
    {
        checkNumber();
        final Parameter<T> item = end();
        return wrap(declareWrapper(Parameter.Type.RANGE, item, ValueReaders.range(item)));
    }

    /**
     * Turns the declaration into the one of a list of values of this type: a JSON array, read as an unmodifiable
     * {@link List}. The type, unit, range, step, values and schema declared so far become those of each element; the
     * description and the flags, given before or after, those of the list. Each element is checked when read, an error
     * located at the element.
     *
     * @return The builder of the list, of the same name and schema; this builder ends.
     * @throws IllegalStateException If the declaration ended, or this is a registered object.
     */
    public ParameterBuilder<List<T>> list()
    {
        checkOpen();
        if (declaration.isRegistered())
        {
            throw new IllegalStateException(ERROR_REGISTERED + declaration.name);
        }
        final Parameter<T> item = end();
        return wrap(declareWrapper(Parameter.Type.LIST, item, ValueReaders.list(item)));
    }

    /**
     * Turns the declaration into the one of a map whose values are of this type (ADR-0338): a JSON object whose keys
     * are data, read as an unmodifiable {@link Map} in file order. Every member of the object is an entry, a
     * member named {@link Configuration#COMMENT} included, unless {@link #skipComment()} is declared. The type, unit,
     * range, step, values and schema declared so far become those of the value of each entry; the description and the
     * flags, given before or after, those of the map. Each key is checked against its kind and each value when read, an
     * error located at the value of the entry and naming its key.
     *
     * @param keys The kind of the keys: {@link Parameter.Type#TEXT} (any text), {@link Parameter.Type#REGISTRY_ID}
     *            ({@code namespace:name}), {@link Parameter.Type#CHOICE} (one of the given keys) or
     *            {@link Parameter.Type#COLOR} ({@code #RRGGBB} or {@code #AARRGGBB}, the key read being the color
     *            written {@code #AARRGGBB} in upper case, so that a color given twice in two forms is refused,
     *            ADR-0339).
     * @param choices The accepted keys of a {@link Parameter.Type#CHOICE}, at least one, none {@code null} or
     *            repeated; none for the other kinds.
     * @return The builder of the map, of the same name and schema; this builder ends.
     * @throws IllegalArgumentException If the kind is not one of the four, the keys of a choice are missing,
     *             {@code null} or repeated, keys are given for another kind, or this is a registered object and the
     *             keys are not registry ids.
     * @throws IllegalStateException If the declaration ended.
     */
    public ParameterBuilder<Map<String, T>> map(Parameter.Type keys, String... choices)
    {
        checkOpen();
        if (declaration.isRegistered() && keys != Parameter.Type.REGISTRY_ID)
        {
            throw new IllegalArgumentException(ERROR_REGISTERED + declaration.name);
        }
        final Parameter<String> mapKey = createKey(keys, choices);
        final Parameter<T> item = end();
        final Declaration<Map<String, T>> map = declareWrapper(Parameter.Type.MAP, item, null);
        map.key = mapKey;
        map.reader = (configuration, value, member) -> ValueReaders.readMap(map, item, configuration, value, member);
        return wrap(map);
    }

    /**
     * Ends the declaration of a form of a union (ADR-0340): a parameter of the name of the union, not added to its
     * schema, given to {@link Schema#union(String, Parameter...)}. Its type, unit, range, step, length, values, count
     * and schema are those of the form; the union has the description and the flags. Reading the member through the
     * form reads it as that form only.
     *
     * @return The form.
     * @throws IllegalStateException If the declaration ended, this is a registered object, or it declares a constraint
     *             between members ({@link #sameCount(Parameter)}, {@link #notBelow(Parameter)}).
     */
    public Parameter<T> form()
    {
        checkOpen();
        if (declaration.isRegistered())
        {
            throw new IllegalStateException(ERROR_REGISTERED + declaration.name);
        }
        return end();
    }

    /**
     * Ends the declaration of an optional parameter: a missing member gives the default.
     *
     * <p>
     * An optional parameter without default is declared by {@link #optional()}, for every type: {@code null} is refused
     * here (ADR-0458). A nested object and a free value (ADR-0346) have no default. The default of a union is a value
     * of one of its forms other than an object (ADR-0340). A list or map default is kept as given: give an immutable
     * one, such as {@code List.of()} or {@code Map.of()}; the default of a list or a map of objects or of free values
     * is empty.
     * </p>
     *
     * @param value The default, in the unit of the parameter (never {@code null}).
     * @return The parameter, added to its schema.
     * @throws IllegalArgumentException If the default is {@code null} or invalid for the type, or the name is already
     *             declared in the schema.
     * @throws IllegalStateException If the declaration ended, has no description, the schema is closed, or this is a
     *             registered object (the value of a map only).
     */
    public Parameter<T> defaultValue(T value)
    {
        checkDefault(value);
        return declare(false, value);
    }

    /**
     * Ends the declaration of a required parameter: a missing member is refused when read.
     *
     * @return The parameter, added to its schema.
     * @throws IllegalArgumentException If the name is already declared in the schema.
     * @throws IllegalStateException If the declaration ended, has no description, the schema is closed, or this is a
     *             registered object (the value of a map only).
     */
    public Parameter<T> required()
    {
        return declare(true, null);
    }

    /**
     * Ends the declaration of an optional parameter without default, of any type (ADR-0339): a missing member gives
     * {@code null} with {@link Parameter#read(Configuration)}, and its absence is told by
     * {@link Parameter#isPresent(Configuration)}, such as a count derived from an image when absent. A primitive read
     * of a missing member then fails: test its presence first.
     *
     * @return The parameter, added to its schema.
     * @throws IllegalArgumentException If the name is already declared in the schema.
     * @throws IllegalStateException If the declaration ended, has no description, the schema is closed, or this is a
     *             registered object (the value of a map only).
     */
    public Parameter<T> optional()
    {
        return declare(false, null);
    }

    /**
     * Returns the name of the parameter.
     *
     * @return The name.
     */
    String getName()
    {
        return declaration.name;
    }

    /**
     * Ends the declaration.
     *
     * @param mandatory {@code true} for a required parameter.
     * @param value The default, {@code null} for none.
     * @return The parameter, added to its schema.
     * @throws IllegalArgumentException If the name is already declared in the schema.
     * @throws IllegalStateException If the declaration ended, has no description, the schema is closed, or this is a
     *             registered object.
     */
    private Parameter<T> declare(boolean mandatory, T value)
    {
        checkOpen();
        if (presentation.description().isEmpty())
        {
            throw new IllegalStateException(ERROR_DESCRIPTION + declaration.name);
        }
        if (declaration.isRegistered())
        {
            throw new IllegalStateException(ERROR_REGISTERED + declaration.name);
        }
        final Parameter<T> parameter = new Parameter<>(declaration, presentation, mandatory, value);
        schema.add(parameter);
        declared = true;
        return parameter;
    }

    /**
     * Checks a default for the type.
     *
     * @param value The default.
     * @throws IllegalArgumentException If the default is {@code null} or invalid for the type.
     */
    private void checkDefault(T value)
    {
        if (value == null)
        {
            throw new IllegalArgumentException(ERROR_DEFAULT + declaration.name + ERROR_NO_NULL);
        }
        final boolean valid;
        if (!hasDefault(declaration.type))
        {
            valid = false;
        }
        else if (declaration.type == Parameter.Type.UNION)
        {
            valid = UnionForms.formOf(declaration.forms, value) >= 0 && !(value instanceof Configuration);
        }
        else if (value instanceof final List<?> list && declaration.type == Parameter.Type.RANGE)
        {
            valid = isValidRange(list);
        }
        else if (value instanceof final List<?> list)
        {
            valid = isValidList(list);
        }
        else if (value instanceof final Map<?, ?> map)
        {
            valid = isValidMap(map);
        }
        else
        {
            valid = true;
        }
        if (!valid)
        {
            throw new IllegalArgumentException(ERROR_DEFAULT + declaration.name + SEPARATOR + value);
        }
    }

    /**
     * Tells whether a type has a default: a nested object and a free value have none.
     *
     * @param valueType The type.
     * @return {@code true} if a value of the type may be a default.
     */
    private static boolean hasDefault(Parameter.Type valueType)
    {
        return valueType != Parameter.Type.OBJECT && valueType != Parameter.Type.VALUE;
    }

    /**
     * Tells whether a list is a valid default of this list: no {@code null} element, and empty for a list of objects
     * or of free values.
     *
     * @param list The list.
     * @return {@code true} if valid.
     */
    private boolean isValidList(List<?> list)
    {
        boolean valid = list.isEmpty() || hasDefault(declaration.element.getType());
        final int count = list.size();
        for (int i = 0; valid && i < count; i++)
        {
            valid = list.get(i) != null;
        }
        return valid;
    }

    /**
     * Tells whether a list is a valid default of this range: two numbers, the first not above the second.
     *
     * @param list The list.
     * @return {@code true} if valid.
     */
    private boolean isValidRange(List<?> list)
    {
        return list.size() == 2
               && list.get(0) instanceof final Number low
               && list.get(1) instanceof final Number high
               && ValueChecks.compare(declaration.element.getType(), low, high) <= 0;
    }

    /**
     * Tells whether a map is a valid default of this map: no {@code null} key or value, and empty for a map of
     * objects or of free values.
     *
     * @param map The map.
     * @return {@code true} if valid.
     */
    private boolean isValidMap(Map<?, ?> map)
    {
        boolean valid = map.isEmpty() || hasDefault(declaration.element.getType());
        for (final Map.Entry<?, ?> entry : map.entrySet())
        {
            valid = valid && entry.getKey() != null && entry.getValue() != null;
        }
        return valid;
    }

    /**
     * Creates the key of a map.
     *
     * @param keys The kind of the keys.
     * @param choices The accepted keys of a choice.
     * @return The key, required, of the name of the map.
     * @throws IllegalArgumentException If the kind is not text, registry id or choice, or the keys are invalid.
     */
    private Parameter<String> createKey(Parameter.Type keys, String... choices)
    {
        final boolean free = keys == Parameter.Type.TEXT
                             || keys == Parameter.Type.REGISTRY_ID
                             || keys == Parameter.Type.COLOR;
        final boolean none = choices == null || choices.length == 0;
        final List<String> accepted;
        if (keys == Parameter.Type.CHOICE)
        {
            accepted = choices(choices);
        }
        else if (free && none)
        {
            accepted = List.of();
        }
        else
        {
            throw new IllegalArgumentException(ERROR_KEY_KIND + keys + SEPARATOR + declaration.name);
        }
        final Declaration<String> key = new Declaration<>(declaration.name,
                                                          keys,
                                                          Configuration::toText,
                                                          accepted,
                                                          null,
                                                          null);
        return new Parameter<>(key, Presentation.NONE, true, null);
    }

    /**
     * Ends this declaration as the element of a list or the value of a map: the element has no description and no
     * flag, those staying for the list or the map.
     *
     * @return The element.
     */
    private Parameter<T> end()
    {
        if (declaration.sameCount != null || declaration.notBelow != null)
        {
            throw new IllegalStateException(ERROR_MEMBER_ONLY + declaration.name);
        }
        declared = true;
        return new Parameter<>(declaration, Presentation.NONE, true, null);
    }

    /**
     * Starts the declaration of a list, a range or a map of the element ended by {@link #end()}.
     *
     * @param <C> The value type of the wrapper.
     * @param wrapper The type of the wrapper.
     * @param item The element.
     * @param reader The value reader of the wrapper, {@code null} when set afterwards.
     * @return The declaration.
     */
    private <C> Declaration<C> declareWrapper(Parameter.Type wrapper, Parameter<T> item, ValueReader<C> reader)
    {
        return new Declaration<>(declaration.name, wrapper, reader, List.of(), null, item);
    }

    /**
     * Gives the builder of a list, a range or a map of the element ended by {@link #end()}, with the description and
     * the flags given so far.
     *
     * @param <C> The value type of the wrapper.
     * @param wrapper The declaration of the wrapper.
     * @return The builder.
     */
    private <C> ParameterBuilder<C> wrap(Declaration<C> wrapper)
    {
        final ParameterBuilder<C> builder = new ParameterBuilder<>(schema, wrapper);
        builder.presentation = presentation;
        return builder;
    }

    /**
     * Checks a bound of a number.
     *
     * @param value The bound.
     * @return The bound, as a number.
     * @throws IllegalArgumentException If the bound is {@code null}.
     * @throws IllegalStateException If the declaration ended, or the type is not a number.
     */
    private Number checkBound(T value)
    {
        checkNumber();
        final Number number = (Number) value;
        if (number == null)
        {
            throw new IllegalArgumentException("Bound of " + declaration.name + " must not be null");
        }
        return number;
    }

    /**
     * Checks that a minimum is not above a maximum.
     *
     * @param low The minimum, {@code null} if none.
     * @param high The maximum, {@code null} if none.
     * @throws IllegalArgumentException If the minimum is above the maximum.
     */
    private void checkRange(Number low, Number high)
    {
        if (low != null && high != null && ValueChecks.compare(declaration.type, low, high) > 0)
        {
            throw new IllegalArgumentException(ERROR_RANGE + declaration.name);
        }
    }

    /**
     * Checks that the type is a number and the declaration open.
     *
     * @throws IllegalStateException If the declaration ended, or the type is not a number.
     */
    private void checkNumber()
    {
        checkOpen();
        if (!declaration.type.isNumber())
        {
            throw new IllegalStateException(ERROR_NOT_NUMBER + declaration.type + SEPARATOR + declaration.name);
        }
    }

    /**
     * Checks that the declaration is open and of a type of text: a text, a resource key or a registry id.
     *
     * @throws IllegalStateException If the declaration ended, or the type is another one.
     */
    private void checkText()
    {
        checkOpen();
        final Parameter.Type type = declaration.type;
        if (type != Parameter.Type.TEXT && type != Parameter.Type.RESOURCE_KEY && type != Parameter.Type.REGISTRY_ID)
        {
            throw new IllegalStateException(ERROR_TYPE + declaration.type + SEPARATOR + declaration.name);
        }
    }

    /**
     * Checks that the declaration is open and of a type.
     *
     * @param expected The expected type.
     * @throws IllegalStateException If the declaration ended, or the type is another one.
     */
    private void checkType(Parameter.Type expected)
    {
        checkOpen();
        if (declaration.type != expected)
        {
            throw new IllegalStateException(ERROR_TYPE + declaration.type + SEPARATOR + declaration.name);
        }
    }

    /**
     * Checks that the declaration did not end.
     *
     * @throws IllegalStateException If the declaration ended.
     */
    private void checkOpen()
    {
        if (declared)
        {
            throw new IllegalStateException(ERROR_DECLARED + declaration.name);
        }
    }
}
