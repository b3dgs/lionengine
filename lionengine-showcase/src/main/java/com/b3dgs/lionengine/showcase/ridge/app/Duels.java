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
package com.b3dgs.lionengine.showcase.ridge.app;

import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkException;
import com.b3dgs.lionengine.showcase.ridge.app.net.Link;
import com.b3dgs.lionengine.showcase.ridge.app.net.Room;
import com.b3dgs.lionengine.showcase.ridge.app.net.Search;
import com.b3dgs.lionengine.showcase.ridge.app.net.SecureLink;
import com.b3dgs.lionengine.showcase.ridge.app.net.Trouble;

/**
 * The matches between two machines: what the page of the menu shows and does, and the room while a match is played.
 */
final class Duels
{
    /** The name of the games of this machine, before their number. */
    private static final String NAME = "RIDGE ";
    /** The lowest number of a game. */
    private static final int FIRST = 100;
    /** The highest number of a game. */
    private static final int LAST = 999;

    /** The game. */
    private final Game game;
    /** Where a match is played. */
    private final DuelScene scene;
    /** Opens the transports, {@code null} on a platform without network. */
    private Link link;
    /** Looks for the games, {@code null} while its page is closed. */
    private Search search;
    /** The session, {@code null} without. */
    private Room room;
    /** Why the last session did not open, {@code null} without. */
    private Trouble trouble;

    /**
     * Creates the duels.
     *
     * @param game The game.
     */
    Duels(Game game)
    {
        super();

        this.game = game;
        scene = new DuelScene(game, this);
    }

    /**
     * Offers the matches over the local network, encrypted.
     */
    void enable()
    {
        setLink(new SecureLink(Link.LOCAL, game.getTime()));
    }

    /**
     * Offers the matches over a network, one in memory for the tests.
     *
     * @param opened Opens the transports, {@code null} for none.
     */
    void setLink(Link opened)
    {
        link = opened;
    }

    /**
     * Tells whether the platform has a network.
     *
     * @return {@code true} if it has.
     */
    boolean isOffered()
    {
        return link != null;
    }

    /**
     * Looks for the games, once a step while their page is shown.
     *
     * @param stepSeconds The step, in seconds.
     */
    void look(double stepSeconds)
    {
        if (search == null)
        {
            search = new Search(link, game.getTime(), game.getLog());
        }
        search.update(stepSeconds);
    }

    /**
     * Looks for the games no more.
     */
    void stopLooking()
    {
        trouble = null;
        if (search != null)
        {
            search.close();
            search = null;
        }
    }

    /**
     * Returns the number of games found.
     *
     * @return The number.
     */
    int getCount()
    {
        return search == null ? 0 : search.getCount();
    }

    /**
     * Returns the name of a game found.
     *
     * @param index The rank of the game.
     * @return The name, empty without such a game.
     */
    String getName(int index)
    {
        return search != null && index < search.getCount() ? search.getName(index) : "";
    }

    /**
     * Returns the key of the line the page shows.
     *
     * @return The key, {@code null} without line.
     */
    String getMessage()
    {
        final String searching = getCount() == 0 ? "net.searching" : null;
        return trouble == null ? searching : DuelScene.getKey(trouble);
    }

    /**
     * Waits for an opponent.
     */
    void host()
    {
        final String name = NAME + game.getRandom().nextInt(FIRST, LAST);
        try
        {
            enter(Room.host(link, game.getTime(), game.getPlatform(), name, game.getLog()));
        }
        catch (final NetworkException exception)
        {
            refuse(exception);
        }
    }

    /**
     * Joins a game found.
     *
     * @param index The rank of the game.
     */
    void join(int index)
    {
        if (search != null && index < search.getCount())
        {
            final NetAddress address = search.getAddress(index);
            try
            {
                enter(Room.join(link, game.getTime(), address, game.getLog()));
            }
            catch (final NetworkException exception)
            {
                refuse(exception);
            }
        }
    }

    /**
     * Goes to the match.
     *
     * @param opened The session.
     */
    private void enter(Room opened)
    {
        room = opened;
        game.getScenes().switchTo(scene);
    }

    /**
     * Tells that the network cannot be used.
     *
     * @param exception What happened.
     */
    private void refuse(NetworkException exception)
    {
        game.getLog().log(LogLevel.WARNING, "The match over the network cannot be opened", exception);
        trouble = Trouble.CLOSED;
    }

    /**
     * Returns the session.
     *
     * @return The session, {@code null} without.
     */
    Room getRoom()
    {
        return room;
    }

    /**
     * Returns the code of the match, which both players compare.
     *
     * @return The code, empty while it is not known.
     */
    String getCode()
    {
        return link.getCode();
    }

    /**
     * Ends the session.
     */
    void leave()
    {
        if (room != null)
        {
            room.close();
            room = null;
        }
    }

    /**
     * Ends the session and the search.
     */
    void close()
    {
        stopLooking();
        leave();
    }
}
