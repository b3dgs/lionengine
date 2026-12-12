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
package com.b3dgs.lionengine.showcase.nebula;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests of the rules of a flight, without image or sound: the phases, the moth and its bounds, the bolts of each
 * power, the foes shot down, the rock breaking, the sparks, the shields, the orbs of a wasp, the weave of a drone, the
 * stones bouncing, the nebula crossed, and the waves drawn from the seed (ADR-0148); the weapons found as a bonus: their
 * patterns, the pickup switching the weapon until a hit, and the drops drawn from the seed (ADR-0315).
 */
final class StageTest
{
    /** One update step at 60 steps per second, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps per second. */
    private static final int SECOND = 60;
    /** Seed of the flights. */
    private static final long SEED = 7L;
    /** Tolerance of the positions, in meters. */
    private static final double DELTA = 1.0e-9;

    /** The stage. */
    private Stage stage;
    /** Events seen since the last reset, a combination of the event flags. */
    private int seen;

    /**
     * Creates the test.
     */
    StageTest()
    {
        super();
    }

    /**
     * Starts a flight with the default shields.
     */
    @BeforeEach
    void start()
    {
        stage = new Stage(SEED);
        stage.start(Tuning.DEFAULT_SHIELDS);
    }

    /**
     * Plays steps and collects their events.
     *
     * @param count The steps.
     * @param moveX The horizontal move asked.
     * @param moveY The vertical move asked.
     * @param fire {@code true} to hold the fire.
     */
    private void steps(int count, double moveX, double moveY, boolean fire)
    {
        for (int i = 0; i < count; i++)
        {
            stage.update(moveX, moveY, fire, STEP);
            seen |= stage.getEvents();
        }
    }

    /**
     * Plays steps without input.
     *
     * @param count The steps.
     */
    private void steps(int count)
    {
        steps(count, 0.0, 0.0, false);
    }

    /**
     * Waits for the end of the ready pause, then stops the waves and keeps the nebula from being crossed: a rock
     * stays far away, out of reach.
     */
    private void fly()
    {
        steps((int) (Tuning.READY_TIME * SECOND) + 1);
        assertEquals(Phase.FLYING, stage.getPhase());
        stage.getSky().addFoe(Kind.ROCK, 100.0, 5.0, 0.0, 0.0);
        stage.setTime(Tuning.FLIGHT_TIME);
        steps(1);
        seen = 0;
    }

    /**
     * Returns the position of the moth.
     *
     * @return The position.
     */
    private Transformable moth()
    {
        return stage.getSky().getPosition(stage.getSky().getMoth());
    }

    /**
     * Counts the bolts, the orbs or the sparks.
     *
     * @param layer The collision layer of the objects counted.
     * @return The count.
     */
    private int count(int layer)
    {
        final Query query = stage.getSky().getShotQuery();
        int count = 0;
        for (int i = 0; i < query.getCount(); i++)
        {
            if (stage.getSky().getLayer(query.getId(i)) == layer)
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Returns the number of foes, the far rock included once flying.
     *
     * @return The count.
     */
    private int foes()
    {
        return stage.getSky().getFoeQuery().getCount();
    }

    /**
     * Puts a still pebble ahead of the moth, on its line.
     *
     * @param ahead The distance ahead of the moth, in meters.
     */
    private void pebble(double ahead)
    {
        stage.getSky().addFoe(Kind.PEBBLE, moth().getX() + ahead, moth().getY(), 0.0, 0.0);
    }

    /**
     * A flight starts with its event and a pause where the moth moves but nothing is shot; then it flies.
     */
    @Test
    void testReady()
    {
        assertEquals(Phase.READY, stage.getPhase());
        assertEquals(Tuning.DEFAULT_SHIELDS, stage.getShields());
        assertEquals(Tuning.DEFAULT_SHIELDS, stage.getMaxShields());
        assertEquals(1, stage.getPower());
        final double x = moth().getX();

        steps(SECOND / 2, 1.0, 0.0, true);

        assertEquals(Stage.EVENT_START, seen);
        assertEquals(Phase.READY, stage.getPhase());
        assertEquals(x + Tuning.MOTH_SPEED / 2.0, moth().getX(), 0.01);
        assertEquals(0, count(Sky.BOLT_LAYER));
        assertEquals(0.0, stage.getProgress(), DELTA);

        steps((int) (Tuning.READY_TIME * SECOND));

        assertEquals(Phase.FLYING, stage.getPhase());
        assertFalse(stage.isOver());
    }

    /**
     * The moth follows the move asked and stays inside the world on every side.
     */
    @Test
    void testBounds()
    {
        fly();

        steps(3 * SECOND, -1.0, -1.0, false);
        assertEquals(Tuning.MARGIN, moth().getX(), DELTA);
        assertEquals(Tuning.MARGIN, moth().getY(), DELTA);

        steps(3 * SECOND, 1.0, 1.0, false);
        assertEquals(Tuning.WIDTH - Tuning.MARGIN, moth().getX(), DELTA);
        assertEquals(Tuning.HEIGHT - Tuning.MARGIN, moth().getY(), DELTA);
    }

    /**
     * Holding the fire shoots a bolt each time the reload is over; the bolts fly right and end with their life.
     */
    @Test
    void testShots()
    {
        fly();

        steps(1, 0.0, 0.0, true);
        assertEquals(Stage.EVENT_SHOT, seen);
        assertEquals(1, count(Sky.BOLT_LAYER));

        steps(SECOND / 2 - 1, 0.0, 0.0, true);
        assertEquals(3, count(Sky.BOLT_LAYER));
        final Sky sky = stage.getSky();
        assertTrue(sky.getPosition(sky.getShotQuery().getId(0)).getX() > moth().getX() + 5.0);

        steps((int) (Tuning.BOLT_LIFE * SECOND) + 2);
        assertEquals(0, count(Sky.BOLT_LAYER));
    }

    /**
     * A spark raises the power: two bolts, then three; one more gives points instead.
     */
    @Test
    void testPower()
    {
        fly();
        final Sky sky = stage.getSky();

        sky.addSpark(moth().getX(), moth().getY());
        steps(2);
        assertEquals(2, stage.getPower());
        assertEquals(Stage.EVENT_SPARK, seen);
        assertEquals(0, count(Sky.SPARK_LAYER));
        steps(1, 0.0, 0.0, true);
        assertEquals(2, count(Sky.BOLT_LAYER));

        sky.addSpark(moth().getX(), moth().getY());
        steps(SECOND);
        assertEquals(Tuning.MAX_POWER, stage.getPower());
        steps(1, 0.0, 0.0, true);
        assertEquals(3, count(Sky.BOLT_LAYER));
        assertEquals(0, stage.getScore());

        sky.addSpark(moth().getX(), moth().getY());
        steps(2);
        assertEquals(Tuning.MAX_POWER, stage.getPower());
        assertEquals(Tuning.SPARK_POINTS, stage.getScore());
    }

    /**
     * A bolt bursts a pebble: the bolt is spent, the pebble gone, its points scored and its burst told at its place.
     */
    @Test
    void testPebbleShotDown()
    {
        fly();
        pebble(3.0);
        final double x = moth().getX() + 3.0;
        steps(1, 0.0, 0.0, true);
        assertEquals(2, foes());

        int bursts = 0;
        for (int i = 0; i < SECOND && stage.getScore() == 0; i++)
        {
            steps(1);
            bursts = stage.getBurstCount();
        }

        assertEquals(Kind.PEBBLE.getPoints(), stage.getScore());
        assertEquals(1, bursts);
        assertEquals(x, stage.getBurstX(0), DELTA);
        assertEquals(moth().getY(), stage.getBurstY(0), DELTA);
        assertEquals(Kind.PEBBLE.getSize() * 2.0, stage.getBurstSize(0), DELTA);
        assertNotEquals(0, seen & Stage.EVENT_BURST);
        steps(1);
        assertEquals(1, foes());
        assertEquals(0, count(Sky.BOLT_LAYER));
        assertEquals(0, stage.getBurstCount());
    }

    /**
     * A bolt is swept: in one long step it flies past a pebble, ending clear of it, and still bursts it.
     */
    @Test
    void testBoltSwept()
    {
        fly();
        final double ahead = 3.0;
        pebble(ahead);
        steps(1, 0.0, 0.0, true);
        final double hitch = 0.25;

        stage.update(0.0, 0.0, false, hitch);

        assertTrue(Tuning.BOLT_SPEED * hitch - ahead > (Kind.PEBBLE.getSize() + Tuning.BOLT_WIDTH) / 2.0);
        assertEquals(Kind.PEBBLE.getPoints(), stage.getScore());
        assertNotEquals(0, stage.getEvents() & Stage.EVENT_BURST);
    }

    /**
     * A rock takes three bolts, showing white at each, then breaks into two pebbles going apart.
     */
    @Test
    void testRockBreaks()
    {
        fly();
        final Sky sky = stage.getSky();
        final Foe rock = sky.addFoe(Kind.ROCK, moth().getX() + 4.0, moth().getY(), 0.0, 0.0);
        boolean flashed = false;
        for (int i = 0; i < 2 * SECOND && stage.getScore() == 0; i++)
        {
            steps(1, 0.0, 0.0, true);
            flashed |= rock.isFlashing();
        }
        steps(1);

        assertTrue(flashed);
        assertNotEquals(0, seen & Stage.EVENT_HIT);
        assertEquals(Kind.ROCK.getPoints(), stage.getScore());
        assertEquals(3, foes());
        final Query query = sky.getFoeQuery();
        final long first = query.getId(1);
        final long second = query.getId(2);
        assertEquals(Kind.PEBBLE, sky.getFoe(first).getKind());
        assertEquals(Kind.PEBBLE, sky.getFoe(second).getKind());
        assertTrue(sky.getMotion(first).getVelocityY() * sky.getMotion(second).getVelocityY() < 0.0);
        assertTrue(sky.getFoe(first).getAngle() * sky.getFoe(second).getAngle() <= 0.0);
    }

    /**
     * Every eighth foe shot down leaves a spark, which drifts to the left.
     */
    @Test
    void testSpark()
    {
        fly();
        for (int i = 0; i < Tuning.SPARK_EVERY; i++)
        {
            pebble(3.0 + i);
        }
        steps(1);
        for (int i = 0; i < 4 * SECOND && foes() > 1; i++)
        {
            steps(1, 0.0, 0.0, true);
        }
        steps(1);

        assertEquals(1, foes());
        assertEquals(Tuning.SPARK_EVERY * Kind.PEBBLE.getPoints(), stage.getScore());
        assertEquals(1, count(Sky.SPARK_LAYER));
    }

    /**
     * A foe touching the moth costs a shield and a power and bursts without points; the moth is then safe for a
     * while; the last shield lost ends the flight, which can be left after a moment.
     */
    @Test
    void testShields()
    {
        fly();
        final Sky sky = stage.getSky();
        sky.addSpark(moth().getX(), moth().getY());
        steps(2);
        assertEquals(2, stage.getPower());

        pebble(0.0);
        steps(2);
        assertEquals(Tuning.DEFAULT_SHIELDS - 1, stage.getShields());
        assertEquals(1, stage.getPower());
        assertEquals(0, stage.getScore());
        assertNotEquals(0, seen & Stage.EVENT_HURT);
        assertNotEquals(0, seen & Stage.EVENT_BURST);
        assertTrue(stage.getSafe() > 0.0);
        steps(1);
        assertEquals(1, foes());

        pebble(0.0);
        steps(SECOND);
        assertEquals(Tuning.DEFAULT_SHIELDS - 1, stage.getShields());
        assertEquals(2, foes());
        steps((int) (Tuning.SAFE_TIME * SECOND));
        assertEquals(Tuning.DEFAULT_SHIELDS - 2, stage.getShields());
        assertEquals(1, stage.getPower());

        steps((int) (Tuning.SAFE_TIME * SECOND) + 1);
        pebble(0.0);
        steps(2, 1.0, 0.0, true);
        assertEquals(0, stage.getShields());
        assertEquals(Phase.LOST, stage.getPhase());
        assertNotEquals(0, seen & Stage.EVENT_LOST);
        assertFalse(stage.isOver());
        final double x = moth().getX();

        steps((int) (Tuning.END_TIME * SECOND) + 1, 1.0, 0.0, true);
        assertTrue(stage.isOver());
        assertEquals(x, moth().getX(), DELTA);
    }

    /**
     * A wasp flies in, hovers, shoots orbs at the moth, which cost it a shield, then flies on and is removed.
     */
    @Test
    void testWasp()
    {
        fly();
        final Sky sky = stage.getSky();
        sky.addFoe(Kind.WASP, Tuning.WASP_HOVER_X + 1.0, moth().getY(), -Tuning.WASP_SPEED, 0.0);
        steps(2);
        final long id = sky.getFoeQuery().getId(1);

        steps((int) (Tuning.WASP_RELOAD * SECOND));
        assertTrue(sky.getPosition(id).getX() <= Tuning.WASP_HOVER_X);
        assertEquals(0.0, sky.getMotion(id).getVelocityX(), DELTA);
        assertEquals(1, count(Sky.ORB_LAYER));
        final long orb = sky.getShotQuery().getId(0);
        assertEquals(-Tuning.ORB_SPEED, sky.getMotion(orb).getVelocityX(), 0.5);

        steps(3 * SECOND);
        assertEquals(Tuning.DEFAULT_SHIELDS - 1, stage.getShields());

        assertEquals(2, foes());
        steps((int) (Tuning.WASP_STAY * SECOND));
        assertEquals(1, foes());
    }

    /**
     * A drone flies left, weaving around its line, and is removed once it left the world.
     */
    @Test
    void testDrone()
    {
        fly();
        final Sky sky = stage.getSky();
        final double line = Tuning.HEIGHT - 2.0;
        sky.addFoe(Kind.DRONE, Tuning.WIDTH, line, -Tuning.DRONE_SPEED, 0.0);
        steps(1);
        final Transformable drone = sky.getPosition(sky.getFoeQuery().getId(1));
        double low = line;
        double high = line;

        for (int i = 0; i < 2 * SECOND; i++)
        {
            steps(1);
            low = Math.min(low, drone.getY());
            high = Math.max(high, drone.getY());
        }

        assertEquals(Tuning.WIDTH - 2.0 * Tuning.DRONE_SPEED, drone.getX(), 0.2);
        assertEquals(line + Tuning.WEAVE, high, 0.1);
        assertEquals(line - Tuning.WEAVE, low, 0.1);

        steps(4 * SECOND);
        assertEquals(1, foes());
    }

    /**
     * Lists the drones that have not entered the world yet: those of a row just sent.
     *
     * @param sky The objects.
     * @param drones The drones found, filled from the first.
     * @return The number of drones found, the length of the array at most.
     */
    private static int incoming(Sky sky, long[] drones)
    {
        final Query query = sky.getFoeQuery();
        int count = 0;
        for (int i = 0; i < query.getCount() && count < drones.length; i++)
        {
            final long id = query.getId(i);
            if (sky.getFoe(id).getKind() == Kind.DRONE && sky.getPosition(id).getX() > Tuning.WIDTH)
            {
                drones[count] = id;
                count++;
            }
        }
        return count;
    }

    /**
     * The four drones of a row weave one after the other around the same line, inside the world.
     */
    @Test
    void testDroneRow()
    {
        final long[] drones = new long[4];
        final double[] low = new double[drones.length];
        final double[] high = new double[drones.length];
        stage.start(1000);
        final Sky sky = stage.getSky();
        for (int i = 0; i < 60 * SECOND && incoming(sky, drones) < drones.length; i++)
        {
            steps(1);
        }
        assertEquals(drones.length, incoming(sky, drones));
        for (int i = 0; i < drones.length; i++)
        {
            low[i] = sky.getPosition(drones[i]).getY();
            high[i] = low[i];
        }

        for (int step = 0; step < 3 * SECOND; step++)
        {
            steps(1);
            for (int i = 0; i < drones.length; i++)
            {
                final double y = sky.getPosition(drones[i]).getY();
                low[i] = Math.min(low[i], y);
                high[i] = Math.max(high[i], y);
            }
        }

        final double line = (low[0] + high[0]) / 2.0;
        for (int i = 0; i < drones.length; i++)
        {
            assertEquals(line, (low[i] + high[i]) / 2.0, 0.1);
            assertEquals(2.0 * Tuning.WEAVE, high[i] - low[i], 0.1);
            assertTrue(low[i] > 0.0);
            assertTrue(high[i] < Tuning.HEIGHT);
        }
    }

    /**
     * A stone bounces off the top and the bottom of the world.
     */
    @Test
    void testStoneBounces()
    {
        fly();
        final Sky sky = stage.getSky();
        sky.addFoe(Kind.PEBBLE, 15.0, Tuning.HEIGHT - 1.0, 0.0, 4.0);
        sky.addFoe(Kind.PEBBLE, 16.0, 1.0, 0.0, -4.0);
        steps(1);
        final long rising = sky.getFoeQuery().getId(1);
        final long falling = sky.getFoeQuery().getId(2);

        steps(SECOND / 2);

        assertEquals(-4.0, sky.getMotion(rising).getVelocityY(), DELTA);
        assertEquals(4.0, sky.getMotion(falling).getVelocityY(), DELTA);
        assertTrue(sky.getPosition(rising).getY() < Tuning.HEIGHT);
        assertTrue(sky.getPosition(falling).getY() > 0.0);
    }

    /**
     * Once the waves are over and the sky empty, the nebula is crossed: each shield left scores, and the moth flies on
     * to the right, out of the world.
     */
    @Test
    void testCrossed()
    {
        steps((int) (Tuning.READY_TIME * SECOND) + 1);
        stage.setTime(Tuning.FLIGHT_TIME);

        steps(1);

        assertEquals(Phase.CROSSED, stage.getPhase());
        assertEquals(Stage.EVENT_CROSSED, stage.getEvents());
        assertEquals(Tuning.DEFAULT_SHIELDS * Tuning.SHIELD_POINTS, stage.getScore());
        assertEquals(1.0, stage.getProgress(), DELTA);
        assertFalse(stage.isOver());

        steps(3 * SECOND, -1.0, 0.0, false);
        assertTrue(stage.isOver());
        assertTrue(moth().getX() > Tuning.WIDTH);
    }

    /**
     * Plays a whole flight without input and with shields to spare, and lists where the foes are after each second.
     *
     * @param flight The stage, a flight started.
     * @param kinds The kinds of foes seen, filled.
     * @return The positions.
     */
    private static List<Double> watch(Stage flight, Set<Kind> kinds)
    {
        final List<Double> positions = new ArrayList<>();
        final int seconds = (int) Tuning.FLIGHT_TIME + 20;
        for (int second = 0; second < seconds; second++)
        {
            for (int i = 0; i < SECOND; i++)
            {
                flight.update(0.0, 0.0, false, STEP);
            }
            final Sky sky = flight.getSky();
            final Query query = sky.getFoeQuery();
            for (int i = 0; i < query.getCount(); i++)
            {
                kinds.add(sky.getFoe(query.getId(i)).getKind());
                positions.add(Double.valueOf(sky.getPosition(query.getId(i)).getX()));
                positions.add(Double.valueOf(sky.getPosition(query.getId(i)).getY()));
            }
        }
        return positions;
    }

    /**
     * Gives the moth a weapon, by a pickup on the moth.
     *
     * @param weapon The weapon.
     */
    private void arm(Weapon weapon)
    {
        stage.getSky().addPickup(moth().getX(), moth().getY(), weapon);
        steps(2);
        assertEquals(weapon, stage.getWeapon());
        steps(SECOND);
    }

    /**
     * Returns the bullets in the air, in their creation order.
     *
     * @return The ids of the objects of the bullet layer.
     */
    private List<Long> bullets()
    {
        final Sky sky = stage.getSky();
        final Query query = sky.getShotQuery();
        final List<Long> bullets = new ArrayList<>();
        for (int i = 0; i < query.getCount(); i++)
        {
            if (sky.getLayer(query.getId(i)) == Sky.BOLT_LAYER)
            {
                bullets.add(query.getId(i));
            }
        }
        return bullets;
    }

    /**
     * Shoots the moth down a foe at a time, {@code count} times, with the fire held, noting after each the weapons the
     * foe dropped and removing them, so that the moth keeps its bolts.
     *
     * @param flight The stage of the flight, started.
     * @param count The foes shot down.
     * @return A line per foe: the weapon it dropped, or a dash.
     */
    private List<String> drops(Stage flight, int count)
    {
        stage = flight;
        fly();
        final Sky sky = stage.getSky();
        final List<String> drops = new ArrayList<>();
        for (int kill = 0; kill < count; kill++)
        {
            pebble(3.0);
            steps(1);
            for (int i = 0; i < SECOND && foes() > 1; i++)
            {
                steps(1, 0.0, 0.0, true);
            }
            steps(1);
            String dropped = "-";
            final Query query = sky.getShotQuery();
            for (int i = query.getCount() - 1; i >= 0; i--)
            {
                if (sky.getLayer(query.getId(i)) == Sky.PICKUP_LAYER)
                {
                    dropped = sky.getWeapon(query.getId(i)).name();
                    sky.remove(query.getId(i));
                }
            }
            drops.add(dropped);
        }
        return drops;
    }

    /**
     * The spread shoots five bullets in a fan, ahead, shorter than the bolts, and the all-round four: ahead, up and
     * down at an angle, and behind; each weapon has its own reload and damage.
     */
    @Test
    void testPatterns()
    {
        assertEquals(1, Weapon.BOLT.getCount(1));
        assertTrue(Weapon.SPREAD.getRange() < Weapon.BOLT.getRange());
        assertTrue(Weapon.SPREAD.getReload() > Weapon.BOLT.getReload());
        assertTrue(Weapon.AROUND.getDamage() > Weapon.BOLT.getDamage());
        fly();
        final Sky sky = stage.getSky();
        sky.addSpark(moth().getX(), moth().getY());
        steps(SECOND);
        sky.addSpark(moth().getX(), moth().getY());
        steps(SECOND);
        assertEquals(Tuning.MAX_POWER, stage.getPower());
        arm(Weapon.SPREAD);

        steps(1, 0.0, 0.0, true);

        List<Long> bullets = bullets();
        assertEquals(5, bullets.size());
        double previous = -Double.MAX_VALUE;
        for (final long id : bullets)
        {
            assertEquals(Weapon.SPREAD, sky.getWeapon(id));
            assertTrue(sky.getMotion(id).getVelocityX() > 0.0);
            assertTrue(sky.getMotion(id).getVelocityY() > previous);
            previous = sky.getMotion(id).getVelocityY();
        }
        assertEquals(0.0, sky.getMotion(bullets.get(2)).getVelocityY(), DELTA);
        assertEquals(-sky.getMotion(bullets.get(0)).getVelocityY(), sky.getMotion(bullets.get(4)).getVelocityY(), DELTA);
        steps((int) (Weapon.SPREAD.getLife() * SECOND) + 2);
        assertEquals(0, bullets().size());

        arm(Weapon.AROUND);
        steps(1, 0.0, 0.0, true);

        bullets = bullets();
        assertEquals(4, bullets.size());
        final Set<Long> directions = new TreeSet<>();
        for (final long id : bullets)
        {
            assertEquals(Weapon.AROUND, sky.getWeapon(id));
            final double angle = Math.toDegrees(Math.atan2(sky.getMotion(id).getVelocityY(),
                                                          sky.getMotion(id).getVelocityX()));
            directions.add(Math.round(angle));
        }
        assertEquals(Set.of(0L, 45L, -45L, 180L), directions);
    }

    /**
     * A weapon taken shoots at the power of the moth, not at the largest one: the spread shoots three bullets in a fan
     * and the all-round one ahead and one behind at the first power, and the next power adds bullets (regression of
     * the owner feedback of 2026-12-12, ADR-0378).
     */
    @Test
    void testWeaponFollowsThePower()
    {
        fly();
        assertEquals(1, stage.getPower());
        arm(Weapon.SPREAD);
        final Sky sky = stage.getSky();

        steps(1, 0.0, 0.0, true);

        List<Long> bullets = bullets();
        assertEquals(3, bullets.size());
        assertEquals(0.0, sky.getMotion(bullets.get(1)).getVelocityY(), DELTA);
        assertEquals(-sky.getMotion(bullets.get(0)).getVelocityY(), sky.getMotion(bullets.get(2)).getVelocityY(), DELTA);
        steps((int) (Weapon.SPREAD.getLife() * SECOND) + 2);

        sky.addSpark(moth().getX(), moth().getY());
        steps(SECOND);
        assertEquals(2, stage.getPower());
        assertEquals(Weapon.SPREAD, stage.getWeapon());
        steps(1, 0.0, 0.0, true);
        assertEquals(4, bullets().size());
        steps((int) (Weapon.SPREAD.getLife() * SECOND) + 2);

        arm(Weapon.AROUND);
        steps(1, 0.0, 0.0, true);
        bullets = bullets();
        assertEquals(3, bullets.size());
        final Set<Long> directions = new TreeSet<>();
        for (final long id : bullets)
        {
            directions.add(Math.round(Math.toDegrees(Math.atan2(sky.getMotion(id).getVelocityY(),
                                                                sky.getMotion(id).getVelocityX()))));
        }
        assertEquals(Set.of(0L, 45L, -45L), directions);
        assertEquals(2, Weapon.AROUND.getCount(1));
    }

    /**
     * A weapon waits its own reload between two shots, and the bolts keep the pattern of the power.
     */
    @Test
    void testReload()
    {
        fly();
        arm(Weapon.AROUND);

        steps(1, 0.0, 0.0, true);
        final int first = bullets().size();
        steps((int) (Weapon.AROUND.getReload() * SECOND) - 2, 0.0, 0.0, true);
        assertEquals(first, bullets().size());
        steps(4, 0.0, 0.0, true);
        assertEquals(2 * first, bullets().size());
    }

    /**
     * A bullet does the damage of its weapon: a bolt takes one of the three of a rock, a bullet of the all-round two.
     */
    @Test
    void testDamage()
    {
        fly();
        final Sky sky = stage.getSky();
        final Foe rock = sky.addFoe(Kind.ROCK, moth().getX() + 4.0, moth().getY() + 3.0, 0.0, 0.0);
        steps(1);
        sky.addBolt(moth().getX() + 3.0, moth().getY() + 3.0, Weapon.BOLT, 1.0, 0.0);
        steps(SECOND / 2);
        assertFalse(rock.isDestroyed());
        assertEquals(0, stage.getScore());

        sky.addBolt(moth().getX() + 3.0, moth().getY() + 3.0, Weapon.AROUND, 1.0, 0.0);
        steps(SECOND / 2);
        assertEquals(Kind.ROCK.getPoints(), stage.getScore());
    }

    /**
     * Touching a pickup switches the weapon and is told; the weapon lasts until the moth is hurt, the bolts then
     * being back; taking the weapon already held gives points.
     */
    @Test
    void testPickup()
    {
        fly();
        final Sky sky = stage.getSky();
        assertEquals(Weapon.BOLT, stage.getWeapon());

        sky.addPickup(moth().getX(), moth().getY(), Weapon.SPREAD);
        steps(1);
        steps(1);

        assertEquals(Weapon.SPREAD, stage.getWeapon());
        assertEquals(Stage.EVENT_PICKUP, seen);
        assertEquals(0, count(Sky.PICKUP_LAYER));
        assertEquals(0, stage.getScore());

        sky.addPickup(moth().getX(), moth().getY(), Weapon.AROUND);
        steps(2);
        assertEquals(Weapon.AROUND, stage.getWeapon());
        sky.addPickup(moth().getX(), moth().getY(), Weapon.AROUND);
        steps(2);
        assertEquals(Weapon.AROUND, stage.getWeapon());
        assertEquals(Tuning.PICKUP_POINTS, stage.getScore());

        steps(1, 0.0, 0.0, false);
        sky.addFoe(Kind.PEBBLE, moth().getX(), moth().getY(), 0.0, 0.0);
        steps(2);
        assertEquals(Tuning.DEFAULT_SHIELDS - 1, stage.getShields());
        assertEquals(Weapon.BOLT, stage.getWeapon());
        stage.start(Tuning.DEFAULT_SHIELDS);
        assertEquals(Weapon.BOLT, stage.getWeapon());
    }

    /**
     * A pickup drifts to the left and disappears with its life if it is not taken; the moth shoots the weapon of the
     * last pickup it took.
     */
    @Test
    void testPickupDrifts()
    {
        fly();
        stage.getSky().addPickup(Tuning.WIDTH - 2.0, Tuning.HEIGHT - 1.0, Weapon.AROUND);
        steps(1);
        final long id = stage.getSky().getShotQuery().getId(0);
        final double x = stage.getSky().getPosition(id).getX();

        steps(SECOND);

        assertEquals(x - Tuning.PICKUP_SPEED, stage.getSky().getPosition(id).getX(), 0.05);
        steps((int) (Tuning.PICKUP_LIFE * SECOND));
        assertEquals(0, count(Sky.PICKUP_LAYER));
        assertEquals(Weapon.BOLT, stage.getWeapon());
    }

    /**
     * The drops are drawn from the seed and the number of foes shot down only: the same seed drops the same weapons
     * for the same foes, another seed or another flight other ones, and about one foe in eight leaves one.
     */
    @Test
    void testDrops()
    {
        final int count = 150;
        final Stage same = new Stage(SEED);
        same.start(Tuning.DEFAULT_SHIELDS);
        final List<String> first = drops(same, count);
        final Stage again = new Stage(SEED);
        again.start(Tuning.DEFAULT_SHIELDS);
        assertEquals(first, drops(again, count));

        final Stage other = new Stage(SEED + 1);
        other.start(Tuning.DEFAULT_SHIELDS);
        assertNotEquals(first, drops(other, count));
        final Stage next = new Stage(SEED);
        next.start(Tuning.DEFAULT_SHIELDS);
        next.start(Tuning.DEFAULT_SHIELDS);
        assertNotEquals(first, drops(next, count));

        int dropped = 0;
        for (final String drop : first)
        {
            dropped += "-".equals(drop) ? 0 : 1;
        }
        assertTrue(dropped > count * Tuning.DROP_CHANCE / 200, "Drops: " + dropped);
        assertTrue(dropped < count * Tuning.DROP_CHANCE / 50, "Drops: " + dropped);
        assertTrue(first.contains(Weapon.SPREAD.name()));
        assertTrue(first.contains(Weapon.AROUND.name()));
    }

    /**
     * The waves send every kind of foe, end with the flight, and are the same for the same seed; another seed, and
     * the next flight of a stage, draw other waves.
     */
    @Test
    void testWaves()
    {
        final int shields = 1000;
        final Set<Kind> kinds = EnumSet.noneOf(Kind.class);
        stage.start(shields);
        final List<Double> first = watch(stage, kinds);

        assertEquals(EnumSet.allOf(Kind.class), kinds);
        assertEquals(Phase.CROSSED, stage.getPhase());
        assertTrue(stage.getShields() < shields);

        final Stage same = new Stage(SEED);
        same.start(1);
        same.start(shields);
        assertEquals(first, watch(same, kinds));

        final Stage other = new Stage(SEED + 1);
        other.start(1);
        other.start(shields);
        assertNotEquals(first, watch(other, kinds));

        stage.start(shields);
        assertNotEquals(first, watch(stage, kinds));
    }
}
