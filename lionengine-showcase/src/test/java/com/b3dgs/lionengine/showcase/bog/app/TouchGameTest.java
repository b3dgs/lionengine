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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.showcase.bog.Board;
import com.b3dgs.lionengine.showcase.bog.Building;
import com.b3dgs.lionengine.showcase.bog.Kind;
import com.b3dgs.lionengine.showcase.bog.Level;
import com.b3dgs.lionengine.showcase.bog.Match;
import com.b3dgs.lionengine.showcase.bog.MatchProbe;
import com.b3dgs.lionengine.showcase.bog.NetworkProbe;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.traits.Transformable;
import com.b3dgs.lionengine.ui.Widget;

/**
 * Headless tests of Bog and Bone played by touch, as on Android (real-time-strategy.md, "Touch play"; ADR-0290): the
 * menus by a finger and the back key, a tap selecting the nearest own unit and a tap ordering, a double tap, a held
 * finger drawing a box, a moved finger dragging the view, the edges not scrolling, the minimap by a tap and a drag, the
 * panel by taps with a long press showing a tooltip and activating nothing, the targetings of the panel given by a
 * tap, and a match played by taps to its end (REQ-DOC-001).
 */
final class TouchGameTest
{
    /** Left of the labels of the menu, a little inside, in pixels. */
    private static final double MENU_X = 200.0;
    /** Top of the text of the first row of the menu, in pixels. */
    private static final double MENU_TOP = 104.0;
    /** Left of the labels of the pause page, a little inside, in pixels. */
    private static final double PAUSE_X = 350.0;
    /** Top of the text of the first row of the pause page, in pixels. */
    private static final double PAUSE_TOP = 168.0;
    /** Height of a row of the menus, in pixels. */
    private static final double ROW = 19.0;
    /** Row of {@code PLAY} on the main page: the faction, the computer, the map and one empty row are above it. */
    private static final int PLAY_ROW = 4;
    /** Row of {@code OPTIONS} on the main page. */
    private static final int OPTIONS_ROW = 7;
    /** Row of {@code NETWORK} on the main page. */
    private static final int NETWORK_ROW = 6;
    /** Row of {@code JOIN} on the network page and of {@code READY} in the lobby. */
    private static final int JOIN_ROW = 1;
    /** The most frames waited for the network. */
    private static final int MOST = 600;
    /** Row of {@code SURRENDER} on the pause page. */
    private static final int SURRENDER_ROW = 1;
    /** Frames a finger is held for a box: a few more than its time. */
    private static final int HOLD = (int) Math.ceil(Gesture.HOLD * Harness.SECOND) + 3;
    /** Frames a finger is held on a button for its tooltip: a few more than the delay of the panel. */
    private static final int LONG_PRESS = 34;
    /** Distance of a tap to the body of a worker, beyond the reach of a click and within the reach of a tap, in pixels. */
    private static final double BESIDE = 9.0;
    /** Precision of a position of the camera, in meters. */
    private static final double EPSILON = 1E-6;

    /** The game, played by touch. */
    private Harness harness;
    /** The game of a desktop host, {@code null} out of network play. */
    private Harness host;

    /**
     * Creates the test.
     */
    TouchGameTest()
    {
        super();
    }

    /**
     * Creates and starts the game played by touch, the menu shown.
     */
    @BeforeEach
    void start()
    {
        harness = new Harness(false, true);
    }

    /**
     * Closes the game.
     */
    @AfterEach
    void close()
    {
        harness.close();
        if (host != null)
        {
            host.close();
        }
    }

    /**
     * Puts the finger on the frame, as the touch adapter posts it: the first finger is the left button too.
     *
     * @param x The horizontal position, in pixels.
     * @param y The vertical position, in pixels.
     */
    private void down(double x, double y)
    {
        final InputState input = harness.getGame().getInput();
        input.setPointer(0, x, y, true);
        input.press(PointerButton.LEFT);
        harness.frames(1);
    }

    /**
     * Moves the finger held.
     *
     * @param x The horizontal position, in pixels.
     * @param y The vertical position, in pixels.
     */
    private void move(double x, double y)
    {
        harness.getGame().getInput().setPointer(0, x, y, true);
        harness.frames(1);
    }

    /**
     * Lifts the finger: its pointer keeps its last position, outside the frame.
     */
    private void up()
    {
        final InputState input = harness.getGame().getInput();
        input.setPointer(0, input.getPointerX(0), input.getPointerY(0), false);
        input.release(PointerButton.LEFT);
        harness.frames(1);
    }

    /**
     * Taps a place: the finger down for two frames, then lifted.
     *
     * @param at The place, {@code x, y} in pixels.
     */
    private void tap(double[] at)
    {
        down(at[0], at[1]);
        harness.frames(1);
        up();
    }

    /**
     * Holds the finger still on a place, then lifts it.
     *
     * @param at The place, {@code x, y} in pixels.
     * @param frames The frames it is held.
     */
    private void hold(double[] at, int frames)
    {
        down(at[0], at[1]);
        harness.frames(frames);
        up();
    }

    /**
     * Returns a row of a menu.
     *
     * @param x The horizontal position, in pixels.
     * @param top The top of the text of the first row, in pixels.
     * @param row The row.
     * @return The place, {@code x, y} in pixels.
     */
    private static double[] row(double x, double top, int row)
    {
        return new double[]
        {
            x, top + row * ROW + ROW / 2.0 - 2.0
        };
    }

    /**
     * Starts a match by a tap on {@code PLAY}.
     *
     * @return The match scene.
     */
    private PlayScene play()
    {
        tap(row(MENU_X, MENU_TOP, PLAY_ROW));
        harness.frames(1);
        return harness.play();
    }

    /**
     * Returns the place of the frame where a unit is drawn, at the middle of its body.
     *
     * @param scene The scene.
     * @param id The unit.
     * @return The place, {@code x, y} in pixels.
     */
    private static double[] place(PlayScene scene, long id)
    {
        final Transformable position = scene.getMatch().getBoard().getPosition(id);
        return at(scene, position.getX(), position.getY() + Picking.BODY);
    }

    /**
     * Returns the place of the frame of a point of the world.
     *
     * @param scene The scene.
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @return The place, {@code x, y} in pixels.
     */
    private static double[] at(PlayScene scene, double x, double y)
    {
        final Lens lens = scene.getView().getLens();
        return new double[]
        {
            Lens.X + lens.toViewX(x) + 0.5, Lens.Y + lens.toViewY(y) + 0.5
        };
    }

    /**
     * Returns the middle of a command of the panel shown.
     *
     * @param scene The scene.
     * @param id The command.
     * @return The place, {@code x, y} in pixels.
     */
    private static double[] button(PlayScene scene, String id)
    {
        final Widget widget = scene.getPanel().getDeck().getButton(id);
        assertNotNull(widget, id);
        return new double[]
        {
            widget.getX() + widget.getWidth() / 2.0, widget.getY() + widget.getHeight() / 2.0
        };
    }

    /**
     * Returns the units of the player.
     *
     * @param match The match.
     * @return The units, in the order of the board.
     */
    private static long[] own(Match match)
    {
        final Query units = match.getBoard().getUnits();
        int count = 0;
        final long[] found = new long[units.getCount()];
        for (int i = 0; i < units.getCount(); i++)
        {
            if (match.getBoard().getUnit(units.getId(i)).getSide() == Match.PLAYER)
            {
                found[count] = units.getId(i);
                count++;
            }
        }
        return Arrays.copyOf(found, count);
    }

    /**
     * Returns the own unit nearest a place of the frame, from the middle of its body.
     *
     * @param scene The scene.
     * @param place The place, in pixels.
     * @return The unit and its distance, in pixels.
     */
    private static double[] nearest(PlayScene scene, double[] place)
    {
        double best = Double.MAX_VALUE;
        long found = Board.NONE;
        for (final long id : own(scene.getMatch()))
        {
            final double[] body = place(scene, id);
            final double distance = Math.hypot(body[0] - place[0], body[1] - place[1]);
            if (distance < best)
            {
                best = distance;
                found = id;
            }
        }
        return new double[]
        {
            found, best
        };
    }

    /**
     * Returns the town hall of the player.
     *
     * @param match The match.
     * @return The town hall.
     */
    private static Building hall(Match match)
    {
        return match.getBoard().getBuilding(match.getBoard().getBuildings().getId(0));
    }

    /**
     * Returns the middle of the roof of the town hall of the player.
     *
     * @param scene The scene.
     * @return The place, {@code x, y} in pixels.
     */
    private static double[] roof(PlayScene scene)
    {
        final Building hall = hall(scene.getMatch());
        final double middle = hall.getKind().getSize() / 2.0;
        return at(scene, hall.getCellX() + middle, hall.getCellY() + middle);
    }

    /**
     * The menus by a finger: a tap opens the options, the back key goes back, a tap on {@code PLAY} starts a match; the
     * page of the keys is not offered.
     */
    @Test
    void testMenus()
    {
        tap(row(MENU_X, MENU_TOP, OPTIONS_ROW));
        assertEquals(MenuScene.OPTIONS, harness.menu().getPage());
        harness.tap(Key.BACK);
        assertEquals(MenuScene.MAIN, harness.menu().getPage());
        final PlayScene scene = play();
        assertNotNull(scene.getMatch());
        assertFalse(harness.getGame().getPointer().isDrawn());
    }

    /**
     * A tap beside an own unit, beyond the reach of a click and within {@value Selection#TAP} pixels, selects it alone;
     * a tap on the ground then gives it the order of a right click there, the selection kept; a tap on the ground
     * without own units selected empties the selection.
     */
    @Test
    void testTapSelectsAndOrders()
    {
        final PlayScene scene = play();
        final Match match = scene.getMatch();
        final double[] worker = place(scene, own(match)[0]);
        final double[] beside =
        {
            worker[0], worker[1] + BESIDE
        };
        final double[] found = nearest(scene, beside);
        assertTrue(found[1] > Picking.PICK_RADIUS * Lens.SCALE && found[1] <= Selection.TAP, () -> "" + found[1]);
        tap(beside);
        assertEquals(1, scene.getSelection().size());
        final long unit = (long) found[0];
        assertTrue(scene.getSelection().contains(unit));
        assertTrue(scene.getSelection().isCommanding());

        final Transformable position = match.getBoard().getPosition(unit);
        final double x = position.getX();
        tap(new double[]
        {
            worker[0] + Lens.SCALE * 4.0, worker[1] - Lens.SCALE * 2.0
        });
        harness.frames(Harness.SECOND);
        assertEquals(MatchProbe.MOVE, MatchProbe.mindOf(match, unit));
        assertNotEquals(x, position.getX());
        assertEquals(1, scene.getSelection().size());

        harness.tap(Key.BACK);
        assertEquals(0, scene.getSelection().size());
        tap(roof(scene));
        assertEquals(1, scene.getSelection().size());
        assertTrue(match.getBoard().isBuilding(scene.getSelection().get(0)));
        tap(new double[]
        {
            worker[0] + Lens.SCALE * 4.0, worker[1] - Lens.SCALE * 2.0
        });
        assertEquals(0, scene.getSelection().size());
    }

    /**
     * A second tap on an own unit within {@value Selection#DOUBLE_TIME} s selects every own unit of its kind in view;
     * a finger held still, then lifted, is a tap too.
     */
    @Test
    void testDoubleTap()
    {
        final PlayScene scene = play();
        final Match match = scene.getMatch();
        final double[] worker = place(scene, own(match)[0]);
        tap(worker);
        assertEquals(1, scene.getSelection().size());
        tap(worker);
        assertEquals(own(match).length, scene.getSelection().size());
        harness.tap(Key.BACK);
        hold(worker, HOLD);
        assertEquals(1, scene.getSelection().size());
    }

    /**
     * A finger held {@value Gesture#HOLD} s without moving, then moved, draws a box from where it touched down, and its
     * release selects the own units in it; the view does not move.
     */
    @Test
    void testBox()
    {
        final PlayScene scene = play();
        final Match match = scene.getMatch();
        double left = Double.MAX_VALUE;
        double top = Double.MAX_VALUE;
        double right = 0.0;
        double bottom = 0.0;
        for (final long id : own(match))
        {
            final double[] body = place(scene, id);
            left = Math.min(left, body[0]);
            top = Math.min(top, body[1]);
            right = Math.max(right, body[0]);
            bottom = Math.max(bottom, body[1]);
        }
        final double cameraX = scene.getCamera().getX();
        final double cameraY = scene.getCamera().getY();
        down(left - Lens.SCALE, top - Lens.SCALE);
        harness.frames(HOLD);
        assertFalse(scene.getSelection().isDragging());
        move(left, top);
        assertTrue(scene.getSelection().isDragging());
        move(right + Lens.SCALE, bottom + Lens.SCALE);
        assertTrue(scene.getSelection().isDragging());
        up();
        assertFalse(scene.getSelection().isDragging());
        assertEquals(own(match).length, scene.getSelection().size());
        assertEquals(cameraX, scene.getCamera().getX(), EPSILON);
        assertEquals(cameraY, scene.getCamera().getY(), EPSILON);
    }

    /**
     * A finger moved more than {@value Gesture#SLOP} pixels before {@value Gesture#HOLD} s drags the view, the world
     * following the finger, and selects nothing; a finger held at an edge of the frame does not scroll.
     */
    @Test
    void testDragAndEdges()
    {
        final PlayScene scene = play();
        final double cameraX = scene.getCamera().getX();
        final double cameraY = scene.getCamera().getY();
        final double sign = cameraX < Level.SIZE / 2.0 ? -1.0 : 1.0;
        final double startX = Lens.X + Lens.WIDTH / 2.0;
        final double startY = Lens.Y + Lens.HEIGHT / 2.0;
        down(startX, startY);
        move(startX + sign * 8.0, startY);
        move(startX + sign * 24.0, startY + 16.0);
        move(startX + sign * 48.0, startY + 16.0);
        up();
        harness.frames(1);
        assertEquals(cameraX - sign * 3.0, scene.getCamera().getX(), EPSILON);
        assertEquals(cameraY + 1.0, scene.getCamera().getY(), EPSILON);
        assertEquals(0, scene.getSelection().size());

        final double x = scene.getCamera().getX();
        final double y = scene.getCamera().getY();
        hold(new double[]
        {
            Game.WIDTH - 1.0, Game.HEIGHT - 1.0
        }, Harness.SECOND);
        assertEquals(x, scene.getCamera().getX(), EPSILON);
        assertEquals(y, scene.getCamera().getY(), EPSILON);
    }

    /**
     * A tap on the minimap centers the view on its cell, and a drag on it follows the finger.
     */
    @Test
    void testMinimap()
    {
        final PlayScene scene = play();
        final Minimap minimap = scene.getView().getMinimap();
        final double middle = Minimap.X + Minimap.SIZE / 2.0;
        final double[] center =
        {
            middle, Minimap.Y + Minimap.SIZE / 2.0
        };
        tap(center);
        harness.frames(1);
        assertEquals(minimap.getCellX(center[0]) + 0.5, scene.getCamera().getX(), EPSILON);
        down(center[0], center[1]);
        move(center[0] + 10.0, center[1] - 8.0);
        assertEquals(minimap.getCellX(center[0] + 10.0) + 0.5, scene.getCamera().getX(), EPSILON);
        assertEquals(minimap.getCellY(center[1] - 8.0) + 0.5, scene.getCamera().getY(), EPSILON);
        up();
        assertEquals(0, scene.getSelection().size());
    }

    /**
     * The panel by taps: a tap on the command of the worker of the town hall trains one; a press held on it shows its
     * tooltip, and its release activates nothing.
     */
    @Test
    void testPanel()
    {
        final PlayScene scene = play();
        final Building hall = hall(scene.getMatch());
        tap(roof(scene));
        harness.frames(1);
        final double[] worker = button(scene, Deck.WORKER);
        tap(worker);
        harness.frames(1);
        assertEquals(1, hall.getQueueSize());

        down(worker[0], worker[1]);
        harness.frames(LONG_PRESS);
        final List<RecordedCommand> frame = harness.getRenderer().getLastFrame();
        assertTrue(frame.stream().anyMatch(entry -> entry.getLayer() == Panel.DECK_LAYER + 2));
        assertTrue(frame.stream().anyMatch(entry -> entry.getLayer() == Panel.DECK_LAYER + 3));
        up();
        harness.frames(2);
        assertEquals(1, hall.getQueueSize());
        assertFalse(harness.getRenderer()
                           .getLastFrame()
                           .stream()
                           .anyMatch(entry -> entry.getLayer() == Panel.DECK_LAYER + 2));
    }

    /**
     * The targetings of the panel are given by a tap: a farm placed by the build page, then a tap where it fits; an
     * attack-move of a soldier, then a tap on the ground.
     */
    @Test
    void testTargetings()
    {
        final PlayScene scene = play();
        final Match match = scene.getMatch();
        final long digger = own(match)[0];
        tap(place(scene, digger));
        tap(button(scene, Deck.BUILD));
        tap(button(scene, Deck.FARM));
        assertEquals(Kind.MUSHROOM_FARM, scene.getCommands().getPlacing());
        final Building hall = hall(match);
        int cellX = -1;
        int cellY = -1;
        double nearest = Double.MAX_VALUE;
        for (int y = hall.getCellY() - 6; y < hall.getCellY() + 8; y++)
        {
            for (int x = hall.getCellX() - 6; x < hall.getCellX() + 8; x++)
            {
                final double[] cell = at(scene, x, y);
                final double away = Math.hypot(cell[0] - Lens.X - Lens.WIDTH / 2.0, cell[1] - Lens.Y - Lens.HEIGHT / 2.0);
                if (away < nearest && match.canBuild(Kind.MUSHROOM_FARM, Match.PLAYER, x, y))
                {
                    nearest = away;
                    cellX = x;
                    cellY = y;
                }
            }
        }
        assertTrue(cellX >= 0);
        final double size = Kind.MUSHROOM_FARM.getSize() / 2.0;
        assertEquals(cellX, Commands.footprintX(Kind.MUSHROOM_FARM, cellX + size));
        assertEquals(cellY, Commands.footprintY(Kind.MUSHROOM_FARM, cellY + size));
        final int buildings = match.getBoard().getBuildings().getCount();
        down(Lens.X + Lens.WIDTH / 2.0, Lens.Y + Lens.HEIGHT / 2.0);
        harness.frames(1);
        move(Lens.X + Lens.WIDTH / 2.0, Lens.Y + 2.0);
        harness.frames(1);
        up();
        harness.frames(1);
        assertEquals(Kind.MUSHROOM_FARM, scene.getCommands().getPlacing(), "Left out of the world");

        final double[] spot = at(scene, cellX + size, cellY + size);
        down(spot[0], spot[1] + Gesture.LIFT + 2.0 * Gesture.SLOP);
        harness.frames(1);
        move(spot[0], spot[1] + Gesture.LIFT);
        harness.frames(1);
        up();
        harness.frames(1);
        assertFalse(scene.getCommands().isTargeting(), "Placed above the finger");
        harness.frames(2);
        assertEquals(MatchProbe.BUILD, MatchProbe.mindOf(match, digger));
        harness.frames(Harness.SECOND * 4);
        assertTrue(match.getBoard().getBuildings().getCount() > buildings);

        harness.tap(Key.BACK);
        final Transformable position = match.getBoard().getPosition(digger);
        final long raider = MatchProbe.addUnit(match,
                                               Kind.GOBLIN_RAIDER,
                                               Match.PLAYER,
                                               position.getX(),
                                               position.getY() - 3.0);
        harness.frames(2);
        tap(place(scene, raider));
        assertTrue(scene.getSelection().contains(raider));
        tap(button(scene, Deck.ATTACK_MOVE));
        assertEquals(Commands.ADVANCE, scene.getCommands().getMode());
        final double x = match.getBoard().getPosition(raider).getX();
        final double[] ground = place(scene, raider);
        tap(new double[]
        {
            ground[0] + Lens.SCALE * 3.0, ground[1]
        });
        assertFalse(scene.getCommands().isTargeting());
        harness.frames(Harness.SECOND);
        assertNotEquals(x, match.getBoard().getPosition(raider).getX());
    }

    /**
     * A match played by taps to its end: the workers boxed and sent to a tree by a tap, wood gathered; the back key
     * empties the selection, then opens the pause page; a tap on {@code SURRENDER} ends the match under its banner, and
     * a tap after it goes back to the menu.
     */
    @Test
    void testMatchByTaps()
    {
        final PlayScene scene = play();
        final Match match = scene.getMatch();
        final double[] worker = place(scene, own(match)[0]);
        tap(worker);
        tap(worker);
        assertEquals(own(match).length, scene.getSelection().size());
        final Transformable position = match.getBoard().getPosition(own(match)[0]);
        int tree = -1;
        double best = Double.MAX_VALUE;
        for (int cell = 0; cell < Level.SIZE * Level.SIZE; cell++)
        {
            final int x = cell % Level.SIZE;
            final int y = cell / Level.SIZE;
            final double distance = Math.hypot(x - position.getX(), y - position.getY());
            final double[] frame = at(scene, x + 0.5, y + 0.5);
            if (match.getRealm().getWoods().isTree(x, y) && distance < best && Lens.isInside(frame[0], frame[1]))
            {
                tree = cell;
                best = distance;
            }
        }
        assertTrue(tree >= 0);
        tap(at(scene, tree % Level.SIZE + 0.5, tree / Level.SIZE + 0.5));
        harness.frames(2);
        assertEquals(MatchProbe.GATHER, MatchProbe.mindOf(match, own(match)[0]));
        final int wood = match.getSide(Match.PLAYER).getWood();
        harness.steps(Harness.SECOND * 60);
        assertTrue(match.getSide(Match.PLAYER).getWood() > wood);

        harness.tap(Key.BACK);
        assertEquals(0, scene.getSelection().size());
        harness.tap(Key.BACK);
        assertTrue(scene.isPaused());
        tap(row(PAUSE_X, PAUSE_TOP, SURRENDER_ROW));
        harness.frames(2);
        assertTrue(scene.getBanner().isShown());
        harness.frames((int) (Banner.WAIT * Harness.SECOND) + 2);
        tap(row(MENU_X, MENU_TOP, 0));
        harness.frames(1);
        assertEquals(MenuScene.MAIN, harness.menu().getPage());
    }

    /**
     * Runs frames of the host and of the game played by touch until a condition holds.
     *
     * @param condition The condition.
     */
    private void until(BooleanSupplier condition)
    {
        int frames = 0;
        while (!condition.getAsBoolean())
        {
            assertTrue(frames < MOST, "Not reached within " + MOST + " frames");
            host.frames(1);
            harness.frames(1);
            frames++;
        }
    }

    /**
     * Network play by touch against a desktop host over a loopback network (ADR-0290 decision 2): the game played by
     * touch finds the host in the list of the local network and joins it by taps, is ready by a tap; in the match, a
     * tap selects its worker and a tap sends it, the order reaching the rules of the host, which move the unit on both
     * views.
     */
    @Test
    void testNetworkByTaps()
    {
        host = new Harness(false);
        final Loopback lan = new Loopback(Loopback.LAN, host.getTime());
        host.getGame().setLan(lan);
        harness.getGame().setLan(lan);
        host.tap(Key.DOWN, 2);
        host.tap(Key.ENTER);
        host.tap(Key.ENTER);
        assertEquals(MenuScene.ROOM, host.menu().getPage());

        tap(row(MENU_X, MENU_TOP, NETWORK_ROW));
        assertEquals(MenuScene.NETWORK, harness.menu().getPage());
        tap(row(MENU_X, MENU_TOP, JOIN_ROW));
        assertEquals(MenuScene.JOIN, harness.menu().getPage());
        until(() -> harness.getGame().getMenu().getLobby().countFound() == 1);
        host.frames(1);
        harness.frames(1);
        tap(row(MENU_X, MENU_TOP, 0));
        assertEquals(MenuScene.ROOM, harness.menu().getPage());
        final Session joined = harness.getGame().getSession();
        until(() -> joined.isConnected() && joined.getPlayer(2) != null && joined.getSetup() != null);
        tap(row(MENU_X, MENU_TOP, JOIN_ROW));
        host.tap(Key.DOWN);
        host.tap(Key.ENTER);
        final Session hosting = host.getGame().getSession();
        until(hosting::canStart);
        host.tap(Key.DOWN, 4);
        assertEquals("START", host.menu().getChosen());
        host.tap(Key.ENTER);
        until(() -> host.getGame().getScenes().getActive() instanceof PlayScene
                    && harness.getGame().getScenes().getActive() instanceof PlayScene
                    && NetworkProbe.isShown(joined.getMirror())
                    && !NetworkProbe.isHeld(hosting.getHosting().getReferee()));

        final PlayScene hostScene = host.play();
        final PlayScene scene = harness.play();
        assertTrue(scene.isNetworked());
        final long unit = Duel.units(scene.getMatch(), 2)[0];
        final int networkId = NetworkProbe.networkIdOf(joined.getMirror(), unit);
        final long shown = hosting.getMirror().getClientWorld().findObject(networkId);
        final double startX = hostScene.getMatch().getBoard().getPosition(shown).getX();
        final double[] at = place(scene, unit);
        tap(at);
        assertEquals(1, scene.getSelection().size());
        tap(new double[]
        {
            at[0] - Lens.SCALE * 3.0, at[1]
        });
        until(() -> Math.abs(hostScene.getMatch().getBoard().getPosition(shown).getX() - startX) > 1.0
                    && Math.abs(scene.getMatch().getBoard().getPosition(unit).getX() - startX) > 1.0);
        assertEquals(1, NetworkProbe.receivedBy(hosting.getHosting().getReferee()));
    }
}
