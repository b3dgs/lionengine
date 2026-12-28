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
package com.b3dgs.lionengine.input.replay;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.input.ActionFrame;
import com.b3dgs.lionengine.input.InputState;

/**
 * Plays a {@link Replay} step by step in place of the devices (REQ-DET-004, ADR-0560).
 *
 * <p>
 * The game starts the run from {@link ReplayInfo}: its setup, its seed, its step duration. Then at each update step,
 * while {@link #hasNext()}, it calls {@link #next()}, drives the input of each player
 * ({@link #advance(int, InputState)}, in place of {@link InputState#advance()}), applies the commands in their order
 * ({@link #getCommandCount()}), updates the world, and compares the hash of the state where the recording has one
 * ({@link #check(long)}). To go faster it runs several steps per update; to go back it starts again from the beginning.
 * </p>
 *
 * <p>
 * A step without command allocates nothing. Not thread-safe: one thread at a time, usually the runtime thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class ReplayPlayback
{
    /** No step. */
    public static final int NO_STEP = -1;

    /** The replay. */
    private final Replay replay;
    /** The steps left. */
    private final ReplayCursor cursor;
    /** The frames of the current step, by player. */
    private final ActionFrame[] frames;
    /** The players of the commands of the current step. */
    private final List<Integer> commandPlayers = new ArrayList<>();
    /** The commands of the current step. */
    private final List<byte[]> commands = new ArrayList<>();
    /** The current step. */
    private int step = NO_STEP;
    /** The steps left in a row where nothing changes. */
    private int quiet;
    /** The hash recorded at the current step. */
    private long hash;
    /** {@code true} if the current step has a hash. */
    private boolean hashed;
    /** The first step whose hash differed. */
    private int divergence = NO_STEP;

    /**
     * Creates a playback before the first step.
     *
     * @param replay The replay (never {@code null}).
     * @throws IllegalArgumentException If {@code replay} is {@code null}.
     */
    public ReplayPlayback(Replay replay)
    {
        this.replay = Checks.notNull(replay, "Replay");
        cursor = replay.open();
        frames = replay.getInfo().createFrames();
    }

    /**
     * Tells whether a step is left.
     *
     * @return {@code true} if {@link #next()} may be called.
     */
    public boolean hasNext()
    {
        return step + 1 < replay.getSteps();
    }

    /**
     * Goes to the next step.
     *
     * @throws IllegalStateException If no step is left.
     */
    public void next()
    {
        if (!hasNext())
        {
            throw new IllegalStateException("No step left after step " + step);
        }
        step++;
        commandPlayers.clear();
        commands.clear();
        hashed = false;
        if (quiet > 0)
        {
            quiet--;
        }
        else
        {
            read();
        }
    }

    /**
     * Returns the current step.
     *
     * @return The index of the step, from {@code 0}, {@link #NO_STEP} before the first one.
     */
    public int getStep()
    {
        return step;
    }

    /**
     * Drives the input of a player with the current step, as its recording saw it.
     *
     * @param player The index of the player, from {@code 0}.
     * @param state The input to advance, whose bindings declare the actions of the replay.
     * @throws IllegalArgumentException If the player is out of range, or the state is {@code null} or has other
     *             actions.
     */
    public void advance(int player, InputState state)
    {
        Checks.notNull(state, "State");
        state.advance(getFrame(player));
    }

    /**
     * Returns the input of a player at the current step.
     *
     * @param player The index of the player, from {@code 0}.
     * @return The frame, owned by this playback and changed by the next step: read it, do not change it.
     * @throws IllegalArgumentException If the player is out of range.
     */
    public ActionFrame getFrame(int player)
    {
        replay.getInfo().checkPlayer(player);
        return frames[player];
    }

    /**
     * Returns the number of commands of the current step.
     *
     * @return The count.
     */
    public int getCommandCount()
    {
        return commands.size();
    }

    /**
     * Returns the player of a command of the current step.
     *
     * @param index The index of the command, in the order recorded.
     * @return The index of the player.
     * @throws IndexOutOfBoundsException If out of range.
     */
    public int getCommandPlayer(int index)
    {
        return commandPlayers.get(index).intValue();
    }

    /**
     * Returns the bytes of a command of the current step.
     *
     * @param index The index of the command, in the order recorded.
     * @return The bytes, a new array.
     * @throws IndexOutOfBoundsException If out of range.
     */
    public byte[] getCommand(int index)
    {
        return commands.get(index).clone();
    }

    /**
     * Tells whether the current step has the hash of the state after it, to compute it only then.
     *
     * @return {@code true} if {@link #check(long)} compares.
     */
    public boolean hasHash()
    {
        return hashed;
    }

    /**
     * Compares the state after the current step with the one recorded.
     *
     * @param current The hash of the state, computed as the recording did.
     * @return {@code true} if equal, or if this step has no hash.
     */
    public boolean check(long current)
    {
        final boolean same = !hashed || current == hash;
        if (!same && divergence == NO_STEP)
        {
            divergence = step;
        }
        return same;
    }

    /**
     * Returns the first step whose state was not the one recorded: the run differs since the hash before it, because
     * the game or its data changed, or because it draws from something that is not recorded.
     *
     * @return The index of the step, {@link #NO_STEP} if none.
     */
    public int getDivergence()
    {
        return divergence;
    }

    /**
     * Checks that the steps read are all those of the replay.
     *
     * @throws IllegalArgumentException If some are left.
     */
    void checkEnd()
    {
        cursor.check(cursor.isAtEnd() && quiet == 0);
    }

    /**
     * Reads a step.
     *
     * @throws IllegalArgumentException If invalid.
     */
    private void read()
    {
        final int flags = cursor.readByte();
        cursor.check(flags <= (ReplayFormat.INPUTS | ReplayFormat.COMMANDS | ReplayFormat.HASH));
        if (flags == 0)
        {
            quiet = cursor.readCount(Integer.MAX_VALUE) - 1;
            cursor.check(quiet >= 0);
        }
        if ((flags & ReplayFormat.INPUTS) != 0)
        {
            for (int i = 0; i < frames.length; i++)
            {
                ReplayFormat.readChanges(cursor, frames[i]);
            }
        }
        if ((flags & ReplayFormat.COMMANDS) != 0)
        {
            readCommands();
        }
        hashed = (flags & ReplayFormat.HASH) != 0;
        if (hashed)
        {
            hash = cursor.readLong();
        }
    }

    /**
     * Reads the commands of a step.
     *
     * @throws IllegalArgumentException If invalid.
     */
    private void readCommands()
    {
        final int count = cursor.readCount(Integer.MAX_VALUE);
        for (int i = 0; i < count; i++)
        {
            commandPlayers.add(Integer.valueOf(cursor.readCount(frames.length - 1)));
            commands.add(cursor.readBytes(cursor.readCount(ReplayRecorder.MAX_COMMAND_BYTES)));
        }
    }
}
