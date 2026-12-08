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
package com.b3dgs.lionengine.render;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * The rules of the entries drawn through a line table and of the line scroll, written as a plain loop over the pixels
 * of a frame, independently of the backends (ADR-0245, ADR-0256, REQ-FLOOR-002, REQ-RASTER-002): the frame a buffer
 * of commands gives, for the contract suite of the backends to compare with theirs.
 *
 * <p>
 * An entry given a line table covers its line width from the left edge of its position and one row of pixels per line
 * of its table from its top edge, both rounded down and counted from its viewport; the pixel {@code x} of the line
 * {@code r} shows the column {@code floor((start + x * step) / LineTable.ONE)} of the row of the source rectangle the
 * line names, taken modulo the width of the rectangle or kept between its ends. A line-scroll stage replaces each
 * pixel {@code (x, y)} of its viewport clipped to the frame by the pixel {@code (clamp(floor((start + x * step) /
 * LineTable.ONE), left, right - 1), clamp(row, top, bottom - 1))} of the frame before it. Every color is combined
 * with the frame by the formulas of ADR-0196, in {@code double}, rounded half up.
 * </p>
 *
 * <p>
 * The other entries are drawn only as far as the suite needs them under and over the lines: a rectangle of a texture
 * with a positive scale, not rotated, its pivot at its corner, each pixel whose center falls inside it showing the
 * texel under that center. Stages other than a line scroll are not drawn: the suite compares such frames between
 * two drawings of a backend instead.
 * </p>
 */
final class LineReference
{
    /** Color of a cleared frame: opaque black. */
    private static final int CLEAR = 0xFF000000;
    /** Mask of the color channels of a pixel. */
    private static final int RGB = 0xFFFFFF;
    /** Largest value of a channel. */
    private static final double MAX = 255.0;
    /** Half a unit: the center of a pixel, and the rounding of a channel. */
    private static final double HALF = 0.5;

    /** Frame width in pixels. */
    private final int width;
    /** Frame height in pixels. */
    private final int height;
    /** Pixels of each texture alive, by handle. */
    private final Map<Integer, int[]> pixels = new HashMap<>();
    /** Width of each texture alive, by handle. */
    private final Map<Integer, Integer> widths = new HashMap<>();
    /** Entry being drawn. */
    private final RenderCommand command = new RenderCommand();
    /** Stage being run. */
    private final RenderStage stage = new RenderStage();

    /**
     * Creates the reference of a logical frame.
     *
     * @param width The frame width in pixels.
     * @param height The frame height in pixels.
     */
    LineReference(int width, int height)
    {
        this.width = width;
        this.height = height;
    }

    /**
     * Declares a texture of the store of the backend.
     *
     * @param handle Its handle.
     * @param textureWidth Its width in texels.
     * @param argb Its pixels, {@code 0xAARRGGBB} straight alpha, row-major.
     */
    void texture(int handle, int textureWidth, int[] argb)
    {
        pixels.put(Integer.valueOf(handle), argb.clone());
        widths.put(Integer.valueOf(handle), Integer.valueOf(textureWidth));
    }

    /**
     * Forgets a texture released from the store of the backend: its entries draw nothing.
     *
     * @param handle Its handle.
     */
    void release(int handle)
    {
        pixels.remove(Integer.valueOf(handle));
        widths.remove(Integer.valueOf(handle));
    }

    /**
     * Draws the frame of a buffer of commands: its entries by ascending layer then in the order added, each
     * line-scroll stage after the entries of the layers up to its own.
     *
     * @param commands The commands.
     * @return The frame, {@code 0xFFRRGGBB}, row-major.
     * @throws IllegalArgumentException If the buffer holds a stage or an entry this reference does not draw.
     */
    int[] draw(CommandBuffer commands)
    {
        final int[] frame = new int[width * height];
        Arrays.fill(frame, CLEAR);
        int next = 0;
        for (int rank = 0; rank < commands.size(); rank++)
        {
            commands.read(rank, command);
            next = run(commands, frame, next, command.getLayer());
            entry(frame);
        }
        run(commands, frame, next, Long.MAX_VALUE);
        return frame;
    }

    /**
     * Runs the stages of the layers under a layer.
     *
     * @param commands The commands.
     * @param frame The frame.
     * @param from The rank of the first stage not run yet.
     * @param layer The layer.
     * @return The rank of the first stage not run yet.
     */
    private int run(CommandBuffer commands, int[] frame, int from, long layer)
    {
        int next = from;
        boolean under = true;
        while (under && next < commands.getStageCount())
        {
            commands.readStage(next, stage);
            under = stage.getLayer() < layer;
            if (under)
            {
                scroll(frame);
                next++;
            }
        }
        return next;
    }

    /**
     * Runs the line scroll of the stage read.
     *
     * @param frame The frame.
     */
    private void scroll(int[] frame)
    {
        if (stage.getKind() != StageKind.LINE_SCROLL)
        {
            throw new IllegalArgumentException("Stage not drawn by the reference: " + stage.getKind());
        }
        final int left = Math.max(stage.getViewportX(), 0);
        final int top = Math.max(stage.getViewportY(), 0);
        final int right = (int) Math.min((long) stage.getViewportX() + stage.getViewportWidth(), width);
        final LineTable table = stage.getLineTable();
        final long lines = Math.min(height, table.getLineCount());
        final int bottom = (int) Math.min((long) stage.getViewportY() + stage.getViewportHeight(), lines);
        final int[] before = frame.clone();
        for (int y = top; y < bottom; y++)
        {
            for (int x = left; x < right; x++)
            {
                final long position = table.getStart(y) + (long) x * table.getStep(y);
                final int column = Math.clamp(Math.floorDiv(position, (long) LineTable.ONE), left, right - 1);
                final int row = Math.clamp(table.getSourceRow(y), top, bottom - 1);
                frame[y * width + x] = before[row * width + column];
            }
        }
    }

    /**
     * Draws the entry read, inside its viewport clipped to the frame.
     *
     * @param frame The frame.
     */
    private void entry(int[] frame)
    {
        final int[] texture = pixels.get(Integer.valueOf(command.getTexture()));
        final int left = Math.max(command.getViewportX(), 0);
        final int top = Math.max(command.getViewportY(), 0);
        final long right = Math.min((long) command.getViewportX() + command.getViewportWidth(), width);
        final long bottom = Math.min((long) command.getViewportY() + command.getViewportHeight(), height);
        for (int j = top; texture != null && j < bottom; j++)
        {
            for (int i = left; i < right; i++)
            {
                final int texel = command.getLineTable() == null ? quad(texture, i, j) : line(texture, i, j);
                frame[j * width + i] = blend(frame[j * width + i], texel);
            }
        }
    }

    /**
     * Returns the texel a pixel shows of the entry read, given a line table.
     *
     * @param texture The pixels of its texture.
     * @param i The column of the pixel.
     * @param j The row of the pixel.
     * @return The texel, transparent where the entry draws nothing.
     */
    private int line(int[] texture, int i, int j)
    {
        final LineTable table = command.getLineTable();
        final long x = i - (command.getViewportX() + (long) Math.floor(command.getX()));
        final long y = j - (command.getViewportY() + (long) Math.floor(command.getY()));
        int texel = 0;
        if (x >= 0 && x < command.getLineWidth() && y >= 0 && y < table.getLineCount())
        {
            final int line = (int) y;
            final long position = Math.floorDiv(table.getStart(line) + x * table.getStep(line), (long) LineTable.ONE);
            final long sourceWidth = command.getSourceWidth();
            final long column = command.getLineWrap() == WrapMode.REPEAT ? Math.floorMod(position, sourceWidth)
                                                                         : Math.clamp(position, 0L, sourceWidth - 1L);
            final int row = table.getSourceRow(line);
            if (row >= 0 && row < command.getSourceHeight())
            {
                texel = read(texture, command.getSourceX() + column, (long) command.getSourceY() + row);
            }
        }
        return texel;
    }

    /**
     * Returns the texel a pixel shows of the entry read, drawn as a rectangle.
     *
     * @param texture The pixels of its texture.
     * @param i The column of the pixel.
     * @param j The row of the pixel.
     * @return The texel, transparent where the entry draws nothing.
     * @throws IllegalArgumentException If the entry is rotated, mirrored or has a pivot.
     */
    private int quad(int[] texture, int i, int j)
    {
        final boolean unpivoted = command.getPivotX() == 0.0F && command.getPivotY() == 0.0F;
        final boolean plain = unpivoted && command.getRotation() == 0.0F;
        if (!plain || command.getScaleX() <= 0.0F || command.getScaleY() <= 0.0F)
        {
            throw new IllegalArgumentException("Entry not drawn by the reference");
        }
        final double x = (i + HALF - command.getViewportX() - command.getX()) / command.getScaleX();
        final double y = (j + HALF - command.getViewportY() - command.getY()) / command.getScaleY();
        int texel = 0;
        if (x >= 0.0 && x < command.getSourceWidth() && y >= 0.0 && y < command.getSourceHeight())
        {
            texel = read(texture, command.getSourceX() + (long) x, command.getSourceY() + (long) y);
        }
        return texel;
    }

    /**
     * Reads a texel of the texture of the entry read.
     *
     * @param texture The pixels of the texture.
     * @param x The column of the texel.
     * @param y The row of the texel.
     * @return The texel, transparent outside the texture.
     */
    private int read(int[] texture, long x, long y)
    {
        final int textureWidth = widths.get(Integer.valueOf(command.getTexture())).intValue();
        final int textureHeight = texture.length / textureWidth;
        int texel = 0;
        if (x >= 0 && x < textureWidth && y >= 0 && y < textureHeight)
        {
            texel = texture[(int) y * textureWidth + (int) x];
        }
        return texel;
    }

    /**
     * Combines a texel of the entry read with a pixel of the frame by its tint, its alpha and its blend mode
     * (ADR-0196).
     *
     * @param pixel The pixel of the frame.
     * @param texel The texel.
     * @return The pixel of the frame.
     */
    private int blend(int pixel, int texel)
    {
        final int tint = command.getTint();
        final double opacity = (texel >>> 24) / MAX * ((tint >>> 24) / MAX) * command.getAlpha();
        int result = pixel;
        if (opacity > 0.0)
        {
            result = CLEAR;
            for (int shift = 0; shift <= 16; shift += 8)
            {
                final double target = pixel >> shift & 0xFF;
                final double source = (texel >> shift & 0xFF) * (tint >> shift & 0xFF) / MAX;
                final double value = switch (command.getBlend())
                {
                    case ADDITIVE -> Math.min(MAX, target + source * opacity);
                    case MULTIPLY -> target * (1.0 - opacity + opacity * source / MAX);
                    default -> source * opacity + target * (1.0 - opacity);
                };
                result |= (int) (value + HALF) << shift;
            }
        }
        return result & RGB | CLEAR;
    }
}
