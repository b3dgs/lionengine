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
 * Outcome of a {@link ThrownToolsExample} run: what the client holds of the tools at rest.
 *
 * @param hammerParts The number of shapes of the hammer.
 * @param wedgeVertices The number of vertices of the wedge.
 * @param sameHammer {@code true} if the mass, the inertia and the angle of the hammer are exactly those of the server.
 * @param sameWedge {@code true} if the mass, the inertia and the angle of the wedge are exactly those of the server.
 * @param asleep {@code true} if both tools came to rest.
 * @since 11.0.0
 */
public record ThrownToolsResult(int hammerParts,
                                int wedgeVertices,
                                boolean sameHammer,
                                boolean sameWedge,
                                boolean asleep)
{
    // Plain value.
}
