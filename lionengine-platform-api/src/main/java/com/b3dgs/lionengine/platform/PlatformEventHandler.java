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
package com.b3dgs.lionengine.platform;

/**
 * Receiver of the platform events of a {@link PostedPlatformEvent}: the platform itself, which applies each event on
 * the runtime thread when the inbox delivers it (ADR-0040, ADR-0153).
 *
 * @since 11.0.0
 */
public interface PlatformEventHandler
{
    /**
     * Applies a platform event. Called on the runtime thread, by the delivery of the event.
     *
     * @param event The event delivered (never {@code null}).
     */
    void onPlatformEvent(PlatformEvent event);
}
