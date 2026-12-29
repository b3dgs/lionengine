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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests of the carts: their drive, what stops it, their barrel, their falls and the water.
 */
final class CartTest
{
    /** Tolerance of the places, in meters. */
    private static final double EPSILON = 1.0e-6;
    /** Steps that use the whole fuel. */
    private static final int LONG = 240;

    /** The data. */
    private Fixtures fixtures;
    /** The match, on a flat ground, its first cart aiming at 2 m from the left. */
    private Match match;
    /** The cart that plays. */
    private Cart cart;

    /**
     * Starts the match.
     */
    @BeforeEach
    void before()
    {
        fixtures = new Fixtures();
        match = fixtures.startFlat();
        cart = match.getCart(0);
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
     * Test that a cart drives 5 m in a turn, at its speed, then stays.
     */
    @Test
    void testFuel()
    {
        match.getCart(1).put(30.0, Fixtures.FLAT);
        fixtures.getCommand().setDrive(1);
        fixtures.play(match, 60);

        assertEquals(2.0 + Tuning.DRIVE_SPEED, cart.getX(1.0), 0.05);
        assertTrue(cart.isRolling());
        fixtures.play(match, LONG);
        assertEquals(7.0, cart.getX(1.0), EPSILON);
        assertEquals(0.0, cart.getFuel(), EPSILON);
        assertFalse(cart.isRolling());
        assertTrue(cart.isGrounded());
    }

    /**
     * Test that a step of two tiles is climbed and gone down, and a wall of three is not climbed.
     */
    @Test
    void testSteps()
    {
        Fixtures.level(match, 12, 16, 5.5);
        fixtures.getCommand().setDrive(1);
        fixtures.play(match, 60);

        assertEquals(5.5, cart.getFeet(), EPSILON);
        fixtures.play(match, 90);
        assertEquals(Fixtures.FLAT, cart.getFeet(), EPSILON);
        assertTrue(cart.getX() > 5.0);

        match = fixtures.startFlat();
        cart = match.getCart(0);
        Fixtures.level(match, 12, 16, 5.75);
        fixtures.play(match, LONG);
        assertEquals(2.5, cart.getX(), 0.05);
        assertEquals(Fixtures.FLAT, cart.getFeet(), EPSILON);
        assertTrue(cart.getFuel() > 4.0);
    }

    /**
     * Test that the sides of the map stop a cart.
     */
    @Test
    void testSides()
    {
        fixtures.getCommand().setDrive(-1);
        fixtures.play(match, LONG);
        assertEquals(0.5, cart.getX(), EPSILON);

        cart.put(38.0, Fixtures.FLAT);
        cart.setFuel(Tuning.FUEL);
        fixtures.getCommand().setDrive(1);
        fixtures.play(match, LONG);
        assertEquals(39.5, cart.getX(), EPSILON);
    }

    /**
     * Test that another cart stops a cart, and that a cart put over another one rolls apart.
     */
    @Test
    void testOtherCart()
    {
        final Cart other = match.getCart(1);
        other.put(5.0, Fixtures.FLAT);
        fixtures.getCommand().setDrive(1);
        fixtures.play(match, LONG);

        assertEquals(4.0, cart.getX(), 0.05);
        assertEquals(5.0, other.getX(), EPSILON);
        fixtures.getCommand().clear();
        cart.put(4.6, Fixtures.FLAT);
        fixtures.play(match, 120);
        assertTrue(other.getX() - cart.getX() >= Tuning.CART_WIDTH - EPSILON);
    }

    /**
     * Test the barrel: turned by the keys at 60 degrees per second, set at once by a pointer, in the upper half, the
     * cart facing its side.
     */
    @Test
    void testBarrel()
    {
        assertEquals(45.0, cart.getAngle(), EPSILON);
        assertFalse(cart.isFacingLeft());
        assertEquals(135.0, match.getCart(4).getAngle(), EPSILON);
        fixtures.getCommand().setTurn(1);
        fixtures.play(match, 60);
        assertEquals(105.0, cart.getAngle(), EPSILON);
        assertTrue(cart.isFacingLeft());
        fixtures.play(match, 120);
        assertEquals(180.0, cart.getAngle(), EPSILON);
        fixtures.getCommand().setAngle(-20.0);
        fixtures.step(match);
        assertEquals(0.0, cart.getAngle(), EPSILON);
    }

    /**
     * Test that a cart falls when the ground is dug under it, without damage from a low height.
     */
    @Test
    void testDug()
    {
        Fixtures.ground(match).dig(2.0, 5.0, 1.5);
        fixtures.step(match);
        fixtures.step(match);
        assertFalse(cart.isGrounded());
        fixtures.play(match, 60);

        assertTrue(cart.isGrounded());
        assertTrue(cart.getFeet() < 4.5);
        assertEquals(Tuning.HEALTH, cart.getHealth());
    }

    /**
     * Test the damage of a landing: 4 for each meter per second above 9, none under it.
     *
     * @param height The height of the fall, in meters.
     * @param damage The damage expected.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "4.0, 0", "6.0, 7", "10.0, 20"
    })
    void testFall(double height, int damage)
    {
        cart.put(2.0, Fixtures.FLAT + height);
        fixtures.play(match, 30);
        final int land = damage > 0 ? fixtures.await(match, EventKind.LAND) : -1;
        fixtures.play(match, 60);

        assertTrue(cart.isGrounded());
        assertEquals((float) (Tuning.HEALTH - damage), (float) cart.getHealth(), 1.0F);
        assertEquals(damage > 0, land >= 0);
    }

    /**
     * Test that a cart whose wheels are a quarter of a meter under the water sinks: lost at once, and its turn with it.
     */
    @Test
    void testSink()
    {
        Fixtures.level(match, 0, 20, 2.0);
        cart.put(2.0, 2.0);
        fixtures.play(match, 10);
        assertTrue(cart.isAlive());

        Fixtures.level(match, 0, 20, 1.75);
        final int sunk = fixtures.await(match, EventKind.SUNK);
        assertEquals(0, match.getEvents().getCart(sunk));
        assertFalse(cart.isAlive());
        assertTrue(cart.isSunk());
        assertEquals(0, cart.getHealth());
        assertEquals(2.0, cart.getX(0.5), EPSILON);
        assertEquals(-1, Fixtures.find(match, EventKind.BLAST));
        assertEquals(2, match.getLeft(0));
        assertEquals(Phase.SETTLE, match.getPhase());
    }
}
