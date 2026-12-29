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
package com.b3dgs.lionengine.showcase.ridge.app.net;

import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.multiplayer.Host;
import com.b3dgs.lionengine.multiplayer.lockstep.LockstepClient;
import com.b3dgs.lionengine.multiplayer.lockstep.LockstepMatch;
import com.b3dgs.lionengine.multiplayer.lockstep.LockstepServer;
import com.b3dgs.lionengine.network.ConnectionListener;
import com.b3dgs.lionengine.network.DisconnectReason;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.PlayerInfo;
import com.b3dgs.lionengine.network.PlayerListener;
import com.b3dgs.lionengine.network.RejectReason;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.showcase.ridge.Command;
import com.b3dgs.lionengine.showcase.ridge.Setup;
import com.b3dgs.lionengine.showcase.ridge.Tuning;

/**
 * A session between two machines: one hosts, the other joins. Each plays the whole match by itself and receives only
 * the commands of both players, some steps after they were given, the same steps on both machines. A player holds the
 * crew of its rank: the host has the first one.
 *
 * @since 11.0.0
 */
public final class Room implements AutoCloseable
{
    /**
     * Waits for an opponent.
     *
     * @param link Opens the transport.
     * @param time The time.
     * @param platform The platform, asked to listen to the searches.
     * @param name The name of the game, as the other machine lists it.
     * @param log Told of a match that cannot start.
     * @return The room.
     * @throws com.b3dgs.lionengine.network.NetworkException If the transport cannot be opened.
     */
    public static Room host(Link link, Clock time, Platform platform, String name, Log log)
    {
        final Host host = new Host(Wire.host(name), Wire.HOST_NAME, link.openHost(), time, platform);
        final Room room = new Room(host, host.getClient(), log);
        host.getServer().addPlayerListener(room.new Guests());
        return room;
    }

    /**
     * Joins a host.
     *
     * @param link Opens the transport.
     * @param time The time.
     * @param address Where the host waits.
     * @param log Told of a match that cannot start.
     * @return The room.
     * @throws com.b3dgs.lionengine.network.NetworkException If the transport cannot be opened.
     */
    public static Room join(Link link, Clock time, NetAddress address, Log log)
    {
        final Room room = new Room(null, createClient(link, time, address), log);
        room.client.addConnectionListener(room.new Connection());
        room.client.connect();
        return room;
    }

    /**
     * Creates the connection of a machine that joins, closed with its room.
     *
     * @param link Opens the transport.
     * @param time The time.
     * @param address Where the host waits.
     * @return The connection.
     */
    private static NetworkClient createClient(Link link, Clock time, NetAddress address)
    {
        return new NetworkClient(Wire.join(address), link.openGuest(), time);
    }

    /** The session of the host, {@code null} on the machine that joined. */
    private final Host host;
    /** Gives the steps to both machines, {@code null} on the machine that joined. */
    private final LockstepServer referee;
    /** The connection of this machine. */
    private final NetworkClient client;
    /** Told of a match that cannot start. */
    private final Log log;
    /** The steps of the match. */
    private final LockstepClient lockstep;
    /** The command of the crew that plays, at the step. */
    private final Command command = new Command();
    /** The bytes of a command. */
    private final byte[] bytes = new byte[Command.MAX_BYTES];
    /** The match under way, {@code null} before the first one. */
    private LockstepMatch match;
    /** What the match starts from, {@code null} before the first one. */
    private Setup setup;
    /** Whether the last call of {@link #next(int)} gave a step. */
    private boolean ready;
    /** Why it stopped, {@code null} while all goes well. */
    private Trouble trouble;

    /**
     * Creates the room.
     *
     * @param host The session of the host, {@code null} on the machine that joins.
     * @param client The connection of this machine.
     * @param log Told of a match that cannot start.
     */
    private Room(Host host, NetworkClient client, Log log)
    {
        super();

        this.host = host;
        this.client = client;
        this.log = log;
        referee = host == null ? null : new LockstepServer(host.getServer(), Wire.LOCKSTEP);
        lockstep = new LockstepClient(client, Wire.LOCKSTEP);
    }

    /**
     * Receives and sends, once a step.
     *
     * @param stepSeconds The time of the step, in seconds.
     */
    public void update(double stepSeconds)
    {
        if (host == null)
        {
            client.update();
        }
        else
        {
            referee.update();
            host.update(stepSeconds);
        }
        final LockstepMatch current = lockstep.getMatch();
        if (current != match)
        {
            open(current);
        }
        if (lockstep.getDivergence() != LockstepClient.NO_STEP)
        {
            stop(Trouble.DIFFERENT);
        }
    }

    /**
     * Takes the match the host starts.
     *
     * @param started The match.
     */
    private void open(LockstepMatch started)
    {
        match = started;
        ready = true;
        try
        {
            setup = Setup.decode(started.setup());
        }
        catch (final IllegalArgumentException exception)
        {
            log.log(LogLevel.WARNING, "The host starts a match this version does not have", exception);
            stop(Trouble.VERSION);
        }
    }

    /**
     * Tells what went wrong; what happens after it is only its consequence.
     *
     * @param reason The reason.
     */
    private void stop(Trouble reason)
    {
        if (trouble == null)
        {
            trouble = reason;
        }
    }

    /**
     * Tells whether this machine can start a match: it hosts, and the opponent is there.
     *
     * @return {@code true} if {@link #start(long, Setup)} starts one.
     */
    public boolean canStart()
    {
        return host != null && trouble == null && host.getServer().getPlayers().size() == Tuning.CREWS;
    }

    /**
     * Starts a match on both machines, in place of the one under way.
     *
     * @param seed The seed.
     * @param from What it starts from.
     * @throws IllegalStateException If this machine cannot start one.
     */
    public void start(long seed, Setup from)
    {
        if (!canStart())
        {
            throw new IllegalStateException("No opponent to play with");
        }
        referee.start(seed, from.encode());
    }

    /**
     * Goes to the next step of the match, if the commands of both players came.
     *
     * @param crew The crew that plays.
     * @return {@code true} if the match must play a step with {@link #getCommand()}, then {@link #endStep(long)}.
     */
    public boolean next(int crew)
    {
        ready = lockstep.advance(null);
        if (ready)
        {
            command.clear();
            for (int i = 0; i < lockstep.getCommandCount(); i++)
            {
                if (lockstep.getCommandSlot(i) == crew)
                {
                    command.join(lockstep.getCommand(i));
                }
            }
        }
        return ready;
    }

    /**
     * Tells the state of the match after the step, compared between the machines.
     *
     * @param hash The hash of the match.
     */
    public void endStep(long hash)
    {
        lockstep.endStep(hash);
    }

    /**
     * Gives a command, once a step, played some steps later on both machines. While the other machine is late, only a
     * crop and a shot are kept: what is held is told again when the match goes on.
     *
     * @param given The command of the player of this machine.
     */
    public void send(Command given)
    {
        if (ready && !given.isIdle() || given.isMomentary())
        {
            lockstep.addCommand(bytes, 0, given.write(bytes));
        }
    }

    /**
     * Returns the command of the crew that plays at the step.
     *
     * @return The command.
     */
    public Command getCommand()
    {
        return command;
    }

    /**
     * Returns the number of the match.
     *
     * @return The number, 0 before the first match, one more at each one.
     */
    public int getNumber()
    {
        return match == null ? 0 : match.number();
    }

    /**
     * Returns the seed of the match.
     *
     * @return The seed.
     */
    public long getSeed()
    {
        return match.seed();
    }

    /**
     * Returns what the match starts from.
     *
     * @return The setup.
     */
    public Setup getSetup()
    {
        return setup;
    }

    /**
     * Returns the crew of this machine.
     *
     * @return The crew.
     */
    public int getCrew()
    {
        return lockstep.getSlot();
    }

    /**
     * Tells whether this machine hosts.
     *
     * @return {@code true} if it does, {@code false} if it joined.
     */
    public boolean isHost()
    {
        return host != null;
    }

    /**
     * Returns why the session stopped.
     *
     * @return The reason, {@code null} while all goes well.
     */
    public Trouble getTrouble()
    {
        return trouble;
    }

    @Override
    public void close()
    {
        lockstep.close();
        if (host == null)
        {
            client.close();
        }
        else
        {
            referee.close();
            host.close();
        }
    }

    /**
     * Tells the host that its opponent left.
     */
    private final class Guests implements PlayerListener
    {
        /**
         * Creates the listener.
         */
        Guests()
        {
            super();
        }

        @Override
        public void onPlayerLeft(PlayerInfo player, DisconnectReason reason, String text)
        {
            stop(reason == DisconnectReason.TIMEOUT ? Trouble.SILENT : Trouble.LEFT);
        }
    }

    /**
     * Tells the machine that joined that the host refused, or left.
     */
    private final class Connection implements ConnectionListener
    {
        /**
         * Creates the listener.
         */
        Connection()
        {
            super();
        }

        @Override
        public void onRejected(RejectReason reason, String text)
        {
            stop(switch (reason)
            {
                case PROTOCOL_MISMATCH, GAME_MISMATCH, CONTENT_MISMATCH -> Trouble.VERSION;
                default -> Trouble.FULL;
            });
        }

        @Override
        public void onDisconnected(DisconnectReason reason, String text)
        {
            stop(reason == DisconnectReason.QUIT || reason == DisconnectReason.SERVER_SHUTDOWN
                ? Trouble.LEFT
                : Trouble.SILENT);
        }
    }
}
