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
 * Effect and lighting stages of a frame of the OpenGL renderer, run through the chain between the entries of two layers
 * (ADR-0209, REQ-FILTER-009, REQ-SPRITE-016).
 *
 * <p>
 * At the start of a frame, {@link #begin(CommandBuffer)} reads the first stage of the buffer; before an entry, the
 * sprite pass asks {@link #isDue(int)} with its layer, draws its batch, then {@link #run(Gl, CommandBuffer, GlTarget,
 * int)} runs every stage of a lower layer ({@link GlChain#effect(Gl, GlTarget, RenderStage)} or
 * {@link GlChain#lighting(Gl, GlTarget, RenderStage)}); after the last entry it runs the stages left. A frame
 * allocates nothing. Thread: the thread of the context.
 * </p>
 */
final class GlStages
{
    /** Layer given after the last entry, to run every stage left. */
    static final int LAST = Integer.MAX_VALUE;

    /** Chain running the effects and the lightings. */
    private final GlChain chain;
    /** Next stage to run, read from the render commands. */
    private final RenderStage stage = new RenderStage();
    /** Number of stages of the frame. */
    private int count;
    /** Rank of the next stage, read into {@link #stage} when below {@link #count}. */
    private int next;

    /**
     * Creates the stages.
     *
     * @param chain The chain running the effects.
     */
    GlStages(GlChain chain)
    {
        this.chain = chain;
    }

    /**
     * Starts the stages of a frame.
     *
     * @param commands The render commands of the frame.
     */
    void begin(CommandBuffer commands)
    {
        count = commands.getStageCount();
        next = 0;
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
     * @return {@code true} if an effect or a lighting ran, the state of the sprite program then changed.
     */
    boolean run(Gl gl, CommandBuffer commands, GlTarget frame, int layer)
    {
        boolean changed = false;
        while (next < count && (layer == LAST || stage.getLayer() < layer))
        {
            if (stage.getKind() == StageKind.LIGHTING)
            {
                changed |= chain.lighting(gl, frame, stage);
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
}
