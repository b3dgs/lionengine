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
package com.b3dgs.lionengine.dynamics;

import java.util.ArrayList;
import java.util.List;

/**
 * A contact listener keeping a copy of each event, for the tests.
 */
final class ContactRecorder implements RigidContactListener
{
    /** The events received, in order. */
    final List<Event> events = new ArrayList<>();

    /**
     * Creates an empty recorder.
     */
    ContactRecorder()
    {
        super();
    }

    @Override
    public void onBegin(RigidContact contact)
    {
        events.add(new Event(true, contact));
    }

    @Override
    public void onEnd(RigidContact contact)
    {
        events.add(new Event(false, contact));
    }

    /**
     * Returns the number of events of a kind.
     *
     * @param begin {@code true} for the begins, {@code false} for the ends.
     * @return The number of events.
     */
    int count(boolean begin)
    {
        int count = 0;
        for (final Event event : events)
        {
            if (event.begin() == begin)
            {
                count++;
            }
        }
        return count;
    }

    /**
     * A copy of an event.
     *
     * @param begin {@code true} for a begin.
     * @param objectA Body {@code A}.
     * @param objectB Body {@code B}.
     * @param tile The tile flag.
     * @param tileX The tile center horizontal coordinate.
     * @param tileY The tile center vertical coordinate.
     * @param normalX The normal horizontal component.
     * @param normalY The normal vertical component.
     * @param pointX The point horizontal coordinate.
     * @param pointY The point vertical coordinate.
     * @param impulse The normal impulse.
     * @param trigger The trigger flag.
     */
    record Event(boolean begin,
                 long objectA,
                 long objectB,
                 boolean tile,
                 double tileX,
                 double tileY,
                 double normalX,
                 double normalY,
                 double pointX,
                 double pointY,
                 double impulse,
                 boolean trigger)
    {
        /**
         * Copies a contact.
         *
         * @param begin {@code true} for a begin.
         * @param contact The contact.
         */
        Event(boolean begin, RigidContact contact)
        {
            this(begin,
                 contact.getObjectA(),
                 contact.getObjectB(),
                 contact.isTile(),
                 contact.getTileX(),
                 contact.getTileY(),
                 contact.getNormalX(),
                 contact.getNormalY(),
                 contact.getPointX(),
                 contact.getPointY(),
                 contact.getNormalImpulse(),
                 contact.isTrigger());
        }
    }
}
