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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.ConnectionListener;
import com.b3dgs.lionengine.network.DisconnectReason;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.RejectReason;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.showcase.bog.Board;
import com.b3dgs.lionengine.showcase.bog.Faction;
import com.b3dgs.lionengine.showcase.bog.Fixtures;
import com.b3dgs.lionengine.showcase.bog.Fog;
import com.b3dgs.lionengine.showcase.bog.Kind;
import com.b3dgs.lionengine.showcase.bog.Level;
import com.b3dgs.lionengine.showcase.bog.MapChoice;
import com.b3dgs.lionengine.showcase.bog.Match;
import com.b3dgs.lionengine.showcase.bog.MatchProbe;
import com.b3dgs.lionengine.showcase.bog.Mirror;
import com.b3dgs.lionengine.showcase.bog.NetworkProbe;
import com.b3dgs.lionengine.showcase.bog.Order;
import com.b3dgs.lionengine.showcase.bog.OrderType;
import com.b3dgs.lionengine.showcase.bog.Realm;
import com.b3dgs.lionengine.showcase.bog.Referee;
import com.b3dgs.lionengine.showcase.bog.Side;
import com.b3dgs.lionengine.showcase.bog.Wire;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Network play (real-time-strategy.md, "Network play"; ADR-0288): a host and a player that joined it play a scripted
 * match over a loopback network, on a LAN, then at 100 ms with 5 % lost.
 */
final class NetworkTest
{
    /** The seed of the host. */
    private static final long SEED = 5L;
    /** The snapshots compared at least in a match of a minute. */
    private static final int LAN_CHECKED = 1000;
    /** The largest age of what a view shows on a LAN, in seconds: the interpolation delay and a tick. */
    private static final double LAN_LAG = 0.15;
    /** The share of the snapshots shown exactly at 100 ms, 5 % lost, at least (95 % measured). */
    private static final double DISTANT_EXACT = 0.9;
    /** The largest distance of a unit to its place on the server at 100 ms, 5 % lost (0.040 m measured). */
    private static final double DISTANT_ERROR = 0.1;
    /** The largest age of what a view shows at 100 ms, 5 % lost, in seconds (0.25 s measured). */
    private static final double DISTANT_LAG = 0.3;
    /** The share of the steps whose events are heard at 100 ms, 5 % lost, at least (94 % measured). */
    private static final double DISTANT_HEARD = 0.85;
    /** The latency of the attack judged as its player saw it, in seconds. */
    private static final double DELAY = 0.1;

    /**
     * Tells whether a side sees a unit.
     *
     * @param match The match.
     * @param side The side.
     * @param unit The unit.
     * @return {@code true} if seen.
     */
    private static boolean sees(Match match, int side, long unit)
    {
        final Transformable place = match.getBoard().getPosition(unit);
        return match.getSight().sees(side, place.getX(), place.getY());
    }

    /**
     * Returns the nearest tree a side has explored around its start.
     *
     * @param match The view of the side.
     * @param side The side.
     * @return The cell, column then row.
     */
    private static int[] tree(Match match, int side)
    {
        final int startX = match.getLevel().getStartX(side);
        final int startY = match.getLevel().getStartY(side);
        int[] found = null;
        double best = Double.MAX_VALUE;
        for (int y = 0; y < Level.SIZE; y++)
        {
            for (int x = 0; x < Level.SIZE; x++)
            {
                final double distance = Math.hypot(x - startX, y - startY);
                if (match.getRealm().getWoods().isTree(x, y) && match.getSight().isExplored(side, x, y)
                    && distance < best)
                {
                    best = distance;
                    found = new int[]
                    {
                        x, y
                    };
                }
            }
        }
        return found;
    }

    /**
     * Returns the town hall of a side.
     *
     * @param match The view of the side.
     * @param side The side.
     * @return The building.
     */
    private static long hall(Match match, int side)
    {
        final Query buildings = match.getBoard().getBuildings();
        long found = Board.NONE;
        for (int i = 0; i < buildings.getCount(); i++)
        {
            if (match.getBoard().getBuilding(buildings.getId(i)).getSide() == side)
            {
                found = buildings.getId(i);
            }
        }
        return found;
    }

    /**
     * Tells whether two maps hold the same tiles in a layer.
     *
     * @param expected The map of the server.
     * @param actual The map of a player.
     * @param layer The layer.
     * @return {@code true} if every cell is equal.
     */
    private static boolean same(Level expected, Level actual, int layer)
    {
        final TileMap from = expected.getMap(layer);
        final TileMap to = actual.getMap(layer);
        boolean same = true;
        for (int y = 0; y < Level.SIZE && same; y++)
        {
            for (int x = 0; x < Level.SIZE && same; x++)
            {
                same = from.isEmpty(x, y) == to.isEmpty(x, y) && (from.isEmpty(x, y) || from.get(x, y) == to.get(x, y));
            }
        }
        return same;
    }

    /**
     * Plays the scripted match: each player sends three of its workers to the nearest tree, the fourth away, and
     * trains a worker; then stops every unit.
     *
     * @param conditions The conditions of the network.
     * @return What the views showed and heard.
     */
    private static Run play(NetworkConditions conditions)
    {
        try (Duel duel = new Duel(conditions))
        {
            duel.meet(SEED);
            duel.start();
            final Session[] players =
            {
                duel.getHost(), duel.getGuest()
            };
            for (int side = 1; side <= Side.COUNT; side++)
            {
                final Match view = players[side - 1].getMirror().getMatch();
                final long[] workers = Duel.units(view, side);
                assertEquals(Fixtures.WORKERS, workers.length);
                final int[] tree = tree(view, side);
                view.give(new Order(OrderType.GATHER, side, Arrays.copyOf(workers, 3), tree[0] + 0.5, tree[1] + 0.5));
                final double x = view.getLevel().getStartX(side) + 1.5;
                view.give(new Order(OrderType.MOVE, side, Arrays.copyOfRange(workers, 3, 4), x, tree[1] + 0.5));
                final Kind worker = view.getSide(side).getFaction().getWorker();
                view.give(Order.of(OrderType.TRAIN, side, hall(view, side), worker, 0.0, 0.0));
            }
            duel.steps(60 * Duel.SECOND);
            final Referee referee = duel.getHost().getHosting().getReferee();
            final Match rules = NetworkProbe.rulesOf(referee);
            assertEquals(Side.COUNT * 3, NetworkProbe.receivedBy(referee));
            for (int side = 1; side <= Side.COUNT; side++)
            {
                assertEquals(1, rules.getSide(side).getCount(Fixtures.TRAINED));
                assertEquals(Fixtures.WORKERS + 1, Duel.units(rules, side).length);
            }
            final int standing = Fixtures.countTrees(rules);
            assertTrue(standing < MatchProbe.countTreesAtStart(rules), "No tree felled");
            for (final Session player : players)
            {
                final Level shown = player.getMirror().getMatch().getLevel();
                assertTrue(same(rules.getLevel(), shown, Level.FOREST_LAYER));
                assertTrue(same(rules.getLevel(), shown, Level.GROUND_LAYER));
                assertEquals(standing, Fixtures.countTrees(player.getMirror().getMatch()));
            }
            return new Run(duel.getHostStats(),
                           duel.getGuestStats(),
                           NetworkProbe.toldBy(referee),
                           NetworkProbe.heardBy(duel.getHost().getMirror()),
                           NetworkProbe.heardBy(duel.getGuest().getMirror()));
        }
    }

    /**
     * A scripted match on a LAN: every order applied once, a tree felled on both maps, the units of both views at the
     * places of the server.
     */
    @Test
    void testLan()
    {
        final Run run = play(Loopback.LAN);
        for (final Duel.Convergence view : new Duel.Convergence[]
        {
            run.host(), run.guest()
        })
        {
            assertTrue(view.getChecked() > LAN_CHECKED, view::toString);
            assertEquals(view.getChecked(), view.getExact(), view::toString);
            assertTrue(view.getLag() <= LAN_LAG, view::toString);
        }
        assertEquals(run.told(), run.hostHeard());
        assertEquals(run.told(), run.guestHeard());
    }

    /**
     * The scripted match at 100 ms, 5 % lost: the view of the host stays exact; the player that joined shows the
     * server exactly at most snapshots, near it at the others (a snapshot lost), at most {@value #DISTANT_LAG} s late,
     * and hears most of the events.
     */
    @Test
    void testDistant()
    {
        final Run run = play(Loopback.DISTANT);
        assertEquals(run.host().getChecked(), run.host().getExact(), run.host()::toString);
        assertEquals(run.told(), run.hostHeard());
        final Duel.Convergence guest = run.guest();
        assertTrue(guest.getChecked() > LAN_CHECKED, guest::toString);
        assertTrue(guest.getExact() >= guest.getChecked() * DISTANT_EXACT, guest::toString);
        assertTrue(guest.getError() <= DISTANT_ERROR, guest::toString);
        assertTrue(guest.getLag() <= DISTANT_LAG, guest::toString);
        assertTrue(run.guestHeard() >= run.told() * DISTANT_HEARD, run.guestHeard() + " of " + run.told());
    }

    /**
     * An attack at 100 ms of a unit that leaves the sight of the player: the player still sees it, the server no more;
     * the soldier goes fighting to where the player saw it, instead of a refusal.
     */
    @Test
    void testAttackAsSeen()
    {
        try (Duel duel = new Duel(NetworkConditions.PERFECT.withLatency(DELAY, 0.0)))
        {
            duel.meet(SEED);
            duel.start();
            final Referee referee = duel.getHost().getHosting().getReferee();
            final Match rules = NetworkProbe.rulesOf(referee);
            final Mirror mirror = duel.getGuest().getMirror();
            final Match view = mirror.getMatch();
            final int side = Side.COUNT;
            final long runner = Duel.units(rules, 1)[0];
            final long worker = Duel.units(rules, side)[0];
            final double startX = rules.getBoard().getPosition(worker).getX();
            final double startY = rules.getBoard().getPosition(worker).getY();
            rules.getBoard().getPosition(runner).setPosition(startX, startY);
            duel.steps(Duel.SECOND);
            rules.give(new Order(OrderType.MOVE, 1, new long[]
            {
                runner
            }, Level.SIZE / 2.0, Level.SIZE / 2.0));
            final long shown = NetworkProbe.find(mirror, NetworkProbe.networkIdOf(referee, runner));
            duel.until(() -> !sees(rules, side, runner) && sees(view, side, shown));
            final double seenX = view.getBoard().getPosition(shown).getX();
            final double seenY = view.getBoard().getPosition(shown).getY();
            view.give(Order.toward(OrderType.ATTACK, side, Arrays.copyOf(Duel.units(view, side), 1), shown));
            final int received = NetworkProbe.receivedBy(referee);
            duel.until(() -> NetworkProbe.receivedBy(referee) > received);
            duel.steps(2);
            assertTrue(MatchProbe.isAdvancing(rules, worker));
            assertEquals(seenX, MatchProbe.destinationX(rules, worker), 1.0);
            assertEquals(seenY, MatchProbe.destinationY(rules, worker), 1.0);
        }
    }

    /**
     * The lobby: a faction or a ready flag the validator refuses, the setup of the host received, the start allowed
     * only once both players are ready, nothing changed once started; the player that joined renamed, its name taken.
     */
    @Test
    void testLobby()
    {
        try (Duel duel = new Duel(Loopback.LAN))
        {
            duel.meet(SEED);
            final Session host = duel.getHost();
            final Session guest = duel.getGuest();
            assertEquals("PLAYER 2", guest.getPlayer(2).getName());
            assertEquals(Faction.SKELETONS, Hosting.factionOf(guest.getPlayer(2)));
            guest.getClient().requestProperty(Hosting.FACTION, "dragons");
            guest.getClient().requestProperty(Hosting.READY, "maybe");
            guest.getClient().requestProperty("color", "red");
            duel.steps(Duel.SECOND);
            assertEquals(3, guest.getRefused());
            assertEquals(Faction.SKELETONS, Hosting.factionOf(guest.getPlayer(2)));
            assertFalse(host.canStart());
            host.setReady(true);
            duel.steps(Duel.SECOND);
            assertFalse(host.canStart());
            assertFalse(guest.canStart());
            host.getHosting().changeMap(2);
            host.getHosting().changeFog(1);
            duel.steps(Duel.SECOND);
            assertEquals(MapChoice.RANDOM, guest.getSetup().map());
            assertEquals(Fog.OFF, guest.getSetup().fog());
            assertEquals(host.getHosting().getSetup(), guest.getSetup());
            guest.setFaction(Faction.GOBLINS);
            guest.setReady(true);
            duel.steps(Duel.SECOND);
            assertTrue(host.canStart());
            host.start();
            duel.until(() -> guest.getMirror() != null);
            guest.setFaction(Faction.SKELETONS);
            duel.steps(Duel.SECOND);
            assertEquals(Faction.GOBLINS, Hosting.factionOf(guest.getPlayer(2)));
            assertEquals(Faction.GOBLINS, guest.getMirror().getMatch().getSide(2).getFaction());
            assertEquals(4, guest.getRefused());
        }
    }

    /**
     * A random map: the same on the server, the view of the host and the view of the player that joined.
     */
    @Test
    void testRandomMap()
    {
        try (Duel duel = new Duel(Loopback.LAN))
        {
            duel.getHostSettings().changeMap(2);
            duel.meet(SEED);
            assertEquals(MapChoice.RANDOM, duel.getGuest().getSetup().map());
            duel.start();
            final Level rules = NetworkProbe.rulesOf(duel.getHost().getHosting().getReferee()).getLevel();
            for (final Session player : new Session[]
            {
                duel.getHost(), duel.getGuest()
            })
            {
                final Level shown = player.getMirror().getMatch().getLevel();
                for (int layer = 0; layer < Level.NAMES.size(); layer++)
                {
                    assertTrue(same(rules, shown, layer), String.valueOf(layer));
                }
                for (int side = 1; side <= Side.COUNT; side++)
                {
                    assertEquals(rules.getStartX(side), shown.getStartX(side));
                    assertEquals(rules.getStartY(side), shown.getStartY(side));
                }
            }
            assertTrue(same(rules, duel.getHost().getMirror().getMatch().getLevel(), Level.FOREST_LAYER));
        }
    }

    /**
     * The chat: a line of each player reaches the other, shown {@value Chat#SHOWN} s, the last {@value Chat#LINES}
     * kept.
     */
    @Test
    void testChat()
    {
        try (Duel duel = new Duel(Loopback.LAN))
        {
            duel.meet(SEED);
            duel.getGuest().say("HELLO");
            duel.getHost().say("WELCOME");
            duel.steps(Duel.SECOND);
            final Chat host = duel.getHost().getChat();
            final Chat guest = duel.getGuest().getChat();
            assertEquals(2, host.getCount());
            assertEquals(2, guest.getCount());
            assertTrue(guest.getText(0).equals("WELCOME") || guest.getText(1).equals("WELCOME"));
            for (int i = 0; i < Chat.LINES + 1; i++)
            {
                duel.getGuest().say("LINE " + i);
            }
            duel.steps(Duel.SECOND);
            assertEquals(Chat.LINES, host.getCount());
            assertEquals("LINE 4", host.getText(Chat.LINES - 1));
            duel.steps((int) (Chat.SHOWN * Duel.SECOND));
            assertEquals(0, host.getCount());
            assertTrue(host.getReceived() > Chat.LINES);
        }
    }

    /**
     * A player leaving: the player that joined leaves the match, the host wins; then the host of another match
     * leaves, the player that joined wins, the host gone.
     */
    @Test
    void testLeave()
    {
        try (Duel duel = new Duel(Loopback.LAN))
        {
            duel.meet(SEED);
            duel.start();
            duel.getGuest().close();
            duel.dropGuest();
            final Session host = duel.getHost();
            duel.until(() -> host.getMirror().getMatch().getResult() != Realm.PLAYING);
            assertEquals(1, host.getMirror().getMatch().getResult());
            assertTrue(host.hasOpponentLeft());
            assertEquals(1, host.getDeparted());
        }
        try (Duel duel = new Duel(Loopback.LAN))
        {
            duel.meet(SEED);
            duel.start();
            final Session guest = duel.getGuest();
            duel.getHost().close();
            duel.dropHost();
            duel.until(() -> guest.getEnd() != null);
            assertEquals(Session.GONE, guest.getEnd());
            assertEquals(2, guest.getMirror().getMatch().getResult());
            assertTrue(guest.hasOpponentLeft());
        }
    }

    /**
     * A client of another content (its content hash differs) is refused with the reason the menu shows.
     */
    @Test
    void testContentHash()
    {
        try (Duel duel = new Duel(Loopback.LAN))
        {
            duel.meet(SEED);
            final RejectReason[] reason = new RejectReason[1];
            final ClientConfig other = Wire.client(duel.getLan().getServer(), "OTHER")
                                           .withExtraContentHash(Wire.schema().hash() + 1);
            try (NetworkClient client = new NetworkClient(other,
                                                          duel.getLan().open(UdpTransport.EPHEMERAL_PORT),
                                                          duel.getTime()))
            {
                client.addConnectionListener(new ConnectionListener()
                {
                    @Override
                    public void onRejected(RejectReason rejection, String text)
                    {
                        reason[0] = rejection;
                    }
                });
                client.connect();
                for (int step = 0; step < Duel.SECOND && reason[0] == null; step++)
                {
                    duel.steps(1);
                    client.update();
                }
            }
            assertEquals(RejectReason.CONTENT_MISMATCH, reason[0]);
            assertEquals(Session.MISMATCH, Session.describe(RejectReason.CONTENT_MISMATCH));
            assertEquals(Session.FULL, Session.describe(RejectReason.SERVER_FULL));
            assertEquals(Session.REFUSED, Session.describe(RejectReason.NAME_INVALID));
            assertEquals(Session.TIMEOUT, Session.describe(DisconnectReason.TIMEOUT));
            assertEquals(Session.LOST, Session.describe(DisconnectReason.KICKED));
        }
    }

    /**
     * What the views of a match showed and heard.
     *
     * @param host What the view of the host showed.
     * @param guest What the view of the player that joined showed.
     * @param told The steps whose events the server sent.
     * @param hostHeard The steps whose events the host heard.
     * @param guestHeard The steps whose events the player that joined heard.
     */
    private record Run(Duel.Convergence host, Duel.Convergence guest, int told, int hostHeard, int guestHeard)
    {
        // Values only.
    }
}
