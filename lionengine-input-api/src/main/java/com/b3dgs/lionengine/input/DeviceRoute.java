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

/**
 * Runtime side of a {@link DeviceEvents}: the attached state and the codes the device pressed in it (ADR-0097).
 *
 * <p>
 * Runtime thread only.
 * </p>
 */
final class DeviceRoute
{
    /** Whether each code is pressed by this device in the attached state, by code. */
    private final boolean[] held = new boolean[InputCodes.LIMIT];
    /** Attached state, {@code null} when detached. */
    private InputState target;

    /**
     * Creates a detached route.
     */
    DeviceRoute()
    {
        super();
    }

    /**
     * Applies a delivered press or release to the attached state, once per change of the code.
     *
     * @param code The input code.
     * @param down {@code true} for a press, {@code false} for a release.
     */
    void apply(int code, boolean down)
    {
        if (target != null && held[code] != down)
        {
            held[code] = down;
            if (down)
            {
                target.press(code);
            }
            else
            {
                target.release(code);
            }
        }
    }

    /**
     * Attaches to a state, detaching from another one first.
     *
     * @param state The state (not {@code null}).
     */
    void attach(InputState state)
    {
        if (state != target)
        {
            detach();
            target = state;
        }
    }

    /**
     * Releases the held codes in the attached state and detaches.
     */
    void detach()
    {
        if (target != null)
        {
            for (int code = 0; code < held.length; code++)
            {
                if (held[code])
                {
                    held[code] = false;
                    target.release(code);
                }
            }
            target = null;
        }
    }

    /**
     * Tells whether a state is attached.
     *
     * @return {@code true} if attached.
     */
    boolean isAttached()
    {
        return target != null;
    }
}
