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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;

/**
 * Tests of the keys a new entry of a map may still take ({@link InspectorRow#getKeyChoices()}, object-editors.md, "Data
 * of the game", ADR-0370): the trait ids of the registry not in an object definition file, the choices of a key not
 * written, none for a map whose keys are typed.
 */
final class InspectorKeyChoicesTest
{
    /** The id of the transformable trait. */
    private static final String TRANSFORMABLE = "lionengine:transformable";
    /** The id of the movable trait. */
    private static final String MOVABLE = "lionengine:movable";
    /** The id of the depth trait. */
    private static final String DEPTH = "lionengine:depth";
    /** The name of the map of the traits. */
    private static final String TRAITS = "traits";
    /** An object definition with two traits. */
    private static final String OBJECT = """
        {
          "format": "lionengine.object",
          "version": 1,
          "traits": {
            "lionengine:transformable": {},
            "lionengine:movable": {"velocityX": 1.0}
          }
        }
        """;
    /** The format of the file of a map keyed by choices. */
    private static final String KEYS = "test.keys";
    /** The schema of the file of a map keyed by choices. */
    private static final Schema SCHEMA = new Schema();
    /** The file of a map keyed by choices, one written. */
    private static final String CHOSEN = """
        {
          "format": "test.keys",
          "version": 1,
          "slots": {"a": 1}
        }
        """;

    static
    {
        SCHEMA.choice(Configuration.FORMAT, KEYS).description("Kind.").required();
        SCHEMA.integer(Configuration.VERSION).description("Version.").min(1).max(1).required();
        SCHEMA.integer("slots").map(Parameter.Type.CHOICE, "a", "b").description("Slots.").optional();
    }

    /**
     * Creates a registry with the engine extension.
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
     * Returns the ids of the registry less some.
     *
     * @param registry The registry.
     * @param written The ids left out.
     * @return The other ids, in the order of the registry.
     */
    private static List<String> without(EditorRegistry registry, String... written)
    {
        final List<String> ids = new ArrayList<>(registry.getTraits().getIds());
        ids.removeAll(List.of(written));
        return ids;
    }

    /**
     * Test the trait ids of the map of the traits of an object definition: every standard trait id offered, those
     * the file writes left out of the keys it may still take, an id added then left out too.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testTraitIds(@TempDir Path temp) throws IOException
    {
        final EditorRegistry registry = engine();
        final InspectorModel model = Kinds.model(temp, registry, OBJECT);
        final InspectorRow traits = Kinds.row(model, TRAITS);

        assertEquals(registry.getTraits().getIds(), traits.getChoices());
        assertEquals(without(registry, TRANSFORMABLE, MOVABLE), traits.getKeyChoices());
        assertTrue(traits.getKeyChoices().contains(DEPTH));
        assertTrue(traits.canAdd());

        model.put(traits, DEPTH, null);

        final InspectorRow added = Kinds.row(model, TRAITS);
        assertEquals(registry.getTraits().getIds(), added.getChoices());
        assertEquals(without(registry, TRANSFORMABLE, MOVABLE, DEPTH), added.getKeyChoices());
        assertFalse(Kinds.row(model, MOVABLE).getKeyChoices().contains(DEPTH));
        assertTrue(Kinds.row(model, MOVABLE).getKeyChoices().isEmpty());
    }

    /**
     * Test a map keyed by choices: the choice not written offered, then none once both are written, the add then
     * disabled.
     *
     * @param temp The folder of the files.
     * @throws IOException If a file cannot be written or read.
     */
    @Test
    void testChoiceKeys(@TempDir Path temp) throws IOException
    {
        final EditorRegistry registry = engine();
        registry.addFormat(KEYS, SCHEMA, file ->
        {
            // The document is checked by its schema only.
        });
        final InspectorModel model = Kinds.model(temp, registry, CHOSEN);

        assertEquals(List.of("a", "b"), Kinds.row(model, "slots").getChoices());
        assertEquals(List.of("b"), Kinds.row(model, "slots").getKeyChoices());
        assertTrue(Kinds.row(model, "slots").canAdd());

        model.put(Kinds.row(model, "slots"), "b", null);

        assertTrue(Kinds.row(model, "slots").getKeyChoices().isEmpty());
        assertFalse(Kinds.row(model, "slots").canAdd());
    }

    /**
     * Test a map whose keys are typed: no key offered, the add always enabled.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testTypedKeys(@TempDir Path temp) throws IOException
    {
        final InspectorRow weights = Kinds.row(Kinds.model(temp), "weights");

        assertTrue(weights.getChoices().isEmpty());
        assertTrue(weights.getKeyChoices().isEmpty());
        assertTrue(weights.canAdd());
    }
}
