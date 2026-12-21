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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkException;
import com.b3dgs.lionengine.network.PlayerInfo;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.MenuOption;

/**
 * The pages of network play in the menu (ADR-0272, "Network play"; ADR-0288).
 *
 * <ul>
 * <li>{@code NETWORK}: {@code HOST}, {@code JOIN}, {@code JOIN BY ADDRESS} ({@code host} or {@code host:port}, typed),
 * {@code NAME} (typed, at most {@value Session#NAME_LENGTH} characters of the font, kept in the settings), the two
 * typed lines offered only while the player can type (ADR-0296), {@code BACK}; the end of the last session shown
 * under them.</li>
 * <li>{@code JOIN}: the games of the local network ({@link Search}), {@code BACK}.</li>
 * <li>The lobby: {@code FACTION} and {@code READY} of the player, {@code MAP} and {@code FOG} of the host,
 * {@code CHAT} (while the player can type), {@code START} for the host once both players are ready, {@code BACK} that
 * leaves; the two players with their faction and ready flag, the addresses of the host, the chat. {@code ENTER}
 * activates the option chosen: the line of the chat opens with {@code CHAT} or with the first character typed.</li>
 * </ul>
 */
final class Lobby
{
    /** Nothing typed. */
    private static final int NONE = 0;
    /** The name typed. */
    private static final int NAME = 1;
    /** The address typed. */
    private static final int ADDRESS = 2;
    /** The text of a port in use. */
    private static final String PORT = "lobby.port";
    /** The text of an address that is no IP literal. */
    private static final String INVALID = "lobby.invalid";
    /** The text of a line typed. */
    private static final String TYPED = "lobby.typed";
    /** The text of a player of the lobby. */
    private static final String PLAYER = "lobby.player";
    /** The separator of the host and the port of an address. */
    private static final char COLON = ':';
    /** The vertical position of the first line under the options, in pixels. */
    private static final int LINES_Y = 246;
    /** The height of a line, in pixels. */
    private static final int ROW = 12;
    /** The top of the last line of the chat, in pixels. */
    private static final int CHAT_Y = 318;
    /** The left of the lines of the chat, in pixels. */
    private static final int CHAT_X = 40;

    /**
     * Returns the options of the page {@code NETWORK}.
     *
     * @param back The option that goes back.
     * @return The options.
     */
    static List<MenuOption<Game>> network(MenuOption<Game> back)
    {
        final MenuOption<Game> address = MenuOption.text("option.address",
                                                         g -> g.getMenu().getLobby().show(ADDRESS),
                                                         g -> g.getMenu().getLobby().type(ADDRESS));
        final MenuOption<Game> name = MenuOption.text("option.name",
                                                      g -> g.getMenu().getLobby().show(NAME),
                                                      g -> g.getMenu().getLobby().type(NAME));
        return List.of(MenuOption.action("option.host", g -> g.getMenu().getLobby().host()),
                       MenuOption.action("option.join", g -> g.getMenu().getLobby().search()),
                       address.offeredWhen(Lobby::canType),
                       name.offeredWhen(Lobby::canType),
                       back);
    }

    /**
     * Returns the options of the page {@code JOIN}: one for each game found, then {@code BACK}.
     *
     * @param back The option that goes back.
     * @return The options.
     */
    static List<MenuOption<Game>> join(MenuOption<Game> back)
    {
        final List<MenuOption<Game>> rows = new ArrayList<>(Search.SHOWN + 1);
        for (int i = 0; i < Search.SHOWN; i++)
        {
            final int index = i;
            final MenuOption<Game> found = MenuOption.text("join.game",
                                                           g -> g.getMenu().getLobby().getFound(index),
                                                           g -> g.getMenu().getLobby().joinFound(index));
            rows.add(found.offeredWhen(g -> g.getMenu().getLobby().countFound() > index));
        }
        rows.add(back);
        return rows;
    }

    /**
     * Returns the options of the lobby.
     *
     * @param back The option that leaves.
     * @return The options.
     */
    static List<MenuOption<Game>> room(MenuOption<Game> back)
    {
        final MenuOption<Game> map = MenuOption.value("option.map",
                                                      g -> g.getMenu().getLobby().getMap(),
                                                      (g, step) -> g.getSession().getHosting().changeMap(step));
        final MenuOption<Game> fog = MenuOption.value("option.fog",
                                                      g -> g.getMenu().getLobby().getFog(),
                                                      (g, step) -> g.getSession().getHosting().changeFog(step));
        final MenuOption<Game> chat = MenuOption.action("option.chat", g -> g.getMenu().getLobby().openChat());
        final MenuOption<Game> start = MenuOption.action("option.start", g -> g.getSession().start());
        return List.of(MenuOption.value("option.faction",
                                        g -> g.getMenu().getLobby().getFaction(),
                                        (g, step) -> g.getMenu().getLobby().toggleFaction()),
                       MenuOption.value("option.ready",
                                        g -> g.getMenu().getLobby().getReady(),
                                        (g, step) -> g.getMenu().getLobby().toggleReady()),
                       map.appliesWhen(Lobby::isHost),
                       fog.appliesWhen(Lobby::isHost),
                       chat.offeredWhen(Lobby::canType).appliesWhen(Lobby::isConnected),
                       start.offeredWhen(Lobby::isHost)
                            .appliesWhen(g -> g.getSession() != null && g.getSession().canStart()),
                       back);
    }

    /**
     * Tells whether the player can type a line: the address, the name and the chat are offered only then (ADR-0291
     * decision 5, ADR-0296).
     *
     * @param game The game.
     * @return {@code true} without the capability of the keyboard, else whether a hardware keyboard is attached.
     */
    private static boolean canType(Game game)
    {
        return game.getControls().canType();
    }

    /**
     * Tells whether the player hosts the lobby.
     *
     * @param game The game.
     * @return {@code true} for the host.
     */
    private static boolean isHost(Game game)
    {
        return game.getSession() != null && game.getSession().getHosting() != null;
    }

    /**
     * Tells whether the player is in the lobby, accepted.
     *
     * @param game The game.
     * @return {@code true} once accepted.
     */
    private static boolean isConnected(Game game)
    {
        return game.getSession() != null && game.getSession().isConnected();
    }

    /**
     * Parses an address typed: {@code host} or {@code host:port}, an IPv6 literal in brackets with a port.
     *
     * @param text The address typed.
     * @return The address, {@link UdpTransport#DEFAULT_PORT} without port.
     * @throws IllegalArgumentException If it is no IP literal or its port is invalid.
     */
    static NetAddress parse(String text)
    {
        String host = text;
        int port = UdpTransport.DEFAULT_PORT;
        final int colon = text.lastIndexOf(COLON);
        if (text.startsWith("["))
        {
            final int close = text.indexOf(']');
            if (close < 0)
            {
                throw new IllegalArgumentException("Bracket not closed: " + text);
            }
            host = text.substring(1, close);
            if (close + 1 < text.length())
            {
                port = Integer.parseInt(text.substring(close + 2));
            }
        }
        else if (colon > 0 && text.indexOf(COLON) == colon)
        {
            host = text.substring(0, colon);
            port = Integer.parseInt(text.substring(colon + 1));
        }
        return NetAddress.parse(host, port);
    }

    /** The game. */
    private final Game game;
    /** The line typed: the name or the address. */
    private final Typist typist = new Typist();
    /** The line built for a text. */
    private final StringBuilder line = new StringBuilder();
    /** What is typed: {@link #NONE}, {@link #NAME} or {@link #ADDRESS}. */
    private int typing = NONE;
    /** The search of the page {@code JOIN}, {@code null} out of it. */
    private Search search;
    /** The key of the message of the page {@code NETWORK}, {@code null} for none. */
    private String message;
    /** The last address typed. */
    private String lastAddress = "";

    /**
     * Creates the pages.
     *
     * @param game The game.
     */
    Lobby(Game game)
    {
        this.game = game;
    }

    /**
     * Hosts a match and opens the lobby; shows why when the port cannot be opened.
     */
    void host()
    {
        try
        {
            game.host();
            message = null;
            game.getMenu().open(MenuScene.ROOM);
        }
        catch (final NetworkException exception)
        {
            game.getLog().log(LogLevel.WARNING, "The port of the host could not be opened", exception);
            game.closeSession();
            message = PORT;
        }
    }

    /**
     * Opens the page {@code JOIN} and its search.
     */
    void search()
    {
        stopSearch();
        search = new Search(game.getLan(), game.getTime(), game.getLog());
        game.getMenu().open(MenuScene.JOIN);
    }

    /**
     * Stops the search of the page {@code JOIN}.
     */
    void stopSearch()
    {
        if (search != null)
        {
            search.close();
            search = null;
        }
    }

    /**
     * Joins a game found.
     *
     * @param index The game.
     */
    void joinFound(int index)
    {
        if (search != null && index < search.size())
        {
            final NetAddress found = search.getAddress(index);
            game.getMenu().back();
            join(found);
        }
    }

    /**
     * Joins a host and opens the lobby; shows why when no transport can be opened.
     *
     * @param host The address of the host.
     */
    private void join(NetAddress host)
    {
        try
        {
            game.join(host);
            message = null;
            game.getMenu().open(MenuScene.ROOM);
        }
        catch (final NetworkException exception)
        {
            game.getLog().log(LogLevel.WARNING, "The game could not be joined", exception);
            game.closeSession();
            message = Session.LOST;
        }
    }

    /**
     * Leaves the lobby: the session closed.
     */
    void leave()
    {
        game.closeSession();
    }

    /**
     * Opens a line to type: the name or the address.
     *
     * @param what {@link #NAME} or {@link #ADDRESS}.
     */
    private void type(int what)
    {
        typing = what;
        if (what == NAME)
        {
            typist.open(game.getSettings().getName(), GameText.CHARACTERS, Session.NAME_LENGTH);
        }
        else
        {
            typist.open(lastAddress, Typist.ADDRESS, Typist.ADDRESS.length() * 2);
        }
    }

    /**
     * Opens the line of the chat of the lobby.
     */
    private void openChat()
    {
        final Session session = game.getSession();
        if (session != null && session.isConnected())
        {
            session.getChat().getTypist().open("", GameText.CHARACTERS, Chat.LENGTH);
        }
    }

    /**
     * Runs a step of the pages: the line typed, the chat, the search, the session; the match opened at its start; the
     * lobby left at the end of the session, its reason shown.
     *
     * @param seconds The step, in seconds.
     * @param page The page shown.
     * @return {@code true} if a line typed took the input of the step.
     */
    boolean update(double seconds, int page)
    {
        final boolean typed = typist.isOpen() ? edit() : chat(page);
        if (search != null)
        {
            search.update(seconds);
        }
        final Session session = game.getSession();
        if (session != null)
        {
            session.update(seconds);
            session.hear(game.getSounds());
            follow(session, page);
        }
        return typed;
    }

    /**
     * Follows the session: the match opened at its start, the lobby left at its end with its reason shown.
     *
     * @param session The session.
     * @param page The page shown.
     */
    private void follow(Session session, int page)
    {
        if (session.getMirror() != null)
        {
            game.getPlay().startNetwork();
        }
        else if (session.getEnd() != null)
        {
            message = session.getEnd();
            game.closeSession();
        }
        if (message != null && game.getSession() == null && page == MenuScene.ROOM)
        {
            game.getMenu().back();
        }
    }

    /**
     * Edits the line typed: {@code ENTER} keeps it, {@code ESC} drops it.
     *
     * @return {@code true}: the line took the input.
     */
    private boolean edit()
    {
        final Controls controls = game.getControls();
        typist.type(controls.getTyped(), controls.wasPressed(Controls.ERASE));
        if (controls.wasPressed(Controls.CONFIRM))
        {
            typist.close();
            confirm();
        }
        else if (controls.wasPressed(Controls.BACK))
        {
            typist.close();
            typing = NONE;
        }
        return true;
    }

    /**
     * Keeps the line typed: the name in the settings, or the address joined.
     */
    private void confirm()
    {
        final String text = typist.getText();
        final int what = typing;
        typing = NONE;
        if (what == NAME)
        {
            game.getSettings().setName(text);
            game.saveSettings();
        }
        else if (!text.isEmpty())
        {
            lastAddress = text;
            try
            {
                join(parse(text));
            }
            catch (final IllegalArgumentException exception)
            {
                game.getLog().log(LogLevel.WARNING, "Not an address", exception);
                message = INVALID;
            }
        }
    }

    /**
     * Types the chat of the lobby: a character typed opens the line, {@code ENTER} sends it, {@code ESC} drops it.
     *
     * @param page The page shown.
     * @return {@code true} if the line took the input.
     */
    private boolean chat(int page)
    {
        final Session session = game.getSession();
        boolean typed = false;
        if (page == MenuScene.ROOM && session != null && session.isConnected())
        {
            final Typist chat = session.getChat().getTypist();
            final Controls controls = game.getControls();
            if (chat.isOpen())
            {
                typed = send(session, chat);
            }
            else if (controls.getTyped().getCount() > 0 && controls.canType())
            {
                chat.open("", GameText.CHARACTERS, Chat.LENGTH);
            }
            if (chat.isOpen())
            {
                chat.type(controls.getTyped(), controls.wasPressed(Controls.ERASE));
                typed = true;
            }
        }
        return typed;
    }

    /**
     * Sends the line of the chat on {@code ENTER}, drops it on {@code ESC}.
     *
     * @param session The session.
     * @param chat The line of the chat, open.
     * @return {@code true} if the line closed.
     */
    private boolean send(Session session, Typist chat)
    {
        final Controls controls = game.getControls();
        final boolean sent = controls.wasPressed(Controls.CONFIRM);
        if (sent && !chat.getText().isEmpty())
        {
            session.say(chat.getText());
        }
        final boolean closed = sent || controls.wasPressed(Controls.BACK);
        if (closed)
        {
            chat.close();
        }
        return closed;
    }

    /**
     * Returns the text of a line typed or kept: the name or the last address.
     *
     * @param what {@link #NAME} or {@link #ADDRESS}.
     * @return The text, with a caret while typed.
     */
    private String show(int what)
    {
        final String shown;
        if (typing == what && typist.isOpen())
        {
            line.setLength(0);
            shown = game.getStrings().append(line, TYPED, typist.getLine()).toString();
        }
        else
        {
            shown = what == NAME ? game.getSettings().getName() : lastAddress;
        }
        return shown;
    }

    /**
     * Tells whether a line is typed on the pages.
     *
     * @return {@code true} while the name, the address or a line of the chat is typed.
     */
    boolean isTyping()
    {
        final Session session = game.getSession();
        return typist.isOpen() || session != null && session.getChat().getTypist().isOpen();
    }

    /**
     * Returns the number of games found.
     *
     * @return The count.
     */
    int countFound()
    {
        return search == null ? 0 : search.size();
    }

    /**
     * Returns the name of a game found.
     *
     * @param index The game.
     * @return The name of its host, empty if none.
     */
    String getFound(int index)
    {
        return search != null && index < search.size() ? search.getName(index) : "";
    }

    /**
     * Returns the faction of the player in the lobby.
     *
     * @return Its text.
     */
    private String getFaction()
    {
        final PlayerInfo player = own();
        return player == null ? "" : game.getStrings().get(Session.factionOf(player).getKey());
    }

    /**
     * Switches the faction of the player in the lobby.
     */
    private void toggleFaction()
    {
        final PlayerInfo player = own();
        if (player != null)
        {
            game.getSession().setFaction(Session.factionOf(player).getOther());
        }
    }

    /**
     * Returns the ready flag of the player in the lobby.
     *
     * @return Its text.
     */
    private String getReady()
    {
        final Session session = game.getSession();
        final boolean ready = session != null && session.isReady(session.getSide());
        return game.getStrings().get(ready ? "lobby.yes" : "lobby.no");
    }

    /**
     * Switches the ready flag of the player in the lobby.
     */
    private void toggleReady()
    {
        final Session session = game.getSession();
        if (own() != null)
        {
            session.setReady(!session.isReady(session.getSide()));
        }
    }

    /**
     * Returns the map of the setup.
     *
     * @return Its text, empty until received.
     */
    private String getMap()
    {
        final Session session = game.getSession();
        final Setup setup = session == null ? null : session.getSetup();
        return setup == null ? "" : game.getStrings().get(setup.map().getKey());
    }

    /**
     * Returns the fog of the setup.
     *
     * @return Its text, empty until received.
     */
    private String getFog()
    {
        final Session session = game.getSession();
        final Setup setup = session == null ? null : session.getSetup();
        return setup == null ? "" : game.getStrings().get(setup.fog().getKey());
    }

    /**
     * Returns the player in the lobby.
     *
     * @return The player, {@code null} until accepted.
     */
    private PlayerInfo own()
    {
        final Session session = game.getSession();
        return session == null ? null : session.getPlayer(session.getSide());
    }

    /**
     * Returns the key of the message of the page {@code NETWORK}.
     *
     * @return The key, {@code null} for none.
     */
    String getMessage()
    {
        return message;
    }

    /**
     * Draws what a page shows under its options: the message of {@code NETWORK}, the search of {@code JOIN}, the
     * players, the addresses and the chat of the lobby.
     *
     * @param text The text drawer.
     * @param page The page shown.
     */
    void render(GameText text, int page)
    {
        final GameStrings strings = game.getStrings();
        final double center = Game.WIDTH / 2.0;
        if (page == MenuScene.NETWORK && message != null)
        {
            text.drawCentered(strings.get(message), center, LINES_Y, 1, MenuScene.EMBER);
        }
        else if (page == MenuScene.JOIN && countFound() == 0)
        {
            text.drawCentered(strings.get("lobby.searching"), center, LINES_Y, 1, MenuScene.ASH);
        }
        else if (page == MenuScene.ROOM && game.getSession() != null)
        {
            renderRoom(text, strings, game.getSession());
        }
    }

    /**
     * Draws the players, the addresses of the host and the chat of the lobby.
     *
     * @param text The text drawer.
     * @param strings The texts.
     * @param session The session.
     */
    private void renderRoom(GameText text, GameStrings strings, Session session)
    {
        if (session.isConnected())
        {
            renderPlayers(text, strings, session);
        }
        else
        {
            text.drawCentered(strings.get("lobby.joining"), Game.WIDTH / 2.0, LINES_Y, 1, MenuScene.ASH);
        }
        final Hosting hosting = session.getHosting();
        if (hosting != null)
        {
            renderAddresses(text, strings, hosting.getAddresses());
        }
        session.getChat().render(text, strings, CHAT_X, CHAT_Y);
    }

    /**
     * Draws the players of the lobby, each in its colour: its name, its faction, ready or not.
     *
     * @param text The text drawer.
     * @param strings The texts.
     * @param session The session.
     */
    private void renderPlayers(GameText text, GameStrings strings, Session session)
    {
        for (int side = 1; side <= Wire.PLAYERS; side++)
        {
            final PlayerInfo player = session.getPlayer(side);
            if (player != null)
            {
                line.setLength(0);
                strings.append(line,
                               PLAYER,
                               player.getName(),
                               strings.get(Session.factionOf(player).getKey()),
                               strings.get(session.isReady(side) ? "lobby.ready" : "lobby.not_ready"));
                text.drawCentered(line, Game.WIDTH / 2.0, LINES_Y + (side - 1.0) * ROW, 1, Minimap.getColor(side));
            }
        }
    }

    /**
     * Draws the addresses of the host, each with its port.
     *
     * @param text The text drawer.
     * @param strings The texts.
     * @param addresses The addresses of the host.
     */
    private void renderAddresses(GameText text, GameStrings strings, List<String> addresses)
    {
        line.setLength(0);
        for (int i = 0; i < addresses.size(); i++)
        {
            if (i > 0)
            {
                line.append(' ');
            }
            line.append(addresses.get(i)).append(COLON).append(UdpTransport.DEFAULT_PORT);
        }
        final String shown = line.toString();
        line.setLength(0);
        strings.append(line, "lobby.address", shown);
        text.drawCentered(line, Game.WIDTH / 2.0, LINES_Y + 2.0 * ROW, 1, MenuScene.ASH);
    }
}
