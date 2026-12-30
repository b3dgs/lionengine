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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Phase;
import com.b3dgs.lionengine.showcase.ridge.app.net.SecureLink;
import com.b3dgs.lionengine.showcase.ridge.app.net.Trouble;

/**
 * Tests the match between two machines: two whole games joined by a network in memory, played by their keys only
 * (ADR-0576).
 */
final class DuelSceneTest
{
    /** Steps after which a state is never reached. */
    private static final int LIMIT = 60_000;
    /** Steps for the network to tell something. */
    private static final int SOON = 60;
    /** Steps a shot is charged. */
    private static final int CHARGE = 40;

    /** The machine that hosts. */
    private RidgeRig host;
    /** The network in memory. */
    private Loopback network;
    /** The machine that joins. */
    private RidgeRig guest;

    /**
     * Joins two games by a network.
     */
    @BeforeEach
    void create()
    {
        host = new RidgeRig();
        guest = new RidgeRig();
        network = new Loopback(host.getGame().getTime());
        host.getGame().getDuels().setLink(new SecureLink(network, host.getGame().getTime()));
        guest.getGame().getDuels().setLink(new SecureLink(network, guest.getGame().getTime()));
    }

    /**
     * Closes both.
     */
    @AfterEach
    void close()
    {
        guest.close();
        host.close();
    }

    /**
     * Runs both machines.
     *
     * @param count The number of steps.
     */
    private void frames(int count)
    {
        for (int i = 0; i < count; i++)
        {
            host.frames(1);
            guest.frames(1);
        }
    }

    /**
     * Runs both machines until a state.
     *
     * @param state The state.
     */
    private void until(BooleanSupplier state)
    {
        for (int i = 0; i < LIMIT && !state.getAsBoolean(); i++)
        {
            frames(1);
        }
        assertTrue(state.getAsBoolean());
    }

    /**
     * Presses a key for one step.
     *
     * @param rig The machine.
     * @param code The key.
     */
    private void tap(RidgeRig rig, int code)
    {
        hold(rig, code, 1);
    }

    /**
     * Holds a key while both machines run.
     *
     * @param rig The machine.
     * @param code The key.
     * @param count The number of steps.
     */
    private void hold(RidgeRig rig, int code, int count)
    {
        rig.getGame().getInput().press(code);
        frames(count);
        rig.getGame().getInput().release(code);
        frames(1);
    }

    /**
     * Returns the match over the network of a machine.
     *
     * @param rig The machine.
     * @return The scene.
     */
    private static DuelScene getDuel(RidgeRig rig)
    {
        return assertInstanceOf(DuelScene.class, rig.getGame().getScenes().getActive());
    }

    /**
     * Hosts on a machine, finds the game on the other one and joins it.
     */
    private void join()
    {
        host.openPage(Options.NETWORK);
        host.choose(Options.HOST);
        host.tap(Key.ENTER);
        host.frames(1);
        assertEquals(0, getDuel(host).getNumber());
        assertTrue(host.isDrawn("WAITING FOR AN OPPONENT...", 0xFFFFF6E0));

        guest.openPage(Options.NETWORK);
        assertTrue(guest.isShown("net.searching", Palette.CREAM));
        until(() -> guest.getGame().getDuels().getCount() == 1);
        frames(1);
        assertTrue(guest.getMenu().getValue(1).startsWith("RIDGE "));
        guest.choose(Options.JOIN);
        tap(guest, Key.ENTER);
        until(() -> getDuel(host).getNumber() == 1 && getDuel(guest).getNumber() == 1);
    }

    /**
     * Plays until a crew aims, on both machines.
     *
     * @param crew The crew.
     */
    private void awaitTurn(int crew)
    {
        until(() -> isAiming(host, crew) && isAiming(guest, crew));
    }

    /**
     * Tells whether a crew aims.
     *
     * @param rig The machine.
     * @param crew The crew.
     * @return {@code true} if it does.
     */
    private static boolean isAiming(RidgeRig rig, int crew)
    {
        final Match match = getDuel(rig).getMatch();
        return match.getPhase() == Phase.AIM && match.getCrew() == crew;
    }

    /**
     * Tests a turn: each machine moves its own crew only, and both play the same steps.
     */
    @Test
    void testTurn()
    {
        host.getGame().getSettings().cycleLand(1);
        join();
        final Match first = getDuel(host).getMatch();
        final Match second = getDuel(guest).getMatch();
        assertEquals(first.getLandscape(), second.getLandscape());
        final String code = host.getGame().getDuels().getCode();
        assertTrue(code.matches("[0-9A-F]{4}-[0-9A-F]{4}"), code);
        assertTrue(host.isDrawn("YOU LEAD THE RUSSETS   CODE " + code, Palette.CREAM));
        assertTrue(guest.isDrawn("YOU LEAD THE DAMSONS   CODE " + code, Palette.CREAM));

        awaitTurn(0);
        final double angle = first.getCart(first.getPlayer()).getAngle();
        hold(guest, Key.UP, SOON);
        assertEquals(angle, first.getCart(first.getPlayer()).getAngle());
        hold(host, Key.UP, 10);
        frames(SOON);
        assertTrue(first.getCart(first.getPlayer()).getAngle() > angle);
        assertEquals(first.getCart(first.getPlayer()).getAngle(), second.getCart(first.getPlayer()).getAngle());
    }

    /**
     * Tests a whole match: it ends the same way on both machines, both can watch it again, and the host starts the next
     * one.
     */
    @Test
    void testMatch()
    {
        join();
        final Match first = getDuel(host).getMatch();
        final Match second = getDuel(guest).getMatch();
        awaitTurn(0);
        while (first.getPhase() != Phase.OVER)
        {
            final RidgeRig shooter = first.getCrew() == 0 ? host : guest;
            hold(shooter, Key.SPACE, CHARGE);
            until(() -> first.getPhase() != Phase.AIM);
            until(() -> first.getPhase() == Phase.AIM || first.getPhase() == Phase.OVER);
        }
        until(() -> second.getPhase() == Phase.OVER);
        assertEquals(first.getHash(), second.getHash());
        assertEquals(first.getWinner(), second.getWinner());
        assertTrue(host.getGame().getShelf().hasLast());
        assertTrue(guest.getGame().getShelf().hasLast());

        until(() -> getDuel(host).isAgainOffered() && getDuel(guest).isAgainOffered());
        assertTrue(host.isShown("play.again", Palette.CREAM));
        assertTrue(guest.isDrawn("THE HOST STARTS THE NEXT MATCH   ESC: MENU", Palette.CREAM));
        tap(guest, Key.ENTER);
        frames(SOON);
        assertEquals(1, getDuel(guest).getNumber());
        tap(host, Key.ENTER);
        until(() -> getDuel(host).getNumber() == 2 && getDuel(guest).getNumber() == 2);
        assertEquals(Phase.READY, second.getPhase());
        assertNull(host.getGame().getDuels().getRoom().getTrouble());
        assertNull(guest.getGame().getDuels().getRoom().getTrouble());
    }

    /**
     * Tests that a player is asked before it leaves, that the match goes on meanwhile, and that the other one is told.
     */
    @Test
    void testLeave()
    {
        join();
        awaitTurn(0);
        final Match match = getDuel(guest).getMatch();
        final double clock = match.getClock();
        tap(guest, Key.ESCAPE);
        frames(SOON);
        assertTrue(guest.isShown("net.leave", Palette.CREAM));
        assertTrue(match.getClock() < clock);
        tap(guest, Key.ESCAPE);
        assertFalse(guest.isShown("net.leave", Palette.CREAM));
        tap(guest, Key.P);
        tap(guest, Key.ENTER);
        assertEquals(MenuPages.MAIN, guest.getMenu().getPage());
        assertNull(guest.getGame().getDuels().getRoom());
        until(() -> host.getGame().getDuels().getRoom().getTrouble() != null);
        frames(1);
        assertEquals(Trouble.LEFT, host.getGame().getDuels().getRoom().getTrouble());
        assertTrue(host.isDrawn("THE OPPONENT LEFT   ESC: MENU", Palette.CREAM));
        tap(host, Key.ENTER);
        assertNotNull(getDuel(host));
        tap(host, Key.ESCAPE);
        assertEquals(MenuPages.MAIN, host.getMenu().getPage());
    }

    /**
     * Tests that a machine waits for the late one, tells it, and gives up when it is gone for good.
     */
    @Test
    void testSilent()
    {
        join();
        frames(SOON);
        host.frames(SOON);
        final long hash = getDuel(host).getMatch().getHash();
        host.frames(SOON);
        assertEquals(hash, getDuel(host).getMatch().getHash());
        assertTrue(host.isShown("net.late", Palette.CREAM));
        frames(SOON);
        assertFalse(host.isShown("net.late", Palette.CREAM));
        host.until(() -> host.getGame().getDuels().getRoom().getTrouble() == Trouble.SILENT);
        host.frames(1);
        assertTrue(host.isDrawn("CONNECTION LOST   ESC: MENU", Palette.CREAM));
    }

    /**
     * Tests that a second host of the same machine is refused, and told on the page.
     */
    @Test
    void testClosed()
    {
        host.openPage(Options.NETWORK);
        host.choose(Options.HOST);
        host.tap(Key.ENTER);
        assertNotNull(getDuel(host));
        guest.openPage(Options.NETWORK);
        guest.choose(Options.HOST);
        guest.tap(Key.ENTER);
        guest.frames(1);
        assertEquals(MenuPages.NETWORK, guest.getMenu().getPage());
        assertTrue(guest.isShown("trouble.closed", Palette.CREAM));
        host.tap(Key.ESCAPE);
        assertEquals(MenuPages.MAIN, host.getMenu().getPage());
        guest.tap(Key.ENTER);
        assertNotNull(getDuel(guest));
    }

    /**
     * Tests that a machine that speaks in the clear never joins an encrypted match: the host does not hear it.
     */
    @Test
    void testClear()
    {
        guest.getGame().getDuels().setLink(network);
        host.openPage(Options.NETWORK);
        host.choose(Options.HOST);
        host.tap(Key.ENTER);
        guest.openPage(Options.NETWORK);
        until(() -> guest.getGame().getDuels().getCount() == 1);
        guest.choose(Options.JOIN);
        tap(guest, Key.ENTER);
        until(() -> guest.getGame().getDuels().getRoom().getTrouble() != null);
        assertEquals(Trouble.SILENT, guest.getGame().getDuels().getRoom().getTrouble());
        assertEquals(0, getDuel(host).getNumber());
        assertEquals("", guest.getGame().getDuels().getCode());
    }

    /**
     * Tests the menu of a platform without network, and the one of a platform that has it.
     */
    @Test
    void testDisabled()
    {
        host.getGame().getDuels().setLink(null);
        host.frames(1);
        assertEquals(6, host.getMenu().size());
        host.getGame().enableNetwork();
        host.frames(1);
        assertEquals(7, host.getMenu().size());
    }
}
