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
package com.b3dgs.lionengine.network;

import java.util.ArrayList;
import java.util.List;

/**
 * A connection listener recording each change as text: the state, then the reason and the text when present, for
 * example {@code "DISCONNECTED NAME_TAKEN"} (ADR-0103).
 */
final class EventLog implements ConnectionListener
{
    /** Changes, in order. */
    private final List<String> events = new ArrayList<>();

    /**
     * Creates an empty log.
     */
    EventLog()
    {
        super();
    }

    @Override
    public void onConnecting()
    {
        events.add(ConnectionState.CONNECTING.name());
    }

    @Override
    public void onConnected()
    {
        events.add(ConnectionState.CONNECTED.name());
    }

    @Override
    public void onRejected(RejectReason reason, String text)
    {
        ended(reason, text);
    }

    @Override
    public void onDisconnected(DisconnectReason reason, String text)
    {
        ended(reason, text);
    }

    /**
     * Records an end.
     *
     * @param reason The reason.
     * @param text The text, empty when none.
     */
    private void ended(Enum<?> reason, String text)
    {
        events.add((ConnectionState.DISCONNECTED + " " + reason.name() + " " + text).trim());
    }

    /**
     * Returns the changes.
     *
     * @return The changes, in order.
     */
    List<String> getEvents()
    {
        return events;
    }

    /**
     * Returns the last change.
     *
     * @return The last change, or an empty string.
     */
    String last()
    {
        final String last;
        if (events.isEmpty())
        {
            last = "";
        }
        else
        {
            last = events.get(events.size() - 1);
        }
        return last;
    }
}
