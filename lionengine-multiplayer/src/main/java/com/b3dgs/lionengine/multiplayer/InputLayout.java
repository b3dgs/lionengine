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
package com.b3dgs.lionengine.multiplayer;

import java.util.Arrays;
import java.util.List;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;

/**
 * The layout of the input frames of a list of actions: where each action is in the bytes of a frame, and the masks of
 * the state bits (REQ-MP-009, ADR-0038 section 6, ADR-0117).
 *
 * <p>
 * Bytes of a frame: the digital actions in layout order, 3 bits each ({@code down}, {@code pressed}, {@code released}
 * at bits {@code 3i}, {@code 3i + 1} and {@code 3i + 2} of the bit string, bit {@code k} being bit {@code k mod 8} of
 * byte {@code k / 8}), padded with zero bits to a whole byte; then the analog actions in layout order, each a signed
 * 16-bit value {@code q} in {@code [-32767, 32767]}, high byte first. Immutable, shared by the frames of a layout.
 * </p>
 */
final class InputLayout
{
    /** Bit of {@code down} within the 3 bits of a digital action. */
    static final int DOWN = 0;
    /** Bit of {@code pressed} within the 3 bits of a digital action. */
    static final int PRESSED = 1;
    /** Bit of {@code released} within the 3 bits of a digital action. */
    static final int RELEASED = 2;
    /** Bits of a digital action. */
    static final int DIGITAL_BITS = 3;
    /** Bytes of an analog action. */
    static final int ANALOG_BYTES = 2;

    /** Bits of a byte. */
    private static final int BYTE_BITS = 8;
    /** Mask of the bits of a byte. */
    private static final int BYTE_MASK = 0xFF;
    /** Shift from a bit index to its byte. */
    private static final int BYTE_SHIFT = 3;
    /** Mask of a bit index within its byte. */
    private static final int BIT_MASK = 7;
    /** No slot. */
    private static final int NONE = -1;

    /**
     * Checks a list of actions: no {@code null}, distinct ids and names, at most
     * {@value ReplicationSchema#MAX_DIGITAL_ACTIONS} digital and {@value ReplicationSchema#MAX_ANALOG_ACTIONS} analog.
     *
     * @param actions The actions.
     * @throws IllegalArgumentException If the list is invalid.
     */
    static void check(List<Action> actions)
    {
        if (actions == null)
        {
            throw new IllegalArgumentException("Action list is null");
        }
        int digital = 0;
        int analog = 0;
        for (int i = 0; i < actions.size(); i++)
        {
            final Action action = actions.get(i);
            checkAction(actions, i, action);
            if (action.kind() == ActionKind.DIGITAL)
            {
                digital++;
            }
            else
            {
                analog++;
            }
        }
        if (digital > ReplicationSchema.MAX_DIGITAL_ACTIONS || analog > ReplicationSchema.MAX_ANALOG_ACTIONS)
        {
            throw new IllegalArgumentException("Too many actions: " + digital + " digital, " + analog + " analog");
        }
    }

    /**
     * Checks an action of a layout against those before it.
     *
     * @param actions The layout.
     * @param index The index of the action.
     * @param action The action.
     * @throws IllegalArgumentException If the action is {@code null} or has the id or the name of an earlier action.
     */
    private static void checkAction(List<Action> actions, int index, Action action)
    {
        if (action == null)
        {
            throw new IllegalArgumentException("Missing action at index " + index);
        }
        for (int i = 0; i < index; i++)
        {
            final Action other = actions.get(i);
            if (other.id() == action.id() || other.name().equals(action.name()))
            {
                throw new IllegalArgumentException("Action id or name given twice: " + action);
            }
        }
    }

    /** The actions, in layout order. */
    private final List<Action> actions;
    /** The digital actions, in layout order. */
    private final Action[] digital;
    /** The analog actions, in layout order. */
    private final Action[] analog;
    /** The actions by id, {@code null} for an id not declared. */
    private final Action[] byId;
    /** The index of each action among those of its kind, by action id, {@link #NONE} if not declared. */
    private final int[] slots;
    /** The bytes of the digital actions. */
    private final int digitalBytes;
    /** The bytes of a frame. */
    private final int size;
    /** The {@code down} bits of the digital bytes. */
    private final byte[] downMask;
    /** The {@code pressed} and {@code released} bits of the digital bytes. */
    private final byte[] edgeMask;

    /**
     * Creates the layout of a list of actions.
     *
     * @param actions The actions (never {@code null}), checked by {@link #check(List)}.
     * @throws IllegalArgumentException If the list is invalid.
     */
    InputLayout(List<Action> actions)
    {
        check(actions);
        this.actions = List.copyOf(actions);
        int limit = 0;
        int digitalCount = 0;
        for (final Action action : this.actions)
        {
            limit = Math.max(limit, action.id() + 1);
            if (action.kind() == ActionKind.DIGITAL)
            {
                digitalCount++;
            }
        }
        digital = new Action[digitalCount];
        analog = new Action[this.actions.size() - digitalCount];
        byId = new Action[limit];
        slots = new int[limit];
        Arrays.fill(slots, NONE);
        index();
        digitalBytes = (digitalCount * DIGITAL_BITS + BIT_MASK) >>> BYTE_SHIFT;
        size = digitalBytes + analog.length * ANALOG_BYTES;
        downMask = new byte[digitalBytes];
        edgeMask = new byte[digitalBytes];
        for (int i = 0; i < digitalCount; i++)
        {
            setBit(downMask, i, DOWN);
            setBit(edgeMask, i, PRESSED);
            setBit(edgeMask, i, RELEASED);
        }
    }

    /**
     * Sets a state bit of a digital action.
     *
     * @param bytes The bytes of a frame.
     * @param index The index of the digital action.
     * @param bit The state bit, {@link #DOWN}, {@link #PRESSED} or {@link #RELEASED}.
     */
    static void setBit(byte[] bytes, int index, int bit)
    {
        final int position = index * DIGITAL_BITS + bit;
        bytes[position >>> BYTE_SHIFT] |= (byte) (1 << (position & BIT_MASK));
    }

    /**
     * Reads a state bit of a digital action.
     *
     * @param bytes The bytes of a frame.
     * @param offset The index of the first byte of the frame.
     * @param index The index of the digital action.
     * @param bit The state bit.
     * @return {@code true} if set.
     */
    static boolean isSet(byte[] bytes, int offset, int index, int bit)
    {
        final int position = index * DIGITAL_BITS + bit;
        return (bytes[offset + (position >>> BYTE_SHIFT)] & BYTE_MASK & 1 << (position & BIT_MASK)) != 0;
    }

    /**
     * Returns the actions.
     *
     * @return The actions, in layout order, unmodifiable.
     */
    List<Action> getActions()
    {
        return actions;
    }

    /**
     * Indexes the actions by id and by kind.
     */
    private void index()
    {
        int d = 0;
        int a = 0;
        for (final Action action : actions)
        {
            byId[action.id()] = action;
            if (action.kind() == ActionKind.DIGITAL)
            {
                slots[action.id()] = d;
                digital[d] = action;
                d++;
            }
            else
            {
                slots[action.id()] = a;
                analog[a] = action;
                a++;
            }
        }
    }

    /**
     * Creates the bindings of the input states driven by frames: the actions of the layout, without codes.
     *
     * @return The bindings.
     */
    Bindings createBindings()
    {
        final BindingsBuilder builder = new BindingsBuilder();
        for (int i = 0; i < actions.size(); i++)
        {
            builder.declare(actions.get(i));
        }
        return builder.build();
    }

    /**
     * Returns the number of digital actions.
     *
     * @return The count.
     */
    int getDigitalCount()
    {
        return digital.length;
    }

    /**
     * Returns a digital action.
     *
     * @param index The index, in {@code [0, getDigitalCount())}.
     * @return The action.
     */
    Action getDigital(int index)
    {
        return digital[index];
    }

    /**
     * Returns the number of analog actions.
     *
     * @return The count.
     */
    int getAnalogCount()
    {
        return analog.length;
    }

    /**
     * Returns an analog action.
     *
     * @param index The index, in {@code [0, getAnalogCount())}.
     * @return The action.
     */
    Action getAnalog(int index)
    {
        return analog[index];
    }

    /**
     * Returns the bytes of the digital actions.
     *
     * @return The bytes, before the analog values.
     */
    int getDigitalBytes()
    {
        return digitalBytes;
    }

    /**
     * Returns the bytes of a frame.
     *
     * @return The size.
     */
    int getSize()
    {
        return size;
    }

    /**
     * Returns the {@code down} bits of the digital bytes.
     *
     * @param index The byte index, in {@code [0, getDigitalBytes())}.
     * @return The mask.
     */
    byte getDownMask(int index)
    {
        return downMask[index];
    }

    /**
     * Returns the edge bits of the digital bytes.
     *
     * @param index The byte index, in {@code [0, getDigitalBytes())}.
     * @return The mask.
     */
    byte getEdgeMask(int index)
    {
        return edgeMask[index];
    }

    /**
     * Returns the index of an action among those of a kind.
     *
     * @param action The action.
     * @param kind The expected kind.
     * @return The index.
     * @throws IllegalArgumentException If the action is {@code null}, not declared by the layout, or of another kind.
     */
    int slotOf(Action action, ActionKind kind)
    {
        if (action == null || action.id() >= byId.length || !action.equals(byId[action.id()]))
        {
            throw new IllegalArgumentException("Action not declared by the frame: " + action);
        }
        if (action.kind() != kind)
        {
            throw new IllegalArgumentException("Action not " + kind + ": " + action);
        }
        return slots[action.id()];
    }

    /**
     * Tells whether the bytes of a frame are valid: zero padding bits, and no analog value of {@code -32768}.
     *
     * @param bytes The bytes.
     * @param offset The index of the first byte of the frame, {@link #getSize()} bytes available.
     * @return {@code true} if valid.
     */
    boolean isValid(byte[] bytes, int offset)
    {
        boolean valid = true;
        final int used = digital.length * DIGITAL_BITS;
        for (int bit = used; valid && bit < digitalBytes << BYTE_SHIFT; bit++)
        {
            valid = (bytes[offset + (bit >>> BYTE_SHIFT)] & BYTE_MASK & 1 << (bit & BIT_MASK)) == 0;
        }
        for (int i = 0; valid && i < analog.length; i++)
        {
            valid = readAnalog(bytes, offset, i) != Short.MIN_VALUE;
        }
        return valid;
    }

    /**
     * Reads an analog value.
     *
     * @param bytes The bytes.
     * @param offset The index of the first byte of the frame.
     * @param index The index of the analog action.
     * @return The quantized value.
     */
    int readAnalog(byte[] bytes, int offset, int index)
    {
        final int at = offset + digitalBytes + index * ANALOG_BYTES;
        return (short) ((bytes[at] & BYTE_MASK) << BYTE_BITS | bytes[at + 1] & BYTE_MASK);
    }

    /**
     * Writes an analog value.
     *
     * @param bytes The bytes.
     * @param index The index of the analog action.
     * @param value The quantized value.
     */
    void writeAnalog(byte[] bytes, int index, int value)
    {
        final int at = digitalBytes + index * ANALOG_BYTES;
        bytes[at] = (byte) (value >> BYTE_BITS);
        bytes[at + 1] = (byte) value;
    }

    @Override
    public boolean equals(Object object)
    {
        return this == object || object instanceof final InputLayout other && actions.equals(other.actions);
    }

    @Override
    public int hashCode()
    {
        return actions.hashCode();
    }
}
