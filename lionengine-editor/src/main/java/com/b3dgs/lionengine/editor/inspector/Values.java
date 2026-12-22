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
package com.b3dgs.lionengine.editor.inspector;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.b3dgs.lionengine.Alternatives;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.edit.JsonPointer;
import com.b3dgs.lionengine.editor.EditorRegistry;

/**
 * The values written when the inspector creates a structure (desktop-editor.md decision 6, ADR-0362).
 *
 * <p>
 * A parameter with a default takes its default. Without one: a number its minimum, else {@code 0} clamped to its
 * maximum; a boolean {@code false}; a choice its first value; a color {@value #BLACK}; a text without minimum length
 * the empty text; a range the number of its element; a list its minimum count of elements built the same way; a map
 * no entry; a group its required members built the same way (the first alternative of a required group of
 * alternatives with its required members, or its first member when none is required), its optional members left to
 * their defaults; a registered object the same through the schema of the trait of its key; a union its first form.
 * Where no value can be built (a text with a minimum length, a resource key, a registry id, a free value) the
 * {@link ValuePrompt} asks it; a prompt that cancels cancels the whole value, the writer left as it was then
 * emptied by the next value.
 * </p>
 */
final class Values
{
    /** The smallest color, opaque black. */
    static final String BLACK = "#000000";
    /** Source of the values built. */
    private static final String SOURCE = "inspector";
    /** Separator of the tokens of a pointer. */
    private static final String SLASH = "/";
    /** Format of an opaque color. */
    private static final String OPAQUE_COLOR = "#%06X";
    /** Format of a color with alpha. */
    private static final String ALPHA_COLOR = "#%08X";
    /** Shift of the alpha of a packed color. */
    private static final int ALPHA_SHIFT = 24;
    /** Mask of the red, green and blue of a packed color. */
    private static final int RGB = 0xFF_FFFF;

    /**
     * Returns the text of a packed color.
     *
     * @param color The color, packed {@code 0xAARRGGBB}.
     * @return {@code #RRGGBB} when opaque, {@code #AARRGGBB} otherwise.
     */
    static String color(int color)
    {
        final boolean opaque = color >>> ALPHA_SHIFT == 255;
        return opaque ? String.format(Locale.ROOT, OPAQUE_COLOR, Integer.valueOf(color & RGB))
                      : String.format(Locale.ROOT, ALPHA_COLOR, Integer.valueOf(color));
    }

    /**
     * Returns the smallest valid number of a parameter.
     *
     * @param number The parameter of the number.
     * @return Its minimum, else {@code 0} clamped to its maximum.
     */
    static BigDecimal smallest(Parameter<?> number)
    {
        final BigDecimal min = RowBuilder.decimal(number.getMin());
        final BigDecimal max = RowBuilder.decimal(number.getMax());
        final BigDecimal smallest;
        if (min != null)
        {
            smallest = min;
        }
        else
        {
            smallest = max != null && max.signum() < 0 ? max : BigDecimal.ZERO;
        }
        return smallest;
    }

    /**
     * Returns the array of two items of one number, a range written as one number split.
     *
     * @param number The number.
     * @return The array {@code [number, number]}.
     */
    static JsonValue pair(JsonValue number)
    {
        final JsonWriter writer = new JsonWriter();
        writer.beginArray();
        writeJson(writer, number);
        writeJson(writer, number);
        writer.endArray();
        return new JsonReader().read(writer.toBytes(), SOURCE);
    }

    /**
     * Returns the members an alternative chosen is written with.
     *
     * @param members The members of the alternative.
     * @return Its required members, or its first member when none is required.
     */
    static List<Parameter<?>> created(List<Parameter<?>> members)
    {
        final List<Parameter<?>> required = new ArrayList<>();
        for (final Parameter<?> member : members)
        {
            if (member.isRequired())
            {
                required.add(member);
            }
        }
        return required.isEmpty() ? List.of(members.get(0)) : required;
    }

    /**
     * Writes a JSON value.
     *
     * @param writer The writer.
     * @param value The value.
     */
    static void writeJson(JsonWriter writer, JsonValue value)
    {
        switch (value.getKind())
        {
            case OBJECT -> writeJsonObject(writer, value.asObject());
            case ARRAY -> writeJsonArray(writer, value.asArray());
            case STRING -> writer.value(value.asString());
            case LONG -> writer.value(value.asLong());
            case DOUBLE -> writer.value(value.asDouble());
            case BOOLEAN -> writer.value(value.asBoolean());
            default -> writer.nullValue();
        }
    }

    /**
     * Writes a JSON object.
     *
     * @param writer The writer.
     * @param object The object.
     */
    private static void writeJsonObject(JsonWriter writer, JsonObject object)
    {
        writer.beginObject();
        for (int i = 0; i < object.size(); i++)
        {
            writer.name(object.getKey(i));
            writeJson(writer, object.getValue(i));
        }
        writer.endObject();
    }

    /**
     * Writes a JSON array.
     *
     * @param writer The writer.
     * @param array The array.
     */
    private static void writeJsonArray(JsonWriter writer, JsonArray array)
    {
        writer.beginArray();
        for (int i = 0; i < array.size(); i++)
        {
            writeJson(writer, array.get(i));
        }
        writer.endArray();
    }

    /** The registry of the traits. */
    private final EditorRegistry registry;
    /** The prompt of the values that cannot be built, {@code null} to cancel them. */
    private final ValuePrompt prompt;
    /** The writer of the value built. */
    private final JsonWriter writer = new JsonWriter();

    /**
     * Creates the builder of the values of one edit.
     *
     * @param registry The registry of the traits.
     * @param prompt The prompt of the values that cannot be built, {@code null} to cancel them.
     */
    Values(EditorRegistry registry, ValuePrompt prompt)
    {
        this.registry = registry;
        this.prompt = prompt;
    }

    /**
     * Builds a value.
     *
     * @param parameter The parameter of the value.
     * @param pointer The pointer the value will be written at.
     * @param key The key of its entry, for a registered object; {@code null} otherwise.
     * @return The value, {@code null} if a prompt cancelled it.
     */
    JsonValue create(Parameter<?> parameter, String pointer, String key)
    {
        writer.reset();
        writer.beginArray();
        final boolean built = write(parameter, pointer, key);
        return built ? read() : null;
    }

    /**
     * Builds a list not written holding one more element: its default, or no element, then elements built up to one
     * more, at least its minimum count, at most its maximum count.
     *
     * @param list The parameter of the list.
     * @param pointer The pointer of the list.
     * @return The list, {@code null} if a prompt cancelled it.
     */
    JsonValue createList(Parameter<?> list, String pointer)
    {
        writer.reset();
        writer.beginArray().beginArray();
        final Parameter<?> element = list.getElement();
        int count = 0;
        if (list.getDefault() instanceof final List<?> items)
        {
            for (final Object item : items)
            {
                writeDefault(element, item);
                count++;
            }
        }
        final int target = Math.clamp(count + 1L, list.getMinCount(), list.getMaxCount());
        boolean built = true;
        for (; built && count < target; count++)
        {
            built = write(element, pointer + SLASH + count, null);
        }
        JsonValue created = null;
        if (built)
        {
            writer.endArray();
            created = read();
        }
        return created;
    }

    /**
     * Reads the value built, the first element of the array written.
     *
     * @return The value.
     */
    private JsonValue read()
    {
        writer.endArray();
        final JsonArray array = new JsonReader().read(writer.toBytes(), SOURCE).asArray();
        return array.get(0);
    }

    /**
     * Writes the value of a parameter: its default, or the value built.
     *
     * @param parameter The parameter.
     * @param pointer The pointer of the value.
     * @param key The key of its entry, for a registered object.
     * @return {@code false} if a prompt cancelled it.
     */
    private boolean write(Parameter<?> parameter, String pointer, String key)
    {
        final Object fallback = parameter.getDefault();
        final boolean built;
        if (fallback != null && parameter.getType() != Parameter.Type.OBJECT)
        {
            writeDefault(parameter, fallback);
            built = true;
        }
        else
        {
            built = writeBuilt(parameter, pointer, key);
        }
        return built;
    }

    /**
     * Writes the value built of a parameter without default.
     *
     * @param parameter The parameter.
     * @param pointer The pointer of the value.
     * @param key The key of its entry, for a registered object.
     * @return {@code false} if a prompt cancelled it.
     */
    private boolean writeBuilt(Parameter<?> parameter, String pointer, String key)
    {
        boolean built = true;
        switch (parameter.getType())
        {
            case INTEGER, LONG, REAL, RANGE -> writeNumber(parameter);
            case BOOLEAN -> writer.value(false);
            case CHOICE -> writer.value(parameter.getChoices().get(0));
            case COLOR -> writer.value(BLACK);
            case TEXT -> built = writeText(parameter, pointer);
            case LIST -> built = writeList(parameter, pointer);
            case MAP -> writer.beginObject().endObject();
            case OBJECT -> built = writeObject(objectSchema(parameter, key), pointer);
            case UNION -> built = write(parameter.getForms().get(0), pointer, key);
            default -> built = ask(parameter, pointer);
        }
        return built;
    }

    /**
     * Returns the schema of an object.
     *
     * @param parameter The parameter of the object.
     * @param key The key of its entry, for a registered object.
     * @return The schema of the group, else of the trait of the key, {@code null} if none.
     */
    private Schema objectSchema(Parameter<?> parameter, String key)
    {
        final Schema schema = parameter.getSchema();
        return schema == null && key != null ? RowBuilder.schemaOf(registry, key) : schema;
    }

    /**
     * Writes the smallest number of a number or of the element of a range.
     *
     * @param parameter The parameter.
     */
    private void writeNumber(Parameter<?> parameter)
    {
        final Parameter<?> number = parameter.getType() == Parameter.Type.RANGE ? parameter.getElement() : parameter;
        final BigDecimal smallest = smallest(number);
        if (number.getType() == Parameter.Type.REAL)
        {
            writer.value(smallest.doubleValue());
        }
        else
        {
            writer.value(smallest.longValue());
        }
    }

    /**
     * Writes a text: empty without minimum length, else asked.
     *
     * @param parameter The parameter.
     * @param pointer The pointer of the value.
     * @return {@code false} if the prompt cancelled it.
     */
    private boolean writeText(Parameter<?> parameter, String pointer)
    {
        boolean built = true;
        if (parameter.getMinLength() == 0)
        {
            writer.value("");
        }
        else
        {
            built = ask(parameter, pointer);
        }
        return built;
    }

    /**
     * Writes a list of its minimum count of elements built.
     *
     * @param list The parameter.
     * @param pointer The pointer of the list.
     * @return {@code false} if a prompt cancelled it.
     */
    private boolean writeList(Parameter<?> list, String pointer)
    {
        writer.beginArray();
        boolean built = true;
        for (int i = 0; built && i < list.getMinCount(); i++)
        {
            built = write(list.getElement(), pointer + SLASH + i, null);
        }
        if (built)
        {
            writer.endArray();
        }
        return built;
    }

    /**
     * Writes an object of the required members of its schema.
     *
     * @param schema The schema, {@code null} for an empty object.
     * @param pointer The pointer of the object.
     * @return {@code false} if a prompt cancelled it.
     */
    private boolean writeObject(Schema schema, String pointer)
    {
        writer.beginObject();
        boolean built = true;
        for (int i = 0; built && schema != null && i < schema.getCount(); i++)
        {
            final Parameter<?> member = schema.get(i);
            if (member.isRequired() && RowBuilder.alternativesOf(schema, member) == null)
            {
                built = writeMember(member, pointer);
            }
        }
        if (built && schema != null)
        {
            built = writeAlternatives(schema, pointer);
        }
        if (built)
        {
            writer.endObject();
        }
        return built;
    }

    /**
     * Writes the members of the first alternative of each required group of alternatives of a schema.
     *
     * @param schema The schema.
     * @param pointer The pointer of the object.
     * @return {@code false} if a prompt cancelled one.
     */
    private boolean writeAlternatives(Schema schema, String pointer)
    {
        boolean built = true;
        for (int i = 0; built && i < schema.getAlternativesCount(); i++)
        {
            final Alternatives group = schema.getAlternatives(i);
            if (group.isRequired())
            {
                built = writeMembers(created(group.getMembers(0)), pointer);
            }
        }
        return built;
    }

    /**
     * Writes members of an object.
     *
     * @param members The members.
     * @param pointer The pointer of the object.
     * @return {@code false} if a prompt cancelled one.
     */
    private boolean writeMembers(List<Parameter<?>> members, String pointer)
    {
        boolean built = true;
        for (int i = 0; built && i < members.size(); i++)
        {
            built = writeMember(members.get(i), pointer);
        }
        return built;
    }

    /**
     * Writes a member of an object.
     *
     * @param member The member.
     * @param pointer The pointer of the object.
     * @return {@code false} if a prompt cancelled it.
     */
    private boolean writeMember(Parameter<?> member, String pointer)
    {
        writer.name(member.getName());
        return write(member, JsonPointer.parse(pointer).child(member.getName()).getText(), null);
    }

    /**
     * Writes a value asked to the prompt.
     *
     * @param parameter The parameter.
     * @param pointer The pointer of the value.
     * @return {@code false} if the prompt cancelled it, or there is none.
     */
    private boolean ask(Parameter<?> parameter, String pointer)
    {
        final JsonValue value = prompt == null ? null : prompt.ask(pointer, parameter);
        if (value != null)
        {
            writeJson(writer, value);
        }
        return value != null;
    }

    /**
     * Writes the default of a parameter.
     *
     * @param parameter The parameter.
     * @param value The default, of the value type of the parameter.
     */
    private void writeDefault(Parameter<?> parameter, Object value)
    {
        switch (parameter.getType())
        {
            case INTEGER, LONG -> writer.value(((Number) value).longValue());
            case REAL -> writer.value(((Number) value).doubleValue());
            case BOOLEAN -> writer.value(((Boolean) value).booleanValue());
            case COLOR -> writer.value(color(((Number) value).intValue()));
            case LIST, RANGE -> writeDefaults(parameter.getElement(), (List<?>) value);
            case MAP -> writeEntries(parameter.getElement(), (Map<?, ?>) value);
            case UNION -> writeDefault(parameter.getForms().get(parameter.formOf(value)), value);
            case OBJECT -> writeObject(parameter.getSchema(), "");
            case VALUE -> writeJson(writer, (JsonValue) value);
            default -> writer.value(String.valueOf(value));
        }
    }

    /**
     * Writes the default of a list or a range.
     *
     * @param element The element.
     * @param items The items of the default.
     */
    private void writeDefaults(Parameter<?> element, List<?> items)
    {
        writer.beginArray();
        for (final Object item : items)
        {
            writeDefault(element, item);
        }
        writer.endArray();
    }

    /**
     * Writes the default of a map.
     *
     * @param element The value of the map.
     * @param entries The entries of the default.
     */
    private void writeEntries(Parameter<?> element, Map<?, ?> entries)
    {
        writer.beginObject();
        for (final Map.Entry<?, ?> entry : entries.entrySet())
        {
            writer.name(String.valueOf(entry.getKey()));
            writeDefault(element, entry.getValue());
        }
        writer.endObject();
    }
}
