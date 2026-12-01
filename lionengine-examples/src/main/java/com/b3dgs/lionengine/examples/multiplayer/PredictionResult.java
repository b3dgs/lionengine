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
 * Outcome of a {@link PredictionExample} run.
 *
 * @param clientResponse The steps from the first push of the stick to the first move of the sprinter on the client.
 * @param serverResponse The steps from the first push of the stick to the first move of the sprinter on the server.
 * @param corrections The snapshots that corrected the prediction, each followed by a replay.
 * @param snaps The snapshots taken without replay.
 * @param sounds The jump sounds played on the client.
 * @param serverJumps The jumps on the server.
 * @param clientX The position of the sprinter on the client at the end, in meters.
 * @param serverX The position of the sprinter on the server at the end, in meters.
 * @since 11.0.0
 */
public record PredictionResult(int clientResponse,
                               int serverResponse,
                               int corrections,
                               int snaps,
                               int sounds,
                               int serverJumps,
                               double clientX,
                               double serverX)
{
    // Plain value.
}
