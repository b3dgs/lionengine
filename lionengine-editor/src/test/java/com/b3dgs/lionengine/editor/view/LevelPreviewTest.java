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
package com.b3dgs.lionengine.editor.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.LevelCells;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.FileProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StreamProvider;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Test of the {@link LevelPreview} (level-format.md, "Level view", ADR-0387) on the meadow level
 * of the examples: its maps, its objects of files built in a world of the view, its markers, its frame; a painted cell
 * seen at the next frame in the same map, an object of a removed record gone at the next frame, two views apart; the
 * maps created again for another size; the refusals that leave the view as it was; the steps; the zoom and the
 * conversions; the controls.
 */
final class LevelPreviewTest
{
    /** The folder of the resources of the examples. */
    static final File EXAMPLES = new File("../lionengine-examples/src/main/resources/com/b3dgs/lionengine/examples");
    /** The level file of the examples. */
    static final String LEVEL = "level/meadow.json";
    /** The crate object file. */
    static final String CRATE = "editor/objects/crate.json";
    /** The sheet of the sprites, at the root of the project. */
    static final ResourceKey SHEET = new ResourceKey("hero.json");
    /** The object kind of the coins. */
    static final String COIN = "examples:coin";
    /** The files the meadow level needs, from the examples. */
    static final List<String> FILES = List.of(LEVEL,
                                              "tilemap/tileset/meadow.json",
                                              "tutorial/platformer/images/tiles.png",
                                              CRATE,
                                              "editor/particles/dust.json",
                                              "graphics/background/valley.json",
                                              "floor/clouds.png",
                                              "floor/floor.png",
                                              "floor/mountains.png");
    /** The edit format of the level files: every content accepted, the view reads it itself. */
    private static final EditFormat FORMAT = new EditFormat(LevelReader.FORMAT,
                                                            LevelReader.getSchema(),
                                                            (r, s, k) ->
                                                            {
                                                                // Accepted: the view is tested on what it reads.
                                                            });
    /** Logical frame width: the width of the level. */
    private static final int WIDTH = 256;
    /** Logical frame height: the height of the level. */
    private static final int HEIGHT = 96;
    /** Pixels per meter: the cells of the tileset on tiles of one meter. */
    private static final int SCALE = 32;
    /** Buffer capacity. */
    private static final int CAPACITY = 512;
    /** Cell size of the tileset, in pixels. */
    private static final int CELL = 32;
    /** Cell size of the sheet of the sprites, in pixels. */
    private static final int SPRITE = 16;
    /** A tile of the tileset that no cell of the level uses. */
    private static final int TILE = 4;
    /** The animated tile of the tileset. */
    private static final int ANIMATED = 16;
    /** Column of an empty cell of the bottom row. */
    private static final int COLUMN = 5;
    /** The index of the object layer. */
    private static final int THINGS = 1;
    /** The default time limit of a level, in seconds. */
    private static final int TIME_LIMIT = 120;
    /** Horizontal position of the crate, in meters. */
    private static final double CRATE_X = 6.5;
    /** Left of the view at the zoom 2, in pixels of the game. */
    private static final float ZOOM_LEFT = 64.0F;
    /** Top of the view at the zoom 2, in pixels of the game. */
    private static final float ZOOM_TOP = 72.0F;
    /** A quarter of a pixel. */
    private static final double QUARTER = 0.25;
    /** The center of a pixel. */
    private static final double HALF = 0.5;
    /** Precision of the conversions. */
    private static final double EPSILON = 1.0E-9;

    /**
     * Copies the files of the meadow level into a project folder, with the sheet of the sprites at its root.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be copied.
     */
    static void copy(Path folder) throws IOException
    {
        for (final String path : FILES)
        {
            final Path target = folder.resolve(path);
            Files.createDirectories(target.getParent());
            Files.copy(new File(EXAMPLES, path).toPath(), target);
        }
        for (final String path : List.of("hero.json", "hero.png"))
        {
            Files.copy(new File(EXAMPLES, "editor/" + path).toPath(), folder.resolve(path));
        }
    }

    /**
     * Counts the entries of a frame drawn from a source rectangle.
     *
     * @param buffer The frame.
     * @param x The left of the source.
     * @param y The top of the source.
     * @param size The size of the source.
     * @return The count.
     */
    private static int count(CommandBuffer buffer, int x, int y, int size)
    {
        int count = 0;
        for (int entry = 0; entry < buffer.size(); entry++)
        {
            if (isSource(buffer, entry, x, y, size))
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Tells whether a frame draws a source rectangle at a position.
     *
     * @param buffer The frame.
     * @param source The left and top of the source.
     * @param size The size of the source.
     * @param x The horizontal position.
     * @param y The vertical position.
     * @return {@code true} if one entry does.
     */
    private static boolean draws(CommandBuffer buffer, int[] source, int size, float x, float y)
    {
        boolean found = false;
        final RenderCommand drawn = new RenderCommand();
        for (int entry = 0; entry < buffer.size(); entry++)
        {
            buffer.readEntry(entry, drawn);
            found |= isSource(buffer, entry, source[0], source[1], size)
                     && Float.compare(x, drawn.getX()) == 0
                     && Float.compare(y, drawn.getY()) == 0;
        }
        return found;
    }

    /**
     * Tells whether an entry is drawn from a source rectangle.
     *
     * @param buffer The frame.
     * @param entry The entry.
     * @param x The left of the source.
     * @param y The top of the source.
     * @param size The size of the source.
     * @return {@code true} if it is.
     */
    private static boolean isSource(CommandBuffer buffer, int entry, int x, int y, int size)
    {
        final RenderCommand drawn = new RenderCommand();
        buffer.readEntry(entry, drawn);
        final boolean origin = drawn.getSourceX() == x && drawn.getSourceY() == y;
        return origin && drawn.getSourceWidth() == size && drawn.getSourceHeight() == size;
    }

    /**
     * Applies a group to a document.
     *
     * @param document The document.
     * @param group The group.
     */
    private static void apply(EditDocument document, OperationGroup group)
    {
        assertNotNull(document.apply(group));
    }

    /**
     * Returns the group of one replacement.
     *
     * @param path The pointer of the value.
     * @param value The new text.
     * @return The group.
     */
    private static OperationGroup change(String path, String value)
    {
        return new OperationGroup(List.of(Operation.replace(path, value)), "change");
    }

    /** The project folder. */
    private Path folder;
    /** The resources of the project folder. */
    private Resources resources;
    /** The registry of the editor, with the sprites of the crate and the coins. */
    private EditorRegistry registry;
    /** The backend of the textures. */
    private RecordingBackend backend;

    /**
     * Copies the files of the level and fills the registry of the editor as the launcher of the examples would.
     *
     * @param temporary The project folder.
     * @throws IOException If a file cannot be copied.
     */
    @BeforeEach
    void prepare(@TempDir Path temporary) throws IOException
    {
        folder = temporary;
        copy(folder);
        resources = new Resources(new FileProvider(folder.toFile()));
        registry = new EditorRegistry();
        new EngineExtension().register(registry);
        registry.setPixelsPerMeter(SCALE);
        final Schema properties = new Schema();
        properties.integer("timeLimit")
                  .description("Time to finish the level.")
                  .min(Integer.valueOf(1))
                  .defaultValue(Integer.valueOf(TIME_LIMIT));
        registry.getLevels().setProperties(properties);
        registry.addObjectSprite(new ResourceKey(CRATE), SHEET, "walk");
        backend = new RecordingBackend();
    }

    /**
     * Opens the document of the level file.
     *
     * @return The document.
     * @throws IOException If the file cannot be read.
     */
    private EditDocument open() throws IOException
    {
        return EditDocument.open(Files.readAllBytes(folder.resolve(LEVEL)),
                                 new ResourceKey(LEVEL),
                                 FORMAT,
                                 new Resources(new StreamProvider()));
    }

    /**
     * Creates the view of a document, the coins drawn with the attack of the sheet.
     *
     * @param document The document.
     * @return The view.
     */
    private LevelPreview preview(EditDocument document)
    {
        if (registry.getLevels().getSprite(COIN) == null)
        {
            registry.getLevels().addSprite(COIN, SHEET, "attack");
        }
        return new LevelPreview(document, registry, resources, backend.getTextureStore(), WIDTH, HEIGHT);
    }

    /**
     * Renders a frame of a view.
     *
     * @param preview The view.
     * @return The commands of the frame.
     */
    private static CommandBuffer render(LevelPreview preview)
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, CAPACITY);
        preview.render(buffer, 0.0);
        return buffer;
    }

    /**
     * The level shown: its maps by layer, its object of a file built at its position with the values of its record in
     * the world of the view, its objects of a registry id as markers, its shapes by layer.
     *
     * @throws IOException If the level cannot be read.
     */
    @Test
    void testShow() throws IOException
    {
        final LevelPreview preview = preview(open());
        assertNull(preview.getRefusal());
        assertEquals(2, preview.getLevel().layers().size());
        assertEquals(8, preview.getMap(0).getWidth());
        assertNull(preview.getMap(THINGS));
        assertNull(preview.getMap(2));
        assertNull(preview.getMap(-1));

        final long[] objects = preview.getObjects();
        assertEquals(3, objects.length);
        assertTrue(preview.getWorld().isAlive(objects[0]));
        assertEquals(World.NO_OBJECT, objects[1]);
        assertEquals(World.NO_OBJECT, objects[2]);
        assertEquals(1, preview.getWorld().getObjectCount());
        assertEquals(0, registry.getWorld().getObjectCount());

        final Transformable crate = preview.getTraits().getStorage(Transformable.TYPE).get(objects[0]);
        assertEquals(CRATE_X, crate.getX(), EPSILON);
        assertEquals(1.0, crate.getY(), EPSILON);
        assertFalse(preview.getTraits().getStorage(Collidable.TYPE).get(objects[0]).isTrigger());

        final List<LevelMarker> markers = preview.getMarkers();
        assertEquals(2, markers.size());
        assertEquals(new LevelMarker(THINGS, 1, markers.get(0).object(), true), markers.get(0));
        assertEquals(new LevelMarker(THINGS, 2, markers.get(1).object(), true), markers.get(1));
        assertEquals(COIN, markers.get(0).object().id());
        assertEquals("secret", markers.get(1).object().name());
        assertEquals(4, preview.getShapes(THINGS).size());
        assertEquals("start", preview.getShapes(THINGS).get(0).name());
        assertTrue(preview.getShapes(0).isEmpty());
        assertTrue(preview.getShapes(2).isEmpty());
        preview.close();
    }

    /**
     * A frame: the cells of the map at their places, the sprite of the crate, the sprites of the coins, the outline of
     * the box of the crate, all under the viewport of the whole frame.
     *
     * @throws IOException If the level cannot be read.
     */
    @Test
    void testFrame() throws IOException
    {
        final LevelPreview preview = preview(open());
        final CommandBuffer buffer = render(preview);

        assertTrue(draws(buffer, new int[] {0, 0}, CELL, 0.0F, HEIGHT - CELL));
        assertTrue(draws(buffer, new int[] {CELL * 3, 0}, CELL, CELL * 7.0F, HEIGHT - CELL));
        assertEquals(1, count(buffer, 0, 0, SPRITE));
        assertEquals(2, count(buffer, 0, SPRITE, SPRITE));
        assertEquals(4, count(buffer, 0, 0, 1));
        final RenderCommand drawn = new RenderCommand();
        buffer.read(0, drawn);
        assertEquals(WIDTH, drawn.getViewportWidth());

        final RenderCommand command = new RenderCommand();
        buffer.read(buffer.size() - 1, command);
        assertEquals(1.0F, command.getViewportZoom());
        preview.close();
    }

    /**
     * A painted cell seen at the next frame without creating the maps again; undone, the cell is empty again.
     *
     * @throws IOException If the level cannot be read.
     */
    @Test
    void testPaintedCell() throws IOException
    {
        final EditDocument document = open();
        final LevelPreview preview = preview(document);
        final TileMap map = preview.getMap(0);
        final Level before = preview.getLevel();
        assertEquals(0, count(render(preview), CELL * TILE, 0, CELL));

        apply(document,
              new LevelEdits(document.getRoot()).setCells(0, List.of(new LevelEdits.Cell(COLUMN, 0, TILE, 0))));

        assertTrue(preview.reload(document));
        assertSame(map, preview.getMap(0));
        assertNotSame(before, preview.getLevel());
        assertEquals(TILE, map.get(COLUMN, 0));
        assertTrue(draws(render(preview), new int[] {CELL * TILE, 0}, CELL, CELL * COLUMN, HEIGHT - CELL));

        document.undo();
        assertTrue(preview.reload(document));
        assertSame(map, preview.getMap(0));
        assertEquals(TileMap.EMPTY, map.get(COLUMN, 0));
        assertEquals(0, count(render(preview), CELL * TILE, 0, CELL));
        preview.close();
    }

    /**
     * The object of a removed record gone at the next frame, removed from the world, with its sprite; redone, built
     * again.
     *
     * @throws IOException If the level cannot be read.
     */
    @Test
    void testRemovedObject() throws IOException
    {
        final EditDocument document = open();
        final LevelPreview preview = preview(document);
        final long crate = preview.getObjects()[0];
        final TileMap map = preview.getMap(0);

        apply(document, new LevelEdits(document.getRoot()).removeObject(THINGS, 0));

        assertTrue(preview.reload(document));
        assertFalse(preview.getWorld().isAlive(crate));
        assertEquals(0, preview.getWorld().getObjectCount());
        assertEquals(2, preview.getObjects().length);
        assertSame(map, preview.getMap(0));
        assertEquals(0, preview.getMarkers().get(0).index());
        final CommandBuffer buffer = render(preview);
        assertEquals(0, count(buffer, 0, 0, SPRITE));
        assertEquals(2, count(buffer, 0, SPRITE, SPRITE));

        document.undo();
        assertTrue(preview.reload(document));
        assertEquals(1, preview.getWorld().getObjectCount());
        assertTrue(preview.getWorld().isAlive(preview.getObjects()[0]));
        assertEquals(1, count(render(preview), 0, 0, SPRITE));
        preview.close();
    }

    /**
     * Two views of one level keep their objects apart: one moved or closed, the other unchanged.
     *
     * @throws IOException If the level cannot be read.
     */
    @Test
    void testTwoViews() throws IOException
    {
        final EditDocument document = open();
        final LevelPreview first = preview(document);
        final LevelPreview second = preview(document);
        assertNotSame(first.getWorld(), second.getWorld());
        assertNotSame(first.getMap(0), second.getMap(0));
        final long crate = second.getObjects()[0];
        final Transformable moved = first.getTraits().getStorage(Transformable.TYPE).get(first.getObjects()[0]);
        moved.setPosition(1.0, 1.0);

        assertEquals(CRATE_X, second.getTraits().getStorage(Transformable.TYPE).get(crate).getX(), EPSILON);

        first.close();
        assertTrue(second.getWorld().isAlive(crate));
        assertEquals(1, count(render(second), 0, 0, SPRITE));
        assertEquals(0, registry.getWorld().getObjectCount());
        second.close();
    }

    /**
     * Another size creates the maps again, and the old size back; an object layer renamed or moved keeps the maps, a
     * tile layer renamed creates them again.
     *
     * @throws IOException If the level cannot be read.
     */
    @Test
    void testResized() throws IOException
    {
        final EditDocument document = open();
        final LevelPreview preview = preview(document);
        final TileMap map = preview.getMap(0);

        apply(document, new LevelEdits(document.getRoot()).resize(10, 3));

        assertTrue(preview.reload(document));
        assertNotSame(map, preview.getMap(0));
        assertEquals(10, preview.getMap(0).getWidth());
        assertEquals(10, preview.getLevel().width());

        document.undo();
        assertTrue(preview.reload(document));
        final TileMap restored = preview.getMap(0);
        assertEquals(8, restored.getWidth());
        assertEquals(1, count(render(preview), 0, 0, SPRITE));

        apply(document, new LevelEdits(document.getRoot()).renameLayer(THINGS, "items"));
        assertTrue(preview.reload(document));
        assertSame(restored, preview.getMap(0));

        apply(document, new LevelEdits(document.getRoot()).moveLayer(THINGS, 0));
        assertTrue(preview.reload(document));
        assertSame(restored, preview.getMap(1));
        assertNull(preview.getMap(0));

        apply(document, new LevelEdits(document.getRoot()).renameLayer(1, "floor"));
        assertTrue(preview.reload(document));
        assertNotSame(restored, preview.getMap(1));
        assertEquals(1, count(render(preview), 0, 0, SPRITE));
        preview.close();
    }

    /**
     * A level the reader refuses, a missing tileset and a missing object file leave the view as it was, the refusal
     * kept until a level is shown again.
     *
     * @throws IOException If the level cannot be read.
     */
    @Test
    void testRefusals() throws IOException
    {
        final EditDocument document = open();
        final LevelPreview preview = preview(document);
        final Level level = preview.getLevel();
        final TileMap map = preview.getMap(0);
        final long crate = preview.getObjects()[0];

        apply(document, change("/layers/0/rows/0", "0 0 1 1 2 . . 99"));
        assertFalse(preview.reload(document));
        assertTrue(preview.getRefusal().contains("99"));
        document.undo();

        apply(document, change("/layers/0/tileset", "missing.json"));
        assertFalse(preview.reload(document));
        assertTrue(preview.getRefusal().contains("missing.json"));
        document.undo();

        final LevelObject missing = new LevelObject(new ResourceKey("objects/missing.json"), null, null, 1, 1, null);
        apply(document, new LevelEdits(document.getRoot()).addObject(THINGS, missing));
        assertFalse(preview.reload(document));
        assertTrue(preview.getRefusal().contains("missing.json"));

        assertSame(level, preview.getLevel());
        assertSame(map, preview.getMap(0));
        assertEquals(crate, preview.getObjects()[0]);
        assertTrue(preview.getWorld().isAlive(crate));
        assertEquals(1, count(render(preview), 0, 0, SPRITE));

        document.undo();
        assertTrue(preview.reload(document));
        assertNull(preview.getRefusal());
        assertNotEquals(crate, preview.getObjects()[0]);
        preview.close();
    }

    /**
     * A sprite that cannot be loaded at the creation: the view shows no level, the refusal kept.
     *
     * @throws IOException If the level cannot be read.
     */
    @Test
    void testRefusedSprite() throws IOException
    {
        registry.getLevels().addSprite(COIN, SHEET, "jump");
        final LevelPreview preview = preview(open());
        assertTrue(preview.getRefusal().contains("jump"));
        assertNull(preview.getLevel());
        assertNull(preview.getMap(0));
        assertEquals(0, preview.getObjects().length);
        assertTrue(preview.getMarkers().isEmpty());
        assertEquals(0, preview.getWorld().getObjectCount());
        preview.update(1.0);
        assertEquals(0, render(preview).size());
        assertEquals(LevelPreview.NO_CELL, preview.getColumn(0.0, HEIGHT * HALF));
        assertEquals(LevelPreview.NO_CELL, preview.getRow(0.0, 0.0));
        preview.close();
    }

    /**
     * A step advances the animated tiles, the sprites and the particles; the frame shows them.
     *
     * @throws IOException If the level cannot be read.
     */
    @Test
    void testUpdate() throws IOException
    {
        final EditDocument document = open();
        final LevelPreview preview = preview(document);
        apply(document,
              new LevelEdits(document.getRoot()).setCells(0,
                                                          List.of(new LevelEdits.Cell(COLUMN, 0, ANIMATED, 0))));
        assertTrue(preview.reload(document));
        final CommandBuffer before = render(preview);
        assertEquals(1, count(before, 0, CELL * 2, CELL));
        assertEquals(1, count(before, 0, 0, SPRITE));

        preview.update(0.3);
        preview.update(0.25);

        final CommandBuffer after = render(preview);
        assertEquals(0, count(after, 0, CELL * 2, CELL));
        assertEquals(1, count(after, CELL, CELL * 2, CELL));
        assertEquals(0, count(after, 0, 0, SPRITE));
        assertEquals(2, count(after, SPRITE * 2, SPRITE, SPRITE));
        assertTrue(after.size() > before.size());
        preview.close();
    }

    /**
     * A hidden layer draws nothing, by its name, kept across a reload; shown again, drawn again (ADR-0389).
     *
     * @throws IOException If the level cannot be read.
     */
    @Test
    void testHiddenLayer() throws IOException
    {
        final EditDocument document = open();
        final LevelPreview preview = preview(document);
        final int tiles = count(render(preview), 0, 0, CELL);
        assertTrue(tiles > 0);
        assertTrue(preview.isLayerVisible("ground"));

        preview.setLayerVisible("ground", false);
        assertFalse(preview.isLayerVisible("ground"));
        assertTrue(preview.isLayerVisible("things"));
        assertEquals(0, count(render(preview), 0, 0, CELL));
        assertTrue(preview.reload(document));
        assertEquals(0, count(render(preview), 0, 0, CELL));

        preview.setLayerVisible("ground", true);
        assertEquals(tiles, count(render(preview), 0, 0, CELL));
        assertThrows(IllegalArgumentException.class, () -> preview.setLayerVisible(null, false));
        preview.close();
        assertThrows(IllegalStateException.class, () -> preview.setLayerVisible("ground", false));
    }

    /**
     * The view centered on the level; the zoom divides the frame of the camera about the center, enlarged by the
     * viewport; the conversions and the cells follow.
     *
     * @throws IOException If the level cannot be read.
     */
    @Test
    void testZoom() throws IOException
    {
        final LevelPreview preview = preview(open());
        assertEquals(LevelPreview.MIN_ZOOM, preview.getZoom());
        assertEquals(1.5, preview.getY(), EPSILON);
        assertEquals(0.0, preview.toMetersX(0.0), EPSILON);
        assertEquals(3.0, preview.toMetersY(0.0), EPSILON);
        assertEquals(0, preview.getColumn(0.0, HEIGHT * HALF));
        assertEquals(2, preview.getRow(0.0, HALF));
        assertEquals(0, preview.getRow(0.0, HEIGHT - HALF));
        assertEquals(LevelPreview.NO_CELL, preview.getColumn(WIDTH, HEIGHT * HALF));
        assertEquals(LevelPreview.NO_CELL, preview.getRow(0.0, -HALF));

        preview.setZoom(2);

        assertEquals(2, preview.getZoom());
        assertEquals(SCALE * 2.0, preview.getScale(), EPSILON);
        assertEquals(4.0, preview.getX(), EPSILON);
        assertEquals(2.0, preview.toMetersX(0.0), EPSILON);
        assertEquals(2.25, preview.toMetersY(0.0), EPSILON);
        assertEquals(100.0, preview.toFrameX(preview.toMetersX(100.0)), EPSILON);
        assertEquals(50.0, preview.toFrameY(preview.toMetersY(50.0)), EPSILON);
        assertEquals(2, preview.getColumn(0.0, HEIGHT * HALF));
        assertEquals(5, preview.getColumn(WIDTH - 1.0, HEIGHT * HALF));

        final CommandBuffer buffer = render(preview);
        final RenderCommand command = new RenderCommand();
        buffer.read(0, command);
        assertEquals(2.0F, command.getViewportZoom());
        assertTrue(draws(buffer, new int[] {CELL, 0}, CELL, CELL * 2.0F - ZOOM_LEFT, ZOOM_TOP - CELL));
        assertEquals(0, count(buffer, CELL * 3, 0, CELL));

        assertThrows(IllegalArgumentException.class, () -> preview.setZoom(0));
        assertThrows(IllegalArgumentException.class, () -> preview.setZoom(LevelPreview.MAX_ZOOM + 1));
        assertEquals(2, preview.getZoom());
        preview.close();
    }

    /**
     * The frame resized: the center and the zoom kept, more of the level shown; a size not positive refused.
     *
     * @throws IOException If the level cannot be read.
     */
    @Test
    void testResize() throws IOException
    {
        final LevelPreview preview = preview(open());
        final double x = preview.getX();
        preview.setZoom(2);

        preview.resize(WIDTH * 2, HEIGHT * 2);

        assertEquals(2, preview.getZoom());
        assertEquals(x, preview.getX(), EPSILON);
        assertEquals(0.0, preview.toMetersX(0.0), EPSILON);
        assertEquals(3.0, preview.toMetersY(0.0), EPSILON);
        assertThrows(IllegalArgumentException.class, () -> preview.resize(0, HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> preview.resize(WIDTH, 0));
        assertEquals(0.0, preview.toMetersX(0.0), EPSILON);
        preview.close();
        assertThrows(IllegalStateException.class, () -> preview.resize(WIDTH, HEIGHT));
    }

    /**
     * The view moved, without a sweep; a position too far or not finite refused, the view unchanged; a center between
     * two pixels draws the tiles from the whole pixel of the camera and converts through its view transform.
     *
     * @throws IOException If the level cannot be read.
     */
    @Test
    void testPosition() throws IOException
    {
        final LevelPreview preview = preview(open());
        preview.setPosition(-10.0, 20.0);

        assertEquals(-10.0, preview.getX(), EPSILON);
        assertEquals(20.0, preview.getY(), EPSILON);
        assertEquals(LevelPreview.NO_CELL, preview.getColumn(0.0, HEIGHT * HALF));
        assertEquals(LevelPreview.NO_CELL, preview.getRow(0.0, 0.0));
        assertEquals(0, count(render(preview), 0, 0, CELL));

        assertThrows(IllegalArgumentException.class, () -> preview.setPosition(Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class, () -> preview.setPosition(0.0, Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> preview.setPosition(1.0E9, 0.0));
        assertEquals(-10.0, preview.getX(), EPSILON);
        assertEquals(20.0, preview.getY(), EPSILON);

        preview.setPosition(4.0 + QUARTER / SCALE, 1.5);
        assertTrue(draws(render(preview), new int[] {0, 0}, CELL, 0.0F, HEIGHT - CELL));
        assertEquals(QUARTER, preview.toMetersX(0.0) * SCALE, EPSILON);
        assertEquals(-QUARTER, preview.toFrameX(0.0), EPSILON);
        preview.close();
    }

    /**
     * The arguments checked, a reload of another document refused, a closed view refused.
     *
     * @throws IOException If the level cannot be read.
     */
    @Test
    void testControls() throws IOException
    {
        final EditDocument document = open();
        final TextureStore textures = backend.getTextureStore();
        final EditorRegistry reg = registry;
        final Resources res = resources;
        assertThrows(IllegalArgumentException.class, () -> new LevelPreview(null, reg, res, textures, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new LevelPreview(document, null, res, textures, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new LevelPreview(document, reg, null, textures, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new LevelPreview(document, reg, res, null, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new LevelPreview(document, reg, res, textures, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new LevelPreview(document, reg, res, textures, 1, 0));
        final EditorRegistry empty = new EditorRegistry();
        empty.getLevels().setProperties(registry.getLevels().getProperties());
        assertThrows(IllegalArgumentException.class, () -> new LevelPreview(document, empty, res, textures, 1, 1));

        final LevelPreview preview = preview(document);
        final EditDocument other = EditDocument.open(Files.readAllBytes(folder.resolve(LEVEL)),
                                                     new ResourceKey("level/other.json"),
                                                     FORMAT,
                                                     new Resources(new StreamProvider()));
        assertThrows(IllegalArgumentException.class, () -> preview.reload(other));
        assertThrows(IllegalArgumentException.class, () -> preview.reload(null));

        preview.close();
        preview.close();
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, CAPACITY);
        assertThrows(IllegalStateException.class, () -> preview.reload(document));
        assertThrows(IllegalStateException.class, () -> preview.update(1.0));
        assertThrows(IllegalStateException.class, () -> preview.render(buffer, 0.0));
        assertThrows(IllegalStateException.class, () -> preview.setZoom(2));
        assertThrows(IllegalStateException.class, () -> preview.setPosition(0.0, 0.0));
        assertEquals(0, preview.getWorld().getObjectCount());
        assertNull(preview.getLevel());
    }

    /**
     * A document of another format refused, a marker of a negative index or of an object of a file refused.
     *
     * @throws IOException If the level cannot be read.
     */
    @Test
    void testRefusedArguments() throws IOException
    {
        final EditFormat object = new EditFormat(ObjectDefinition.FORMAT, ObjectDefinition.getSchema(), (r, s, k) ->
        {
            // Accepted.
        });
        final EditDocument document = EditDocument.open(Files.readAllBytes(folder.resolve(CRATE)),
                                                        new ResourceKey(CRATE),
                                                        object,
                                                        new Resources(new StreamProvider()));
        final TextureStore textures = backend.getTextureStore();
        final EditorRegistry reg = registry;
        final Resources res = resources;
        assertThrows(IllegalArgumentException.class, () -> new LevelPreview(document, reg, res, textures, 1, 1));

        final LevelObject coin = new LevelObject(null, COIN, null, 0.0, 0.0, null);
        final LevelObject crate = new LevelObject(new ResourceKey(CRATE), null, null, 0.0, 0.0, null);
        assertThrows(IllegalArgumentException.class, () -> new LevelMarker(-1, 0, coin, false));
        assertThrows(IllegalArgumentException.class, () -> new LevelMarker(0, -1, coin, false));
        assertThrows(IllegalArgumentException.class, () -> new LevelMarker(0, 0, null, false));
        assertThrows(IllegalArgumentException.class, () -> new LevelMarker(0, 0, crate, false));
        assertEquals(coin, new LevelMarker(0, 0, coin, false).object());
    }

    /**
     * A level given an isometric grid: its maps created again and drawn at the places of their cells, the cell under
     * a position the diamond that holds it, its size that of its cells; undone, the level is square again
     * (REQ-MAP-028).
     *
     * @throws IOException If the level cannot be read.
     */
    @Test
    void testIsometric() throws IOException
    {
        final EditDocument document = open();
        final LevelPreview preview = preview(document);
        final TileMap square = preview.getMap(0);
        final JsonValue grid = new JsonReader().read("{\"shape\": \"ISOMETRIC\", \"cellWidth\": 32, \"cellHeight\": 16}",
                                                     "grid");

        apply(document, new OperationGroup(List.of(Operation.add("/grid", grid)), "grid"));

        assertTrue(preview.reload(document), preview.getRefusal());
        assertNotSame(square, preview.getMap(0));
        final LevelCells cells = preview.getCells();
        assertEquals(5.5, cells.getWidth(), EPSILON);
        assertEquals(2.75, cells.getHeight(), EPSILON);
        preview.setPosition(WIDTH * HALF / SCALE, HEIGHT * HALF / SCALE);
        final double x = preview.toFrameX(cells.getCenterX(3, 1));
        final double y = preview.toFrameY(cells.getCenterY(3, 1));
        assertEquals(3, preview.getColumn(x, y));
        assertEquals(1, preview.getRow(x, y));
        final int tile = preview.getMap(0).get(0, 0);
        assertTrue(draws(render(preview), new int[] {CELL * tile, 0}, CELL, 0.0F, HEIGHT - CELL * 1.75F - CELL));

        document.undo();
        assertTrue(preview.reload(document));
        assertNull(preview.getCells().getLayout());
        preview.close();
    }
}
