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
package com.b3dgs.lionengine.render.awt;

import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.WritableRaster;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.CpuFilter;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.RenderStage;
import com.b3dgs.lionengine.render.StageKind;

/**
 * Stages of the AWT renderer: the effects, the lightings and the line scrolls run on the logical frame between the
 * entries of two layers (ADR-0209, ADR-0245, REQ-FILTER-009, REQ-SPRITE-016, REQ-SPRITE-017, REQ-RASTER-002).
 *
 * <p>
 * The frame calls {@link #begin(CommandBuffer)} at the start of a frame, {@link #runBefore(int, BufferedImage)} before
 * each entry with its layer, and {@link #runRest(BufferedImage)} after the last entry, so that each stage runs after
 * every entry of a layer up to its own and before every entry of a higher layer. An effect copies the frame into a
 * source array, opaque, runs the {@link CpuFilter} of its filter at the logical size into a target array, and copies
 * the target into the frame inside the viewport of the stage, clipped to the frame; an effect whose filter has no CPU
 * implementation registered on the backend, or whose viewport is outside the frame, changes nothing. A lighting
 * multiplies the frame inside its viewport by its light map ({@link AwtLighting}), each light by the normals the
 * entries drew before it ({@link AwtNormals}), drawn by the frame through {@link #drawNormals(RenderCommand,
 * AffineTransform, AwtTextures)} after each entry. A line scroll moves the lines of the frame inside its viewport
 * ({@link AwtLineScroll}), its copies going to the source array of the effects. An entry given a line table is drawn
 * through {@link #drawLines(RenderCommand, AwtTextures, BufferedImage)}, which knows the normals it covers
 * ({@link AwtLines}). The arrays are made at the first effect, line scroll, lighting or normal and kept, so a frame
 * allocates nothing afterwards. Runtime thread only.
 * </p>
 */
final class AwtEffects
{
    /** Opaque alpha of a pixel. */
    private static final int ALPHA = 0xFF000000;

    /** Filters of the backend. */
    private final AwtFilters filters;
    /** Lighting stages. */
    private final AwtLighting lighting;
    /** Normals of the entries, for the lighting stages. */
    private final AwtNormals normals;
    /** Line-scroll stages. */
    private final AwtLineScroll lineScroll;
    /** Drawing of the entries given a line table. */
    private final AwtLines lines;
    /** Stage being run, read once from the commands. */
    private final RenderStage stage = new RenderStage();
    /** Logical frame width in pixels. */
    private final int width;
    /** Logical frame height in pixels. */
    private final int height;
    /** Commands of the frame. */
    private CommandBuffer commands;
    /** Number of stages of the frame. */
    private int count;
    /** Rank of the next stage, read into {@link #stage} when below {@link #count}. */
    private int next;
    /** Frame read for the filters, and copy of the lines a line scroll reads; {@code null} until the first of them. */
    private int[] source;
    /** Output of the filters. */
    private int[] target;
    /** Part of the output inside the viewport of an effect. */
    private int[] region;

    /**
     * Creates the stages of a logical frame.
     *
     * @param filters The filters of the backend.
     * @param width The logical frame width in pixels.
     * @param height The logical frame height in pixels.
     */
    AwtEffects(AwtFilters filters, int width, int height)
    {
        this.filters = filters;
        lighting = new AwtLighting(width, height);
        normals = new AwtNormals(width, height);
        lineScroll = new AwtLineScroll(width, height);
        lines = new AwtLines(width, height);
        this.width = width;
        this.height = height;
    }

    /**
     * Starts the stages and the normals of a frame.
     *
     * @param frameCommands The commands of the frame.
     */
    void begin(CommandBuffer frameCommands)
    {
        commands = frameCommands;
        count = frameCommands.getStageCount();
        next = 0;
        normals.begin(frameCommands);
        lineScroll.setGuard(frameCommands.getGuard());
        if (count > 0)
        {
            frameCommands.readStage(0, stage);
        }
    }

    /**
     * Draws the normals of an entry drawn on the frame, for the lighting stages after it (ADR-0209, REQ-SPRITE-017).
     *
     * @param command The entry, its texture alive.
     * @param transform The transform of its colors, from its source rectangle to the frame.
     * @param textures The textures.
     */
    void drawNormals(RenderCommand command, AffineTransform transform, AwtTextures textures)
    {
        normals.draw(command, transform, textures);
    }

    /**
     * Returns the normals an entry changes.
     *
     * @param command The entry.
     * @return The normals of the frame, {@code null} when the entry writes none.
     */
    int[] getNormals(RenderCommand command)
    {
        return normals.getCovered(command);
    }

    /**
     * Draws an entry given a line table on the frame (ADR-0256, REQ-FLOOR-002), and covers the normals under it for
     * the lighting stages after it, as an entry without normal map (ADR-0209).
     *
     * @param command The entry.
     * @param textures The textures.
     * @param image The logical frame.
     * @return {@code true} if its texture is alive: the entry was drawn.
     */
    boolean drawLines(RenderCommand command, AwtTextures textures, BufferedImage image)
    {
        final boolean alive = textures.isAlive(command.getTexture());
        if (alive)
        {
            lines.draw(command, textures, image, normals.getCovered(command));
        }
        return alive;
    }

    /**
     * Runs the stages that come before an entry: those of a lower layer.
     *
     * @param layer The layer of the entry.
     * @param image The logical frame.
     */
    void runBefore(int layer, BufferedImage image)
    {
        while (next < count && stage.getLayer() < layer)
        {
            runNext(image);
        }
    }

    /**
     * Runs the stages left after the last entry.
     *
     * @param image The logical frame.
     */
    void runRest(BufferedImage image)
    {
        while (next < count)
        {
            runNext(image);
        }
        commands = null;
    }

    /**
     * Runs the stage read and reads the next one.
     *
     * @param image The logical frame.
     */
    private void runNext(BufferedImage image)
    {
        if (stage.getKind() == StageKind.LIGHTING)
        {
            lighting.run(stage, image.getRaster(), normals.getImage());
        }
        else if (stage.getKind() == StageKind.LINE_SCROLL)
        {
            lineScroll.run(stage, image, scratch());
        }
        else
        {
            final CpuFilter filter = filters.getEffect(stage.getFilter());
            if (filter != null)
            {
                run(filter, image.getRaster());
            }
        }
        next++;
        if (next < count)
        {
            commands.readStage(next, stage);
        }
    }

    /**
     * Returns the array the stages copy the frame into, made at the first stage that needs it.
     *
     * @return The array, of one value per pixel of the logical frame.
     */
    private int[] scratch()
    {
        if (source == null)
        {
            source = new int[width * height];
        }
        return source;
    }

    /**
     * Runs an effect on the frame, inside the viewport of the stage read.
     *
     * @param filter The CPU implementation of its filter.
     * @param raster The pixels of the logical frame.
     */
    private void run(CpuFilter filter, WritableRaster raster)
    {
        final int left = stage.getClipLeft(width);
        final int top = stage.getClipTop(height);
        final int right = stage.getClipRight(width);
        final int bottom = stage.getClipBottom(height);
        if (right > left && bottom > top)
        {
            final int[] opaque = scratch();
            if (target == null)
            {
                target = new int[width * height];
                region = new int[width * height];
            }
            raster.getDataElements(0, 0, width, height, opaque);
            for (int i = 0; i < opaque.length; i++)
            {
                opaque[i] |= ALPHA;
            }
            filter.apply(opaque, width, height, target, width, height);
            final int regionWidth = right - left;
            final int regionHeight = bottom - top;
            for (int row = 0; row < regionHeight; row++)
            {
                System.arraycopy(target, (top + row) * width + left, region, row * regionWidth, regionWidth);
            }
            raster.setDataElements(left, top, regionWidth, regionHeight, region);
        }
    }
}
