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
package com.b3dgs.lionengine.traits;

/**
 * Listener of the events of a {@link HangSystem}: a catch, a release, a jump, the end of a climb up, and the start and
 * the end of a climb down (REQ-STD-024, ADR-0426, ADR-0444).
 *
 * <p>
 * Called synchronously on the runtime thread: in the step of the system, in ascending object ID, for the catches, the
 * lines lost and the ends of the climbs; in the call of the operation for {@link HangSystem#release(long)},
 * {@link HangSystem#jump(long, double, double)} and the start of a climb down by {@link HangSystem#descend(long)}. A
 * listener must not add or remove listeners of the system while it is called. One abstract method, so a lambda is a
 * listener.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface HangListener
{
    /**
     * Called for an event of a hanger.
     *
     * @param objectId The ID of the object.
     * @param event The event, not {@code null}.
     * @param kind The index of the kind of the line in its system.
     * @param minX The left end of the line, in meters.
     * @param maxX The right end of the line, in meters.
     * @param y The height of the line, in meters.
     */
    void onHang(long objectId, HangEvent event, int kind, double minX, double maxX, double y);
}
