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

import java.security.SecureRandom;

/**
 * Random values from {@link SecureRandom}, for the session tokens and the join nonces (REQ-NET-014, ADR-0039 section
 * 12, ADR-0103).
 *
 * <p>
 * One {@code new SecureRandom()} per session, created with it: the strongest generator the platform gives by default
 * (the system source on the desktop JDK, the OpenSSL-backed provider on Android API 21), seeded by the platform on its
 * first use; the engine never calls {@code setSeed}, which could make some providers predictable, nor
 * {@code getInstanceStrong()} (API 26, and it may block on a blocking system source). Runtime thread; not thread-safe.
 * </p>
 */
final class SecureTokenSource implements TokenSource
{
    /** Generator, self-seeded by the platform. */
    private final SecureRandom random = new SecureRandom();

    /**
     * Creates a source with its own generator.
     */
    SecureTokenSource()
    {
        super();
    }

    @Override
    public long nextLong()
    {
        return random.nextLong();
    }
}
