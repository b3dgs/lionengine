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
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.network.websocket.SocketWebSockets;
import com.b3dgs.lionengine.showcase.bog.Board;
import com.b3dgs.lionengine.showcase.bog.Building;
import com.b3dgs.lionengine.showcase.bog.Faction;
import com.b3dgs.lionengine.showcase.bog.Fixtures;
import com.b3dgs.lionengine.showcase.bog.Kind;
import com.b3dgs.lionengine.showcase.bog.Level;
import com.b3dgs.lionengine.showcase.bog.Match;
import com.b3dgs.lionengine.showcase.bog.MatchProbe;
import com.b3dgs.lionengine.showcase.bog.Order;
import com.b3dgs.lionengine.showcase.bog.OrderType;
import com.b3dgs.lionengine.showcase.bog.Side;
import com.b3dgs.lionengine.showcase.bog.Skill;
import com.b3dgs.lionengine.showcase.DrawnShaders;
import com.b3dgs.lionengine.showcase.GameShader;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.traits.Transformable;
import com.b3dgs.lionengine.FakeWorkerPool;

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
    /** Height of a point on the title of the menu, over no option, in pixels. */
    private static final double TITLE = 30.0;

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
            Lens.X + lens.toViewX(position.getX()) + 0.5, Lens.Y + lens.toViewY(position.getY() + Picking.BODY)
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
        long found = Board.NONE;
        for (int i = 0; i < units.getCount() && found == Board.NONE; i++)
        {
            if (match.getBoard().getUnit(units.getId(i)).getSide() == Match.PLAYER)
            {
                found = units.getId(i);
            }
        }
        return found;
    }

    /**
     * In a page played by touch, opened without the address of a host, the network play is not offered: the arrows go
     * from the demo to the options.
     */
    @Test
    void testMenuWithoutNetwork()
    {
        harness = new Harness(false);
        harness.getGame().enableTouch();
        harness.getGame().joinFromPage(new SocketWebSockets(new FakeWorkerPool(0)), "", true);
        harness.tap(Key.DOWN);
        assertEquals("DEMO", harness.menu().getChosen());
        harness.tap(Key.DOWN);
        assertEquals(OPTIONS, harness.menu().getChosen());
    }

    /**
     * The main page offers the faction, the computer and the map, then play, the demo, the network, the options and
     * quit; they change with the arrows.
     */
    @Test
    void testMenu()
    {
        harness = new Harness(false);
        final MenuScene menu = harness.menu();
        assertEquals(MenuScene.MAIN, menu.getPage());
        assertEquals(List.of("FACTION", "COMPUTER", "MAP", PLAY, "DEMO", "NETWORK", OPTIONS, "QUIT"),
                     List.of(menu.getLabel(0),
                             menu.getLabel(1),
                             menu.getLabel(2),
                             menu.getLabel(3),
                             menu.getLabel(4),
                             menu.getLabel(5),
                             menu.getLabel(6),
                             menu.getLabel(7)));
        assertEquals(PLAY, menu.getChosen());
        assertEquals("GOBLINS", menu.getValue(0));
        assertEquals("NORMAL", menu.getValue(1));
        assertEquals("MIRE CROSSING", menu.getValue(2));
        harness.tap(Key.UP, 3);
        harness.tap(Key.RIGHT);
        assertEquals("SKELETONS", menu.getValue(0));
        assertEquals(Faction.SKELETONS, harness.getGame().getSettings().getFaction());
        harness.tap(Key.DOWN);
        harness.tap(Key.RIGHT);
        assertEquals("HARD", menu.getValue(1));
        assertEquals(Skill.HARD, harness.getGame().getSettings().getComputer());
        harness.tap(Key.RIGHT);
        assertEquals("EASY", menu.getValue(1));
        harness.tap(Key.LEFT, 2);
        assertEquals("NORMAL", menu.getValue(1));
        harness.tap(Key.DOWN);
        harness.tap(Key.RIGHT);
        assertEquals("TWIN BARROWS", menu.getValue(2));
        harness.tap(Key.RIGHT);
        assertEquals("RANDOM", menu.getValue(2));
        harness.tap(Key.LEFT, 2);
        assertEquals("MIRE CROSSING", menu.getValue(2));
    }

    /**
     * The options page the fog and the standard options; the page of the keys lists the keys of a match.
     */
    @Test
    void testOptionsMenu()
    {
        harness = new Harness(false);
        final MenuScene menu = harness.menu();
        harness.tap(Key.DOWN, 3);
        assertEquals(OPTIONS, menu.getChosen());
        harness.tap(Key.ENTER);
        assertEquals(MenuScene.OPTIONS, menu.getPage());
        final List<String> labels = new ArrayList<>();
        for (int i = 0; i < menu.size(); i++)
        {
            labels.add(menu.getLabel(i));
        }
        assertEquals(List.of("FOG",
                             "DISPLAY",
                             "RESOLUTION",
                             "MUSIC",
                             "EFFECTS",
                             "LANGUAGE",
                             "CRT",
                             "KEYS",
                             "BACK"),
                     labels);
        assertEquals("FULL", menu.getValue(0));
        harness.tap(Key.DOWN, 7);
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
        assertEquals(1, harness.getGame().getSounds().getMusic().getPlaying());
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
        assertSameMap(Fixtures.crossing(harness.getGame().getAssets().getMaps()), match.getLevel());
        assertEquals(2, match.getBoard().getBuildings().getCount());
        assertEquals(Fixtures.WORKERS * Side.COUNT, match.getBoard().getUnits().getCount());
        assertEquals(Side.COUNT * 2, match.getBoard().getMines().getCount());
        assertEquals(Faction.GOBLINS, match.getSide(Match.PLAYER).getFaction());
        assertEquals(Faction.SKELETONS, match.getSide(Match.COMPUTER).getFaction());
        assertEquals(Fixtures.START_GOLD, match.getSide(Match.PLAYER).getGold());
        assertEquals(Fixtures.START_WOOD, match.getSide(Match.PLAYER).getWood());
        assertEquals(2, harness.getGame().getSounds().getMusic().getPlaying());
        final double time = match.getTime();
        harness.frames(Harness.SECOND);
        assertEquals(time + 1.0, match.getTime(), 1E-6);
        assertTrue(Math.abs(scene.getCamera().getX() - match.getLevel().getStartX(Match.PLAYER)) < Lens.VIEW);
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
        assertEquals(MatchProbe.MOVE, MatchProbe.mindOf(match, worker));
        assertNotEquals(x, position.getX());
        harness.tap(Key.S);
        harness.frames(2);
        assertEquals(MatchProbe.IDLE, MatchProbe.mindOf(match, worker));
    }

    /**
     * What is under the pointer has a line around it, green for the player, and nothing else has one.
     */
    @Test
    void testLine()
    {
        harness = new Harness(false);
        final PlayScene scene = harness.startMatch();
        harness.point(Lens.X + 2.0, Lens.Y + 2.0);
        assertTrue(DrawnShaders.of(harness.getRenderer().getLastFrame(), GameShader.OUTLINE).isEmpty());

        final double[] at = place(scene, worker(scene.getMatch()));
        harness.point(at[0], at[1]);
        final List<RecordedCommand> lines = DrawnShaders.of(harness.getRenderer().getLastFrame(), GameShader.OUTLINE);
        assertEquals(1, lines.size());
        assertEquals((Paint.GREEN >> 8 & 0xFF) / 255.0F, lines.getFirst().getMaterial().values().get(1));
    }

    /**
     * Returns the point of the frame over the middle of a cell of the world.
     *
     * @param scene The scene.
     * @param x The column.
     * @param y The row.
     * @return The point, {@code x, y} in pixels of the frame.
     */
    private static double[] cell(PlayScene scene, int x, int y)
    {
        final Lens lens = scene.getView().getLens();
        return new double[]
        {
            Lens.X + lens.toViewX(x + 0.5) + 0.5, Lens.Y + lens.toViewY(y + 0.5) + 0.5
        };
    }

    /**
     * The commands of the economy by their keys: the axe over a tree with a worker selected and the right click
     * sending it there, the build page and the hammer, a footprint refused with its message, the pick of a gather over
     * a mine, the worker trained by {@code W} at the town hall, the resources bar on the top bar; without the fog, so
     * that the mine is known.
     */
    @Test
    void testEconomy()
    {
        harness = new Harness(true);
        harness.getGame().getSettings().changeFog(1);
        final PlayScene scene = harness.startMatch();
        final Match match = scene.getMatch();
        final long worker = worker(match);
        final double[] at = place(scene, worker);
        harness.click(PointerButton.LEFT, at[0], at[1]);
        final Transformable position = match.getBoard().getPosition(worker);
        int tree = -1;
        for (int cell = 0; cell < Level.SIZE * Level.SIZE && tree < 0; cell++)
        {
            final double distance = Math.hypot(cell % Level.SIZE - position.getX(), cell / Level.SIZE - position.getY());
            if (match.getRealm().getWoods().isTree(cell % Level.SIZE, cell / Level.SIZE) && distance < 10.0)
            {
                tree = cell;
            }
        }
        final double[] wood = cell(scene, tree % Level.SIZE, tree / Level.SIZE);
        harness.point(wood[0], wood[1]);
        assertEquals(Pointer.AXE, scene.getCursor());
        harness.click(PointerButton.RIGHT, wood[0], wood[1]);
        harness.frames(2);
        assertEquals(MatchProbe.GATHER, MatchProbe.mindOf(match, worker));
        assertEquals(tree, MatchProbe.treeOf(match, worker));

        harness.tap(Key.B);
        assertTrue(scene.getPanel().getDeck().isBuildPage());
        harness.tap(Key.F);
        assertEquals(Kind.MUSHROOM_FARM, scene.getCommands().getPlacing());
        assertEquals(Pointer.HAMMER, scene.getCursor());
        harness.tap(PointerButton.LEFT);
        harness.frames(2);
        assertEquals("CANNOT BUILD THERE", scene.getHud().getMessage());

        final int[] mine = Fixtures.firstMine(match.getLevel());
        final double[] gold = cell(scene, mine[0] + 1, mine[1] + 1);
        harness.tap(Key.G);
        harness.point(gold[0], gold[1]);
        assertEquals(Pointer.PICK, scene.getCursor());
        harness.tap(Key.ESCAPE);
        assertFalse(scene.getCommands().isTargeting());

        final Building hall = match.getBoard().getBuilding(match.getBoard().getBuildings().getId(0));
        final double[] roof = cell(scene, hall.getCellX() + 1, hall.getCellY() + 1);
        harness.click(PointerButton.LEFT, roof[0], roof[1]);
        assertEquals(1, scene.getSelection().size());
        harness.tap(Key.W);
        harness.frames(2);
        assertEquals(1, hall.getQueueSize());
        assertEquals(Fixtures.START_GOLD - Kind.GOBLIN_DIGGER.getGold(), match.getSide(Match.PLAYER).getGold());
        final List<RecordedCommand> frame = harness.getRenderer().getLastFrame();
        assertTrue(frame.stream().anyMatch(command -> command.getLayer() == Panel.CARD_LAYER));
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
        assertEquals(MatchProbe.MOVE, MatchProbe.mindOf(match, worker));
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
        harness.tap(Key.DOWN, 2);
        assertEquals("QUIT", scene.getPause().getChosen());
        harness.tap(Key.ENTER);
        harness.frames(1);
        assertEquals(MenuScene.MAIN, harness.menu().getPage());
        assertEquals(1, harness.getGame().getSounds().getMusic().getPlaying());
    }

    /**
     * The attacks of the player: the target cursor over an enemy seen with units selected, the right click giving an
     * attack, the key {@code A} entering the targeting of an attack (the forbidden sign over the ground), the key
     * {@code D} the targeting of an attack-move whose click sends the units fighting their way.
     */
    @Test
    void testAttack()
    {
        harness = new Harness(true);
        final PlayScene scene = harness.startMatch();
        final Match match = scene.getMatch();
        final long worker = worker(match);
        final Transformable position = match.getBoard().getPosition(worker);
        final long enemy = MatchProbe.addUnit(match,
                                              Kind.BONE_THRALL,
                                              Match.COMPUTER,
                                              position.getX() + 2.0,
                                              position.getY());
        harness.frames(Fixtures.SIGHT_PERIOD + 1);
        final double[] at = place(scene, worker);
        harness.click(PointerButton.LEFT, at[0], at[1]);
        final double[] foe = place(scene, enemy);
        harness.point(foe[0], foe[1]);
        assertEquals(Pointer.TARGET, scene.getCursor());
        harness.click(PointerButton.RIGHT, foe[0], foe[1]);
        harness.frames(2);
        assertEquals(MatchProbe.ATTACK, MatchProbe.mindOf(match, worker));
        assertEquals(enemy, MatchProbe.targetOf(match, worker));

        harness.tap(Key.A);
        assertEquals(Commands.ATTACK, scene.getCommands().getMode());
        harness.point(at[0], at[1] + Lens.SCALE * 3.0);
        assertEquals(Pointer.FORBIDDEN, scene.getCursor());
        harness.tap(Key.ESCAPE);
        harness.tap(Key.ESCAPE);
        final long raider = MatchProbe.addUnit(match,
                                               Kind.GOBLIN_RAIDER,
                                               Match.PLAYER,
                                               position.getX(),
                                               position.getY() + 3.0);
        harness.frames(1);
        final double[] soldier = place(scene, raider);
        harness.click(PointerButton.LEFT, soldier[0], soldier[1]);
        assertEquals(1, scene.getSelection().size());
        harness.tap(Key.D);
        assertEquals(Commands.ADVANCE, scene.getCommands().getMode());
        harness.point(soldier[0] + Lens.SCALE * 4.0, soldier[1] + Lens.SCALE * 2.0);
        assertEquals(Pointer.TARGET, scene.getCursor());
        harness.tap(PointerButton.LEFT);
        harness.frames(2);
        assertEquals(MatchProbe.ATTACK, MatchProbe.mindOf(match, raider));
        assertTrue(MatchProbe.isAdvancing(match, raider));
    }

    /**
     * What a fight leaves in the view: an arrow drawn above its shadow while it flies, the body of a unit that died
     * among the actors.
     */
    @Test
    void testShotsAndBodies()
    {
        harness = new Harness(false);
        final PlayScene scene = harness.startMatch();
        final Match match = scene.getMatch();
        final Building hall = match.getBoard().getBuilding(match.getBoard().getBuildings().getId(0));
        final double x = hall.getCellX() + 6.5;
        final double y = hall.getCellY() + 1.5;
        final long archer = MatchProbe.addUnit(match, Kind.SKELETON_ARCHER, Match.COMPUTER, x + 4.0, y);
        final long raider = MatchProbe.addUnit(match, Kind.GOBLIN_RAIDER, Match.PLAYER, x, y);
        harness.frames(1);
        match.give(Order.toward(OrderType.ATTACK, Match.COMPUTER, new long[]
        {
            archer
        }, raider));
        int frames = 0;
        while (match.getBoard().getShots().getCount() == 0 && frames < Harness.SECOND * 2)
        {
            harness.frames(1);
            frames++;
        }
        harness.frames(1);
        final int shots = harness.getGame().getAssets().getSprites().getShots().getImage().getTexture();
        assertEquals(2L,
                     harness.getRenderer()
                            .getLastFrame()
                            .stream()
                            .filter(entry -> entry.getTexture() == shots
                                             && entry.getLayer() == Paint.ACTOR_LAYER
                                             && isInFrame(entry.getX(), entry.getY()))
                            .count());
        MatchProbe.kill(match, raider, Match.COMPUTER);
        harness.frames(Harness.SECOND);
        assertEquals(1, match.getBoard().getBodies().getCount());
        assertFalse(match.getBoard().isUnit(raider));
    }

    /**
     * Tells whether a point is inside the frame: the particles of the base of the computer, out of the view, share the
     * texture of the shots.
     *
     * @param x The horizontal coordinate, in pixels.
     * @param y The vertical coordinate, in pixels.
     * @return {@code true} if inside.
     */
    private static boolean isInFrame(float x, float y)
    {
        return x >= 0.0F && x < Game.WIDTH && y >= 0.0F && y < Game.HEIGHT;
    }

    /**
     * Checks that a match plays on a copy of a drawn map: the same starts, mines and tiles in other layers, so that a
     * felled tree never changes the map loaded (ADR-0284).
     *
     * @param drawn The map loaded.
     * @param played The map of the match.
     */
    private static void assertSameMap(Level drawn, Level played)
    {
        assertNotSame(drawn, played);
        assertEquals(drawn.getStartX(1), played.getStartX(1));
        assertEquals(drawn.getStartY(2), played.getStartY(2));
        assertEquals(Fixtures.mines(drawn), Fixtures.mines(played));
        for (int layer = 0; layer < Level.NAMES.size(); layer++)
        {
            assertNotSame(drawn.getMap(layer), played.getMap(layer));
            for (int cell = 0; cell < Level.SIZE * Level.SIZE; cell++)
            {
                final int x = cell % Level.SIZE;
                final int y = cell / Level.SIZE;
                assertEquals(drawn.getMap(layer).get(x, y), played.getMap(layer).get(x, y));
            }
        }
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
        assertSameMap(Fixtures.barrows(harness.getGame().getAssets().getMaps()), scene.getMatch().getLevel());
        harness.tap(Key.P);
        harness.tap(Key.DOWN, 2);
        harness.tap(Key.ENTER);
        harness.frames(1);
        settings.changeMap(1);
        scene = harness.startMatch();
        final Level random = scene.getMatch().getLevel();
        assertNotSame(Fixtures.crossing(harness.getGame().getAssets().getMaps()), random);
        assertNotSame(Fixtures.barrows(harness.getGame().getAssets().getMaps()), random);
        assertNotNull(Fixtures.check(random));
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
        harness.point(Game.WIDTH / 2.0, TITLE);
        assertTrue(hasCursor(harness, Game.WIDTH / 2, (int) TITLE));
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

    /**
     * The main page leaves one empty row between the gameplay settings and the main choices, the options page one
     * before back, neither page reaches the help line at the default resolution, and the frame holds the rows and
     * stops above the help line.
     */
    @Test
    void testMenuLayout()
    {
        harness = new Harness(false);
        final MenuScene menu = harness.menu();
        assertEquals(38, menu.getBounds(3)[0] - menu.getBounds(2)[0]);
        assertEquals(19, menu.getBounds(2)[0] - menu.getBounds(1)[0]);
        assertTrue(menu.getBounds(menu.size() - 1)[1] < 338);
        assertTrue(menu.getFrame()[3] >= menu.getBounds(menu.size() - 1)[1]);
        assertTrue(menu.getFrame()[1] <= menu.getBounds(0)[0]);

        harness.tap(Key.DOWN, 3);
        harness.tap(Key.ENTER);
        assertTrue(menu.getBounds(menu.size() - 1)[1] < 338);
        final int[] frame = menu.getFrame();
        final int last = menu.size() - 1;
        assertEquals(19 * 2, menu.getBounds(last)[0] - menu.getBounds(last - 1)[0], "One empty row before back");
        assertTrue(frame[1] <= menu.getBounds(0)[0]);
        assertTrue(frame[3] >= menu.getBounds(last)[1]);
        assertTrue(frame[3] < 338);
        harness.tap(Key.ESCAPE);
    }
}
