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
package com.b3dgs.lionengine.network;

/**
 * Monotonic time source of the network code (REQ-NET-017, ADR-0039 section 1, ADR-0101).
 *
 * <p>
 * Network timing reads it: the delays of {@link ConditionedTransport}, and the resends, timeouts and round trips of
 * the sessions; never step counts or wall-clock dates. A game passes {@code System::nanoTime}, or the clock of its
 * game loop so that both share one time line; tests pass the controllable time of the {@code network} test JAR
 * ({@code ControllableNetworkTime}, ADR-0045), so that timing is verified without real waiting. The durations of the
 * network API are seconds ({@code double}), computed from differences of these values.
 * </p>
 *
 * <p>
 * Thread: called on the runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface NetworkTime
{
    /**
     * Returns the current time.
     *
     * @return The time in nanoseconds; only differences between two values are meaningful, and a later call never
     *         returns a smaller value.
     */
    long nanoTime();
}
