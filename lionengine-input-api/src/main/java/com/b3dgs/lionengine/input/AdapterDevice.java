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
package com.b3dgs.lionengine.input;

import com.b3dgs.lionengine.Checks;

/**
 * Base of the device an input adapter gives the game: every {@link InputDevice} method answered by the
 * {@link DeviceEvents} the adapter posts to, without its posting methods (REQ-IN-002, ADR-0097, ADR-0465).
 *
 * <p>
 * An adapter creates the events of its device, gives them to this constructor and to the listener of its platform, and
 * is left with its own part: the listener and the table of codes. A device with motors overrides the rumble methods,
 * and {@link #detach()} to stop its rumble, which calls this one first and is called too when
 * {@link #detach(InputState)} leaves the last state, or {@link #attach(InputState)} every state it had. Threads: as
 * {@link InputDevice}; {@link #getDroppedCount()} from any thread.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class AdapterDevice implements InputDevice
{
    /** Events of the device. */
    private final DeviceEvents events;

    /**
     * Creates the device of events, attached and connected as they are.
     *
     * @param events The events the adapter posts to (never {@code null}), kept.
     * @throws IllegalArgumentException If {@code events} is {@code null}.
     */
    protected AdapterDevice(DeviceEvents events)
    {
        Checks.notNull(events, "Events");
        this.events = events;
    }

    /**
     * Returns the number of events dropped because too many waited for one delivery: presses, releases, axis values,
     * pointer positions, typed characters and connection changes. The state of the game catches up at the next event
     * (see {@link DeviceEvents}).
     *
     * @return The number of dropped events since the creation (zero or more).
     */
    public long getDroppedCount()
    {
        return events.getDroppedCount();
    }

    @Override
    public void attach(InputState state)
    {
        Checks.notNull(state, "State");
        if (events.isAttached() && !events.isAttachedTo(state))
        {
            // No state is kept: the detachment of the adapter stops the rumble (ADR-0519).
            detach();
        }
        events.attach(state);
    }

    @Override
    public void share(InputState state)
    {
        events.share(state);
    }

    @Override
    public void detach()
    {
        events.detach();
    }

    @Override
    public void detach(InputState state)
    {
        if (events.isAttachedTo(state))
        {
            events.detach(state);
            if (!events.isAttached())
            {
                detach();
            }
        }
    }

    @Override
    public boolean isAttached()
    {
        return events.isAttached();
    }

    @Override
    public boolean isAttachedTo(InputState state)
    {
        return events.isAttachedTo(state);
    }

    @Override
    public int getIndex()
    {
        return events.getIndex();
    }

    @Override
    public boolean isConnected()
    {
        return events.isConnected();
    }
}
