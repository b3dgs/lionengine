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

import com.b3dgs.lionengine.render.Occluder;
import com.b3dgs.lionengine.render.RenderStage;

/**
 * Copy of one occluder of a lighting stage recorded by the {@link RecordingBackend} (ADR-0603, REQ-SPRITE-023).
 *
 * <p>
 * Immutable.
 * </p>
 *
 * @param x The horizontal position in logical-frame pixels, relative to the viewport of its stage.
 * @param y The vertical position in logical-frame pixels, relative to the viewport of its stage.
 * @param rotation The rotation in degrees, counter-clockwise.
 * @param edges The edges of the shape as they were at the present, four values each: the horizontal then the vertical
 *            place of the start, then those of the end (never {@code null}, unmodifiable).
 * @since 11.0.0
 */
public record RecordedOccluder(float x, float y, float rotation, List<Float> edges)
{
    /** Values of an edge. */
    private static final int EDGE_VALUES = 4;

    /**
     * Copies an occluder of a stage.
     *
     * @param stage The stage.
     * @param occluder The occluder.
     * @return The copy.
     */
    static RecordedOccluder of(RenderStage stage, int occluder)
    {
        final Occluder shape = stage.getOccluder(occluder);
        final List<Float> edges = new ArrayList<>(shape.getEdgeCount() * EDGE_VALUES);
        for (int edge = 0; edge < shape.getEdgeCount(); edge++)
        {
            edges.add(Float.valueOf(shape.getStartX(edge)));
            edges.add(Float.valueOf(shape.getStartY(edge)));
            edges.add(Float.valueOf(shape.getEndX(edge)));
            edges.add(Float.valueOf(shape.getEndY(edge)));
        }
        return new RecordedOccluder(stage.getOccluderX(occluder),
                                    stage.getOccluderY(occluder),
                                    stage.getOccluderRotation(occluder),
                                    Collections.unmodifiableList(edges));
    }
}
