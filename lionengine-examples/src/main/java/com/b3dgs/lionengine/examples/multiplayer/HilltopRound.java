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
package com.b3dgs.lionengine.examples.multiplayer;

/**
 * The steps of {@link PlatformerExample}: the time, then the host (its devices, the server, its own client), then the
 * guest.
 */
final class HilltopRound
{
    /** The time, in nanoseconds, advanced at each step. */
    private final long[] now;
    /** The host. */
    private final Hilltop host;
    /** The guest. */
    private final Climber guest;

    /**
     * Creates the steps.
     *
     * @param now The time, in nanoseconds, advanced at each step.
     * @param host The host.
     * @param guest The guest.
     */
    HilltopRound(long[] now, Hilltop host, Climber guest)
    {
        this.now = now;
        this.host = host;
        this.guest = guest;
    }

    /**
     * Runs steps at rest.
     *
     * @param count The steps.
     */
    void steps(int count)
    {
        for (int i = 0; i < count; i++)
        {
            step(0.0, 0.0, false);
        }
    }

    /**
     * Runs one step.
     *
     * @param hostStick The host's stick.
     * @param guestStick The guest's stick.
     * @param jump {@code true} to hold the jump button of both players.
     */
    void step(double hostStick, double guestStick, boolean jump)
    {
        now[0] += PlatformerExample.STEP_NANOS;
        host.step(hostStick, jump, PlatformerExample.STEP_SECONDS);
        guest.step(guestStick, jump, PlatformerExample.STEP_SECONDS);
    }
}
