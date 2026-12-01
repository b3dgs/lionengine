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
 * Outcome of a {@link ReplicationExample} run.
 *
 * @param serverBalls The balls of the server at the end.
 * @param guestBalls The proxies of the guest at the end.
 * @param proxiesCreated The proxies the guest's factory created during the run.
 * @param snapshotTick The server tick of the last snapshot the guest applied.
 * @param converged {@code true} if, once the server stopped its balls, every proxy held exactly the position of its
 *            ball.
 * @param oversized The snapshots the server did not send because they were too large.
 * @since 11.0.0
 */
public record ReplicationResult(int serverBalls,
                                int guestBalls,
                                int proxiesCreated,
                                int snapshotTick,
                                boolean converged,
                                int oversized)
{
    // Plain value.
}
