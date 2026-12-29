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

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.ParameterBuilder;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.graphics.skeleton.SkeletonLoader;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.inventory.ItemCatalog;
import com.b3dgs.lionengine.inventory.ui.PanelLayout;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.TileBlocksLoader;
import com.b3dgs.lionengine.resources.FileProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.scenery.BackgroundLoader;
import com.b3dgs.lionengine.scenery.ThemeLoader;
import com.b3dgs.lionengine.scenery.WaterLoader;
import com.b3dgs.lionengine.tilemap.AutoTileRulesLoader;
import com.b3dgs.lionengine.tilemap.TilesetLoader;
import com.b3dgs.lionengine.ui.file.PagesDefinition;

/**
 * Tests of the editor registry: the formats, their readers and schemas, the names refused, and the extension of the
 * engine modules (ADR-0334 decision 5, editor-command-line.md).
 */
final class EditorRegistryTest
{
    /** Name and description of a parameter declared too late. */
    private static final String LATE = "late";
    /** A reader that accepts every file. */
    private static final FormatReader ACCEPT = file ->
    {
        // Accepts every file.
    };

    /**
     * Test the logical frame of the views: 640 by 360 pixels when the game gives none, the size it gives otherwise, a
     * size not positive refused (desktop-editor.md, "Views of the engine", ADR-0364).
     */
    @Test
    void testLogicalFrame()
    {
        final EditorRegistry registry = new EditorRegistry();
        assertEquals(640, registry.getLogicalWidth());
        assertEquals(360, registry.getLogicalHeight());

        registry.setLogicalFrame(320, 240);
        assertEquals(320, registry.getLogicalWidth());
        assertEquals(240, registry.getLogicalHeight());

        assertThrows(IllegalArgumentException.class, () -> registry.setLogicalFrame(0, 240));
        assertThrows(IllegalArgumentException.class, () -> registry.setLogicalFrame(320, -1));
        assertEquals(320, registry.getLogicalWidth());
        assertEquals(240, registry.getLogicalHeight());
    }

    /**
     * Test the scale of the game: 16 pixels per meter when the game gives none, the scale it gives otherwise, a scale
     * not positive or not finite refused (object-editors.md, "Data of the game", ADR-0370).
     *
     * @param refused A scale refused.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY
    })
    void testPixelsPerMeter(double refused)
    {
        final EditorRegistry registry = new EditorRegistry();
        assertEquals(EditorRegistry.DEFAULT_PIXELS_PER_METER, registry.getPixelsPerMeter());
        assertEquals(16.0, EditorRegistry.DEFAULT_PIXELS_PER_METER);

        registry.setPixelsPerMeter(32.5);
        assertEquals(32.5, registry.getPixelsPerMeter());

        assertThrows(IllegalArgumentException.class, () -> registry.setPixelsPerMeter(refused));
        assertEquals(32.5, registry.getPixelsPerMeter());
    }

    /**
     * Test the sprites of the object files: none when the game gives none, the sheet and the animation it gives by the
     * key of the object file, a sprite refused when incomplete or given twice (object-editors.md, "Data of the game",
     * ADR-0370).
     */
    @Test
    void testObjectSprites()
    {
        final EditorRegistry registry = new EditorRegistry();
        final ResourceKey bomb = new ResourceKey("objects/bomb.json");
        final ResourceKey sheet = new ResourceKey("sheets/bomb.json");
        final ResourceKey other = new ResourceKey("objects/crate.json");
        assertNull(registry.getObjectSprite(bomb));
        assertNull(registry.getObjectSprite(null));

        registry.addObjectSprite(bomb, sheet, "idle");

        assertEquals(new ObjectSprite(sheet, "idle"), registry.getObjectSprite(bomb));
        assertEquals(sheet, registry.getObjectSprite(bomb).sheet());
        assertEquals("idle", registry.getObjectSprite(bomb).animation());
        assertNull(registry.getObjectSprite(other));
        assertThrows(IllegalArgumentException.class, () -> registry.addObjectSprite(bomb, sheet, "walk"));
        assertThrows(IllegalArgumentException.class, () -> registry.addObjectSprite(null, sheet, "idle"));
        assertThrows(IllegalArgumentException.class, () -> registry.addObjectSprite(other, null, "idle"));
        assertThrows(IllegalArgumentException.class, () -> registry.addObjectSprite(other, sheet, null));
        assertThrows(IllegalArgumentException.class, () -> registry.addObjectSprite(other, sheet, ""));
        assertNull(registry.getObjectSprite(other));
    }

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
        final List<String> formats = registry.getFormats();
        assertThrows(UnsupportedOperationException.class, formats::clear);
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
                             "lionengine:hanger",
                             "lionengine:projectile",
                             "lionengine:rigid-body"),
                     registry.getTraits().getIds());
        assertEquals(List.of(ObjectDefinition.FORMAT,
                             "lionengine.particles",
                             "lionengine.particle-effect",
                             "lionengine.items",
                             "lionengine.panel",
                             PagesDefinition.FORMAT,
                             "lionengine.strings",
                             SheetLoader.FORMAT,
                             SkeletonLoader.FORMAT,
                             "lionengine.background",
                             "lionengine.water",
                             "lionengine.theme",
                             Bindings.FORMAT,
                             AutoTileRulesLoader.FORMAT,
                             TilesetLoader.FORMAT,
                             TileBlocksLoader.FORMAT,
                             LevelReader.FORMAT,
                             Journal.FORMAT,
                             "lionengine.atlas",
                             PackingList.FORMAT,
                             PlaytestSchema.FORMAT),
                     registry.getFormats());
        assertSame(ObjectDefinition.getSchema(), registry.getSchema(ObjectDefinition.FORMAT));
        assertSame(ParticleLoader.getSchema(), registry.getSchema(ParticleLoader.FORMAT));
        assertSame(ItemCatalog.getSchema(), registry.getSchema(ItemCatalog.FORMAT));
        assertSame(PanelLayout.getSchema(), registry.getSchema(PanelLayout.FORMAT));
        assertSame(PagesDefinition.getSchema(), registry.getSchema(PagesDefinition.FORMAT));
        assertNull(registry.getSchema(StringTable.FORMAT));
        assertSame(SheetLoader.getSchema(), registry.getSchema(SheetLoader.FORMAT));
        assertSame(SkeletonLoader.getSchema(), registry.getSchema(SkeletonLoader.FORMAT));
        assertSame(BackgroundLoader.getSchema(), registry.getSchema(BackgroundLoader.FORMAT));
        assertSame(WaterLoader.getSchema(), registry.getSchema(WaterLoader.FORMAT));
        assertSame(Bindings.getSchema(), registry.getSchema(Bindings.FORMAT));
        assertSame(AutoTileRulesLoader.getSchema(), registry.getSchema(AutoTileRulesLoader.FORMAT));
        assertSame(TilesetLoader.getSchema(), registry.getSchema(TilesetLoader.FORMAT));
        assertSame(TileBlocksLoader.getSchema(), registry.getSchema(TileBlocksLoader.FORMAT));
        assertSame(LevelReader.getSchema(), registry.getSchema(LevelReader.FORMAT));
        assertSame(Journal.getSchema(), registry.getSchema(Journal.FORMAT));
        assertSame(PlaytestSchema.SCHEMA, registry.getSchema(PlaytestSchema.FORMAT));
        assertEquals(registry.getTraits().getIds().size(), registry.getWorld().getTraitTypeCount());
    }

    /**
     * Test the edit format of a registered format: its name, its schema or none, and its check, the reader of the
     * format; a format not registered gives none.
     */
    @Test
    void testEditFormat()
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        final String text = "{\"format\": \"lionengine.journal\", \"version\": 1, \"groups\": []}";
        final byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        final ResourceKey key = new ResourceKey("a.json");

        final EditFormat journal = registry.getEditFormat(Journal.FORMAT);
        final EditFormat strings = registry.getEditFormat(StringTable.FORMAT);

        assertEquals(Journal.FORMAT, journal.name());
        assertSame(Journal.getSchema(), journal.schema());
        assertNull(strings.schema());
        assertNull(registry.getEditFormat("game.unknown"));
        assertEquals(0, EditDocument.open(bytes, key, journal, new Resources(new FileProvider(new File(".")))).getRevision());
        final Resources resources = new Resources(new FileProvider(new File(".")));
        final byte[] bad = text.replace("[]", "7").getBytes(StandardCharsets.UTF_8);
        assertThrows(DefinitionException.class, () -> EditDocument.open(bad, key, journal, resources));
    }

    /**
     * Test that a schema the registry holds is closed: a declaration on the published schema of an engine format
     * fails, and on a schema registered by a game.
     */
    @Test
    void testSchemasClosed()
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        final Schema game = new Schema();
        final ParameterBuilder<Integer> late = game.integer(LATE).description(LATE);
        registry.addFormat("game.level", game, ACCEPT);
        final ParameterBuilder<Integer> catalog = ItemCatalog.getSchema().integer(LATE).description(LATE);
        final ParameterBuilder<Integer> sheet = SheetLoader.getSchema().integer(LATE).description(LATE);

        assertThrows(IllegalStateException.class, catalog::required);
        assertThrows(IllegalStateException.class, sheet::required);
        assertThrows(IllegalStateException.class, late::required);
    }

    /**
     * Test the resource roots of a game: kept in order, a path refused when invalid or given twice.
     */
    @Test
    void testRoots()
    {
        final EditorRegistry registry = new EditorRegistry();
        registry.addRoot("com/game");
        registry.addRoot("other");

        assertEquals(List.of("com/game", "other"), registry.getRoots());
        assertThrows(IllegalArgumentException.class, () -> registry.addRoot("com/game"));
        assertThrows(IllegalArgumentException.class, () -> registry.addRoot("/com"));
        assertThrows(IllegalArgumentException.class, () -> registry.addRoot("com/../game"));
        final String nullRoot = null;
        assertThrows(IllegalArgumentException.class, () -> registry.addRoot(nullRoot));
        final List<String> roots = registry.getRoots();
        assertThrows(UnsupportedOperationException.class, roots::clear);
    }

    /**
     * Test the actions of a game: kept in order, an action refused when {@code null} or sharing an id or a name.
     */
    @Test
    void testActions()
    {
        final EditorRegistry registry = new EditorRegistry();
        final Action jump = new Action(0, "jump", ActionKind.DIGITAL);
        final Action move = new Action(1, "move", ActionKind.ANALOG);
        final Action sameId = new Action(0, "fire", ActionKind.DIGITAL);
        final Action sameName = new Action(2, "jump", ActionKind.DIGITAL);
        registry.addAction(jump);
        registry.addAction(move);

        assertEquals(List.of(jump, move), registry.getActions());
        assertThrows(IllegalArgumentException.class, () -> registry.addAction(sameId));
        assertThrows(IllegalArgumentException.class, () -> registry.addAction(sameName));
        assertThrows(IllegalArgumentException.class, () -> registry.addAction(null));
        final List<Action> actions = registry.getActions();
        assertThrows(UnsupportedOperationException.class, actions::clear);
    }

    /**
     * Test the tile counts of a game: by the key of the rules file, {@code 0} for another file, a count refused when
     * not positive or given twice.
     */
    @Test
    void testTileCounts()
    {
        final EditorRegistry registry = new EditorRegistry();
        final ResourceKey ground = new ResourceKey("levels/ground.autotile");
        registry.addTileCount(ground, 1);

        assertEquals(1, registry.getTileCount(ground));
        assertEquals(0, registry.getTileCount(new ResourceKey("levels/water.autotile")));
        assertThrows(IllegalArgumentException.class, () -> registry.addTileCount(ground, 1));
        final ResourceKey other = new ResourceKey("a");
        assertThrows(IllegalArgumentException.class, () -> registry.addTileCount(other, 0));
        assertThrows(IllegalArgumentException.class, () -> registry.addTileCount(null, 1));
    }

    /**
     * Test the reader of the theme files: a palette image the file names that is missing is an error of the file at
     * the member that names it, one that cannot be decoded an error of the file (ADR-0439).
     *
     * @param folder The folder of the files.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testThemeReader(@TempDir Path folder) throws IOException
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        final FormatReader reader = registry.getReader(ThemeLoader.FORMAT);
        final String text = """
            {"format": "lionengine.theme", "version": 1,
             "gradation": {"palette": "palette.png"}}
            """;
        Files.writeString(folder.resolve("theme.json"), text, StandardCharsets.UTF_8);
        final DataFile file = new DataFile("theme.json",
                                           new JsonReader().read(text.getBytes(StandardCharsets.UTF_8), "theme.json"),
                                           new Resources(new FileProvider(folder.toFile())),
                                           new ResourceKey("theme.json"),
                                           folder.toFile());

        final DefinitionException missing = assertThrows(DefinitionException.class, () -> reader.read(file));
        assertEquals(2, missing.getLine(), missing.getMessage());
        assertEquals("palette", missing.getParameter(), missing.getMessage());

        Files.writeString(folder.resolve("palette.png"), "not an image", StandardCharsets.UTF_8);
        final DefinitionException undecoded = assertThrows(DefinitionException.class, () -> reader.read(file));
        assertTrue(undecoded.getMessage().contains("palette.png"), undecoded.getMessage());
    }

    /**
     * Test the roots given by a class of the game and the actions given at once (ADR-0469).
     */
    @Test
    void testRootOfClassAndActions()
    {
        final EditorRegistry registry = new EditorRegistry();
        final Action left = new Action(1, "left", ActionKind.DIGITAL);
        final Action right = new Action(2, "right", ActionKind.DIGITAL);
        final List<Action> actions = List.of(left, right);

        registry.addRoot(EditorRegistryTest.class);
        registry.addActions(actions);

        assertEquals(List.of("com/b3dgs/lionengine/editor"), registry.getRoots());
        assertEquals(actions, registry.getActions());
        final Class<?> none = null;
        assertThrows(IllegalArgumentException.class, () -> registry.addRoot(none));
        assertThrows(IllegalArgumentException.class, () -> registry.addRoot(EditorRegistry.class));
        assertThrows(IllegalArgumentException.class, () -> registry.addActions(null));
        assertThrows(IllegalArgumentException.class, () -> registry.addActions(actions));
    }
}
