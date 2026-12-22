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
 * Source of the random 64-bit values of the sessions: session tokens, join nonces and the secret of the join cookies
 * (REQ-NET-014, ADR-0039 sections 4 and 12, ADR-0103, ADR-0474).
 *
 * <p>
 * The sessions use {@link #secure()}; tests of this package pass a seeded source to a package-private constructor,
 * so that no insecure source is reachable from the public API.
 * </p>
 */
@FunctionalInterface
interface TokenSource
{
    /**
     * Creates a source of a self-seeded {@link java.security.SecureRandom}.
     *
     * @return The source.
     */
    static TokenSource secure()
    {
        return new SecureTokenSource();
    }

    /**
     * Returns the next random value.
     *
     * @return The value, any of the 2<sup>64</sup> values.
     */
    long nextLong();
}
