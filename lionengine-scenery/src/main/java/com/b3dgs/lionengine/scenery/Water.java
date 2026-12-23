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

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.graphics.LineProgram;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;

/**
 * A water over the bottom of a level, built from its definition file: a surface moved by a tide, bands of colors under
 * it written into the line program of the game, a translucent tint and a surface line drawn as render commands, and a
 * ripple that shifts the lines under the surface (REQ-RASTER-003, REQ-RASTER-004, REQ-EDIT-002, ADR-0301, ADR-0357).
 *
 * <p>
 * Each frame, on the runtime thread, the game:
 * </p>
 *
 * <ol>
 * <li>calls {@link #resolve(int, double)} with its camera line and the time of the water, before anything under the
 * surface is drawn: the surface is the rest line of the definition moved by the tide,
 * {@code line + round(tide.lines * sin(2 * pi * time / tide.seconds))}, a level line, and the wave is moved to
 * {@code floor(time * ripple.speed)} lines;</li>
 * <li>calls {@link #apply(LineProgram, int, int, int)} on each line program whose colors change under the surface,
 * after it wrote its own segments and set the camera line of the program to the one given to {@code resolve}: from the
 * surface down, the deepest row of the water, then the bands of {@code band} lines, one row each, over it; the program
 * then gives its rows to the line palettes of the game;</li>
 * <li>calls {@link #render(CommandBuffer, int)} after drawing the layers the water covers: the stage of the
 * ripple runs after the layer of the definition, a rectangle of the color of the tint covers the frame from the surface
 * down and a line of one pixel of the color of the surface marks it, both in that layer. Nothing is added when the
 * surface is under the frame.</li>
 * </ol>
 *
 * <p>
 * The rows of the bands, their colors and the palettes stay the game's: the water only places them. The time is the
 * game's, for example the time of its background, so the water may keep moving while the game is paused; nothing of
 * the rules of a game depends on the water. The sine of the tide is the one of {@link LineScroll}, which neither
 * depends on the platform nor allocates.
 * </p>
 *
 * <p>
 * <b>A new definition.</b> {@link #setDefinition(WaterDefinition)} replaces the definition: the next
 * {@link #resolve(int, double)} takes its rest line, its tide and the speed of its ripple, and the next
 * {@link #render(CommandBuffer, int)} its ripple, its colors, its opacities and its layer, the next
 * {@link #apply(LineProgram, int, int, int)} its bands. A {@code null} definition is refused and changes nothing.
 * </p>
 *
 * <p>
 * Lifecycle and threads: the water draws through the {@link Shapes} given at its creation, whose color, layer and blend
 * mode are left as it set them. The shapes stay owned by the caller, who closes them after the water: the water owns no
 * texture, and {@link #close()} only ends its use (ADR-0461). It may be built on any thread; it is resolved, applied,
 * rendered and given a new definition on the runtime thread, a new definition at the start of a turn, never during a
 * render. Every method but {@link #close()} and {@link #isClosed()} throws {@link IllegalStateException} once closed.
 * Resolving, applying and rendering allocate nothing once the command buffer fits the frame; a new definition allocates
 * nothing either.
 * </p>
 *
 * @since 11.0.0
 */
public final class Water implements AutoCloseable
{
    /** Error: a use after the close. */
    private static final String ERROR_CLOSED = "Water is closed";
    /** Degrees of a turn: one tide. */
    private static final double TURN = 360.0;
    /** Name of a definition, for an error. */
    private static final String NAME_DEFINITION = "Definition";

    /**
     * Checks the rows of the water in a line program.
     *
     * @param deepRow The deepest row.
     * @param firstRow The row of the first band.
     * @param count The number of bands.
     * @throws IllegalArgumentException If a row is negative, the count is not positive or the last row is above
     *             {@link Integer#MAX_VALUE}.
     */
    private static void checkRows(int deepRow, int firstRow, int count)
    {
        final boolean negative = deepRow < 0 || firstRow < 0;
        if (negative || count < 1 || (long) firstRow + count - 1 > Integer.MAX_VALUE)
        {
            throw new IllegalArgumentException("Rows of the water refused: deep "
                                               + deepRow
                                               + ", first "
                                               + firstRow
                                               + ", count "
                                               + count);
        }
    }

    /** Number of lines of the logical frame. */
    private final int lines;
    /** The shapes drawing the tint and the surface line, owned by the caller. */
    private final Shapes shapes;
    /** The tables of the ripple. */
    private final LineScroll scroll;
    /** The definition the water follows. */
    private WaterDefinition definition;
    /** Level line of the surface of the last resolve. */
    private int surface;
    /** Frame line of the surface of the last resolve, {@link #lines} when it is under the frame. */
    private int waterLine;
    /** Phase of the wave of the last resolve, in lines. */
    private double phase;
    /** Whether the water is closed. */
    private boolean closed;

    /**
     * Creates a water. Until the first {@link #resolve(int, double)}, its surface is the rest line of the definition
     * and it is under the frame: nothing is drawn.
     *
     * @param definition The definition (never {@code null}).
     * @param lines The number of lines of the logical frame: its height in pixels (positive).
     * @param shapes The shapes to draw with, such as those of the heads-up display of the game (never {@code null});
     *            they stay owned by the caller, who closes them once the water is no longer drawn.
     * @throws IllegalArgumentException If the definition or the shapes are {@code null}, or {@code lines} is not
     *             positive.
     */
    public Water(WaterDefinition definition, int lines, Shapes shapes)
    {
        Checks.notNull(definition, NAME_DEFINITION);
        Checks.positive(lines, "Lines");
        Checks.notNull(shapes, "Shapes");
        this.definition = definition;
        this.lines = lines;
        this.shapes = shapes;
        scroll = new LineScroll(lines);
        surface = definition.line;
        waterLine = lines;
    }

    /**
     * Places the water of a frame: computes the surface at a time, its line in the frame and the phase of the wave.
     * Call it once per frame, before {@link #apply(LineProgram, int, int, int)} and
     * {@link #render(CommandBuffer, int)}.
     *
     * @param cameraLine The level line shown by the top line of the frame, in pixels from the top of the level, Y
     *            down.
     * @param time The time of the water, in seconds, finite.
     * @throws IllegalArgumentException If the time is not finite, or so large that the tide or the wave of the
     *             definition is not; nothing is changed then.
     * @throws IllegalStateException If the water is closed.
     */
    public void resolve(int cameraLine, double time)
    {
        checkOpen();
        final double angle = TURN * time / definition.tideSeconds;
        final double nextPhase = Math.floor(time * definition.speed);
        if (!Double.isFinite(angle) || !Double.isFinite(nextPhase))
        {
            throw new IllegalArgumentException("Time not finite for the water: " + time);
        }
        final long tide = Math.round(definition.tideLines * Angles.sin(angle));
        surface = Math.clamp(definition.line + tide, Integer.MIN_VALUE, Integer.MAX_VALUE);
        waterLine = Math.clamp((long) surface - cameraLine, 0, lines);
        phase = nextPhase;
    }

    /**
     * Writes the water into a line program, after the segments of the game: from the surface of the last
     * {@link #resolve(int, double)} down, the deepest row of the water, then the bands of the definition over it, the
     * band {@code i} taking the row {@code firstRow + i}. The lines are level lines: set the camera line of the program
     * to the one given to {@code resolve} first ({@link LineProgram#setCameraY(int)}).
     *
     * @param program The line program of the frame (never {@code null}).
     * @param deepRow The row of the lines under the last band, the deepest water (zero or positive).
     * @param firstRow The row of the first band, at the surface (zero or positive).
     * @param count The number of bands (positive).
     * @throws IllegalArgumentException If the program is {@code null}, a row is negative, the count is not positive or
     *             the last row is above {@link Integer#MAX_VALUE}; nothing is written then.
     * @throws IllegalStateException If the water is closed.
     */
    public void apply(LineProgram program, int deepRow, int firstRow, int count)
    {
        checkOpen();
        Checks.notNull(program, "Program");
        checkRows(deepRow, firstRow, count);
        program.split(surface, deepRow);
        program.bands(surface, definition.band, firstRow, count);
    }

    /**
     * Draws the water of the last {@link #resolve(int, double)}: the stage of the ripple after the layer of the
     * definition, then the tint from the surface down and the surface line, both across the frame in that layer.
     * Nothing is added when the surface is under the frame; the shifts of the ripple
     * are then {@code 0}.
     *
     * @param commands The render commands of the frame (never {@code null}), of a logical frame no higher than the
     *            lines of the water.
     * @param width The width of the frame, in pixels (positive).
     * @throws IllegalArgumentException If the commands are {@code null}, the width is not positive, or the logical
     *             frame of the commands is higher than the lines of the water; nothing is added then.
     * @throws IllegalStateException If the water or its shapes are closed.
     */
    public void render(CommandBuffer commands, int width)
    {
        checkOpen();
        Checks.notNull(commands, "Commands");
        Checks.positive(width, "Width");
        scroll.clear();
        if (waterLine < lines)
        {
            scroll.wave(waterLine, lines, definition.amplitude, definition.length, phase, definition.strip);
            // The stage first: a frame higher than the water is refused before an entry is added.
            scroll.render(commands, definition.layer);
            shapes.layer(definition.layer).blend(BlendMode.NORMAL);
            addQuad(commands, width, lines - waterLine, definition.tintColor, definition.tintOpacity);
            addQuad(commands, width, 1, definition.surfaceColor, definition.surfaceOpacity);
        }
    }

    /**
     * Returns the surface of the last {@link #resolve(int, double)}.
     *
     * @return The level line of the surface, in pixels from the top of the level, Y down: the line the bands of a
     *         line program start from. The rest line before the first resolve.
     * @throws IllegalStateException If the water is closed.
     */
    public int getSurface()
    {
        checkOpen();
        return surface;
    }

    /**
     * Returns the frame line of the surface of the last {@link #resolve(int, double)}.
     *
     * @return The first line of the frame under the water, in {@code [0, lines]}: the number of lines of the frame
     *         when the surface is under it, and before the first resolve.
     * @throws IllegalStateException If the water is closed.
     */
    public int getWaterLine()
    {
        checkOpen();
        return waterLine;
    }

    /**
     * Returns the shift of a line of the frame by the ripple of the last {@link #render(CommandBuffer, int)}.
     *
     * @param line The frame line, in {@code [0, lines)}.
     * @return The shift in pixels, positive to the right, {@code 0} above the surface.
     * @throws IndexOutOfBoundsException If {@code line} is outside {@code [0, lines)}.
     * @throws IllegalStateException If the water is closed.
     */
    public int getShift(int line)
    {
        checkOpen();
        return scroll.getOffset(line);
    }

    /**
     * Gives the water a new definition: the next resolve, apply and render follow it.
     *
     * @param next The new definition (never {@code null}).
     * @throws IllegalArgumentException If the definition is {@code null}; nothing is changed then.
     * @throws IllegalStateException If the water is closed.
     */
    public void setDefinition(WaterDefinition next)
    {
        checkOpen();
        Checks.notNull(next, NAME_DEFINITION);
        definition = next;
    }

    /**
     * Returns the definition the water follows.
     *
     * @return The definition given at the creation or by the last {@link #setDefinition(WaterDefinition)}.
     * @throws IllegalStateException If the water is closed.
     */
    public WaterDefinition getDefinition()
    {
        checkOpen();
        return definition;
    }

    /**
     * Tells whether the water is closed.
     *
     * @return {@code true} once {@link #close()} was called.
     */
    public boolean isClosed()
    {
        return closed;
    }

    /**
     * Ends the use of the water. It owns nothing to release: the shapes given at its creation stay open, for their
     * owner to close. Idempotent.
     */
    @Override
    public void close()
    {
        closed = true;
    }

    /**
     * Adds a rectangle of the width of the frame from the surface down.
     *
     * @param commands The render commands of the frame.
     * @param width The width of the frame.
     * @param height The height of the rectangle, in lines, positive.
     * @param color The opaque color.
     * @param opacity The opacity.
     */
    private void addQuad(CommandBuffer commands, int width, int height, int color, float opacity)
    {
        shapes.color(color)
              .fillRectangle(commands, 0.0F, (float) waterLine, (float) width, (float) height)
              .alpha(opacity);
    }

    /**
     * Checks that the water is not closed.
     *
     * @throws IllegalStateException If it is closed.
     */
    private void checkOpen()
    {
        if (closed)
        {
            throw new IllegalStateException(ERROR_CLOSED);
        }
    }
}
