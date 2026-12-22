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
 * The listeners of the changes of the cells of a {@link TileMap}: those of the game and those of the engine, the chunks
 * and the overviews of the map, in one list (REQ-MAP-007, ADR-0018, ADR-0155, ADR-0462).
 *
 * <p>
 * The list is an array replaced at each registration, never written again: a call of the map that changes several
 * cells takes it once ({@link #get()}) and tells it of every change, so a listener added or removed meanwhile starts
 * or stops at the next call. The listeners of the engine come first: an exception of a listener of the game, which
 * stops the dispatch, leaves no chunk and no overview with an old picture. A dispatch allocates nothing.
 * </p>
 */
final class TileListeners
{
    /** No listener. */
    private static final TileChangedListener[] NONE = {};

    /** The listeners, in the order of the calls; replaced, never written. */
    private TileChangedListener[] listeners = NONE;
    /** {@code true} while a listener is called. */
    private boolean dispatching;

    /**
     * Creates an empty list.
     */
    TileListeners()
    {
        super();
    }

    /**
     * Adds a listener of the game, called after the others.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is {@code null} or already in the list.
     */
    void addLast(TileChangedListener listener)
    {
        add(listener, listeners.length);
    }

    /**
     * Adds a listener of the engine, called before the others.
     *
     * @param listener The listener, not in the list.
     */
    void addFirst(TileChangedListener listener)
    {
        add(listener, 0);
    }

    /**
     * Adds a listener.
     *
     * @param listener The listener.
     * @param index Its index in the list.
     * @throws IllegalArgumentException If the listener is {@code null} or already in the list.
     */
    private void add(TileChangedListener listener, int index)
    {
        if (listener == null)
        {
            throw new IllegalArgumentException("Tile changed listener is null");
        }
        if (indexOf(listener) >= 0)
        {
            throw new IllegalArgumentException("Tile changed listener already added");
        }
        final TileChangedListener[] added = new TileChangedListener[listeners.length + 1];
        System.arraycopy(listeners, 0, added, 0, index);
        added[index] = listener;
        System.arraycopy(listeners, index, added, index + 1, listeners.length - index);
        listeners = added;
    }

    /**
     * Removes a listener.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is not in the list, {@code null} included.
     */
    void remove(TileChangedListener listener)
    {
        final int index = indexOf(listener);
        if (index < 0)
        {
            throw new IllegalArgumentException("Tile changed listener not added");
        }
        final TileChangedListener[] kept = new TileChangedListener[listeners.length - 1];
        System.arraycopy(listeners, 0, kept, 0, index);
        System.arraycopy(listeners, index + 1, kept, index, kept.length - index);
        listeners = kept;
    }

    /**
     * Removes every listener, once the map is closed.
     */
    void clear()
    {
        listeners = NONE;
    }

    /**
     * Returns the listeners, for a call that changes cells.
     *
     * @return The listeners now, in the order of their calls; never written.
     */
    TileChangedListener[] get()
    {
        return listeners;
    }

    /**
     * Checks that no listener is being called.
     *
     * @throws IllegalStateException If a listener is being called.
     */
    void checkNotDispatching()
    {
        if (dispatching)
        {
            throw new IllegalStateException("Tile map changed from a tile-changed listener");
        }
    }

    /**
     * Tells listeners of a changed cell, in their order. An exception of a listener propagates, the listeners after it
     * not told.
     *
     * @param told The listeners taken at the start of the call that changes the cell.
     * @param tx The horizontal tile coordinate of the cell.
     * @param ty The vertical tile coordinate of the cell.
     * @param oldTile The tile before the change.
     * @param newTile The tile after the change.
     */
    void dispatch(TileChangedListener[] told, int tx, int ty, int oldTile, int newTile)
    {
        dispatching = true;
        try
        {
            for (int i = 0; i < told.length; i++)
            {
                told[i].onTileChanged(tx, ty, oldTile, newTile);
            }
        }
        finally
        {
            dispatching = false;
        }
    }

    /**
     * Returns the index of a listener.
     *
     * @param listener The listener.
     * @return The index, {@code -1} if it is not in the list.
     */
    private int indexOf(TileChangedListener listener)
    {
        int index = listeners.length - 1;
        while (index >= 0 && listeners[index] != listener)
        {
            index--;
        }
        return index;
    }
}
