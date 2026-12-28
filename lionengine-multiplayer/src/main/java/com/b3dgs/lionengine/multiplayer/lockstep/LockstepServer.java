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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.multiplayer.InputFrame;
import com.b3dgs.lionengine.network.DisconnectReason;
import com.b3dgs.lionengine.network.MessageListener;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.PlayerInfo;
import com.b3dgs.lionengine.network.PlayerList;
import com.b3dgs.lionengine.network.PlayerListener;

/**
 * Gathers the inputs of the players of a match and sends them all to each one (REQ-MP-016, ADR-0562). It runs no world:
 * a small program can serve the match, or the machine of a player, who then has a {@link LockstepClient} as the others.
 *
 * <p>
 * The game calls {@link NetworkServer#update()} then {@link #update()} once per step of its loop, in the lobby too.
 * {@link #start(long, String)} starts a match with the players there at that time; one who comes later waits for the
 * next match. A step is sent once every player gave its inputs for it, so that everyone waits for the slowest. A player
 * who leaves is out from the next step on. One who stays silent leaves after the timeout of the session; the game may
 * remove it before with {@link NetworkServer#kick(int, String)}.
 * </p>
 *
 * <p>
 * Runtime thread; not thread-safe. Nothing is allocated between two matches.
 * </p>
 *
 * @since 11.0.0
 */
public final class LockstepServer implements AutoCloseable
{
    /** The session. */
    private final NetworkServer server;
    /** The configuration. */
    private final LockstepConfig config;
    /** The listener. */
    private final Events events = new Events();
    /** The message sent. */
    private final ServerMessage message;
    /** The match, {@code null} if none. */
    private LockstepMatch match;
    /** The players of the match, by slot. */
    private Participant[] participants = new Participant[0];
    /** The steps of the players, by slot. */
    private StepRing[] rings = new StepRing[0];
    /** The hashes of the match. */
    private HashCheck hashes = new HashCheck();
    /** The next step to send. */
    private int closed;
    /** The matches started. */
    private int matches;
    /** {@code true} if the steps were sent since the last update. */
    private boolean sent;

    /**
     * Creates a server without match.
     *
     * @param server The session (never {@code null}), owned by the game.
     * @param config The configuration (never {@code null}), which configured the session.
     * @throws IllegalArgumentException If an argument is {@code null} or if the configuration of the session is not
     *             from {@code config}.
     */
    public LockstepServer(NetworkServer server, LockstepConfig config)
    {
        this.server = Checks.notNull(server, "Server");
        this.config = Checks.notNull(config, "Configuration");
        message = new ServerMessage(config.getActions());
        server.addMessageListener(config.getClientType(), events);
        server.addPlayerListener(events);
    }

    /**
     * Starts a match with the players of the session; the match before, if any, is over.
     *
     * @param seed The seed of the random numbers of the simulation.
     * @param setup What else the game starts from, at most {@value LockstepMatch#MAX_SETUP_LENGTH} characters.
     * @return The match.
     * @throws IllegalArgumentException If the setup is {@code null} or too long, or if the session has no player.
     */
    public LockstepMatch start(long seed, String setup)
    {
        final PlayerList players = server.getPlayers();
        final List<Integer> ids = new ArrayList<>(players.size());
        for (int i = 0; i < players.size(); i++)
        {
            ids.add(Integer.valueOf(players.get(i).getId()));
        }
        final LockstepMatch started = new LockstepMatch(matches + 1, seed, setup, ids);
        matches++;
        match = started;
        hashes = new HashCheck();
        closed = config.getInputDelay();
        participants = new Participant[ids.size()];
        rings = new StepRing[ids.size()];
        final int frameSize = new InputFrame(config.getActions()).getSize();
        for (int i = 0; i < participants.length; i++)
        {
            participants[i] = new Participant(ids.get(i).intValue(),
                                              frameSize + LockstepConfig.STEP_COMMAND_BYTES,
                                              frameSize,
                                              closed);
            rings[i] = participants[i].getSteps();
        }
        for (final Participant participant : participants)
        {
            server.send(participant.getPlayerId(), config.getMatchType(), started);
        }
        return started;
    }

    /**
     * Sends again what may be lost. To call once per step of the loop, after {@link NetworkServer#update()}.
     */
    public void update()
    {
        if (!sent)
        {
            send();
        }
        sent = false;
    }

    /**
     * Returns the match.
     *
     * @return The match, {@code null} before the first one.
     */
    public LockstepMatch getMatch()
    {
        return match;
    }

    /**
     * Tells whether the match waits for the inputs of a player.
     *
     * @param slot The slot of the player.
     * @return {@code true} if the next step has every input but those of this player, and maybe of others.
     * @throws IndexOutOfBoundsException If there is no such slot.
     */
    public boolean isWaitingFor(int slot)
    {
        return participants[slot].isLate(closed);
    }

    /**
     * Returns the first step after which two machines gave different hashes: their worlds are not the same any more.
     *
     * @return The step, {@link LockstepClient#NO_STEP} if none.
     */
    public int getDivergence()
    {
        return hashes.getDivergence();
    }

    /**
     * Stops listening to the session, which the game closes. The match ends for the clients, which wait.
     */
    @Override
    public void close()
    {
        server.removeMessageListener(config.getClientType(), events);
        server.removePlayerListener(events);
    }

    /**
     * Sends each player the steps it lacks.
     */
    private void send()
    {
        long waited = 0L;
        for (int i = 0; i < participants.length; i++)
        {
            if (participants[i].isLate(closed))
            {
                waited |= 1L << i;
            }
        }
        for (final Participant participant : participants)
        {
            if (!participant.isGone())
            {
                message.set(match.number(), waited, hashes.getDivergence());
                final StepBlock block = message.getSteps();
                block.clear(participant.getWanted());
                boolean added = true;
                while (added && block.getEnd() < closed)
                {
                    added = block.add(rings);
                }
                server.send(participant.getPlayerId(), config.getServerType(), message);
            }
        }
    }

    /** Hears the messages and the players. */
    private final class Events implements MessageListener<ClientMessage>, PlayerListener
    {
        /**
         * Creates the listener.
         */
        Events()
        {
            super();
        }

        @Override
        public void onMessage(int senderId, ClientMessage message)
        {
            take(senderId, message);
        }

        @Override
        public void onPlayerLeft(PlayerInfo player, DisconnectReason reason, String text)
        {
            leave(player.getId());
        }

        /**
         * Goes on without a player.
         *
         * @param playerId The id of the player.
         */
        private void leave(int playerId)
        {
            final int slot = match == null ? -1 : match.slotOf(playerId);
            if (slot >= 0)
            {
                participants[slot].leave();
                closeSteps();
            }
        }

        /**
         * Takes the inputs of a player.
         *
         * @param senderId The id of the player.
         * @param received The message.
         */
        private void take(int senderId, ClientMessage received)
        {
            final int slot = match == null || received.getMatch() != match.number() ? -1 : match.slotOf(senderId);
            if (slot >= 0)
            {
                participants[slot].take(received, closed, config.getInputDelay());
                hashes.add(received.getHashStep(), received.getHash());
                closeSteps();
            }
        }

        /**
         * Closes the steps that have every input, and sends them at once.
         */
        private void closeSteps()
        {
            final int before = closed;
            while (isComplete())
            {
                for (final Participant participant : participants)
                {
                    participant.close(closed);
                }
                closed++;
            }
            if (closed > before)
            {
                send();
                sent = true;
            }
        }

        /**
         * Tells whether the next step has every input.
         *
         * @return {@code true} if a player is there, and none is late.
         */
        private boolean isComplete()
        {
            boolean present = false;
            boolean late = false;
            for (final Participant participant : participants)
            {
                present = present || !participant.isGone();
                late = late || participant.isLate(closed);
            }
            return present && !late;
        }
    }
}
