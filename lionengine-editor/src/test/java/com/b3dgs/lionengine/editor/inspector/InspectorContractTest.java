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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.ecs.TraitType;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.editor.Workspace;

/**
 * Contract tests of the inspector model (desktop-editor.md, "Inspector model", ADR-0362): the rows of the schema of
 * every format the {@link EngineExtension} registers and of every standard trait, each parameter given the row of its
 * kind, none read-only; a registered object whose id has no schema read-only; changes of an object definition and of a
 * particle file of the examples accepted by their documents, a value out of range refused with its field.
 */
final class InspectorContractTest
{
    /** The id of a trait without schema. */
    private static final String PLAIN = "test:plain";
    /** The id of the movable trait. */
    private static final String MOVABLE = "lionengine:movable";
    /** An object definition with the movable trait and a trait without schema. */
    private static final String OBJECT = """
        {
          "format": "lionengine.object",
          "version": 1,
          "traits": {
            "lionengine:movable": {"velocityX": 1.0},
            "test:plain": {}
          }
        }
        """;
    /** The dust particle file of the examples. */
    private static final File DUST = new File("../lionengine-examples/src/main/resources/"
                                              + "com/b3dgs/lionengine/examples/editor/particles/dust.json");

    /**
     * Returns the schemas of the formats of the engine and of its standard traits.
     *
     * @return The name of each schema and the schema.
     */
    static Stream<Object[]> schemas()
    {
        final EditorRegistry registry = engine();
        final List<Object[]> schemas = new ArrayList<>();
        for (final String format : registry.getFormats())
        {
            if (registry.getSchema(format) != null)
            {
                schemas.add(new Object[]
                {
                    format, registry.getSchema(format)
                });
            }
        }
        for (final String trait : registry.getTraits().getIds())
        {
            schemas.add(new Object[]
            {
                trait, registry.getTraits().getSchema(trait)
            });
        }
        return schemas.stream();
    }

    /**
     * Creates a registry with the extension of the engine modules.
     *
     * @return The registry.
     */
    private static EditorRegistry engine()
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        return registry;
    }

    /**
     * Returns the kind of the row of a parameter.
     *
     * @param parameter The parameter.
     * @return The kind of its type, {@link RowKind#GROUP} for an object with a schema.
     */
    private static RowKind kindOf(Parameter<?> parameter)
    {
        final RowKind kind;
        if (parameter.getType() == Parameter.Type.OBJECT)
        {
            kind = parameter.getSchema() == null ? RowKind.READ_ONLY : RowKind.GROUP;
        }
        else
        {
            kind = RowKind.valueOf(parameter.getType().name());
        }
        return kind;
    }

    /**
     * Checks the rows of a schema: one row of its kind per parameter (the header of a file left out), one row per group
     * of alternatives, the rows of the members of a group and the items of a range, none read-only.
     *
     * @param schema The schema.
     * @param all The rows.
     * @param file {@code true} for the schema of a file.
     * @return The number of rows checked.
     */
    private static int check(Schema schema, List<InspectorRow> all, boolean file)
    {
        final List<InspectorRow> rows = new ArrayList<>();
        for (final InspectorRow row : all)
        {
            if (row.getKind() != RowKind.ALTERNATIVES)
            {
                rows.add(row);
            }
        }
        int count = 0;
        int index = 0;
        for (int i = 0; i < schema.getCount(); i++)
        {
            final Parameter<?> parameter = schema.get(i);
            final String name = parameter.getName();
            final boolean header = file && (Configuration.FORMAT.equals(name) || Configuration.VERSION.equals(name));
            if (!header && SchemaQueries.alternativesOf(schema, parameter) == null)
            {
                final InspectorRow row = rows.get(index++);
                assertEquals(kindOf(parameter), row.getKind(), name);
                assertEquals(parameter, row.getParameter(), name);
                count += 1 + checkBelow(parameter, row);
            }
        }
        for (final InspectorRow row : rows)
        {
            assertNotEquals(RowKind.READ_ONLY, row.getKind(), row.getName());
        }
        assertEquals(index, rows.size());
        assertEquals(schema.getAlternativesCount(), all.size() - rows.size());
        return count;
    }

    /**
     * Checks the rows below a row.
     *
     * @param parameter The parameter of the row.
     * @param row The row.
     * @return The number of rows checked.
     */
    private static int checkBelow(Parameter<?> parameter, InspectorRow row)
    {
        int count = 0;
        if (row.getKind() == RowKind.GROUP)
        {
            count = check(parameter.getSchema(), row.getRows(), false);
        }
        else if (row.getKind() == RowKind.RANGE)
        {
            assertEquals(2, row.getRows().size());
            assertEquals(kindOf(parameter.getElement()), row.getRows().get(0).getKind());
            assertNotNull(row.getStep());
            count = 2;
        }
        return count;
    }

    /**
     * Test the rows of the schema of every format of the engine and of every standard trait, without document.
     *
     * @param name The name of the format or the trait.
     * @param schema Its schema.
     */
    @ParameterizedTest
    @MethodSource("schemas")
    void testSchema(String name, Schema schema)
    {
        final RowBuilder builder = new RowBuilder(engine(), null, false);

        final List<InspectorRow> rows = builder.build(schema);

        assertTrue(check(schema, rows, true) > 0, name);
    }

    /**
     * Test an object definition: its traits a map of registered objects, the rows of the schema of each trait, a
     * trait without schema read-only; a change of a parameter of a trait, a value refused naming its field, a trait
     * added.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testObjectDefinition(@TempDir Path temp) throws IOException
    {
        final EditorRegistry registry = engine();
        registry.getTraits().register(PLAIN, registry.getWorld().register(new Plain()), parameters -> trait ->
        {
            // Nothing to initialize.
        });
        final Workspace workspace = Kinds.open(temp, registry, "bomb.json", OBJECT);
        final InspectorModel model = new InspectorModel(workspace, Kinds.file(temp, "bomb.json"));
        final InspectorRow traits = Kinds.row(model, "traits");

        assertEquals(RowKind.MAP, traits.getKind());
        assertEquals(registry.getTraits().getIds(), traits.getChoices());
        assertEquals(RowKind.REGISTERED, Kinds.row(model, MOVABLE).getKind());
        assertEquals(RowKind.READ_ONLY, Kinds.row(model, PLAIN).getKind());
        assertEquals(List.of("velocityX", "velocityY", "maxSpeed"), names(Kinds.row(model, MOVABLE).getRows()));
        final OperationGroup group = model.change(Kinds.row(model, "maxSpeed"), Double.valueOf(3.0));
        assertEquals(List.of("add /traits/lionengine:movable/maxSpeed 3.0"), Kinds.operations(group));
        assertEquals("maxSpeed", group.getLabel());

        final InspectorRow speed = Kinds.row(model, "maxSpeed");
        final Double negative = Double.valueOf(-1.0);
        final DefinitionException error = assertThrows(DefinitionException.class, () -> model.change(speed, negative));
        assertEquals("maxSpeed", error.getParameter());
        final InspectorRow plain = Kinds.row(model, PLAIN);
        assertThrows(IllegalStateException.class, () -> model.change(plain, negative));

        assertEquals(List.of("add /traits/lionengine:depth {}"),
                     Kinds.operations(model.put(Kinds.row(model, "traits"), "lionengine:depth", null)));
        assertEquals(RowKind.REGISTERED, Kinds.row(model, "lionengine:depth").getKind());
        model.setBasicOnly(true);
        assertEquals(List.of("traits"), names(model.getRows()));
    }

    /**
     * Test the dust particle file of the examples: a change of its drag accepted by the engine reader, a drag below
     * zero refused naming its field.
     *
     * @param temp The folder of the copy of the file.
     * @throws IOException If the file cannot be copied or read.
     */
    @Test
    void testParticles(@TempDir Path temp) throws IOException
    {
        final File dust = temp.resolve("dust.json").toFile();
        Files.copy(DUST.toPath(), dust.toPath());
        final Workspace workspace = new Workspace(engine(), List.of(temp.toFile()));
        workspace.open(dust);
        final InspectorModel model = new InspectorModel(workspace, dust);

        assertFalse(model.getRows().isEmpty());
        assertEquals(List.of("replace /drag 6.0"),
                     Kinds.operations(model.change(Kinds.row(model, "drag"), Double.valueOf(6.0))));
        assertEquals(6.0, workspace.getDocument(dust).getRoot().get("drag").asDouble());
        final InspectorRow drag = Kinds.row(model, "drag");
        final Double negative = Double.valueOf(-1.0);
        assertEquals("drag", assertThrows(DefinitionException.class, () -> model.change(drag, negative)).getParameter());
        assertEquals(List.of("replace /speed/1 1.25"),
                     Kinds.operations(model.change(Kinds.row(model, "speed.max"), Double.valueOf(1.25))));
    }

    /**
     * Returns the names of rows.
     *
     * @param rows The rows.
     * @return Their names, in order.
     */
    private static List<String> names(List<InspectorRow> rows)
    {
        final List<String> names = new ArrayList<>();
        for (final InspectorRow row : rows)
        {
            names.add(row.getName());
        }
        return names;
    }

    /**
     * The type of a trait without schema.
     */
    private static final class Plain implements TraitType<Object>
    {
        /**
         * Creates the type.
         */
        Plain()
        {
            super();
        }

        @Override
        public Object create()
        {
            return new Object();
        }

        @Override
        public void reset(Object trait)
        {
            // Nothing to reset.
        }
    }
}
