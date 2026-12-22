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
package com.b3dgs.lionengine.showcase.coast;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.Predicate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test {@link Race}: the count, the drive, the turbo, the contacts, the passes, the crashes, the clock, the lines, the
 * score and the drive without an end.
 *
 * <p>
 * The traffic of most scenarios is removed, then the vehicles a scenario needs are put where it needs them.
 * </p>
 */
final class RaceTest
{
    /** Step duration, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Precision of the computed values. */
    private static final double DELTA = 1.0e-9;
    /** Largest number of steps of a scenario. */
    private static final int LIMIT = 15_000;
    /** Steering per meter between the roadster and the place it is driven to. */
    private static final double GAIN = 0.8;
    /** Distance from the axis off the road and short of every object but the posts of the gantries. */
    private static final double VERGE = 6.1;
    /** Distance from the axis where the objects of the seaside stand. */
    private static final double OBJECTS = 8.4;
    /** Distance across the road of a pass that is close and touches nothing. */
    private static final double CLOSE = (Tuning.CONTACT_WIDTH + Tuning.CLOSE_WIDTH) / 2.0;
    /** Largest distance left between two vehicles parted, beyond the length of a contact. */
    private static final double PARTED = 0.1;
    /** Distance of the vehicles a scenario does not use. */
    private static final double AWAY = 1.0e6;
    /** Index of the slow lane, the right one. */
    private static final int SLOW_LANE = Traffic.LANES - 1;

    /** Rules under test. */
    private final Race race = new Race();

    /**
     * Updates with the same inputs.
     *
     * @param race The run.
     * @param steering The steering.
     * @param gas {@code true} for the throttle.
     * @param brake {@code true} for the brake.
     * @param fire {@code true} for the turbo.
     * @param steps The number of steps.
     */
    private static void step(Race race, double steering, boolean gas, boolean brake, boolean fire, int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            race.update(steering, gas, brake, fire, STEP);
        }
    }

    /**
     * Returns the steering that holds a place across the road, the bend countered.
     *
     * @param race The run.
     * @param target The distance from the axis to hold.
     * @return The steering.
     */
    private static double aim(Race race, double target)
    {
        final double ratio = race.getSpeed() / Tuning.MAX_SPEED;
        final double grip = Math.clamp(race.getSpeed() / Tuning.STEER_FULL, 0.1, 1.0);
        final double bend = race.getCourse().getBend(race.getCourse().getSegment(race.getZ()));
        final double drift = bend * Tuning.CENTRIFUGAL * ratio * ratio;
        return Math.clamp((target - race.getX()) * GAIN + drift / (Tuning.STEER_SPEED * grip), -1.0, 1.0);
    }

    /**
     * Drives at full throttle at a place across the road until a condition holds.
     *
     * @param race The run.
     * @param target The distance from the axis to hold.
     * @param end The condition, read after each step.
     */
    private static void drive(Race race, double target, Predicate<Race> end)
    {
        int steps = 0;
        do
        {
            race.update(aim(race, target), true, false, false, STEP);
            steps++;
        }
        while (!end.test(race) && steps < LIMIT);
        assertTrue(steps < LIMIT, "The scenario did not come to its end");
    }

    /**
     * Waits without a pedal until a condition holds.
     *
     * @param race The run.
     * @param end The condition, read after each step.
     */
    private static void idle(Race race, Predicate<Race> end)
    {
        int steps = 0;
        do
        {
            race.update(0.0, false, false, false, STEP);
            steps++;
        }
        while (!end.test(race) && steps < LIMIT);
        assertTrue(steps < LIMIT, "The scenario did not come to its end");
    }

    /**
     * Tells whether the last step had an event.
     *
     * @param race The run.
     * @param event The event.
     * @return {@code true} if it happened.
     */
    private static boolean has(Race race, int event)
    {
        return (race.getEvents() & event) != 0;
    }

    /**
     * Returns a condition: an event happened.
     *
     * @param event The event.
     * @return The condition.
     */
    private static Predicate<Race> on(int event)
    {
        return race -> has(race, event);
    }

    /**
     * Returns a condition: a speed is reached.
     *
     * @param speed The speed.
     * @return The condition.
     */
    private static Predicate<Race> speed(double speed)
    {
        return race -> race.getSpeed() >= speed - DELTA;
    }

    /**
     * Removes the vehicles.
     *
     * @param race The run.
     */
    private static void clear(Race race)
    {
        race.getTraffic().reset(0.0, 0.0, 1.0);
    }

    /**
     * Starts a run and counts it down.
     *
     * @param race The run.
     * @param difficulty The difficulty.
     */
    private static void go(Race race, Difficulty difficulty)
    {
        race.start(difficulty);
        idle(race, on(Race.EVENT_GO));
    }

    /**
     * Starts a run, counts it down and removes the vehicles.
     *
     * @param race The run.
     * @param difficulty The difficulty.
     */
    private static void goAlone(Race race, Difficulty difficulty)
    {
        go(race, difficulty);
        clear(race);
    }

    /**
     * Puts vehicles of one lane on the road and sends the others away.
     *
     * @param race The run.
     * @param lane The lane.
     * @param places The distance of each vehicle along the road.
     * @return The index of the first vehicle.
     */
    private static int put(Race race, int lane, double... places)
    {
        final Traffic traffic = race.getTraffic();
        traffic.reset(AWAY, AWAY + Traffic.CAPACITY, 1.0);
        int placed = 0;
        int first = -1;
        for (int i = 0; i < traffic.getCount() && placed < places.length; i++)
        {
            if (traffic.getLane(i) == lane)
            {
                first = first < 0 ? i : first;
                traffic.hold(i, places[placed]);
                placed++;
            }
        }
        assertEquals(places.length, placed);
        return first;
    }

    /**
     * Checks that a vehicle is parted from the one behind it: as near as a contact lets it be, without touching it.
     *
     * @param distance The distance between them, middle to middle.
     */
    private static void assertParted(double distance)
    {
        assertTrue(distance >= Tuning.CONTACT_LENGTH, "distance " + distance);
        assertEquals(Tuning.CONTACT_LENGTH, distance, PARTED);
    }

    /**
     * Starts an easy run without vehicles, drives in the middle of the road and stops.
     *
     * @param race The run.
     * @param place The distance along the road the roadster brakes from.
     */
    private static void stopAt(Race race, double place)
    {
        goAlone(race, Difficulty.EASY);
        drive(race, 0.0, run -> run.getZ() >= place);
        for (int i = 0; i < LIMIT && race.getSpeed() > 0.0; i++)
        {
            race.update(aim(race, 0.0), false, true, false, STEP);
        }
        assertEquals(0.0, race.getSpeed(), DELTA);
    }

    /**
     * Test that the count starts at once, counts down, then gives the start, the roadster still and the clock full.
     */
    @Test
    void testCount()
    {
        race.start(Difficulty.NORMAL);
        final double z = race.getZ();
        int counts = 0;
        int steps = 0;

        assertEquals(Phase.COUNTDOWN, race.getPhase());
        assertEquals(Tuning.COUNTS, race.getCount());
        assertTrue(z < race.getCourse().getLine(0));

        do
        {
            race.update(1.0, true, false, true, STEP);
            counts += has(race, Race.EVENT_COUNT) ? 1 : 0;
            steps++;
        }
        while (race.getPhase() == Phase.COUNTDOWN && steps < LIMIT);

        assertEquals(Tuning.COUNTS, counts);
        assertTrue(has(race, Race.EVENT_GO));
        assertEquals(Phase.RACING, race.getPhase());
        assertEquals(Tuning.COUNTS * Tuning.COUNT_TIME, steps * STEP, 2.0 * STEP);
        assertEquals(0, race.getCount());
        assertEquals(z, race.getZ(), DELTA);
        assertEquals(0.0, race.getX(), DELTA);
        assertEquals(0.0, race.getSpeed(), DELTA);
        assertEquals(Difficulty.NORMAL.getStartSeconds(), race.getClock(), DELTA);
        assertEquals(Tuning.START_CHARGES, race.getCharges());
        assertEquals(0, race.getScore());
    }

    /**
     * Test that an event lasts one step and that a quiet drive has none.
     */
    @Test
    void testNoEvent()
    {
        goAlone(race, Difficulty.NORMAL);
        int events = 0;
        for (int i = 0; i < 300; i++)
        {
            race.update(aim(race, 0.0), true, false, false, STEP);
            events |= race.getEvents();
        }

        assertEquals(0, events);
    }

    /**
     * Test that the throttle brings the roadster to its top speed and not beyond.
     */
    @Test
    void testTopSpeed()
    {
        goAlone(race, Difficulty.EASY);
        step(race, 0.0, true, false, false, 1);

        assertEquals(Tuning.ACCELERATION * STEP, race.getSpeed(), DELTA);

        double fastest = 0.0;
        for (int i = 0; i < 1500; i++)
        {
            final double before = race.getZ();
            race.update(aim(race, 0.0), true, false, false, STEP);
            fastest = Math.max(fastest, race.getSpeed());

            assertEquals(before, race.getPreviousZ(), DELTA);
        }

        assertEquals(Tuning.MAX_SPEED, race.getSpeed(), DELTA);
        assertEquals(Tuning.MAX_SPEED, fastest, DELTA);
        assertFalse(race.isBraking());
    }

    /**
     * Test that the brake slows the roadster to a stop, and that a stopped roadster does not brake.
     */
    @Test
    void testBrake()
    {
        goAlone(race, Difficulty.NORMAL);
        drive(race, 0.0, speed(Tuning.STEER_FULL));
        final double speed = race.getSpeed();
        step(race, 0.0, true, true, false, 1);

        assertEquals(speed - Tuning.BRAKING * STEP, race.getSpeed(), DELTA);
        assertTrue(race.isBraking());

        step(race, 0.0, false, true, false, (int) Math.ceil(speed / Tuning.BRAKING / STEP));

        assertEquals(0.0, race.getSpeed(), DELTA);
        assertFalse(race.isBraking());
    }

    /**
     * Test that the roadster slows down gently without a pedal.
     */
    @Test
    void testCoast()
    {
        goAlone(race, Difficulty.NORMAL);
        drive(race, 0.0, speed(Tuning.STEER_FULL));
        final double speed = race.getSpeed();
        step(race, 0.0, false, false, false, 30);

        assertEquals(speed - Tuning.COASTING * 30 * STEP, race.getSpeed(), DELTA);
        assertFalse(race.isBraking());
    }

    /**
     * Test that the steering moves the roadster to its side, more at speed than slowly, and not at a stop.
     *
     * @param side The side, negative for the left.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        -1, 1
    })
    void testSteer(int side)
    {
        goAlone(race, Difficulty.NORMAL);
        step(race, side, false, false, false, 10);

        assertEquals(0.0, race.getX(), DELTA);
        assertTrue(race.getSteer() * side > 0.0);

        goAlone(race, Difficulty.NORMAL);
        drive(race, 0.0, speed(Tuning.STEER_FULL / 6.0));
        step(race, side, false, false, false, 20);
        final double slow = race.getX() * side;
        goAlone(race, Difficulty.NORMAL);
        drive(race, 0.0, speed(Tuning.STEER_FULL));
        step(race, side, false, false, false, 20);
        final double fast = race.getX() * side;

        assertTrue(slow > 0.0);
        assertTrue(fast > slow * 2.0, fast + " after " + slow);
        assertEquals(1.0, race.getSteer() * side, 0.1);
        assertTrue((race.getX() - race.getPreviousX()) * side > 0.0);
    }

    /**
     * Test that the roadster never leaves the verge, even with a steering out of its range.
     *
     * @param side The side, negative for the left.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        -1, 1
    })
    void testLimit(int side)
    {
        goAlone(race, Difficulty.NORMAL);
        double farthest = 0.0;
        for (int i = 0; i < 1200; i++)
        {
            race.update(side * 5.0, true, false, false, STEP);
            farthest = Math.max(farthest, Math.abs(race.getX()));
        }

        assertEquals(Tuning.LIMIT, farthest, DELTA);
        assertTrue(Math.abs(race.getSteer()) <= 1.0);
    }

    /**
     * Test that a bend pushes the roadster outward when it is not steered.
     *
     * @param turn The way the bend turns, negative to the left.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        -1, 1
    })
    void testBend(int turn)
    {
        goAlone(race, Difficulty.EASY);
        final Course course = race.getCourse();
        double sharpest = 0.0;
        for (int i = 0; i < course.getLineSegment(1); i++)
        {
            sharpest = Math.max(sharpest, course.getBend(i) * turn);
        }
        final double bend = sharpest * 0.5;
        drive(race, 0.0, run -> course.getBend(course.getSegment(run.getZ())) * turn > bend);
        final double x = race.getX();
        step(race, 0.0, true, false, false, 60);

        assertTrue((race.getX() - x) * turn < -1.0, "moved by " + (race.getX() - x));
    }

    /**
     * Test that the verge slows the roadster down to its speed off the road, and that the road gives it back.
     */
    @Test
    void testOffRoad()
    {
        goAlone(race, Difficulty.EASY);
        drive(race, 0.0, speed(Tuning.OFF_ROAD_SPEED * 1.6));

        assertFalse(race.isOffRoad());

        drive(race, VERGE, Race::isOffRoad);
        final double speed = race.getSpeed();
        int crashes = 0;
        for (int i = 0; i < 120; i++)
        {
            race.update(aim(race, VERGE), true, false, false, STEP);
            crashes += has(race, Race.EVENT_CRASH) ? 1 : 0;
        }

        assertEquals(0, crashes);
        assertTrue(race.isOffRoad());
        assertTrue(speed > Tuning.OFF_ROAD_SPEED);
        assertEquals(Tuning.OFF_ROAD_SPEED, race.getSpeed(), 0.5);

        drive(race, 0.0, run -> !run.isOffRoad());
        drive(race, 0.0, speed(Tuning.OFF_ROAD_SPEED * 1.5));

        assertFalse(race.isOffRoad());
    }

    /**
     * Test that a turbo spends a charge and raises the top speed for its time, then lets the speed come back.
     */
    @Test
    void testTurbo()
    {
        goAlone(race, Difficulty.EASY);
        drive(race, 0.0, speed(Tuning.MAX_SPEED));
        race.update(aim(race, 0.0), true, false, true, STEP);

        assertTrue(has(race, Race.EVENT_TURBO));
        assertTrue(race.isTurbo());
        assertEquals(Tuning.START_CHARGES - 1, race.getCharges());

        double fastest = 0.0;
        int steps = 0;
        while (race.isTurbo())
        {
            race.update(aim(race, 0.0), true, false, true, STEP);
            fastest = Math.max(fastest, race.getSpeed());
            steps++;

            assertFalse(has(race, Race.EVENT_TURBO));
        }

        assertEquals(Tuning.START_CHARGES - 1, race.getCharges());
        assertEquals(Tuning.TURBO_TIME, steps * STEP, 2.0 * STEP);
        assertTrue(fastest > (Tuning.MAX_SPEED + Tuning.TURBO_SPEED) / 2.0, "fastest " + fastest);

        final double speed = race.getSpeed();
        race.update(aim(race, 0.0), true, false, false, STEP);

        assertEquals(speed - Tuning.OVERSPEED_DRAG * STEP, race.getSpeed(), DELTA);

        step(race, 0.0, true, false, false, (int) (Tuning.TURBO_SPEED / Tuning.OVERSPEED_DRAG / STEP));

        assertTrue(race.getSpeed() <= Tuning.MAX_SPEED);
    }

    /**
     * Test that the turbo is asked for in vain without a charge, and never passes its top speed.
     */
    @Test
    void testTurboCharges()
    {
        goAlone(race, Difficulty.EASY);
        int fired = 0;
        double fastest = 0.0;
        final int steps = (int) ((Tuning.START_CHARGES + 1) * Tuning.TURBO_TIME / STEP);
        for (int i = 0; i < steps; i++)
        {
            race.update(aim(race, 0.0), true, false, true, STEP);
            fired += has(race, Race.EVENT_TURBO) ? 1 : 0;
            fastest = Math.max(fastest, race.getSpeed());
        }

        assertEquals(Tuning.START_CHARGES, fired);
        assertEquals(0, race.getCharges());
        assertFalse(race.isTurbo());
        assertEquals(Tuning.TURBO_SPEED, fastest, DELTA);
    }

    /**
     * Test that running into a vehicle takes the speed of the roadster and its turbo, and leaves it behind.
     */
    @Test
    void testBump()
    {
        goAlone(race, Difficulty.EASY);
        drive(race, 0.0, speed(Tuning.MAX_SPEED * 0.8));
        final int index = put(race, 1, race.getZ() + 60.0);
        final Traffic traffic = race.getTraffic();
        race.update(aim(race, 0.0), true, false, true, STEP);
        drive(race, 0.0, on(Race.EVENT_BUMP));

        assertEquals(traffic.getSpeed(index) * Tuning.BUMP_KEEP, race.getSpeed(), DELTA);
        assertParted(traffic.getZ(index) - race.getZ());
        assertFalse(race.isTurbo());
        assertEquals(0, race.getPasses());

        step(race, 0.0, true, false, false, 1);

        assertFalse(has(race, Race.EVENT_BUMP));
        assertTrue(race.getZ() < traffic.getZ(index));
    }

    /**
     * Test that the first vehicle of a lane is met when the roadster stays in that lane.
     */
    @Test
    void testBumpTraffic()
    {
        go(race, Difficulty.HARD);
        final double x = Traffic.getLaneX(SLOW_LANE);
        drive(race, x, on(Race.EVENT_BUMP));
        final Traffic traffic = race.getTraffic();
        double nearest = Double.MAX_VALUE;
        for (int i = 0; i < traffic.getCount(); i++)
        {
            if (traffic.getLane(i) == SLOW_LANE && traffic.getZ(i) > race.getZ())
            {
                nearest = Math.min(nearest, traffic.getZ(i) - race.getZ());
            }
        }

        assertParted(nearest);
        assertTrue(race.getSpeed() < Traffic.getLaneSpeed(SLOW_LANE));
    }

    /**
     * Test that steering into a vehicle alongside pushes the roadster aside for a little of its speed.
     *
     * @param lane The lane of the vehicle, the roadster in the middle one.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        0, SLOW_LANE
    })
    void testScrape(int lane)
    {
        goAlone(race, Difficulty.EASY);
        drive(race, 0.0, speed(Traffic.getLaneSpeed(lane)));
        final int index = put(race, lane, race.getZ());
        final double place = race.getTraffic().getX(index);
        final double side = Math.signum(place);
        double speed = 0.0;
        for (int i = 0; i < 60 && !has(race, Race.EVENT_BUMP); i++)
        {
            speed = race.getSpeed();
            step(race, side, true, false, false, 1);
        }

        assertTrue(has(race, Race.EVENT_BUMP));
        assertEquals(place - side * Tuning.CONTACT_WIDTH, race.getX(), DELTA);
        assertEquals(speed * Tuning.SCRAPE_KEEP, race.getSpeed(), Tuning.ACCELERATION * STEP);
        assertEquals(0, race.getPasses());
    }

    /**
     * Test that a vehicle rubbed for a second costs the speed of a few contacts, not of each step.
     *
     * @param lane The lane of the vehicle, the roadster in the middle one.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        0, SLOW_LANE
    })
    void testScrapeHeld(int lane)
    {
        goAlone(race, Difficulty.EASY);
        drive(race, 0.0, speed(Traffic.getLaneSpeed(lane)));
        final int index = put(race, lane, race.getZ());
        final double side = Math.signum(race.getTraffic().getX(index));
        double speed = 0.0;
        for (int i = 0; i < 60 && !has(race, Race.EVENT_BUMP); i++)
        {
            speed = race.getSpeed();
            step(race, side, false, false, false, 1);
        }
        int bumps = 1;
        for (int i = 1; i < 60; i++)
        {
            step(race, side, false, false, false, 1);
            bumps += has(race, Race.EVENT_BUMP) ? 1 : 0;
        }
        final double kept = speed * Math.pow(Tuning.SCRAPE_KEEP, 3.0) - Tuning.COASTING;

        assertTrue(bumps > 1 && bumps <= 4, "bumps " + bumps);
        assertTrue(race.getSpeed() >= kept, race.getSpeed() + " after " + speed);
        assertTrue(race.getSpeed() < speed * Tuning.SCRAPE_KEEP);
    }

    /**
     * Test that a vehicle coming from behind is held behind a stopped roadster, wherever it stopped.
     *
     * @param place The distance along the road the roadster brakes from.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        60.0, 250.0, 470.0, 800.0, 1600.0, 3080.0, 4300.0, 6000.0
    })
    void testHeldBehind(double place)
    {
        stopAt(race, place);
        final double x = race.getX();
        final double z = race.getZ();
        final int index = put(race, 1, z - 30.0);
        int events = 0;
        double farthest = 0.0;
        double nearest = Double.MAX_VALUE;
        for (int i = 0; i < 600; i++)
        {
            step(race, 0.0, false, false, false, 1);
            events |= race.getEvents();
            farthest = Math.max(farthest, Math.abs(race.getX() - x));
            nearest = Math.min(nearest, race.getZ() - race.getTraffic().getZ(index));
        }

        assertEquals(0, events);
        assertEquals(0.0, farthest, DELTA);
        assertEquals(z, race.getZ(), DELTA);
        assertParted(nearest);
        assertParted(race.getZ() - race.getTraffic().getZ(index));
    }

    /**
     * Test that the vehicles of a lane queue behind a stopped roadster, and go on at the speed of their lane once it
     * leaves.
     */
    @Test
    void testQueue()
    {
        stopAt(race, 250.0);
        final Traffic traffic = race.getTraffic();
        final int follower = put(race, 1, race.getZ() - 60.0, race.getZ() - 30.0);
        int leader = follower + 1;
        while (traffic.getLane(leader) != 1)
        {
            leader++;
        }
        final double advance = Traffic.getLaneSpeed(1) * STEP;
        double nearest = Double.MAX_VALUE;
        for (int i = 0; i < 600; i++)
        {
            step(race, 0.0, false, false, false, 1);
            nearest = Math.min(nearest, traffic.getZ(leader) - traffic.getZ(follower));
        }

        assertParted(race.getZ() - traffic.getZ(leader));
        // The leader is held back after its step, once the follower took its place behind it
        assertTrue(nearest >= Traffic.QUEUE - advance - DELTA, "nearest " + nearest);
        assertEquals(Traffic.QUEUE, traffic.getZ(leader) - traffic.getZ(follower), advance + DELTA);

        for (int i = 0; i < 300; i++)
        {
            race.update(aim(race, 0.0), true, false, false, STEP);
        }

        assertTrue(race.getZ() - traffic.getZ(leader) > Tuning.CONTACT_LENGTH * 2.0);
        assertEquals(advance, traffic.getZ(leader) - traffic.getPreviousZ(leader), DELTA);
        assertEquals(advance, traffic.getZ(follower) - traffic.getPreviousZ(follower), DELTA);
        assertEquals(Traffic.QUEUE, traffic.getZ(leader) - traffic.getZ(follower), DELTA);
    }

    /**
     * Test that a vehicle overtaken from afar scores its points once, without a close pass.
     */
    @Test
    void testPass()
    {
        goAlone(race, Difficulty.EASY);
        drive(race, 0.0, speed(Tuning.MAX_SPEED * 0.8));
        put(race, SLOW_LANE, race.getZ() + 30.0);
        final double x = Traffic.getLaneX(0);
        final int points = race.getScore() - (int) (race.getZ() - race.getCourse().getLine(0));
        drive(race, x, run -> run.getPasses() > 0);

        assertEquals(0, points);
        assertFalse(has(race, Race.EVENT_CLOSE));
        assertEquals(Tuning.PASS_POINTS, race.getScore() - race.getZ() + race.getCourse().getLine(0), 1.0);
        assertTrue(race.getLastSide() > 0.0);
        assertEquals(0, race.getChain());

        step(race, 0.0, true, false, false, 30);

        assertEquals(1, race.getPasses());
    }

    /**
     * Test that a close pass needs speed.
     */
    @Test
    void testSlowPass()
    {
        goAlone(race, Difficulty.EASY);
        final double limit = Traffic.getLaneSpeed(1) + Tuning.CLOSE_SPEED / 3.0;
        drive(race, CLOSE, speed(limit));
        put(race, 1, race.getZ() + Tuning.CONTACT_LENGTH);
        drive(race, CLOSE, run -> run.getPasses() > 0);

        assertFalse(has(race, Race.EVENT_CLOSE));
        assertEquals(0, race.getLastClose());
    }

    /**
     * Test that close and fast passes in a row make a chain up to its longest, and that a pause ends it.
     */
    @Test
    void testChain()
    {
        goAlone(race, Difficulty.EASY);
        drive(race, CLOSE, speed(Tuning.MAX_SPEED * 0.9));
        final double[] places = new double[Tuning.MAX_CHAIN + 1];
        for (int i = 0; i < places.length; i++)
        {
            places[i] = race.getZ() + (i + 1) * 30.0;
        }
        put(race, 1, places);
        int expected = Tuning.PASS_POINTS * places.length;
        for (int i = 1; i <= places.length; i++)
        {
            drive(race, CLOSE, on(Race.EVENT_CLOSE));
            final int chain = Math.min(i, Tuning.MAX_CHAIN);
            expected += Tuning.CLOSE_POINTS * chain;

            assertEquals(chain, race.getChain());
            assertEquals(Tuning.CLOSE_POINTS * chain, race.getLastClose());
        }

        assertEquals(places.length, race.getPasses());
        assertTrue(race.getLastSide() < 0.0);
        assertEquals(expected, race.getScore() - race.getZ() + race.getCourse().getLine(0), 1.0);

        clear(race);
        for (int i = 0; i < Tuning.CHAIN_TIME / STEP + 2.0; i++)
        {
            race.update(aim(race, CLOSE), true, false, false, STEP);
        }
        put(race, 1, race.getZ() + 20.0);
        drive(race, CLOSE, on(Race.EVENT_CLOSE));

        assertEquals(1, race.getChain());
        assertEquals(Tuning.CLOSE_POINTS, race.getLastClose());
    }

    /**
     * Test that hitting a roadside object takes most of the speed, cuts the engine for a moment and pushes the roadster
     * back toward the road.
     *
     * @param side The side, negative for the left.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        -1, 1
    })
    void testCrash(int side)
    {
        goAlone(race, Difficulty.EASY);
        drive(race, side * (Tuning.OFF_ROAD - 1.0), speed(Tuning.OFF_ROAD_SPEED));
        double speed = 0.0;
        for (int i = 0; i < 600 && !has(race, Race.EVENT_CRASH); i++)
        {
            speed = race.getSpeed();
            race.update(aim(race, side * OBJECTS), true, false, false, STEP);
        }

        assertTrue(has(race, Race.EVENT_CRASH));
        final int segment = race.getCourse().getSegment(race.getZ());
        final int where = side < 0 ? Roadside.LEFT : Roadside.RIGHT;
        final Prop prop = race.getRoadside().getProp(segment, where);
        final double hit = race.getX() + side * Tuning.CRASH_PUSH;

        assertNotNull(prop);
        assertTrue(Math.abs(hit - race.getRoadside().getX(segment, where)) < prop.getHalfWidth() + Tuning.CAR_HALF);
        assertTrue(Math.abs(race.getX()) < Math.abs(race.getPreviousX()));
        assertEquals(speed * Tuning.CRASH_KEEP, race.getSpeed(), 0.1);

        speed = race.getSpeed();
        final int charges = race.getCharges();
        step(race, -side, true, false, true, (int) (Tuning.STUN_TIME / STEP) - 1);

        assertTrue(race.getSpeed() < speed);
        assertEquals(charges, race.getCharges());

        final double stopped = race.getSpeed();
        step(race, -side, true, false, false, 10);

        assertTrue(race.getSpeed() > stopped);
    }

    /**
     * Test that a post of a gantry stops the roadster that passes beside the road.
     *
     * @param side The side, negative for the left.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        -1, 1
    })
    void testPost(int side)
    {
        goAlone(race, Difficulty.EASY);
        final double line = race.getCourse().getLine(1);
        drive(race, 0.0, run -> run.getZ() > line - 100.0);
        drive(race, side * VERGE, on(Race.EVENT_CRASH));

        assertEquals(race.getCourse().getLineSegment(1), race.getCourse().getSegment(race.getZ()));
        assertTrue(Math.abs(race.getX()) < Tuning.OFF_ROAD);
    }

    /**
     * Test that the clock goes down with the run only, ticks its last seconds, then ends a run that does not move.
     */
    @Test
    void testClock()
    {
        go(race, Difficulty.HARD);
        final double start = Difficulty.HARD.getStartSeconds();
        int warnings = 0;
        double first = 0.0;
        int steps = 0;
        while (race.getPhase() == Phase.RACING && steps < LIMIT)
        {
            step(race, 0.0, false, false, false, 1);
            steps++;
            if (has(race, Race.EVENT_WARN))
            {
                first = warnings == 0 ? race.getClock() : first;
                warnings++;
            }
        }

        assertEquals(start, steps * STEP, 2.0 * STEP);
        assertEquals(Tuning.WARN_SECONDS, warnings);
        assertEquals(Tuning.WARN_SECONDS, first, 2.0 * STEP);
        assertTrue(has(race, Race.EVENT_TIME_UP));
        assertEquals(Phase.COASTING, race.getPhase());
        assertEquals(0.0, race.getClock(), DELTA);

        step(race, 0.0, false, false, false, 1);

        assertEquals(Race.EVENT_OVER, race.getEvents());
        assertEquals(Phase.OVER, race.getPhase());
        assertFalse(race.isOver());

        step(race, 0.0, true, false, true, (int) (Tuning.END_TIME / STEP) - 1);

        assertFalse(race.isOver());

        step(race, 0.0, true, false, true, 2);

        assertTrue(race.isOver());
        assertEquals(0.0, race.getSpeed(), DELTA);
    }

    /**
     * Test that with the clock at zero the roadster rolls on without its engine nor its turbo until it stops.
     */
    @Test
    void testTimeUpCoast()
    {
        goAlone(race, Difficulty.HARD);
        idle(race, run -> run.getClock() < Tuning.TURBO_TIME);
        drive(race, 0.0, speed(Tuning.STEER_FULL));
        race.update(aim(race, 0.0), true, false, true, STEP);
        final int charges = race.getCharges();
        drive(race, 0.0, on(Race.EVENT_TIME_UP));

        assertEquals(Phase.COASTING, race.getPhase());
        assertFalse(race.isTurbo());

        final double speed = race.getSpeed();
        race.update(aim(race, 0.0), true, false, true, STEP);

        assertTrue(race.getSpeed() < speed);
        assertEquals(charges, race.getCharges());
        assertFalse(race.isOver());

        drive(race, 0.0, on(Race.EVENT_OVER));

        assertEquals(0.0, race.getSpeed(), DELTA);
        assertEquals(Phase.OVER, race.getPhase());
    }

    /**
     * Test that a checkpoint gives its time and a turbo charge back.
     *
     * @param difficulty The difficulty.
     */
    @ParameterizedTest
    @EnumSource
    void testCheckpoint(Difficulty difficulty)
    {
        goAlone(race, difficulty);
        for (int line = 1; line < Course.STAGES; line++)
        {
            final double z = race.getCourse().getLine(line);
            drive(race, 0.0, run -> run.getZ() > z - Tuning.MAX_SPEED * STEP * 1.5);
            while (race.getZ() + race.getSpeed() * STEP < z)
            {
                race.update(aim(race, 0.0), true, false, false, STEP);
            }
            final double clock = race.getClock();
            final int charges = race.getCharges();

            assertEquals(line - 1, race.getStage());

            race.update(aim(race, 0.0), true, false, false, STEP);

            assertEquals(Race.EVENT_CHECKPOINT, race.getEvents());
            assertEquals(clock + difficulty.getBonusSeconds() - STEP, race.getClock(), DELTA);
            assertEquals((int) difficulty.getBonusSeconds(), race.getLastBonus());
            assertEquals(Math.min(Tuning.MAX_CHARGES, charges + 1), race.getCharges());
            assertEquals(line, race.getStage());
        }
        assertTrue(race.getCharges() <= Tuning.MAX_CHARGES);
    }

    /**
     * Test that a checkpoint reached with the clock at zero saves the run.
     */
    @Test
    void testCheckpointSaves()
    {
        goAlone(race, Difficulty.EASY);
        drive(race, 0.0, on(Race.EVENT_CHECKPOINT));
        final double left = race.getClock() - Difficulty.EASY.getBonusSeconds();
        final double wait = Difficulty.EASY.getStartSeconds() - left - 1.0;
        goAlone(race, Difficulty.EASY);
        idle(race, run -> run.getClock() < wait);
        drive(race, 0.0, on(Race.EVENT_TIME_UP));

        assertEquals(Phase.COASTING, race.getPhase());

        drive(race, 0.0, on(Race.EVENT_CHECKPOINT | Race.EVENT_OVER));

        assertEquals(Race.EVENT_CHECKPOINT, race.getEvents());
        assertEquals(Phase.RACING, race.getPhase());
        assertEquals(Difficulty.EASY.getBonusSeconds(), race.getClock(), 2.0 * STEP);

        final double speed = race.getSpeed();
        step(race, 0.0, true, false, false, 10);

        assertTrue(race.getSpeed() > speed);
    }

    /**
     * Test that the goal turns the seconds left into points, then lets the roadster stop near the middle of the road.
     *
     * @param difficulty The difficulty.
     */
    @ParameterizedTest
    @EnumSource
    void testGoal(Difficulty difficulty)
    {
        goAlone(race, difficulty);
        drive(race, Tuning.LANE, on(Race.EVENT_GOAL));
        final double meters = race.getCourse().getGoal() - race.getCourse().getLine(0);
        final int score = race.getScore();

        assertEquals(Phase.GOAL, race.getPhase());
        assertTrue(race.getClock() > 0.0);
        assertEquals((int) race.getClock(), race.getLastBonus());
        assertEquals(race.getLastBonus() * difficulty.getSecondPoints() + meters, score, 1.0);
        assertEquals(1.0, race.getProgress(), DELTA);
        assertFalse(race.isOver());

        final double clock = race.getClock();
        step(race, 1.0, true, false, true, (int) (Tuning.END_TIME / STEP) - 1);

        assertFalse(race.isOver());

        step(race, 1.0, true, false, true, 2);

        assertTrue(race.isOver());

        idle(race, run -> run.getSpeed() <= 0.0);

        assertEquals(0.0, race.getX(), 1.0);
        assertEquals(score, race.getScore());
        assertEquals(clock, race.getClock(), DELTA);
        assertEquals(Phase.GOAL, race.getPhase());
    }

    /**
     * Test that the score counts the meters since the start line and that the progress goes from the line to the goal.
     */
    @Test
    void testScoreMeters()
    {
        goAlone(race, Difficulty.EASY);
        final double line = race.getCourse().getLine(0);
        final double goal = race.getCourse().getGoal();

        assertEquals(0, race.getScore());
        assertEquals(0.0, race.getProgress(), DELTA);

        final double middle = (line + goal) / 2.0;
        drive(race, 0.0, run -> run.getZ() >= middle);

        assertEquals((int) (race.getZ() - line), race.getScore());
        assertEquals(0.5, race.getProgress(), 0.001);
    }

    /**
     * Test that the drive behind the menu has no count and no clock, and goes back to the start line at the goal
     * without losing its speed.
     */
    @Test
    void testCruise()
    {
        race.startCruise();
        clear(race);

        assertEquals(Phase.RACING, race.getPhase());
        assertEquals(0, race.getCount());

        final double clock = race.getClock();
        final double start = race.getZ();
        final double end = race.getCourse().getGoal() - Tuning.MAX_SPEED * STEP * 1.5;
        int events = 0;
        while (race.getZ() < end)
        {
            race.update(aim(race, 1.0), true, false, false, STEP);
            events |= race.getEvents();
        }
        final double speed = race.getSpeed();
        final double x = race.getX();
        drive(race, 1.0, run -> run.getZ() < end);

        assertEquals(0, events | race.getEvents());
        assertEquals(clock, race.getClock(), DELTA);
        assertEquals(start, race.getZ(), DELTA);
        assertEquals(race.getZ(), race.getPreviousZ(), DELTA);
        assertEquals(speed, race.getSpeed(), DELTA);
        assertEquals(x, race.getX(), 0.1);
        assertTrue(race.getTraffic().getCount() > 0);
        assertEquals(Phase.RACING, race.getPhase());
    }

    /**
     * Test that a new run forgets the previous one.
     */
    @Test
    void testRestart()
    {
        go(race, Difficulty.HARD);
        drive(race, Tuning.LANE, on(Race.EVENT_BUMP));
        step(race, 1.0, true, false, true, 200);
        race.start(Difficulty.EASY);

        assertEquals(Phase.COUNTDOWN, race.getPhase());
        assertEquals(0.0, race.getSpeed(), DELTA);
        assertEquals(0.0, race.getX(), DELTA);
        assertEquals(0, race.getScore());
        assertEquals(0, race.getPasses());
        assertEquals(Tuning.START_CHARGES, race.getCharges());
        assertEquals(Difficulty.EASY.getStartSeconds(), race.getClock(), DELTA);
    }

    /**
     * Test that the same inputs give the same run.
     */
    @Test
    void testDeterministic()
    {
        final Race other = new Race();
        for (final Race run : new Race[]
        {
            race, other
        })
        {
            run.start(Difficulty.HARD);
            for (int i = 0; i < 2000; i++)
            {
                run.update(Math.sin(i / 40.0), i % 300 < 280, i % 300 > 290, i % 500 == 0, STEP);
            }
        }

        assertTrue(race.getScore() > 0);
        assertEquals(race.getZ(), other.getZ());
        assertEquals(race.getX(), other.getX());
        assertEquals(race.getSpeed(), other.getSpeed());
        assertEquals(race.getSteer(), other.getSteer());
        assertEquals(race.getClock(), other.getClock());
        assertEquals(race.getScore(), other.getScore());
        assertEquals(race.getCharges(), other.getCharges());
        assertEquals(race.getPasses(), other.getPasses());
        assertEquals(race.getEvents(), other.getEvents());
        assertEquals(race.getPhase(), other.getPhase());
    }
}
