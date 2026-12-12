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
package com.b3dgs.lionengine.edit;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.List;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.Parameter;

/**
 * The rule of a field of an inspector (ADR-0360): the place of one value in a document, from the object of the file or
 * of a trait down through members and items, each level with the parameter of the schema that describes it; the value
 * it reads there and the operation of a change of it (ADR-0354 decision 10, ADR-0356). The in-game inspector of
 * {@code edit-live} and the desktop inspector use this one rule, so the same gesture gives the same operations in both
 * editors and a journal of one applies like a journal of the other.
 *
 * <p>
 * Level {@code 0} is a member of the object of the file or of the trait; each next level is a member of a group
 * ({@code OBJECT} with a schema) or an item of a range ({@code 0} its minimum, {@code 1} its maximum) or of a list of
 * fixed count, or an element of a list of groups. The name of the row joins the names of the levels with a {@code .}:
 * {@code speed.min}, {@code size.start.max}, {@code gravity.1}; below an element of a list of groups
 * ({@link #element(int)}), the names start again from its members: {@code scale.near} for
 * {@code /perspective/1/scale/near} (ADR-0356). The desktop inspector also reaches the value of an entry of a map
 * ({@link #entry(String)}, its names starting again from its members as below an element) and the value of a union
 * read in one of its forms ({@link #form(int)}, the same place) (ADR-0362).
 * </p>
 *
 * <p>
 * {@link #read(JsonObject)} gives the value written in the document, a range written as one number giving it for
 * both items. {@link #write(JsonObject, Object)} gives the operation of a new value: a {@code replace} of its pointer
 * when the value is written; otherwise, at the first level not written, an {@code add} of that member holding the
 * levels below (a group with the one member, a range or a list of fixed count of the new item and the other items
 * at their defaults, an element of a list of groups missing at the end of its list with the one member); a range
 * written as one number is replaced by the array of its two items, the other item keeping that
 * number. {@link #change(JsonObject, Object)} gives the group of that one operation, labeled by the name of the
 * field. A real is written as given: an inspector rounds it first to the decimals of its step
 * ({@link #round(BigDecimal, BigDecimal)}).
 * </p>
 *
 * <p>
 * Immutable, and safe to share between threads; built once per field shown, a read allocates nothing, a write
 * allocates its operation (and the {@link JsonValue} of a level not written).
 * </p>
 *
 * @since 11.0.0
 */
public final class FieldPath
{
    /** Separator of the levels of the name. */
    private static final char DOT = '.';
    /** Separator of the tokens of a pointer. */
    private static final String SLASH = "/";
    /** Names of the items of a range. */
    private static final String[] RANGE_ITEMS =
    {
        "min", "max"
    };
    /** Source of the values read back. */
    private static final String SOURCE = "inspector";
    /** Error of an index out of a range or a list. */
    private static final String ERROR_INDEX = "Invalid index: ";
    /** Error of a level that is not of the expected type. */
    private static final String ERROR_TYPE = "Not a ";

    /**
     * Escapes a token of a JSON pointer (RFC 6901).
     *
     * @param token The token (never {@code null}).
     * @return The token with {@code ~} written {@code ~0} and {@code /} written {@code ~1}.
     * @since 11.0.0
     */
    public static String escape(String token)
    {
        return token.replace("~", "~0").replace(SLASH, "~1");
    }

    /**
     * Tells whether a type is a number.
     *
     * @param type The type.
     * @return {@code true} for an integer, a long or a real.
     * @since 11.0.0
     */
    public static boolean isNumber(Parameter.Type type)
    {
        return type == Parameter.Type.INTEGER || type == Parameter.Type.LONG || type == Parameter.Type.REAL;
    }

    /**
     * Rounds a real to the decimals of a step, half up: {@code 0.30000000000000004} with a step of {@code 0.1} gives
     * {@code 0.3}, {@code 2.5} with a step of {@code 1} gives {@code 3}, a step of {@code 5} or {@code 10} keeps no
     * decimal.
     *
     * @param value The real (never {@code null}).
     * @param step The step, positive (never {@code null}).
     * @return The real with at most the decimals of the step.
     * @since 11.0.0
     */
    public static BigDecimal round(BigDecimal value, BigDecimal step)
    {
        return value.setScale(Math.max(0, step.stripTrailingZeros().scale()), RoundingMode.HALF_UP);
    }

    /**
     * Tells whether a JSON value is a number.
     *
     * @param value The value, {@code null} if absent.
     * @return {@code true} for an integer or a real.
     */
    private static boolean isNumber(JsonValue value)
    {
        return value != null && (value.getKind() == JsonValue.Kind.LONG || value.getKind() == JsonValue.Kind.DOUBLE);
    }

    /**
     * Tells whether a container is written whole when an item is missing.
     *
     * @param container The parameter of the container.
     * @return {@code true} for a range and a list of fixed count; {@code false} for a group and a list of variable
     *         count, whose missing member or element is added alone.
     */
    private static boolean isWhole(Parameter<?> container)
    {
        final Parameter.Type type = container.getType();
        return type == Parameter.Type.RANGE
               || type == Parameter.Type.LIST && container.getMinCount() == container.getMaxCount();
    }

    /**
     * Tells whether a type is written as a JSON object whose members are reached by name.
     *
     * @param type The type.
     * @return {@code true} for a group and a map.
     */
    private static boolean isObject(Parameter.Type type)
    {
        return type == Parameter.Type.OBJECT || type == Parameter.Type.MAP;
    }

    /**
     * Returns an item of a default list.
     *
     * @param list The default of the container, {@code null} if none.
     * @param index The index of the item.
     * @return The item, {@code null} if none.
     */
    private static Object item(Object list, int index)
    {
        Object item = null;
        if (list instanceof final List<?> items && index < items.size())
        {
            item = items.get(index);
        }
        return item;
    }

    /**
     * Writes a value read from a document or a default.
     *
     * @param writer The writer.
     * @param value A number or a boolean or a text, as a {@link JsonValue} or a boxed value.
     */
    private static void writeValue(JsonWriter writer, Object value)
    {
        if (value instanceof final JsonValue json)
        {
            if (json.getKind() == JsonValue.Kind.LONG)
            {
                writer.value(json.asLong());
            }
            else
            {
                writer.value(json.asDouble());
            }
        }
        else if (value instanceof Double || value instanceof Float)
        {
            writer.value(((Number) value).doubleValue());
        }
        else if (value instanceof final Number number)
        {
            writer.value(number.longValue());
        }
        else if (value instanceof final Boolean bool)
        {
            writer.value(bool.booleanValue());
        }
        else
        {
            writer.value(String.valueOf(value));
        }
    }

    /**
     * Returns the operation of a value at a pointer.
     *
     * @param add {@code true} for an {@code add}, {@code false} for a {@code replace}.
     * @param pointer The pointer.
     * @param value A {@link JsonValue}, a {@link Long}, a {@link Double}, a {@link Boolean} or a {@link String}.
     * @return The operation.
     */
    private static Operation operation(boolean add, String pointer, Object value)
    {
        return switch (value)
        {
            case final JsonValue json -> add ? Operation.add(pointer, json) : Operation.replace(pointer, json);
            case final Double real -> operation(add, pointer, real.doubleValue());
            case final Long integer -> operation(add, pointer, integer.longValue());
            case final Boolean bool -> operation(add, pointer, bool.booleanValue());
            case null, default -> operation(add, pointer, (String) value);
        };
    }

    /**
     * Returns the operation of a real.
     *
     * @param add {@code true} for an {@code add}, {@code false} for a {@code replace}.
     * @param pointer The pointer.
     * @param value The value.
     * @return The operation.
     */
    private static Operation operation(boolean add, String pointer, double value)
    {
        return add ? Operation.add(pointer, value) : Operation.replace(pointer, value);
    }

    /**
     * Returns the operation of an integer.
     *
     * @param add {@code true} for an {@code add}, {@code false} for a {@code replace}.
     * @param pointer The pointer.
     * @param value The value.
     * @return The operation.
     */
    private static Operation operation(boolean add, String pointer, long value)
    {
        return add ? Operation.add(pointer, value) : Operation.replace(pointer, value);
    }

    /**
     * Returns the operation of a boolean.
     *
     * @param add {@code true} for an {@code add}, {@code false} for a {@code replace}.
     * @param pointer The pointer.
     * @param value The value.
     * @return The operation.
     */
    private static Operation operation(boolean add, String pointer, boolean value)
    {
        return add ? Operation.add(pointer, value) : Operation.replace(pointer, value);
    }

    /**
     * Returns the operation of a text.
     *
     * @param add {@code true} for an {@code add}, {@code false} for a {@code replace}.
     * @param pointer The pointer.
     * @param value The value.
     * @return The operation.
     */
    private static Operation operation(boolean add, String pointer, String value)
    {
        return add ? Operation.add(pointer, value) : Operation.replace(pointer, value);
    }

    /** The parameter of the value of each level: a member, or the element of a range or a list. */
    private final Parameter<?>[] parameters;
    /** The token of each level: a member name, or an index. */
    private final String[] tokens;
    /** The pointer of the value of each level. */
    private final String[] pointers;
    /** The default of the value of each level, {@code null} if none. */
    private final Object[] defaults;
    /** The name of the row. */
    private final String name;

    /**
     * Creates the path of a member of the object of the file or of a trait.
     *
     * @param prefix The pointer of the object, escaped ({@code ""} for the root of the file,
     *            {@code /traits/lionengine:movable} for a trait; never {@code null}).
     * @param parameter The parameter of the member (never {@code null}).
     * @since 11.0.0
     */
    public FieldPath(String prefix, Parameter<?> parameter)
    {
        this(new Parameter<?>[]
        {
            parameter
        }, new String[]
        {
            parameter.getName()
        }, new String[]
        {
            prefix + SLASH + escape(parameter.getName())
        }, new Object[]
        {
            parameter.getDefault()
        }, parameter.getName());
    }

    /**
     * Creates a path.
     *
     * @param parameters The parameters of the levels.
     * @param tokens The tokens of the levels.
     * @param pointers The pointers of the levels.
     * @param defaults The defaults of the levels.
     * @param name The name of the row.
     */
    private FieldPath(Parameter<?>[] parameters, String[] tokens, String[] pointers, Object[] defaults, String name)
    {
        this.parameters = parameters;
        this.tokens = tokens;
        this.pointers = pointers;
        this.defaults = defaults;
        this.name = name;
    }

    /**
     * Returns the path of a member of the group of this path.
     *
     * @param member The parameter of the member, in the schema of the group (never {@code null}).
     * @return The path one level down, named {@code name.member}.
     * @throws IllegalStateException If the value of this path is not of type {@code OBJECT}.
     * @since 11.0.0
     */
    public FieldPath member(Parameter<?> member)
    {
        checkType(Parameter.Type.OBJECT, Parameter.Type.OBJECT);
        return child(member, member.getName(), member.getName(), member.getDefault());
    }

    /**
     * Returns the path of an item of the range or of the list of fixed count of this path.
     *
     * @param index The index of the item: {@code 0} or {@code 1} in a range, positive in a list.
     * @return The path one level down, named {@code min} or {@code max} in a range, its index in a list.
     * @throws IllegalArgumentException If the index is negative, or above {@code 1} in a range.
     * @throws IllegalStateException If the value of this path is neither a range nor a list.
     * @since 11.0.0
     */
    public FieldPath item(int index)
    {
        checkType(Parameter.Type.RANGE, Parameter.Type.LIST);
        final Parameter<?> container = getParameter();
        final boolean range = container.getType() == Parameter.Type.RANGE;
        if (index < 0 || range && index >= RANGE_ITEMS.length)
        {
            throw new IllegalArgumentException(ERROR_INDEX + index);
        }
        final String token = Integer.toString(index);
        final String label = range ? RANGE_ITEMS[index] : token;
        return child(container.getElement(), token, label, item(defaults[defaults.length - 1], index));
    }

    /**
     * Returns the path of an element of the list of groups of this path, the names of its rows starting from its
     * members (ADR-0356).
     *
     * @param index The index of the element, positive.
     * @return The path one level down, with an empty name: its members are named {@code member}, not
     *         {@code list.index.member}.
     * @throws IllegalArgumentException If the index is negative.
     * @throws IllegalStateException If the value of this path is not a list.
     * @since 11.0.0
     */
    public FieldPath element(int index)
    {
        checkType(Parameter.Type.LIST, Parameter.Type.LIST);
        final FieldPath item = item(index);
        return new FieldPath(item.parameters, item.tokens, item.pointers, item.defaults, "");
    }

    /**
     * Returns the path of the value of an entry of the map of this path, the names of its rows starting from its
     * members, as below an element of a list of groups (ADR-0362: the desktop inspector edits maps, ADR-0338).
     *
     * @param key The key of the entry (never {@code null}), escaped in the pointer.
     * @return The path one level down, of the value parameter of the map ({@link Parameter#getElement()}), with an
     *         empty name: its members are named {@code member}, not {@code map.key.member}; no default.
     * @throws IllegalStateException If the value of this path is not a map.
     * @since 11.0.0
     */
    public FieldPath entry(String key)
    {
        checkType(Parameter.Type.MAP, Parameter.Type.MAP);
        final FieldPath entry = child(getParameter().getElement(), key, key, null);
        return new FieldPath(entry.parameters, entry.tokens, entry.pointers, entry.defaults, "");
    }

    /**
     * Returns the path of the value of the union of this path read in one of its forms (ADR-0340), at the same place
     * and of the same name, so that the members of an object form, the items of a list form or of a range form are
     * reached below it (ADR-0362).
     *
     * @param index The index of the form in {@link Parameter#getForms()}.
     * @return The path of the same level, its parameter the form.
     * @throws IllegalArgumentException If the index is not the index of a form.
     * @throws IllegalStateException If the value of this path is not a union.
     * @since 11.0.0
     */
    public FieldPath form(int index)
    {
        checkType(Parameter.Type.UNION, Parameter.Type.UNION);
        final List<Parameter<?>> forms = getParameter().getForms();
        if (index < 0 || index >= forms.size())
        {
            throw new IllegalArgumentException(ERROR_INDEX + index);
        }
        final Parameter<?>[] nextParameters = Arrays.copyOf(parameters, parameters.length);
        nextParameters[nextParameters.length - 1] = forms.get(index);
        return new FieldPath(nextParameters, tokens, pointers, defaults, name);
    }

    /**
     * Returns the parameter of the value of the path.
     *
     * @return The parameter, an element for an item.
     * @since 11.0.0
     */
    public Parameter<?> getParameter()
    {
        return parameters[parameters.length - 1];
    }

    /**
     * Returns the name of the row.
     *
     * @return The names of the levels joined by {@code .}.
     * @since 11.0.0
     */
    public String getName()
    {
        return name;
    }

    /**
     * Returns the pointer of the value.
     *
     * @return The pointer, its tokens escaped.
     * @since 11.0.0
     */
    public String getPointer()
    {
        return pointers[pointers.length - 1];
    }

    /**
     * Returns the default of the value: the default of the member, or the item of the default of its range or list.
     *
     * @return The default, {@code null} if none.
     * @since 11.0.0
     */
    public Object getDefault()
    {
        return defaults[defaults.length - 1];
    }

    /**
     * Returns the value written in the document. Allocates nothing.
     *
     * @param parent The object of the file or of the trait, {@code null} if absent.
     * @return The value, the number of a range written as one number, {@code null} if not written.
     * @since 11.0.0
     */
    public JsonValue read(JsonObject parent)
    {
        JsonValue node = parent;
        for (int level = 0; level < tokens.length && node != null; level++)
        {
            node = next(node, level);
        }
        return node;
    }

    /**
     * Returns the operation that writes a new value.
     *
     * @param parent The object of the file or of the trait, {@code null} if absent.
     * @param value The value: a {@link Long}, a {@link Double}, a {@link Boolean} or a {@link String}; any other
     *            value is written as its text.
     * @return The operation: a {@code replace} of the pointer when the value is written, otherwise the {@code add}
     *         of the first level not written (or the {@code replace} of the range or the list of fixed count above).
     * @since 11.0.0
     */
    public Operation write(JsonObject parent, Object value)
    {
        JsonValue node = parent;
        Operation operation = null;
        for (int level = 0; level < tokens.length && operation == null; level++)
        {
            final JsonValue next = node == null ? null : next(node, level);
            operation = missing(node, next, level, value);
            node = next;
        }
        if (operation == null)
        {
            operation = operation(false, getPointer(), value);
        }
        return operation;
    }

    /**
     * Returns the group of a change of the value: the one operation of {@link #write(JsonObject, Object)}, labeled by
     * the name of the field (ADR-0354 decision 10).
     *
     * @param parent The object of the file or of the trait, {@code null} if absent.
     * @param value The value: a {@link Long}, a {@link Double}, a {@link Boolean} or a {@link String}.
     * @return The group.
     * @since 11.0.0
     */
    public OperationGroup change(JsonObject parent, Object value)
    {
        return new OperationGroup(List.of(write(parent, value)), name);
    }

    /**
     * Checks the type of the value of this path.
     *
     * @param first The first type accepted.
     * @param second The second type accepted, or the first again.
     * @throws IllegalStateException If the value is of neither type.
     */
    private void checkType(Parameter.Type first, Parameter.Type second)
    {
        final Parameter.Type type = getParameter().getType();
        if (type != first && type != second)
        {
            throw new IllegalStateException(ERROR_TYPE + first + ": " + name);
        }
    }

    /**
     * Returns the operation of a new value when a level is not written as it is read.
     *
     * @param node The value of the level above, {@code null} if not written.
     * @param next The value of the level, {@code null} if not written; the node for a range written as one number.
     * @param level The level.
     * @param value The new value.
     * @return The {@code replace} of the range or the list above holding a missing item or written as one number,
     *         the {@code add} of a missing member or element of a list of groups, {@code null} if the level is
     *         written.
     */
    private Operation missing(JsonValue node, JsonValue next, int level, Object value)
    {
        final boolean item = level > 0 && isWhole(parameters[level - 1]);
        Operation operation = null;
        if (item && (next == null || next == node))
        {
            final JsonValue scalar = isNumber(node) ? node : null;
            operation = operation(false, pointers[level - 1], build(level - 1, scalar, value));
        }
        else if (next == null)
        {
            operation = operation(true, pointers[level], build(level, null, value));
        }
        return operation;
    }

    /**
     * Returns the path one level down.
     *
     * @param parameter The parameter of the value of the level.
     * @param token The token of the level.
     * @param label The name of the level in the row.
     * @param fallback The default of the value of the level.
     * @return The path.
     */
    private FieldPath child(Parameter<?> parameter, String token, String label, Object fallback)
    {
        final int count = tokens.length + 1;
        final Parameter<?>[] nextParameters = Arrays.copyOf(parameters, count);
        nextParameters[count - 1] = parameter;
        final String[] nextTokens = Arrays.copyOf(tokens, count);
        nextTokens[count - 1] = token;
        final String[] nextPointers = Arrays.copyOf(pointers, count);
        nextPointers[count - 1] = getPointer() + SLASH + escape(token);
        final Object[] nextDefaults = Arrays.copyOf(defaults, count);
        nextDefaults[count - 1] = fallback;
        final String nextName = name.isEmpty() ? label : name + DOT + label;
        return new FieldPath(nextParameters, nextTokens, nextPointers, nextDefaults, nextName);
    }

    /**
     * Returns the value of a level in the value of the level above. Allocates nothing.
     *
     * @param node The value of the level above (the object of the file or of the trait for level {@code 0}).
     * @param level The level.
     * @return The value; the node itself for a range written as one number; {@code null} if not written.
     */
    private JsonValue next(JsonValue node, int level)
    {
        final Parameter.Type container = level == 0 ? Parameter.Type.OBJECT : parameters[level - 1].getType();
        JsonValue next = null;
        if (isObject(container))
        {
            if (node.getKind() == JsonValue.Kind.OBJECT && node.asObject().has(tokens[level]))
            {
                next = node.asObject().get(tokens[level]);
            }
        }
        else if (node.getKind() == JsonValue.Kind.ARRAY)
        {
            final int index = Integer.parseInt(tokens[level]);
            next = index < node.asArray().size() ? node.asArray().get(index) : null;
        }
        else if (container == Parameter.Type.RANGE && isNumber(node))
        {
            next = node;
        }
        return next;
    }

    /**
     * Returns the value of a level holding the new value below it.
     *
     * @param level The level.
     * @param current The value written at the level, {@code null} if none: the number of a range written as one.
     * @param value The new value.
     * @return The value: the new value itself at the last level, a {@link JsonValue} above.
     */
    private Object build(int level, JsonValue current, Object value)
    {
        final Object built;
        if (level == tokens.length - 1)
        {
            built = value;
        }
        else
        {
            final JsonWriter writer = new JsonWriter();
            writeLevel(writer, level, current, value);
            built = new JsonReader().read(writer.toBytes(), SOURCE);
        }
        return built;
    }

    /**
     * Writes the value of a level holding the new value below it.
     *
     * @param writer The writer.
     * @param level The level.
     * @param current The number of a range written as one, {@code null} otherwise.
     * @param value The new value.
     */
    private void writeLevel(JsonWriter writer, int level, JsonValue current, Object value)
    {
        if (level == tokens.length - 1)
        {
            writeValue(writer, value);
        }
        else if (isObject(parameters[level].getType()))
        {
            writer.beginObject().name(tokens[level + 1]);
            writeLevel(writer, level + 1, null, value);
            writer.endObject();
        }
        else
        {
            final int index = Integer.parseInt(tokens[level + 1]);
            final int count = parameters[level].getType() == Parameter.Type.RANGE ? 2 : parameters[level].getMinCount();
            writer.beginArray();
            for (int i = 0; i < count; i++)
            {
                if (i == index)
                {
                    writeLevel(writer, level + 1, null, value);
                }
                else
                {
                    writeValue(writer, other(level, i, current, value));
                }
            }
            writer.endArray();
        }
    }

    /**
     * Returns another item of a range or a list written whole.
     *
     * @param level The level of the range or the list.
     * @param index The index of the item.
     * @param current The number of a range written as one, {@code null} otherwise.
     * @param value The new value, for a range without default.
     * @return The number written as one, else the item of the default, else the new value.
     */
    private Object other(int level, int index, JsonValue current, Object value)
    {
        Object other = current;
        if (other == null)
        {
            other = item(defaults[level], index);
        }
        return other == null ? value : other;
    }
}
