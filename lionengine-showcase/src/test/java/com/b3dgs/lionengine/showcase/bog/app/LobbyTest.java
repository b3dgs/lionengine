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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.input.TextEdit;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.platform.Clipboard;
import com.b3dgs.lionengine.platform.FakeClipboard;
import com.b3dgs.lionengine.platform.FakeHardwareKeyboard;
import com.b3dgs.lionengine.platform.FakeTextEntry;
import com.b3dgs.lionengine.platform.HardwareKeyboard;
import com.b3dgs.lionengine.platform.TextEntry;
import com.b3dgs.lionengine.showcase.bog.Mirror;
import com.b3dgs.lionengine.showcase.bog.NetworkProbe;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Network play through the menus of two games on a loopback network (real-time-strategy.md, "Network play"; ADR-0288):
 * a host and a player joined by address, the lobby, the start, a unit moved, the chat, the pause page that does not
 * stop the match, and a player leaving; the typed lines offered only with a hardware keyboard (ADR-0291 decision 5,
 * ADR-0296); the addresses typed.
 */
final class LobbyTest
{
    /** The most frames waited for something. */
    private static final int MOST = 600;
    /** The most options of a page. */
    private static final int ROWS = 12;
    /** Label of the address typed. */
    private static final String ADDRESS = "JOIN BY ADDRESS";
    /** Label of the name typed. */
    private static final String NAME = "NAME";
    /** Label of the chat of the lobby. */
    private static final String CHAT = "CHAT";

    /** The game of the host. */
    private Harness host;
    /** The game of the player that joins. */
    private Harness guest;

    /**
     * Closes the games.
     */
    @AfterEach
    void close()
    {
        if (guest != null)
        {
            guest.close();
        }
        if (host != null)
        {
            host.close();
        }
    }

    /**
     * Runs a frame of both games.
     */
    private void frame()
    {
        host.frames(1);
        guest.frames(1);
    }

    /**
     * Runs frames of both games until a condition holds.
     *
     * @param condition The condition.
     */
    private void until(BooleanSupplier condition)
    {
        int frames = 0;
        while (!condition.getAsBoolean())
        {
            assertTrue(frames < MOST, "Not reached within " + MOST + " frames");
            frame();
            frames++;
        }
    }

    /**
     * Returns the place of a unit in the frame of a game.
     *
     * @param scene The scene of the match.
     * @param id The unit.
     * @return The pointer coordinates over it.
     */
    private static double[] place(PlayScene scene, long id)
    {
        final Lens lens = scene.getView().getLens();
        final Transformable position = scene.getMatch().getBoard().getPosition(id);
        return new double[]
        {
            Lens.X + lens.toViewX(position.getX()) + 0.5, Lens.Y + lens.toViewY(position.getY() + Picking.BODY)
        };
    }

    /**
     * Returns the labels of the options offered on the page shown, reached by the keys.
     *
     * @param game The game.
     * @return The labels.
     */
    private static Set<String> labels(Harness game)
    {
        final Set<String> labels = new HashSet<>();
        for (int i = 0; i < ROWS; i++)
        {
            labels.add(game.menu().getChosen());
            game.tap(Key.DOWN);
        }
        return labels;
    }

    /**
     * Moves the choice of the menu down to an option.
     *
     * @param game The game.
     * @param label The label of the option.
     */
    private static void choose(Harness game, String label)
    {
        for (int i = 0; i < ROWS && !label.equals(game.menu().getChosen()); i++)
        {
            game.tap(Key.DOWN);
        }
        assertEquals(label, game.menu().getChosen());
    }

    /**
     * Hosts from the menu, joins by address from the other game, makes both ready, starts the match.
     */
    private void meet()
    {
        meet(null);
    }

    /**
     * Hosts from the menu, joins by address from the other game, makes both ready, starts the match.
     *
     * @param keyboard The capability of the keyboard of the host, {@code null} for none.
     */
    private void meet(HardwareKeyboard keyboard)
    {
        host = new Harness(false, false, keyboard);
        guest = new Harness(false);
        final Loopback lan = new Loopback(Loopback.LAN, host.getTime());
        host.getGame().setLan(lan);
        guest.getGame().setLan(lan);
        host.tap(Key.DOWN, 2);
        host.tap(Key.ENTER);
        assertEquals(MenuScene.NETWORK, host.menu().getPage());
        host.tap(Key.ENTER);
        assertEquals(MenuScene.ROOM, host.menu().getPage());
        guest.tap(Key.DOWN, 2);
        guest.tap(Key.ENTER);
        guest.tap(Key.DOWN, 2);
        assertEquals("JOIN BY ADDRESS", guest.menu().getChosen());
        guest.tap(Key.ENTER);
        guest.type(lan.getServer().getHost());
        guest.tap(Key.ENTER);
        assertEquals(MenuScene.ROOM, guest.menu().getPage());
        final Session joined = guest.getGame().getSession();
        until(() -> joined.isConnected() && joined.getPlayer(2) != null && joined.getSetup() != null);
        assertEquals(UdpTransport.DEFAULT_PORT, joined.getClient().getConfig().getServer().getPort());
        assertEquals("PLAYER 2", joined.getPlayer(2).getName());
        assertEquals(2, joined.getSide());
        guest.tap(Key.DOWN);
        assertEquals("READY", guest.menu().getChosen());
        guest.tap(Key.ENTER);
        host.tap(Key.DOWN);
        host.tap(Key.ENTER);
        final Session hosting = host.getGame().getSession();
        until(hosting::canStart);
        choose(host, "START");
        host.tap(Key.ENTER);
        until(() -> host.getGame().getScenes().getActive() instanceof PlayScene
                    && guest.getGame().getScenes().getActive() instanceof PlayScene
                    && NetworkProbe.isShown(joined.getMirror())
                    && !NetworkProbe.isHeld(hosting.getHosting().getReferee()));
    }

    /**
     * A unit of the player that joined, moved by a right click, moves on both views; a line of the chat reaches the
     * host; the pause page of network play does not stop the match; the player leaves and the host wins.
     */
    @Test
    void testMatch()
    {
        meet();
        final PlayScene hostScene = host.play();
        final PlayScene guestScene = guest.play();
        assertTrue(guestScene.isNetworked());
        assertEquals(2, guestScene.getMatch().getPlayer());
        final long unit = Duel.units(guestScene.getMatch(), 2)[0];
        final Mirror hostView = host.getGame().getSession().getMirror();
        final int networkId = NetworkProbe.networkIdOf(guest.getGame().getSession().getMirror(), unit);
        final long shown = hostView.getClientWorld().findObject(networkId);
        final double startX = hostScene.getMatch().getBoard().getPosition(shown).getX();
        final double[] at = place(guestScene, unit);
        guest.click(PointerButton.LEFT, at[0], at[1]);
        assertEquals(1, guestScene.getSelection().size());
        guest.click(PointerButton.RIGHT, at[0] - Lens.SCALE * 3.0, at[1]);
        until(() -> Math.abs(hostScene.getMatch().getBoard().getPosition(shown).getX() - startX) > 1.0
                    && Math.abs(guestScene.getMatch().getBoard().getPosition(unit).getX() - startX) > 1.0);
        assertEquals(1, NetworkProbe.receivedBy(host.getGame().getSession().getHosting().getReferee()));

        guest.tap(Key.ENTER);
        guest.type("HELLO");
        guest.tap(Key.ENTER);
        final Chat chat = host.getGame().getSession().getChat();
        until(() -> chat.getCount() > 0);
        assertEquals("HELLO", chat.getText(0));

        host.tap(Key.P);
        assertFalse(hostScene.isPaused());
        host.tap(Key.ESCAPE);
        assertTrue(hostScene.isPaused());
        assertEquals("RESUME", hostScene.getPause().getChosen());
        final double time = hostScene.getMatch().getTime();
        host.frames(Harness.SECOND);
        assertTrue(hostScene.getMatch().getTime() > time + 0.5);
        host.tap(Key.ESCAPE);
        assertFalse(hostScene.isPaused());

        guest.tap(Key.ESCAPE);
        guest.tap(Key.ESCAPE);
        assertTrue(guestScene.isPaused());
        guest.tap(Key.DOWN, 2);
        assertEquals("LEAVE", guestScene.getPause().getChosen());
        guest.tap(Key.ENTER);
        guest.frames(1);
        assertEquals(MenuScene.MAIN, guest.menu().getPage());
        assertNull(guest.getGame().getSession());
        until(() -> hostScene.getBanner().isShown());
        assertEquals("VICTORY", hostScene.getBanner().getTitle());
        assertEquals("YOUR OPPONENT LEFT", hostScene.getBanner().getNote());
        assertNotNull(host.getGame().getSession());
    }

    /**
     * The page {@code NETWORK}: the name typed and kept in the settings, an address that is no IP literal refused
     * with its message; the page {@code JOIN} lists the game of a host of the local network and joins it.
     */
    @Test
    void testPages()
    {
        host = new Harness(false);
        guest = new Harness(false);
        final Loopback lan = new Loopback(Loopback.LAN, host.getTime());
        host.getGame().setLan(lan);
        guest.getGame().setLan(lan);
        guest.tap(Key.DOWN, 2);
        guest.tap(Key.ENTER);
        guest.tap(Key.DOWN, 3);
        assertEquals("NAME", guest.menu().getChosen());
        guest.tap(Key.ENTER);
        assertTrue(guest.getGame().getMenu().getLobby().isTyping());
        guest.tap(Key.BACKSPACE, Settings.DEFAULT_NAME.length());
        guest.type("bog bone!");
        assertEquals("BOG BONE!_", guest.menu().getValue(3));
        guest.tap(Key.ENTER);
        assertFalse(guest.getGame().getMenu().getLobby().isTyping());
        assertEquals("BOG BONE!", guest.getGame().getSettings().getName());
        assertEquals("BOG BONE!", guest.menu().getValue(3));
        guest.tap(Key.UP);
        guest.tap(Key.ENTER);
        guest.type("1.2.3");
        guest.tap(Key.ENTER);
        assertEquals(MenuScene.NETWORK, guest.menu().getPage());
        assertEquals("lobby.invalid", guest.getGame().getMenu().getLobby().getMessage());
        assertEquals("1.2.3", guest.menu().getValue(2));

        host.tap(Key.DOWN, 2);
        host.tap(Key.ENTER);
        host.tap(Key.ENTER);
        assertEquals(MenuScene.ROOM, host.menu().getPage());
        guest.tap(Key.UP);
        assertEquals("JOIN", guest.menu().getChosen());
        guest.tap(Key.ENTER);
        assertEquals(MenuScene.JOIN, guest.menu().getPage());
        until(() -> guest.getGame().getMenu().getLobby().countFound() == 1);
        frame();
        assertEquals("GAME", guest.menu().getLabel(0));
        assertEquals(Settings.DEFAULT_NAME, guest.menu().getValue(0));
        guest.tap(Key.UP);
        assertEquals("GAME", guest.menu().getChosen());
        guest.tap(Key.ENTER);
        assertEquals(MenuScene.ROOM, guest.menu().getPage());
        final Session joined = guest.getGame().getSession();
        until(() -> joined.isConnected() && joined.getPlayer(2) != null);
        assertEquals("BOG BONE!", joined.getPlayer(2).getName());
        guest.tap(Key.ESCAPE);
        assertEquals(MenuScene.NETWORK, guest.menu().getPage());
        assertNull(guest.getGame().getSession());
        until(() -> host.getGame().getSession().getPlayer(2) == null);
        assertEquals(1, host.getGame().getSession().getDeparted());
    }

    /**
     * While the platform tells that no hardware keyboard is attached, the page {@code NETWORK} does not offer
     * {@code JOIN BY ADDRESS} and {@code NAME} and the lobby does not offer {@code CHAT}; they are offered again once
     * one is attached, and always without the capability (ADR-0291 decision 5, ADR-0296).
     */
    @Test
    void testTypedLinesNeedKeyboard()
    {
        final FakeHardwareKeyboard keyboard = new FakeHardwareKeyboard(false);
        host = new Harness(false, true, keyboard);
        guest = new Harness(false, true);
        host.getGame().setLan(new Loopback(Loopback.LAN, host.getTime()));
        for (final Harness game : new Harness[]
        {
            host, guest
        })
        {
            game.tap(Key.DOWN, 2);
            game.tap(Key.ENTER);
            assertEquals(MenuScene.NETWORK, game.menu().getPage());
        }
        assertEquals(Set.of("HOST", "JOIN", "BACK"), labels(host));
        assertEquals(Set.of("HOST", "JOIN", ADDRESS, NAME, "BACK"), labels(guest));
        keyboard.setAttached(true);
        host.frames(1);
        assertEquals(Set.of("HOST", "JOIN", ADDRESS, NAME, "BACK"), labels(host));
        keyboard.setAttached(false);
        host.frames(1);
        assertFalse(labels(host).contains(NAME));

        choose(host, "HOST");
        host.tap(Key.ENTER);
        assertEquals(MenuScene.ROOM, host.menu().getPage());
        until(() -> host.getGame().getSession().isConnected());
        assertFalse(labels(host).contains(CHAT));
        host.type("A");
        assertFalse(host.getGame().getChatLine().isOpen());
        keyboard.setAttached(true);
        host.frames(1);
        assertTrue(labels(host).contains(CHAT));
    }

    /**
     * In a match, {@code ENTER} does not open the chat while the platform tells that no hardware keyboard is attached;
     * it opens it once one is attached, and a line open when the keyboard goes is typed and dropped as before.
     */
    @Test
    void testMatchChatNeedsKeyboard()
    {
        final FakeHardwareKeyboard keyboard = new FakeHardwareKeyboard(false);
        meet(keyboard);
        final ChatLine chat = host.getGame().getChatLine();
        host.tap(Key.ENTER);
        assertFalse(chat.isOpen());
        keyboard.setAttached(true);
        host.tap(Key.ENTER);
        assertTrue(chat.isOpen());
        keyboard.setAttached(false);
        host.type("HI");
        assertEquals("HI", chat.getText());
        host.tap(Key.ESCAPE);
        assertFalse(chat.isOpen());
    }

    /**
     * The line of the chat is a text field: typed in the lobby from its first character, in capitals, corrected in its
     * middle, copied and pasted, left open by a click elsewhere, and sent; one of spaces is not. The keyboard of the
     * platform is asked for while it is open. It closes with the session.
     */
    @Test
    void testChatLine()
    {
        host = new Harness(false);
        guest = new Harness(false);
        final FakeTextEntry entry = new FakeTextEntry();
        final FakeClipboard clipboard = new FakeClipboard();
        host.getPlatform().setCapability(TextEntry.class, entry);
        host.getPlatform().setCapability(Clipboard.class, clipboard);
        host.getGame().setLan(new Loopback(Loopback.LAN, host.getTime()));
        host.tap(Key.DOWN, 2);
        host.tap(Key.ENTER, 2);
        until(() -> host.getGame().getSession().isConnected());
        final ChatLine line = host.getGame().getChatLine();
        final Chat chat = host.getGame().getSession().getChat();

        host.type("helo~");
        assertTrue(line.isOpen());
        assertTrue(entry.isStarted());
        assertEquals("HELO", line.getText());
        host.tap(Key.LEFT);
        host.type("l");
        assertEquals("HELLO", line.getText());
        host.click(PointerButton.LEFT, 1.0, 1.0);
        assertTrue(line.isOpen());
        assertEquals(MenuScene.ROOM, host.menu().getPage());
        host.getGame().getInput().edit(TextEdit.SELECT_ALL);
        host.getGame().getInput().edit(TextEdit.CUT);
        host.frames(1);
        assertEquals("HELLO", clipboard.getText());
        assertEquals("", line.getText());
        host.getGame().getInput().paste("well met, hello");
        host.frames(1);
        host.tap(Key.ENTER);
        assertFalse(line.isOpen());
        assertFalse(entry.isStarted());
        until(() -> chat.getCount() == 1);
        assertEquals("WELL MET, HELLO", chat.getText(0));

        host.type(" ");
        assertTrue(line.isOpen());
        host.tap(Key.ENTER);
        assertFalse(line.isOpen());
        host.type("bye");
        host.tap(Key.ESCAPE);
        assertFalse(line.isOpen());
        assertEquals(MenuScene.ROOM, host.menu().getPage());
        host.frames(Harness.SECOND);
        assertEquals(1, chat.getReceived());

        host.type("later");
        host.getGame().closeSession();
        assertFalse(line.isOpen());
        assertFalse(entry.isStarted());
    }

    /**
     * An address typed: a host alone on the default port, a host and a port, an IPv6 literal in brackets with a port;
     * a host name refused.
     */
    @Test
    void testAddress()
    {
        assertEquals(UdpTransport.DEFAULT_PORT, Lobby.parse("192.168.1.5").getPort());
        assertEquals("192.168.1.5", Lobby.parse("192.168.1.5").getHost());
        assertEquals(20_000, Lobby.parse("10.0.0.2:20000").getPort());
        assertEquals(20_001, Lobby.parse("[::1]:20001").getPort());
        assertEquals(UdpTransport.DEFAULT_PORT, Lobby.parse("::1").getPort());
        assertArrayEquals(new int[]
        {
            UdpTransport.DEFAULT_PORT
        }, new int[]
        {
            Lobby.parse("[::1]").getPort()
        });
        assertThrows(IllegalArgumentException.class, () -> Lobby.parse("BAD"));
    }
}
