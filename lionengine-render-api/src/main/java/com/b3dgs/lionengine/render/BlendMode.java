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
 * How the color of a render command entry is combined with the logical frame under it (ADR-0196, REQ-SPRITE-014).
 *
 * <p>
 * In the formulas, {@code s} is the source color of the entry, the color of its texture multiplied by its tint;
 * {@code a} is its opacity in {@code [0, 1]}, the texture alpha times the tint alpha times the alpha of the entry;
 * {@code d} is the color of the frame under it. Each color channel is in {@code [0, 255]}. The frame stays opaque
 * whatever the mode. A backend computing on the CPU rounds the exact result half up; a GPU backend gives it within the
 * tolerance of the parity tests, two units per channel. Every render backend draws every mode, and a blend mode never
 * changes the drawing order: entries are drawn by ascending layer, then submission order.
 * </p>
 *
 * @since 11.0.0
 */
public enum BlendMode
{
    /** Source over, the default of an entry: {@code d' = s * a + d * (1 - a)}. */
    NORMAL,
    /**
     * The source light added to the frame: {@code d' = min(255, d + s * a)}. A black or transparent source changes
     * nothing; for glows, fire, sparks and lights.
     */
    ADDITIVE,
    /**
     * The frame multiplied by the source blended toward white by its opacity: {@code d' = d * (1 - a + a * s / 255)}.
     * A white or transparent source changes nothing; for shadows, tinted glass and light maps.
     */
    MULTIPLY;

    /** The modes by ordinal, shared, never modified. */
    private static final BlendMode[] MODES = values();

    /**
     * Returns the mode of an ordinal, without the copy of {@link #values()}, for the read path of
     * {@link CommandBuffer}.
     *
     * @param ordinal The ordinal of the mode.
     * @return The mode.
     * @throws ArrayIndexOutOfBoundsException If no mode has this ordinal.
     */
    static BlendMode of(int ordinal)
    {
        return MODES[ordinal];
    }
}
