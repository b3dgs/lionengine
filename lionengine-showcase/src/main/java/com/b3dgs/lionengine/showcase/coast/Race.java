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

/**
 * The rules of a run: the roadster, the clock, the lines, the traffic it meets and the objects it hits, and the score
 * (ADR-0454).
 *
 * <p>
 * A run starts with a count on the start line, then the clock goes down. The roadster accelerates toward its top
 * speed, brakes, and moves across the road with the steering; a bend pushes it outward with the square of its speed,
 * and the verge slows it down. Running into a vehicle takes its speed, scraping one a little of it, and a roadside
 * object nearly all of it. Passing a vehicle scores, passing it closely and fast scores more, in a chain. A turbo
 * charge raises the top speed for a moment. A checkpoint gives time and a charge back. With the clock at zero the
 * engine cuts: the roadster rolls on, saved if it reaches a checkpoint, lost when it stops. The goal ends the run and
 * turns the seconds left into points.
 * </p>
 *
 * <p>
 * The state of a step depends on the previous one and the inputs only: the same inputs give the same run. Nothing is
 * allocated after the creation. The events of a step are flags, read with {@link #getEvents()} until the next step.
 * </p>
 */
final class Race
{
    /** Event: a count of the start. */
    static final int EVENT_COUNT = 1;
    /** Event: the start. */
    static final int EVENT_GO = 1 << 1;
    /** Event: a vehicle touched. */
    static final int EVENT_BUMP = 1 << 2;
    /** Event: a roadside object hit. */
    static final int EVENT_CRASH = 1 << 3;
    /** Event: a checkpoint crossed. */
    static final int EVENT_CHECKPOINT = 1 << 4;
    /** Event: a close pass. */
    static final int EVENT_CLOSE = 1 << 5;
    /** Event: a turbo charge fired. */
    static final int EVENT_TURBO = 1 << 6;
    /** Event: a tick of the last seconds. */
    static final int EVENT_WARN = 1 << 7;
    /** Event: the clock at zero. */
    static final int EVENT_TIME_UP = 1 << 8;
    /** Event: the run lost. */
    static final int EVENT_OVER = 1 << 9;
    /** Event: the goal crossed. */
    static final int EVENT_GOAL = 1 << 10;

    /** Distance of the roadster behind the start line at the start. */
    private static final double START_BACK = 3.0;
    /** Distance beyond the goal no vehicle of the traffic starts after. */
    private static final double TRAFFIC_END = 200.0;
    /** Distance within which a vehicle of the traffic is looked at. */
    private static final double NEAR = 40.0;
    /** Time between two sounds of a contact with a vehicle. */
    private static final double BUMP_PAUSE = 0.35;
    /**
     * Distance kept beyond the length of a contact when two vehicles are parted, in meters, so that the rounding of
     * their distance never leaves them touching.
     */
    private static final double CONTACT_MARGIN = 0.05;
    /** Deceleration of the roadster after the goal, added to its coasting. */
    private static final double GOAL_BRAKING = 12.0;
    /** How hard the roadster steers back to the middle of the road after the goal, per meter. */
    private static final double GOAL_STEER = 0.4;

    /** The road. */
    private final Course course = new Course();
    /** What stands beside the road. */
    private final Roadside roadside = new Roadside(course);
    /** The traffic. */
    private final Traffic traffic = new Traffic();
    /** Difficulty of the run. */
    private Difficulty difficulty = Difficulty.NORMAL;
    /** Phase of the run. */
    private Phase phase = Phase.OVER;
    /** {@code true} for a drive without a count, a clock or an end: the road behind the menu. */
    private boolean cruise;
    /** Distance of the roadster along the road. */
    private double z;
    /** Distance of the roadster along the road before the last step. */
    private double previousZ;
    /** Distance of the roadster from the axis. */
    private double x;
    /** Distance of the roadster from the axis before the last step. */
    private double previousX;
    /** Speed of the roadster. */
    private double speed;
    /** Steering, in {@code [-1, 1]}, following the input. */
    private double steer;
    /** Time left on the clock. */
    private double clock;
    /** Time left of a count, or before a key leaves an ended run. */
    private double timer;
    /** Counts left before the start. */
    private int count;
    /** Turbo charges left. */
    private int charges;
    /** Time left of the turbo. */
    private double turbo;
    /** Time left without engine after a crash. */
    private double stun;
    /** Time left before a contact sounds again. */
    private double bumpTime;
    /** Points scored, the distance apart. */
    private int points;
    /** Vehicles overtaken. */
    private int passes;
    /** Length of the chain of close passes. */
    private int chain;
    /** Time left of the chain of close passes. */
    private double chainTime;
    /** Points of the last close pass. */
    private int lastClose;
    /** Side of the roadster the last vehicle overtaken was on: negative to its left. */
    private double lastSide;
    /** Seconds given by the last checkpoint, or left at the goal. */
    private int lastBonus;
    /** Events of the last step. */
    private int events;
    /** Events of the next step. */
    private int pending;
    /** {@code true} while the brakes slow the roadster. */
    private boolean braking;
    /** {@code true} while the roadster is off the road. */
    private boolean offRoad;
    /** Next line to cross. */
    private int nextLine;
    /** Segment of the last crash. */
    private int crashSegment;
    /** Last second of the clock that ticked. */
    private int warned;

    /**
     * Creates the rules, with their road, before a first run.
     */
    Race()
    {
        super();
    }

    /**
     * Starts a run: the roadster on the start line, the count running.
     *
     * @param level The difficulty of the run.
     */
    void start(Difficulty level)
    {
        difficulty = level;
        cruise = false;
        phase = Phase.COUNTDOWN;
        reset();
        timer = Tuning.COUNT_TIME;
        count = Tuning.COUNTS;
        pending = EVENT_COUNT;
    }

    /**
     * Starts a drive without a count, a clock or an end, for the road behind the menu: it goes back to the start line
     * at the goal.
     */
    void startCruise()
    {
        difficulty = Difficulty.EASY;
        cruise = true;
        phase = Phase.RACING;
        reset();
    }

    /**
     * Puts the roadster on the start line and the traffic on the road.
     */
    private void reset()
    {
        z = course.getLine(0) - START_BACK;
        previousZ = z;
        x = 0.0;
        previousX = 0.0;
        speed = 0.0;
        steer = 0.0;
        clock = difficulty.getStartSeconds();
        timer = 0.0;
        count = 0;
        charges = Tuning.START_CHARGES;
        turbo = 0.0;
        stun = 0.0;
        bumpTime = 0.0;
        points = 0;
        passes = 0;
        chain = 0;
        chainTime = 0.0;
        lastClose = 0;
        lastSide = 0.0;
        lastBonus = 0;
        events = 0;
        pending = 0;
        braking = false;
        offRoad = false;
        nextLine = 1;
        crashSegment = -1;
        warned = Tuning.WARN_SECONDS + 1;
        traffic.reset(course.getLine(0) + Tuning.TRAFFIC_START,
                      course.getGoal() + TRAFFIC_END,
                      difficulty.getTrafficGap());
    }

    /**
     * Advances the run by one update step.
     *
     * @param steering The steering asked for, in {@code [-1, 1]}, negative to the left.
     * @param gas {@code true} while the throttle is held.
     * @param brake {@code true} while the brake is held.
     * @param fire {@code true} in the step the turbo is asked for.
     * @param stepSeconds The step, in seconds.
     */
    void update(double steering, boolean gas, boolean brake, boolean fire, double stepSeconds)
    {
        previousZ = z;
        previousX = x;
        events = pending;
        pending = 0;
        traffic.update(stepSeconds);
        if (phase == Phase.COUNTDOWN)
        {
            countDown(stepSeconds);
        }
        else if (phase == Phase.RACING)
        {
            fire(fire);
            drive(steering, gas && stun <= 0.0, brake, stepSeconds);
            meet();
            tick(stepSeconds);
        }
        else if (phase == Phase.COASTING)
        {
            speed = Math.max(0.0, speed - Tuning.TIME_UP_DRAG * stepSeconds);
            drive(steering, false, brake, stepSeconds);
            meet();
            stop();
        }
        else
        {
            end(stepSeconds);
        }
    }

    /**
     * Counts the start down.
     *
     * @param stepSeconds The step, in seconds.
     */
    private void countDown(double stepSeconds)
    {
        timer -= stepSeconds;
        if (timer <= 0.0)
        {
            count--;
            timer += Tuning.COUNT_TIME;
            if (count == 0)
            {
                phase = Phase.RACING;
                events |= EVENT_GO;
            }
            else
            {
                events |= EVENT_COUNT;
            }
        }
    }

    /**
     * Fires a turbo charge, if one is left and none burns.
     *
     * @param fire {@code true} in the step the turbo is asked for.
     */
    private void fire(boolean fire)
    {
        final boolean ready = charges > 0 && turbo <= 0.0 && stun <= 0.0;
        if (fire && ready)
        {
            charges--;
            turbo = Tuning.TURBO_TIME;
            events |= EVENT_TURBO;
        }
    }

    /**
     * Moves the roadster by one step.
     *
     * @param steering The steering asked for.
     * @param gas {@code true} while the engine pushes.
     * @param brake {@code true} while the brake is held.
     * @param stepSeconds The step, in seconds.
     */
    private void drive(double steering, boolean gas, boolean brake, double stepSeconds)
    {
        steer += (Math.clamp(steering, -1.0, 1.0) - steer) * Math.min(1.0, Tuning.STEER_RATE * stepSeconds);
        stun = Math.max(0.0, stun - stepSeconds);
        bumpTime = Math.max(0.0, bumpTime - stepSeconds);
        chainTime = Math.max(0.0, chainTime - stepSeconds);
        speed = accelerate(gas, brake, stepSeconds);
        turbo = Math.max(0.0, turbo - stepSeconds);
        offRoad = Math.abs(x) > Tuning.OFF_ROAD;
        if (offRoad && speed > Tuning.OFF_ROAD_SPEED)
        {
            speed = Math.max(Tuning.OFF_ROAD_SPEED, speed - Tuning.OFF_ROAD_DRAG * stepSeconds);
        }
        braking = brake && speed > 0.0;
        final double ratio = speed / Tuning.MAX_SPEED;
        final double grip = Math.min(1.0, speed / Tuning.STEER_FULL);
        final double drift = course.getBend(course.getSegment(z)) * Tuning.CENTRIFUGAL * ratio * ratio;
        x = Math.clamp(x + (steer * Tuning.STEER_SPEED * grip - drift) * stepSeconds, -Tuning.LIMIT, Tuning.LIMIT);
        z += speed * stepSeconds;
        hitRoadside();
        crossLines();
    }

    /**
     * Returns the speed of the roadster after a step of its pedals.
     *
     * @param gas {@code true} while the engine pushes.
     * @param brake {@code true} while the brake is held.
     * @param stepSeconds The step, in seconds.
     * @return The speed, in meters per second.
     */
    private double accelerate(boolean gas, boolean brake, double stepSeconds)
    {
        final boolean boosted = turbo > 0.0;
        final double limit = boosted ? Tuning.TURBO_SPEED : Tuning.MAX_SPEED;
        double value = speed;
        if (brake)
        {
            value -= Tuning.BRAKING * stepSeconds;
        }
        else if (!gas)
        {
            value -= Tuning.COASTING * stepSeconds;
        }
        else if (value < limit)
        {
            final double push = Tuning.ACCELERATION * (boosted ? Tuning.TURBO_BOOST : 1.0);
            value = Math.min(limit, value + push * (1.0 - value / (limit * Tuning.SPEED_MARGIN)) * stepSeconds);
        }
        if (value > limit)
        {
            value = Math.max(limit, value - Tuning.OVERSPEED_DRAG * stepSeconds);
        }
        return Math.max(0.0, value);
    }

    /**
     * Hits the roadside object the roadster drives into, off the road.
     */
    private void hitRoadside()
    {
        final int segment = course.getSegment(z);
        if (offRoad && segment != crashSegment)
        {
            final int side = x < 0.0 ? Roadside.LEFT : Roadside.RIGHT;
            final Prop prop = roadside.getProp(segment, side);
            final boolean post = roadside.getGantry(segment) != null
                                 && Math.abs(Math.abs(x) - Roadside.POST) < Roadside.POST_HALF + Tuning.CAR_HALF;
            if (post || isHit(prop, roadside.getX(segment, side)))
            {
                speed *= Tuning.CRASH_KEEP;
                stun = Tuning.STUN_TIME;
                x -= Math.copySign(Tuning.CRASH_PUSH, x);
                turbo = 0.0;
                chain = 0;
                crashSegment = segment;
                events |= EVENT_CRASH;
            }
        }
    }

    /**
     * Tells whether the roadster drives into a roadside object.
     *
     * @param prop The object of its side of its segment, {@code null} for none.
     * @param place The distance of the object from the axis.
     * @return {@code true} if the roadster overlaps the object.
     */
    private boolean isHit(Prop prop, double place)
    {
        return prop != null && Math.abs(x - place) < prop.getHalfWidth() + Tuning.CAR_HALF;
    }

    /**
     * Crosses the next line: a checkpoint gives time and a charge back and saves a run whose clock is at zero, the
     * goal ends the run.
     */
    private void crossLines()
    {
        if (nextLine < Course.LINES && z >= course.getLine(nextLine))
        {
            if (cruise)
            {
                loop();
            }
            else if (nextLine == Course.STAGES)
            {
                phase = Phase.GOAL;
                lastBonus = (int) clock;
                points += lastBonus * difficulty.getSecondPoints();
                timer = Tuning.END_TIME;
                turbo = 0.0;
                events |= EVENT_GOAL;
            }
            else
            {
                phase = Phase.RACING;
                lastBonus = (int) difficulty.getBonusSeconds();
                clock += difficulty.getBonusSeconds();
                charges = Math.min(Tuning.MAX_CHARGES, charges + 1);
                warned = Tuning.WARN_SECONDS + 1;
                events |= EVENT_CHECKPOINT;
            }
            nextLine++;
        }
    }

    /**
     * Brings a drive without an end back to the start line at the goal, with new traffic.
     */
    private void loop()
    {
        if (nextLine == Course.STAGES)
        {
            final double kept = speed;
            final double side = x;
            reset();
            speed = kept;
            x = side;
            previousX = side;
            nextLine = 0;
        }
    }

    /**
     * Meets the vehicles around the roadster: touches them or overtakes them.
     */
    private void meet()
    {
        for (int i = 0; i < traffic.getCount(); i++)
        {
            final double ahead = traffic.getZ(i) - z;
            if (Math.abs(ahead) < NEAR)
            {
                meet(i, ahead);
            }
        }
    }

    /**
     * Meets a vehicle near the roadster.
     *
     * @param index The vehicle.
     * @param ahead The distance of the vehicle ahead of the roadster, negative behind it.
     */
    private void meet(int index, double ahead)
    {
        final double before = traffic.getPreviousZ(index) - previousZ;
        final double across = x - traffic.getX(index);
        if (Math.abs(ahead) < Tuning.CONTACT_LENGTH && Math.abs(across) < Tuning.CONTACT_WIDTH)
        {
            touch(index, ahead, before, across);
        }
        else if (before > 0.0 && ahead <= 0.0)
        {
            overtake(index, across);
        }
    }

    /**
     * Touches a vehicle: beside it the roadster scrapes along, behind it the roadster takes its speed, and a vehicle
     * coming from behind is held back.
     *
     * @param index The vehicle.
     * @param ahead The distance of the vehicle ahead of the roadster, negative behind it.
     * @param before The same distance before the last step.
     * @param across The distance of the roadster to the right of the vehicle, negative to its left.
     */
    private void touch(int index, double ahead, double before, double across)
    {
        if (Math.abs(before) < Tuning.CONTACT_LENGTH)
        {
            x = traffic.getX(index) + Math.copySign(Tuning.CONTACT_WIDTH, across);
            bump(Tuning.SCRAPE_KEEP);
        }
        else if (ahead > 0.0)
        {
            z = traffic.getZ(index) - Tuning.CONTACT_LENGTH - CONTACT_MARGIN;
            turbo = 0.0;
            chain = 0;
            bumpTime = 0.0;
            bump(Math.min(1.0, traffic.getSpeed(index) * Tuning.BUMP_KEEP / Math.max(speed, CONTACT_MARGIN)));
        }
        else
        {
            traffic.hold(index, z - Tuning.CONTACT_LENGTH - CONTACT_MARGIN);
        }
    }

    /**
     * Takes the speed a contact with a vehicle costs and sounds it, unless one just did: a vehicle rubbed for a
     * while costs its share at each sound, not at each step.
     *
     * @param keep The part of its speed the roadster keeps.
     */
    private void bump(double keep)
    {
        if (bumpTime <= 0.0)
        {
            bumpTime = BUMP_PAUSE;
            speed *= keep;
            events |= EVENT_BUMP;
        }
    }

    /**
     * Overtakes a vehicle: a few points, and more for a close and fast pass, in a chain.
     *
     * @param index The vehicle.
     * @param across The distance of the roadster to the right of the vehicle, negative to its left.
     */
    private void overtake(int index, double across)
    {
        passes++;
        lastSide = -across;
        points += Tuning.PASS_POINTS;
        final boolean fast = speed - traffic.getSpeed(index) >= Tuning.CLOSE_SPEED;
        if (fast && Math.abs(across) < Tuning.CLOSE_WIDTH)
        {
            chain = chainTime > 0.0 ? Math.min(Tuning.MAX_CHAIN, chain + 1) : 1;
            chainTime = Tuning.CHAIN_TIME;
            lastClose = Tuning.CLOSE_POINTS * chain;
            points += lastClose;
            events |= EVENT_CLOSE;
        }
    }

    /**
     * Runs the clock down: its last seconds tick, and at zero the engine cuts.
     *
     * @param stepSeconds The step, in seconds.
     */
    private void tick(double stepSeconds)
    {
        if (phase == Phase.RACING && !cruise)
        {
            clock -= stepSeconds;
            final int seconds = (int) Math.ceil(clock);
            if (clock <= 0.0)
            {
                clock = 0.0;
                phase = Phase.COASTING;
                turbo = 0.0;
                events |= EVENT_TIME_UP;
            }
            else if (seconds <= Tuning.WARN_SECONDS && seconds < warned)
            {
                warned = seconds;
                events |= EVENT_WARN;
            }
        }
    }

    /**
     * Loses the run once the roadster stops with the clock at zero.
     */
    private void stop()
    {
        if (phase == Phase.COASTING && speed <= 0.0)
        {
            phase = Phase.OVER;
            timer = Tuning.END_TIME;
            events |= EVENT_OVER;
        }
    }

    /**
     * Lets an ended run settle: after the goal the roadster slows down in the middle of the road.
     *
     * @param stepSeconds The step, in seconds.
     */
    private void end(double stepSeconds)
    {
        timer = Math.max(0.0, timer - stepSeconds);
        if (phase == Phase.GOAL)
        {
            speed = Math.max(0.0, speed - GOAL_BRAKING * stepSeconds);
            drive(-x * GOAL_STEER, false, false, stepSeconds);
        }
    }

    /**
     * Returns the road.
     *
     * @return The road.
     */
    Course getCourse()
    {
        return course;
    }

    /**
     * Returns what stands beside the road.
     *
     * @return The roadside.
     */
    Roadside getRoadside()
    {
        return roadside;
    }

    /**
     * Returns the traffic.
     *
     * @return The traffic.
     */
    Traffic getTraffic()
    {
        return traffic;
    }

    /**
     * Returns the phase of the run.
     *
     * @return The phase.
     */
    Phase getPhase()
    {
        return phase;
    }

    /**
     * Tells whether the run is over and may be left.
     *
     * @return {@code true} once the run is won or lost and its last moment has passed.
     */
    boolean isOver()
    {
        return (phase == Phase.OVER || phase == Phase.GOAL) && timer <= 0.0;
    }

    /**
     * Returns the distance of the roadster along the road.
     *
     * @return The distance from the first meter of the road, in meters.
     */
    double getZ()
    {
        return z;
    }

    /**
     * Returns the distance of the roadster along the road before the last step.
     *
     * @return The distance from the first meter of the road, a step ago.
     */
    double getPreviousZ()
    {
        return previousZ;
    }

    /**
     * Returns the distance of the roadster from the axis of the road.
     *
     * @return The distance, in meters, negative to the left.
     */
    double getX()
    {
        return x;
    }

    /**
     * Returns the distance of the roadster from the axis of the road before the last step.
     *
     * @return The distance, a step ago.
     */
    double getPreviousX()
    {
        return previousX;
    }

    /**
     * Returns the speed of the roadster.
     *
     * @return The speed, in meters per second.
     */
    double getSpeed()
    {
        return speed;
    }

    /**
     * Returns the steering of the roadster.
     *
     * @return The steering, in {@code [-1, 1]}, negative to the left.
     */
    double getSteer()
    {
        return steer;
    }

    /**
     * Tells whether the brakes slow the roadster.
     *
     * @return {@code true} while the brake is held and the roadster moves.
     */
    boolean isBraking()
    {
        return braking;
    }

    /**
     * Tells whether the roadster is off the road.
     *
     * @return {@code true} on the verge.
     */
    boolean isOffRoad()
    {
        return offRoad;
    }

    /**
     * Tells whether a turbo burns.
     *
     * @return {@code true} during a turbo.
     */
    boolean isTurbo()
    {
        return turbo > 0.0;
    }

    /**
     * Returns the turbo charges left.
     *
     * @return The number of charges.
     */
    int getCharges()
    {
        return charges;
    }

    /**
     * Returns the time left on the clock.
     *
     * @return The time, in seconds.
     */
    double getClock()
    {
        return clock;
    }

    /**
     * Returns the counts left before the start.
     *
     * @return The number shown during the count, {@code 0} after it.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns the score: the points and the meters driven since the start line.
     *
     * @return The score.
     */
    int getScore()
    {
        final double driven = Math.min(z, course.getGoal()) - course.getLine(0);
        return points + (int) Math.max(0.0, driven);
    }

    /**
     * Returns the part of the road driven, from the start line to the goal.
     *
     * @return The part, in {@code [0, 1]}.
     */
    double getProgress()
    {
        final double start = course.getLine(0);
        return Math.clamp((z - start) / (course.getGoal() - start), 0.0, 1.0);
    }

    /**
     * Returns the stretch the roadster drives.
     *
     * @return The stretch, from {@code 0}.
     */
    int getStage()
    {
        return course.getStage(z);
    }

    /**
     * Returns the number of vehicles overtaken.
     *
     * @return The number of vehicles.
     */
    int getPasses()
    {
        return passes;
    }

    /**
     * Returns the length of the chain of close passes.
     *
     * @return The length of the chain of the last close pass.
     */
    int getChain()
    {
        return chain;
    }

    /**
     * Returns the points of the last close pass.
     *
     * @return The points.
     */
    int getLastClose()
    {
        return lastClose;
    }

    /**
     * Returns the side the last vehicle overtaken was on.
     *
     * @return Its distance to the right of the roadster, in meters, negative to its left.
     */
    double getLastSide()
    {
        return lastSide;
    }

    /**
     * Returns the seconds of the last line crossed.
     *
     * @return The seconds the last checkpoint gave back, or the seconds left at the goal.
     */
    int getLastBonus()
    {
        return lastBonus;
    }

    /**
     * Returns the events of the last step.
     *
     * @return The flags {@code EVENT_*} of what happened.
     */
    int getEvents()
    {
        return events;
    }
}
