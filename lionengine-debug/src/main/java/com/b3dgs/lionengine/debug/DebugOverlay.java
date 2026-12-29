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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.Shapes;

/**
 * Debug overlay: a panel drawn over the logical frame with the frame times, the draw calls, the memory and the last log
 * messages (ADR-0215, REQ-DEBUG-001 to REQ-DEBUG-003), and what takes the time of a frame (REQ-DEBUG-006, ADR-0587).
 *
 * <p>
 * In the render callback, after the game has written its frame and before {@code present}, the game calls
 * {@link #draw(CommandBuffer, RenderBackend)}. The panel, a translucent rectangle at {@link #getX()},
 * {@link #getY()} relative to the viewport of the buffer (reset it to place the panel on the whole frame), shows, in
 * English, with the game's font at scale {@code 1}:
 * </p>
 * <ol>
 * <li>{@code FPS 60.0  steps/s 60.0}: the frames and the simulation steps per second over the window of the
 * {@link FrameStats};</li>
 * <li>{@code frame 16.7 ms  max 18.0 ms}: the mean and the longest frame time of the window;</li>
 * <li>{@code entries 120  draw calls 3}: the entries of the buffer when the overlay is drawn, its own not counted, and
 * the draw calls of the last present ({@link RenderBackend#getDrawCalls()}, {@code -} when the backend does not count
 * them), so the previous frame's, the overlay's included;</li>
 * <li>{@code heap 12.3 MiB  alloc 0 B/frame}: the heap in use ({@link Runtime#totalMemory()} minus
 * {@link Runtime#freeMemory()}, in mebibytes), and the bytes the {@link AllocationCounter} counted since the previous
 * drawing, a whole loop iteration ({@code -} without counter or on the first drawing after it was set or shown);</li>
 * <li>the lines of the game, in the order of their addition ({@link #addLine(DebugLine)}, ADR-0467);</li>
 * <li>the sections of the {@link Profiler}, if any ({@link #setProfiler(Profiler)}), as
 * {@link Profiler#writeSection(StringBuilder, int)} writes them, in the order of their tree; the
 * {@value #MAX_SECTIONS} that take the most time when there are more;</li>
 * <li>a graph of the frame times of the window, the newest on the right, one bar of one pixel per frame (the last
 * {@value #MAX_BARS} at most), the frame budget at half its height, a bar within the budget in green and above it in
 * red;</li>
 * <li>the lines of the {@link LogConsole}, if any, the oldest first, an error in red and a warning in yellow.</li>
 * </ol>
 *
 * <p>
 * Everything is drawn on {@link #getLayer()} ({@link #DEFAULT_LAYER}, above the game), the panel first: the style of
 * the shapes (color, line width, layer, blend mode) is left as the overlay set it. The logical frame is then scaled and
 * filtered with the rest of the frame. A hidden overlay draws nothing. The game chooses when to show it, for example
 * on a key of its development builds: the engine binds no key.
 * </p>
 *
 * <p>
 * Runtime thread only; drawing allocates nothing (the lines are written into builders made by the constructor, by
 * {@link #addLine(DebugLine)} and by {@link #setProfiler(Profiler)}).
 * </p>
 *
 * @since 11.0.0
 */
public final class DebugOverlay
{
    /** Default layer of the overlay: the highest, above everything the game draws. */
    public static final int DEFAULT_LAYER = Integer.MAX_VALUE;
    /** Default position of the panel from the top-left corner of the viewport, in pixels. */
    public static final int DEFAULT_MARGIN = 2;
    /** Default frame budget: one step at 60 updates per second, in seconds. */
    public static final double DEFAULT_BUDGET_SECONDS = 1.0 / 60.0;
    /** Color of the panel: translucent black. */
    public static final int BACKGROUND = 0xC0000000;
    /** Color of the text: the colors of the glyphs. */
    public static final int TEXT = CommandBuffer.NO_TINT;
    /** Color of a warning line: yellow. */
    public static final int WARNING = 0xFFFFD040;
    /** Color of an error line: red. */
    public static final int ERROR = 0xFFFF6060;
    /** Color of a frame within the budget: green. */
    public static final int WITHIN_BUDGET = 0xFF40C040;
    /** Color of a frame above the budget: red. */
    public static final int OVER_BUDGET = 0xFFFF4040;
    /** Color of the budget line: translucent white. */
    public static final int BUDGET_LINE = 0x80FFFFFF;
    /** Largest number of bars of the graph. */
    public static final int MAX_BARS = 120;
    /** Largest number of sections of the profiler drawn. */
    public static final int MAX_SECTIONS = 16;
    /** Height of the graph, in pixels. */
    public static final int GRAPH_HEIGHT = 24;
    /** Space between the edge of the panel and its content, and between the graph and the text, in pixels. */
    public static final int PADDING = 2;

    /** Number of lines of statistics, above the lines of the game. */
    private static final int STAT_LINES = 4;
    /** Characters of a line of statistics. */
    private static final int STAT_COLUMNS = 64;
    /** Tenths in a unit. */
    private static final long TENTHS = 10L;
    /** Tenths in a unit, to scale a real value. */
    private static final double TENTHS_FACTOR = 10.0;
    /** Milliseconds in a second. */
    private static final double MILLIS = 1000.0;
    /** Bytes in a mebibyte. */
    private static final double BYTES_PER_MIB = 1024.0 * 1024.0;
    /** Unit of a frame time. */
    private static final String MILLISECONDS = " ms";
    /** Text of a value not known. */
    private static final String UNKNOWN = "-";
    /** Space between two values of a line. */
    private static final String GAP = "  ";

    /**
     * Appends a positive value with one decimal.
     *
     * @param target The builder.
     * @param value The value, positive or zero.
     * @return The builder.
     */
    private static StringBuilder appendTenths(StringBuilder target, double value)
    {
        final long tenths = Math.round(value * TENTHS_FACTOR);
        return target.append(tenths / TENTHS).append('.').append(tenths % TENTHS);
    }

    /** Font of the text. */
    private final BitmapFont font;
    /** The style of the text. */
    private final TextStyle style = new TextStyle();
    /** Shapes of the panel and the graph. */
    private final Shapes shapes;
    /** Frame statistics shown. */
    private final FrameStats stats;
    /** Log console shown, {@code null} if none. */
    private final LogConsole console;
    /** Runtime, for the heap in use. */
    private final Runtime runtime = Runtime.getRuntime();
    /** Texts above the graph: the lines of statistics, then the lines of the game. */
    private final List<StringBuilder> statLines = new ArrayList<>();
    /** Lines of the game, in the order of their addition. */
    private final List<DebugLine> gameLines = new ArrayList<>();
    /** Texts of the sections of the profiler, under {@link #statLines}. */
    private final List<StringBuilder> sectionLines = new ArrayList<>();
    /** Profiler shown, {@code null} if none. */
    private Profiler profiler;
    /** Lines of the console, as many as it keeps. */
    private final StringBuilder[] consoleLines;
    /** Levels of the lines of the console. */
    private final LogLevel[] consoleLevels;
    /** Counter of the allocated bytes, {@code null} if none. */
    private AllocationCounter counter;
    /** Bytes counted at the previous drawing. */
    private long allocated;
    /** Whether {@link #allocated} was read at the previous drawing. */
    private boolean counted;
    /** Whether the overlay is drawn. */
    private boolean visible = true;
    /** Layer of the overlay. */
    private int layer = DEFAULT_LAYER;
    /** Left edge of the panel. */
    private int x = DEFAULT_MARGIN;
    /** Top edge of the panel. */
    private int y = DEFAULT_MARGIN;
    /** Frame budget, in seconds. */
    private double budget = DEFAULT_BUDGET_SECONDS;

    /**
     * Creates the overlay, shown.
     *
     * @param font The font of the text, at scale {@code 1} (never {@code null}); a character it lacks is drawn as its
     *            missing glyph.
     * @param shapes The shapes of the panel and the graph (never {@code null}); owned by the game.
     * @param stats The frame statistics, fed by the game (never {@code null}).
     * @param console The log console, installed by the game in its log, {@code null} to show no message.
     * @throws IllegalArgumentException If {@code font}, {@code shapes} or {@code stats} is {@code null}.
     */
    public DebugOverlay(BitmapFont font, Shapes shapes, FrameStats stats, LogConsole console)
    {
        Checks.notNull(font, "Font");
        Checks.notNull(shapes, "Shapes");
        Checks.notNull(stats, "Stats");
        this.font = font;
        this.shapes = shapes;
        this.stats = stats;
        this.console = console;
        for (int i = 0; i < STAT_LINES; i++)
        {
            statLines.add(new StringBuilder(STAT_COLUMNS));
        }
        final int lines = console == null ? 0 : console.getCapacity();
        consoleLines = new StringBuilder[lines];
        consoleLevels = new LogLevel[lines];
        for (int i = 0; i < lines; i++)
        {
            consoleLines[i] = new StringBuilder(console.getColumns());
        }
    }

    /**
     * Adds a line of the game, drawn under the statistics and the lines added before, above the graph: the state, the
     * position or the object count the developer wants to see. The panel grows with it.
     *
     * @param line The line, asked for its text at each drawing of a shown overlay (never {@code null}).
     * @throws IllegalArgumentException If the line is {@code null}.
     */
    public void addLine(DebugLine line)
    {
        Checks.notNull(line, "Line");
        gameLines.add(line);
        statLines.add(new StringBuilder(STAT_COLUMNS));
    }

    /**
     * Sets the profiler, whose sections are drawn under the lines of the game, above the graph. The panel grows with
     * them.
     *
     * @param value The profiler, whose frames the game ends, {@code null} to draw none.
     */
    public void setProfiler(Profiler value)
    {
        profiler = value;
        if (value != null)
        {
            while (sectionLines.size() < MAX_SECTIONS)
            {
                sectionLines.add(new StringBuilder(STAT_COLUMNS));
            }
        }
    }

    /**
     * Returns the profiler drawn.
     *
     * @return The profiler, {@code null} if none.
     */
    public Profiler getProfiler()
    {
        return profiler;
    }

    /**
     * Shows or hides the overlay.
     *
     * @param value {@code true} to draw it.
     */
    public void setVisible(boolean value)
    {
        visible = value;
        counted = false;
    }

    /**
     * Tells whether the overlay is drawn.
     *
     * @return {@code true} when shown, the default.
     */
    public boolean isVisible()
    {
        return visible;
    }

    /**
     * Sets the counter of the bytes allocated by the runtime thread.
     *
     * @param value The counter, {@code null} to show the heap in use only.
     */
    public void setAllocationCounter(AllocationCounter value)
    {
        counter = value;
        counted = false;
    }

    /**
     * Returns the counter of the bytes allocated by the runtime thread.
     *
     * @return The counter, {@code null} if none.
     */
    public AllocationCounter getAllocationCounter()
    {
        return counter;
    }

    /**
     * Sets the layer of the overlay.
     *
     * @param value The layer of every entry of the overlay.
     */
    public void setLayer(int value)
    {
        layer = value;
    }

    /**
     * Returns the layer of the overlay.
     *
     * @return The layer, {@link #DEFAULT_LAYER} by default.
     */
    public int getLayer()
    {
        return layer;
    }

    /**
     * Sets the position of the panel.
     *
     * @param left The left edge, in pixels of the logical frame relative to the viewport.
     * @param top The top edge, in pixels of the logical frame relative to the viewport, Y down.
     */
    public void setPosition(int left, int top)
    {
        x = left;
        y = top;
    }

    /**
     * Returns the left edge of the panel.
     *
     * @return The left edge, in pixels, {@link #DEFAULT_MARGIN} by default.
     */
    public int getX()
    {
        return x;
    }

    /**
     * Returns the top edge of the panel.
     *
     * @return The top edge, in pixels, {@link #DEFAULT_MARGIN} by default.
     */
    public int getY()
    {
        return y;
    }

    /**
     * Sets the frame budget of the graph: a frame time drawn at half the height of the graph, above which a bar is red.
     *
     * @param seconds The budget, in seconds, positive and finite.
     * @throws IllegalArgumentException If the budget is not positive and finite.
     */
    public void setBudget(double seconds)
    {
        Checks.positive(seconds, "Budget");
        budget = seconds;
    }

    /**
     * Returns the frame budget of the graph.
     *
     * @return The budget, in seconds, {@link #DEFAULT_BUDGET_SECONDS} by default.
     */
    public double getBudget()
    {
        return budget;
    }

    /**
     * Draws the overlay into the buffer of the frame, when shown.
     *
     * @param commands The command buffer of the frame, written by the game (never {@code null}).
     * @param backend The render backend that presented the previous frame, for its draw calls (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}; nothing is drawn then.
     * @throws IllegalStateException If the shapes are closed or the image of the font is released.
     */
    public void draw(CommandBuffer commands, RenderBackend backend)
    {
        Checks.notNull(commands, "Commands");
        Checks.notNull(backend, "Backend");
        if (visible)
        {
            writeStats(commands.size(), backend.getDrawCalls());
            writeGameLines();
            final int sections = writeSections();
            final int texts = statLines.size() + sections;
            final int lines = readConsole();
            final int lineHeight = font.getLineHeight();
            final int bars = Math.min(stats.getCapacity(), MAX_BARS);
            int width = bars;
            for (int i = 0; i < texts; i++)
            {
                width = Math.max(width, font.getWidth(getText(i), 1));
            }
            for (int i = 0; i < lines; i++)
            {
                width = Math.max(width, font.getWidth(consoleLines[i], 1));
            }
            final int statsHeight = PADDING + texts * lineHeight + PADDING;
            final int height = statsHeight + GRAPH_HEIGHT + PADDING + lines * lineHeight;
            final int panelWidth = width + PADDING + PADDING;
            shapes.layer(layer).blend(BlendMode.NORMAL).width(1.0F).color(BACKGROUND);
            shapes.fillRectangle(commands, (float) x, (float) y, (float) panelWidth, (float) height);
            drawText(commands, texts, lines, lineHeight);
            final int graphTop = y + statsHeight;
            drawGraph(commands, bars, graphTop);
        }
    }

    /**
     * Returns a line above the graph written by the last drawing: the statistics, the lines of the game, then the
     * sections of the profiler.
     *
     * @param index The index of the line, from {@code 0}.
     * @return The line, valid until the next drawing.
     */
    CharSequence getStatLine(int index)
    {
        return getText(index);
    }

    /**
     * Writes the lines of statistics.
     *
     * @param entries The entries of the buffer before the overlay.
     * @param drawCalls The draw calls of the last present, {@code -1} if not counted.
     */
    private void writeStats(int entries, int drawCalls)
    {
        final StringBuilder rates = statLines.get(0);
        rates.setLength(0);
        appendTenths(rates.append("FPS "), stats.getFramesPerSecond());
        appendTenths(rates.append(GAP).append("steps/s "), stats.getStepsPerSecond());

        final StringBuilder times = statLines.get(1);
        times.setLength(0);
        appendTenths(times.append("frame "), stats.getAverageSeconds() * MILLIS).append(MILLISECONDS);
        appendTenths(times.append(GAP).append("max "), stats.getMaxSeconds() * MILLIS).append(MILLISECONDS);

        final StringBuilder calls = statLines.get(2);
        calls.setLength(0);
        calls.append("entries ").append(entries).append(GAP).append("draw calls ");
        if (drawCalls < 0)
        {
            calls.append(UNKNOWN);
        }
        else
        {
            calls.append(drawCalls);
        }

        final StringBuilder memory = statLines.get(STAT_LINES - 1);
        memory.setLength(0);
        final long heap = runtime.totalMemory() - runtime.freeMemory();
        appendTenths(memory.append("heap "), (double) heap / BYTES_PER_MIB).append(" MiB").append(GAP).append("alloc ");
        writeAllocation(memory);
    }

    /**
     * Asks each line of the game for its text.
     */
    private void writeGameLines()
    {
        final int count = gameLines.size();
        for (int i = 0; i < count; i++)
        {
            final StringBuilder text = statLines.get(STAT_LINES + i);
            text.setLength(0);
            gameLines.get(i).write(text);
        }
    }

    /**
     * Writes the sections of the profiler, those that take the most time when there are more than the lines.
     *
     * @return The number of lines written.
     */
    private int writeSections()
    {
        int lines = 0;
        if (profiler != null)
        {
            final int count = profiler.getCount();
            for (int i = 0; i < count; i++)
            {
                if (count <= MAX_SECTIONS || profiler.isAmongLongest(i, MAX_SECTIONS))
                {
                    final StringBuilder text = sectionLines.get(lines);
                    text.setLength(0);
                    profiler.writeSection(text, i);
                    lines++;
                }
            }
        }
        return lines;
    }

    /**
     * Returns a line above the graph.
     *
     * @param index The index of the line, from the statistics to the profiler.
     * @return The line.
     */
    private StringBuilder getText(int index)
    {
        final int stat = statLines.size();
        return index < stat ? statLines.get(index) : sectionLines.get(index - stat);
    }

    /**
     * Writes the bytes allocated since the previous drawing, or {@code -} when not known, and keeps the count.
     *
     * @param memory The line of the memory.
     */
    private void writeAllocation(StringBuilder memory)
    {
        if (counter == null)
        {
            memory.append(UNKNOWN);
        }
        else
        {
            final long now = counter.getAllocatedBytes();
            if (counted)
            {
                memory.append(now - allocated).append(" B/frame");
            }
            else
            {
                memory.append(UNKNOWN);
            }
            allocated = now;
            counted = true;
        }
    }

    /**
     * Copies the lines of the console.
     *
     * @return The number of lines copied.
     */
    private int readConsole()
    {
        int lines = 0;
        if (console != null)
        {
            lines = console.copy(consoleLines, consoleLevels);
        }
        return lines;
    }

    /**
     * Draws the lines of statistics, of the game, of the profiler and of the console.
     *
     * @param commands The command buffer.
     * @param texts The lines above the graph.
     * @param lines The lines of the console.
     * @param lineHeight The height of a line.
     */
    private void drawText(CommandBuffer commands, int texts, int lines, int lineHeight)
    {
        final int left = x + PADDING;
        int top = y + PADDING;
        style.tint(TEXT).layer(layer);
        for (int i = 0; i < texts; i++)
        {
            font.draw(commands, getText(i), left, top, style);
            top += lineHeight;
        }
        top += PADDING + GRAPH_HEIGHT + PADDING;
        for (int i = 0; i < lines; i++)
        {
            font.draw(commands, consoleLines[i], left, top, style.tint(color(consoleLevels[i])));
            top += lineHeight;
        }
    }

    /**
     * Draws the graph of the frame times and the budget line.
     *
     * @param commands The command buffer.
     * @param bars The number of bars of the graph.
     * @param top The top edge of the graph.
     */
    private void drawGraph(CommandBuffer commands, int bars, int top)
    {
        final int left = x + PADDING;
        final int bottom = top + GRAPH_HEIGHT;
        final int shown = Math.min(bars, stats.getCount());
        final double pixelsPerSecond = GRAPH_HEIGHT / 2.0 / budget;
        for (int age = 0; age < shown; age++)
        {
            final double seconds = stats.getSeconds(age);
            final int height = (int) Math.min(GRAPH_HEIGHT, Math.round(seconds * pixelsPerSecond));
            final int bar = left + bars - 1 - age;
            final int barTop = bottom - height;
            shapes.color(seconds > budget ? OVER_BUDGET : WITHIN_BUDGET);
            shapes.fillRectangle(commands, (float) bar, (float) barTop, 1.0F, (float) height);
        }
        final int middle = bottom - GRAPH_HEIGHT / 2;
        shapes.color(BUDGET_LINE).fillRectangle(commands, (float) left, (float) middle, (float) bars, 1.0F);
    }

    /**
     * Returns the color of a line of the console.
     *
     * @param level The level of its message.
     * @return The color.
     */
    private static int color(LogLevel level)
    {
        return switch (level)
        {
            case ERROR -> DebugOverlay.ERROR;
            case WARNING -> DebugOverlay.WARNING;
            default -> TEXT;
        };
    }
}
