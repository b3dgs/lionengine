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
package com.b3dgs.lionengine.showcase.fell.app.figure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.showcase.fell.Fights;

/**
 * Tests the motion of a free part: it falls, bounces, turns, lies flat and rests.
 */
final class PieceTest
{
    /** Half the length of the rod, in meters. */
    private static final double HALF = 0.6;
    /** Radius of the ball, in meters. */
    private static final double RADIUS = 0.17;

    /** Part. */
    private final Piece piece = new Piece();
    /** Bounces of the step. */
    private final Bounces bounces = new Bounces();
    /** Bounces heard. */
    private int heard;

    /**
     * Creates the test.
     */
    PieceTest()
    {
        super();
    }

    /**
     * Starts a thin rod that stands on its end.
     *
     * @param height The height of its center.
     */
    private void rod(double height)
    {
        piece.start(0.0, height, false);
        piece.addCorner(0.0, height + HALF);
        piece.addCorner(0.0, height - HALF);
    }

    /**
     * Advances the part.
     *
     * @param steps The number of steps at most.
     * @return The steps before it rests.
     */
    private int play(int steps)
    {
        int count = 0;
        while (count < steps && !piece.isResting())
        {
            bounces.clear();
            piece.update(Fights.STEP, bounces);
            heard += bounces.getCount();
            count++;
        }
        return count;
    }

    /**
     * A rod thrown bounces, then lies flat on the ground within a few seconds, whatever its turn.
     *
     * @param turn The turn, in degrees per second.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        -500.0, -330.0, 15.0, 260.0, 420.0, 777.0
    })
    void testRod(double turn)
    {
        rod(1.2);
        piece.launch(1.5, 3.0, turn);

        assertTrue(play(600) < 420);

        assertTrue(piece.isResting());
        assertTrue(heard > 0);
        assertTrue(piece.getX() > 0.5);
        assertEquals(0.0, piece.getY(), 0.06);
        assertEquals(1.0, Math.abs(Angles.sin(piece.getAngle())), 0.02);
        assertFalse(piece.isHead());
    }

    /**
     * A part never sinks into the ground.
     */
    @Test
    void testGround()
    {
        rod(1.0);
        piece.launch(-2.0, 2.0, 600.0);
        for (int i = 0; i < 400; i++)
        {
            piece.update(Fights.STEP, bounces);
            assertTrue(piece.getY() - HALF * Math.abs(Angles.cos(piece.getAngle())) > -1.0e-9);
        }
    }

    /**
     * A head rolls the way it goes, slows down and rests on its edge.
     */
    @Test
    void testHead()
    {
        piece.start(0.0, 1.6, true);
        piece.setRound(RADIUS);
        piece.launch(2.0, 3.0, 0.0);

        play(900);

        assertTrue(piece.isResting());
        assertTrue(piece.isHead());
        assertEquals(RADIUS, piece.getY(), 1.0e-3);
        assertTrue(piece.getX() > 1.0);
        assertTrue(piece.getAngle() < -90.0);
    }

    /**
     * A part does not leave the arena.
     */
    @Test
    void testWall()
    {
        piece.start(7.0, 1.0, false);
        piece.setRound(RADIUS);
        piece.launch(8.0, 2.0, 0.0);
        double farthest = 0.0;
        for (int i = 0; i < 200; i++)
        {
            piece.update(Fights.STEP, bounces);
            farthest = Math.max(farthest, piece.getX());
        }

        assertEquals(7.6, farthest, 1.0e-9);
        assertTrue(piece.getX() < 7.6);
    }

    /**
     * The motion is the same each time.
     */
    @Test
    void testDeterministic()
    {
        rod(1.0);
        piece.launch(1.0, 2.0, 400.0);
        play(100);
        final double x = piece.getX();
        final double angle = piece.getAngle();
        rod(1.0);
        piece.launch(1.0, 2.0, 400.0);
        play(100);

        assertEquals(x, piece.getX());
        assertEquals(angle, piece.getAngle());
    }
}
