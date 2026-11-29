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
package com.b3dgs.lionengine.tilemap;

/**
 * Receives each change of a cell of a {@link TileMap}, synchronously (REQ-MAP-007, REQ-MAP-002, ADR-0009, ADR-0018,
 * ADR-0089).
 *
 * <p>
 * Called on the runtime thread, from the call that changed the cell, in the update phase: {@link TileMap#set(int, int,
 * int)}, {@link TileMap#clear(int, int)}, and {@link TileMap#destroy(int, int)} for the destroyed cell and each
 * neighbor its auto-tiling rules change. Only real changes are reported: a call that leaves the tile as it was reports
 * nothing. Inside the call, the map already holds the new tile; a change of the map from the listener ({@code set},
 * {@code clear}, {@code destroy} or {@code close}) throws an {@link IllegalStateException}, and a listener set during
 * a notification receives the notifications from the next change of the map on (ADR-0018). An exception of the
 * listener propagates to the caller of the change (ADR-0017); a destroy then stops before its remaining neighbors. The
 * call must allocate nothing in steady state, like the map (ADR-0018).
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface TileChangedListener
{
    /**
     * Called once a cell changed.
     *
     * @param tx The horizontal tile coordinate of the cell, from {@code 0} on the left.
     * @param ty The vertical tile coordinate of the cell, from {@code 0} at the bottom.
     * @param oldTile The tile before the change, or {@link TileMap#EMPTY}.
     * @param newTile The tile after the change, or {@link TileMap#EMPTY}; never equal to {@code oldTile}.
     */
    void onTileChanged(int tx, int ty, int oldTile, int newTile);
}
