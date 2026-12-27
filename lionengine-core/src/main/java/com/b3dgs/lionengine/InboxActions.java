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
package com.b3dgs.lionengine;

/**
 * Event of an {@link Inbox} made of two actions: what its delivery does, and what its discard does when the inbox
 * closes before the delivery. It allocates nothing after its creation, so that a producer keeps one for its life.
 */
final class InboxActions implements InboxEvent
{
    /** What the delivery does. */
    private final Runnable delivery;
    /** What the discard does. */
    private final Runnable discard;

    /**
     * Creates the event.
     *
     * @param delivery What the delivery does.
     * @param discard What the discard does.
     */
    InboxActions(Runnable delivery, Runnable discard)
    {
        super();

        this.delivery = delivery;
        this.discard = discard;
    }

    @Override
    public void deliver()
    {
        delivery.run();
    }

    @Override
    public void discard()
    {
        discard.run();
    }
}
