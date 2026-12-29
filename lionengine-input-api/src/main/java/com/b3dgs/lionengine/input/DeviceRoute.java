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

import java.util.ArrayList;
import java.util.List;

/**
 * Runtime side of a {@link DeviceEvents}: the attached states, each with what the device did in it, and the connection
 * of the device (ADR-0097, ADR-0098, ADR-0099, ADR-0465, ADR-0519).
 *
 * <p>
 * Runtime thread only.
 * </p>
 */
final class DeviceRoute
{
    /** Change: everything held is released (focus loss, or a drop to catch up). */
    static final int RELEASE = 1;
    /** Change: the device is disconnected. */
    static final int DISCONNECT = 1 << 1;
    /** Change: the device is connected, after a disconnection if both are given. */
    static final int CONNECT = 1 << 2;
    /** Change: pointer {@code 0} left the surface; the pointer {@code p} has this bit shifted by {@code p}. */
    static final int EXIT = 1 << 3;

    /** Commands of a text, by rank. */
    private static final TextEdit[] EDITS = TextEdit.values();

    /** Attached states, in their order of attachment, empty when detached. */
    private final List<DeviceTarget> targets = new ArrayList<>(1);
    /** Index of the device. */
    private final int index;
    /** Whether the device is connected, as of the last delivered connection or disconnection. */
    private boolean connected;

    /**
     * Creates a detached route.
     *
     * @param index The index of the device.
     * @param connected {@code true} if the device starts connected.
     */
    DeviceRoute(int index, boolean connected)
    {
        this.index = index;
        this.connected = connected;
    }

    /**
     * Applies delivered changes: the release of everything, the pointer exits, the disconnection, then the connection.
     *
     * @param changes The bits of the changes, {@code 0} for none.
     */
    void applyChanges(int changes)
    {
        if ((changes & RELEASE) != 0)
        {
            releaseAll();
        }
        for (int pointer = 0; changes >= EXIT && pointer < InputState.POINTERS; pointer++)
        {
            if ((changes & EXIT << pointer) != 0)
            {
                applyExit(pointer);
            }
        }
        if ((changes & DISCONNECT) != 0)
        {
            disconnect();
        }
        if ((changes & CONNECT) != 0)
        {
            connect();
        }
    }

    /**
     * Applies a delivered press or release to the attached states, once per change of the code in each.
     *
     * @param code The input code.
     * @param down {@code true} for a press, {@code false} for a release.
     */
    void apply(int code, boolean down)
    {
        for (int i = 0; i < targets.size(); i++)
        {
            targets.get(i).apply(code, down);
        }
    }

    /**
     * Applies a delivered axis value to the attached states.
     *
     * @param axis The axis code.
     * @param value The raw value.
     */
    void applyAxis(int axis, double value)
    {
        for (int i = 0; i < targets.size(); i++)
        {
            targets.get(i).applyAxis(axis, value);
        }
    }

    /**
     * Applies a delivered pointer position to the attached states.
     *
     * @param pointer The pointer index.
     * @param x The horizontal position in logical-frame pixels.
     * @param y The vertical position in logical-frame pixels.
     * @param inside {@code true} if inside the presented frame.
     */
    void applyMove(int pointer, double x, double y, boolean inside)
    {
        for (int i = 0; i < targets.size(); i++)
        {
            targets.get(i).applyMove(pointer, x, y, inside);
        }
    }

    /**
     * Applies a delivered erasing to the attached states.
     *
     * @param characters The number of characters.
     */
    void applyErased(int characters)
    {
        for (int i = 0; i < targets.size(); i++)
        {
            targets.get(i).getState().erase(characters);
        }
    }

    /**
     * Applies a delivered change of the composed text to the attached states.
     *
     * @param text The text composed, empty if none.
     * @param caret The caret in the text.
     */
    void applyComposed(String text, int caret)
    {
        for (int i = 0; i < targets.size(); i++)
        {
            targets.get(i).applyComposed(text, caret);
        }
    }

    /**
     * Applies a delivered repeat of a held key to the attached states.
     *
     * @param code The input code.
     */
    void applyRepeated(int code)
    {
        for (int i = 0; i < targets.size(); i++)
        {
            targets.get(i).getState().repeat(code);
        }
    }

    /**
     * Applies a delivered command of a text to the attached states.
     *
     * @param rank The rank of its {@link TextEdit}.
     */
    void applyEdited(int rank)
    {
        for (int i = 0; i < targets.size(); i++)
        {
            targets.get(i).getState().edit(EDITS[rank]);
        }
    }

    /**
     * Applies a delivered text pasted to the attached states.
     *
     * @param text The text.
     */
    void applyPasted(String text)
    {
        for (int i = 0; i < targets.size(); i++)
        {
            targets.get(i).getState().paste(text);
        }
    }

    /**
     * Applies a delivered typed character to the attached states.
     *
     * @param codePoint The Unicode code point.
     */
    void applyTyped(int codePoint)
    {
        for (int i = 0; i < targets.size(); i++)
        {
            targets.get(i).getState().type(codePoint);
        }
    }

    /**
     * Applies a delivered pointer exit to the attached states: the last position, flagged outside.
     *
     * @param pointer The pointer index.
     */
    private void applyExit(int pointer)
    {
        for (int i = 0; i < targets.size(); i++)
        {
            targets.get(i).applyExit(pointer);
        }
    }

    /**
     * Attaches to a state alone, detaching from the others first; what the device holds in this state stays held.
     *
     * @param state The state (not {@code null}).
     */
    void attach(InputState state)
    {
        for (int i = targets.size() - 1; i >= 0; i--)
        {
            if (targets.get(i).getState() != state)
            {
                targets.remove(i).leave();
            }
        }
        share(state);
    }

    /**
     * Attaches to a state too, the others kept; does nothing for an attached state.
     *
     * @param state The state (not {@code null}).
     */
    void share(InputState state)
    {
        if (!isAttachedTo(state))
        {
            targets.add(new DeviceTarget(state, index));
        }
    }

    /**
     * Detaches from every state, undoing in each what the device did in it.
     */
    void detach()
    {
        for (int i = targets.size() - 1; i >= 0; i--)
        {
            targets.remove(i).leave();
        }
    }

    /**
     * Detaches from one state, undoing what the device did in it; does nothing for a state not attached.
     *
     * @param state The state, or {@code null}.
     */
    void detach(InputState state)
    {
        final int found = indexOf(state);
        if (found >= 0)
        {
            targets.remove(found).leave();
        }
    }

    /**
     * Releases the held codes in the attached states and sets the axes to {@code 0}, staying attached (focus loss).
     */
    private void releaseAll()
    {
        for (int i = 0; i < targets.size(); i++)
        {
            targets.get(i).releaseAll();
        }
    }

    /**
     * Applies a delivered connection: the device is connected, and the attached states get a connected edge.
     */
    private void connect()
    {
        connected = true;
        for (int i = 0; i < targets.size(); i++)
        {
            targets.get(i).getState().connect(index);
        }
    }

    /**
     * Applies a delivered disconnection: what the device holds is released, its pointers are flagged outside, the
     * device is disconnected, and the attached states get a disconnected edge.
     */
    private void disconnect()
    {
        for (int i = 0; i < targets.size(); i++)
        {
            targets.get(i).leave();
            targets.get(i).getState().disconnect(index);
        }
        connected = false;
    }

    /**
     * Tells whether the device is connected.
     *
     * @return {@code true} if connected.
     */
    boolean isConnected()
    {
        return connected;
    }

    /**
     * Tells whether a state is attached.
     *
     * @return {@code true} if one or more are.
     */
    boolean isAttached()
    {
        return !targets.isEmpty();
    }

    /**
     * Tells whether a given state is attached.
     *
     * @param state The state.
     * @return {@code true} if this state is attached.
     */
    boolean isAttachedTo(InputState state)
    {
        return indexOf(state) >= 0;
    }

    /**
     * Finds an attached state.
     *
     * @param state The state, or {@code null}.
     * @return Its index, {@code -1} if not attached.
     */
    private int indexOf(InputState state)
    {
        int found = -1;
        for (int i = 0; i < targets.size() && found < 0; i++)
        {
            if (targets.get(i).getState() == state)
            {
                found = i;
            }
        }
        return found;
    }
}
