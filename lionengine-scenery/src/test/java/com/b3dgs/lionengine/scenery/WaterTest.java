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
package com.b3dgs.lionengine.scenery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.graphics.LineProgram;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.RenderStage;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.StageKind;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link Water}: a water built from the values of Fox Hop, with its layer or without, writes into a line
 * program the rows, into its line scroll the shifts and into the commands the tint, the surface line and the stage
 * that the water of Fox Hop draws with its constants ({@link WaterReference}), at every camera and time tried; a new
 * definition changes the next resolve and render, a refused one changes nothing; the surface under the frame draws
 * nothing; the arguments, the close and no allocation per frame (REQ-RASTER-003, REQ-RASTER-004, REQ-EDIT-002,
 * ADR-0301, ADR-0357).
 */
final class WaterTest
{
    /** Key of the files. */
    private static final ResourceKey KEY = new ResourceKey("water/river.json");
    /** Width of the frame. */
    private static final int WIDTH = WaterReference.WIDTH;
    /** Height of the frame. */
    private static final int HEIGHT = WaterReference.HEIGHT;
    /** Camera line of the frame at the bottom of the level of Fox Hop, 480 lines high. */
    private static final int BOTTOM = 120;
    /** Layer of the effects of Fox Hop. */
    private static final int EFFECT_LAYER = 9;
    /** Capacity of the commands. */
    private static final int CAPACITY = 16;
    /** Allocation tolerated by the measure, in bytes. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Rounds of the allocation measure. */
    private static final int ITERATIONS = 200;
    /** Cameras tried: above the level, the surface under the frame, crossing its bottom, at the bottom, under it. */
    private static final int[] CAMERAS =
    {
        -40, 0, 78, 80, 82, 100, BOTTOM, 437, 500
    };
    /** The water of Fox Hop as a file without its layer, which is then the default one. */
    private static final String UNLAYERED = """
                                            {"format": "lionengine.water", "version": 1, "line": 440, "band": 7,
                                             "tide": {"lines": 2, "seconds": 6},
                                             "ripple": {"amplitude": 2, "length": 14, "speed": 20, "strip": 2},
                                             "tint": {"color": "#3896E6", "opacity": 0.15},
                                             "surface": {"color": "#ECFAFF", "opacity": 0.75}}""";
    /** A file of a rest line alone: every other default. */
    private static final String RESTING = "{\"format\": \"lionengine.water\", \"version\": 1, \"line\": 440}";
    /** The water of Fox Hop as a file, every value written, in the layer of its effects. */
    private static final String FOX_HOP = """
                                          {"format": "lionengine.water", "version": 1, "line": 440, "band": 7,
                                           "tide": {"lines": 2, "seconds": 6},
                                           "ripple": {"amplitude": 2, "length": 14, "speed": 20, "strip": 2},
                                           "tint": {"color": "#3896E6", "opacity": 0.15},
                                           "surface": {"color": "#ECFAFF", "opacity": 0.75}, "layer": 9}""";
    /** Another water: higher, without tide, other bands, ripple, colors and layer. */
    private static final String TUNED = """
                                        {"format": "lionengine.water", "version": 1, "line": 400, "band": 5,
                                         "tide": {"lines": 0, "seconds": 3},
                                         "ripple": {"amplitude": 3, "length": 10, "speed": -10, "strip": 1},
                                         "tint": {"color": "#102030", "opacity": 0.5},
                                         "surface": {"color": "#FFFFFF", "opacity": 1}, "layer": 3}""";

    /**
     * Returns the entries and the stages of the commands as values: for each entry its texture, source, position,
     * scale, tint, opacity and layer; for each stage its kind, its layer and its line table.
     *
     * @param commands The commands.
     * @return The values.
     */
    private static List<Integer> describe(CommandBuffer commands)
    {
        final List<Integer> values = new ArrayList<>();
        values.add(Integer.valueOf(commands.size()));
        final RenderCommand command = new RenderCommand();
        for (int entry = 0; entry < commands.size(); entry++)
        {
            commands.readEntry(entry, command);
            values.addAll(List.of(Integer.valueOf(command.getTexture()),
                                  Integer.valueOf(command.getSourceX()),
                                  Integer.valueOf(command.getSourceY()),
                                  Integer.valueOf(command.getSourceWidth()),
                                  Integer.valueOf(command.getSourceHeight()),
                                  Integer.valueOf(Float.floatToIntBits(command.getX())),
                                  Integer.valueOf(Float.floatToIntBits(command.getY())),
                                  Integer.valueOf(Float.floatToIntBits(command.getScaleX())),
                                  Integer.valueOf(Float.floatToIntBits(command.getScaleY())),
                                  Integer.valueOf(command.getTint()),
                                  Integer.valueOf(Float.floatToIntBits(command.getAlpha())),
                                  Integer.valueOf(command.getLayer())));
        }
        final RenderStage stage = new RenderStage();
        values.add(Integer.valueOf(commands.getStageCount()));
        for (int rank = 0; rank < commands.getStageCount(); rank++)
        {
            commands.readStage(rank, stage);
            values.add(Integer.valueOf(stage.getKind().ordinal()));
            values.add(Integer.valueOf(stage.getLayer()));
            final LineTable table = stage.getLineTable();
            for (int line = 0; line < table.getLineCount(); line++)
            {
                values.add(Integer.valueOf(table.getSourceRow(line)));
                values.add(Integer.valueOf(table.getStart(line)));
                values.add(Integer.valueOf(table.getStep(line)));
            }
        }
        return values;
    }

    /**
     * Returns the rows of a line program.
     *
     * @param program The program.
     * @return The row of each frame line.
     */
    private static int[] rows(LineProgram program)
    {
        final int[] rows = new int[program.getLineCount()];
        for (int line = 0; line < rows.length; line++)
        {
            rows[line] = program.getRow(line);
        }
        return rows;
    }

    /** Provider of the files and the images. */
    private FakeResourceProvider provider;
    /** Resources. */
    private Resources resources;
    /** The shapes the water draws with. */
    private Shapes shapes;
    /** Commands of the water. */
    private CommandBuffer commands;
    /** Commands of the reference. */
    private CommandBuffer expected;
    /** Line program of the tiles of the water. */
    private LineProgram program;
    /** Line program of a sheet of actors of the water. */
    private LineProgram sheet;
    /** The water of the test, closed after it. */
    private Water water;

    /**
     * Creates the test.
     */
    WaterTest()
    {
        super();
    }

    /**
     * Creates the provider, the shapes, the commands and the line programs.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        resources = new Resources(provider);
        shapes = new Shapes(new RecordingBackend());
        commands = new CommandBuffer(WIDTH, HEIGHT, CAPACITY);
        expected = new CommandBuffer(WIDTH, HEIGHT, CAPACITY);
        program = new LineProgram(HEIGHT);
        sheet = new LineProgram(HEIGHT);
    }

    /**
     * Closes the water, then the shapes.
     */
    @AfterEach
    void release()
    {
        if (water != null)
        {
            water.close();
        }
        shapes.close();
    }

    /**
     * Loads a definition from its text.
     *
     * @param text The file text.
     * @return The definition.
     */
    private WaterDefinition define(String text)
    {
        provider.put(KEY, text.getBytes(StandardCharsets.UTF_8));
        return new WaterLoader(resources).load(KEY);
    }

    /**
     * Resolves the water of a frame as a game does: its line programs written, the air and the earth by the game, the
     * water over them; then draws it.
     *
     * @param cameraLine The world line shown by the top line of the frame.
     * @param time The time, in seconds.
     */
    private void frame(int cameraLine, double time)
    {
        water.resolve(cameraLine, time);
        program.clear();
        WaterReference.writeLand(program, cameraLine);
        water.apply(program, WaterReference.WATER_ROW + WaterReference.WATER_BANDS - 1,
                    WaterReference.WATER_ROW,
                    WaterReference.WATER_BANDS);
        sheet.clear();
        sheet.setCameraY(cameraLine);
        water.apply(sheet, WaterReference.WATER_BANDS, 1, WaterReference.WATER_BANDS);
        commands.clear();
        water.render(commands, WIDTH);
    }

    /**
     * Checks that the water draws what the reference draws, at a camera and a time.
     *
     * @param reference The reference.
     * @param cameraLine The world line shown by the top line of the frame.
     * @param time The time, in seconds.
     */
    private void checkSame(WaterReference reference, int cameraLine, double time)
    {
        reference.resolve(cameraLine, time);
        expected.clear();
        reference.renderWater(expected, shapes.getTexture());
        frame(cameraLine, time);

        final String where = "Camera " + cameraLine + " at " + time;
        assertEquals(reference.getWaterLine(), water.getWaterLine(), where);
        assertEquals(Arrays.toString(rows(reference.getProgram())), Arrays.toString(rows(program)), where);
        assertEquals(Arrays.toString(rows(reference.getSheet())), Arrays.toString(rows(sheet)), where);
        for (int line = 0; line < HEIGHT; line++)
        {
            assertEquals(reference.getShift(line), water.getShift(line), where);
        }
        assertEquals(describe(expected), describe(commands), where);
    }

    /**
     * A water built from the values of Fox Hop, in the default layer or in the one of its effects, writes the rows, the
     * shifts and the commands of the water of Fox Hop, at every camera tried and over two tides and later times:
     * the tide, the bands of the tiles and of a sheet, the tint, the surface line and the wave.
     *
     * @param foxHop {@code true} for the file of Fox Hop, {@code false} for the same without its layer.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "false", "true"
    })
    void testSameAsFoxHop(boolean foxHop)
    {
        final int layer = foxHop ? EFFECT_LAYER : 0;
        water = new Water(define(foxHop ? FOX_HOP : UNLAYERED), HEIGHT, shapes);
        final WaterReference reference = new WaterReference(layer);
        int drawn = 0;
        for (final int camera : CAMERAS)
        {
            for (int i = 0; i <= 240; i++)
            {
                checkSame(reference, camera, i * 0.05);
                drawn += commands.size() > 0 ? 1 : 0;
            }
            checkSame(reference, camera, 7.3);
            checkSame(reference, camera, 123.456);
        }
        assertTrue(drawn > 1000, "Frames with water: " + drawn);
    }

    /**
     * A water of a rest line alone stays on it at any time, shifts no line and shows neither a tint nor a surface line;
     * its bands are of one line (ADR-0483).
     */
    @Test
    void testNeutral()
    {
        water = new Water(define(RESTING), HEIGHT, shapes);

        final RenderCommand command = new RenderCommand();
        for (int i = 0; i < 40; i++)
        {
            frame(BOTTOM, i * 0.35);
            assertEquals(440, water.getSurface());
            for (int line = 0; line < HEIGHT; line++)
            {
                assertEquals(0, water.getShift(line));
            }
            commands.readEntry(0, command);
            assertEquals(0.0F, command.getAlpha());
            commands.readEntry(1, command);
            assertEquals(0.0F, command.getAlpha());
        }
        assertEquals(WaterReference.WATER_ROW, program.getRow(440 - BOTTOM));
        assertEquals(WaterReference.WATER_ROW + 1, program.getRow(441 - BOTTOM));
    }

    /**
     * The surface moves by the tide: at rest at the start and at half the tide, lowest on screen after a quarter of
     * it, highest after three quarters; and the water covers the frame from it, the tint and the surface line in the
     * layer of the file, then the stage of the ripple.
     */
    @Test
    void testTideAndCommands()
    {
        water = new Water(define(FOX_HOP), HEIGHT, shapes);

        frame(BOTTOM, 0.0);
        assertEquals(440, water.getSurface());
        frame(BOTTOM, 3.0);
        assertEquals(440, water.getSurface());
        frame(BOTTOM, 4.5);
        assertEquals(438, water.getSurface());
        frame(BOTTOM, 1.5);

        assertEquals(442, water.getSurface());
        assertEquals(442 - BOTTOM, water.getWaterLine());
        assertEquals(2, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(shapes.getTexture(), command.getTexture());
        assertEquals((float) (442 - BOTTOM), command.getY());
        assertEquals((float) WIDTH, command.getScaleX() * command.getSourceWidth());
        assertEquals((float) (HEIGHT - 442 + BOTTOM), command.getScaleY() * command.getSourceHeight());
        assertEquals(0xFF3896E6, command.getTint());
        assertEquals(0.15F, command.getAlpha());
        commands.readEntry(1, command);
        assertEquals(1.0F, command.getScaleY() * command.getSourceHeight());
        assertEquals(0xFFECFAFF, command.getTint());
        assertEquals(0.75F, command.getAlpha());
        assertEquals(EFFECT_LAYER, command.getLayer());
        final RenderStage stage = new RenderStage();
        commands.readStage(0, stage);
        assertEquals(StageKind.LINE_SCROLL, stage.getKind());
        assertEquals(EFFECT_LAYER, stage.getLayer());
        assertEquals(0, water.getShift(442 - BOTTOM - 1));
        assertEquals(WaterReference.WATER_ROW, program.getRow(442 - BOTTOM));
        assertEquals(WaterReference.WATER_ROW + 5, program.getRow(HEIGHT - 1));
        assertEquals(1, sheet.getRow(442 - BOTTOM));
    }

    /**
     * A new definition changes the next resolve, apply and render and nothing before: the surface of the last resolve
     * is kept until the next one, which takes the new rest line without tide; the bands, the ripple, the colors, the
     * opacities and the layer are the new ones.
     */
    @Test
    void testNewDefinition()
    {
        water = new Water(define(UNLAYERED), HEIGHT, shapes);
        frame(BOTTOM, 1.5);
        final WaterDefinition tuned = define(TUNED);

        water.setDefinition(tuned);

        assertSame(tuned, water.getDefinition());
        assertEquals(442, water.getSurface());
        frame(BOTTOM, 1.5);
        assertEquals(400, water.getSurface());
        assertEquals(400 - BOTTOM, water.getWaterLine());
        assertEquals(WaterReference.WATER_ROW, program.getRow(280));
        assertEquals(WaterReference.WATER_ROW, program.getRow(284));
        assertEquals(WaterReference.WATER_ROW + 1, program.getRow(285));
        assertEquals(WaterReference.WATER_ROW + 5, program.getRow(309));
        assertEquals(WaterReference.WATER_ROW + 5, program.getRow(HEIGHT - 1));
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(0xFF102030, command.getTint());
        assertEquals(0.5F, command.getAlpha());
        commands.readEntry(1, command);
        assertEquals(0xFFFFFFFF, command.getTint());
        assertEquals(1.0F, command.getAlpha());
        commands.readEntry(0, command);
        assertEquals(3, command.getLayer());
        final RenderStage stage = new RenderStage();
        commands.readStage(0, stage);
        assertEquals(3, stage.getLayer());
        final LineScroll wave = new LineScroll(HEIGHT);
        wave.wave(280, HEIGHT, 3.0, 10.0, -15.0, 1);
        for (int line = 0; line < HEIGHT; line++)
        {
            assertEquals(wave.getOffset(line), water.getShift(line), "Line " + line);
        }
    }

    /**
     * A {@code null} definition is refused and changes nothing: the definition, the next resolve and render.
     */
    @Test
    void testRefused()
    {
        final WaterDefinition first = define(FOX_HOP);
        water = new Water(first, HEIGHT, shapes);
        frame(BOTTOM, 2.0);
        final List<Integer> before = describe(commands);
        final int[] rowsBefore = rows(program);

        assertThrows(IllegalArgumentException.class, () -> water.setDefinition(null));

        assertSame(first, water.getDefinition());
        frame(BOTTOM, 2.0);
        assertEquals(before, describe(commands));
        assertEquals(Arrays.toString(rowsBefore), Arrays.toString(rows(program)));
    }

    /**
     * Before the first resolve the surface is the rest line and the water is under the frame; a surface under the
     * frame draws nothing, shifts no line and leaves the frame lines of a program as they are; a surface above it
     * covers the whole frame.
     */
    @Test
    void testUnderAndOverFrame()
    {
        water = new Water(define(UNLAYERED), HEIGHT, shapes);
        assertEquals(440, water.getSurface());
        assertEquals(HEIGHT, water.getWaterLine());
        water.render(commands, WIDTH);
        assertEquals(0, commands.size());

        frame(0, 0.0);

        assertEquals(HEIGHT, water.getWaterLine());
        assertEquals(0, commands.size());
        assertEquals(0, commands.getStageCount());
        for (int line = 0; line < HEIGHT; line++)
        {
            assertEquals(0, water.getShift(line), "Line " + line);
            assertEquals(LineProgram.NO_ROW, sheet.getRow(line), "Line " + line);
        }
        frame(500, 0.0);
        assertEquals(0, water.getWaterLine());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(0.0F, command.getY());
        assertEquals((float) HEIGHT, command.getScaleY() * command.getSourceHeight());
        assertEquals(WaterReference.WATER_BANDS, sheet.getRow(0));
    }

    /**
     * The water shares the shapes of the game: it draws its own color, layer and blend mode whatever the game set.
     */
    @Test
    void testSharedShapes()
    {
        water = new Water(define(FOX_HOP), HEIGHT, shapes);
        shapes.color(0x80123456).layer(77).blend(BlendMode.ADDITIVE);

        frame(BOTTOM, 1.5);

        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(0xFF3896E6, command.getTint());
        assertEquals(EFFECT_LAYER, command.getLayer());
        assertSame(BlendMode.NORMAL, command.getBlend());
        commands.readEntry(1, command);
        assertSame(BlendMode.NORMAL, command.getBlend());
    }

    /**
     * The arguments are checked; a refused call changes nothing and adds nothing.
     */
    @Test
    void testArguments()
    {
        final WaterDefinition definition = define(UNLAYERED);
        assertThrows(IllegalArgumentException.class, () -> new Water(null, HEIGHT, shapes));
        assertThrows(IllegalArgumentException.class, () -> new Water(definition, 0, shapes));
        assertThrows(IllegalArgumentException.class, () -> new Water(definition, HEIGHT, null));
        water = new Water(definition, HEIGHT, shapes);
        frame(BOTTOM, 1.5);
        final int[] before = rows(program);
        commands.clear();

        assertThrows(IllegalArgumentException.class, () -> water.resolve(0, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> water.resolve(0, Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> water.resolve(0, Double.MAX_VALUE));
        assertEquals(442, water.getSurface());
        assertEquals(442 - BOTTOM, water.getWaterLine());
        assertThrows(IllegalArgumentException.class, () -> water.apply(null, 1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> water.apply(program, -1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> water.apply(program, 1, -1, 1));
        assertThrows(IllegalArgumentException.class, () -> water.apply(program, 1, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> water.apply(program, 1, Integer.MAX_VALUE, 2));
        assertEquals(Arrays.toString(before), Arrays.toString(rows(program)));
        assertThrows(IllegalArgumentException.class, () -> water.render(null, WIDTH));
        assertThrows(IllegalArgumentException.class, () -> water.render(commands, 0));
        final CommandBuffer higher = new CommandBuffer(WIDTH, HEIGHT + 1, CAPACITY);
        assertThrows(IllegalArgumentException.class, () -> water.render(higher, WIDTH));
        assertEquals(0, higher.size());
        assertEquals(0, commands.size());
        assertThrows(IndexOutOfBoundsException.class, () -> water.getShift(HEIGHT));
    }

    /**
     * The shapes belong to their owner: closing the water leaves them open, and a water whose shapes are closed adds no
     * entry.
     */
    @Test
    void testShapesOwned()
    {
        water = new Water(define(UNLAYERED), HEIGHT, shapes);
        new Water(water.getDefinition(), HEIGHT, shapes).close();
        water.resolve(BOTTOM, 0.0);
        water.render(commands, WIDTH);
        assertEquals(2, commands.size());

        commands.clear();
        shapes.close();

        assertThrows(IllegalStateException.class, () -> water.render(commands, WIDTH));
        assertEquals(0, commands.size());
    }

    /**
     * Once closed, every method but the close and its query throws; the close is idempotent.
     */
    @Test
    void testClose()
    {
        water = new Water(define(UNLAYERED), HEIGHT, shapes);
        final WaterDefinition definition = water.getDefinition();
        assertFalse(water.isClosed());

        water.close();
        water.close();

        assertTrue(water.isClosed());
        assertThrows(IllegalStateException.class, () -> water.resolve(0, 0.0));
        assertThrows(IllegalStateException.class, () -> water.apply(program, 1, 1, 1));
        assertThrows(IllegalStateException.class, () -> water.render(commands, WIDTH));
        assertThrows(IllegalStateException.class, () -> water.setDefinition(definition));
        assertThrows(IllegalStateException.class, water::getDefinition);
        assertThrows(IllegalStateException.class, water::getSurface);
        assertThrows(IllegalStateException.class, water::getWaterLine);
        assertThrows(IllegalStateException.class, () -> water.getShift(0));
        assertEquals(0, commands.size());
    }

    /**
     * Resolving, applying, rendering and giving a new definition allocate nothing once the commands fit the frame.
     */
    @Test
    void testNoAllocation()
    {
        final WaterDefinition first = define(FOX_HOP);
        final WaterDefinition second = define(TUNED);
        water = new Water(first, HEIGHT, shapes);
        frame(BOTTOM, 0.0);

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < ITERATIONS; i++)
            {
                water.setDefinition(i % 2 == 0 ? second : first);
                frame(BOTTOM - i % 30, i * 0.016);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, "Allocated " + allocated + " bytes");
        assertNotEquals(0, commands.size());
    }
}
