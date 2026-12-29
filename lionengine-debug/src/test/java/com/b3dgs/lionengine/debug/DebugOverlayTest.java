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
package com.b3dgs.lionengine.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test of {@link DebugOverlay}.
 */
final class DebugOverlayTest
{
    /** Logical frame width. */
    private static final int WIDTH = 320;
    /** Logical frame height. */
    private static final int HEIGHT = 240;
    /** Tolerance of the positions, in pixels. */
    private static final float EPSILON = 1.0E-4F;
    /** Tolerance of the allocation measure, in bytes. */
    private static final long ALLOCATION_TOLERANCE = 64L;
    /** Frames of the allocation measure. */
    private static final int FRAMES = 100;
    /** Top of the graph with no console line: the margin, the padding, four lines of 8 pixels and the padding. */
    private static final int GRAPH_TOP = 38;
    /** Bottom of the graph. */
    private static final int GRAPH_BOTTOM = GRAPH_TOP + DebugOverlay.GRAPH_HEIGHT;

    /**
     * Returns a backend answering a number of draw calls, for the overlay that reads only them.
     *
     * @param calls The draw calls.
     * @return The backend.
     */
    private static RenderBackend counting(int calls)
    {
        return (RenderBackend) Proxy.newProxyInstance(DebugOverlayTest.class.getClassLoader(), new Class<?>[]
        {
            RenderBackend.class
        }, (proxy, method, arguments) -> Integer.valueOf(calls));
    }

    /**
     * Returns the entries of a tint.
     *
     * @param frame The recorded frame.
     * @param tint The tint.
     * @return The entries, in presentation order.
     */
    private static List<RecordedCommand> tinted(List<RecordedCommand> frame, int tint)
    {
        return frame.stream().filter(command -> command.getTint() == tint).toList();
    }

    /**
     * The lines of statistics tell the rates, the times, the entries, the draw calls, the heap and the allocation per
     * frame.
     */
    @Test
    void testStatLines()
    {
        try (DebugFixture fixture = new DebugFixture())
        {
            final FrameStats stats = new FrameStats();
            stats.frame(0.01);
            stats.step();
            stats.frame(0.05);
            final DebugOverlay overlay = new DebugOverlay(fixture.getFont(), fixture.getShapes(), stats, null);
            final long[] bytes =
            {
                1000L
            };
            final AllocationCounter counter = () -> bytes[0];
            overlay.setAllocationCounter(counter);
            final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
            commands.add(1, 0, 0, 1, 1);

            overlay.draw(commands, fixture.getBackend());

            assertSame(counter, overlay.getAllocationCounter());
            assertEquals("FPS 33.3  steps/s 16.7", overlay.getStatLine(0).toString());
            assertEquals("frame 30.0 ms  max 50.0 ms", overlay.getStatLine(1).toString());
            assertEquals("entries 1  draw calls -", overlay.getStatLine(2).toString());
            final String memory = overlay.getStatLine(3).toString();
            assertTrue(memory.matches("heap \\d+\\.\\d MiB  alloc -"), memory);

            bytes[0] = 1500L;
            commands.clear();
            overlay.draw(commands, counting(7));
            assertEquals("entries 0  draw calls 7", overlay.getStatLine(2).toString());
            assertTrue(overlay.getStatLine(3).toString().endsWith("alloc 500 B/frame"), overlay.getStatLine(3)::toString);

            overlay.setVisible(false);
            overlay.setVisible(true);
            overlay.draw(commands, counting(7));
            assertTrue(overlay.getStatLine(3).toString().endsWith("alloc -"), overlay.getStatLine(3)::toString);
            overlay.setAllocationCounter(null);
            assertNull(overlay.getAllocationCounter());
            overlay.draw(commands, counting(7));
            assertTrue(overlay.getStatLine(3).toString().endsWith("alloc -"), overlay.getStatLine(3)::toString);
        }
    }

    /**
     * The panel is drawn first on the layer of the overlay, then the text on the same layer, the font keeping its own
     * layer, then the graph: a bar per frame, the newest on the right, red above the budget and cut at the height of
     * the graph, and the budget line at half its height.
     */
    @Test
    void testDraw()
    {
        try (DebugFixture fixture = new DebugFixture())
        {
            final FrameStats stats = new FrameStats();
            stats.frame(0.01);
            stats.frame(0.05);
            final DebugOverlay overlay = new DebugOverlay(fixture.getFont(), fixture.getShapes(), stats, null);
            final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
            final RecordingBackend backend = fixture.getBackend();

            overlay.draw(commands, backend);
            backend.present(commands);
            final List<RecordedCommand> frame = backend.getLastFrame();

            assertTrue(frame.stream().allMatch(command -> command.getLayer() == DebugOverlay.DEFAULT_LAYER));
            final RecordedCommand panel = frame.get(0);
            assertEquals(DebugOverlay.BACKGROUND, panel.getTint());
            assertEquals(DebugOverlay.DEFAULT_MARGIN, panel.getX(), EPSILON);
            assertEquals(DebugOverlay.DEFAULT_MARGIN, panel.getY(), EPSILON);
            assertEquals(GRAPH_BOTTOM + DebugOverlay.PADDING - DebugOverlay.DEFAULT_MARGIN,
                         panel.getScaleY(),
                         EPSILON);
            final int textWidth = fixture.getFont().getWidth(overlay.getStatLine(1), 1);
            assertEquals(textWidth + 2 * DebugOverlay.PADDING, panel.getScaleX(), EPSILON);
            assertEquals(CommandBuffer.NO_TINT, frame.get(1).getTint());

            final RecordedCommand over = tinted(frame, DebugOverlay.OVER_BUDGET).get(0);
            final int right = DebugOverlay.DEFAULT_MARGIN + DebugOverlay.PADDING + FrameStats.DEFAULT_FRAMES - 1;
            assertEquals((float) right, over.getX(), EPSILON);
            assertEquals(GRAPH_TOP, over.getY(), EPSILON);
            assertEquals(DebugOverlay.GRAPH_HEIGHT, over.getScaleY(), EPSILON);
            final RecordedCommand within = tinted(frame, DebugOverlay.WITHIN_BUDGET).get(0);
            assertEquals(right - 1, within.getX(), EPSILON);
            assertEquals(7.0F, within.getScaleY(), EPSILON);
            assertEquals(GRAPH_BOTTOM - 7, within.getY(), EPSILON);
            final RecordedCommand budget = tinted(frame, DebugOverlay.BUDGET_LINE).get(0);
            assertEquals(GRAPH_BOTTOM - DebugOverlay.GRAPH_HEIGHT / 2, budget.getY(), EPSILON);
            assertEquals(FrameStats.DEFAULT_FRAMES, budget.getScaleX(), EPSILON);
        }
    }

    /**
     * The lines of the game follow the statistics, in the order of their addition, read at each drawing; the panel and
     * the graph move down by their height (KIT-19, ADR-0467).
     */
    @Test
    void testGameLines()
    {
        try (DebugFixture fixture = new DebugFixture())
        {
            final DebugOverlay overlay = new DebugOverlay(fixture.getFont(),
                                                          fixture.getShapes(),
                                                          new FrameStats(),
                                                          null);
            final int[] state = new int[1];
            overlay.addLine(target -> target.append("state ").append(state[0]));
            overlay.addLine(target -> target.append("A LINE WIDER THAN THE GRAPH AND THAN EVERY STATISTICS"));
            assertThrows(IllegalArgumentException.class, () -> overlay.addLine(null));
            final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
            final RecordingBackend backend = fixture.getBackend();

            overlay.draw(commands, backend);
            assertEquals("state 0", overlay.getStatLine(4).toString());
            state[0] = 7;
            commands.clear();
            overlay.draw(commands, backend);
            backend.present(commands);

            assertEquals("state 7", overlay.getStatLine(4).toString());
            final List<RecordedCommand> frame = backend.getLastFrame();
            final RecordedCommand panel = frame.get(0);
            final int lines = 2 * DebugFixture.GLYPH;
            assertEquals(GRAPH_BOTTOM + DebugOverlay.PADDING - DebugOverlay.DEFAULT_MARGIN + lines,
                         panel.getScaleY(),
                         EPSILON);
            final int textWidth = fixture.getFont().getWidth(overlay.getStatLine(5), 1);
            assertEquals(textWidth + 2 * DebugOverlay.PADDING, panel.getScaleX(), EPSILON);
            final RecordedCommand budget = tinted(frame, DebugOverlay.BUDGET_LINE).get(0);
            assertEquals(GRAPH_BOTTOM - DebugOverlay.GRAPH_HEIGHT / 2 + lines, budget.getY(), EPSILON);
        }
    }

    /**
     * The sections of the profiler follow the lines of the game, in the order of their tree, and move the graph down;
     * the longest ones only when there are too many; none once the profiler is removed (REQ-DEBUG-006, ADR-0587).
     */
    @Test
    void testProfiler()
    {
        try (DebugFixture fixture = new DebugFixture())
        {
            final long[] now = new long[1];
            final Profiler profiler = new Profiler(() -> now[0], 1);
            final DebugOverlay overlay = new DebugOverlay(fixture.getFont(),
                                                          fixture.getShapes(),
                                                          new FrameStats(),
                                                          null);
            overlay.addLine(target -> target.append("GAME"));
            overlay.setProfiler(profiler);
            assertSame(profiler, overlay.getProfiler());
            for (int i = 0; i <= DebugOverlay.MAX_SECTIONS; i++)
            {
                profiler.begin("S" + i);
                now[0] += i == 1 ? 1L : 2_000_000L;
                profiler.end();
            }
            profiler.frame();
            final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
            final RecordingBackend backend = fixture.getBackend();

            overlay.draw(commands, backend);
            backend.present(commands);

            assertEquals("GAME", overlay.getStatLine(4).toString());
            assertEquals("S0  2.00 ms  max 2.00 ms  x1", overlay.getStatLine(5).toString());
            assertEquals("S2  2.00 ms  max 2.00 ms  x1", overlay.getStatLine(6).toString());
            final int lines = (1 + DebugOverlay.MAX_SECTIONS) * DebugFixture.GLYPH;
            RecordedCommand budget = tinted(backend.getLastFrame(), DebugOverlay.BUDGET_LINE).get(0);
            assertEquals(GRAPH_BOTTOM - DebugOverlay.GRAPH_HEIGHT / 2 + lines, budget.getY(), EPSILON);

            overlay.setProfiler(null);
            assertNull(overlay.getProfiler());
            commands.clear();
            overlay.draw(commands, backend);
            backend.present(commands);
            budget = tinted(backend.getLastFrame(), DebugOverlay.BUDGET_LINE).get(0);
            assertEquals(GRAPH_BOTTOM - DebugOverlay.GRAPH_HEIGHT / 2 + DebugFixture.GLYPH, budget.getY(), EPSILON);
        }
    }

    /**
     * The lines of the console follow the graph, an error in red, a warning in yellow, the others in the color of the
     * text; the panel grows with them.
     */
    @Test
    void testConsole()
    {
        try (DebugFixture fixture = new DebugFixture())
        {
            final LogConsole console = new LogConsole(null);
            console.write(LogLevel.ERROR, "E", null);
            console.write(LogLevel.WARNING, "WW", null);
            console.write(LogLevel.INFO, "III", null);
            final DebugOverlay overlay = new DebugOverlay(fixture.getFont(),
                                                          fixture.getShapes(),
                                                          new FrameStats(),
                                                          console);
            overlay.setPosition(10, 20);
            overlay.setLayer(3);
            final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
            final RecordingBackend backend = fixture.getBackend();

            overlay.draw(commands, backend);
            backend.present(commands);
            final List<RecordedCommand> frame = backend.getLastFrame();

            assertEquals(10, overlay.getX());
            assertEquals(20, overlay.getY());
            assertEquals(3, overlay.getLayer());
            final RecordedCommand panel = frame.get(0);
            assertEquals(10.0F, panel.getX(), EPSILON);
            final int consoleTop = 20 + GRAPH_BOTTOM - DebugOverlay.DEFAULT_MARGIN + DebugOverlay.PADDING;
            final int panelHeight = consoleTop + 3 * DebugFixture.GLYPH - 20;
            assertEquals((float) panelHeight, panel.getScaleY(), EPSILON);
            final List<RecordedCommand> errors = tinted(frame, DebugOverlay.ERROR);
            assertEquals(1, errors.size());
            assertEquals((float) consoleTop, errors.get(0).getY(), EPSILON);
            assertEquals(2, tinted(frame, DebugOverlay.WARNING).size());
            assertTrue(frame.stream().allMatch(command -> command.getLayer() == 3));
        }
    }

    /**
     * A hidden overlay draws nothing; the budget is set by the game.
     */
    @Test
    void testHiddenAndBudget()
    {
        try (DebugFixture fixture = new DebugFixture())
        {
            final FrameStats stats = new FrameStats();
            stats.frame(0.02);
            final DebugOverlay overlay = new DebugOverlay(fixture.getFont(), fixture.getShapes(), stats, null);
            final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
            assertTrue(overlay.isVisible());
            assertEquals(DebugOverlay.DEFAULT_BUDGET_SECONDS, overlay.getBudget());

            overlay.setVisible(false);
            overlay.draw(commands, fixture.getBackend());
            assertFalse(overlay.isVisible());
            assertEquals(0, commands.size());

            overlay.setVisible(true);
            overlay.setBudget(0.04);
            overlay.draw(commands, fixture.getBackend());
            fixture.getBackend().present(commands);
            final List<RecordedCommand> frame = fixture.getBackend().getLastFrame();
            assertEquals(0.04, overlay.getBudget());
            assertEquals(6.0F, tinted(frame, DebugOverlay.WITHIN_BUDGET).get(0).getScaleY(), EPSILON);
        }
    }

    /**
     * Invalid arguments are refused.
     */
    @Test
    void testInvalid()
    {
        try (DebugFixture fixture = new DebugFixture())
        {
            final FrameStats stats = new FrameStats();
            final BitmapFont font = fixture.getFont();
            final Shapes shapes = fixture.getShapes();
            assertThrows(IllegalArgumentException.class, () -> new DebugOverlay(null, shapes, stats, null));
            assertThrows(IllegalArgumentException.class, () -> new DebugOverlay(font, null, stats, null));
            assertThrows(IllegalArgumentException.class, () -> new DebugOverlay(font, shapes, null, null));
            final DebugOverlay overlay = new DebugOverlay(fixture.getFont(), fixture.getShapes(), stats, null);
            final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
            final RecordingBackend backend = fixture.getBackend();
            assertThrows(IllegalArgumentException.class, () -> overlay.draw(null, backend));
            assertThrows(IllegalArgumentException.class, () -> overlay.draw(commands, null));
            assertThrows(IllegalArgumentException.class, () -> overlay.setBudget(0.0));
            assertThrows(IllegalArgumentException.class, () -> overlay.setBudget(Double.NaN));
            assertThrows(IllegalArgumentException.class, () -> overlay.setBudget(Double.POSITIVE_INFINITY));
            assertEquals(0, commands.size());
        }
    }

    /**
     * Drawing the overlay with a full window and a full console allocates nothing.
     */
    @Test
    void testDrawAllocatesNothing()
    {
        try (DebugFixture fixture = new DebugFixture())
        {
            final FrameStats stats = new FrameStats();
            final LogConsole console = new LogConsole(null);
            for (int i = 0; i < LogConsole.DEFAULT_LINES; i++)
            {
                console.write(LogLevel.WARNING, "LINE OF THE CONSOLE", null);
            }
            final DebugOverlay overlay = new DebugOverlay(fixture.getFont(), fixture.getShapes(), stats, console);
            final long[] bytes = new long[1];
            overlay.setAllocationCounter(() -> bytes[0]);
            overlay.addLine(target -> target.append("bytes ").append(bytes[0]));
            final Profiler profiler = new Profiler();
            for (int i = 0; i <= DebugOverlay.MAX_SECTIONS; i++)
            {
                profiler.begin("S" + i);
                profiler.end();
            }
            overlay.setProfiler(profiler);
            final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1024);
            final RenderBackend backend = fixture.getBackend();

            final long allocated = AllocationMeasure.steadyState(() ->
            {
                for (int i = 0; i < FRAMES; i++)
                {
                    stats.step();
                    stats.frame(0.016 + i * 0.0001);
                    bytes[0] += i;
                    commands.clear();
                    profiler.begin("S0");
                    overlay.draw(commands, backend);
                    profiler.end();
                    profiler.frame();
                }
            }, ALLOCATION_TOLERANCE);

            assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        }
    }
}
