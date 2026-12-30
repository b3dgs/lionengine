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
package com.b3dgs.lionengine.showcase.bog;

import com.b3dgs.lionengine.ecs.Query;

/**
 * What the tests of the application read of the two ends of a network match that no screen of the game needs
 * (ADR-0456): the rules of the server, whether a view shows them, the network ids, the counts of what was sent and
 * received.
 */
public final class NetworkProbe
{
    /**
     * Tells whether a view applied its first snapshot.
     *
     * @param mirror The view.
     * @return {@code true} once the objects of the server are shown.
     */
    public static boolean isShown(Mirror mirror)
    {
        return mirror.isShown();
    }

    /**
     * Returns the network id of an object of a view.
     *
     * @param mirror The view.
     * @param id The object.
     * @return Its network id.
     */
    public static int networkIdOf(Mirror mirror, long id)
    {
        return mirror.networkIdOf(id);
    }

    /**
     * Returns the unit of a view that shows a unit of the server.
     *
     * @param mirror The view.
     * @param networkId The network id of the unit.
     * @return The unit of the view, {@link Board#NONE} if not shown.
     */
    public static long find(Mirror mirror, int networkId)
    {
        final Query units = mirror.getMatch().getBoard().getUnits();
        long found = Board.NONE;
        for (int i = 0; i < units.getCount(); i++)
        {
            if (mirror.networkIdOf(units.getId(i)) == networkId)
            {
                found = units.getId(i);
            }
        }
        return found;
    }

    /**
     * Returns the steps of the server whose events a view received.
     *
     * @param mirror The view.
     * @return The count.
     */
    public static int heardBy(Mirror mirror)
    {
        return mirror.getHeard();
    }

    /**
     * Returns the match a server runs.
     *
     * @param referee The rules of the server.
     * @return The match.
     */
    public static Match rulesOf(Referee referee)
    {
        return referee.getMatch();
    }

    /**
     * Tells whether the rules are held, the tick of the start not reached.
     *
     * @param referee The rules of the server.
     * @return {@code true} while held.
     */
    public static boolean isHeld(Referee referee)
    {
        return referee.isHeld();
    }

    /**
     * Returns the network id of an object of the rules.
     *
     * @param referee The rules of the server.
     * @param id The object, replicated.
     * @return Its network id.
     */
    public static int networkIdOf(Referee referee, long id)
    {
        return referee.networkIdOf(id);
    }

    /**
     * Returns the orders a server received from the players.
     *
     * @param referee The rules of the server.
     * @return The count.
     */
    public static int receivedBy(Referee referee)
    {
        return referee.getReceived();
    }

    /**
     * Returns the steps whose events a server sent to the players.
     *
     * @param referee The rules of the server.
     * @return The count.
     */
    public static int toldBy(Referee referee)
    {
        return referee.getTold();
    }

    /**
     * Private constructor: static methods only.
     */
    private NetworkProbe()
    {
        super();
    }
}
