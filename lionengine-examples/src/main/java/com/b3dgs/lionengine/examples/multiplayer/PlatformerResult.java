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
 * The outcome of {@link PlatformerExample}.
 *
 * @param guestResponse The steps until the guest's jumper moved on the guest's client after its stick moved.
 * @param serverResponse The steps until the guest's jumper moved on the server after the guest's stick moved.
 * @param hostCorrections The corrections of the prediction of the host's own client.
 * @param guestCorrections The corrections of the prediction of the guest's client.
 * @param peak The highest the guest's jumper went on the server, in meters.
 * @param converged {@code true} if, at rest, both clients hold both jumpers at the server's positions exactly.
 * @param lockHeld {@code true} if the host held the multicast lock of its platform while it served and released it at
 *            its close.
 * @since 11.0.0
 */
public record PlatformerResult(int guestResponse,
                               int serverResponse,
                               int hostCorrections,
                               int guestCorrections,
                               double peak,
                               boolean converged,
                               boolean lockHeld)
{
}
