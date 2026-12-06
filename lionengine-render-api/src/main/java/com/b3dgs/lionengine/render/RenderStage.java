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

/**
 * One stage read from a {@link CommandBuffer}, for a render backend: a step run between the entries of two layers,
 * copied by {@link CommandBuffer#readStage(int, RenderStage)} (ADR-0209, REQ-FILTER-009).
 *
 * <p>
 * A backend keeps one instance and reads each stage of the frame into it, in the order the stages run: by ascending
 * layer, then in the order added. A stage runs after every entry of a layer up to its own and before every entry of a
 * higher layer. An effect stage runs its filter on the logical frame drawn so far, at the logical size, and its output
 * replaces the frame inside the viewport of the stage. The values are meaningless before the first read. Not
 * thread-safe: owned by the backend that reads the frame.
 * </p>
 *
 * @since 11.0.0
 */
public final class RenderStage
{
    /** The layer after which the stage runs. */
    int layer;
    /** The filter of an effect, {@code null} before the first read. */
    OutputFilter filter;
    /** The left edge of the viewport in logical-frame pixels, {@code 0} for the whole frame. */
    int viewportX;
    /** The top edge of the viewport in logical-frame pixels, {@code 0} for the whole frame. */
    int viewportY;
    /** The width of the viewport in pixels, the logical frame width for the whole frame. */
    int viewportWidth;
    /** The height of the viewport in pixels, the logical frame height for the whole frame. */
    int viewportHeight;

    /**
     * Creates a stage holder, to be filled by {@link CommandBuffer#readStage(int, RenderStage)}.
     */
    public RenderStage()
    {
        super();
    }

    /**
     * Returns the layer after which the stage runs.
     *
     * @return The layer.
     */
    public int getLayer()
    {
        return layer;
    }

    /**
     * Returns the filter of the effect: a custom post filter, run on the logical frame drawn so far.
     *
     * @return The filter.
     */
    public OutputFilter getFilter()
    {
        return filter;
    }

    /**
     * Returns the left edge of the viewport the stage writes into.
     *
     * @return The left edge in logical-frame pixels, {@code 0} for the whole frame.
     */
    public int getViewportX()
    {
        return viewportX;
    }

    /**
     * Returns the top edge of the viewport the stage writes into.
     *
     * @return The top edge in logical-frame pixels, {@code 0} for the whole frame.
     */
    public int getViewportY()
    {
        return viewportY;
    }

    /**
     * Returns the width of the viewport the stage writes into.
     *
     * @return The width in pixels, the logical frame width for the whole frame.
     */
    public int getViewportWidth()
    {
        return viewportWidth;
    }

    /**
     * Returns the height of the viewport the stage writes into.
     *
     * @return The height in pixels, the logical frame height for the whole frame.
     */
    public int getViewportHeight()
    {
        return viewportHeight;
    }
}
