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
package com.b3dgs.lionengine.testsupport;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.RenderStage;
import com.b3dgs.lionengine.render.Viewport;

/**
 * Copy of one stage of a frame presented to the {@link RecordingBackend}: an effect run between the entries of two
 * layers (ADR-0209, REQ-FILTER-009).
 *
 * <p>
 * Immutable.
 * </p>
 *
 * @param layer The layer after which the stage runs.
 * @param filter The filter of the effect (never {@code null}).
 * @param viewport The viewport the stage writes into (never {@code null}).
 * @since 11.0.0
 */
public record RecordedStage(int layer, OutputFilter filter, Viewport viewport)
{
    /**
     * Copies the stage running at a rank of a buffer.
     *
     * @param commands The buffer.
     * @param rank The rank in running order.
     * @param holder The holder to read the stage into.
     * @return The copy.
     */
    static RecordedStage of(CommandBuffer commands, int rank, RenderStage holder)
    {
        commands.readStage(rank, holder);
        return new RecordedStage(holder.getLayer(),
                                 holder.getFilter(),
                                 new Viewport(holder.getViewportX(),
                                              holder.getViewportY(),
                                              holder.getViewportWidth(),
                                              holder.getViewportHeight()));
    }
}
