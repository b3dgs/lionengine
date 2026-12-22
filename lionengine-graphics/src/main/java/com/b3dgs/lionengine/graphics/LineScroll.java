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

import java.util.Arrays;

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.LineTable;

/**
 * Tables of a line scroll: for each line of the logical frame, a horizontal offset in whole pixels and the line it
 * shows (ADR-0245, REQ-RASTER-003).
 *
 * <p>
 * A line scroll shifts the lines of the frame drawn so far, each by its offset, positive to the right, and may make a
 * line show another line of the frame instead of itself, for a mirror reflection or a vertical squash. Line {@code 0}
 * is the top line of the logical frame. After {@link #clear()}, no line is shifted and each line shows itself. The
 * tables are filled by ranges of lines, each call overriding on its lines what the calls before it wrote; a range may
 * start or end outside the frame, only its lines inside it being written:
 * </p>
 *
 * <ul>
 * <li>offsets: {@link #wave(int, int, double, double, double, int)} for a sine wave,
 * {@link #steps(int, int, int, int, int, int)} for shifts of one pixel travelling from strip to strip,
 * {@link #fill(int, int, int)} and {@link #set(int, int)} for raw values;</li>
 * <li>source rows: {@link #mirror(int, int, int)} for a reflection, {@link #rows(int, int, int, int)} for lines read
 * with a step (a squash, a repeated line), {@link #setRow(int, int)} for raw values.</li>
 * </ul>
 *
 * <p>
 * Lines are frame lines by default. After {@link #setCameraY(int)}, the lines given, source lines included, are world
 * lines, in pixels, Y down: each is placed at its line minus the camera line, the world line shown by line {@code 0}
 * of the frame. {@link #clear()} sets the camera line back to {@code 0}.
 * </p>
 *
 * <p>
 * {@link #render(CommandBuffer, int)} adds the line scroll of the tables to the commands of a frame.
 * </p>
 *
 * <p>
 * Nothing is allocated after the creation, and the same calls give the same tables on every platform (the sine of a
 * wave is the one of {@link com.b3dgs.lionengine.EighthTurn} on an angle reduced to an eighth of a turn, which
 * neither depends on the platform nor allocates). Not thread-safe: owned by the code that writes it, on the runtime
 * thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class LineScroll
{
    /** Separator of the values of a message. */
    private static final String SEPARATOR = ", ";
    /** Degrees of a turn: one wavelength of a wave. */
    private static final double TURN = 360.0;
    /** Smallest source row kept: a row computed below it is this one. */
    private static final double MIN_ROW = Integer.MIN_VALUE;
    /** Largest source row kept: a row computed above it is this one. */
    private static final double MAX_ROW = Integer.MAX_VALUE;

    /**
     * Returns a value as an {@code int}, the ends of its range for a value outside it.
     *
     * @param value The value.
     * @return The value, in the range of an {@code int}.
     */
    private static int toInt(long value)
    {
        return Math.clamp(value, Integer.MIN_VALUE, Integer.MAX_VALUE);
    }

    /** Offset of each line, in pixels, positive to the right. */
    private final int[] offsets;
    /** Line shown by each line. */
    private final int[] rows;
    /** Line table of the stage, written by {@link #render(CommandBuffer, int)}. */
    private final LineTable table;
    /** World line shown by line {@code 0} of the frame. */
    private int cameraY;
    /** Whether a source row was written since the last clear. */
    private boolean mapped;

    /**
     * Creates the tables of a line scroll, no line shifted and each line showing itself.
     *
     * @param lines The number of lines of the logical frame: its height in pixels (positive).
     * @throws IllegalArgumentException If {@code lines} is not positive.
     */
    public LineScroll(int lines)
    {
        super();

        LineProgram.checkPositive(lines, "Lines");
        offsets = new int[lines];
        rows = new int[lines];
        table = new LineTable(lines);
        clear();
    }

    /**
     * Returns the number of lines.
     *
     * @return The number of lines of the logical frame the tables were created for.
     */
    public int getLineCount()
    {
        return offsets.length;
    }

    /**
     * Removes every offset, makes each line show itself and sets the camera line back to {@code 0}. Call it before
     * writing the tables of a frame.
     */
    public void clear()
    {
        Arrays.fill(offsets, 0);
        for (int line = 0; line < rows.length; line++)
        {
            rows[line] = line;
        }
        cameraY = 0;
        mapped = false;
    }

    /**
     * Sets the camera line: the lines given from now on are world lines, each placed at its line minus the camera
     * line. With {@code 0}, the default, they are frame lines.
     *
     * @param cameraY The world line shown by line {@code 0} of the frame, in pixels, Y down.
     */
    public void setCameraY(int cameraY)
    {
        this.cameraY = cameraY;
    }

    /**
     * Returns the camera line.
     *
     * @return The world line shown by line {@code 0} of the frame, {@code 0} unless set since the last clear.
     */
    public int getCameraY()
    {
        return cameraY;
    }

    /**
     * Writes the offset of one line.
     *
     * @param line The line; nothing is written when it is outside the frame.
     * @param offset The offset in pixels, positive to the right, {@code 0} for none.
     */
    public void set(int line, int offset)
    {
        final long placed = (long) line - cameraY;
        if (placed >= 0 && placed < offsets.length)
        {
            offsets[(int) placed] = offset;
        }
    }

    /**
     * Writes one offset on a range of lines.
     *
     * @param fromLine The first line (included); may be outside the frame.
     * @param toLine The last line (excluded); may be outside the frame. Nothing is written when it is not after
     *            {@code fromLine}.
     * @param offset The offset in pixels, positive to the right, {@code 0} for none.
     */
    public void fill(int fromLine, int toLine, int offset)
    {
        final int from = clip(fromLine);
        final int to = clip(toLine);
        if (from < to)
        {
            Arrays.fill(offsets, from, to, offset);
        }
    }

    /**
     * Writes a sine wave on a range of lines: the line {@code fromLine + i} takes the offset
     * {@code round(amplitude * sin(2 * pi * (l + phase) / wavelength))}, with {@code l} the largest multiple of
     * {@code linesPerStep} at most {@code i}, so that {@code linesPerStep} lines in a row share an offset; the result
     * is rounded to the nearest pixel, a half up. A game moves the wave by changing the phase. A line whose position
     * over the wavelength is too large to be a finite number of turns takes no offset.
     *
     * @param fromLine The first line (included), where the wave starts; may be outside the frame.
     * @param toLine The last line (excluded); may be outside the frame.
     * @param amplitude The largest offset in pixels (finite).
     * @param wavelength The number of lines of one period of the wave (finite and positive).
     * @param phase The shift of the wave in lines (finite): a whole wavelength changes nothing.
     * @param linesPerStep The number of lines sharing each offset (positive; {@code 1} for a smooth wave).
     * @throws IllegalArgumentException If {@code amplitude} or {@code phase} is not finite, {@code wavelength} is not
     *             finite and positive, or {@code linesPerStep} is not positive; nothing is written then.
     */
    public void wave(int fromLine, int toLine, double amplitude, double wavelength, double phase, int linesPerStep)
    {
        final boolean finite = Double.isFinite(amplitude) && Double.isFinite(phase) && Double.isFinite(wavelength);
        if (!finite || wavelength <= 0.0)
        {
            throw new IllegalArgumentException("Wave not finite or wavelength not positive: "
                                               + amplitude
                                               + SEPARATOR
                                               + wavelength
                                               + SEPARATOR
                                               + phase);
        }
        LineProgram.checkPositive(linesPerStep, "Lines per step");
        final long start = (long) fromLine - cameraY;
        final int to = clip(toLine);
        for (int line = clip(fromLine); line < to; line++)
        {
            final long index = line - start;
            final double angle = TURN * (index - index % linesPerStep + phase) / wavelength;
            offsets[line] = Double.isFinite(angle) ? toInt(Math.round(amplitude * Angles.sin(angle))) : 0;
        }
    }

    /**
     * Writes shifts of one pixel travelling from strip to strip on a range of lines, as the surface of the water of
     * the games of the Amiga. The range is cut in strips of {@code stripHeight} lines from {@code fromLine}, and the
     * offsets repeat every {@code strips} strips. At each step one strip of each group of {@code strips} moves by one
     * pixel, the strip {@code c} of the group at the steps {@code c}, {@code c + strips}, {@code c + 2 * strips} and so
     * on: its offset is {@code q} when {@code q} is at most {@code amplitude} and {@code 2 * amplitude - q} beyond,
     * with {@code p = floor((step - c) / strips)} and {@code q = p} modulo {@code 2 * amplitude}. Every offset so
     * climbs from {@code 0} to {@code amplitude} and comes back, each strip one step after the one above it. A game
     * adds one to the step at its own pace, for example every 50 ms.
     *
     * @param fromLine The first line (included), where the first strip starts; may be outside the frame.
     * @param toLine The last line (excluded); may be outside the frame.
     * @param stripHeight The number of lines of a strip (positive).
     * @param strips The number of strips after which the offsets repeat (positive).
     * @param amplitude The largest offset in pixels (zero or positive).
     * @param step The step of the animation, any value.
     * @throws IllegalArgumentException If {@code stripHeight} or {@code strips} is not positive or {@code amplitude}
     *             is negative; nothing is written then.
     */
    public void steps(int fromLine, int toLine, int stripHeight, int strips, int amplitude, int step)
    {
        LineProgram.checkPositive(stripHeight, "Strip height");
        LineProgram.checkPositive(strips, "Strips");
        if (amplitude < 0)
        {
            throw new IllegalArgumentException("Amplitude negative: " + amplitude);
        }
        final long start = (long) fromLine - cameraY;
        final long period = 2L * amplitude;
        final int to = clip(toLine);
        for (int line = clip(fromLine); line < to; line++)
        {
            final long strip = (line - start) / stripHeight % strips;
            final long pass = Math.floorDiv(step - strip, (long) strips);
            final long climbed = period == 0L ? 0L : Math.floorMod(pass, period);
            offsets[line] = (int) (climbed <= amplitude ? climbed : period - climbed);
        }
    }

    /**
     * Makes one line show another line.
     *
     * @param line The line; nothing is written when it is outside the frame.
     * @param row The line it shows; a line-scroll stage reads the nearest line of its viewport when it is outside it.
     */
    public void setRow(int line, int row)
    {
        final long placed = (long) line - cameraY;
        if (placed >= 0 && placed < rows.length)
        {
            write((int) placed, (long) row - cameraY);
        }
    }

    /**
     * Makes a range of lines show lines read with a step: the line {@code fromLine + i} shows the line
     * {@code sourceLine + i * step}. A step of {@code 1} shows a part of the frame at another height, {@code 2}
     * squashes it by half, {@code 0} repeats one line, {@code -1} shows it upside down. A line computed beyond the
     * range of an {@code int} is kept at the end of that range.
     *
     * @param fromLine The first line (included); may be outside the frame.
     * @param toLine The last line (excluded); may be outside the frame.
     * @param sourceLine The line shown by {@code fromLine}.
     * @param step The lines between the lines shown by two successive lines, any value.
     */
    public void rows(int fromLine, int toLine, int sourceLine, int step)
    {
        final long start = (long) fromLine - cameraY;
        final double source = (double) sourceLine - cameraY;
        final int to = clip(toLine);
        for (int line = clip(fromLine); line < to; line++)
        {
            write(line, (long) Math.clamp(source + (double) (line - start) * step, MIN_ROW, MAX_ROW));
        }
    }

    /**
     * Makes a range of lines show the frame mirrored about the top edge of a line, as a reflection on a water surface:
     * the line {@code axisLine + d} shows the line {@code axisLine - 1 - d}, so the line {@code axisLine} shows the
     * line just above it.
     *
     * @param fromLine The first line (included); may be outside the frame.
     * @param toLine The last line (excluded); may be outside the frame.
     * @param axisLine The line whose top edge is the mirror.
     */
    public void mirror(int fromLine, int toLine, int axisLine)
    {
        final long axis = (long) axisLine - cameraY;
        final int to = clip(toLine);
        for (int line = clip(fromLine); line < to; line++)
        {
            write(line, 2L * axis - 1L - line);
        }
    }

    /**
     * Adds the line scroll of the tables to the commands of a frame, run after the entries of a layer, inside the
     * viewport of the next entries (ADR-0256, REQ-RASTER-002): writes the line table of the stage, each line showing
     * its source row shifted by its offset in whole pixels, and gives it to
     * {@link CommandBuffer#lineScroll(int, LineTable)}. The table belongs to this object and is written again by the
     * next call: write the tables and render them once per frame.
     *
     * @param commands The render commands of the frame (never {@code null}), of a logical frame no higher than the
     *            lines of these tables.
     * @param layer The layer after which the line scroll runs.
     * @throws IllegalArgumentException If the commands are {@code null}, or their logical frame has more lines than
     *             these tables.
     */
    public void render(CommandBuffer commands, int layer)
    {
        ImageCache.checkNotNull(commands, "Commands");
        for (int line = 0; line < offsets.length; line++)
        {
            final long start = -(long) offsets[line] * LineTable.ONE;
            table.set(line, rows[line], Math.clamp(start, Integer.MIN_VALUE, Integer.MAX_VALUE), LineTable.ONE);
        }
        commands.lineScroll(layer, table);
    }

    /**
     * Returns the offset of a line of the frame.
     *
     * @param line The frame line, in {@code [0, getLineCount())}, whatever the camera line.
     * @return The offset in pixels, positive to the right.
     * @throws IndexOutOfBoundsException If {@code line} is outside {@code [0, getLineCount())}.
     */
    public int getOffset(int line)
    {
        checkLine(line);
        return offsets[line];
    }

    /**
     * Returns the line shown by a line of the frame.
     *
     * @param line The frame line, in {@code [0, getLineCount())}, whatever the camera line.
     * @return The frame line it shows, itself unless written; maybe outside the frame.
     * @throws IndexOutOfBoundsException If {@code line} is outside {@code [0, getLineCount())}.
     */
    public int getRow(int line)
    {
        checkLine(line);
        return rows[line];
    }

    /**
     * Tells whether a line may show another line than itself.
     *
     * @return {@code true} if a source row other than its own line was written since the last clear: a line-scroll
     *         stage then needs the rows; {@code false} while every line shows itself.
     */
    public boolean isMapped()
    {
        return mapped;
    }

    /**
     * Writes the line shown by a frame line.
     *
     * @param line The frame line, inside the frame.
     * @param row The frame line it shows.
     */
    private void write(int line, long row)
    {
        rows[line] = toInt(row);
        mapped = mapped || rows[line] != line;
    }

    /**
     * Returns the frame line of an end of a range, clipped to the frame.
     *
     * @param line The first line of the range or the line after its last one, as given.
     * @return The frame line, in {@code [0, getLineCount()]}.
     */
    private int clip(int line)
    {
        return LineProgram.clip((long) line - cameraY, offsets.length);
    }

    /**
     * Checks a line.
     *
     * @param line The line.
     * @throws IndexOutOfBoundsException If the line is outside the tables.
     */
    private void checkLine(int line)
    {
        if (line < 0 || line >= offsets.length)
        {
            throw new IndexOutOfBoundsException("Line " + line + " outside [0, " + offsets.length + ')');
        }
    }
}
