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
 * The outcome of {@link OrdersExample}.
 *
 * @param units The units each player saw at the end, the fewest of the two.
 * @param sent The orders the players sent, an invalid one included.
 * @param applied The orders the server applied.
 * @param refused The orders the server refused.
 * @param settled The steps from the first order until the last unit reached its place on the server.
 * @param converged {@code true} if, at rest, both players show every unit at the server's position exactly.
 * @since 11.0.0
 */
public record OrdersResult(int units, int sent, int applied, int refused, int settled, boolean converged)
{
}
