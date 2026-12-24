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
package com.b3dgs.lionengine.graphics;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;

/**
 * Tests that {@link ParticleSchema} says what {@link ParticleDefinitionFile} reads: every declared member is read, each
 * default is the one of the builder, each range holds its default and refuses the value outside it, as the file did
 * before its schema (REQ-PART-004, REQ-EDIT-002, ADR-0211, ADR-0331).
 *
 * <p>
 * The file is read with its own fields, not through the parameters, so the contract suite of schemas cannot be bound to
 * it (a number or a range, the dotted name of a member of a group): this test is the check of the schema against the
 * reader.
 * </p>
 */
final class ParticleSchemaTest
{
    /** Source of the documents. */
    private static final String SOURCE = "particles/schema.json";

    /**
     * Reads a document with the reader of the file.
     *
     * @param text The document.
     * @return The definition.
     */
    private static ParticleDefinition read(String text)
    {
        final JsonObject root = new JsonReader().read(text, SOURCE).asObject();
        return ParticleDefinitionFile.read(root);
    }

    /**
     * Writes a value of a parameter as JSON.
     *
     * @param parameter The parameter.
     * @param value The value.
     * @return The JSON text.
     */
    private static String write(Parameter<?> parameter, Object value)
    {
        final String text;
        if (parameter.getType() == Parameter.Type.COLOR)
        {
            text = String.format("\"#%06X\"", Integer.valueOf(((Integer) value).intValue() & 0xFFFFFF));
        }
        else if (parameter.getType() == Parameter.Type.LIST)
        {
            final StringBuilder list = new StringBuilder("[");
            for (final Object element : (List<?>) value)
            {
                if (list.length() > 1)
                {
                    list.append(", ");
                }
                list.append(element);
            }
            text = list.append(']').toString();
        }
        else if (value instanceof String)
        {
            text = '"' + value.toString() + '"';
        }
        else
        {
            text = String.valueOf(value).toLowerCase(Locale.ROOT);
        }
        return text;
    }

    /**
     * Writes the members of a schema with their defaults, the required ones with their first value.
     *
     * @param schema The schema.
     * @return The JSON object.
     */
    private static String write(Schema schema)
    {
        final StringBuilder text = new StringBuilder("{");
        for (int i = 0; i < schema.getCount(); i++)
        {
            final Parameter<?> parameter = schema.get(i);
            if (i > 0)
            {
                text.append(", ");
            }
            text.append('"').append(parameter.getName()).append("\": ").append(writeMember(parameter));
        }
        return text.append('}').toString();
    }

    /**
     * Writes the value of a member: its default, a nested object from its schema, or the first value of a choice.
     *
     * @param parameter The parameter.
     * @return The JSON value.
     */
    private static String writeMember(Parameter<?> parameter)
    {
        final String text;
        if (parameter.getType() == Parameter.Type.OBJECT)
        {
            text = write(parameter.getSchema());
        }
        else if (parameter.getDefault() != null)
        {
            text = write(parameter, parameter.getDefault());
        }
        else if (parameter.getType() == Parameter.Type.CHOICE)
        {
            text = write(parameter, parameter.getChoices().get(0));
        }
        else
        {
            text = write(parameter, parameter.getMin());
        }
        return text;
    }

    /**
     * Describes a definition, every value it holds.
     *
     * @param definition The definition.
     * @return The description.
     */
    private static String describe(ParticleDefinition definition)
    {
        return List.of(definition.getRate(),
                       definition.getArea(),
                       definition.getAreaWidth(),
                       definition.getAreaHeight(),
                       definition.getDirection(),
                       definition.getSpread(),
                       definition.getSpeed(),
                       definition.getLife(),
                       definition.getGravityX(),
                       definition.getGravityY(),
                       definition.getDrag(),
                       definition.getContact(),
                       definition.getBounces(),
                       definition.getRestitution(),
                       definition.getFriction(),
                       definition.getSizeStart(),
                       definition.getSizeEnd(),
                       definition.getColorStart(),
                       definition.getColorEnd(),
                       definition.getOpacityStart(),
                       definition.getOpacityEnd(),
                       definition.getEasing(),
                       definition.getRotation(),
                       definition.getSpin(),
                       definition.isAligned(),
                       definition.getFirstFrame(),
                       definition.getLastFrame(),
                       definition.getFrames(),
                       definition.getBlend())
                   .toString();
    }

    /**
     * Collects the paths of the members of a schema with a number range or a list of choices, with the member.
     *
     * @param schema The schema.
     * @param path The path of the schema, empty for the file.
     * @param paths The receiver.
     */
    private static void collect(Schema schema, String path, Map<String, Parameter<?>> paths)
    {
        for (int i = 0; i < schema.getCount(); i++)
        {
            final Parameter<?> parameter = schema.get(i);
            if (parameter.getType() == Parameter.Type.OBJECT)
            {
                collect(parameter.getSchema(), path + parameter.getName() + '.', paths);
            }
            else
            {
                paths.put(path + parameter.getName(), parameter);
            }
        }
    }

    /**
     * Writes a document with every default but one value, given by its path.
     *
     * @param schema The schema.
     * @param path The path of the schema.
     * @param target The path of the value to replace.
     * @param value The JSON text of the value.
     * @return The JSON object.
     */
    private static String replace(Schema schema, String path, String target, String value)
    {
        final StringBuilder text = new StringBuilder("{");
        for (int i = 0; i < schema.getCount(); i++)
        {
            final Parameter<?> parameter = schema.get(i);
            final String member = path + parameter.getName();
            if (i > 0)
            {
                text.append(", ");
            }
            text.append('"').append(parameter.getName()).append("\": ");
            if (member.equals(target))
            {
                text.append(value);
            }
            else if (parameter.getType() == Parameter.Type.OBJECT)
            {
                text.append(replace(parameter.getSchema(), member + '.', target, value));
            }
            else
            {
                text.append(writeMember(parameter));
            }
        }
        return text.append('}').toString();
    }

    /**
     * A file with every declared member at its default is read, and gives the definition of the builder: every member
     * is read, each default is the one of the builder.
     */
    @Test
    void testDefaults()
    {
        final String text = write(ParticleSchema.SCHEMA);

        assertEquals(describe(new ParticleDefinitionBuilder().build()), describe(read(text)), text);
    }

    /**
     * The basic parameters are the top-level numbers of the feel of an emission, and no other member of the schema,
     * nested members included.
     */
    @Test
    void testBasic()
    {
        final Map<String, Parameter<?>> paths = new LinkedHashMap<>();
        collect(ParticleSchema.SCHEMA, "", paths);
        final List<String> basic = new java.util.ArrayList<>();
        for (final Map.Entry<String, Parameter<?>> entry : paths.entrySet())
        {
            if (entry.getValue().isBasic())
            {
                basic.add(entry.getKey());
            }
        }

        assertEquals(List.of("rate", "speed", "life", "gravity", "drag"), basic);
    }

    /**
     * The members of a group are those of the schema: a member outside it is refused.
     */
    @Test
    void testUnknownMember()
    {
        final String text = write(ParticleSchema.SCHEMA);

        final String extra = text.substring(0, text.length() - 1) + ", \"extra\": 1}";
        assertThrows(DefinitionException.class, () -> read(extra));
    }

    /**
     * Every range holds its default, and the value just outside it is refused by the reader.
     */
    @Test
    void testRanges()
    {
        final Map<String, Parameter<?>> paths = new LinkedHashMap<>();
        collect(ParticleSchema.SCHEMA, "", paths);
        int checked = 0;
        for (final Map.Entry<String, Parameter<?>> entry : paths.entrySet())
        {
            final Parameter<?> parameter = entry.getValue();
            if (parameter.getMin() != null && parameter.getType() == Parameter.Type.REAL)
            {
                final double min = parameter.getMin().doubleValue();
                assertTrue(((Double) parameter.getDefault()).doubleValue() >= min, entry.getKey());
                assertRefused(entry.getKey(), String.valueOf(Math.min(-1.0, min - 1.0)));
                checked++;
            }
            if (parameter.getMax() != null && parameter.getType() == Parameter.Type.REAL)
            {
                final double max = parameter.getMax().doubleValue();
                assertTrue(((Double) parameter.getDefault()).doubleValue() <= max, entry.getKey());
                assertRefused(entry.getKey(), String.valueOf(max + 1.0));
                checked++;
            }
        }
        assertTrue(checked > 0);
    }

    /**
     * A name that is not one of a choice is refused by the reader.
     */
    @Test
    void testChoices()
    {
        final Map<String, Parameter<?>> paths = new LinkedHashMap<>();
        collect(ParticleSchema.SCHEMA, "", paths);
        for (final Map.Entry<String, Parameter<?>> entry : paths.entrySet())
        {
            final Parameter<?> parameter = entry.getValue();
            if (parameter.getType() == Parameter.Type.CHOICE && !"format".equals(entry.getKey()))
            {
                assertFalse(parameter.getChoices().contains("unknown"), entry.getKey());
                assertRefused(entry.getKey(), "\"unknown\"");
                for (final String name : parameter.getChoices())
                {
                    final String text = replace(ParticleSchema.SCHEMA, "", entry.getKey(), '"' + name + '"');
                    assertDoesNotThrow(() -> read(text), entry.getKey() + ' ' + name);
                }
            }
        }
    }

    /**
     * Checks that a value is refused at a path.
     *
     * @param path The path of the member.
     * @param value The JSON text of the value.
     */
    private static void assertRefused(String path, String value)
    {
        final String text = replace(ParticleSchema.SCHEMA, "", path, value);

        assertThrows(DefinitionException.class, () -> read(text), path + ' ' + value);
    }
}
