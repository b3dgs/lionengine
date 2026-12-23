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
package com.b3dgs.lionengine.showcase.bog.app;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.bog.Board;
import com.b3dgs.lionengine.showcase.bog.Fixtures;
import com.b3dgs.lionengine.showcase.bog.Kind;
import com.b3dgs.lionengine.showcase.bog.Match;
import com.b3dgs.lionengine.showcase.bog.Mirror;
import com.b3dgs.lionengine.showcase.bog.NetworkProbe;
import com.b3dgs.lionengine.showcase.bog.Referee;
import com.b3dgs.lionengine.showcase.bog.Unit;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * A host and a player that joined it, each with its own maps, over a {@link Loopback} network on the time of the test
 * (ADR-0288): the sessions of two games without their scenes, stepped together.
 */
final class Duel implements AutoCloseable
{
    /** Steps per second. */
    static final int SECOND = 60;
    /** The step, in seconds. */
    static final double STEP = 1.0 / SECOND;
    /** The step, in nanoseconds. */
    private static final long STEP_NANOS = 16_666_667L;
    /** The ticks of the server kept. */
    private static final int HISTORY = 180;
    /** The most steps waited for something. */
    private static final int MOST = 60 * SECOND;

    /** The time, in nanoseconds. */
    private final long[] now = new long[1];
    /** The maps of the host. */
    private final Fixtures hostFixtures = new Fixtures();
    /** The maps of the player that joins. */
    private final Fixtures guestFixtures = new Fixtures();
    /** The network. */
    private final Loopback lan;
    /** The settings of the host. */
    private final Settings hostSettings = new Settings();
    /** The settings of the player that joins. */
    private final Settings guestSettings = new Settings();
    /** The platform of the host. */
    private final HeadlessPlatform platform = new HeadlessPlatform(Game.WIDTH,
                                                                   Game.HEIGHT,
                                                                   DisplayOptions.initialRequest(Game.WIDTH,
                                                                                                 Game.HEIGHT),
                                                                   new Log().getSink());
    /** The units of the server by tick, then by network id. */
    private final Map<Integer, Map<Integer, Shown>> history = new HashMap<>();
    /** What the view of the host showed. */
    private final Convergence hostStats = new Convergence();
    /** What the view of the player that joined showed. */
    private final Convergence guestStats = new Convergence();
    /** The host. */
    private Session host;
    /** The player that joined. */
    private Session guest;

    /**
     * Creates the network, nobody on it.
     *
     * @param conditions The conditions of the network.
     */
    Duel(NetworkConditions conditions)
    {
        final Clock time = () -> now[0];
        lan = new Loopback(conditions, time);
        guestSettings.toggleFaction();
    }

    /**
     * Returns the time of the network.
     *
     * @return The time.
     */
    Clock getTime()
    {
        return () -> now[0];
    }

    /**
     * Hosts, then joins, and steps until the player that joins is in the lobby.
     *
     * @param seed The seed of the random maps of the host.
     */
    void meet(long seed)
    {
        host = Session.host(lan, getTime(), platform, hostFixtures.getMaps(), hostSettings, seed);
        guest = Session.join(lan, getTime(), guestFixtures.getMaps(), guestSettings, lan.getServer());
        until(() -> guest.isConnected() && guest.getSetup() != null && guest.getPlayer(2) != null
                    && guest.getPlayer(2).hasProperty(Hosting.READY));
    }

    /**
     * Makes both ready, starts the match and steps until the rules run and both views show the objects.
     */
    void start()
    {
        host.setReady(true);
        guest.setReady(true);
        until(host::canStart);
        host.start();
        until(() -> guest.getMirror() != null && NetworkProbe.isShown(guest.getMirror())
                    && NetworkProbe.isShown(host.getMirror())
                    && !NetworkProbe.isHeld(host.getHosting().getReferee()));
    }

    /**
     * Runs steps: the time, the host, then the player that joined.
     *
     * @param count The steps.
     */
    void steps(int count)
    {
        for (int i = 0; i < count; i++)
        {
            now[0] += STEP_NANOS;
            if (host != null)
            {
                host.update(STEP);
                capture();
                check(host, hostStats);
            }
            if (guest != null)
            {
                guest.update(STEP);
                if (host != null)
                {
                    check(guest, guestStats);
                }
            }
        }
    }

    /**
     * Runs steps until a condition holds.
     *
     * @param condition The condition.
     * @return The steps run.
     * @throws AssertionError If it does not hold within a minute.
     */
    int until(java.util.function.BooleanSupplier condition)
    {
        int steps = 0;
        while (!condition.getAsBoolean())
        {
            if (steps == MOST)
            {
                throw new AssertionError("Not reached within " + MOST + " steps");
            }
            steps(1);
            steps++;
        }
        return steps;
    }

    /**
     * Returns the units of a side in a match, in their order in the query.
     *
     * @param match The match.
     * @param side The side.
     * @return The units.
     */
    static long[] units(Match match, int side)
    {
        final List<Long> found = new ArrayList<>();
        final Query units = match.getBoard().getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            if (match.getBoard().getUnit(units.getId(i)).getSide() == side)
            {
                found.add(Long.valueOf(units.getId(i)));
            }
        }
        final long[] ids = new long[found.size()];
        for (int i = 0; i < ids.length; i++)
        {
            ids[i] = found.get(i).longValue();
        }
        return ids;
    }

    /**
     * Records the units of the server at the tick its update just captured, by network id.
     */
    private void capture()
    {
        final Referee referee = host.getHosting().getReferee();
        if (referee != null)
        {
            final Board rules = NetworkProbe.rulesOf(referee).getBoard();
            final Map<Integer, Shown> units = new HashMap<>();
            final Query query = rules.getUnits();
            for (int i = 0; i < query.getCount(); i++)
            {
                final long id = query.getId(i);
                units.put(Integer.valueOf(NetworkProbe.networkIdOf(referee, id)), Shown.of(rules, id));
            }
            final int tick = host.getHosting().getServerTick() - 1;
            history.put(Integer.valueOf(tick), units);
            history.remove(Integer.valueOf(tick - HISTORY));
        }
    }

    /**
     * Compares what a view shows with the server: at a presentation tick that is the tick of a snapshot, every unit
     * shown and known to the server at that tick holds its values exactly, unless that snapshot was lost; the age of
     * what is shown.
     *
     * @param view The view of a player.
     * @param stats The statistics of the view.
     */
    private void check(Session view, Convergence stats)
    {
        final Mirror mirror = view.getMirror();
        if (mirror != null && NetworkProbe.isShown(mirror))
        {
            final double tick = mirror.getClientWorld().getPresentationTick();
            final Map<Integer, Shown> server = history.get(Integer.valueOf((int) Math.floor(tick)));
            stats.lag(host.getHosting().getServerTick() - 1 - tick);
            final boolean captured = Math.floorMod((int) tick, view.getClient().getSnapshotInterval()) == 0;
            if (Double.compare(tick, Math.floor(tick)) == 0 && captured && server != null)
            {
                final Board shown = mirror.getMatch().getBoard();
                final Query units = shown.getUnits();
                double error = 0.0;
                boolean exact = true;
                for (int i = 0; i < units.getCount(); i++)
                {
                    final long proxy = units.getId(i);
                    final Shown expected = server.get(Integer.valueOf(NetworkProbe.networkIdOf(mirror, proxy)));
                    if (expected != null)
                    {
                        final Shown actual = Shown.of(shown, proxy);
                        exact &= expected.equals(actual);
                        error = Math.max(error, Math.hypot(expected.x() - actual.x(), expected.y() - actual.y()));
                    }
                }
                stats.check(exact, error);
            }
        }
    }

    /**
     * Returns the host.
     *
     * @return The session of the host.
     */
    Session getHost()
    {
        return host;
    }

    /**
     * Returns the player that joined.
     *
     * @return The session of the player.
     */
    Session getGuest()
    {
        return guest;
    }

    /**
     * Forgets the host, once it left.
     */
    void dropHost()
    {
        host = null;
    }

    /**
     * Forgets the player that joined, once it left.
     */
    void dropGuest()
    {
        guest = null;
    }

    /**
     * Returns what the view of the host showed.
     *
     * @return The statistics.
     */
    Convergence getHostStats()
    {
        return hostStats;
    }

    /**
     * Returns what the view of the player that joined showed.
     *
     * @return The statistics.
     */
    Convergence getGuestStats()
    {
        return guestStats;
    }

    /**
     * Returns the settings of the host.
     *
     * @return The settings.
     */
    Settings getHostSettings()
    {
        return hostSettings;
    }

    /**
     * Returns the network.
     *
     * @return The network.
     */
    Loopback getLan()
    {
        return lan;
    }

    @Override
    public void close()
    {
        if (guest != null)
        {
            guest.close();
        }
        if (host != null)
        {
            host.close();
        }
        guestFixtures.close();
        hostFixtures.close();
    }

    /**
     * What a view shows of a unit: its place, kind, side and health.
     *
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @param kind The kind.
     * @param side The side.
     * @param health The health.
     */
    record Shown(double x, double y, Kind kind, int side, int health)
    {
        /**
         * Reads a unit.
         *
         * @param board The objects.
         * @param id The unit.
         * @return What is shown of it.
         */
        static Shown of(Board board, long id)
        {
            final Unit unit = board.getUnit(id);
            return new Shown(board.getPosition(id).getX(),
                             board.getPosition(id).getY(),
                             unit.getKind(),
                             unit.getSide(),
                             unit.getHealth());
        }
    }

    /**
     * What a view showed against the server: the ticks compared, those exact, the largest distance of a unit to its
     * place on the server at that tick, the oldest tick shown.
     */
    static final class Convergence
    {
        /** The ticks compared. */
        private int checked;
        /** The ticks exact. */
        private int exact;
        /** The largest distance, in meters. */
        private double error;
        /** The largest age of what was shown, in ticks. */
        private double lag;

        /**
         * Counts a tick compared.
         *
         * @param same {@code true} if every unit was exact.
         * @param distance The largest distance of a unit, in meters.
         */
        void check(boolean same, double distance)
        {
            checked++;
            exact += same ? 1 : 0;
            error = Math.max(error, distance);
        }

        /**
         * Keeps the age of what is shown.
         *
         * @param ticks The age, in ticks.
         */
        void lag(double ticks)
        {
            lag = Math.max(lag, ticks);
        }

        /**
         * Returns the ticks compared.
         *
         * @return The count.
         */
        int getChecked()
        {
            return checked;
        }

        /**
         * Returns the ticks exact.
         *
         * @return The count.
         */
        int getExact()
        {
            return exact;
        }

        /**
         * Returns the largest distance of a unit to its place on the server.
         *
         * @return The distance, in meters.
         */
        double getError()
        {
            return error;
        }

        /**
         * Returns the largest age of what was shown.
         *
         * @return The age, in seconds.
         */
        double getLag()
        {
            return lag / SECOND;
        }

        @Override
        public String toString()
        {
            return checked + " ticks, " + exact + " exact, error " + error + " m, lag " + getLag() + " s";
        }
    }
}
