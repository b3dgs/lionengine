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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Headless tests of the whole game, through the platform, the loop, the scenes, the input state and the fake audio
 * backend (ADR-0272, ADR-0283): the menu and its options, a match started on each map, a worker selected and moved with
 * the mouse, the targeting of a move and the stop, the pause page, the edge scroll, the music and the cursor drawn
 * over a hidden system cursor.
 */
final class GameTest
{
    /** Label of the option that starts a match. */
    private static final String PLAY = "PLAY";
    /** Label of the option that opens the options. */
    private static final String OPTIONS = "OPTIONS";

    /** The game. */
    private Harness harness;

    /**
     * Closes the game.
     */
    @AfterEach
    void close()
    {
        if (harness != null)
        {
            harness.close();
        }
    }

    /**
     * Returns the place of the frame where a unit is drawn: the middle of its body.
     *
     * @param scene The match.
     * @param id The unit.
     * @return The place, in pixels of the frame.
     */
    private static double[] place(PlayScene scene, long id)
    {
        final Lens lens = scene.getView().getLens();
        final Transformable position = scene.getMatch().getBoard().getPosition(id);
        return new double[]
        {
            Lens.X + lens.toViewX(position.getX()) + 0.5, Lens.Y + lens.toViewY(position.getY() + Selection.BODY)
        };
    }

    /**
     * Returns the first worker of the player.
     *
     * @param match The match.
     * @return The worker.
     */
    private static long worker(Match match)
    {
        final Query units = match.getBoard().getUnits();
        long found = Selection.NONE;
        for (int i = 0; i < units.getCount() && found == Selection.NONE; i++)
        {
            if (match.getBoard().getUnit(units.getId(i)).getSide() == PlayScene.PLAYER)
            {
                found = units.getId(i);
            }
        }
        return found;
    }

    /**
     * The main page offers play, the options and quit; the options page the faction, the map and the standard options;
     * the faction and the map change with the arrows; the page of the keys lists the keys of a match.
     */
    @Test
    void testMenu()
    {
        harness = new Harness(false);
        final MenuScene menu = harness.menu();
        assertEquals(MenuScene.MAIN, menu.getPage());
        assertEquals(List.of(PLAY, OPTIONS, "QUIT"), List.of(menu.getLabel(0), menu.getLabel(1), menu.getLabel(2)));
        harness.tap(Key.DOWN);
        harness.tap(Key.ENTER);
        assertEquals(MenuScene.OPTIONS, menu.getPage());
        final List<String> labels = new ArrayList<>();
        for (int i = 0; i < menu.size(); i++)
        {
            labels.add(menu.getLabel(i));
        }
        assertEquals(List.of("FACTION",
                             "MAP",
                             "DISPLAY",
                             "RESOLUTION",
                             "MUSIC",
                             "EFFECTS",
                             "LANGUAGE",
                             "CRT",
                             "KEYS",
                             "BACK"),
                     labels);
        assertEquals("GOBLINS", menu.getValue(0));
        assertEquals("MIRE CROSSING", menu.getValue(1));
        harness.tap(Key.RIGHT);
        assertEquals("SKELETONS", menu.getValue(0));
        assertEquals(Faction.SKELETONS, harness.getGame().getSettings().getFaction());
        harness.tap(Key.DOWN);
        harness.tap(Key.RIGHT);
        assertEquals("TWIN BARROWS", menu.getValue(1));
        harness.tap(Key.RIGHT);
        assertEquals("RANDOM", menu.getValue(1));
        harness.tap(Key.LEFT, 2);
        assertEquals("MIRE CROSSING", menu.getValue(1));
        harness.tap(Key.DOWN, 2 + 2 + 2 + 1);
        assertEquals("KEYS", menu.getChosen());
        harness.tap(Key.ENTER);
        assertEquals(MenuScene.KEYS, menu.getPage());
        assertEquals("SCROLL UP", menu.getLabel(0));
        assertEquals("PAUSE", menu.getLabel(Settings.PAUSE));
        assertEquals("P", menu.getValue(Settings.PAUSE));
        harness.tap(Key.ESCAPE);
        assertEquals(MenuScene.OPTIONS, menu.getPage());
        harness.tap(Key.ESCAPE);
        assertEquals(MenuScene.MAIN, menu.getPage());
        assertEquals(1, harness.getGame().getSounds().getMusic());
    }

    /**
     * A match starts with a town hall, four workers and the gold mines of the map, the camera on the town hall of the
     * player, the march playing; its rules run at each step.
     */
    @Test
    void testPlay()
    {
        harness = new Harness(false);
        final PlayScene scene = harness.startMatch();
        final Match match = scene.getMatch();
        assertSame(harness.getGame().getAssets().getMaps().getCrossing(), match.getLevel());
        assertEquals(2, match.getBoard().getBuildings().getCount());
        assertEquals(Match.WORKERS * Side.COUNT, match.getBoard().getUnits().getCount());
        assertEquals(Side.COUNT * 2, match.getBoard().getMines().getCount());
        assertEquals(Faction.GOBLINS, match.getSide(PlayScene.PLAYER).getFaction());
        assertEquals(Faction.SKELETONS, match.getSide(PlayScene.COMPUTER).getFaction());
        assertEquals(Side.START_GOLD, match.getSide(PlayScene.PLAYER).getGold());
        assertEquals(Side.START_WOOD, match.getSide(PlayScene.PLAYER).getWood());
        assertEquals(2, harness.getGame().getSounds().getMusic());
        final double time = match.getTime();
        harness.frames(Harness.SECOND);
        assertEquals(time + 1.0, match.getTime(), 1E-6);
        assertTrue(Math.abs(scene.getCamera().getX() - match.getLevel().getStartX(PlayScene.PLAYER)) < Lens.VIEW);
        assertFalse(harness.getRenderer().getLastFrame().isEmpty());
    }

    /**
     * A click on a worker selects it and its voice answers; a right click sends it; {@code S} stops it.
     */
    @Test
    void testSelectAndMove()
    {
        harness = new Harness(false);
        final PlayScene scene = harness.startMatch();
        final Match match = scene.getMatch();
        final long worker = worker(match);
        final int played = harness.getAudio().getPlayed().size();
        final double[] at = place(scene, worker);
        harness.click(PointerButton.LEFT, at[0], at[1]);
        assertEquals(1, scene.getSelection().size());
        assertTrue(scene.getSelection().isCommanding());
        assertTrue(harness.getAudio().getPlayed().size() > played);
        final Transformable position = match.getBoard().getPosition(worker);
        final double x = position.getX();
        harness.click(PointerButton.RIGHT, at[0] + Lens.SCALE * 4.0, at[1] - Lens.SCALE * 2.0);
        harness.frames(Harness.SECOND);
        assertEquals(Mind.MOVE, match.getMind(worker));
        assertNotEquals(x, position.getX());
        harness.tap(Key.S);
        harness.frames(2);
        assertEquals(Mind.IDLE, match.getMind(worker));
    }

    /**
     * {@code M} enters the targeting of a move, which the next left click gives without changing the selection;
     * {@code ESC} leaves a targeting, then empties the selection, then opens the pause page.
     */
    @Test
    void testTargetingAndEscape()
    {
        harness = new Harness(true);
        final PlayScene scene = harness.startMatch();
        final Match match = scene.getMatch();
        final long worker = worker(match);
        final double[] at = place(scene, worker);
        harness.click(PointerButton.LEFT, at[0], at[1]);
        harness.tap(Key.M);
        assertTrue(scene.getCommands().isTargeting());
        harness.point(at[0] + Lens.SCALE * 3.0, at[1]);
        assertEquals(Pointer.TARGET, scene.getCursor());
        harness.tap(PointerButton.LEFT);
        assertFalse(scene.getCommands().isTargeting());
        assertEquals(1, scene.getSelection().size());
        harness.frames(2);
        assertEquals(Mind.MOVE, match.getMind(worker));
        harness.tap(Key.M);
        harness.tap(Key.ESCAPE);
        assertFalse(scene.getCommands().isTargeting());
        assertEquals(1, scene.getSelection().size());
        harness.tap(Key.ESCAPE);
        assertEquals(0, scene.getSelection().size());
        assertFalse(scene.isPaused());
        harness.tap(Key.ESCAPE);
        assertTrue(scene.isPaused());
    }

    /**
     * The pause page stops the rules: {@code RESUME} or {@code ESC} resumes, the key of the pause pauses and resumes,
     * {@code QUIT} goes back to the main menu.
     */
    @Test
    void testPause()
    {
        harness = new Harness(false);
        final PlayScene scene = harness.startMatch();
        harness.tap(Key.P);
        assertTrue(scene.isPaused());
        assertEquals("RESUME", scene.getPause().getChosen());
        final double time = scene.getMatch().getTime();
        harness.frames(Harness.SECOND);
        assertEquals(time, scene.getMatch().getTime());
        assertEquals(Pointer.ARROW, scene.getCursor());
        harness.tap(Key.P);
        assertFalse(scene.isPaused());
        harness.tap(Key.ESCAPE);
        assertTrue(scene.isPaused());
        harness.tap(Key.ESCAPE);
        assertFalse(scene.isPaused());
        harness.tap(Key.ESCAPE);
        harness.tap(Key.ENTER);
        assertFalse(scene.isPaused());
        harness.tap(Key.ESCAPE);
        harness.tap(Key.DOWN);
        assertEquals("QUIT", scene.getPause().getChosen());
        harness.tap(Key.ENTER);
        harness.frames(1);
        assertEquals(MenuScene.MAIN, harness.menu().getPage());
        assertEquals(1, harness.getGame().getSounds().getMusic());
    }

    /**
     * The map of the options is the map of the next match: Twin Barrows, then a random map, another one each match.
     */
    @Test
    void testMaps()
    {
        harness = new Harness(false);
        final Settings settings = harness.getGame().getSettings();
        settings.changeMap(1);
        PlayScene scene = harness.startMatch();
        assertSame(harness.getGame().getAssets().getMaps().getBarrows(), scene.getMatch().getLevel());
        harness.tap(Key.P);
        harness.tap(Key.DOWN);
        harness.tap(Key.ENTER);
        harness.frames(1);
        settings.changeMap(1);
        scene = harness.startMatch();
        final Level random = scene.getMatch().getLevel();
        assertNotSame(harness.getGame().getAssets().getMaps().getCrossing(), random);
        assertNotSame(harness.getGame().getAssets().getMaps().getBarrows(), random);
        assertNotNull(Fixtures.survey(random));
        harness.frames(Harness.SECOND);
        assertTrue(scene.getMatch().getTime() > 0.0);
    }

    /**
     * The pointer at an edge of the frame scrolls the view, its cursor the arrow of that edge.
     */
    @Test
    void testEdgeScroll()
    {
        harness = new Harness(true);
        final PlayScene scene = harness.startMatch();
        final double x = scene.getCamera().getX();
        harness.point(Game.WIDTH - 1.0, Game.HEIGHT / 2.0);
        harness.frames(Harness.SECOND / 2);
        assertTrue(scene.getCamera().getX() > x);
        assertEquals(Pointer.SCROLL + 2, scene.getCursor());
        harness.point(Lens.X + Lens.WIDTH / 2.0, Game.HEIGHT / 2.0);
        assertEquals(Scroll.NONE, scene.getScroll().getDirection());
    }

    /**
     * The game hides the system cursor of a platform that offers it and draws its own, in the menu and in a match; on
     * a platform without the capability it draws none.
     */
    @Test
    void testCursor()
    {
        harness = new Harness(true);
        assertEquals(List.of(Boolean.FALSE), harness.getCursor().getRequests());
        assertTrue(harness.getGame().getPointer().isDrawn());
        harness.point(Game.WIDTH / 2.0, Game.HEIGHT / 2.0);
        assertTrue(hasCursor(harness, Game.WIDTH / 2, Game.HEIGHT / 2));
        harness.startMatch();
        harness.point(Lens.X + 10.0, Lens.Y + 10.0);
        assertTrue(hasCursor(harness, Lens.X + 10, Lens.Y + 10));
        harness.close();
        harness = new Harness(false);
        assertFalse(harness.getGame().getPointer().isDrawn());
        harness.point(Game.WIDTH / 2.0, Game.HEIGHT / 2.0);
        assertFalse(hasCursor(harness, Game.WIDTH / 2, Game.HEIGHT / 2));
    }

    /**
     * Tells whether the last frame draws the arrow of the cursor at a place.
     *
     * @param harness The game.
     * @param x The horizontal position of the pointer, in pixels.
     * @param y The vertical position of the pointer, in pixels.
     * @return {@code true} if one command draws the cell of the arrow, its hot spot at the place.
     */
    private static boolean hasCursor(Harness harness, int x, int y)
    {
        final SpriteSheet cursor = harness.getGame().getAssets().getSprites().getCursor();
        final int texture = cursor.getImage().getTexture();
        final List<RecordedCommand> frame = harness.getRenderer().getLastFrame();
        return frame.stream()
                    .anyMatch(command -> command.getTexture() == texture
                                         && command.getSourceX() == cursor.getCellX(Pointer.ARROW)
                                         && command.getSourceY() == cursor.getCellY(Pointer.ARROW)
                                         && command.getX() == x - Pointer.getHotX(Pointer.ARROW)
                                         && command.getY() == y - Pointer.getHotY(Pointer.ARROW));
    }
}
