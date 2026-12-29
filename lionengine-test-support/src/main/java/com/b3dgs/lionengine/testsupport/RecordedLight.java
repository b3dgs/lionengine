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

/**
 * Copy of one point light of a lighting stage recorded by the {@link RecordingBackend} (ADR-0209, REQ-SPRITE-016,
 * REQ-SPRITE-017).
 *
 * <p>
 * Immutable.
 * </p>
 *
 * @param x The horizontal position in logical-frame pixels, relative to the viewport of its stage.
 * @param y The vertical position in logical-frame pixels, relative to the viewport of its stage.
 * @param radius The radius in pixels.
 * @param color The color, {@code 0xRRGGBB}.
 * @param intensity The intensity.
 * @param height The height in pixels above the frame plane.
 * @param size The half length of its source in pixels (REQ-SPRITE-023).
 * @param shadowed Whether the occluders of the stage stop it (REQ-SPRITE-023).
 * @since 11.0.0
 */
public record RecordedLight(float x,
                            float y,
                            float radius,
                            int color,
                            float intensity,
                            float height,
                            float size,
                            boolean shadowed)
{
    /**
     * Creates the copy of a light whose shadows were not set: a source without size, stopped by the occluders.
     *
     * @param x The horizontal position in logical-frame pixels, relative to the viewport of its stage.
     * @param y The vertical position in logical-frame pixels, relative to the viewport of its stage.
     * @param radius The radius in pixels.
     * @param color The color, {@code 0xRRGGBB}.
     * @param intensity The intensity.
     * @param height The height in pixels above the frame plane.
     */
    public RecordedLight(float x, float y, float radius, int color, float intensity, float height)
    {
        this(x, y, radius, color, intensity, height, 0.0F, true);
    }
}
