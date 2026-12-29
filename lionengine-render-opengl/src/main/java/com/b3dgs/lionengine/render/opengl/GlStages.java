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
package com.b3dgs.lionengine.render.opengl;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderStage;
import com.b3dgs.lionengine.render.StageKind;

/**
 * Effect, line-scroll and lighting stages of a frame of the OpenGL renderer, run between the entries of two layers
 * (ADR-0209, ADR-0245, REQ-FILTER-009, REQ-SPRITE-016, REQ-SPRITE-017, REQ-RASTER-002).
 *
 * <p>
 * At the start of a frame, {@link #begin(CommandBuffer, GlTextures, int)} reads the first stage of the buffer and
 * starts the normals ({@link GlNormals}); before an entry, the sprite pass asks {@link #isDue(int)} with its layer,
 * draws its batch, then {@link #run(Gl, CommandBuffer, GlTarget, int, int, GlScroller)} runs every stage of a lower
 * layer ({@link GlChain#effect(Gl, GlTarget, RenderStage)}, {@link GlChain#lighting(Gl, GlTarget, RenderStage, int)}
 * after the normals of the entries drawn before it, or a line scroll, whose lines the sprite pass draws from a copy
 * of the frame); after the last entry it runs the stages left. A frame allocates nothing. Thread: the thread of the
 * context.
 * </p>
 */
final class GlStages
{
    /** Layer given after the last entry, to run every stage left. */
    static final int LAST = Integer.MAX_VALUE;

    /** Chain running the effects and the lightings. */
    private final GlChain chain;
    /** Normals of the entries, for the lightings. */
    private final GlNormals normals;
    /** Next stage to run, read from the render commands. */
    private final RenderStage stage = new RenderStage();
    /** Textures of the frame. */
    private GlTextures textures;
    /** Generation of the current context. */
    private int current;
    /** Number of stages of the frame. */
    private int count;
    /** Rank of the next stage, read into {@link #stage} when below {@link #count}. */
    private int next;

    /**
     * Creates the stages.
     *
     * @param chain The chain running the effects.
     * @param programs The programs of the meshes.
     * @param width The logical frame width in pixels.
     * @param height The logical frame height in pixels.
     * @param version The shading language version of the contexts, {@value GlShaders#ES_100} or
     *            {@value GlShaders#DESKTOP_120}.
     */
    GlStages(GlChain chain, GlShapePrograms programs, int width, int height, int version)
    {
        this.chain = chain;
        normals = new GlNormals(programs, width, height, version);
    }

    /**
     * Follows a switch of the logical frame size (ADR-0451).
     *
     * @param width The logical frame width in pixels.
     * @param height The logical frame height in pixels.
     */
    void resize(int width, int height)
    {
        normals.resize(width, height);
    }

    /**
     * Starts the stages and the normals of a frame.
     *
     * @param commands The render commands of the frame.
     * @param frameTextures The textures.
     * @param generation The generation of the current context.
     */
    void begin(CommandBuffer commands, GlTextures frameTextures, int generation)
    {
        textures = frameTextures;
        current = generation;
        count = commands.getStageCount();
        next = 0;
        normals.begin(commands);
        if (count > 0)
        {
            commands.readStage(0, stage);
        }
    }

    /**
     * Tells whether a stage runs before an entry.
     *
     * @param layer The layer of the entry.
     * @return {@code true} if a stage left is of a lower layer.
     */
    boolean isDue(int layer)
    {
        return next < count && stage.getLayer() < layer;
    }

    /**
     * Runs the stages before an entry, those of a lower layer, or every stage left after the last entry.
     *
     * @param gl The binding.
     * @param commands The render commands of the frame.
     * @param frame The logical frame.
     * @param layer The layer of the entry, {@link #LAST} after the last entry.
     * @param rank The rank of the entry, the number of entries after the last one.
     * @param scroller The drawer of the lines of the line-scroll stages.
     * @return {@code true} if an effect, a line scroll, a lighting or the normals ran, the state of the sprite
     *         program then changed.
     */
    boolean run(Gl gl, CommandBuffer commands, GlTarget frame, int layer, int rank, GlScroller scroller)
    {
        boolean changed = false;
        while (next < count && (layer == LAST || stage.getLayer() < layer))
        {
            if (stage.getKind() == StageKind.LIGHTING)
            {
                final int image = normals.update(gl, commands, textures, rank, current);
                final boolean lit = chain.lighting(gl, frame, stage, image);
                changed |= lit || image != GlNormals.NONE;
            }
            else if (stage.getKind() == StageKind.LINE_SCROLL)
            {
                changed |= scroll(gl, frame, scroller);
            }
            else
            {
                changed |= chain.effect(gl, frame, stage);
            }
            next++;
            if (next < count)
            {
                commands.readStage(next, stage);
            }
        }
        return changed;
    }

    /**
     * Runs the line-scroll stage read, unless it changes no line of its viewport clipped to the frame: the frame
     * inside that viewport is copied, then the lines that change are drawn from the copy (ADR-0245, ADR-0256,
     * ADR-0260, REQ-RASTER-002).
     *
     * @param gl The binding.
     * @param frame The logical frame.
     * @param scroller The drawer of the lines.
     * @return {@code true} if the stage ran and changed the state of the binding.
     */
    private boolean scroll(Gl gl, GlTarget frame, GlScroller scroller)
    {
        final boolean changing = GlLines.isChanging(stage, frame.getWidth(), frame.getHeight());
        if (changing)
        {
            scroller.scroll(gl, stage, chain.copy(gl, frame, stage));
        }
        return changing;
    }
}
