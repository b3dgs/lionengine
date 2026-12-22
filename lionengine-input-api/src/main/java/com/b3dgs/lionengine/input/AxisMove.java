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
 * The value event of one axis of a {@link DeviceEvents}: its raw values, before the dead zone (ADR-0098, ADR-0465).
 */
final class AxisMove extends MergedEvent
{
    /** Runtime side of the device. */
    private final DeviceRoute route;
    /** Axis code. */
    private final int axis;

    /**
     * Creates the event.
     *
     * @param route The runtime side of the device.
     * @param axis The axis code.
     */
    AxisMove(DeviceRoute route, int axis)
    {
        super();
        this.route = route;
        this.axis = axis;
    }

    @Override
    void apply(double lastX, double lastY)
    {
        route.applyAxis(axis, lastX);
    }
}
