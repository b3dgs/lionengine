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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.RenderStage;
import com.b3dgs.lionengine.render.StageKind;
import com.b3dgs.lionengine.render.Viewport;

/**
 * Copy of one stage of a frame presented to the {@link RecordingBackend}: an effect, a lighting or a line scroll run
 * between the entries of two layers (ADR-0209, ADR-0256, REQ-FILTER-009, REQ-SPRITE-016, REQ-RASTER-002).
 *
 * <p>
 * Immutable.
 * </p>
 *
 * @param layer The layer after which the stage runs.
 * @param kind The kind of the stage (never {@code null}).
 * @param filter The filter of an effect, {@code null} for another stage.
 * @param viewport The viewport the stage writes into, with its zoom (never {@code null}, ADR-0351), as set on the
 *            buffer: its guard band is not added.
 * @param ambient The ambient color of a lighting, {@code 0xRRGGBB}, {@code 0} for another stage.
 * @param lights The lights of a lighting in the order added, empty for another stage (never {@code null},
 *            unmodifiable).
 * @param lineTable The copy of the line table of a line scroll as it was at the present, {@code null} for another
 *            stage.
 * @param occluders The occluders of a lighting in the order added, empty for another stage (never {@code null},
 *            unmodifiable, REQ-SPRITE-023).
 * @since 11.0.0
 */
public record RecordedStage(int layer,
                            StageKind kind,
                            OutputFilter filter,
                            Viewport viewport,
                            int ambient,
                            List<RecordedLight> lights,
                            RecordedLineTable lineTable,
                            List<RecordedOccluder> occluders)
{
    /**
     * Creates the copy of an effect or of a lighting without occluder.
     *
     * @param layer The layer after which the stage runs.
     * @param kind The kind of the stage (never {@code null}).
     * @param filter The filter of an effect, {@code null} for a lighting.
     * @param viewport The viewport the stage writes into, with its zoom (never {@code null}, ADR-0351).
     * @param ambient The ambient color of a lighting, {@code 0xRRGGBB}, {@code 0} for an effect.
     * @param lights The lights of a lighting in the order added, empty for an effect (never {@code null}).
     */
    public RecordedStage(int layer,
                         StageKind kind,
                         OutputFilter filter,
                         Viewport viewport,
                         int ambient,
                         List<RecordedLight> lights)
    {
        this(layer, kind, filter, viewport, ambient, lights, null, List.of());
    }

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
        final List<RecordedLight> lights = new ArrayList<>(holder.getLightCount());
        for (int light = 0; light < holder.getLightCount(); light++)
        {
            lights.add(new RecordedLight(holder.getLightX(light),
                                         holder.getLightY(light),
                                         holder.getLightRadius(light),
                                         holder.getLightColor(light),
                                         holder.getLightIntensity(light),
                                         holder.getLightHeight(light),
                                         holder.getLightSize(light),
                                         holder.isLightShadowed(light)));
        }
        final List<RecordedOccluder> occluders = new ArrayList<>(holder.getOccluderCount());
        for (int occluder = 0; occluder < holder.getOccluderCount(); occluder++)
        {
            occluders.add(RecordedOccluder.of(holder, occluder));
        }
        return new RecordedStage(holder.getLayer(),
                                 holder.getKind(),
                                 holder.getFilter(),
                                 new Viewport(holder.getViewportX() - commands.getGuard(),
                                              holder.getViewportY(),
                                              holder.getViewportWidth(),
                                              holder.getViewportHeight(),
                                              holder.getViewportZoom()),
                                 holder.getAmbient(),
                                 Collections.unmodifiableList(lights),
                                 holder.getLineTable() == null ? null : RecordedLineTable.of(holder.getLineTable()),
                                 Collections.unmodifiableList(occluders));
    }
}
