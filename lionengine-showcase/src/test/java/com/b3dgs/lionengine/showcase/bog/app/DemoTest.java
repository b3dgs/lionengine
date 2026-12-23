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
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.showcase.bog.Board;
import com.b3dgs.lionengine.showcase.bog.Building;
import com.b3dgs.lionengine.showcase.bog.DemoBattle;
import com.b3dgs.lionengine.showcase.bog.Fixtures;
import com.b3dgs.lionengine.showcase.bog.Fog;
import com.b3dgs.lionengine.showcase.bog.Level;
import com.b3dgs.lionengine.showcase.bog.Match;
import com.b3dgs.lionengine.showcase.bog.MatchProbe;
import com.b3dgs.lionengine.showcase.bog.Order;
import com.b3dgs.lionengine.showcase.bog.Samples;
import com.b3dgs.lionengine.showcase.bog.Side;
import com.b3dgs.lionengine.showcase.bog.Unit;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests the demo of the menu (real-time-strategy.md, "The demo", ADR-0287, ADR-0314): a random battle of two computer
 * players with the fog off and the resources of both sides, the same state after two runs of five minutes with one seed
 * (the next battles included), the camera following the battle, any key or click back to the menu, the next battle once
 * one is over, the next match after the end of one.
 */
final class DemoTest
{
    /** Steps of five minutes. */
    private static final int FIVE_MINUTES = 5 * 60 * Harness.SECOND;
    /** Tries of the camera to settle on the point of the director. */
    private static final int TRIES = 20;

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
            for (int statistic = 0; statistic < Fixtures.STATISTICS; statistic++)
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
            assertTrue(MatchProbe.hasComputer(match, 1));
            assertTrue(MatchProbe.hasComputer(match, 2));
            final DemoBattle battle = scene.getDemo().getBattle();
            assertTrue(MatchProbe.armyOf(battle, 1) >= Fixtures.DEMO_LEAST
                       && MatchProbe.armyOf(battle, 2) >= Fixtures.DEMO_LEAST);
            game.steps(Harness.SECOND);
            assertTrue(MatchProbe.decisionsOf(match, 1) > 0);
            assertTrue(MatchProbe.decisionsOf(match, 2) > 0);
            game.steps(FIVE_MINUTES - Harness.SECOND);
            assertNotSame(match, scene.getMatch());
            assertTrue(scene.getDemo().isOn());
            assertTrue(scene.getPanel().getTally().isShown(1));
            return state(scene.getMatch());
        }
    }

    /**
     * Two runs of five minutes of the demo of a game with one seed give the same state, the battles over within them
     * followed by the next.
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
     * The camera starts over the middle of the battle and follows it: the point of the director stays near the
     * fronts of the armies, and the camera reaches it once the point is kept.
     */
    @Test
    void testCamera()
    {
        harness = new Harness(false);
        final PlayScene scene = start(harness);
        final DemoBattle battle = scene.getDemo().getBattle();
        final double middleX = (battle.getFrontX(1) + battle.getFrontX(2)) / 2.0;
        final double middleY = (battle.getFrontY(1) + battle.getFrontY(2)) / 2.0;
        final double halfWidth = Lens.VIEW / 2.0;
        final double halfHeight = Lens.HEIGHT / 2.0 / Lens.SCALE;
        assertEquals(Math.clamp(middleX, halfWidth, Level.SIZE - halfWidth), scene.getCamera().getX(), 1.0);
        assertEquals(Math.clamp(middleY, halfHeight, Level.SIZE - halfHeight), scene.getCamera().getY(), 1.0);
        harness.frames(Harness.SECOND);
        final Director director = scene.getDemo().getDirector();
        assertTrue(director.isChosen());
        harness.steps(10 * Harness.SECOND);
        assertTrue(Math.hypot(director.getPointX() - middleX,
                              director.getPointY() - middleY) < Fixtures.DEMO_FRONT * 2.0);
        boolean settled = false;
        for (int i = 0; i < TRIES && !settled; i++)
        {
            final double pointX = director.getPointX();
            final double pointY = director.getPointY();
            harness.steps(3 * Harness.SECOND);
            settled = Math.hypot(pointX - director.getPointX(), pointY - director.getPointY()) < 1E-9;
        }
        assertTrue(settled);
        final double x = Math.clamp(director.getPointX(), halfWidth, Level.SIZE - halfWidth);
        final double y = Math.clamp(director.getPointY(), halfHeight, Level.SIZE - halfHeight);
        assertEquals(x, scene.getCamera().getX(), 0.5);
        assertEquals(y, scene.getCamera().getY(), 0.5);
    }

    /**
     * The next battle starts {@value Fixtures#DEMO_AFTER} s after the last soldier of a side fell, the demo still on.
     */
    @Test
    void testBattleOver()
    {
        harness = new Harness(false);
        final PlayScene scene = start(harness);
        harness.frames(Harness.SECOND);
        final Match match = scene.getMatch();
        final Query units = match.getBoard().getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final Unit unit = match.getBoard().getUnit(units.getId(i));
            if (unit.getSide() == 1 && !unit.getKind().isWorker())
            {
                Samples.strikeDown(unit);
            }
        }
        harness.steps((int) (Fixtures.DEMO_AFTER - 1.0) * Harness.SECOND);
        assertSame(match, scene.getMatch());
        harness.steps(2 * Harness.SECOND);
        assertNotSame(match, scene.getMatch());
        assertTrue(scene.getDemo().isOn());
        assertFalse(scene.getBanner().isShown());
        assertTrue(MatchProbe.countSoldiers(scene.getMatch(), 1) >= Fixtures.DEMO_LEAST);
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
