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
 * REQ-MP-018, ADR-0038 section 6, ADR-0118, ADR-0563).
 *
 * <p>
 * The client tick is set by the tick alignment ({@link TickPacer}): it starts at the first update that applies a
 * snapshot once a round trip is measured, then advances by one per world tick, and may jump; the frames kept from
 * before a start or a jump are not sent. Before the start, the frames drive the state but are not sent. Each message
 * repeats the frames the server has not acknowledged, up to the {@value InputMessage#MAX_FRAMES} newest.
 * </p>
 *
 * <p>
 * An update of two world ticks first runs an extra tick whose frame repeats the held states of the previous frame
 * without edges, then the tick sampled from the source. An update of no world tick captures the source all the same,
 * and its {@code pressed} and {@code released} edges are added to the next frame sampled, so that no press is lost.
 * A replay of the prediction drives the state with the recorded frames ({@link #replay(InputFrame)}). Allocates nothing
 * in steady state; a rebinding of the input source allocates its capture frame again.
 * </p>
 */
final class ClientInput
{
    /** Mask of a tick within the frames sent. */
    private static final int SENT_MASK = InputMessage.MAX_FRAMES - 1;

    /** The layout. */
    private final InputLayout layout;
    /** The frame of the current tick. */
    private final InputFrame frame;
    /** The frame of the previous tick, without source or for an extra tick; the capture of an update without tick. */
    private final InputFrame previous;
    /** The edges captured at the updates that ran no tick, added to the next frame sampled. */
    private final InputFrame skipped;
    /** The frames of the last ticks, by tick modulo {@value InputMessage#MAX_FRAMES}. */
    private final InputFrame[] sent = new InputFrame[InputMessage.MAX_FRAMES];
    /** The view delay of each of these frames. */
    private final int[] sentViews = new int[InputMessage.MAX_FRAMES];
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
    /** The presentation tick the player sees, negative for none. */
    private double view = ClientWorld.NO_SNAPSHOT;
    /** The first tick sent: the tick of the start or of the last jump. */
    private int firstTick;
    /** The tick of the newest frame sampled since the start or the last jump, {@link InputFrame#NO_TICK} if none. */
    private int sampled = InputFrame.NO_TICK;
    /** {@code true} if {@link #skipped} holds edges. */
    private boolean hasSkipped;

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
        skipped = new InputFrame(layout);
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
        hasSkipped = false;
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
     * Tells whether the client tick started.
     *
     * @return {@code true} once started.
     */
    boolean isStarted()
    {
        return tick != InputFrame.NO_TICK;
    }

    /**
     * Returns the client tick.
     *
     * @return The tick of the next frame sampled, or {@link InputFrame#NO_TICK} before the start.
     */
    int getTick()
    {
        return tick;
    }

    /**
     * Starts the client tick, or moves it at a jump: the frames kept are no longer sent, only those from this tick.
     *
     * @param start The tick of the next frame sampled, not negative.
     */
    void restart(int start)
    {
        tick = start;
        firstTick = start;
        sampled = InputFrame.NO_TICK;
    }

    /**
     * Sets the presentation tick the player sees while it makes the next input, sent with the next frames.
     *
     * @param seen The tick at which the proxies are shown, negative before the first snapshot.
     */
    void setView(double seen)
    {
        view = seen;
    }

    /**
     * Samples the frame of the current tick from the source, with the edges of the updates that ran no tick, and drives
     * the state with its decoded form.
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
            capture();
            frame.set(tick, captured);
            if (hasSkipped)
            {
                frame.mergeEdges(skipped);
                hasSkipped = false;
            }
        }
        drive();
    }

    /**
     * Runs the extra tick of an update of two ticks: its frame repeats the held states of the previous frame, without
     * edges, and drives the state.
     */
    void sampleExtra()
    {
        previous.copy(frame);
        frame.hold(previous, tick);
        drive();
    }

    /**
     * Replays a recorded frame: it becomes the frame of the current tick and drives the state, without being kept for
     * sending, the frames to send and the client tick unchanged (ADR-0128). The replay ends on the frame of the last
     * tick run, so that the current frame is the same afterwards.
     *
     * @param recorded The frame of the replayed tick.
     */
    void replay(InputFrame recorded)
    {
        frame.copy(recorded);
        frame.decode(decoded);
        state.advance(decoded);
    }

    /**
     * Captures the source at an update that runs no tick: its edges are kept for the next frame sampled, the state is
     * not driven.
     *
     * @throws IllegalStateException If the source was rebound to bindings lacking an action of the layout.
     */
    void skip()
    {
        if (source != null)
        {
            capture();
            if (!hasSkipped)
            {
                skipped.reset(InputFrame.NO_TICK);
                hasSkipped = true;
            }
            previous.set(InputFrame.NO_TICK, captured);
            skipped.mergeEdges(previous);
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
        if (sampled != InputFrame.NO_TICK)
        {
            final int oldest = Math.max(Math.max(firstTick, frameAck + 1), sampled - SENT_MASK);
            count = Math.max(0, sampled - oldest + 1);
        }
        final int size = layout.getSize();
        final byte[] frames = message.getFrames();
        for (int i = 0; i < count; i++)
        {
            final int slot = (sampled - count + 1 + i) & SENT_MASK;
            sent[slot].writeTo(frames, i * size);
            message.getViews()[i] = sentViews[slot];
        }
        int newest = InputMessage.NONE;
        if (count > 0)
        {
            newest = sampled;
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
     * Captures the source into the capture frame, made again at a rebinding.
     *
     * @throws IllegalStateException If the source was rebound to bindings lacking an action of the layout.
     */
    private void capture()
    {
        final Bindings bindings = source.getBindings();
        if (bindings != sourceBindings)
        {
            checkCovers(bindings, true);
            captured = new ActionFrame(bindings.getActions());
            sourceBindings = bindings;
        }
        source.capture(captured);
    }

    /**
     * Drives the state with the decoded frame of the current tick, and keeps the frame once the tick started.
     */
    private void drive()
    {
        frame.decode(decoded);
        state.advance(decoded);
        if (tick != InputFrame.NO_TICK)
        {
            sent[tick & SENT_MASK].copy(frame);
            sentViews[tick & SENT_MASK] = ViewDelay.encode(tick, view);
            sampled = tick;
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
