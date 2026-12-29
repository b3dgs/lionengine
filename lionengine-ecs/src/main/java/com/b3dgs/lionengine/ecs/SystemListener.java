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
package com.b3dgs.lionengine.ecs;

/**
 * Told before and after each system a world runs, to measure the time each one takes (REQ-DEBUG-006, ADR-0587).
 *
 * <p>
 * Set with {@link World#setSystemListener(SystemListener)}, one at most per world. For each enabled system of
 * {@link World#update(double)}, in the order they run, {@link #onSystemStart(GameSystem)} comes just before
 * {@link GameSystem#update(double)} and {@link #onSystemEnd(GameSystem)} just after. The flush that ends the update is
 * not told. A listener only watches: during a call it must not change, flush or update the world. Called on the runtime
 * thread only, on a hot path: an implementation allocates nothing. An exception it throws, as one of a system, leaves
 * the update and the world failed; the end of a system that throws is not told.
 * </p>
 *
 * @since 11.0.0
 */
public interface SystemListener
{
    /**
     * Called just before a system runs.
     *
     * @param system The system.
     */
    void onSystemStart(GameSystem system);

    /**
     * Called just after a system ran.
     *
     * @param system The system.
     */
    void onSystemEnd(GameSystem system);
}
