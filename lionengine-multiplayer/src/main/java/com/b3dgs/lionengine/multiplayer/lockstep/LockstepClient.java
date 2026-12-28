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

import java.util.Objects;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.replay.ReplayRecorder;
import com.b3dgs.lionengine.network.ConnectionState;
import com.b3dgs.lionengine.network.MessageListener;
import com.b3dgs.lionengine.network.NetworkClient;

/**
 * The match on the machine of a player (REQ-MP-016, REQ-MP-017, ADR-0562): it sends what the player does and gives,
 * step after step, what every player did, the same on every machine.
 *
 * <pre>
 * client.update();
 * if (lockstep.advance(input))
 * {
 *     world.update(step);                 // reads lockstep.getInput(slot) and lockstep.getCommand(index)
 *     lockstep.endStep(hash);             // the hash of the world, from time to time or at every step
 * }
 * </pre>
 *
 * <p>
 * A world built from {@link #getMatch()} then stays the same on every machine, as long as it reads nothing else: not
 * the input of the machine, its clock, its language nor the order of a hash map. When {@link #advance(InputState)}
 * gives {@code false}, the inputs of a player are still on their way and the world does not move; the game goes on
 * drawing, and shows who is waited for with {@link #isWaitingFor(int)}. What the player presses meanwhile is kept.
 * </p>
 *
 * <p>
 * A command is what an input is not: an order to units chosen with a mouse, a purchase. It is a few bytes of the game,
 * applied on every machine at the same step as the inputs of that time.
 * </p>
 *
 * <p>
 * Runtime thread; not thread-safe. A step allocates nothing but its commands.
 * </p>
 *
 * @since 11.0.0
 */
public final class LockstepClient implements AutoCloseable
{
    /** No step. */
    public static final int NO_STEP = -1;

    /** The session. */
    private final NetworkClient client;
    /** The configuration. */
    private final LockstepConfig config;
    /** Hears the match. */
    private final MatchListener matchListener = new MatchListener();
    /** Hears the steps. */
    private final StepListener stepListener = new StepListener();
    /** The message sent. */
    private final ClientMessage message;
    /** The commands of the current step. */
    private final Commands commands = new Commands();
    /** The match, {@code null} if none. */
    private LockstepMatch match;
    /** The players, by slot. */
    private Seat[] seats = new Seat[0];
    /** The steps of the players, by slot. */
    private StepRing[] rings = new StepRing[0];
    /** What this player does. */
    private Outbox outbox;
    /** The next step to receive. */
    private int received;
    /** The next step to run. */
    private int next;
    /** The step of the last hash. */
    private int hashStep = NO_STEP;
    /** The last hash. */
    private long hash;
    /** The slots waited for, a bit each. */
    private long waited;
    /** The first step whose hashes differ. */
    private int divergence = NO_STEP;

    /**
     * Creates a client without match.
     *
     * @param client The session (never {@code null}), owned by the game.
     * @param config The configuration (never {@code null}), which configured the session.
     * @throws IllegalArgumentException If an argument is {@code null} or if the configuration of the session is not
     *             from {@code config}.
     */
    public LockstepClient(NetworkClient client, LockstepConfig config)
    {
        this.client = Checks.notNull(client, "Client");
        this.config = Checks.notNull(config, "Configuration");
        message = new ClientMessage(config.getActions());
        outbox = new Outbox(config.getActions());
        client.addMessageListener(config.getMatchType(), matchListener);
        client.addMessageListener(config.getServerType(), stepListener);
    }

    /**
     * Goes to the next step if every player gave its inputs for it, and sends those of this player. To call once per
     * step of the loop, after {@link NetworkClient#update()}.
     *
     * @param source The input of this player, advanced by the loop as in a game alone, whose bindings hold the actions
     *            of the configuration; {@code null} for a player who does nothing.
     * @return {@code true} if there is a step to run; {@code false} without match, or if it waits.
     * @throws IllegalArgumentException If the bindings of the source lack an action of the configuration.
     */
    public boolean advance(InputState source)
    {
        final boolean ready = match != null && next < received;
        if (match != null)
        {
            outbox.look(source);
        }
        if (ready)
        {
            commands.clear();
            for (int i = 0; i < seats.length; i++)
            {
                seats[i].advance(next, i, commands);
            }
            outbox.add(next + config.getInputDelay());
            next++;
        }
        if (match != null && client.getState() == ConnectionState.CONNECTED)
        {
            send();
        }
        return ready;
    }

    /**
     * Gives a command of this player, applied on every machine {@link LockstepConfig#getInputDelay()} steps after the
     * next one that runs here. The commands go in order; those above 512 bytes in a step wait for the next one.
     *
     * @param data The array that holds the command, copied (never {@code null}).
     * @param offset The index of its first byte.
     * @param length The number of bytes, in {@code [1, }{@value LockstepConfig#MAX_COMMAND_BYTES}{@code ]}.
     * @throws IllegalArgumentException If {@code data} is {@code null} or the length out of range.
     * @throws IndexOutOfBoundsException If the bytes are not in the array.
     * @throws IllegalStateException If there is no match.
     */
    public void addCommand(byte[] data, int offset, int length)
    {
        Checks.notNull(data, "Data");
        Objects.checkFromIndexSize(offset, length, data.length);
        if (length < 1 || length > LockstepConfig.MAX_COMMAND_BYTES)
        {
            throw new IllegalArgumentException("Command size out of [1, " + LockstepConfig.MAX_COMMAND_BYTES
                                               + "]: " + length);
        }
        if (match == null)
        {
            throw new IllegalStateException("Command without match");
        }
        final byte[] command = new byte[length];
        System.arraycopy(data, offset, command, 0, length);
        outbox.getCommands().add(0, command);
    }

    /**
     * Gives the hash of the world after the current step, made with {@link com.b3dgs.lionengine.StateHash}. The server
     * compares those of every machine; a hash every few steps is enough to know that a match went wrong, one at every
     * step tells where.
     *
     * @param worldHash The hash.
     * @throws IllegalStateException If no step ran.
     */
    public void endStep(long worldHash)
    {
        if (next == 0)
        {
            throw new IllegalStateException("Hash without step");
        }
        hashStep = next - 1;
        hash = worldHash;
    }

    /**
     * Adds the inputs and the commands of the current step to a recording, whose players are the slots; the game then
     * ends the step of the recorder. The replay runs without network, and shows what happened when two machines do not
     * agree.
     *
     * @param recorder The recorder (never {@code null}), made at the start of the match.
     * @throws IllegalArgumentException If the recorder has other players or actions than the match.
     */
    public void capture(ReplayRecorder recorder)
    {
        for (int i = 0; i < seats.length; i++)
        {
            recorder.capture(i, seats[i].getInput());
        }
        for (int i = 0; i < commands.size(); i++)
        {
            final byte[] command = commands.get(i);
            recorder.addCommand(commands.getSlot(i), command, 0, command.length);
        }
    }

    /**
     * Returns the match. The game builds its world when it changes; the server may start another one at any time.
     *
     * @return The match, {@code null} before the first one.
     */
    public LockstepMatch getMatch()
    {
        return match;
    }

    /**
     * Returns the slot of the player of this machine.
     *
     * @return The slot, {@code -1} without match.
     */
    public int getSlot()
    {
        return match == null ? -1 : match.slotOf(client.getPlayerId());
    }

    /**
     * Returns the current step, the last one {@link #advance(InputState)} went to.
     *
     * @return The step, from {@code 0}, {@link #NO_STEP} before the first one.
     */
    public int getStep()
    {
        return next - 1;
    }

    /**
     * Returns the input of a player in the current step, the same on every machine.
     *
     * @param slot The slot of the player.
     * @return The input, the same object during a match.
     * @throws IndexOutOfBoundsException If there is no such slot.
     */
    public InputState getInput(int slot)
    {
        return seats[slot].getInput();
    }

    /**
     * Tells whether a player is in the match at the current step: it leaves at the same step on every machine.
     *
     * @param slot The slot of the player.
     * @return {@code false} from the step it is gone.
     * @throws IndexOutOfBoundsException If there is no such slot.
     */
    public boolean isPresent(int slot)
    {
        return seats[slot].isPresent();
    }

    /**
     * Returns the number of commands of the current step.
     *
     * @return The number.
     */
    public int getCommandCount()
    {
        return commands.size();
    }

    /**
     * Returns the player of a command of the current step.
     *
     * @param index The index of the command: by slot, then in the order given.
     * @return The slot of the player.
     * @throws IndexOutOfBoundsException If there is no such command.
     */
    public int getCommandSlot(int index)
    {
        return commands.getSlot(index);
    }

    /**
     * Returns a command of the current step. It comes from the network: a player who cheats may send anything, so that
     * the game checks it, the same way on every machine.
     *
     * @param index The index of the command.
     * @return The bytes, not to be changed.
     * @throws IndexOutOfBoundsException If there is no such command.
     */
    public byte[] getCommand(int index)
    {
        return commands.get(index);
    }

    /**
     * Tells whether the match waits for the inputs of a player, as the server last said. True now and then for a moment
     * in a match that runs well: to show once {@link #advance(InputState)} gives no step for a while.
     *
     * @param slot The slot of the player.
     * @return {@code true} if waited for.
     */
    public boolean isWaitingFor(int slot)
    {
        return (waited >>> slot & 1L) != 0L;
    }

    /**
     * Returns the first step after which two machines gave different hashes. Their worlds are not the same any more and
     * the match has no meaning: the game ends it, and keeps the recordings to find why.
     *
     * @return The step, {@link #NO_STEP} if none.
     */
    public int getDivergence()
    {
        return divergence;
    }

    /**
     * Stops listening to the session, which the game closes.
     */
    @Override
    public void close()
    {
        client.removeMessageListener(config.getMatchType(), matchListener);
        client.removeMessageListener(config.getServerType(), stepListener);
        match = null;
    }

    /**
     * Sends the steps of this player that some machine may lack.
     */
    private void send()
    {
        message.set(match.number(), received, hashStep, hash);
        final StepBlock block = message.getSteps();
        block.clear(received);
        final int end = next + config.getInputDelay();
        while (block.getEnd() < end)
        {
            block.add(outbox.getSteps());
        }
        client.send(config.getClientType(), message);
    }

    /** Hears the match. */
    private final class MatchListener implements MessageListener<LockstepMatch>
    {
        /**
         * Creates the listener.
         */
        MatchListener()
        {
            super();
        }

        @Override
        public void onMessage(int senderId, LockstepMatch started)
        {
            start(started);
        }

        /**
         * Starts a match.
         *
         * @param started The match.
         */
        private void start(LockstepMatch started)
        {
            match = started;
            seats = new Seat[started.players().size()];
            rings = new StepRing[seats.length];
            for (int i = 0; i < seats.length; i++)
            {
                seats[i] = new Seat(config.getActions(), config.getInputDelay());
                rings[i] = seats[i].getSteps();
            }
            outbox = new Outbox(config.getActions());
            commands.clear();
            received = config.getInputDelay();
            next = 0;
            hashStep = NO_STEP;
            waited = 0L;
            divergence = NO_STEP;
        }
    }

    /** Hears the steps. */
    private final class StepListener implements MessageListener<ServerMessage>
    {
        /**
         * Creates the listener.
         */
        StepListener()
        {
            super();
        }

        @Override
        public void onMessage(int senderId, ServerMessage steps)
        {
            take(steps);
        }

        /**
         * Keeps the steps received.
         *
         * @param steps The message.
         */
        private void take(ServerMessage steps)
        {
            if (match != null && steps.getMatch() == match.number() && steps.getSteps().getSlots() == rings.length)
            {
                received = steps.getSteps().copyTo(received, rings);
                waited = steps.getWaited();
                divergence = steps.getDivergence();
            }
        }
    }
}
