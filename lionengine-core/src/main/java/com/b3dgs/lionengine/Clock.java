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
package com.b3dgs.lionengine;

/**
 * Monotonic time source of the game loop and of the network code (ADR-0017, ADR-0031, ADR-0039, ADR-0101, ADR-0485,
 * REQ-LOOP-007, REQ-NET-017, REQ-TEST-001).
 *
 * <p>
 * The loop measures its iterations with it, and the network code the delays of a conditioned transport and the resends,
 * timeouts and round trips of its sessions; never step counts or wall-clock dates. Production uses
 * {@code System::nanoTime}, or one clock given to both so that they share one time line. Tests use the controllable
 * clocks of the {@code runtime} and {@code network} test JARs (ADR-0045), so that timing is verified without real
 * waiting. Durations are seconds ({@code double}) in the other contracts, computed from differences of these values.
 * </p>
 *
 * <p>
 * Thread: called on the runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface Clock
{
    /**
     * Returns the current time of the clock.
     *
     * @return The time in nanoseconds; only differences between two values are meaningful, and a later call never
     *         returns a smaller value.
     */
    long nanoTime();
}
