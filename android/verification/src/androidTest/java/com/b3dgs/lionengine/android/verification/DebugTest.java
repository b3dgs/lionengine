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
package com.b3dgs.lionengine.android.verification;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.debug.drawing.LevelMarkersDrawing;
import com.b3dgs.lionengine.debug.drawing.TileCollisionDrawing;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelArea;
import com.b3dgs.lionengine.level.LevelCheckpoint;
import com.b3dgs.lionengine.level.LevelEntry;
import com.b3dgs.lionengine.level.LevelExit;
import com.b3dgs.lionengine.level.LevelShape;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.Transition;
import com.b3dgs.lionengine.physics.TileSides;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileMarks;
import com.b3dgs.lionengine.tilemap.TileOrientation;
import com.b3dgs.lionengine.tilemap.Tileset;

/**
 * Runs {@code debug} on Android API 26: the drawing of the tile collision (the sides of a solid, one-way and sided
 * cell, the clipped surface of the slopes, the cells with marks and their names, the cells in view only, the buffers
 * growing over a big map) and the drawing of the level markers (the shapes, the paths, the entries, the checkpoints,
 * the exits and the names), each into a {@code CommandBuffer}, its entries equal to the ones of the same shapes and
 * texts drawn directly, with the counts and the positions of the JVM tests of {@code lionengine-debug}
 * (TileCollisionDrawingTest, LevelMarkersDrawingTest; REQ-DEBUG-004, ADR-0431). The sheets come from a stand-in
 * decoder, so that the test needs no image encoder.
 */
@RunWith(AndroidJUnit4.class)
public final class DebugTest
{
    /** Width of the frame, in pixels. */
    private static final int WIDTH = 160;
    /** Height of the frame, in pixels. */
    private static final int HEIGHT = 120;
    /** Size of a glyph, in pixels. */
    private static final int GLYPH = 8;
    /** Advance of a character, in pixels. */
    private static final int ADVANCE = 6;
    /** Characters of the font. */
    private static final String CHARACTERS = " ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789./-:";
    /** Size of a tile, in pixels. */
    private static final int TILE = 16;
    /** Tiles of the tileset. */
    private static final int TILE_COUNT = 8;
    /** Capacity of the command buffers. */
    private static final int CAPACITY = 4096;
    /** Key of the font image. */
    private static final ResourceKey FONT_IMAGE = new ResourceKey("fonts/text.fnt");
    /** Id of the font sheet. */
    private static final ResourceKey FONT = new ResourceKey("sheets/text");
    /** Key of the tileset image. */
    private static final ResourceKey TILES_IMAGE = new ResourceKey("tiles/debug.til");
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("sheets/tiles");
    /** View: 10 pixels per meter, the ground at the bottom of the frame. */
    private static final CameraView VIEW = view(10.0, 0.0, 100.0);
    /** Target of the exit. */
    private static final ResourceKey TARGET = new ResourceKey("levels/next");
    /** The solid tile. */
    private static final int ROCK = 0;
    /** The one-way tile. */
    private static final int ONE_WAY = 1;
    /** The tile solid on its left and bottom sides. */
    private static final int SIDED = 2;
    /** The slope of 1:1. */
    private static final int RISE = 3;
    /** The steep slope, {@code (0, 2)}, its line clipped at the top of its cell. */
    private static final int STEEP = 4;
    /** The slope {@code (-1, 1)}, without floor on its left half. */
    private static final int STEEP_TOP = 5;
    /** The tile solid on its right and top sides. */
    private static final int SIDED_OTHER = 6;
    /** The tile with the mark {@code 1}. */
    private static final int MARKED = 7;
    /** Marks of the cell with own marks: {@code 0} and {@code 3}. */
    private static final int OWN = 0b1001;

    /**
     * Creates the test.
     */
    public DebugTest()
    {
        super();
    }

    /**
     * Creates the view of a frame from its scale and the place of the world origin on the screen.
     *
     * @param scale The scale, in pixels per meter.
     * @param offsetX The horizontal screen position of the world origin, in pixels.
     * @param offsetY The vertical screen position of the world origin, in pixels, Y down.
     * @return The view.
     */
    private static CameraView view(double scale, double offsetX, double offsetY)
    {
        final Camera camera = new Camera(WIDTH, HEIGHT, WIDTH / scale);
        camera.setPosition((WIDTH / 2.0 - offsetX) / scale, (offsetY - HEIGHT / 2.0) / scale);
        final CameraView view = new CameraView();
        view.sample(camera, 1.0);
        return view;
    }

    /**
     * Returns the entries of a buffer with a tint, each as its position, scale and rotation.
     *
     * @param commands The buffer.
     * @param tint The tint.
     * @return One line per entry, in the order of the buffer.
     */
    private static List<String> entries(CommandBuffer commands, int tint)
    {
        final List<String> found = new ArrayList<>();
        final RenderCommand command = new RenderCommand();
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            if (command.getTint() == tint)
            {
                found.add(command.getX()
                          + " "
                          + command.getY()
                          + " "
                          + command.getScaleX()
                          + " "
                          + command.getScaleY()
                          + " "
                          + command.getRotation());
            }
        }
        return found;
    }

    /**
     * Returns what a drawing of the shapes and the font puts in a buffer, as the JVM tests compute their expected
     * entries.
     *
     * @param color The color, the tint of the entries.
     * @param call The calls that draw.
     * @return The entries of that tint.
     */
    private static List<String> expected(int color, Consumer<CommandBuffer> call)
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        call.accept(buffer);
        return entries(buffer, color);
    }

    /**
     * Draws lines and returns their entries.
     *
     * @param fixture The fixture.
     * @param color The color.
     * @param lines The lines, each {@code x1, y1, x2, y2}.
     * @return The entries of that tint.
     */
    private static List<String> lines(Fixture fixture, int color, float[]... lines)
    {
        return expected(color, buffer ->
        {
            fixture.shapes.color(color);
            for (final float[] line : lines)
            {
                fixture.shapes.line(buffer, line[0], line[1], line[2], line[3]);
            }
        });
    }

    /**
     * Draws texts and returns their entries.
     *
     * @param fixture The fixture.
     * @param color The color.
     * @param texts The texts.
     * @param positions The positions of the texts, each {@code x, y}.
     * @return The entries of that tint.
     */
    private static List<String> texts(Fixture fixture, int color, String[] texts, double[]... positions)
    {
        return expected(color, buffer ->
        {
            for (int i = 0; i < texts.length; i++)
            {
                fixture.font.draw(buffer, texts[i], positions[i][0], positions[i][1], new TextStyle().tint(color));
            }
        });
    }

    /**
     * Builds the map with one cell of each kind, as the JVM test.
     *
     * @param fixture The fixture.
     * @return The map.
     */
    private static TileMap createMap(Fixture fixture)
    {
        final TileMap map = new TileMap(fixture.sheets, TILES, 6, 4);
        final Tileset tileset = map.getTileset();
        tileset.setCollision(ROCK, TileCollision.SOLID);
        tileset.setCollision(ONE_WAY, TileCollision.ONE_WAY);
        tileset.setSides(SIDED, TileSides.LEFT | TileSides.BOTTOM);
        tileset.setSlope(RISE, 0.0, 1.0);
        tileset.setSlope(STEEP, 0.0, 2.0);
        tileset.setSlope(STEEP_TOP, -1.0, 1.0);
        tileset.setSides(SIDED_OTHER, TileSides.RIGHT | TileSides.TOP);
        tileset.setMarks(MARKED, 1 << 1);
        map.set(0, 0, ROCK);
        map.set(1, 0, ONE_WAY);
        map.set(2, 0, SIDED);
        map.set(RISE, 0, RISE);
        map.set(STEEP, 0, STEEP);
        map.set(STEEP_TOP, 0, STEEP_TOP);
        map.set(0, 1, RISE, TileOrientation.FLIP_HORIZONTAL);
        map.set(2, 1, MARKED);
        map.set(0, 2, SIDED_OTHER, TileOrientation.FLIP_HORIZONTAL);
        return map;
    }

    /**
     * The tile collision drawn into a buffer: the sides, the floors and the one-way tops, the marks and the names,
     * the colors of each family, the cells in view only, and the buffers growing over a map of 900 solid cells
     * (TileCollisionDrawingTest.testSides, testFloors, testMarks, testNames, testColors, testOnlyCellsInView,
     * testManyCells).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testTileCollision() throws IOException
    {
        try (Fixture fixture = new Fixture())
        {
            final TileMap map = createMap(fixture);
            final TileMarks marks = new TileMarks(map);
            marks.set(1, 1, OWN);
            final TileCollisionDrawing drawing = new TileCollisionDrawing(map, marks, fixture.shapes, fixture.font);
            drawing.setMarkNames(new String[]
            {
                "HURT", "LAVA", null, "SPIKE"
            });
            final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, CAPACITY);

            drawing.setFamilies(TileCollisionDrawing.SIDES);
            final int sides = drawing.draw(commands, VIEW, WIDTH, HEIGHT, 1.0);
            final List<String> expectedSides = lines(fixture,
                                                     TileCollisionDrawing.DEFAULT_SIDES,
                                                     new float[]{0.0F, 90.0F, 0.0F, 100.0F},
                                                     new float[]{10.0F, 90.0F, 10.0F, 100.0F},
                                                     new float[]{0.0F, 90.0F, 10.0F, 90.0F},
                                                     new float[]{0.0F, 100.0F, 10.0F, 100.0F},
                                                     new float[]{10.0F, 90.0F, 20.0F, 90.0F},
                                                     new float[]{20.0F, 90.0F, 20.0F, 100.0F},
                                                     new float[]{20.0F, 100.0F, 30.0F, 100.0F},
                                                     new float[]{0.0F, 70.0F, 0.0F, 80.0F},
                                                     new float[]{0.0F, 70.0F, 10.0F, 70.0F});
            assertEquals(expectedSides, entries(commands, TileCollisionDrawing.DEFAULT_SIDES));
            assertEquals(commands.size(), sides);
            assertEquals(expectedSides.size(), commands.size());

            drawing.setFamilies(TileCollisionDrawing.FLOORS | TileCollisionDrawing.PLATFORMS);
            commands.clear();
            drawing.draw(commands, VIEW, WIDTH, HEIGHT, 1.0);
            final List<String> floors = lines(fixture,
                                              TileCollisionDrawing.DEFAULT_FLOORS,
                                              new float[]{30.0F, 100.0F, 40.0F, 90.0F},
                                              new float[]{40.0F, 100.0F, 45.0F, 90.0F},
                                              new float[]{45.0F, 90.0F, 50.0F, 90.0F},
                                              new float[]{55.0F, 100.0F, 60.0F, 90.0F},
                                              new float[]{0.0F, 80.0F, 10.0F, 90.0F});
            final List<String> platforms = lines(fixture,
                                                 TileCollisionDrawing.DEFAULT_PLATFORMS,
                                                 new float[]{10.0F, 90.0F, 20.0F, 90.0F});
            assertEquals(floors, entries(commands, TileCollisionDrawing.DEFAULT_FLOORS));
            assertEquals(platforms, entries(commands, TileCollisionDrawing.DEFAULT_PLATFORMS));
            assertEquals(floors.size() + platforms.size(), commands.size());

            drawing.setFamilies(TileCollisionDrawing.MARKS);
            commands.clear();
            drawing.draw(commands, VIEW, WIDTH, HEIGHT, 1.0);
            final int first = drawing.getMarkColor(0);
            final int second = drawing.getMarkColor(1);
            final int third = drawing.getMarkColor(3);
            assertEquals(expected(first, buffer ->
            {
                fixture.shapes.color(first);
                fixture.shapes.fillRectangle(buffer, 10.0F, 80.0F, 10.0F, 10.0F);
            }), entries(commands, first));
            assertEquals(expected(third, buffer ->
            {
                fixture.shapes.color(third);
                fixture.shapes.fillRectangle(buffer, 12.5F, 82.5F, 5.0F, 5.0F);
            }), entries(commands, third));
            assertEquals(expected(second, buffer ->
            {
                fixture.shapes.color(second);
                fixture.shapes.fillRectangle(buffer, 20.0F, 80.0F, 10.0F, 10.0F);
            }), entries(commands, second));
            assertEquals(3, commands.size());

            drawing.setFamilies(TileCollisionDrawing.MARKS | TileCollisionDrawing.NAMES);
            commands.clear();
            drawing.draw(commands, VIEW, WIDTH, HEIGHT, 1.0);
            assertEquals(texts(fixture,
                               TileCollisionDrawing.DEFAULT_NAMES,
                               new String[]{"HURT", "SPIKE", "LAVA"},
                               new double[]{11.0, 81.0},
                               new double[]{11.0, 81.0 + GLYPH},
                               new double[]{21.0, 81.0}),
                         entries(commands, TileCollisionDrawing.DEFAULT_NAMES));
            assertEquals(13, entries(commands, TileCollisionDrawing.DEFAULT_NAMES).size());
            drawing.setFamilies(TileCollisionDrawing.NAMES);
            commands.clear();
            assertEquals(0, drawing.draw(commands, VIEW, WIDTH, HEIGHT, 1.0));

            drawing.setColor(TileCollisionDrawing.SIDES, 0xFF000001);
            drawing.setColor(TileCollisionDrawing.FLOORS, 0xFF000002);
            drawing.setColor(TileCollisionDrawing.PLATFORMS, 0xFF000003);
            drawing.setColor(TileCollisionDrawing.NAMES, 0xFF000004);
            drawing.setMarkColor(0, 0x80000005);
            drawing.setFamilies(TileCollisionDrawing.ALL);
            commands.clear();
            drawing.draw(commands, VIEW, WIDTH, HEIGHT, 1.0);
            final int lineEntries = lines(fixture, 1, new float[]{0.0F, 0.0F, 10.0F, 0.0F}).size();
            assertEquals(9 * lineEntries, entries(commands, 0xFF000001).size());
            assertEquals(5 * lineEntries, entries(commands, 0xFF000002).size());
            assertEquals(lineEntries, entries(commands, 0xFF000003).size());
            assertEquals(1, entries(commands, 0x80000005).size());
            assertEquals(13, entries(commands, 0xFF000004).size());

            drawing.setFamilies(TileCollisionDrawing.SIDES | TileCollisionDrawing.FLOORS);
            drawing.setColor(TileCollisionDrawing.SIDES, TileCollisionDrawing.DEFAULT_SIDES);
            drawing.setColor(TileCollisionDrawing.FLOORS, TileCollisionDrawing.DEFAULT_FLOORS);
            commands.clear();
            drawing.draw(commands, view(10.0, -40.0, 100.0), 20, HEIGHT, 1.0);
            assertTrue(entries(commands, TileCollisionDrawing.DEFAULT_SIDES).isEmpty());
            assertEquals(lines(fixture,
                               TileCollisionDrawing.DEFAULT_FLOORS,
                               new float[]{-10.0F, 100.0F, 0.0F, 90.0F},
                               new float[]{0.0F, 100.0F, 5.0F, 90.0F},
                               new float[]{5.0F, 90.0F, 10.0F, 90.0F},
                               new float[]{15.0F, 100.0F, 20.0F, 90.0F}),
                         entries(commands, TileCollisionDrawing.DEFAULT_FLOORS));

            final int side = 30;
            final TileMap big = new TileMap(fixture.sheets, TILES, side, side);
            big.getTileset().setCollision(ROCK, TileCollision.SOLID);
            for (int ty = 0; ty < side; ty++)
            {
                for (int tx = 0; tx < side; tx++)
                {
                    big.set(tx, ty, ROCK);
                }
            }
            final TileCollisionDrawing all = new TileCollisionDrawing(big, null, fixture.shapes, fixture.font);
            all.setFamilies(TileCollisionDrawing.SIDES);
            final int added = all.draw(new CommandBuffer(WIDTH, HEIGHT, CAPACITY),
                                       view(4.0, 0.0, HEIGHT),
                                       WIDTH,
                                       HEIGHT,
                                       1.0);
            assertEquals(side * side * 4 * lineEntries, added);
            big.close();
            map.close();
        }
    }

    /**
     * The level markers drawn into a buffer: the rectangles, the polygons and the points of the shapes, the polylines
     * apart, a cross for an entry, the area and the restart point of a checkpoint, the area of an exit, and the names
     * beside the markers drawn (LevelMarkersDrawingTest.testAreas, testPaths, testEntries, testCheckpoints,
     * testExits, testNames).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testLevelMarkers() throws IOException
    {
        try (Fixture fixture = new Fixture())
        {
            final List<LevelShape> shapes = List.of(new LevelShape("ZONE",
                                                                   LevelShape.Kind.RECTANGLE,
                                                                   List.of(2.0, 3.0, 4.0, 2.0)),
                                                    new LevelShape("TRI",
                                                                   LevelShape.Kind.POLYGON,
                                                                   List.of(1.0, 1.0, 3.0, 1.0, 2.0, 3.0)),
                                                    new LevelShape("PATH",
                                                                   LevelShape.Kind.POLYLINE,
                                                                   List.of(5.0, 5.0, 7.0, 5.0, 7.0, 7.0)),
                                                    new LevelShape("SPOT", LevelShape.Kind.POINT, List.of(9.0, 2.0)));
            final ObjectLayer objects = new ObjectLayer("OBJECTS",
                                                        List.of(),
                                                        shapes,
                                                        List.of(new LevelEntry("START", 1.0, 1.0)),
                                                        List.of(new LevelCheckpoint("GATE",
                                                                                    new LevelArea(10.0, 2.0, 2.0, 3.0),
                                                                                    11.0,
                                                                                    1.5,
                                                                                    2)),
                                                        List.of(new LevelExit("WARP",
                                                                              new LevelArea(13.0, 0.0, 1.0, 2.0),
                                                                              TARGET,
                                                                              "START",
                                                                              Transition.FADE)));
            final Level level = new Level(16, 12, 1.0, List.of(objects), null, null);
            final LevelMarkersDrawing drawing = new LevelMarkersDrawing(level, fixture.shapes, fixture.font);
            final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, CAPACITY);
            assertEquals(LevelMarkersDrawing.ALL, drawing.getFamilies());

            drawing.setFamilies(LevelMarkersDrawing.AREAS);
            final int areas = drawing.draw(commands, VIEW, WIDTH, HEIGHT, 1.0);
            final int color = LevelMarkersDrawing.DEFAULT_AREAS;
            final List<String> rectangles = expected(color, buffer ->
            {
                fixture.shapes.color(color);
                fixture.shapes.rectangle(buffer, 20.0F, 50.0F, 40.0F, 20.0F);
                fixture.shapes.line(buffer, 10.0F, 90.0F, 30.0F, 90.0F);
                fixture.shapes.line(buffer, 30.0F, 90.0F, 20.0F, 70.0F);
                fixture.shapes.line(buffer, 20.0F, 70.0F, 10.0F, 90.0F);
                fixture.shapes.fillRectangle(buffer, 88.5F, 78.5F, 3.0F, 3.0F);
            });
            assertEquals(rectangles, entries(commands, color));
            assertEquals(rectangles.size(), commands.size());
            assertEquals(commands.size(), areas);

            drawing.setFamilies(LevelMarkersDrawing.PATHS);
            commands.clear();
            drawing.draw(commands, VIEW, WIDTH, HEIGHT, 1.0);
            final int paths = LevelMarkersDrawing.DEFAULT_PATHS;
            final List<String> polylines = expected(paths, buffer ->
            {
                fixture.shapes.color(paths);
                fixture.shapes.line(buffer, 50.0F, 50.0F, 70.0F, 50.0F);
                fixture.shapes.fillRectangle(buffer, 48.5F, 48.5F, 3.0F, 3.0F);
                fixture.shapes.line(buffer, 70.0F, 50.0F, 70.0F, 30.0F);
                fixture.shapes.fillRectangle(buffer, 68.5F, 48.5F, 3.0F, 3.0F);
                fixture.shapes.fillRectangle(buffer, 68.5F, 28.5F, 3.0F, 3.0F);
            });
            assertEquals(polylines, entries(commands, paths));
            assertEquals(polylines.size(), commands.size());

            drawing.setFamilies(LevelMarkersDrawing.ENTRIES);
            commands.clear();
            drawing.draw(commands, VIEW, WIDTH, HEIGHT, 1.0);
            final List<String> cross = lines(fixture,
                                             LevelMarkersDrawing.DEFAULT_ENTRIES,
                                             new float[]{7.0F, 90.0F, 13.0F, 90.0F},
                                             new float[]{10.0F, 87.0F, 10.0F, 93.0F});
            assertEquals(cross, entries(commands, LevelMarkersDrawing.DEFAULT_ENTRIES));
            assertEquals(cross.size(), commands.size());

            drawing.setFamilies(LevelMarkersDrawing.CHECKPOINTS);
            commands.clear();
            drawing.draw(commands, VIEW, WIDTH, HEIGHT, 1.0);
            final int checkpoints = LevelMarkersDrawing.DEFAULT_CHECKPOINTS;
            final List<String> gate = expected(checkpoints, buffer ->
            {
                fixture.shapes.color(checkpoints);
                fixture.shapes.rectangle(buffer, 100.0F, 50.0F, 20.0F, 30.0F);
                fixture.shapes.line(buffer, 107.0F, 85.0F, 113.0F, 85.0F);
                fixture.shapes.line(buffer, 110.0F, 82.0F, 110.0F, 88.0F);
            });
            assertEquals(gate, entries(commands, checkpoints));
            assertEquals(gate.size(), commands.size());

            drawing.setFamilies(LevelMarkersDrawing.EXITS);
            commands.clear();
            drawing.draw(commands, VIEW, WIDTH, HEIGHT, 1.0);
            final int exits = LevelMarkersDrawing.DEFAULT_EXITS;
            final List<String> warp = expected(exits, buffer ->
            {
                fixture.shapes.color(exits);
                fixture.shapes.rectangle(buffer, 130.0F, 80.0F, 10.0F, 20.0F);
            });
            assertEquals(warp, entries(commands, exits));
            assertEquals(warp.size(), commands.size());

            drawing.setFamilies(LevelMarkersDrawing.ALL);
            commands.clear();
            drawing.draw(commands, VIEW, WIDTH, HEIGHT, 1.0);
            final List<String> names = texts(fixture,
                                             LevelMarkersDrawing.DEFAULT_NAMES,
                                             new String[]{"ZONE", "TRI", "PATH", "SPOT", "START", "GATE #2",
                                                          "WARP > levels/next:START"},
                                             new double[]{22.0, 52.0},
                                             new double[]{12.0, 92.0},
                                             new double[]{52.0, 52.0},
                                             new double[]{92.0, 82.0},
                                             new double[]{12.0, 92.0},
                                             new double[]{102.0, 52.0},
                                             new double[]{132.0, 82.0});
            assertEquals(names, entries(commands, LevelMarkersDrawing.DEFAULT_NAMES));
            assertTrue(names.size() > 7);
            drawing.setFamilies(LevelMarkersDrawing.NAMES);
            commands.clear();
            assertEquals(0, drawing.draw(commands, VIEW, WIDTH, HEIGHT, 1.0));
            drawing.setFamilies(0);
            assertEquals(0, drawing.draw(commands, VIEW, WIDTH, HEIGHT, 1.0));
        }
    }

    /**
     * The recording of a texture store: it only counts the textures alive.
     */
    private static final class Textures implements TextureStore
    {
        /** Textures created and not released. */
        private final Set<Integer> alive = new HashSet<>();
        /** Next texture handle. */
        private int next = 1;

        /**
         * Creates the store.
         */
        Textures()
        {
            super();
        }

        @Override
        public int create(int width, int height, int[] argb)
        {
            final int texture = next++;
            alive.add(Integer.valueOf(texture));
            return texture;
        }

        @Override
        public void prepare(int texture)
        {
            // Nothing to upload.
        }

        @Override
        public void release(int texture)
        {
            alive.remove(Integer.valueOf(texture));
        }
    }

    /**
     * The sheets, the font and the shapes over a store of textures, built in memory.
     */
    private static final class Fixture implements AutoCloseable
    {
        /** The sheets: the font and the tileset. */
        private final SheetGroup sheets;
        /** The font. */
        private final BitmapFont font;
        /** The shapes. */
        private final Shapes shapes;

        /**
         * Creates the fixture.
         *
         * @throws IOException If an image cannot be written.
         */
        Fixture() throws IOException
        {
            final Textures textures = new Textures();
            final MemoryProvider memory = new MemoryProvider();
            for (final ResourceKey key : new ResourceKey[]
            {
                FONT_IMAGE, TILES_IMAGE
            })
            {
                try (OutputStream output = memory.openWrite(key))
                {
                    output.write(0);
                }
            }
            final ImageCache cache = new ImageCache(new Resources(memory), textures);
            cache.setDecoder("fnt", input -> new PixelBuffer(GLYPH * CHARACTERS.length(), GLYPH));
            cache.setDecoder("til", input -> new PixelBuffer(TILE * TILE_COUNT, TILE));
            sheets = new SheetGroup(cache);
            font = new BitmapFont(sheets.add(FONT, FONT_IMAGE, new SheetGrid(GLYPH, GLYPH)), CHARACTERS, ADVANCE);
            sheets.add(TILES, TILES_IMAGE, new SheetGrid(TILE, TILE));
            shapes = new Shapes(textures);
        }

        @Override
        public void close()
        {
            shapes.close();
            sheets.release();
        }
    }
}
