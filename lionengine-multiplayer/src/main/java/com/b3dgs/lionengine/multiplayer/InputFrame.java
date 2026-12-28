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
import java.util.Objects;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionFrame;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * The input of one player for one tick, quantized as it travels from a client to the server: for each digital action
 * whether it is down, was pressed and was released, for each analog action a signed 16-bit value (REQ-MP-009, ADR-0035,
 * ADR-0038 section 6, ADR-0118).
 *
 * <p>
 * A frame declares the input action layout of the {@link ReplicationSchema} ({@link ReplicationSchema#getActions()}).
 * {@link #set(int, ActionFrame)} quantizes the action states of a step: an analog value {@code v} becomes
 * {@code q = rint(v * 32767)} ({@link #quantize(double)}, sticks in {@code [-1, 1]}, triggers in {@code [0, 1]}), read
 * back as {@code q / 32767.0} ({@link #getValue(Action)}); {@link #decode(ActionFrame)} writes the decoded states into
 * an {@link ActionFrame}, which drives an {@code InputState} with {@code advance(ActionFrame)}. A client simulates with
 * the decoded frame it sends, never with the raw device values, so that the server and the client see the same input.
 * </p>
 *
 * <p>
 * On the wire a frame takes {@link #getSize()} bytes: 3 bits per digital action in layout order, padded to a whole
 * byte, then 2 bytes per analog action. {@link ClientWorld#getFrame()} gives the frame a client sends for its current
 * tick and {@link ServerWorld#frameOf(int)} the frame the server applied to a player at its current tick; those are
 * views owned by their world, read only. A frame starts at {@link #NO_TICK} with every action up and every value at
 * {@code 0}. Mutable and reused: allocates nothing after its creation. Not thread-safe: one thread at a time, usually
 * the runtime thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class InputFrame
{
    /** The tick of a frame not stamped yet. */
    public static final int NO_TICK = -1;
    /** The scale of the quantization: {@code 1.0} is {@code 32767}. */
    public static final int SCALE = 32_767;
    /** Name of the argument in the message of a check. */
    private static final String ACTION_FRAME_NAME = "Action frame";

    /**
     * Quantizes an analog value: {@code rint(value * 32767)}, rounding half to even, so that {@code -v} gives
     * {@code -q}.
     *
     * @param value The value, in {@code [-1, 1]}.
     * @return The quantized value, in {@code [-32767, 32767]}.
     * @throws IllegalArgumentException If the value is out of {@code [-1, 1]} or not a number.
     */
    public static int quantize(double value)
    {
        if (!(value >= -1.0 && value <= 1.0))
        {
            throw new IllegalArgumentException("Value out of [-1, 1]: " + value);
        }
        return (int) Math.rint(value * SCALE);
    }

    /**
     * Returns the analog value of a quantized value: {@code q / 32767.0}. {@code quantize(dequantize(q))} is
     * {@code q}.
     *
     * @param quantized The quantized value, in {@code [-32767, 32767]}.
     * @return The value, in {@code [-1, 1]}.
     * @throws IllegalArgumentException If the quantized value is out of range.
     */
    static double dequantize(int quantized)
    {
        if (quantized < -SCALE || quantized > SCALE)
        {
            throw new IllegalArgumentException("Quantized value out of [-32767, 32767]: " + quantized);
        }
        return quantized / (double) SCALE;
    }

    /** The layout. */
    private final InputLayout layout;
    /** The bytes, as on the wire. */
    private final byte[] bytes;
    /** The bytes being quantized, copied into {@link #bytes} once complete. */
    private final byte[] scratch;
    /** The tick. */
    private int tick = NO_TICK;

    /**
     * Creates a frame of an input action layout, every action up and every value at {@code 0}.
     *
     * @param actions The actions, usually {@link ReplicationSchema#getActions()} (never {@code null}, no {@code null}
     *            element, distinct ids and names, at most {@value ReplicationSchema#MAX_DIGITAL_ACTIONS} digital and
     *            {@value ReplicationSchema#MAX_ANALOG_ACTIONS} analog); the list is copied.
     * @throws IllegalArgumentException If the list is invalid.
     */
    public InputFrame(List<Action> actions)
    {
        this(new InputLayout(actions));
    }

    /**
     * Creates a frame of a layout, every action up and every value at {@code 0}.
     *
     * @param layout The layout, shared.
     */
    InputFrame(InputLayout layout)
    {
        this.layout = layout;
        bytes = new byte[layout.getSize()];
        scratch = new byte[layout.getSize()];
    }

    /**
     * Returns the actions of the frame.
     *
     * @return The actions, in layout order, unmodifiable.
     */
    public List<Action> getActions()
    {
        return layout.getActions();
    }

    /**
     * Returns the tick of the frame.
     *
     * @return The tick, or {@link #NO_TICK} if not stamped.
     */
    public int getTick()
    {
        return tick;
    }

    /**
     * Returns the size of the frame on the wire.
     *
     * @return The bytes: {@code ceil(3 * digital / 8) + 2 * analog}.
     */
    public int getSize()
    {
        return bytes.length;
    }

    /**
     * Quantizes the action states of a step into this frame: for each action of the layout, its states or its value
     * in the action frame.
     *
     * @param frameTick The tick of the frame, not below {@link #NO_TICK}.
     * @param frame An action frame declaring every action of the layout (it may declare more), usually filled by
     *            {@code InputState.capture(ActionFrame)}.
     * @throws IllegalArgumentException If the tick is below {@link #NO_TICK}, the frame is {@code null} or lacks an
     *             action of the layout; this frame is then unchanged.
     */
    public void set(int frameTick, ActionFrame frame)
    {
        checkTick(frameTick);
        Checks.notNull(frame, ACTION_FRAME_NAME);
        Arrays.fill(scratch, (byte) 0);
        for (int i = 0; i < layout.getDigitalCount(); i++)
        {
            final Action action = layout.getDigital(i);
            if (frame.isDown(action))
            {
                InputLayout.setBit(scratch, i, InputLayout.DOWN);
            }
            if (frame.wasPressed(action))
            {
                InputLayout.setBit(scratch, i, InputLayout.PRESSED);
            }
            if (frame.wasReleased(action))
            {
                InputLayout.setBit(scratch, i, InputLayout.RELEASED);
            }
        }
        for (int i = 0; i < layout.getAnalogCount(); i++)
        {
            layout.writeAnalog(scratch, i, quantize(frame.getValue(layout.getAnalog(i))));
        }
        System.arraycopy(scratch, 0, bytes, 0, bytes.length);
        tick = frameTick;
    }

    /**
     * Writes the decoded states into an action frame: for each action of the layout, its states, or its value
     * {@code q / 32767.0}; the other actions of the action frame are unchanged.
     *
     * @param frame An action frame declaring every action of the layout (it may declare more).
     * @throws IllegalArgumentException If the frame is {@code null} or lacks an action of the layout; it is then
     *             unchanged.
     */
    public void decode(ActionFrame frame)
    {
        Checks.notNull(frame, ACTION_FRAME_NAME);
        for (int i = 0; i < layout.getDigitalCount(); i++)
        {
            frame.isDown(layout.getDigital(i));
        }
        for (int i = 0; i < layout.getAnalogCount(); i++)
        {
            frame.getValue(layout.getAnalog(i));
        }
        for (int i = 0; i < layout.getDigitalCount(); i++)
        {
            frame.setDigital(layout.getDigital(i),
                             InputLayout.isSet(bytes, 0, i, InputLayout.DOWN),
                             InputLayout.isSet(bytes, 0, i, InputLayout.PRESSED),
                             InputLayout.isSet(bytes, 0, i, InputLayout.RELEASED));
        }
        for (int i = 0; i < layout.getAnalogCount(); i++)
        {
            frame.setValue(layout.getAnalog(i), layout.readAnalog(bytes, 0, i) / (double) SCALE);
        }
    }

    /**
     * Copies the tick, states and values of another frame of the same actions.
     *
     * @param other The frame to copy (never {@code null}).
     * @throws IllegalArgumentException If {@code other} is {@code null} or declares other actions.
     */
    public void copy(InputFrame other)
    {
        checkSame(other);
        System.arraycopy(other.bytes, 0, bytes, 0, bytes.length);
        tick = other.tick;
    }

    /**
     * Checks whether a digital action is down.
     *
     * @param action A digital action of the frame.
     * @return {@code true} if down.
     * @throws IllegalArgumentException If the action is {@code null}, not declared by the frame, or not digital.
     */
    public boolean isDown(Action action)
    {
        return InputLayout.isSet(bytes, 0, layout.slotOf(action, ActionKind.DIGITAL), InputLayout.DOWN);
    }

    /**
     * Checks whether a digital action was pressed.
     *
     * @param action A digital action of the frame.
     * @return {@code true} if pressed in the tick of the frame.
     * @throws IllegalArgumentException If the action is {@code null}, not declared by the frame, or not digital.
     */
    public boolean wasPressed(Action action)
    {
        return InputLayout.isSet(bytes, 0, layout.slotOf(action, ActionKind.DIGITAL), InputLayout.PRESSED);
    }

    /**
     * Checks whether a digital action was released.
     *
     * @param action A digital action of the frame.
     * @return {@code true} if released in the tick of the frame.
     * @throws IllegalArgumentException If the action is {@code null}, not declared by the frame, or not digital.
     */
    public boolean wasReleased(Action action)
    {
        return InputLayout.isSet(bytes, 0, layout.slotOf(action, ActionKind.DIGITAL), InputLayout.RELEASED);
    }

    /**
     * Returns the quantized value of an analog action.
     *
     * @param action An analog action of the frame.
     * @return The quantized value, in {@code [-32767, 32767]}.
     * @throws IllegalArgumentException If the action is {@code null}, not declared by the frame, or not analog.
     */
    int getQuantized(Action action)
    {
        return layout.readAnalog(bytes, 0, layout.slotOf(action, ActionKind.ANALOG));
    }

    /**
     * Returns the decoded value of an analog action.
     *
     * @param action An analog action of the frame.
     * @return The value {@code q / 32767.0}, in {@code [-1, 1]}.
     * @throws IllegalArgumentException If the action is {@code null}, not declared by the frame, or not analog.
     */
    public double getValue(Action action)
    {
        return getQuantized(action) / (double) SCALE;
    }

    /**
     * Returns the layout.
     *
     * @return The layout.
     */
    InputLayout getLayout()
    {
        return layout;
    }

    /**
     * Sets every action up and every value to {@code 0}.
     *
     * @param frameTick The tick of the frame.
     */
    void reset(int frameTick)
    {
        Arrays.fill(bytes, (byte) 0);
        tick = frameTick;
    }

    /**
     * Takes the bytes of a frame received.
     *
     * @param frameTick The tick of the frame.
     * @param from The bytes.
     * @param offset The index of the first byte of the frame, valid for the layout.
     */
    void load(int frameTick, byte[] from, int offset)
    {
        System.arraycopy(from, offset, bytes, 0, bytes.length);
        tick = frameTick;
    }

    /**
     * Writes the bytes of the frame.
     *
     * @param into The bytes receiving them.
     * @param offset The index of the first byte, {@link #getSize()} bytes available.
     */
    void writeTo(byte[] into, int offset)
    {
        System.arraycopy(bytes, 0, into, offset, bytes.length);
    }

    /**
     * Sets this frame to the held states of another frame: its {@code down} bits and analog values, without edges.
     *
     * @param held The frame whose held states are repeated.
     * @param frameTick The tick of this frame.
     */
    void hold(InputFrame held, int frameTick)
    {
        final int digitalBytes = layout.getDigitalBytes();
        for (int i = 0; i < digitalBytes; i++)
        {
            bytes[i] = (byte) (held.bytes[i] & layout.getDownMask(i));
        }
        System.arraycopy(held.bytes, digitalBytes, bytes, digitalBytes, bytes.length - digitalBytes);
        tick = frameTick;
    }

    /**
     * Adds the {@code pressed} and {@code released} edges of the bytes of a frame to this frame.
     *
     * @param from The bytes.
     * @param offset The index of the first byte of the frame.
     */
    void mergeEdges(byte[] from, int offset)
    {
        for (int i = 0; i < layout.getDigitalBytes(); i++)
        {
            bytes[i] |= (byte) (from[offset + i] & layout.getEdgeMask(i));
        }
    }

    /**
     * Adds the {@code pressed} and {@code released} edges of another frame to this frame, so that a press of a frame
     * that is not applied is not lost.
     *
     * @param edges A frame of the same actions (never {@code null}).
     * @throws IllegalArgumentException If {@code edges} is {@code null} or declares other actions.
     */
    public void mergeEdges(InputFrame edges)
    {
        checkSame(edges);
        mergeEdges(edges.bytes, 0);
    }

    /**
     * Sets this frame to the release of another: every action down there is released here, every value is
     * {@code 0}.
     *
     * @param previous The frame applied before, of the same actions, another object than this one.
     * @param frameTick The tick of this frame, {@link #NO_TICK} or from {@code 0}.
     * @throws IllegalArgumentException If {@code previous} is {@code null}, this frame, or declares other actions, or
     *             if the tick is invalid.
     */
    public void release(InputFrame previous, int frameTick)
    {
        checkTick(frameTick);
        checkSame(previous);
        if (previous == this)
        {
            throw new IllegalArgumentException("Release of the frame itself");
        }
        Arrays.fill(bytes, (byte) 0);
        for (int i = 0; i < layout.getDigitalCount(); i++)
        {
            if (InputLayout.isSet(previous.bytes, 0, i, InputLayout.DOWN))
            {
                InputLayout.setBit(bytes, i, InputLayout.RELEASED);
            }
        }
        tick = frameTick;
    }

    /**
     * Writes the states and the values in a message: {@link #getSize()} bytes, without the tick.
     *
     * @param writer The writer of the message (never {@code null}).
     */
    public void write(NetWriter writer)
    {
        writer.writeBytes(bytes, 0, bytes.length);
    }

    /**
     * Reads the states and the values {@link #write(NetWriter)} wrote. When they are missing or invalid, this frame is
     * unchanged and the reader fails ({@link NetReader#hasFailed()}).
     *
     * @param frameTick The tick of the frame, {@link #NO_TICK} or from {@code 0}.
     * @param reader The reader of the message (never {@code null}).
     * @throws IllegalArgumentException If the tick is invalid.
     */
    public void read(int frameTick, NetReader reader)
    {
        checkTick(frameTick);
        reader.readBytes(scratch, 0, scratch.length);
        if (!reader.hasFailed())
        {
            if (layout.isValid(scratch, 0))
            {
                load(frameTick, scratch, 0);
            }
            else
            {
                reader.fail();
            }
        }
    }

    /**
     * Checks that a frame has the actions of this one.
     *
     * @param other The frame.
     * @throws IllegalArgumentException If {@code null} or of other actions.
     */
    private void checkSame(InputFrame other)
    {
        if (other == null || !layout.equals(other.layout))
        {
            throw new IllegalArgumentException("Frame of other actions: " + other);
        }
    }

    /**
     * Checks a tick.
     *
     * @param frameTick The tick.
     * @throws IllegalArgumentException If below {@link #NO_TICK}.
     */
    private static void checkTick(int frameTick)
    {
        if (frameTick < NO_TICK)
        {
            throw new IllegalArgumentException("Tick below " + NO_TICK + ": " + frameTick);
        }
    }

    @Override
    public boolean equals(Object object)
    {
        return this == object
               || object instanceof final InputFrame other
                  && tick == other.tick
                  && layout.equals(other.layout)
                  && Arrays.equals(bytes, other.bytes);
    }

    @Override
    public int hashCode()
    {
        return Objects.hash(Integer.valueOf(tick), Integer.valueOf(Arrays.hashCode(bytes)));
    }

    @Override
    public String toString()
    {
        return "InputFrame[tick=" + tick + ", " + layout.getActions() + "]";
    }
}
