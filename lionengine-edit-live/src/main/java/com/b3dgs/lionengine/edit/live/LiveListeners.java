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
package com.b3dgs.lionengine.edit.live;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.JournalGroup;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The listeners of an editor: every one of them is told of each event, in the order they were added, even when one
 * throws; its exception then goes to the caller, the last one if several throw (ADR-0468). Those told of an event are
 * the ones added when it starts. Runtime thread only.
 */
final class LiveListeners
{
    /** The listeners, in the order they were added. */
    private final List<LiveListener> added = new ArrayList<>();

    /**
     * Creates an empty list.
     */
    LiveListeners()
    {
        super();
    }

    /**
     * Adds a listener.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If {@code null}.
     */
    void add(LiveListener listener)
    {
        if (listener == null)
        {
            throw new IllegalArgumentException("Listener must not be null");
        }
        added.add(listener);
    }

    /**
     * Removes a listener; nothing happens if it was not added.
     *
     * @param listener The listener.
     */
    void remove(LiveListener listener)
    {
        added.removeIf(each -> each == listener);
    }

    /**
     * Removes every listener.
     */
    void clear()
    {
        added.clear();
    }

    /**
     * Tells that a group was applied.
     *
     * @param document The document, changed.
     * @param group The group of the journal of the run.
     * @param remote {@code true} for a remote group.
     */
    void applied(EditDocument document, JournalGroup group, boolean remote)
    {
        tell(List.copyOf(added), 0, listener -> listener.onApplied(document, group, remote));
    }

    /**
     * Tells that a remote group was not applied.
     *
     * @param key The key of its document.
     * @param group The group as posted.
     * @param refusal Why.
     */
    void refused(ResourceKey key, JournalGroup group, RuntimeException refusal)
    {
        tell(List.copyOf(added), 0, listener -> listener.onRefused(key, group, refusal));
    }

    /**
     * Tells an event to the listeners from an index on, each told whatever the ones before it throw.
     *
     * @param listeners The listeners.
     * @param index The index of the first one told.
     * @param event The event.
     */
    private static void tell(List<LiveListener> listeners, int index, Event event)
    {
        if (index < listeners.size())
        {
            try
            {
                event.tell(listeners.get(index));
            }
            finally
            {
                tell(listeners, index + 1, event);
            }
        }
    }

    /**
     * An event told to a listener.
     */
    @FunctionalInterface
    private interface Event
    {
        /**
         * Tells the event.
         *
         * @param listener The listener.
         */
        void tell(LiveListener listener);
    }
}
