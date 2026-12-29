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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Tests of the predictions of the arcs against the real shots.
 */
final class BallisticsTest
{
    /** Tolerance of a prediction, in meters. */
    private static final double TOLERANCE = 0.3;
    /** The angles shot at to the right, in degrees; the carts of the right side shoot to the left. */
    private static final double[] ANGLES =
    {
        25.0, 45.0, 62.0, 80.0
    };
    /** The powers, by angle. */
    private static final double[] POWERS =
    {
        0.9, 0.6, 0.8, 1.0
    };

    /** The data. */
    private Fixtures fixtures;
    /** The time of the flight before the step of its end, in seconds. */
    private double time;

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
     * Plays a real shot to its end.
     *
     * @param match The match, just after the shot.
     * @return The event of its end, {@code -1} if the shot is lost.
     */
    private int land(Match match)
    {
        int found = findEnd(match);
        while (found < 0 && match.getPhase() == Phase.FLIGHT)
        {
            time = match.getPhaseTime();
            fixtures.step(match);
            found = findEnd(match);
        }
        return found;
    }

    /**
     * Finds the end of a shot in the last step.
     *
     * @param match The match.
     * @return The event, {@code -1} without any.
     */
    private static int findEnd(Match match)
    {
        int found = -1;
        for (final EventKind kind : new EventKind[]
        {
            EventKind.SPLASH, EventKind.BLAST, EventKind.HEAP, EventKind.BORE
        })
        {
            found = Math.max(found, Fixtures.find(match, kind));
        }
        return found;
    }

    /**
     * Checks the prediction of a shot of the first cart that plays.
     *
     * @param match The match, aiming.
     * @param crop The crop.
     * @param angle The angle, in degrees.
     * @param power The power.
     * @return What the shot meets.
     */
    private Landing check(Match match, Crop crop, double angle, double power)
    {
        final String shot = match.getLandscape() + " " + crop + " " + angle + " " + power + " " + match.getWind();
        final Ballistics ballistics = match.getBallistics();
        ballistics.trace(Fixtures.STEP, match.getPlayer(), crop, angle, power);
        fixtures.shoot(match, crop, angle, power);
        time = 0.0;
        final int end = land(match);

        assertEquals(ballistics.getLanding() == Landing.NOTHING, end < 0, shot);
        if (end >= 0)
        {
            final EventKind kind = match.getEvents().getKind(end);
            assertEquals(ballistics.getLanding() == Landing.WATER, kind == EventKind.SPLASH, shot);
            assertEquals(ballistics.getX(), match.getEvents().getX(end), TOLERANCE, shot);
            assertEquals(ballistics.getY(), match.getEvents().getY(end), TOLERANCE, shot);
            assertEquals(ballistics.getTime(), time, 0.05, shot);
            if (kind == EventKind.BORE)
            {
                final int burst = fixtures.await(match, EventKind.BLAST);
                assertEquals(ballistics.getBurstX(), match.getEvents().getX(burst), TOLERANCE, shot);
                assertEquals(ballistics.getBurstY(), match.getEvents().getY(burst), TOLERANCE, shot);
            }
        }
        return ballistics.getLanding();
    }

    /**
     * Test each crop that flies as a shot, at four angles and powers, without wind and with a strong one on each side.
     *
     * @param landscape The landscape.
     */
    @ParameterizedTest
    @EnumSource
    void testShots(Landscape landscape)
    {
        final int[] landings = new int[Landing.values().length];
        for (final Crop crop : new Crop[]
        {
            Crop.APPLE, Crop.GRAPES, Crop.CARROT, Crop.PUMPKIN, Crop.CLOD
        })
        {
            for (int i = 0; i < ANGLES.length; i++)
            {
                for (int wind = -9; wind <= 9; wind += 9)
                {
                    final Match match = fixtures.start(i + 1L, landscape);
                    fixtures.play(match, Phase.AIM);
                    Fixtures.setWind(match, wind);
                    landings[check(match, crop, ANGLES[i], POWERS[i]).ordinal()]++;
                }
            }
        }
        assertTrue(landings[Landing.GROUND.ordinal()] > 20, "Ground " + landings[Landing.GROUND.ordinal()]);
    }

    /**
     * Test the shot that meets a cart, the one that shot it when it falls back on it, and one into the ground before
     * the barrel.
     */
    @Test
    void testCarts()
    {
        Match match = fixtures.startFlat();
        assertEquals(Landing.CART, check(match, Crop.APPLE, 0.0, 1.0));
        assertEquals(1, match.getBallistics().getTarget());

        match = fixtures.startFlat();
        assertEquals(Landing.CART, check(match, Crop.APPLE, 90.0, 0.3));
        assertEquals(0, match.getBallistics().getTarget());

        match = fixtures.startFlat();
        Fixtures.level(match, 11, 20, 8.0);
        assertEquals(Landing.GROUND, check(match, Crop.APPLE, 0.0, 1.0));
        assertEquals(1, match.getBallistics().getPointCount());
    }

    /**
     * Test that the bounces of a chestnut are followed closely: a small difference grows at each step of the ground, so
     * half of the bursts are within half a meter and seven out of ten within 1.25 m, less than half the reach of one.
     */
    @Test
    void testBounces()
    {
        final int[] near = new int[2];
        int bursts = 0;
        int lost = 0;
        for (int i = 0; i < 90; i++)
        {
            final Match match = fixtures.start(i / 3 + 1L, Landscape.values()[i % Landscape.COUNT]);
            fixtures.play(match, Phase.AIM);
            final double angle = 20.0 + i * 37 % 140;
            final double power = 0.3 + i * 13 % 70 / 100.0;
            final Ballistics arc = match.getBallistics();
            arc.trace(Fixtures.STEP, match.getPlayer(), Crop.CHESTNUT, angle, power);
            fixtures.shoot(match, Crop.CHESTNUT, angle, power);
            final int end = land(match);
            final boolean burst = end >= 0 && match.getEvents().getKind(end) == EventKind.BLAST;
            lost += burst == arc.isBursting() ? 0 : 1;
            if (burst)
            {
                final double miss = Math.hypot(arc.getBurstX() - match.getEvents().getX(end),
                                               arc.getBurstY() - match.getEvents().getY(end));
                bursts++;
                near[0] += miss < 0.5 ? 1 : 0;
                near[1] += miss < 1.25 ? 1 : 0;
            }
        }
        final String counts = bursts + " " + near[0] + " " + near[1] + " " + lost;

        assertTrue(bursts > 40, counts);
        assertTrue(near[0] * 2 >= bursts, counts);
        assertTrue(near[1] * 10 >= bursts * 7, counts);
        assertTrue(lost <= 9, counts);
    }

    /**
     * Test the points of an arc: from the muzzle to the end, over the ground, and nothing changed in the match.
     */
    @Test
    void testPoints()
    {
        final Match match = fixtures.startFlat();
        final long state = Fixtures.hash(match);
        final Ballistics ballistics = match.getBallistics();
        ballistics.trace(Fixtures.STEP, 0, Crop.APPLE, 60.0, 0.6);
        final int last = ballistics.getPointCount() - 1;

        assertEquals(ballistics.getTime(), last * Fixtures.STEP, 1.0e-9);
        assertEquals(2.0 + Tuning.BARREL * 0.5, ballistics.getPointX(0), 1.0e-6);
        assertEquals(ballistics.getX(), ballistics.getPointX(last));
        assertEquals(ballistics.getY(), ballistics.getPointY(last));
        assertEquals(Events.NO_CART, ballistics.getTarget());
        double highest = 0.0;
        for (int i = 1; i <= last; i++)
        {
            assertTrue(ballistics.getPointX(i) >= ballistics.getPointX(i - 1));
            highest = Math.max(highest, ballistics.getPointY(i));
        }
        assertEquals(11.8, highest, 0.2);
        assertEquals(state, Fixtures.hash(match));
        assertEquals(0, match.getFlyingCount());
    }

    /**
     * Test the arcs without a shot of their own: a cart that throws itself lands where it is told, and a chestnut
     * bounces first where its arc ends.
     */
    @Test
    void testOthers()
    {
        Match match = fixtures.startFlat();
        match.getBallistics().trace(Fixtures.STEP, 0, Crop.BEAN, 60.0, 1.0);
        fixtures.shoot(match, Crop.BEAN, 60.0, 1.0);
        while (match.getCart(0).isLeaping())
        {
            fixtures.step(match);
        }
        assertEquals(match.getBallistics().getX(), match.getCart(0).getX(), TOLERANCE);
        assertEquals(match.getBallistics().getY(), match.getCart(0).getY(), TOLERANCE);

        match = fixtures.startFlat();
        Fixtures.setWind(match, 6);
        match.getBallistics().trace(Fixtures.STEP, 0, Crop.CHESTNUT, 45.0, 0.6);
        fixtures.shoot(match, Crop.CHESTNUT, 45.0, 0.6);
        final int bounce = fixtures.await(match, EventKind.BOUNCE);
        assertEquals(match.getBallistics().getX(), match.getEvents().getX(bounce), TOLERANCE);
    }
}
