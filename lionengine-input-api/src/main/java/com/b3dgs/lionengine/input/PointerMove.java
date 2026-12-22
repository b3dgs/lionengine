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
 * The move event of one pointer of a {@link DeviceEvents}: its positions in device pixels, converted at the delivery
 * (ADR-0046, ADR-0161).
 */
final class PointerMove extends MergedEvent
{
    /** Runtime side of the device. */
    private final DeviceRoute route;
    /** Conversion of the pointer positions. */
    private final PointerConversion conversion;
    /** Pointer index. */
    private final int pointer;

    /**
     * Creates the event.
     *
     * @param route The runtime side of the device.
     * @param conversion The conversion of the pointer positions.
     * @param pointer The pointer index.
     */
    PointerMove(DeviceRoute route, PointerConversion conversion, int pointer)
    {
        super();
        this.route = route;
        this.conversion = conversion;
        this.pointer = pointer;
    }

    @Override
    void apply(double lastX, double lastY)
    {
        route.applyMove(pointer,
                        conversion.toLogicalX(lastX),
                        conversion.toLogicalY(lastY),
                        conversion.contains(lastX, lastY));
    }
}
