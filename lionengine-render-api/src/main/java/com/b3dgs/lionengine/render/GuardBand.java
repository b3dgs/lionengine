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
 * Guard band of the frame of a {@link CommandBuffer} (ADR-0452, REQ-RASTER-008), reached by
 * {@link CommandBuffer#getGuardBand()}: the backend draws on a target wider than the logical frame by a number of
 * columns on its left and on its right, the column {@code x} of the logical frame being the column {@code x + columns}
 * of the target, and presents only the logical frame.
 *
 * <p>
 * An entry or a stage is clipped to its viewport kept inside the target instead of inside the logical frame: a viewport
 * from {@code -columns} to {@code width + columns} draws the band, a line scroll in it reads the band instead of
 * repeating the edge pixel of the frame, and the whole-frame viewport of {@link CommandBuffer#resetViewport()} stays
 * the logical frame. The presentation, the output filters, the capture and the mapping of the pointer see the logical
 * frame only; an effect stage runs its filter on the whole target. The guard is kept by
 * {@link CommandBuffer#clear()}, lowered to the new width by {@link CommandBuffer#resize(int, int)}, and read by the
 * backend at each present; {@code 0}, the default, draws on the logical frame alone. Thread: the one of its buffer.
 * </p>
 *
 * @since 11.0.0
 */
public final class GuardBand
{
    /** Viewports of the buffer, for the width of the logical frame. */
    private final CommandViewports viewports;
    /** Columns of the band on each side, {@code 0} for none. */
    private int columns;

    /**
     * Creates the guard band of a buffer, without columns.
     *
     * @param viewports The viewports of the buffer.
     */
    GuardBand(CommandViewports viewports)
    {
        this.viewports = viewports;
    }

    /**
     * Sets the number of columns of the band on each side of the logical frame.
     *
     * @param columns The number of columns, in logical pixels, in {@code [0, width]} of the logical frame.
     * @throws IllegalArgumentException If {@code columns} is negative or larger than the logical frame width; the
     *             band is unchanged.
     */
    public void setColumns(int columns)
    {
        if (columns < 0 || columns > viewports.getFrameWidth())
        {
            throw new IllegalArgumentException("Guard outside [0, " + viewports.getFrameWidth() + "]: " + columns);
        }
        this.columns = columns;
    }

    /**
     * Returns the number of columns of the band on each side of the logical frame.
     *
     * @return The number of columns, {@code 0} for none.
     */
    public int getColumns()
    {
        return columns;
    }

    /**
     * Lowers the band to the width of a resized logical frame.
     *
     * @param width The new logical frame width in pixels.
     */
    void lower(int width)
    {
        columns = Math.min(columns, width);
    }
}
