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

import java.util.Objects;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.input.ActionFrame;
import com.b3dgs.lionengine.input.InputState;

/**
 * Records the inputs of a run step by step, to play it again with {@link ReplayPlayback} (REQ-DET-004, ADR-0560).
 *
 * <p>
 * At each update step, after the inputs were advanced and before the world is updated, the game gives the input of each
 * player ({@link #capture(int, InputState)}) and the orders that are not actions
 * ({@link #addCommand(int, byte[], int, int)}: a unit sent to a place, a text typed, the position of the pointer where
 * it matters). After the world was updated, it ends the step ({@link #endStep()}, or {@link #endStep(long)} with the
 * hash of the state, now and then, so that a playback finds the step where it differs). A player not captured keeps the
 * input of its last step.
 * </p>
 *
 * <p>
 * The steps are kept in memory, a few bytes for a step where something changed, and nothing for the others. A recorder
 * of {@value #MAX_BYTES} bytes, hours of play, is full: {@link #isFull()} tells it, the later steps are left out, and
 * the replay holds the run up to there. Nothing is allocated per step but when the array of the steps doubles.
 * </p>
 *
 * <p>
 * Not thread-safe: one thread at a time, usually the runtime thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class ReplayRecorder
{
    /** Largest size of the steps, in bytes. */
    public static final int MAX_BYTES = 15 * 1024 * 1024;
    /** Largest size of a command, in bytes. */
    public static final int MAX_COMMAND_BYTES = 65_536;

    /** The information. */
    private final ReplayInfo info;
    /** The steps written. */
    private final ReplayWriter steps = new ReplayWriter();
    /** The commands of the current step. */
    private final ReplayWriter commands = new ReplayWriter();
    /** The frames of the step before, by player. */
    private final ActionFrame[] before;
    /** The frames of the current step, by player. */
    private final ActionFrame[] now;
    /** The number of steps ended. */
    private int count;
    /** The number of last steps where nothing changed, not written yet. */
    private int quiet;
    /** The number of commands of the current step. */
    private int commandCount;
    /** {@code true} once full. */
    private boolean full;

    /**
     * Creates a recorder at the start of a run.
     *
     * @param info What the run starts with (never {@code null}).
     * @throws IllegalArgumentException If {@code info} is {@code null}.
     */
    public ReplayRecorder(ReplayInfo info)
    {
        this.info = Checks.notNull(info, "Info");
        before = info.createFrames();
        now = info.createFrames();
    }

    /**
     * Records the input of a player in the current step.
     *
     * @param player The index of the player, from {@code 0}.
     * @param state The input, advanced for this step, whose bindings declare the actions of the replay.
     * @throws IllegalArgumentException If the player is out of range, or the state is {@code null} or has other
     *             actions.
     */
    public void capture(int player, InputState state)
    {
        info.checkPlayer(player);
        Checks.notNull(state, "State");
        state.capture(now[player]);
    }

    /**
     * Records the input of a player in the current step, from a frame.
     *
     * @param player The index of the player, from {@code 0}.
     * @param frame The input, copied, of the actions of the replay.
     * @throws IllegalArgumentException If the player is out of range, or the frame is {@code null} or has other
     *             actions.
     */
    public void capture(int player, ActionFrame frame)
    {
        info.checkPlayer(player);
        now[player].copy(frame);
    }

    /**
     * Records a command of a player in the current step, in the format of the game.
     *
     * @param player The index of the player, from {@code 0}.
     * @param data The array that holds the command, copied (never {@code null}).
     * @param offset The index of its first byte.
     * @param length The number of bytes, in {@code [0, }{@value #MAX_COMMAND_BYTES}{@code ]}.
     * @throws IllegalArgumentException If the player or the length is out of range, or {@code data} is {@code null}.
     * @throws IndexOutOfBoundsException If the bytes are not in the array.
     */
    public void addCommand(int player, byte[] data, int offset, int length)
    {
        info.checkPlayer(player);
        Checks.notNull(data, "Data");
        if (length < 0 || length > MAX_COMMAND_BYTES)
        {
            throw new IllegalArgumentException("Command length out of [0, " + MAX_COMMAND_BYTES + "]: " + length);
        }
        Objects.checkFromIndexSize(offset, length, data.length);
        if (!full)
        {
            commands.writeCount(player);
            commands.writeCount(length);
            commands.writeBytes(data, offset, length);
            commandCount++;
        }
    }

    /**
     * Ends the current step.
     */
    public void endStep()
    {
        endStep(0, 0L);
    }

    /**
     * Ends the current step with the hash of the state after it.
     *
     * @param hash The hash, usually from {@link com.b3dgs.lionengine.StateHash}.
     */
    public void endStep(long hash)
    {
        endStep(ReplayFormat.HASH, hash);
    }

    /**
     * Returns the number of steps recorded.
     *
     * @return The steps ended, those left out by a full recorder excepted.
     */
    public int getSteps()
    {
        return count;
    }

    /**
     * Tells whether the recorder is full.
     *
     * @return {@code true} if steps are left out.
     */
    public boolean isFull()
    {
        return full;
    }

    /**
     * Returns the replay of the steps ended until now. The recorder may go on.
     *
     * @return The replay.
     */
    public Replay toReplay()
    {
        final int size = steps.getSize();
        writeQuiet();
        final byte[] body = steps.toArray();
        steps.truncate(size);
        return new Replay(info, count, body);
    }

    /**
     * Ends the current step.
     *
     * @param hashFlag The flag of the hash, {@code 0} without one.
     * @param hash The hash.
     */
    private void endStep(int hashFlag, long hash)
    {
        final int flags = hashFlag
                          | Boolean.compare(hasChanges(), false) * ReplayFormat.INPUTS
                          | Boolean.compare(commandCount > 0, false) * ReplayFormat.COMMANDS;
        if (!full)
        {
            if (flags == 0)
            {
                quiet++;
                count++;
            }
            else
            {
                write(flags, hash);
            }
        }
        commands.truncate(0);
        commandCount = 0;
    }

    /**
     * Writes a step where something changed, or leaves it out and stops when there is no room for it.
     *
     * @param flags The flags, not {@code 0}.
     * @param hash The hash, written if its flag is set.
     */
    private void write(int flags, long hash)
    {
        final int size = steps.getSize();
        writeQuiet();
        steps.writeByte(flags);
        if ((flags & ReplayFormat.INPUTS) != 0)
        {
            for (int i = 0; i < now.length; i++)
            {
                ReplayFormat.writeChanges(steps, before[i], now[i]);
            }
        }
        if ((flags & ReplayFormat.COMMANDS) != 0)
        {
            steps.writeCount(commandCount);
            steps.writeAll(commands);
        }
        if ((flags & ReplayFormat.HASH) != 0)
        {
            steps.writeLong(hash);
        }
        if (steps.getSize() > MAX_BYTES)
        {
            steps.truncate(size);
            full = true;
        }
        else
        {
            quiet = 0;
            count++;
        }
    }

    /**
     * Writes the last steps where nothing changed.
     */
    private void writeQuiet()
    {
        if (quiet > 0)
        {
            steps.writeByte(0);
            steps.writeCount(quiet);
        }
    }

    /**
     * Tells whether the input of a player changed in the current step.
     *
     * @return {@code true} if one did.
     */
    private boolean hasChanges()
    {
        boolean changed = false;
        for (int i = 0; i < now.length && !changed; i++)
        {
            changed = !now[i].equals(before[i]);
        }
        return changed;
    }
}
