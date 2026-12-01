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
package com.b3dgs.lionengine.input.android;

import com.b3dgs.lionengine.input.PointerConversion;
import com.b3dgs.lionengine.platform.Platform;

/**
 * Pointer conversion of the Android adapter: the inverse of the platform's current presentation geometry
 * ({@link com.b3dgs.lionengine.platform.PresentationGeometry}) (REQ-IN-004, ADR-0046, ADR-0098, ADR-0121).
 *
 * <p>
 * Called at the delivery of a touch position, on the runtime thread, so it reads the geometry current at that frame
 * boundary.
 * </p>
 */
final class AndroidPointer implements PointerConversion
{
    /** Platform of the geometry. */
    private final Platform platform;

    /**
     * Creates the conversion.
     *
     * @param platform The platform.
     */
    AndroidPointer(Platform platform)
    {
        this.platform = platform;
    }

    @Override
    public boolean contains(double deviceX, double deviceY)
    {
        return platform.getPresentationGeometry().contains(deviceX, deviceY);
    }

    @Override
    public double toLogicalX(double deviceX)
    {
        return platform.getPresentationGeometry().toLogicalX(deviceX);
    }

    @Override
    public double toLogicalY(double deviceY)
    {
        return platform.getPresentationGeometry().toLogicalY(deviceY);
    }
}
