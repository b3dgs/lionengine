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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.inventory.ItemCatalog;
import com.b3dgs.lionengine.inventory.ui.PanelLayout;

/**
 * Tests of the editor registry: the formats, their readers and schemas, the names refused, and the extension of the
 * engine modules (ADR-0334 decision 5, editor-command-line.md).
 */
final class EditorRegistryTest
{
    /** A reader that accepts every file. */
    private static final FormatReader ACCEPT = file ->
    {
        // Accepts every file.
    };

    /**
     * Test the registration of formats with and without schema.
     */
    @Test
    void testFormats()
    {
        final EditorRegistry registry = new EditorRegistry();
        final Schema schema = new Schema();
        registry.addFormat("game.level", ACCEPT);
        registry.addFormat("game.items-2_b", schema, ACCEPT);

        assertEquals(List.of("game.level", "game.items-2_b"), registry.getFormats());
        assertSame(ACCEPT, registry.getReader("game.level"));
        assertNull(registry.getSchema("game.level"));
        assertSame(schema, registry.getSchema("game.items-2_b"));
        assertNull(registry.getReader("game.other"));
        assertNull(registry.getReader(null));
        assertThrows(UnsupportedOperationException.class, () -> registry.getFormats().clear());
        assertThrows(IllegalArgumentException.class, () -> registry.addFormat("game.level", ACCEPT));
        assertThrows(IllegalArgumentException.class, () -> registry.addFormat("game.null", null));
        assertThrows(IllegalArgumentException.class, () -> registry.addFormat("game.none", null, ACCEPT));
        assertEquals(2, registry.getFormats().size());
    }

    /**
     * Test the format names refused.
     *
     * @param format The format name.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "", "Game.level", "1game", ".game", "game/level", "game:level", "game level", "game.Level"
    })
    void testInvalidFormat(String format)
    {
        final EditorRegistry registry = new EditorRegistry();

        assertThrows(IllegalArgumentException.class, () -> registry.addFormat(format, ACCEPT));
        assertFalse(EditorRegistry.isValidFormat(format));
    }

    /**
     * Test a null format name.
     */
    @Test
    void testNullFormat()
    {
        assertFalse(EditorRegistry.isValidFormat(null));
        assertTrue(EditorRegistry.isValidFormat("a"));
    }

    /**
     * Test the extension of the engine modules: the standard trait ids and the engine formats.
     */
    @Test
    void testEngineExtension()
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);

        assertEquals(List.of("lionengine:transformable",
                             "lionengine:movable",
                             "lionengine:gravity",
                             "lionengine:jumpable",
                             "lionengine:collidable",
                             "lionengine:lifetime",
                             "lionengine:steerer",
                             "lionengine:depth",
                             "lionengine:track-rider",
                             "lionengine:rigid-body"),
                     registry.getTraits().getIds());
        assertEquals(List.of(ObjectDefinition.FORMAT,
                             "lionengine.particles",
                             "lionengine.items",
                             "lionengine.panel",
                             "lionengine.strings"),
                     registry.getFormats());
        assertSame(ObjectDefinition.getSchema(), registry.getSchema(ObjectDefinition.FORMAT));
        assertSame(ParticleLoader.getSchema(), registry.getSchema(ParticleLoader.FORMAT));
        assertSame(ItemCatalog.getSchema(), registry.getSchema(ItemCatalog.FORMAT));
        assertSame(PanelLayout.getSchema(), registry.getSchema(PanelLayout.FORMAT));
        assertNull(registry.getSchema(StringTable.FORMAT));
        assertEquals(registry.getTraits().getIds().size(), registry.getWorld().getTraitTypeCount());
    }
}
