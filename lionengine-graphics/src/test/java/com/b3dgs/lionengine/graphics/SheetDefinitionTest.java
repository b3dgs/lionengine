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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Test the reading of the definition of a sheet without its image: no texture store, no image cache (ADR-0461).
 */
final class SheetDefinitionTest
{
    /** Key of the definition. */
    private static final ResourceKey KEY = new ResourceKey("sheets/hero.json");

    /** The provider, which has no image. */
    private final FakeResourceProvider provider = new FakeResourceProvider(false);
    /** The loader. */
    private final SheetLoader loader = new SheetLoader(new Resources(provider));

    /**
     * Creates the test.
     */
    SheetDefinitionTest()
    {
        super();
    }

    /**
     * Stores a definition of cells of 16 by 14 pixels.
     *
     * @param members The other members, with the comma before them.
     */
    private void define(String members)
    {
        provider.put(KEY, ("{\"format\": \"lionengine.sheet\", \"version\": 1, \"image\": \"sprites/hero.png\", "
                           + "\"cellWidth\": 16, \"cellHeight\": 14"
                           + members
                           + "}").getBytes(StandardCharsets.UTF_8));
    }

    /**
     * The definition gives the data of the sheet although its image is missing.
     */
    @Test
    void testRead()
    {
        define(", \"columns\": 3, \"margin\": 1, \"pivotY\": 13.5, \"animations\": {\"idle\": "
               + "{\"frames\": [0, 4], \"frameDuration\": 0.5, \"loop\": \"loop\"}}, "
               + "\"templates\": {\"red\": {\"#FF00FF\": \"#FF0000\"}}");

        final SheetDefinition definition = loader.read(KEY);

        assertEquals(new ResourceKey("sprites/hero.png"), definition.getImage());
        assertEquals(new SheetGrid(16, 14, 3, SheetGrid.DERIVED, 1, 0), definition.getGrid());
        assertEquals(8.0, definition.getPivotX());
        assertEquals(13.5, definition.getPivotY());
        assertEquals(List.of("idle"), List.copyOf(definition.getAnimations().keySet()));
        assertEquals(1.0, definition.getAnimations().get("idle").getDuration());
        assertEquals(ColorMapping.NONE.with(0xFFFF00FF, 0xFFFF0000), definition.getTemplates().get("red"));
        final Map<String, Animation> animations = definition.getAnimations();
        assertThrows(UnsupportedOperationException.class, animations::clear);
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * The check against the size of an image finds a grid that does not fit and a frame that is not a cell.
     */
    @Test
    void testCheck()
    {
        define(", \"animations\": {\"idle\": {\"frames\": [0, 4], \"frameDuration\": 0.5, \"loop\": \"loop\"}}");
        final SheetDefinition definition = loader.read(KEY);

        assertDoesNotThrow(() -> definition.check(48, 28));
        final DefinitionException frame = assertThrows(DefinitionException.class, () -> definition.check(32, 28));
        assertTrue(frame.getMessage().contains("Frame outside the sheet of 4 cells: 4"), frame.getMessage());
        final DefinitionException grid = assertThrows(DefinitionException.class, () -> definition.check(15, 28));
        assertEquals("cellWidth", grid.getParameter());
    }

    /**
     * A missing file, an invalid one and a {@code null} key are refused as by the load.
     */
    @Test
    void testRefused()
    {
        assertThrows(ResourceException.class, () -> loader.read(KEY));
        define(", \"unknown\": 1");
        assertThrows(DefinitionException.class, () -> loader.read(KEY));
        assertThrows(IllegalArgumentException.class, () -> loader.read(null));
    }
}
