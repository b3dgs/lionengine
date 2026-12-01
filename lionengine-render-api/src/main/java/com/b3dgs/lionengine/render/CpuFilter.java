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
 * CPU implementation of an output filter, used by backends without a GPU such as {@code render-awt} (ADR-0025,
 * ADR-0033, ADR-0131, REQ-FILTER-003, REQ-FILTER-005).
 *
 * <p>
 * Buffers are packed {@code 0xAARRGGBB}, row-major, origin at the top-left, stride equal to the width. Thread: the
 * render thread. Must allocate nothing per call. The values of the parameters of its filter come through
 * {@link #setParameter(String, float)}; the frame count and the time of the shaders do not, a filter that needs them
 * counts its own calls (one per presented frame).
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface CpuFilter
{
    /**
     * Filters the source buffer into the target buffer.
     *
     * @param source The source pixels, read only (never {@code null}).
     * @param sourceWidth The source width in pixels.
     * @param sourceHeight The source height in pixels.
     * @param target The target pixels, entirely written (never {@code null}).
     * @param targetWidth The target width in pixels.
     * @param targetHeight The target height in pixels.
     */
    void apply(int[] source, int sourceWidth, int sourceHeight, int[] target, int targetWidth, int targetHeight);

    /**
     * Receives the value of a parameter its filter declares (ADR-0131, REQ-FILTER-005): a CPU backend calls it at the
     * registration with each default value, in the declaration order, then each time the game changes a value, before
     * the next {@link #apply(int[], int, int, int[], int, int)}. Thread: the runtime thread, which is the render
     * thread. Does nothing by default.
     *
     * @param name The name of the parameter, one the filter declares.
     * @param value The value, within the range of the parameter.
     */
    default void setParameter(String name, float value)
    {
        // No parameter by default.
    }
}
