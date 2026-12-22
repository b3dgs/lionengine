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
package com.b3dgs.lionengine.editor.swing;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.LevelData;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The values of a placed object, in rows built from the schema of its definition (level-format.md "The level tab",
 * decisions 8 and 22, ADR-0391), without a window: for an object file, one row per parameter of the schema of each
 * trait the file names (the trait factories of the registry of the editor), its value the one of the file, else the
 * default of its parameter; for a registry id, one row per parameter of the schema of its object kind
 * ({@link LevelData#getObjectSchema(String)}), its value the default of its parameter. A value written over
 * the definition in the level is the value of its row. Each row has the JSON Pointer of its value in the
 * {@code values} of the object, as {@code LevelEdits.setValue} and {@code resetValue} take it.
 */
final class ObjectValues
{
    /** The member of the traits of an object definition file. */
    private static final String TRAITS = "traits";
    /** The separator of the tokens of a pointer. */
    private static final String SLASH = "/";

    /**
     * Returns the rows of the values of an object.
     *
     * @param registry The registry of the editor: the trait factories and the object kinds of the game.
     * @param resources The resources of the level file, which serve its object files.
     * @param object The object.
     * @return The rows, in the order of the traits of its file then of the parameters of each schema.
     * @throws com.b3dgs.lionengine.DefinitionException If the object file is not valid JSON.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the object file cannot be read.
     */
    static List<Row> of(EditorRegistry registry, Resources resources, LevelObject object)
    {
        final List<Row> rows = new ArrayList<>();
        if (object.file() == null)
        {
            addRows(rows, "", registry.getLevels().getObjectSchema(object.id()), object.values(), null);
        }
        else
        {
            final byte[] bytes = resources.readBytes(object.file(), JsonReader.DEFAULT_MAX_DOCUMENT_SIZE);
            final JsonValue root = new JsonReader().read(bytes, object.file().path());
            final JsonObject traits = getObject(root, TRAITS);
            for (int i = 0; traits != null && i < traits.size(); i++)
            {
                final String trait = traits.getKey(i);
                final Schema schema = registry.getTraits().has(trait)
                                      ? registry.getTraits().getSchema(trait)
                                      : null;
                addRows(rows, SLASH + trait, schema, getObject(object.values(), trait), getObject(traits, trait));
            }
        }
        return rows;
    }

    /**
     * Returns the value of a text typed in a row.
     *
     * @param parameter The parameter of the row.
     * @param text The text typed.
     * @return The value: a text, a choice, a key, an id or a color as a JSON string; any other value read as JSON.
     * @throws com.b3dgs.lionengine.DefinitionException If the text of a value that is not a string is not valid JSON.
     */
    static JsonValue toValue(Parameter<?> parameter, String text)
    {
        return isText(parameter) ? ValueText.string(text) : ValueText.read(text.strip());
    }

    /**
     * Tells whether a parameter takes a JSON string.
     *
     * @param parameter The parameter.
     * @return {@code true} for a text, a choice, a resource key, a registry id or a color.
     */
    static boolean isText(Parameter<?> parameter)
    {
        final Parameter.Type type = parameter.getType();
        final boolean name = type == Parameter.Type.TEXT || type == Parameter.Type.CHOICE;
        final boolean reference = type == Parameter.Type.RESOURCE_KEY || type == Parameter.Type.REGISTRY_ID;
        return name || reference || type == Parameter.Type.COLOR;
    }

    /**
     * Adds the rows of the parameters of a schema.
     *
     * @param rows The rows.
     * @param holder The pointer of the object holding the values in the values of the placed object, empty for them.
     * @param schema The schema, {@code null} for none.
     * @param written The values written over the definition, {@code null} if none.
     * @param defined The values of the definition file, {@code null} if none.
     */
    private static void addRows(List<Row> rows, String holder, Schema schema, JsonObject written, JsonObject defined)
    {
        for (int i = 0; schema != null && i < schema.getCount(); i++)
        {
            final Parameter<?> parameter = schema.get(i);
            final String name = parameter.getName();
            rows.add(new Row(holder + SLASH + name, parameter, getValue(written, name), getValue(defined, name)));
        }
    }

    /**
     * Returns an object member of a value.
     *
     * @param value The value, {@code null} for none.
     * @param key The key of the member.
     * @return The member, {@code null} if the value is not an object or its member is not an object.
     */
    private static JsonObject getObject(JsonValue value, String key)
    {
        final JsonValue member = getValue(value, key);
        return member != null && member.getKind() == JsonValue.Kind.OBJECT ? member.asObject() : null;
    }

    /**
     * Returns a member of a value.
     *
     * @param value The value, {@code null} for none.
     * @param key The key of the member.
     * @return The member, {@code null} if the value is not an object or has no such member.
     */
    private static JsonValue getValue(JsonValue value, String key)
    {
        JsonValue member = null;
        if (value != null && value.getKind() == JsonValue.Kind.OBJECT && value.asObject().has(key))
        {
            member = value.asObject().get(key);
        }
        return member;
    }

    /**
     * Returns the text of a value of a placed object: the value written, else the value of the definition file, else
     * the default of the parameter.
     *
     * @param parameter The parameter of the value.
     * @param written The value written over the definition in the level, {@code null} if none.
     * @param defined The value of the definition file, {@code null} if none.
     * @return The text, a string as is and any other value as JSON; empty without value.
     */
    static String getText(Parameter<?> parameter, JsonValue written, JsonValue defined)
    {
        final String text;
        if (written != null)
        {
            text = toText(written);
        }
        else if (defined != null)
        {
            text = toText(defined);
        }
        else
        {
            text = getDefault(parameter);
        }
        return text;
    }

    /**
     * Returns the text of a value: a string as itself, any other value as its JSON text on one line when it fits.
     *
     * @param value The value.
     * @return The text.
     */
    private static String toText(JsonValue value)
    {
        return value.getKind() == JsonValue.Kind.STRING ? value.asString() : ValueText.of(value).strip();
    }

    /**
     * Returns the text of the default of a parameter.
     *
     * @param parameter The parameter.
     * @return The text, a color as {@code #RRGGBB} or {@code #AARRGGBB}; empty without default.
     */
    private static String getDefault(Parameter<?> parameter)
    {
        final Object value = parameter.getDefault();
        final String text;
        if (value instanceof final Integer color && parameter.getType() == Parameter.Type.COLOR)
        {
            text = ValueText.color(color.intValue(), false);
        }
        else
        {
            text = value == null ? "" : String.valueOf(value);
        }
        return text;
    }

    /**
     * Private constructor.
     */
    private ObjectValues()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * A value of a placed object.
     *
     * @param path The JSON Pointer of the value in the {@code values} of the object: {@code /<trait>/<parameter>} for
     *            an object file, {@code /<parameter>} for a registry id.
     * @param parameter The parameter of the value.
     * @param written The value written over the definition in the level, {@code null} if none.
     * @param defined The value of the definition file, {@code null} if none.
     */
    record Row(String path, Parameter<?> parameter, JsonValue written, JsonValue defined)
    {
        /**
         * Tells whether the value is written over the definition.
         *
         * @return {@code true} if the level writes it.
         */
        boolean isWritten()
        {
            return written != null;
        }

        /**
         * Returns the text of the value: the value written, else the value of the file, else the default of the
         * parameter.
         *
         * @return The text, a string as is and any other value as JSON; empty without value.
         */
        String getText()
        {
            return ObjectValues.getText(parameter, written, defined);
        }
    }
}
