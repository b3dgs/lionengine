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

import com.b3dgs.lionengine.ecs.World;

/**
 * The begin and end of the contacts of a step: the wake they cause and their delivery to the listeners (REQ-DYN-003,
 * ADR-0221, ADR-0231).
 *
 * <p>
 * A contact begins when its key is in the contacts of the step and not in those of the previous step, and ends in the
 * other case; both sets being in ascending key, one merge walk finds them, the same walk as the warm start.
 * {@link #wake(Bodies, ContactSet, ContactSet)} wakes the dynamic bodies of every contact without a sensor that ended,
 * and of every one that began between bodies already stepped (a body placed asleep stays so at its first step).
 * {@link #dispatch(Bodies, ContactSet, ContactSet)} delivers every end, then every begin, to the listeners current at
 * the start of each event. Allocates nothing.
 * </p>
 */
final class ContactEvents
{
    /** No listener. */
    private static final RigidContactListener[] NO_LISTENERS = new RigidContactListener[0];
    /** Walk that wakes the bodies. */
    private static final int WAKE = 0;
    /** Walk that delivers the ends. */
    private static final int END = 1;
    /** Walk that delivers the begins. */
    private static final int BEGIN = 2;

    /** The view given to the listeners. */
    private final RigidContact contact = new RigidContact();
    /** The listeners, replaced at each change. */
    private RigidContactListener[] listeners = NO_LISTENERS;

    /**
     * Creates the events, without listener.
     */
    ContactEvents()
    {
        super();
    }

    /**
     * Adds a listener at the end of the list.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is {@code null} or already registered.
     */
    void add(RigidContactListener listener)
    {
        if (listener == null || indexOf(listener) >= 0)
        {
            throw new IllegalArgumentException("Contact listener is null or already registered");
        }
        final RigidContactListener[] grown = new RigidContactListener[listeners.length + 1];
        System.arraycopy(listeners, 0, grown, 0, listeners.length);
        grown[listeners.length] = listener;
        listeners = grown;
    }

    /**
     * Removes a listener.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is not registered.
     */
    void remove(RigidContactListener listener)
    {
        final int index = indexOf(listener);
        if (index < 0)
        {
            throw new IllegalArgumentException("Contact listener not registered");
        }
        final RigidContactListener[] shrunk = new RigidContactListener[listeners.length - 1];
        System.arraycopy(listeners, 0, shrunk, 0, index);
        System.arraycopy(listeners, index + 1, shrunk, index, shrunk.length - index);
        listeners = shrunk;
    }

    /**
     * Wakes the dynamic bodies of the contacts without a sensor that ended, and of those that began between bodies
     * already stepped.
     *
     * @param bodies The bodies of the step.
     * @param previous The contacts of the previous step.
     * @param current The contacts of the step.
     */
    void wake(Bodies bodies, ContactSet previous, ContactSet current)
    {
        walk(bodies, previous, current, WAKE);
    }

    /**
     * Delivers every end, then every begin, to the listeners.
     *
     * @param bodies The bodies of the step.
     * @param previous The contacts of the previous step.
     * @param current The contacts of the step.
     */
    void dispatch(Bodies bodies, ContactSet previous, ContactSet current)
    {
        if (listeners.length > 0)
        {
            walk(bodies, previous, current, END);
            walk(bodies, previous, current, BEGIN);
        }
    }

    /**
     * Walks the contacts of both steps in ascending key and handles each one that began or ended.
     *
     * @param bodies The bodies of the step.
     * @param previous The contacts of the previous step.
     * @param current The contacts of the step.
     * @param mode {@link #WAKE}, {@link #END} or {@link #BEGIN}.
     */
    private void walk(Bodies bodies, ContactSet previous, ContactSet current, int mode)
    {
        int o = 0;
        for (int c = 0; c < current.count; c++)
        {
            while (o < previous.count && current.compare(c, previous, o) > 0)
            {
                ended(bodies, previous, o, mode);
                o++;
            }
            if (o < previous.count && current.compare(c, previous, o) == 0)
            {
                o++;
            }
            else
            {
                begun(bodies, current, c, mode);
            }
        }
        while (o < previous.count)
        {
            ended(bodies, previous, o, mode);
            o++;
        }
    }

    /**
     * Handles a contact that ended.
     *
     * @param bodies The bodies of the step.
     * @param previous The contacts of the previous step.
     * @param o The contact.
     * @param mode The walk.
     */
    private void ended(Bodies bodies, ContactSet previous, int o, int mode)
    {
        if (mode == END)
        {
            deliver(previous, o, false);
        }
        else if (mode == WAKE && !previous.isSensor(o))
        {
            wake(bodies, bodies.indexOf(previous.idA[o]));
            if (previous.idB[o] != World.NO_OBJECT)
            {
                wake(bodies, bodies.indexOf(previous.idB[o]));
            }
        }
    }

    /**
     * Handles a contact that began.
     *
     * @param bodies The bodies of the step.
     * @param current The contacts of the step.
     * @param c The contact.
     * @param mode The walk.
     */
    private void begun(Bodies bodies, ContactSet current, int c, int mode)
    {
        if (mode == BEGIN)
        {
            deliver(current, c, true);
        }
        else if (mode == WAKE && !current.isSensor(c) && isStepped(bodies, current, c))
        {
            wake(bodies, current.indexA[c]);
            wake(bodies, current.indexB[c]);
        }
    }

    /**
     * Tells whether the bodies of a contact were stepped before (a tile always was).
     *
     * @param bodies The bodies of the step.
     * @param current The contacts of the step.
     * @param c The contact.
     * @return {@code true} if both were stepped.
     */
    private static boolean isStepped(Bodies bodies, ContactSet current, int c)
    {
        final int b = current.indexB[c];
        final boolean steppedB = b == ContactSet.TILE || bodies.traits[b].stepped;
        return steppedB && bodies.traits[current.indexA[c]].stepped;
    }

    /**
     * Wakes a body of the step.
     *
     * @param bodies The bodies of the step.
     * @param i The body index, negative or {@link ContactSet#TILE} for none.
     */
    private static void wake(Bodies bodies, int i)
    {
        if (i >= 0)
        {
            bodies.wake(i);
        }
    }

    /**
     * Delivers an event to the listeners current at its start.
     *
     * @param contacts The contacts holding it.
     * @param c The contact.
     * @param begin {@code true} for a begin, {@code false} for an end.
     */
    private void deliver(ContactSet contacts, int c, boolean begin)
    {
        contact.set(contacts, c);
        for (final RigidContactListener listener : listeners)
        {
            if (begin)
            {
                listener.onBegin(contact);
            }
            else
            {
                listener.onEnd(contact);
            }
        }
    }

    /**
     * Returns the position of a listener, by identity.
     *
     * @param listener The listener looked for, possibly {@code null}.
     * @return The position, {@code -1} if absent.
     */
    private int indexOf(RigidContactListener listener)
    {
        int index = -1;
        for (int i = 0; index < 0 && i < listeners.length; i++)
        {
            if (listeners[i] == listener)
            {
                index = i;
            }
        }
        return index;
    }
}
