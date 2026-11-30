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
package com.b3dgs.lionengine.input;

/**
 * Converts device-pixel pointer positions to logical-frame pixels, at the delivery of a pointer event (REQ-IN-004,
 * ADR-0035, ADR-0046, ADR-0098).
 *
 * <p>
 * An adapter gives it to its {@link DeviceEvents}, which posts the device-pixel positions of its platform thread and
 * converts them when the runtime thread delivers them, so the conversion uses the presentation geometry current at
 * that frame boundary. An adapter implements it with the platform's presentation geometry ({@code platform-api}
 * {@code PresentationGeometry}, which has the same three methods): {@code input-api} does not depend on
 * {@code platform-api}. Called on the runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public interface PointerConversion
{
    /**
     * Tells whether a device-pixel position is inside the presented frame.
     *
     * @param deviceX The horizontal position in device pixels.
     * @param deviceY The vertical position in device pixels.
     * @return {@code true} if the position is inside the presented frame.
     */
    boolean contains(double deviceX, double deviceY);

    /**
     * Converts a horizontal device-pixel position to logical-frame pixels.
     *
     * @param deviceX The horizontal position in device pixels.
     * @return The horizontal position in logical-frame pixels.
     */
    double toLogicalX(double deviceX);

    /**
     * Converts a vertical device-pixel position to logical-frame pixels.
     *
     * @param deviceY The vertical position in device pixels.
     * @return The vertical position in logical-frame pixels.
     */
    double toLogicalY(double deviceY);
}
