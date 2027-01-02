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
package com.b3dgs.lionengine.showcase.demos.sprite;

import com.b3dgs.lionengine.render.Mesh;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;

/**
 * A way to bend an image with a mesh.
 *
 * @since 11.0.0
 */
interface Bend
{
    /** One step of gray, in each channel. */
    int GRAY = 0x010101;

    /**
     * Returns the mesh, in pixels from the middle of the view.
     *
     * @return The mesh.
     */
    Mesh getMesh();

    /**
     * Moves the corners of the mesh.
     *
     * @param controls What the player does.
     * @param seconds The time of the step, in seconds.
     */
    void update(DemoControls controls, double seconds);

    /**
     * Returns a gray.
     *
     * @param light The light, between {@code 0} and {@code 1}.
     * @return The opaque color.
     */
    static int getGray(double light)
    {
        return DemoKit.OPAQUE | (int) (Math.clamp(light, 0.0, 1.0) * 255.0) * GRAY;
    }
}
