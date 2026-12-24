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
package com.b3dgs.lionengine.showcase.fell;

/**
 * The events of a step, in the order they happened, written into instances made once.
 */
final class EventList
{
    /**
     * Largest number of events of a step: far more than the few that two soldiers, one exchange and the clock add.
     */
    static final int CAPACITY = 32;

    /** Instances. */
    private final DuelEvent[] events = new DuelEvent[CAPACITY];
    /** Events of the step. */
    private int count;

    /**
     * Creates an empty list.
     */
    EventList()
    {
        super();
        for (int i = 0; i < CAPACITY; i++)
        {
            events[i] = new DuelEvent();
        }
    }

    /**
     * Forgets the events of the last step.
     */
    void clear()
    {
        count = 0;
    }

    /**
     * Adds an event of a soldier.
     *
     * @param kind The kind.
     * @param soldier The soldier.
     * @param zone The zone.
     * @param strength The strength, cut at {@code 1}.
     * @param height The height above the feet of the soldier, in meters.
     */
    void add(EventKind kind, Soldier soldier, Zone zone, double strength, double height)
    {
        next(kind, soldier.getSide(), zone, strength).place(soldier.getX(), soldier.getHeight() + height);
    }

    /**
     * Adds an event at a place between the soldiers, or of the match.
     *
     * @param kind The kind.
     * @param side The side, {@code null} for none.
     * @param zone The zone.
     * @param strength The strength, cut at {@code 1}.
     * @param x The place along the ground, in meters.
     */
    void addAt(EventKind kind, Side side, Zone zone, double strength, double x)
    {
        next(kind, side, zone, strength).place(x, zone.getHeight());
    }

    /**
     * Writes the next event.
     *
     * @param kind The kind.
     * @param side The side, {@code null} for none.
     * @param zone The zone.
     * @param strength The strength, cut at {@code 1}.
     * @return The event, to place.
     */
    private DuelEvent next(EventKind kind, Side side, Zone zone, double strength)
    {
        final DuelEvent event = events[count];
        event.set(kind, side, zone, Math.min(1.0, strength));
        count++;
        return event;
    }

    /**
     * Returns the number of events of the step.
     *
     * @return The number.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns an event of the step.
     *
     * @param index The rank, in {@code [0, count)}.
     * @return The event.
     * @throws IndexOutOfBoundsException If the step has no such event.
     */
    DuelEvent get(int index)
    {
        if (index >= count)
        {
            throw new IndexOutOfBoundsException(index);
        }
        return events[index];
    }
}
