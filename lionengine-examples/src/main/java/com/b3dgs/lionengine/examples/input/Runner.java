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
package com.b3dgs.lionengine.examples.input;

import com.b3dgs.lionengine.input.ActionFrame;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.InputState;

/**
 * Game logic of one player of {@link PlayersExample}: jumps once per press of "jump" and walks at the speed times the
 * analog "move" (REQ-MP-001, ADR-0099).
 *
 * <p>
 * Unlike {@link Hero}, it does not advance its state: the caller advances it from the devices
 * ({@link InputState#advance()}) or from a recorded frame ({@link InputState#advance(ActionFrame)}), then calls
 * {@link #update(double)}, so the same logic plays live and replayed input.
 * </p>
 *
 * @since 11.0.0
 */
public final class Runner
{
    /**
     * Replays recorded frames into a new runner on a state of its own.
     *
     * @param bindings The bindings of the recorded player, whose actions the frames declare.
     * @param frames The frames, one per step.
     * @param stepSeconds The duration of each step, in seconds.
     * @return The runner after the last frame.
     */
    public static Runner replay(Bindings bindings, ActionFrame[] frames, double stepSeconds)
    {
        final InputState state = new InputState(bindings);
        final Runner runner = new Runner(state);
        for (final ActionFrame frame : frames)
        {
            state.advance(frame);
            runner.update(stepSeconds);
        }
        return runner;
    }

    /** Action state read. */
    private final InputState input;
    /** Number of jumps. */
    private int jumps;
    /** Horizontal position, in meters. */
    private double x;

    /**
     * Creates a runner at {@code 0}.
     *
     * @param input The action state of the player, with {@link PlayersExample#ACTIONS} declared.
     */
    public Runner(InputState input)
    {
        this.input = input;
    }

    /**
     * Runs one update step on the state as it was last advanced.
     *
     * @param stepSeconds The duration of the step, in seconds.
     */
    public void update(double stepSeconds)
    {
        if (input.wasPressed(PlayersExample.JUMP))
        {
            jumps++;
        }
        x += PlayersExample.SPEED * input.getValue(PlayersExample.MOVE) * stepSeconds;
    }

    /**
     * Returns the number of jumps.
     *
     * @return The number of jumps.
     */
    public int getJumps()
    {
        return jumps;
    }

    /**
     * Returns the horizontal position.
     *
     * @return The position, in meters.
     */
    public double getX()
    {
        return x;
    }
}
