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

import com.b3dgs.lionengine.input.ActionFrame;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.InputState;

/**
 * The input of one player on the server: the buffer of the frames it sent, the rules that give the frame of each tick,
 * and the {@link InputState} those frames drive (REQ-MP-009, REQ-MP-018, ADR-0038 section 6, ADR-0118, ADR-0563).
 *
 * <p>
 * The buffer holds {@value #BUFFER} ticks: a frame is taken when its tick is newer than every frame taken before;
 * once the tick it is for has run, it is <i>late</i>; up to {@value #BUFFER} ticks after the last tick applied, it is
 * buffered; further ahead, it is dropped and counted (repeats included), and not acknowledged, so that the client sends
 * it again. At each tick the frame of that tick is applied; a missing frame repeats the held states of the previous
 * frame, the newest frame taken for an earlier tick (late ones included), without edges; the {@code pressed} and
 * {@code released} edges of the late frames are added to the next frame applied, so that a press is never lost, at most
 * delayed. A player that leaves gets one last frame releasing every action down. Allocates nothing after its creation.
 * </p>
 *
 * <p>
 * The input lead of the player (REQ-MP-010, ADR-0038 section 7) is measured on the frames it takes: the margin of a
 * frame is its tick less the tick about to run when it is taken ({@code 0} for a frame applied at once, negative for a
 * late one), and the lead reported with a snapshot is the smallest margin among the frames taken since the previous
 * snapshot captured for that player, {@link SnapshotMessage#NO_LEAD} if none was taken.
 * </p>
 *
 * <p>
 * The view of a tick is what the player saw when it made the input applied: the tick of the frame less its view delay.
 * A missing frame keeps the delay of the previous frame; a tick that receives the edges of late frames takes the view
 * of the newest of them, the moment of the late press.
 * </p>
 */
final class PlayerInput
{
    /** Ticks of the buffer. */
    static final int BUFFER = 64;
    /** No tick. */
    static final int NONE = PlayerBaseline.NONE;

    /** Mask of a tick within the buffer. */
    private static final int BUFFER_MASK = BUFFER - 1;

    /** The player id. */
    private final int playerId;
    /** The frames buffered, by tick modulo {@value #BUFFER}. */
    private final InputFrame[] frames = new InputFrame[BUFFER];
    /** The view delay of each frame buffered. */
    private final int[] views = new int[BUFFER];
    /** The newest frame taken for a tick already applied, or the frame applied last: the held states. */
    private final InputFrame held;
    /** The edges of the late frames, to add to the next frame applied. */
    private final InputFrame late;
    /** The frame applied at the current tick. */
    private final InputFrame applied;
    /** The decoded frame, driving the state. */
    private final ActionFrame decoded;
    /** The state driven by the frames. */
    private final InputState state;
    /** The view delay of the frame held. */
    private int heldView = ViewDelay.NONE;
    /** The tick the player saw at the newest late frame. */
    private double lateView = ServerWorld.NO_VIEW;
    /** The tick the player saw at the input applied, {@link ServerWorld#NO_VIEW} if unknown. */
    private double view = ServerWorld.NO_VIEW;
    /** The tick of the newest frame taken, {@link #NONE} if none. */
    private int newest = NONE;
    /** The tick of the first frame taken, {@link #NONE} if none. */
    private int first = NONE;
    /** The frames missing at their tick, from the tick of the first frame taken. */
    private int missing;
    /** The frames taken after their tick. */
    private int lateCount;
    /** The frames dropped because too far ahead, repeats included. */
    private int dropped;
    /** The smallest margin of the frames taken since the lead was taken, {@link SnapshotMessage#NO_LEAD} if none. */
    private int lead = SnapshotMessage.NO_LEAD;
    /** {@code true} if {@link #late} holds edges. */
    private boolean hasLate;
    /** {@code true} once the player left and its release was applied. */
    private boolean released;

    /**
     * Creates the input of a player, every action up.
     *
     * @param playerId The player id.
     * @param layout The layout of the frames.
     * @param bindings The bindings of the state: the actions of the layout, without codes.
     */
    PlayerInput(int playerId, InputLayout layout, Bindings bindings)
    {
        this.playerId = playerId;
        for (int i = 0; i < BUFFER; i++)
        {
            frames[i] = new InputFrame(layout);
        }
        held = new InputFrame(layout);
        late = new InputFrame(layout);
        applied = new InputFrame(layout);
        decoded = new ActionFrame(bindings.getActions());
        state = new InputState(bindings);
    }

    /**
     * Returns the player id.
     *
     * @return The player id.
     */
    int getPlayerId()
    {
        return playerId;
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
     * Returns the frame applied at the current tick.
     *
     * @return The frame, at rest with {@link InputFrame#NO_TICK} before the first tick applied.
     */
    InputFrame getApplied()
    {
        return applied;
    }

    /**
     * Returns the tick the player saw when it made the input applied at the current tick.
     *
     * @return The tick, fractional, as the client told it, or {@link ServerWorld#NO_VIEW} if unknown.
     */
    double getView()
    {
        return view;
    }

    /**
     * Returns the tick of the newest frame taken: the acknowledgement of the frames.
     *
     * @return The tick, or {@link #NONE} if none.
     */
    int getNewest()
    {
        return newest;
    }

    /**
     * Takes the input lead measured since the previous call, and starts a new measure.
     *
     * @return The smallest margin of the frames taken since the previous call (frame tick less the tick about to run
     *         when taken), or {@link SnapshotMessage#NO_LEAD} if none was taken.
     */
    int takeLead()
    {
        final int taken = lead;
        lead = SnapshotMessage.NO_LEAD;
        return taken;
    }

    /**
     * Returns the frames missing at their tick, from the tick of the first frame taken.
     *
     * @return The count.
     */
    int getMissing()
    {
        return missing;
    }

    /**
     * Returns the frames taken after their tick.
     *
     * @return The count.
     */
    int getLate()
    {
        return lateCount;
    }

    /**
     * Returns the frames dropped because too far ahead.
     *
     * @return The count, repeats included.
     */
    int getDropped()
    {
        return dropped;
    }

    /**
     * Tells whether the player left and its release was applied.
     *
     * @return {@code true} once released.
     */
    boolean isReleased()
    {
        return released;
    }

    /**
     * Takes the frames of a message.
     *
     * @param message The message, its frames of consecutive ticks ending at its newest tick.
     * @param tick The tick about to run.
     */
    void take(InputMessage message, int tick)
    {
        final int count = message.getCount();
        final int size = message.getFrameSize();
        final byte[] bytes = message.getFrames();
        final int oldest = message.getNewest() - count + 1;
        boolean ahead = false;
        for (int i = 0; i < count && !ahead; i++)
        {
            final int frameTick = oldest + i;
            if (frameTick > newest)
            {
                ahead = frameTick - tick >= BUFFER;
                if (ahead)
                {
                    dropped += count - i;
                }
                else
                {
                    takeFrame(frameTick, tick, bytes, i * size);
                    takeView(frameTick, tick, message.getViews()[i]);
                }
            }
        }
    }

    /**
     * Applies the frame of a tick to the state, by the missing and late rules.
     *
     * @param tick The tick.
     */
    void apply(int tick)
    {
        final InputFrame frame = frames[tick & BUFFER_MASK];
        if (frame.getTick() == tick)
        {
            applied.copy(frame);
            held.copy(frame);
            heldView = views[tick & BUFFER_MASK];
        }
        else
        {
            applied.hold(held, tick);
            if (first != NONE && tick >= first)
            {
                missing++;
            }
        }
        view = viewOf(tick, heldView);
        if (hasLate)
        {
            view = lateView;
            applied.mergeEdges(late);
            late.reset(InputFrame.NO_TICK);
            hasLate = false;
        }
        drive();
    }

    /**
     * Applies the release of the player that left: every action down is released, every value is {@code 0}.
     *
     * @param tick The tick.
     */
    void release(int tick)
    {
        held.copy(applied);
        applied.release(held, tick);
        drive();
        released = true;
    }

    /**
     * Takes one frame newer than every frame taken.
     *
     * @param frameTick The tick of the frame.
     * @param tick The tick about to run.
     * @param bytes The bytes of the frames.
     * @param offset The index of the first byte of the frame.
     */
    private void takeFrame(int frameTick, int tick, byte[] bytes, int offset)
    {
        if (frameTick < tick)
        {
            late.mergeEdges(bytes, offset);
            held.load(frameTick, bytes, offset);
            hasLate = true;
            lateCount++;
        }
        else
        {
            frames[frameTick & BUFFER_MASK].load(frameTick, bytes, offset);
        }
        if (first == NONE)
        {
            first = frameTick;
        }
        newest = frameTick;
        final int margin = frameTick - tick;
        if (lead == SnapshotMessage.NO_LEAD || margin < lead)
        {
            lead = margin;
        }
    }

    /**
     * Takes the view of the frame taken last.
     *
     * @param frameTick The tick of the frame.
     * @param tick The tick about to run.
     * @param delay Its view delay.
     */
    private void takeView(int frameTick, int tick, int delay)
    {
        if (frameTick < tick)
        {
            heldView = delay;
            lateView = viewOf(frameTick, delay);
        }
        else
        {
            views[frameTick & BUFFER_MASK] = delay;
        }
    }

    /**
     * Returns the tick a player saw at a frame.
     *
     * @param frameTick The tick of the frame.
     * @param delay Its view delay.
     * @return The tick, {@link ServerWorld#NO_VIEW} if unknown.
     */
    private static double viewOf(int frameTick, int delay)
    {
        double seen = ServerWorld.NO_VIEW;
        if (delay != ViewDelay.NONE)
        {
            seen = Math.max(0.0, frameTick - ViewDelay.decode(delay));
        }
        return seen;
    }

    /**
     * Drives the state with the frame applied.
     */
    private void drive()
    {
        applied.decode(decoded);
        state.advance(decoded);
    }
}
