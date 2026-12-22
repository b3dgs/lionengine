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
 * ADR-0089, ADR-0462).
 *
 * <p>
 * Registered with {@link TileMap#addTileChangedListener(TileChangedListener)}. Called on the runtime thread, from the
 * call that changed the cell, in the update phase: {@link TileMap#set(int, int, int)},
 * {@link TileMap#set(int, int, int, int)}, {@link TileMap#clear(int, int)}, {@link TileMap#destroy(int, int)} for the
 * destroyed cell and each neighbor its auto-tiling rules change, {@link TileMap#place(int, int, int)} for the placed
 * cell and each neighbor it changes, {@link TileMap#autoTile()} and {@link TileMap#autoTile(int, int, int, int)} for
 * each cell they change, and the tools that write through them ({@link TileBlock}, {@link TileFill}). Only real changes
 * are reported: a call that leaves the tile and the orientation of a cell as they were reports nothing. A change of the
 * orientation alone is reported with the same old and new tile: {@link TileMap#getOrientation(int, int)} gives the new
 * orientation.
 * </p>
 *
 * <p>
 * Inside the call, the map already holds the new tile; a change of the map from the listener ({@code set},
 * {@code clear}, {@code destroy}, {@code place}, {@code autoTile} or {@code close}) throws an
 * {@link IllegalStateException}. The listeners of a map are called in the order they were added; one added or removed
 * during a notification starts or stops at the next call that changes the map (ADR-0018). An exception of the listener
 * propagates to the caller of the change (ADR-0017): the listeners after it are not told of this change, and a call
 * that changes several cells stops before the next one. The call must allocate nothing in steady state, like the map
 * (ADR-0018).
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface TileChangedListener
{
    /**
     * Called once a cell changed: its tile, its orientation or both.
     *
     * @param tx The horizontal tile coordinate of the cell, from {@code 0} on the left.
     * @param ty The vertical tile coordinate of the cell, from {@code 0} at the bottom.
     * @param oldTile The tile before the change, or {@link TileMap#EMPTY}.
     * @param newTile The tile after the change, or {@link TileMap#EMPTY}; equal to {@code oldTile} when the orientation
     *            alone changed.
     */
    void onTileChanged(int tx, int ty, int oldTile, int newTile);
}
