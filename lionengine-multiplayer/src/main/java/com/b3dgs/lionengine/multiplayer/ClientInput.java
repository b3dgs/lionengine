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

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionFrame;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.InputState;

/**
 * The input of the local player of a client world: the frame of each client tick, quantized from the input source,
 * the {@link InputState} its decoded frames drive, and the unacknowledged frames sent to the server (REQ-MP-009,
 * ADR-0038 section 6, ADR-0117).
 *
 * <p>
 * The client tick starts at the first update that applies a snapshot once a round trip is measured: the tick of that
 * snapshot, plus one, plus the round trip in ticks rounded up, plus the target input lead of {@value #TARGET_LEAD}
 * ticks, so that a frame reaches
 * the server about {@value #TARGET_LEAD} ticks before its tick runs; it then advances by one at each update (tick
 * alignment, a later batch, corrects it). Before it, the frames drive the state but are not sent. Each message repeats
 * the frames the server has not acknowledged, up to the {@value InputMessage#MAX_FRAMES} newest. Allocates nothing in
 * steady state; a rebinding of the input source allocates its capture frame again.
 * </p>
 */
final class ClientInput
{
    /** The target input lead, in ticks. */
    static final int TARGET_LEAD = 2;

    /** Mask of a tick within the frames sent. */
    private static final int SENT_MASK = InputMessage.MAX_FRAMES - 1;

    /** The layout. */
    private final InputLayout layout;
    /** The frame of the current tick. */
    private final InputFrame frame;
    /** The frame of the previous tick, without source. */
    private final InputFrame previous;
    /** The frames of the last ticks, by tick modulo {@value InputMessage#MAX_FRAMES}. */
    private final InputFrame[] sent = new InputFrame[InputMessage.MAX_FRAMES];
    /** The decoded frame, driving the state. */
    private final ActionFrame decoded;
    /** The state driven by the frames. */
    private final InputState state;
    /** The message sent, reused. */
    private final InputMessage message;
    /** The input source, {@code null} for none. */
    private InputState source;
    /** The bindings of the source the capture frame was made for, {@code null} if none. */
    private Bindings sourceBindings;
    /** The capture frame of the source. */
    private ActionFrame captured;
    /** The current tick, {@link InputFrame#NO_TICK} before the first snapshot. */
    private int tick = InputFrame.NO_TICK;
    /** The first tick. */
    private int firstTick;

    /**
     * Creates the input of a client world.
     *
     * @param layout The layout of the frames.
     */
    ClientInput(InputLayout layout)
    {
        this.layout = layout;
        final Bindings bindings = layout.createBindings();
        frame = new InputFrame(layout);
        previous = new InputFrame(layout);
        for (int i = 0; i < sent.length; i++)
        {
            sent[i] = new InputFrame(layout);
        }
        decoded = new ActionFrame(bindings.getActions());
        state = new InputState(bindings);
        message = new InputMessage(layout);
    }

    /**
     * Sets the input source.
     *
     * @param input The state the game advances from the devices, {@code null} for none (every action down is released,
     *            then every action stays up).
     * @throws IllegalArgumentException If its bindings lack an action of the layout.
     */
    void setSource(InputState input)
    {
        if (input != null)
        {
            checkCovers(input.getBindings(), false);
        }
        source = input;
        sourceBindings = null;
    }

    /**
     * Returns the state driven by the frames.
     *
     * @return The state.
     */
    InputState getState()
    {
        return state;
    }

    /**
     * Returns the frame of the current tick.
     *
     * @return The frame.
     */
    InputFrame getFrame()
    {
        return frame;
    }

    /**
     * Starts the client tick at a snapshot just applied, unless started or no round trip is measured yet.
     *
     * @param snapshotTick The tick of the snapshot just applied.
     * @param roundTrip The round trip, in seconds, {@code 0} if not measured yet.
     * @param stepRate The step rate of the server, in Hz.
     */
    void start(int snapshotTick, double roundTrip, int stepRate)
    {
        if (tick == InputFrame.NO_TICK && roundTrip > 0.0)
        {
            tick = snapshotTick + 1 + (int) Math.ceil(roundTrip * stepRate) + TARGET_LEAD;
            firstTick = tick;
        }
    }

    /**
     * Samples the frame of the current tick from the source and drives the state with its decoded form.
     *
     * @throws IllegalStateException If the source was rebound to bindings lacking an action of the layout.
     */
    void sample()
    {
        if (source == null)
        {
            previous.copy(frame);
            frame.release(previous, tick);
        }
        else
        {
            final Bindings bindings = source.getBindings();
            if (bindings != sourceBindings)
            {
                checkCovers(bindings, true);
                captured = new ActionFrame(bindings.getActions());
                sourceBindings = bindings;
            }
            source.capture(captured);
            frame.set(tick, captured);
        }
        frame.decode(decoded);
        state.advance(decoded);
        if (tick != InputFrame.NO_TICK)
        {
            sent[tick & SENT_MASK].copy(frame);
        }
    }

    /**
     * Fills the message to send: the snapshot acknowledgement and the frames not acknowledged, up to the
     * {@value InputMessage#MAX_FRAMES} newest.
     *
     * @param ack The tick of the newest snapshot applied, or {@link PlayerBaseline#NONE} for a reset.
     * @param frameAck The tick of the newest frame the server took, or {@link PlayerBaseline#NONE}.
     * @return The message.
     */
    InputMessage getMessage(int ack, int frameAck)
    {
        int count = 0;
        if (tick != InputFrame.NO_TICK)
        {
            final int oldest = Math.max(Math.max(firstTick, frameAck + 1), tick - SENT_MASK);
            count = Math.max(0, tick - oldest + 1);
        }
        final int size = layout.getSize();
        final byte[] frames = message.getFrames();
        for (int i = 0; i < count; i++)
        {
            sent[(tick - count + 1 + i) & SENT_MASK].writeTo(frames, i * size);
        }
        int newest = InputMessage.NONE;
        if (count > 0)
        {
            newest = tick;
        }
        return message.set(ack, newest, count);
    }

    /**
     * Advances the client tick, once started.
     */
    void advance()
    {
        if (tick != InputFrame.NO_TICK)
        {
            tick++;
        }
    }

    /**
     * Checks that bindings declare every action of the layout.
     *
     * @param bindings The bindings.
     * @param rebound {@code true} for a rebinding found at an update, {@code false} for the source being set.
     * @throws IllegalArgumentException If an action is lacking, the source being set.
     * @throws IllegalStateException If an action is lacking, at a rebinding.
     */
    private void checkCovers(Bindings bindings, boolean rebound)
    {
        for (final Action action : layout.getActions())
        {
            if (!bindings.contains(action))
            {
                final String text = "Bindings of the input source lack " + action;
                if (rebound)
                {
                    throw new IllegalStateException(text);
                }
                throw new IllegalArgumentException(text);
            }
        }
    }
}
