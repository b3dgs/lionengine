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
package com.b3dgs.lionengine.showcase.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.editor.EditorExtension;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.LevelImport;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.showcase.meadow.app.Game;

/**
 * Tests the game data the editor launchers give for the object tab (REQ-EDIT-012, object-editors.md, "Data of the
 * game"): the scale of each game, the logical pixels per meter of its camera at zoom 1, and the sprites of its object
 * files.
 */
final class ShowcaseGameDataTest
{
    /** Tolerance of a scale, in pixels per meter. */
    private static final double EXACT = 0.0;

    /**
     * Returns the games with the scale of their camera, the logical width of 640 pixels over the view width in meters
     * of the play or match scene (Bog and Bone: the 16 pixels of a tile, the viewport being narrower than the frame;
     * Neon Rally: a court unit is a pixel; Copper Coast: the scale of its perspective at the roadster;
     * Crimson Fell: the closest view of its fight; Windfall
     * Ridge: its camera at zoom 1; the technical demos: their particles).
     *
     * @return The editor launcher of each game and its scale.
     */
    static Stream<Arguments> scales()
    {
        return Stream.of(Arguments.of(new NeonRallyEditor(), 1.0),
                         Arguments.of(new PearlPuffEditor(), 16.0),
                         Arguments.of(new FoxHopEditor(), 32.0),
                         Arguments.of(new StarMothEditor(), 32.0),
                         Arguments.of(new GrimHollowEditor(), 32.0),
                         Arguments.of(new BogAndBoneEditor(), 16.0),
                         Arguments.of(new CopperCoastEditor(), 62.5),
                         Arguments.of(new CrimsonFellEditor(), 64.0),
                         Arguments.of(new WindfallRidgeEditor(), 32.0),
                         Arguments.of(new TechDemosEditor(), 32.0));
    }

    /**
     * Test the scale each launcher gives to the registry.
     *
     * @param extension The extension of the editor launcher of the game.
     * @param scale The expected scale.
     */
    @ParameterizedTest
    @MethodSource("scales")
    void testScale(EditorExtension extension, double scale)
    {
        final EditorRegistry registry = new EditorRegistry();

        extension.register(registry);

        assertEquals(scale, registry.getPixelsPerMeter(), EXACT);
    }

    /**
     * Test the scale of Fox Hop from the camera of the game: 640 pixels over 20 meters, and no sprite given for its
     * object files, the folder of the game holding no sheet file.
     */
    @Test
    void testFoxHop()
    {
        final EditorRegistry registry = new EditorRegistry();

        new FoxHopEditor().register(registry);

        assertEquals(20.0, FoxHopEditor.VIEW_WIDTH, EXACT);
        assertEquals(32.0, FoxHopEditor.PIXELS_PER_METER, EXACT);
        assertEquals(32.0, registry.getPixelsPerMeter(), EXACT);
        assertNull(registry.getObjectSprite(new ResourceKey("levels/post.json")));
        assertNull(registry.getObjectSprite(new ResourceKey("levels/light-crate.json")));
    }

    /**
     * Test the game data of the level of Fox Hop (level-format.md, "Game data of the editor", ADR-0390): no level
     * property, the object kind of its monsters with the choice of their kind, and the import table of its Tiled map,
     * the monsters by their type, the rigid bodies by the value of their property {@code definition}.
     */
    @Test
    void testFoxHopLevel()
    {
        final EditorRegistry registry = new EditorRegistry();

        new FoxHopEditor().register(registry);

        assertNull(registry.getLevels().getProperties());
        assertEquals(List.of("foxhop:monster"), registry.getLevels().getObjectIds());
        final Schema monster = registry.getLevels().getObjectSchema(Game.MONSTER);
        assertEquals(1, monster.getCount());
        final Parameter<?> kind = monster.get(0);
        assertEquals("kind", kind.getName());
        assertEquals(List.of("hedgehog", "beetle", "bee", "bat"), kind.getChoices());
        assertEquals(List.of(new LevelImport("monster", null, null, null, Game.MONSTER),
                             new LevelImport("body", "definition", "post", new ResourceKey("levels/post.json"), null),
                             new LevelImport("body",
                                             "definition",
                                             "light-crate",
                                             new ResourceKey("levels/light-crate.json"),
                                             null),
                             new LevelImport("body",
                                             "definition",
                                             "bench",
                                             new ResourceKey("levels/bench.json"),
                                             null)),
                     registry.getLevels().getImports());
    }

    /**
     * Test that the scale of the launcher of Fox Hop meets the tiles of its level in the window (level-format.md,
     * "Level view"): the cells of its tileset file are {@link FoxHopEditor#PIXELS_PER_METER} pixels, the tiles of the
     * level one meter, so the grid of the level tab falls on the tiles, as the camera of the game draws them.
     *
     * @throws IOException If the tileset file cannot be read.
     */
    @Test
    void testFoxHopLevelScale() throws IOException
    {
        final JsonValue tileset;
        final String folder = '/' + PackagedResources.folder(Game.class);
        try (InputStream stream = Game.class.getResourceAsStream(folder + "/levels/meadow-tiles.json"))
        {
            tileset = new JsonReader().read(stream.readAllBytes(), "levels/meadow-tiles.json");
        }

        assertEquals(FoxHopEditor.PIXELS_PER_METER, tileset.asObject().get("cellWidth").asDouble(), EXACT);
        assertEquals(FoxHopEditor.PIXELS_PER_METER, tileset.asObject().get("cellHeight").asDouble(), EXACT);
    }
}
