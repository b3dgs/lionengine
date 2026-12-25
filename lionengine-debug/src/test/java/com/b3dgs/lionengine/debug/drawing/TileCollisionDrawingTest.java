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
package com.b3dgs.lionengine.debug.drawing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.debug.DebugFixture;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.TileShapes;
import com.b3dgs.lionengine.physics.TileSides;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileMarks;
import com.b3dgs.lionengine.tilemap.TileOrientation;
import com.b3dgs.lionengine.tilemap.Tileset;

/**
 * Test of {@link TileCollisionDrawing}.
 */
final class TileCollisionDrawingTest
{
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
    /** Width of the map, in tiles. */
    private static final int WIDTH = 6;
    /** Height of the map, in tiles. */
    private static final int HEIGHT = 4;
    /** View: 10 pixels per meter, the ground at the bottom of the frame. */
    private static final CameraView VIEW = EntrySignatures.view(10.0, 0.0, 100.0);
    /** Marks of the cell with own marks: {@code 0} and {@code 3}. */
    private static final int OWN = 0b1001;
    /** Tolerance of the allocation measure, in bytes. */
    private static final long ALLOCATION_TOLERANCE = 64L;
    /** Frames of the allocation measure. */
    private static final int FRAMES = 200;
    /** Capacity of the command buffers. */
    private static final int CAPACITY = 4096;

    /** The fixture. */
    private DebugFixture fixture;
    /** The map. */
    private TileMap map;
    /** The marks of the map. */
    private TileMarks marks;
    /** The drawing. */
    private TileCollisionDrawing drawing;
    /** The command buffer. */
    private CommandBuffer commands;

    /**
     * Builds the map, one cell of each kind, and its drawing.
     */
    @BeforeEach
    void setUp()
    {
        fixture = new DebugFixture();
        map = new TileMap(fixture.getSheets(), DebugFixture.TILES, WIDTH, HEIGHT);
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
        marks = new TileMarks(map);
        marks.set(1, 1, OWN);
        drawing = new TileCollisionDrawing(map, marks, fixture.getShapes(), fixture.getFont());
        drawing.setMarkNames(new String[]
        {
            "HURT", "LAVA", null, "SPIKE"
        });
        commands = new CommandBuffer(EntrySignatures.WIDTH, EntrySignatures.HEIGHT, CAPACITY);
    }

    /**
     * Closes the map and the fixture.
     */
    @AfterEach
    void tearDown()
    {
        if (!map.isClosed())
        {
            map.close();
        }
        fixture.close();
    }

    /**
     * Draws a frame and returns it.
     *
     * @param families The families drawn.
     * @return The recorded frame.
     */
    private List<RecordedCommand> frame(int families)
    {
        drawing.setFamilies(families);
        commands.clear();
        drawing.draw(commands, VIEW, EntrySignatures.WIDTH, EntrySignatures.HEIGHT, 1.0);
        fixture.getBackend().present(commands);
        return fixture.getBackend().getLastFrame();
    }

    /**
     * Describes the lines the shapes draw directly.
     *
     * @param color The color of the lines.
     * @param lines The lines, each {@code x1, y1, x2, y2}.
     * @return One line per entry.
     */
    private List<String> lines(int color, float[]... lines)
    {
        return EntrySignatures.lines(fixture.getBackend(), fixture.getShapes(), color, lines);
    }

    /**
     * Describes the filled rectangle the shapes draw directly.
     *
     * @param color The color of the rectangle.
     * @param x The left.
     * @param y The top.
     * @param size The width and the height.
     * @return One line per entry.
     */
    private List<String> fill(int color, float x, float y, float size)
    {
        return EntrySignatures.expected(fixture.getBackend(), color, buffer ->
        {
            fixture.getShapes().color(color);
            fixture.getShapes().fillRectangle(buffer, x, y, size, size);
        });
    }

    /**
     * Describes the texts the font draws directly.
     *
     * @param color The color of the texts.
     * @param texts The texts, each {@code x, y} then the text in {@code text}.
     * @param positions The positions of the texts, each {@code x, y}.
     * @return One line per entry.
     */
    private List<String> texts(int color, String[] texts, double[]... positions)
    {
        return EntrySignatures.expected(fixture.getBackend(), color, buffer ->
        {
            for (int i = 0; i < texts.length; i++)
            {
                fixture.getFont().draw(buffer, texts[i], positions[i][0], positions[i][1], new TextStyle().tint(color));
            }
        });
    }

    /**
     * The sides: a line on each side of a solid cell, the top of a one-way cell, the sides of a sided cell after its
     * orientation, and nothing else.
     */
    @Test
    void testSides()
    {
        final List<RecordedCommand> frame = frame(TileCollisionDrawing.SIDES);

        assertEquals(lines(TileCollisionDrawing.DEFAULT_SIDES,
                           new float[]
                           {
                               0.0F, 90.0F, 0.0F, 100.0F
                           },
                           new float[]
                           {
                               10.0F, 90.0F, 10.0F, 100.0F
                           },
                           new float[]
                           {
                               0.0F, 90.0F, 10.0F, 90.0F
                           },
                           new float[]
                           {
                               0.0F, 100.0F, 10.0F, 100.0F
                           },
                           new float[]
                           {
                               10.0F, 90.0F, 20.0F, 90.0F
                           },
                           new float[]
                           {
                               20.0F, 90.0F, 20.0F, 100.0F
                           },
                           new float[]
                           {
                               20.0F, 100.0F, 30.0F, 100.0F
                           },
                           new float[]
                           {
                               0.0F, 70.0F, 0.0F, 80.0F
                           },
                           new float[]
                           {
                               0.0F, 70.0F, 10.0F, 70.0F
                           }),
                     EntrySignatures.of(frame, TileCollisionDrawing.DEFAULT_SIDES));
        assertEquals(EntrySignatures.of(frame, TileCollisionDrawing.DEFAULT_SIDES).size(), frame.size());
    }

    /**
     * The floors: the surface of each slope cell clipped to its cell, cut where it meets the top, without the part
     * that has no floor, a flipped cell mirrored, and the tops of the one-way cells in their own color.
     */
    @Test
    void testFloors()
    {
        final List<RecordedCommand> frame = frame(TileCollisionDrawing.FLOORS | TileCollisionDrawing.PLATFORMS);

        assertEquals(lines(TileCollisionDrawing.DEFAULT_FLOORS,
                           new float[]
                           {
                               30.0F, 100.0F, 40.0F, 90.0F
                           },
                           new float[]
                           {
                               40.0F, 100.0F, 45.0F, 90.0F
                           },
                           new float[]
                           {
                               45.0F, 90.0F, 50.0F, 90.0F
                           },
                           new float[]
                           {
                               55.0F, 100.0F, 60.0F, 90.0F
                           },
                           new float[]
                           {
                               0.0F, 80.0F, 10.0F, 90.0F
                           }),
                     EntrySignatures.of(frame, TileCollisionDrawing.DEFAULT_FLOORS));
        assertEquals(lines(TileCollisionDrawing.DEFAULT_PLATFORMS, new float[]
        {
            10.0F, 90.0F, 20.0F, 90.0F
        }), EntrySignatures.of(frame, TileCollisionDrawing.DEFAULT_PLATFORMS));
        assertEquals(EntrySignatures.of(frame, TileCollisionDrawing.DEFAULT_FLOORS).size()
                     + EntrySignatures.of(frame, TileCollisionDrawing.DEFAULT_PLATFORMS).size(),
                     frame.size());
    }

    /**
     * The marks: each cell with marks filled in the color of its lowest mark, the inset square in the color of its
     * highest one when it has several, the tile marks counted with the own marks, and no name without {@code NAMES}.
     */
    @Test
    void testMarks()
    {
        final List<RecordedCommand> frame = frame(TileCollisionDrawing.MARKS);

        final int first = drawing.getMarkColor(0);
        final int second = drawing.getMarkColor(1);
        final int third = drawing.getMarkColor(3);
        assertEquals(fill(first, 10.0F, 80.0F, 10.0F), EntrySignatures.of(frame, first));
        assertEquals(fill(third, 12.5F, 82.5F, 5.0F), EntrySignatures.of(frame, third));
        assertEquals(fill(second, 20.0F, 80.0F, 10.0F), EntrySignatures.of(frame, second));
        assertEquals(3, frame.size());
    }

    /**
     * The names of the marks, one line for the lowest mark and one under it for the highest, only with the marks.
     */
    @Test
    void testNames()
    {
        final List<RecordedCommand> frame = frame(TileCollisionDrawing.MARKS | TileCollisionDrawing.NAMES);

        final int color = TileCollisionDrawing.DEFAULT_NAMES;
        assertEquals(texts(color,
                           new String[]
                           {
                               "HURT", "SPIKE", "LAVA"
                           },
                           new double[]
                           {
                               11.0, 81.0
                           },
                           new double[]
                           {
                               11.0, 81.0 + DebugFixture.GLYPH
                           },
                           new double[]
                           {
                               21.0, 81.0
                           }),
                     EntrySignatures.of(frame, color));
        assertEquals(13, EntrySignatures.of(frame, color).size());
        assertEquals(0, frame(TileCollisionDrawing.NAMES).size());
    }

    /**
     * The colors are set by the game, each family its own; the family of the marks has none, each mark having one.
     */
    @Test
    void testColors()
    {
        final int[] families =
        {
            TileCollisionDrawing.SIDES, TileCollisionDrawing.FLOORS, TileCollisionDrawing.PLATFORMS,
            TileCollisionDrawing.NAMES
        };
        final int[] defaults =
        {
            TileCollisionDrawing.DEFAULT_SIDES, TileCollisionDrawing.DEFAULT_FLOORS,
            TileCollisionDrawing.DEFAULT_PLATFORMS, TileCollisionDrawing.DEFAULT_NAMES
        };
        for (int i = 0; i < families.length; i++)
        {
            assertEquals(defaults[i], drawing.getColor(families[i]));
            drawing.setColor(families[i], 0xFF000001 + i);
            assertEquals(0xFF000001 + i, drawing.getColor(families[i]));
        }
        drawing.setMarkColor(0, 0x80000005);
        final List<RecordedCommand> frame = frame(TileCollisionDrawing.ALL);

        assertEquals(0x80000005, drawing.getMarkColor(0));
        assertEquals(9, EntrySignatures.of(frame, 0xFF000001).size() / lineEntries());
        assertEquals(5, EntrySignatures.of(frame, 0xFF000002).size() / lineEntries());
        assertEquals(1, EntrySignatures.of(frame, 0xFF000003).size() / lineEntries());
        assertEquals(1, EntrySignatures.of(frame, 0x80000005).size());
        assertEquals(13, EntrySignatures.of(frame, 0xFF000004).size());
    }

    /**
     * Returns the entries of one line.
     *
     * @return The entries.
     */
    private int lineEntries()
    {
        return lines(1, new float[]
        {
            0.0F, 0.0F, 10.0F, 0.0F
        }).size();
    }

    /**
     * Only the cells in view are read, with a cell of margin: a view of the right half draws nothing of the left
     * cells.
     */
    @Test
    void testOnlyCellsInView()
    {
        drawing.setFamilies(TileCollisionDrawing.SIDES | TileCollisionDrawing.FLOORS);
        commands.clear();
        final CameraView shifted = EntrySignatures.view(10.0, -40.0, 100.0);
        drawing.draw(commands, shifted, 20, EntrySignatures.HEIGHT, 1.0);
        fixture.getBackend().present(commands);
        final List<RecordedCommand> frame = fixture.getBackend().getLastFrame();

        assertTrue(EntrySignatures.of(frame, TileCollisionDrawing.DEFAULT_SIDES).isEmpty());
        assertEquals(lines(TileCollisionDrawing.DEFAULT_FLOORS,
                           new float[]
                           {
                               -10.0F, 100.0F, 0.0F, 90.0F
                           },
                           new float[]
                           {
                               0.0F, 100.0F, 5.0F, 90.0F
                           },
                           new float[]
                           {
                               5.0F, 90.0F, 10.0F, 90.0F
                           },
                           new float[]
                           {
                               15.0F, 100.0F, 20.0F, 90.0F
                           }),
                     EntrySignatures.of(frame, TileCollisionDrawing.DEFAULT_FLOORS));
    }

    /**
     * A drawing without marks draws none.
     */
    @Test
    void testNoMarks()
    {
        final TileCollisionDrawing plain = new TileCollisionDrawing(map,
                                                                    null,
                                                                    fixture.getShapes(),
                                                                    fixture.getFont());
        assertEquals(TileCollisionDrawing.ALL, plain.getFamilies());
        commands.clear();
        final int without = plain.draw(commands, VIEW, EntrySignatures.WIDTH, EntrySignatures.HEIGHT, 1.0);
        drawing.setFamilies(TileCollisionDrawing.SIDES | TileCollisionDrawing.FLOORS | TileCollisionDrawing.PLATFORMS);
        commands.clear();

        assertTrue(without > 0);
        assertEquals(drawing.draw(commands, VIEW, EntrySignatures.WIDTH, EntrySignatures.HEIGHT, 1.0), without);
    }

    /**
     * The drawing of the shapes given to a collision draws what they return, not what the map under them holds: a cell
     * whose ground is taken out draws nothing, the marks still drawn (ADR-0517).
     */
    @Test
    void testOwnTiles()
    {
        final TileShapes empty = (area, results) -> 0;
        drawing = new TileCollisionDrawing(empty, map.getTileSize(), marks, fixture.getShapes(), fixture.getFont());

        assertTrue(frame(TileCollisionDrawing.SIDES
                         | TileCollisionDrawing.FLOORS
                         | TileCollisionDrawing.PLATFORMS).isEmpty());
        assertEquals(3, frame(TileCollisionDrawing.MARKS).size());

        final Box rock = new Box(0.5, 0.5, 1.0, 1.0);
        final TileShapes one = (area, results) ->
        {
            final int count = rock.overlaps(area) ? 1 : 0;
            if (count > 0 && results.length > 0)
            {
                results[0].set(rock);
            }
            return count;
        };
        drawing = new TileCollisionDrawing(one, 1.0, null, fixture.getShapes(), fixture.getFont());

        assertEquals(4 * lineEntries(), frame(TileCollisionDrawing.ALL).size());
    }

    /**
     * The drawing of a map given as shapes, with the size of its cells, adds the commands of the drawing of the map
     * (ADR-0517).
     */
    @Test
    void testMapAsTiles()
    {
        drawing = new TileCollisionDrawing(map, marks, fixture.getShapes(), fixture.getFont());
        final List<String> expected = signatures();
        drawing = new TileCollisionDrawing(map, map.getTileSize(), marks, fixture.getShapes(), fixture.getFont());

        assertFalse(expected.isEmpty());
        assertEquals(expected, signatures());
    }

    /**
     * Describes a frame with every family, color by color.
     *
     * @return One line per entry.
     */
    private List<String> signatures()
    {
        final List<RecordedCommand> frame = frame(TileCollisionDrawing.ALL);
        final List<String> found = new ArrayList<>();
        for (final int color : new int[]
        {
            TileCollisionDrawing.DEFAULT_SIDES, TileCollisionDrawing.DEFAULT_FLOORS,
            TileCollisionDrawing.DEFAULT_PLATFORMS, TileCollisionDrawing.DEFAULT_NAMES, drawing.getMarkColor(0),
            drawing.getMarkColor(1), drawing.getMarkColor(3)
        })
        {
            found.addAll(EntrySignatures.of(frame, color));
        }
        return found;
    }

    /**
     * Shapes and sizes that are refused (ADR-0517).
     */
    @Test
    void testInvalidTiles()
    {
        final Shapes shapes = fixture.getShapes();
        final BitmapFont font = fixture.getFont();
        assertThrows(IllegalArgumentException.class,
                     () -> new TileCollisionDrawing(null, 1.0, marks, shapes, font));
        assertThrows(IllegalArgumentException.class,
                     () -> new TileCollisionDrawing(map, 1.0, marks, null, font));
        assertThrows(IllegalArgumentException.class,
                     () -> new TileCollisionDrawing(map, 1.0, marks, shapes, null));
        for (final double size : new double[]
        {
            0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY
        })
        {
            assertThrows(IllegalArgumentException.class,
                         () -> new TileCollisionDrawing(map, size, marks, shapes, font));
        }
    }

    /**
     * Every family off adds nothing and reads nothing, even from a closed map.
     */
    @Test
    void testFamiliesOff()
    {
        drawing.setFamilies(0);
        map.close();
        commands.clear();

        assertEquals(0, drawing.getFamilies());
        assertEquals(0, drawing.draw(commands, VIEW, EntrySignatures.WIDTH, EntrySignatures.HEIGHT, 1.0));
        assertEquals(0, commands.size());
        drawing.setFamilies(TileCollisionDrawing.SIDES);
        assertThrows(IllegalStateException.class,
                     () -> drawing.draw(commands, VIEW, EntrySignatures.WIDTH, EntrySignatures.HEIGHT, 1.0));
    }

    /**
     * More cells in view than the buffers hold: they grow once and everything is drawn.
     */
    @Test
    void testManyCells()
    {
        final int side = 30;
        final TileMap big = new TileMap(fixture.getSheets(), DebugFixture.TILES, side, side);
        big.getTileset().setCollision(ROCK, TileCollision.SOLID);
        for (int ty = 0; ty < side; ty++)
        {
            for (int tx = 0; tx < side; tx++)
            {
                big.set(tx, ty, ROCK);
            }
        }
        final TileCollisionDrawing all = new TileCollisionDrawing(big, null, fixture.getShapes(), fixture.getFont());
        all.setFamilies(TileCollisionDrawing.SIDES);
        final CommandBuffer buffer = new CommandBuffer(EntrySignatures.WIDTH, EntrySignatures.HEIGHT, CAPACITY);
        final int added = all.draw(buffer,
                                   EntrySignatures.view(4.0, 0.0, EntrySignatures.HEIGHT),
                                   EntrySignatures.WIDTH,
                                   EntrySignatures.HEIGHT,
                                   1.0);
        big.close();

        assertEquals(side * side * 4 * lineEntries(), added);
    }

    /**
     * The families are a mask of the drawing, the marks are in range, the arguments are not {@code null}.
     */
    @Test
    void testInvalid()
    {
        assertThrows(IllegalArgumentException.class, () -> drawing.setFamilies(TileCollisionDrawing.ALL + 1));
        assertThrows(IllegalArgumentException.class, () -> drawing.setColor(TileCollisionDrawing.MARKS, 0));
        assertThrows(IllegalArgumentException.class, () -> drawing.getColor(TileCollisionDrawing.MARKS));
        assertThrows(IllegalArgumentException.class, () -> drawing.setMarkColor(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> drawing.setMarkColor(TileCollisionDrawing.MARK_COUNT, 0));
        assertThrows(IllegalArgumentException.class, () -> drawing.getMarkColor(TileCollisionDrawing.MARK_COUNT));
        assertThrows(IllegalArgumentException.class, () -> drawing.setMarkNames(null));
        final Shapes shapes = fixture.getShapes();
        final BitmapFont font = fixture.getFont();
        assertThrows(IllegalArgumentException.class,
                     () -> new TileCollisionDrawing(null, marks, shapes, font));
        assertThrows(IllegalArgumentException.class,
                     () -> new TileCollisionDrawing(map, marks, null, font));
        assertThrows(IllegalArgumentException.class,
                     () -> new TileCollisionDrawing(map, marks, shapes, null));
        assertThrows(IllegalArgumentException.class,
                     () -> drawing.draw(null, VIEW, EntrySignatures.WIDTH, EntrySignatures.HEIGHT, 1.0));
        assertThrows(IllegalArgumentException.class,
                     () -> drawing.draw(commands, null, EntrySignatures.WIDTH, EntrySignatures.HEIGHT, 1.0));
        assertThrows(IllegalArgumentException.class,
                     () -> drawing.draw(commands, VIEW, 0, EntrySignatures.HEIGHT, 1.0));
        assertThrows(IllegalArgumentException.class,
                     () -> drawing.draw(commands, VIEW, EntrySignatures.WIDTH, 0, 1.0));
        assertEquals(0, commands.size());
    }

    /**
     * A frame with every family on allocates nothing in steady state, and a frame with every family off nothing and
     * adds no command.
     */
    @Test
    void testDrawAllocatesNothing()
    {
        drawing.setFamilies(TileCollisionDrawing.ALL);
        final long on = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < FRAMES; i++)
            {
                commands.clear();
                drawing.draw(commands, VIEW, EntrySignatures.WIDTH, EntrySignatures.HEIGHT, 1.0);
            }
        }, ALLOCATION_TOLERANCE);
        assertTrue(on < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + on);
        assertTrue(commands.size() > 0);

        drawing.setFamilies(0);
        final long off = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < FRAMES; i++)
            {
                commands.clear();
                drawing.draw(commands, VIEW, EntrySignatures.WIDTH, EntrySignatures.HEIGHT, 1.0);
            }
        }, ALLOCATION_TOLERANCE);
        assertTrue(off < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + off);
        assertEquals(0, commands.size());
    }
}
