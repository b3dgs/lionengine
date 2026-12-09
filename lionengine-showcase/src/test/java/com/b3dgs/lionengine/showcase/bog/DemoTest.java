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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests the demo of the menu (ADR-0272, "Demo", ADR-0287): two computer players with the fog off and the resources of
 * both sides, the same state after two runs of five minutes with one seed, the camera following a fight, any key or
 * click back to the menu, the next match after the end of one.
 */
final class DemoTest
{
    /** Steps of five minutes. */
    private static final int FIVE_MINUTES = 5 * 60 * Harness.SECOND;
    /** Distance of the fight from the point first chosen, in meters. */
    private static final double FAR = 12.0;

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
     * Starts a demo from the menu: the second option of the main page.
     *
     * @param game The game.
     * @return The scene of the demo.
     */
    private static PlayScene start(Harness game)
    {
        game.tap(Key.DOWN);
        game.tap(Key.ENTER);
        game.frames(1);
        final PlayScene scene = game.play();
        assertTrue(scene.getDemo().isOn());
        return scene;
    }

    /**
     * Writes the state of a match: its time, the sides and every object with its position.
     *
     * @param match The match.
     * @return The state.
     */
    private static String state(Match match)
    {
        final StringBuilder state = new StringBuilder(4096);
        state.append(match.getTime()).append(' ').append(match.getResult()).append('\n');
        for (int number = 1; number <= Side.COUNT; number++)
        {
            final Side side = match.getSide(number);
            state.append(side.getFaction()).append(' ').append(side.getGold()).append(' ').append(side.getWood());
            for (int statistic = 0; statistic < Side.STATISTICS; statistic++)
            {
                state.append(' ').append(side.getCount(statistic));
            }
            state.append('\n');
        }
        final Board board = match.getBoard();
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final long id = units.getId(i);
            final Unit unit = board.getUnit(id);
            final Transformable position = board.getPosition(id);
            state.append(String.format(Locale.ROOT,
                                       "u %d %s %d %d %.6f %.6f%n",
                                       id,
                                       unit.getKind(),
                                       unit.getSide(),
                                       unit.getHealth(),
                                       position.getX(),
                                       position.getY()));
        }
        final Query buildings = board.getBuildings();
        for (int i = 0; i < buildings.getCount(); i++)
        {
            final Building building = board.getBuilding(buildings.getId(i));
            state.append(String.format(Locale.ROOT,
                                       "b %d %s %d %d %d%n",
                                       buildings.getId(i),
                                       building.getKind(),
                                       building.getStage(),
                                       building.getHealth(),
                                       building.getQueueSize()));
        }
        return state.toString();
    }

    /**
     * Runs a demo of five minutes from the menu of a new game.
     *
     * @return The state of its match.
     */
    private static String runDemo()
    {
        try (Harness game = new Harness(false))
        {
            final PlayScene scene = start(game);
            final Match match = scene.getMatch();
            assertEquals(Fog.OFF, match.getSight().getFog());
            assertNotNull(match.getRivals().get(1));
            assertNotNull(match.getRivals().get(2));
            game.steps(FIVE_MINUTES);
            assertSame(match, scene.getMatch());
            assertEquals(FIVE_MINUTES * Fixtures.STEP, match.getTime(), 1.0);
            assertTrue(scene.getPanel().getTally().isShown(1));
            assertTrue(match.getRivals().get(1).getDecisions() > 0);
            assertTrue(match.getRivals().get(2).getDecisions() > 0);
            return state(match);
        }
    }

    /**
     * Two runs of five minutes of the demo of a game with one seed give the same state.
     */
    @Test
    void testSameState()
    {
        final String first = runDemo();
        final String second = runDemo();
        assertTrue(first.contains("u "));
        assertEquals(first, second);
    }

    /**
     * The camera follows a fight: once the director has kept its first point long enough, a fight farther than
     * {@value Director#MOVE} m becomes its point, and the camera reaches it.
     */
    @Test
    void testCamera()
    {
        harness = new Harness(false);
        final PlayScene scene = start(harness);
        harness.frames(Harness.SECOND);
        final Director director = scene.getDemo().getDirector();
        assertTrue(director.isChosen());
        final Match match = scene.getMatch();
        final double[] place = findPlace(match, director.getPointX(), director.getPointY());
        final long raider = match.addUnit(Kind.GOBLIN_RAIDER, 1, place[0], place[1]);
        final long guard = match.addUnit(Kind.SKELETON_GUARD, 2, place[0] + 0.8, place[1]);
        harness.frames(Sight.PERIOD * 2);
        match.give(Order.toward(OrderType.ATTACK, 1, new long[]
        {
            raider
        }, guard));
        match.give(Order.toward(OrderType.ATTACK, 2, new long[]
        {
            guard
        }, raider));
        harness.steps((int) (Director.STAY + 2 * Director.PERIOD) * Harness.SECOND);
        assertEquals(place[0] + 0.4, director.getPointX(), 1.5);
        assertEquals(place[1], director.getPointY(), 1.5);
        harness.steps(2 * Harness.SECOND);
        final double halfWidth = Lens.VIEW / 2.0;
        final double halfHeight = Lens.HEIGHT / 2.0 / Lens.SCALE;
        final double x = Math.clamp(director.getPointX(), halfWidth, Level.SIZE - halfWidth);
        final double y = Math.clamp(director.getPointY(), halfHeight, Level.SIZE - halfHeight);
        assertEquals(x, scene.getCamera().getX(), 0.5);
        assertEquals(y, scene.getCamera().getY(), 0.5);
    }

    /**
     * Finds a free cell farther than {@value #FAR} m from a point, toward the middle of the map.
     *
     * @param match The match.
     * @param x The horizontal coordinate of the point, in meters.
     * @param y The vertical coordinate of the point, in meters.
     * @return The middle of the cell, in meters.
     */
    private static double[] findPlace(Match match, double x, double y)
    {
        final double middle = Level.SIZE / 2.0;
        final double angle = Math.atan2(middle - y, middle - x);
        double[] place = null;
        for (int distance = (int) FAR; distance < Level.SIZE && place == null; distance++)
        {
            final int cellX = (int) (x + Math.cos(angle) * distance);
            final int cellY = (int) (y + Math.sin(angle) * distance);
            if (match.getGround().isPassable(cellX, cellY) && match.getGround().isPassable(cellX + 1, cellY))
            {
                place = new double[]
                {
                    cellX + 0.5, cellY + 0.5
                };
            }
        }
        assertNotNull(place);
        return place;
    }

    /**
     * Any key goes back to the menu, a click too.
     */
    @Test
    void testBack()
    {
        harness = new Harness(false);
        start(harness);
        harness.frames(Harness.SECOND);
        harness.tap(Key.SPACE);
        harness.frames(1);
        assertEquals(MenuScene.MAIN, harness.menu().getPage());
        start(harness);
        harness.frames(Harness.SECOND);
        harness.click(PointerButton.LEFT, Lens.X + Lens.WIDTH / 2.0, Lens.Y + Lens.HEIGHT / 2.0);
        harness.frames(1);
        assertEquals(MenuScene.MAIN, harness.menu().getPage());
    }

    /**
     * The end of a match shows the name of the winning faction, and the next match starts {@value Demo#NEXT} s later.
     */
    @Test
    void testNext()
    {
        harness = new Harness(false);
        final PlayScene scene = start(harness);
        harness.frames(Harness.SECOND);
        final Match match = scene.getMatch();
        match.give(Order.surrender(2));
        harness.frames(2);
        assertEquals(1, match.getResult());
        assertTrue(scene.getBanner().isShown());
        final String winner = harness.getGame().getStrings().get(match.getSide(1).getFaction().getKey());
        assertEquals(winner, scene.getBanner().getTitle());
        harness.steps((int) (Demo.NEXT - 1.0) * Harness.SECOND);
        assertTrue(scene.getBanner().isShown());
        harness.steps(2 * Harness.SECOND);
        assertNotSame(match, scene.getMatch());
        assertFalse(scene.getBanner().isShown());
        assertTrue(scene.getDemo().isOn());
    }
}
