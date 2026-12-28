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
package com.b3dgs.lionengine.multiplayer.lockstep;

/**
 * One player of a match, seen by the server.
 */
final class Participant
{
    /** The id of the player. */
    private final int playerId;
    /** Its steps. */
    private final StepRing steps;
    /** Its steps, as the only slot of the messages of its client. */
    private final StepRing[] slot;
    /** The next step the server lacks. */
    private int received;
    /** The next step the client lacks. */
    private int wanted;
    /** {@code true} once the player left. */
    private boolean gone;

    /**
     * Creates a player.
     *
     * @param playerId The id of the player.
     * @param rowSize The largest size of a step, in bytes.
     * @param frameSize The size of an input frame, in bytes.
     * @param delay The steps nobody sends, at the start.
     */
    Participant(int playerId, int rowSize, int frameSize, int delay)
    {
        this.playerId = playerId;
        steps = new StepRing(rowSize);
        slot = new StepRing[]
        {
            steps
        };
        for (int i = 0; i < delay; i++)
        {
            steps.setIdle(i, frameSize);
        }
        received = delay;
        wanted = delay;
    }

    /**
     * Takes a message: its steps not received yet, and what the client has.
     *
     * @param message The message.
     * @param closed The number of steps already sent to everyone.
     * @param delay The input delay: a client is never further ahead of what it received.
     */
    void take(ClientMessage message, int closed, int delay)
    {
        final StepBlock block = message.getSteps();
        final int asked = message.getWanted();
        if (asked >= wanted && asked <= closed && block.getEnd() <= asked + delay)
        {
            wanted = asked;
            received = block.copyTo(received, slot);
        }
    }

    /**
     * Records that the player left.
     */
    void leave()
    {
        gone = true;
    }

    /**
     * Closes a step: from now on, it goes to everyone.
     *
     * @param step The step.
     */
    void close(int step)
    {
        if (gone)
        {
            steps.setGone(step);
        }
    }

    /**
     * Returns the id of the player.
     *
     * @return The id.
     */
    int getPlayerId()
    {
        return playerId;
    }

    /**
     * Returns the steps.
     *
     * @return The steps.
     */
    StepRing getSteps()
    {
        return steps;
    }

    /**
     * Returns the next step the client lacks.
     *
     * @return The step.
     */
    int getWanted()
    {
        return wanted;
    }

    /**
     * Tells whether a step waits for this player.
     *
     * @param step The step.
     * @return {@code true} if there and late.
     */
    boolean isLate(int step)
    {
        return !gone && received <= step;
    }

    /**
     * Tells whether the player left.
     *
     * @return {@code true} once gone.
     */
    boolean isGone()
    {
        return gone;
    }
}
