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
package com.b3dgs.lionengine.editor;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Unit;

/**
 * Writes the keywords of a parameter that do not hold another schema: the type and constraints of a scalar, the counts
 * of a list, the keys of a map, the default and the annotations of the engine (editor-command-line.md, "JSON Schema
 * mapping").
 *
 * <p>
 * The annotations of the engine are keywords of the prefix {@value #PREFIX}, which a JSON Schema validator ignores:
 * the type of the parameter, its unit, its step, its flags, and the constraints JSON Schema cannot express (a number
 * not below another member, a list as long as another).
 * </p>
 */
final class JsonSchemaTypes
{
    /** Prefix of the annotations of the engine. */
    static final String PREFIX = "x-lionengine-";
    /** Annotation of the type of a parameter. */
    static final String X_TYPE = PREFIX + "type";
    /** Annotation of the unit of a number. */
    static final String X_UNIT = PREFIX + "unit";
    /** Annotation of the step of a number. */
    static final String X_STEP = PREFIX + "step";
    /** Annotation of the basic flag. */
    static final String X_BASIC = PREFIX + "basic";
    /** Annotation of the label key of a player-editable parameter. */
    static final String X_LABEL_KEY = PREFIX + "label-key";
    /** Annotation of the member a number is not below. */
    static final String X_NOT_BELOW = PREFIX + "not-below";
    /** Annotation of the list member a list has as many elements as. */
    static final String X_SAME_COUNT = PREFIX + "same-count";
    /** Type of a JSON array. */
    static final String ARRAY = "array";
    /** Keyword of the elements of an array. */
    static final String ITEMS = "items";
    /** Keyword of the minimum count of an array. */
    static final String MIN_ITEMS = "minItems";
    /** Keyword of the maximum count of an array. */
    static final String MAX_ITEMS = "maxItems";
    /** Keyword of the keys of an object. */
    static final String PROPERTY_NAMES = "propertyNames";
    /** Keyword of the default. */
    static final String DEFAULT = "default";
    /** Keyword of the accepted values. */
    static final String ENUM = "enum";
    /** Keyword of the pattern of a string. */
    static final String PATTERN = "pattern";
    /** Keyword of the inclusive minimum. */
    static final String MINIMUM = "minimum";
    /** Keyword of the inclusive maximum. */
    static final String MAXIMUM = "maximum";
    /** Keyword of the minimum length of a string, in characters. */
    static final String MIN_LENGTH = "minLength";
    /** Keyword of the maximum length of a string, in characters. */
    static final String MAX_LENGTH = "maxLength";
    /** Pattern of a registry id {@code namespace:name} (REQ-DEF-003). */
    static final String REGISTRY_ID = "^[a-z][a-z0-9_-]*:[a-z][a-z0-9_-]*$";
    /** Pattern of a color {@code #RRGGBB} or {@code #AARRGGBB}. */
    static final String COLOR = "^#([0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})$";
    /** Pattern of an opaque color {@code #RRGGBB}. */
    static final String COLOR_OPAQUE = "^#[0-9A-Fa-f]{6}$";

    /** Type of a JSON integer. */
    private static final String INTEGER = "integer";
    /** Type of a JSON string. */
    private static final String STRING = "string";
    /** Text of a color with alpha. */
    private static final String COLOR_ARGB = "#%08X";
    /** Text of an opaque color. */
    private static final String COLOR_RGB = "#%06X";
    /** Mask of the red, green and blue of a packed color. */
    private static final int RGB = 0x00FF_FFFF;

    /**
     * Returns the name of a type or a unit in the annotations: its constant in lower case, words separated by
     * {@code -}.
     *
     * @param constant The name of the constant.
     * @return The name in the annotations, for example {@code resource-key} or {@code meters-per-second}.
     */
    static String annotationName(String constant)
    {
        return constant.toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /** The writer. */
    private final JsonWriter writer;

    /**
     * Creates the writer of the keywords.
     *
     * @param writer The writer of the document.
     */
    JsonSchemaTypes(JsonWriter writer)
    {
        this.writer = writer;
    }

    /**
     * Writes the annotations of the engine and the default of a parameter.
     *
     * @param parameter The parameter.
     */
    void writeAnnotations(Parameter<?> parameter)
    {
        writer.name(X_TYPE).value(annotationName(parameter.getType().name()));
        if (parameter.getUnit() != Unit.NONE)
        {
            writer.name(X_UNIT).value(annotationName(parameter.getUnit().name()));
        }
        writeNumber(X_STEP, parameter.getStep());
        if (parameter.isBasic())
        {
            writer.name(X_BASIC).value(true);
        }
        if (parameter.isPlayerEditable())
        {
            writer.name(X_LABEL_KEY).value(parameter.getLabelKey());
        }
        if (parameter.getNotBelow() != null)
        {
            writer.name(X_NOT_BELOW).value(parameter.getNotBelow().getName());
        }
        final Object value = parameter.getDefault();
        if (value != null && isWritable(parameter, value))
        {
            writer.name(DEFAULT);
            writeValue(parameter, value);
        }
    }

    /**
     * Writes the type and the constraints of a parameter that holds no other schema; nothing for a free JSON value,
     * which accepts any JSON value (ADR-0346): its schema holds its description and annotations only.
     *
     * @param parameter The parameter, of a type other than an object, a list, a map, a range or a union.
     */
    void writeScalar(Parameter<?> parameter)
    {
        switch (parameter.getType())
        {
            case INTEGER -> writeInteger(parameter, Integer.MIN_VALUE, Integer.MAX_VALUE);
            case LONG -> writeInteger(parameter, Long.MIN_VALUE, Long.MAX_VALUE);
            case REAL ->
            {
                writer.name(JsonSchemaMapping.TYPE).value("number");
                writeNumber(MINIMUM, parameter.getMin());
                writeNumber(MAXIMUM, parameter.getMax());
            }
            case BOOLEAN -> writer.name(JsonSchemaMapping.TYPE).value("boolean");
            case CHOICE ->
            {
                writer.name(JsonSchemaMapping.TYPE).value(STRING);
                writeEnum(parameter.getChoices());
            }
            case REGISTRY_ID -> writeString(parameter, REGISTRY_ID);
            case COLOR -> writeString(parameter, parameter.isOpaque() ? COLOR_OPAQUE : COLOR);
            case VALUE ->
            {
                // A free JSON value (ADR-0346): any JSON value, so no type constraint.
            }
            default -> writeString(parameter, null);
        }
    }

    /**
     * Writes the counts of a list.
     *
     * @param parameter The list parameter.
     */
    void writeCounts(Parameter<?> parameter)
    {
        if (parameter.getMinCount() > 0)
        {
            writer.name(MIN_ITEMS).value(parameter.getMinCount());
        }
        if (parameter.getMaxCount() != Integer.MAX_VALUE)
        {
            writer.name(MAX_ITEMS).value(parameter.getMaxCount());
        }
        if (parameter.getSameCount() != null)
        {
            writer.name(X_SAME_COUNT).value(parameter.getSameCount().getName());
        }
    }

    /**
     * Writes the keys of a map: a registry id, one of a list or a color; nothing for a free text.
     *
     * @param key The key of the map.
     */
    void writePropertyNames(Parameter<String> key)
    {
        switch (key.getType())
        {
            case REGISTRY_ID -> writeKeyPattern(REGISTRY_ID);
            case COLOR -> writeKeyPattern(COLOR);
            case CHOICE ->
            {
                writer.name(PROPERTY_NAMES).beginObject();
                writeEnum(key.getChoices());
                writer.endObject();
            }
            default ->
            {
                // A free text: any key.
            }
        }
    }

    /**
     * Writes the pattern of the keys of a map.
     *
     * @param pattern The pattern.
     */
    private void writeKeyPattern(String pattern)
    {
        writer.name(PROPERTY_NAMES).beginObject();
        writer.name(PATTERN).value(pattern);
        writer.endObject();
    }

    /**
     * Writes an integer type and its bounds, those of its value type when it declares none.
     *
     * @param parameter The integer parameter.
     * @param min The minimum of its value type.
     * @param max The maximum of its value type.
     */
    private void writeInteger(Parameter<?> parameter, long min, long max)
    {
        writer.name(JsonSchemaMapping.TYPE).value(INTEGER);
        final Number declaredMin = parameter.getMin();
        final Number declaredMax = parameter.getMax();
        writer.name(MINIMUM).value(declaredMin == null ? min : declaredMin.longValue());
        writer.name(MAXIMUM).value(declaredMax == null ? max : declaredMax.longValue());
    }

    /**
     * Writes a string type, its pattern and its length bounds.
     *
     * @param parameter The parameter.
     * @param pattern The pattern, {@code null} if none.
     */
    private void writeString(Parameter<?> parameter, String pattern)
    {
        writer.name(JsonSchemaMapping.TYPE).value(STRING);
        if (pattern != null)
        {
            writer.name(PATTERN).value(pattern);
        }
        if (parameter.getMinLength() > 0)
        {
            writer.name(MIN_LENGTH).value(parameter.getMinLength());
        }
        if (parameter.getMaxLength() != Integer.MAX_VALUE)
        {
            writer.name(MAX_LENGTH).value(parameter.getMaxLength());
        }
    }

    /**
     * Writes the accepted values.
     *
     * @param values The values.
     */
    private void writeEnum(List<String> values)
    {
        writer.name(ENUM).beginArray();
        final int count = values.size();
        for (int i = 0; i < count; i++)
        {
            writer.value(values.get(i));
        }
        writer.endArray();
    }

    /**
     * Writes a number member, if the number is given and finite: an infinite bound is no bound in JSON, which has no
     * infinity.
     *
     * @param name The member name.
     * @param number The number, of the value type of its parameter, {@code null} if none.
     */
    private void writeNumber(String name, Number number)
    {
        if (number instanceof final Double real)
        {
            if (Double.isFinite(real.doubleValue()))
            {
                writer.name(name).value(real.doubleValue());
            }
        }
        else if (number != null)
        {
            writer.name(name).value(number.longValue());
        }
    }

    /**
     * Tells whether a value can be written as a default: a nested object, read as a configuration, cannot, nor an
     * infinite number, which JSON does not have.
     *
     * @param parameter The parameter of the value.
     * @param value The value, not {@code null}.
     * @return {@code true} if it holds no nested object and no infinite number.
     */
    private static boolean isWritable(Parameter<?> parameter, Object value)
    {
        return switch (parameter.getType())
        {
            case OBJECT -> false;
            case REAL -> Double.isFinite(((Number) value).doubleValue());
            case LIST, RANGE -> areWritable(parameter.getElement(), (List<?>) value);
            case MAP -> areWritable(parameter.getElement(), List.copyOf(((Map<?, ?>) value).values()));
            case UNION ->
            {
                final int form = parameter.formOf(value);
                yield form >= 0 && isWritable(parameter.getForms().get(form), value);
            }
            default -> true;
        };
    }

    /**
     * Tells whether the elements of a list or the values of a map can be written.
     *
     * @param element The parameter of the elements.
     * @param values The elements.
     * @return {@code true} if none holds a nested object.
     */
    private static boolean areWritable(Parameter<?> element, List<?> values)
    {
        boolean writable = true;
        final int count = values.size();
        for (int i = 0; i < count && writable; i++)
        {
            writable = isWritable(element, values.get(i));
        }
        return writable;
    }

    /**
     * Writes a value of a parameter, in the JSON form of its files.
     *
     * @param parameter The parameter.
     * @param value The value, as the parameter reads it.
     */
    private void writeValue(Parameter<?> parameter, Object value)
    {
        switch (parameter.getType())
        {
            case INTEGER, LONG -> writer.value(((Number) value).longValue());
            case REAL -> writer.value(((Number) value).doubleValue());
            case BOOLEAN -> writer.value(((Boolean) value).booleanValue());
            case COLOR -> writer.value(colorText(((Integer) value).intValue(), parameter.isOpaque()));
            case LIST, RANGE -> writeList(parameter.getElement(), (List<?>) value);
            case MAP -> writeMap(parameter.getElement(), (Map<?, ?>) value);
            case UNION ->
            {
                final Parameter<?> form = parameter.getForms().get(parameter.formOf(value));
                writeValue(form, value);
            }
            default -> writer.value((String) value);
        }
    }

    /**
     * Writes a list value.
     *
     * @param element The parameter of the elements.
     * @param values The elements.
     */
    private void writeList(Parameter<?> element, List<?> values)
    {
        writer.beginArray();
        final int count = values.size();
        for (int i = 0; i < count; i++)
        {
            writeValue(element, values.get(i));
        }
        writer.endArray();
    }

    /**
     * Writes a map value.
     *
     * @param element The parameter of the entry values.
     * @param values The entries, in file order.
     */
    private void writeMap(Parameter<?> element, Map<?, ?> values)
    {
        writer.beginObject();
        for (final Map.Entry<?, ?> entry : values.entrySet())
        {
            writer.name((String) entry.getKey());
            writeValue(element, entry.getValue());
        }
        writer.endObject();
    }

    /**
     * Returns the text of a packed color.
     *
     * @param argb The color {@code 0xAARRGGBB}.
     * @param opaque {@code true} for {@code #RRGGBB}, {@code false} for {@code #AARRGGBB}.
     * @return The text, in capitals.
     */
    private static String colorText(int argb, boolean opaque)
    {
        final String text;
        if (opaque)
        {
            text = String.format(Locale.ROOT, COLOR_RGB, argb & RGB);
        }
        else
        {
            text = String.format(Locale.ROOT, COLOR_ARGB, argb);
        }
        return text;
    }
}
