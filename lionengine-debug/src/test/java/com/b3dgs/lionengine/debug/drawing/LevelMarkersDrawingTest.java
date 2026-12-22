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

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.camera.ViewTransform;
import com.b3dgs.lionengine.debug.DebugFixture;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelArea;
import com.b3dgs.lionengine.level.LevelCheckpoint;
import com.b3dgs.lionengine.level.LevelEntry;
import com.b3dgs.lionengine.level.LevelExit;
import com.b3dgs.lionengine.level.LevelShape;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.Transition;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.testsupport.RecordedCommand;

/**
 * Test of {@link LevelMarkersDrawing}.
 */
final class LevelMarkersDrawingTest
{
    /** View: 10 pixels per meter, the ground at the bottom of the frame. */
    private static final ViewTransform VIEW = new ViewTransform(10.0, 0.0, 100.0);
    /** Target of the exit. */
    private static final ResourceKey TARGET = new ResourceKey("levels/next");
    /** Tolerance of the allocation measure, in bytes. */
    private static final long ALLOCATION_TOLERANCE = 64L;
    /** Frames of the allocation measure. */
    private static final int FRAMES = 200;
    /** Capacity of the command buffers. */
    private static final int CAPACITY = 4096;

    /** The fixture. */
    private DebugFixture fixture;
    /** The level. */
    private Level level;
    /** The drawing. */
    private LevelMarkersDrawing drawing;
    /** The command buffer. */
    private CommandBuffer commands;

    /**
     * Builds a level with every marker and its drawing.
     */
    @BeforeEach
    void setUp()
    {
        fixture = new DebugFixture();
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
        level = new Level(16, 12, 1.0, List.of(objects), null, null);
        drawing = new LevelMarkersDrawing(level, fixture.getShapes(), fixture.getFont());
        commands = new CommandBuffer(EntrySignatures.WIDTH, EntrySignatures.HEIGHT, CAPACITY);
    }

    /**
     * Closes the fixture.
     */
    @AfterEach
    void tearDown()
    {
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
     * A level placed at an offset has every marker there: the frame is the one of the level at the origin under a view
     * moved by the offset (KIT-3, ADR-0467).
     */
    @Test
    void testOffset()
    {
        final LevelMarkersDrawing placed = new LevelMarkersDrawing(level,
                                                                   100.0,
                                                                   -4.0,
                                                                   fixture.getShapes(),
                                                                   fixture.getFont());
        final List<RecordedCommand> expected = frame(LevelMarkersDrawing.ALL);
        commands.clear();
        final ViewTransform moved = new ViewTransform(10.0, -1000.0, 60.0);
        placed.draw(commands, moved, EntrySignatures.WIDTH, EntrySignatures.HEIGHT, 1.0);
        fixture.getBackend().present(commands);
        final List<RecordedCommand> frame = fixture.getBackend().getLastFrame();

        assertEquals(expected.size(), frame.size());
        for (int i = 0; i < frame.size(); i++)
        {
            assertEquals(expected.get(i).getX(), frame.get(i).getX(), 1.0E-3F);
            assertEquals(expected.get(i).getY(), frame.get(i).getY(), 1.0E-3F);
        }
        final Shapes shapes = fixture.getShapes();
        final BitmapFont font = fixture.getFont();
        assertThrows(IllegalArgumentException.class,
                     () -> new LevelMarkersDrawing(level, Double.NaN, 0.0, shapes, font));
        assertThrows(IllegalArgumentException.class,
                     () -> new LevelMarkersDrawing(level, 0.0, Double.POSITIVE_INFINITY, shapes, font));
    }

    /**
     * The rectangles, the polygons and the points of the shapes are drawn, the polylines are not.
     */
    @Test
    void testAreas()
    {
        final List<RecordedCommand> frame = frame(LevelMarkersDrawing.AREAS);

        final int color = LevelMarkersDrawing.DEFAULT_AREAS;
        final List<String> expected = EntrySignatures.expected(fixture.getBackend(), color, buffer ->
        {
            fixture.getShapes().color(color);
            fixture.getShapes().rectangle(buffer, 20.0F, 50.0F, 40.0F, 20.0F);
            fixture.getShapes().line(buffer, 10.0F, 90.0F, 30.0F, 90.0F);
            fixture.getShapes().line(buffer, 30.0F, 90.0F, 20.0F, 70.0F);
            fixture.getShapes().line(buffer, 20.0F, 70.0F, 10.0F, 90.0F);
            fixture.getShapes().fillRectangle(buffer, 88.5F, 78.5F, 3.0F, 3.0F);
        });
        assertEquals(expected, EntrySignatures.of(frame, color));
        assertEquals(expected.size(), frame.size());
    }

    /**
     * The polylines are drawn open, with a square on each point.
     */
    @Test
    void testPaths()
    {
        final List<RecordedCommand> frame = frame(LevelMarkersDrawing.PATHS);

        final int color = LevelMarkersDrawing.DEFAULT_PATHS;
        final List<String> expected = EntrySignatures.expected(fixture.getBackend(), color, buffer ->
        {
            fixture.getShapes().color(color);
            fixture.getShapes().line(buffer, 50.0F, 50.0F, 70.0F, 50.0F);
            fixture.getShapes().fillRectangle(buffer, 48.5F, 48.5F, 3.0F, 3.0F);
            fixture.getShapes().line(buffer, 70.0F, 50.0F, 70.0F, 30.0F);
            fixture.getShapes().fillRectangle(buffer, 68.5F, 48.5F, 3.0F, 3.0F);
            fixture.getShapes().fillRectangle(buffer, 68.5F, 28.5F, 3.0F, 3.0F);
        });
        assertEquals(expected, EntrySignatures.of(frame, color));
        assertEquals(expected.size(), frame.size());
    }

    /**
     * An entry is a cross at its position.
     */
    @Test
    void testEntries()
    {
        final List<RecordedCommand> frame = frame(LevelMarkersDrawing.ENTRIES);

        final int color = LevelMarkersDrawing.DEFAULT_ENTRIES;
        assertEquals(lines(color, new float[]
        {
            7.0F, 90.0F, 13.0F, 90.0F
        }, new float[]
        {
            10.0F, 87.0F, 10.0F, 93.0F
        }), EntrySignatures.of(frame, color));
        assertEquals(EntrySignatures.of(frame, color).size(), frame.size());
    }

    /**
     * A checkpoint is its area outlined and its restart point as a cross.
     */
    @Test
    void testCheckpoints()
    {
        final List<RecordedCommand> frame = frame(LevelMarkersDrawing.CHECKPOINTS);

        final int color = LevelMarkersDrawing.DEFAULT_CHECKPOINTS;
        final List<String> expected = EntrySignatures.expected(fixture.getBackend(), color, buffer ->
        {
            fixture.getShapes().color(color);
            fixture.getShapes().rectangle(buffer, 100.0F, 50.0F, 20.0F, 30.0F);
            fixture.getShapes().line(buffer, 107.0F, 85.0F, 113.0F, 85.0F);
            fixture.getShapes().line(buffer, 110.0F, 82.0F, 110.0F, 88.0F);
        });
        assertEquals(expected, EntrySignatures.of(frame, color));
        assertEquals(expected.size(), frame.size());
    }

    /**
     * An exit is its area outlined.
     */
    @Test
    void testExits()
    {
        final List<RecordedCommand> frame = frame(LevelMarkersDrawing.EXITS);

        final int color = LevelMarkersDrawing.DEFAULT_EXITS;
        final List<String> expected = EntrySignatures.expected(fixture.getBackend(), color, buffer ->
        {
            fixture.getShapes().color(color);
            fixture.getShapes().rectangle(buffer, 130.0F, 80.0F, 10.0F, 20.0F);
        });
        assertEquals(expected, EntrySignatures.of(frame, color));
        assertEquals(expected.size(), frame.size());
    }

    /**
     * The names are drawn beside the markers drawn, with the order of a checkpoint and the target of an exit, and not
     * alone.
     */
    @Test
    void testNames()
    {
        final List<RecordedCommand> frame = frame(LevelMarkersDrawing.ALL);

        final int color = LevelMarkersDrawing.DEFAULT_NAMES;
        final String[] texts =
        {
            "ZONE", "TRI", "PATH", "SPOT", "START", "GATE #2", "WARP > levels/next:START"
        };
        final double[][] positions =
        {
            {
                22.0, 52.0
            },
            {
                12.0, 92.0
            },
            {
                52.0, 52.0
            },
            {
                92.0, 82.0
            },
            {
                12.0, 92.0
            },
            {
                102.0, 52.0
            },
            {
                132.0, 82.0
            }
        };
        final List<String> expected = EntrySignatures.expected(fixture.getBackend(), color, buffer ->
        {
            for (int i = 0; i < texts.length; i++)
            {
                fixture.getFont()
                       .draw(buffer, texts[i], positions[i][0], positions[i][1], new TextStyle().tint(color));
            }
        });
        assertEquals(expected, EntrySignatures.of(frame, color));
        assertTrue(expected.size() > texts.length);
        assertEquals(0, frame(LevelMarkersDrawing.NAMES).size());
    }

    /**
     * The colors are set by the game, each family its own.
     */
    @Test
    void testColors()
    {
        final int[] defaults =
        {
            LevelMarkersDrawing.DEFAULT_AREAS, LevelMarkersDrawing.DEFAULT_PATHS, LevelMarkersDrawing.DEFAULT_ENTRIES,
            LevelMarkersDrawing.DEFAULT_CHECKPOINTS, LevelMarkersDrawing.DEFAULT_EXITS,
            LevelMarkersDrawing.DEFAULT_NAMES
        };
        for (int i = 0; i < defaults.length; i++)
        {
            final int family = LevelMarkersDrawing.AREAS << i;
            assertEquals(defaults[i], drawing.getColor(family));
            drawing.setColor(family, 0xFF000001 + i);
            assertEquals(0xFF000001 + i, drawing.getColor(family));
        }
        final List<RecordedCommand> frame = frame(LevelMarkersDrawing.ALL);

        for (int color = 0xFF000001; color <= 0xFF000006; color++)
        {
            assertFalse(EntrySignatures.of(frame, color).isEmpty(), () -> "No entry");
        }
    }

    /**
     * Every family off adds nothing; the families are a mask of the drawing; the arguments are not {@code null}.
     */
    @Test
    void testFamiliesAndInvalid()
    {
        assertEquals(LevelMarkersDrawing.ALL, drawing.getFamilies());
        assertEquals(0, frame(0).size());
        assertEquals(0, drawing.getFamilies());
        assertThrows(IllegalArgumentException.class, () -> drawing.setFamilies(LevelMarkersDrawing.ALL + 1));
        final Level empty = new Level(1, 1, 1.0, List.of(), null, null);
        final Shapes shapes = fixture.getShapes();
        final BitmapFont font = fixture.getFont();
        assertThrows(IllegalArgumentException.class,
                     () -> new LevelMarkersDrawing(null, shapes, font));
        assertThrows(IllegalArgumentException.class, () -> new LevelMarkersDrawing(empty, null, font));
        assertThrows(IllegalArgumentException.class, () -> new LevelMarkersDrawing(empty, shapes, null));
        assertThrows(IllegalArgumentException.class,
                     () -> drawing.draw(null, VIEW, EntrySignatures.WIDTH, EntrySignatures.HEIGHT, 1.0));
        assertThrows(IllegalArgumentException.class,
                     () -> drawing.draw(commands, null, EntrySignatures.WIDTH, EntrySignatures.HEIGHT, 1.0));
        final LevelMarkersDrawing nothing = new LevelMarkersDrawing(empty, shapes, font);
        assertEquals(0, nothing.draw(commands, VIEW, EntrySignatures.WIDTH, EntrySignatures.HEIGHT, 1.0));
    }

    /**
     * A frame with every family on allocates nothing in steady state, and a frame with every family off nothing and
     * adds no command.
     */
    @Test
    void testDrawAllocatesNothing()
    {
        drawing.setFamilies(LevelMarkersDrawing.ALL);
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
