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
package com.b3dgs.lionengine.graphics;

/**
 * Curve of a {@link ScreenFlash}: how the opacity goes from its start value to its end value over the duration
 * (REQ-SPRITE-013, ADR-0142).
 *
 * <p>
 * The progress {@code t} is the elapsed time over the duration, in {@code [0, 1]}; the opacity is
 * {@code from + (to - from) * f(t)}.
 * </p>
 *
 * @since 11.0.0
 */
public enum FlashCurve
{
    /** {@code f(t) = t}: a constant change. */
    LINEAR,
    /** {@code f(t) = t * t}: slow at the start, fast at the end. */
    EASE_IN,
    /** {@code f(t) = 1 - (1 - t) * (1 - t)}: fast at the start, slow at the end. */
    EASE_OUT;

    /**
     * Applies the curve.
     *
     * @param progress The progress, in {@code [0, 1]}.
     * @return The eased progress, in {@code [0, 1]}.
     */
    double apply(double progress)
    {
        return switch (this)
        {
            case EASE_IN -> progress * progress;
            case EASE_OUT -> 1.0 - (1.0 - progress) * (1.0 - progress);
            case LINEAR -> progress;
        };
    }
}
