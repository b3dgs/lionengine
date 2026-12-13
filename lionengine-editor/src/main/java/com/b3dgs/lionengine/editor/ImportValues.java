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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Turns the properties of an imported object into the values of the definition its entry of the import table names
 * (level-format.md decisions 15 and 16).
 *
 * <p>
 * A property the schema of the definition names becomes a typed value, converted from its text by the type of its
 * parameter: a whole number for an integer, a number for a real, {@code true} or {@code false} for a boolean, the text
 * for a text, a choice, a resource key, a registry id or a color, and the text read as JSON for any other type (an
 * object, a map, a range, a union, a free value, a list given as one text); the elements of an LDtk array field for a
 * list, each by the type of its elements. The value is then read by its parameter, which checks its range, its choices
 * and its form. For a registry id, the schema is the one of its object kind; for an object file, the schemas of the
 * traits the file names, in their order in the file: a property names the parameter of the first trait that has a
 * parameter of its name, and its value goes under the id of that trait, as the values of an object of a file hold
 * them. The property whose value selects the entry is not a value.
 * </p>
 *
 * <p>
 * Left out, each as an {@link ImportNote}: a property no parameter names, a value its parameter refuses, a reference
 * to another entity. The values are checked again with the whole level when the import is checked.
 * </p>
 */
final class ImportValues
{
    /** Reason of a property no parameter names. */
    static final String NO_PARAMETER = "no parameter of its definition reads it";
    /** Reason of a reference to another entity. */
    static final String REFERENCE = "a reference to another entity, which a level cannot hold";
    /** Reason of a value its parameter refuses, followed by the error. */
    static final String REFUSED = "refused by its parameter: ";
    /** Error of a text that is not a value of the type of its parameter, followed by the type. */
    private static final String NOT_A_VALUE = "not a value of type ";
    /** The trait of the values of an object kind, which are not under a trait id. */
    private static final String KIND = "";

    /**
     * Returns the text of the elements of an array field.
     *
     * @param elements The elements.
     * @return {@code [a, b, c]}.
     */
    static String text(List<String> elements)
    {
        return "[" + String.join(", ", elements) + "]";
    }

    /**
     * Returns the index of the parameter of a name in a schema.
     *
     * @param schema The schema, {@code null} for none.
     * @param name The name.
     * @return The index of the parameter, {@code -1} if the schema has none of that name.
     */
    private static int indexOf(Schema schema, String name)
    {
        int index = -1;
        if (schema != null)
        {
            final int count = schema.getCount();
            for (int i = 0; index < 0 && i < count; i++)
            {
                if (schema.get(i).getName().equals(name))
                {
                    index = i;
                }
            }
        }
        return index;
    }

    /**
     * Tells whether a list holds a text.
     *
     * @param texts The list.
     * @param text The text.
     * @return {@code true} if one element is equal to the text.
     */
    private static boolean contains(List<String> texts, String text)
    {
        boolean found = false;
        final int count = texts.size();
        for (int i = 0; !found && i < count; i++)
        {
            found = texts.get(i).equals(text);
        }
        return found;
    }

    /**
     * Describes why a parameter refuses a value.
     *
     * @param exception The error of the conversion or of the parameter.
     * @param parameter The parameter.
     * @return The error of the parameter without its location, or the type the text is not a value of.
     */
    private static String reason(RuntimeException exception, Parameter<?> parameter)
    {
        final String reason;
        if (exception instanceof final DefinitionException error)
        {
            reason = Diagnostics.description(error);
        }
        else
        {
            reason = NOT_A_VALUE + parameter.getType();
        }
        return REFUSED + reason;
    }

    /** The registry, which gives the trait factories and the object kinds of the game. */
    private final EditorRegistry registry;
    /** The resources of the level, which hold its object files. */
    private final Resources resources;
    /** The name of the values built, the level file. */
    private final String source;
    /** The reader of the texts and of the values built. */
    private final JsonReader reader = new JsonReader();

    /**
     * Creates the converter.
     *
     * @param registry The registry of the game.
     * @param resources The resources of the level, which hold its object files.
     * @param source The name of the level file, the source of the values built.
     */
    ImportValues(EditorRegistry registry, Resources resources, String source)
    {
        super();

        this.registry = registry;
        this.resources = resources;
        this.source = source;
    }

    /**
     * Converts the properties of an object to the values of the definition of its entry.
     *
     * @param entry The entry of the import table the object matches.
     * @param object The object.
     * @param notes The list receiving a note for each property left out.
     * @return The values, an empty object if none.
     * @throws DefinitionException If the object file of the entry is not valid JSON.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the object file of the entry is missing.
     */
    JsonObject convert(LevelImport entry, SourceObject object, List<ImportNote> notes)
    {
        final List<String> traits = new ArrayList<>();
        final List<Schema> schemas = new ArrayList<>();
        if (entry.id() == null)
        {
            readTraits(entry.file(), traits, schemas);
        }
        else
        {
            traits.add(KIND);
            schemas.add(registry.getLevelObjectSchema(entry.id()));
        }
        final Map<String, Map<String, JsonValue>> values = new LinkedHashMap<>();
        for (final Map.Entry<String, String> property : object.properties().entrySet())
        {
            final String name = property.getKey();
            if (!name.equals(entry.property()))
            {
                final Member member = new Member(name, property.getValue(), null, isReference(object, name));
                add(member, traits, schemas, values, notes);
            }
        }
        for (final Map.Entry<String, List<String>> array : object.arrays().entrySet())
        {
            final String name = array.getKey();
            final List<String> elements = array.getValue();
            add(new Member(name, text(elements), elements, isReference(object, name)), traits, schemas, values, notes);
        }
        return build(traits, values, entry.id() != null);
    }

    /**
     * Tells whether a property of an object names another entity.
     *
     * @param object The object.
     * @param name The name of the property.
     * @return {@code true} for a reference.
     */
    private static boolean isReference(SourceObject object, String name)
    {
        return object.references().contains(name);
    }

    /**
     * Converts a property, or notes why it is left out.
     *
     * @param member The property.
     * @param traits The traits of the definition, {@link #KIND} alone for an object kind.
     * @param schemas The schema of each trait, {@code null} for none.
     * @param values The values converted, by trait, then by parameter.
     * @param notes The notes.
     */
    private void add(Member member,
                     List<String> traits,
                     List<Schema> schemas,
                     Map<String, Map<String, JsonValue>> values,
                     List<ImportNote> notes)
    {
        int trait = -1;
        int index = -1;
        final int count = traits.size();
        for (int i = 0; index < 0 && i < count; i++)
        {
            index = indexOf(schemas.get(i), member.name());
            trait = i;
        }
        if (member.reference())
        {
            notes.add(new ImportNote(member.name(), member.text(), REFERENCE));
        }
        else if (index < 0)
        {
            notes.add(new ImportNote(member.name(), member.text(), NO_PARAMETER));
        }
        else
        {
            final Parameter<?> parameter = schemas.get(trait).get(index);
            try
            {
                final JsonValue value = value(parameter, member);
                values.computeIfAbsent(traits.get(trait), key -> new LinkedHashMap<>()).put(member.name(), value);
            }
            catch (final IllegalArgumentException | DefinitionException exception)
            {
                notes.add(new ImportNote(member.name(), member.text(), reason(exception, parameter)));
            }
        }
    }

    /**
     * Converts a property to the value of its parameter, then reads it by its parameter.
     *
     * @param parameter The parameter.
     * @param member The property.
     * @return The value.
     * @throws IllegalArgumentException If the text is not a value of the type of the parameter.
     * @throws DefinitionException If the parameter refuses the value, or a text read as JSON is not valid JSON.
     */
    private JsonValue value(Parameter<?> parameter, Member member)
    {
        final String name = parameter.getName();
        final JsonWriter writer = new JsonWriter();
        writer.beginObject().name(name);
        if (member.elements() == null)
        {
            writeText(writer, parameter, member.text());
        }
        else if (parameter.getType() == Parameter.Type.LIST)
        {
            writer.beginArray();
            final List<String> elements = member.elements();
            final int count = elements.size();
            for (int i = 0; i < count; i++)
            {
                writeText(writer, parameter.getElement(), elements.get(i));
            }
            writer.endArray();
        }
        else
        {
            throw new IllegalArgumentException(NOT_A_VALUE + parameter.getType());
        }
        writer.endObject();
        final JsonObject single = reader.read(writer.toBytes(), source).asObject();
        parameter.read(new Configuration(single));
        return single.get(name);
    }

    /**
     * Writes the value of a text by the type of its parameter.
     *
     * @param writer The writer, at the place of the value.
     * @param parameter The parameter.
     * @param text The text.
     * @throws IllegalArgumentException If the text is not a value of the type of the parameter.
     * @throws DefinitionException If a text read as JSON is not valid JSON.
     */
    private void writeText(JsonWriter writer, Parameter<?> parameter, String text)
    {
        switch (parameter.getType())
        {
            case INTEGER, LONG -> writer.value(Long.parseLong(text));
            case REAL -> writer.value(Double.parseDouble(text));
            case BOOLEAN -> writer.value(readBoolean(text));
            case TEXT, CHOICE, RESOURCE_KEY, REGISTRY_ID, COLOR -> writer.value(text);
            default -> JsonTree.write(writer, reader.read(text, source));
        }
    }

    /**
     * Reads a boolean.
     *
     * @param text The text.
     * @return The boolean.
     * @throws IllegalArgumentException If the text is neither {@code true} nor {@code false}.
     */
    private static boolean readBoolean(String text)
    {
        final boolean value = Boolean.parseBoolean(text);
        if (!value && !Boolean.FALSE.toString().equals(text))
        {
            throw new IllegalArgumentException(text);
        }
        return value;
    }

    /**
     * Reads the trait ids an object file names, in their order, with their schemas.
     *
     * @param file The key of the object file.
     * @param traits The list receiving the trait ids.
     * @param schemas The list receiving the schema of each trait, {@code null} for a trait the registry does not
     *            know or whose factory declares none.
     * @throws DefinitionException If the file is not valid JSON.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the file is missing.
     */
    private void readTraits(ResourceKey file, List<String> traits, List<Schema> schemas)
    {
        final JsonValue root = reader.read(resources.readBytes(file, reader.getMaxDocumentSize()), file.path());
        JsonValue members = null;
        if (root.getKind() == JsonValue.Kind.OBJECT)
        {
            members = root.asObject().get(ObjectDefinition.TRAITS);
        }
        if (members != null && members.getKind() == JsonValue.Kind.OBJECT)
        {
            final JsonObject object = members.asObject();
            final List<String> known = registry.getTraits().getIds();
            final int count = object.size();
            for (int i = 0; i < count; i++)
            {
                final String trait = object.getKey(i);
                traits.add(trait);
                schemas.add(contains(known, trait) ? registry.getTraits().getSchema(trait) : null);
            }
        }
    }

    /**
     * Builds the values of an object.
     *
     * @param traits The traits of the definition, in their order.
     * @param values The values converted, by trait, then by parameter.
     * @param kind {@code true} for the values of an object kind, {@code false} for those of an object file, by trait.
     * @return The values.
     */
    private JsonObject build(List<String> traits, Map<String, Map<String, JsonValue>> values, boolean kind)
    {
        final JsonWriter writer = new JsonWriter();
        writer.beginObject();
        final int count = traits.size();
        for (int i = 0; i < count; i++)
        {
            final Map<String, JsonValue> members = values.get(traits.get(i));
            if (members != null)
            {
                if (!kind)
                {
                    writer.name(traits.get(i)).beginObject();
                }
                for (final Map.Entry<String, JsonValue> member : members.entrySet())
                {
                    writer.name(member.getKey());
                    JsonTree.write(writer, member.getValue());
                }
                if (!kind)
                {
                    writer.endObject();
                }
            }
        }
        writer.endObject();
        return reader.read(writer.toBytes(), source).asObject();
    }

    /**
     * A property of an object, or an array field of an entity.
     *
     * @param name The name.
     * @param text The text of its value.
     * @param elements The texts of the elements of an array field, {@code null} for a property.
     * @param reference {@code true} if it names another entity.
     */
    private record Member(String name, String text, List<String> elements, boolean reference)
    {
    }
}
