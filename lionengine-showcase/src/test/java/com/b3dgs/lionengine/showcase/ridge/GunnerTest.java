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
package com.b3dgs.lionengine.showcase.ridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests of the computer: its aim, its crops, its drives and its leap, on small arranged grounds.
 */
final class GunnerTest
{
    /** The data. */
    private Fixtures fixtures;
    /** The match. */
    private Match match;

    /**
     * Loads the data.
     */
    @BeforeEach
    void before()
    {
        fixtures = new Fixtures();
    }

    /**
     * Closes the data.
     */
    @AfterEach
    void after()
    {
        fixtures.close();
    }

    /**
     * Starts a match of the computer on the flat ground without wind, with some of the carts only.
     *
     * @param skill The skill.
     * @param carts The carts kept, in ascending order.
     */
    private void start(Skill skill, int... carts)
    {
        match = fixtures.startFlat(Seat.COMPUTER, skill);
        int kept = 0;
        for (int i = 0; i < Tuning.CARTS; i++)
        {
            if (kept < carts.length && carts[kept] == i)
            {
                kept++;
            }
            else
            {
                match.getField().getCarts().lose(match.getCart(i), true);
            }
        }
    }

    /**
     * Plays the turn of the computer up to its shot.
     *
     * @return The crop it shot.
     */
    private Crop awaitShot()
    {
        fixtures.play(match, Phase.FLIGHT);
        final int fire = Math.max(Fixtures.find(match, EventKind.FIRE), Fixtures.find(match, EventKind.LEAP));
        return match.getEvents().getCrop(fire);
    }

    /**
     * Returns how far the next blast is from a cart.
     *
     * @param index The index of the cart.
     * @return The distance to its box, in meters.
     */
    private double awaitMiss(int index)
    {
        final int blast = fixtures.await(match, EventKind.BLAST);
        return Blasts.getDistance(match.getCart(index),
                                  match.getEvents().getX(blast),
                                  match.getEvents().getY(blast));
    }

    /**
     * Test that a hard computer lands within a meter of a target 15 m away at its first shot, whatever it draws.
     *
     * @param draws The numbers drawn from the match before.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        0, 1, 2, 3, 4, 5, 6, 7
    })
    void testAim(int draws)
    {
        start(Skill.HARD, 0, 1);
        match.getCart(1).put(17.0, Fixtures.FLAT);
        for (int i = 0; i < draws; i++)
        {
            match.getField().getRandom().nextDouble();
        }
        awaitShot();
        final double miss = awaitMiss(1);

        assertTrue(miss < 1.0, "Miss " + miss);
    }

    /**
     * Test that the computer thinks, turns its barrel at the speed of the keys, charges and releases, and that the
     * command given is ignored.
     */
    @Test
    void testCommands()
    {
        start(Skill.NORMAL, 0, 1);
        fixtures.getCommand().setDrive(1);
        fixtures.getCommand().setCrop(Crop.CLOD);
        fixtures.getCommand().shoot(120.0, 0.7);
        final Cart cart = match.getCart(0);
        double angle = cart.getAngle();
        final double place = cart.getX();
        double power = 0.0;
        int thought = 0;
        int charged = 0;
        while (match.getPhase() == Phase.AIM)
        {
            power = match.getPower();
            fixtures.step(match);
            assertEquals(angle, cart.getAngle(), Tuning.TURN_SPEED * Fixtures.STEP + 1.0e-9);
            thought += match.isCharging() || cart.getAngle() != angle ? 0 : 1;
            charged += match.isCharging() ? 1 : 0;
            angle = cart.getAngle();
        }
        final int fire = Fixtures.find(match, EventKind.FIRE);

        assertTrue(thought >= 35, "Thought " + thought);
        assertTrue(charged > 20, "Charged " + charged);
        assertEquals(power, match.getEvents().getValue(fire), 1.0e-9);
        assertNotEquals(Crop.CLOD, match.getEvents().getCrop(fire));
        assertEquals(place, cart.getX(), 1.0e-9);
        fixtures.getCommand().clear();
        fixtures.play(match, Phase.READY);
        assertEquals(Seat.PLAYER, match.getSeat(match.getCrew()));
        fixtures.play(match, Phase.AIM);
        fixtures.shoot(match, Crop.CLOD, 120.0, 0.7);
        assertEquals(Crop.CLOD, match.getEvents().getCrop(Fixtures.find(match, EventKind.FIRE)));
    }

    /**
     * Test the pumpkin on a target with much health, and the apple once none is left or on a weaker one.
     */
    @Test
    void testPumpkin()
    {
        start(Skill.HARD, 0, 1);
        match.getCart(1).put(17.0, Fixtures.FLAT);
        assertEquals(Crop.PUMPKIN, awaitShot());

        start(Skill.HARD, 0, 1);
        match.getCart(1).put(17.0, Fixtures.FLAT);
        match.getPouch(0).use(Crop.PUMPKIN);
        assertEquals(Crop.APPLE, awaitShot());

        start(Skill.HARD, 0, 1);
        match.getCart(1).put(17.0, Fixtures.FLAT);
        match.getCart(1).hurt(40);
        assertEquals(Crop.APPLE, awaitShot());
        assertTrue(awaitMiss(1) < 1.0);
    }

    /**
     * Test the grapes on two targets next to each other.
     */
    @Test
    void testGrapes()
    {
        start(Skill.HARD, 0, 1, 3);
        match.getCart(1).hurt(50);
        match.getCart(3).hurt(50);
        match.getCart(3).put(10.5, Fixtures.FLAT);

        assertEquals(Crop.GRAPES, awaitShot());
        fixtures.play(match, Phase.SETTLE);
        assertTrue(match.getCart(1).getHealth() < 50);
        assertTrue(match.getCart(3).getHealth() < 50);
    }

    /**
     * Digs a room in the ground for a cart and puts it there.
     *
     * @param index The index of the cart.
     * @param column The middle of the room, a column.
     */
    private void cover(int index, int column)
    {
        for (int row = 20; row < 25; row++)
        {
            for (int i = column - 5; i < column + 5; i++)
            {
                match.getMap().clear(i, row);
            }
        }
        match.getMap().autoTile();
        match.getCart(index).put(column * Tuning.TILE, Fixtures.FLAT);
    }

    /**
     * Test the carrot on a target under the ground, where no arc goes.
     */
    @Test
    void testCarrot()
    {
        start(Skill.HARD, 0, 1);
        Fixtures.level(match, 44, 76, 9.0);
        cover(1, 60);

        assertEquals(Crop.CARROT, awaitShot());
        assertTrue(awaitMiss(1) < 1.0);
        assertTrue(match.getCart(1).getHealth() < Tuning.HEALTH);
    }

    /**
     * Covers a target with rock at the end of a passage open to the left, too low for the arc of a shot to reach it.
     *
     * @param skill The skill.
     * @param middle The column of the target, the passage starting at the column 44.
     */
    private void startPassage(Skill skill, int middle)
    {
        start(skill, 0, 1);
        for (int column = 44; column < middle + 12; column++)
        {
            for (int row = 0; row < 44; row++)
            {
                match.getMap().set(column, row, Ground.ROCK);
            }
        }
        for (int column = 44; column < middle + 3; column++)
        {
            for (int row = 20; row < 24; row++)
            {
                match.getMap().clear(column, row);
            }
        }
        match.getMap().autoTile();
        match.getCart(1).put(middle * Tuning.TILE, Fixtures.FLAT);
    }

    /**
     * Test the chestnut, that bounces and rolls to a target no arc reaches.
     */
    @Test
    void testChestnut()
    {
        startPassage(Skill.HARD, 62);

        assertEquals(Crop.CHESTNUT, awaitShot());
        fixtures.play(match, Phase.SETTLE);
        assertTrue(match.getCart(1).getHealth() < Tuning.HEALTH);
        assertEquals(2, match.getPouch(0).getCount(Crop.CHESTNUT));
    }

    /**
     * Starts a match with a target at a wall that no shot hurts much: under a rock, the crew without chestnut nor pumpkin.
     *
     * @param skill The skill.
     */
    private void startWall(Skill skill)
    {
        startPassage(skill, 64);
        match.getPouch(0).use(Crop.PUMPKIN);
        while (match.getPouch(0).has(Crop.CHESTNUT))
        {
            match.getPouch(0).use(Crop.CHESTNUT);
        }
    }

    /**
     * Test the clod on a target at a wall that no shot hurts much, once in the match, and never on a weak target.
     */
    @Test
    void testClod()
    {
        startWall(Skill.NORMAL);
        assertEquals(Crop.CLOD, awaitShot());
        fixtures.play(match, Phase.READY);
        fixtures.play(match, Phase.AIM);
        fixtures.shoot(match, Crop.APPLE, 10.0, 1.0);
        for (int turn = 3; turn < 9; turn += 2)
        {
            fixtures.play(match, Phase.READY);
            assertEquals(turn, match.getTurn());
            fixtures.play(match, Phase.AIM);
            assertNotEquals(Crop.CLOD, awaitShot());
            fixtures.play(match, Phase.READY);
            fixtures.play(match, Phase.AIM);
            fixtures.shoot(match, Crop.APPLE, 10.0, 1.0);
        }
        assertEquals(1, match.getPouch(0).getCount(Crop.CLOD));

        startWall(Skill.HARD);
        match.getCart(1).hurt(Tuning.HEALTH - Tuning.CLOD_HEALTH);
        assertNotEquals(Crop.CLOD, awaitShot());
    }

    /**
     * Test that an easy computer throws neither a chestnut nor a clod where the others do.
     */
    @Test
    void testEasyGround()
    {
        startPassage(Skill.EASY, 62);
        assertEquals(Crop.APPLE, awaitShot());

        startWall(Skill.EASY);
        assertEquals(Crop.APPLE, awaitShot());
    }

    /**
     * Test that an easy computer only shoots the apple, in the same places.
     */
    @Test
    void testEasy()
    {
        start(Skill.EASY, 0, 1);
        assertEquals(Crop.APPLE, awaitShot());

        start(Skill.EASY, 0, 1, 3);
        match.getCart(3).put(10.5, Fixtures.FLAT);
        assertEquals(Crop.APPLE, awaitShot());

        start(Skill.EASY, 0, 1);
        Fixtures.level(match, 44, 76, 9.0);
        cover(1, 60);
        assertEquals(Crop.APPLE, awaitShot());
    }

    /**
     * Puts the first cart in a pit 3 m deep, its only enemy in the rock, out of reach of every crop.
     *
     * @param skill The skill.
     */
    private void startPit(Skill skill)
    {
        start(skill, 0, 1);
        Fixtures.level(match, 0, 60, 8.0);
        Fixtures.level(match, 20, 44, Fixtures.FLAT);
        match.getCart(0).put(8.0, Fixtures.FLAT);
        Fixtures.level(match, 90, Tuning.COLUMNS, 14.0);
        for (int column = 90; column < Tuning.COLUMNS; column++)
        {
            for (int row = 0; row < 56; row++)
            {
                match.getMap().set(column, row, Ground.ROCK);
            }
        }
        cover(1, 130);
    }

    /**
     * Test that the computer leaps out of a pit without any arc to its target.
     */
    @Test
    void testPit()
    {
        startPit(Skill.HARD);
        final Cart cart = match.getCart(0);

        assertEquals(Crop.BEAN, awaitShot());
        assertTrue(cart.isLeaping());
        fixtures.play(match, Phase.SETTLE);
        assertEquals(8.0, cart.getFeet(), 0.01);
        assertEquals(1, match.getPouch(0).getCount(Crop.BEAN));

        startPit(Skill.HARD);
        match.getPouch(0).use(Crop.BEAN);
        match.getPouch(0).use(Crop.BEAN);
        assertEquals(Crop.APPLE, awaitShot());
    }

    /**
     * Test that the computer drives to a higher ground when no arc is fair, then shoots from there.
     */
    @Test
    void testDrive()
    {
        startPit(Skill.EASY);
        for (int i = 0; i < 8; i++)
        {
            Fixtures.level(match, 34 + i, 44, Fixtures.FLAT + (i + 1) / 4.0);
        }
        final Cart cart = match.getCart(0);

        assertEquals(Crop.APPLE, awaitShot());
        assertTrue(cart.getX() > 9.5, "Place " + cart.getX());
        assertTrue(cart.getFeet() > 6.0, "Height " + cart.getFeet());
        assertTrue(cart.getFuel() < Tuning.FUEL);
    }

    /**
     * Test that the computer refuses the arcs that hurt its own crew, and takes the target further away.
     */
    @Test
    void testOwnCrew()
    {
        start(Skill.HARD, 0, 1, 2, 3);
        match.getCart(1).put(14.0, Fixtures.FLAT);
        match.getCart(2).put(15.2, Fixtures.FLAT);
        match.getCart(3).put(24.0, Fixtures.FLAT);
        match.getPouch(0).use(Crop.PUMPKIN);

        assertEquals(Crop.APPLE, awaitShot());
        assertTrue(awaitMiss(3) < 1.0);
        assertEquals(Tuning.HEALTH, match.getCart(2).getHealth());
    }

    /**
     * Test that the computer drives to a supply crate near it, then shoots, unless it plays easily.
     *
     * @param skill The skill.
     */
    @ParameterizedTest
    @EnumSource
    void testCrate(Skill skill)
    {
        start(skill, 0, 1);
        match.getField().getCrates().enter(5.0, Crop.CHESTNUT);
        for (int i = 0; i < 300; i++)
        {
            match.getField().update(Fixtures.STEP);
        }
        assertFalse(match.getCrate(0).isFalling());
        awaitShot();

        assertEquals(skill == Skill.EASY ? 3 : 5, match.getPouch(0).getCount(Crop.CHESTNUT));
        assertEquals(skill == Skill.EASY ? 1 : 0, match.getCrateCount());
        assertEquals(skill == Skill.EASY ? 2.0 : 4.9, match.getCart(0).getX(), 0.2);
    }

    /**
     * Test that the computer leaves the shore for a higher ground once the tide came.
     */
    @Test
    void testTide()
    {
        start(Skill.NORMAL, 0, 1);
        for (int i = 0; i < 8; i++)
        {
            Fixtures.level(match, 12 + i * 2, 50, Fixtures.FLAT + (i + 1) / 4.0);
        }
        final Water water = match.getField().getSite().water();
        water.raise();
        while (water.isRising())
        {
            match.getField().update(Fixtures.STEP);
        }
        awaitShot();

        assertTrue(match.getCart(0).getFeet() > 6.0, "Height " + match.getCart(0).getFeet());
    }
}
