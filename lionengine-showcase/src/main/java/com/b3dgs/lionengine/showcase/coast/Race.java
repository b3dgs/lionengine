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
 * The rules of a run: the clock, the lines, the traffic the roadster meets and the objects it hits, and the score
 * (ADR-0455); the motion of the roadster itself is {@link Roadster}.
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
 *
 * @since 11.0.0
 */
public final class Race
{
    /** Event: a count of the start. */
    public static final int EVENT_COUNT = 1;
    /** Event: the start. */
    public static final int EVENT_GO = 1 << 1;
    /** Event: a vehicle touched. */
    public static final int EVENT_BUMP = 1 << 2;
    /** Event: a roadside object hit. */
    public static final int EVENT_CRASH = 1 << 3;
    /** Event: a checkpoint crossed. */
    public static final int EVENT_CHECKPOINT = 1 << 4;
    /** Event: a close pass. */
    public static final int EVENT_CLOSE = 1 << 5;
    /** Event: a turbo charge fired. */
    public static final int EVENT_TURBO = 1 << 6;
    /** Event: a tick of the last seconds. */
    public static final int EVENT_WARN = 1 << 7;
    /** Event: the clock at zero. */
    public static final int EVENT_TIME_UP = 1 << 8;
    /** Event: the run lost. */
    public static final int EVENT_OVER = 1 << 9;
    /** Event: the goal crossed. */
    public static final int EVENT_GOAL = 1 << 10;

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
    /** The roadster. */
    private final Roadster car = new Roadster();
    /** Difficulty of the run. */
    private Difficulty difficulty = Difficulty.NORMAL;
    /** Phase of the run. */
    private Phase phase = Phase.OVER;
    /** {@code true} for a drive without a count, a clock or an end: the road behind the menu. */
    private boolean cruise;
    /** Time left on the clock. */
    private double clock;
    /** Time left of a count, or before a key leaves an ended run. */
    private double timer;
    /** Counts left before the start. */
    private int count;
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
    /** Next line to cross. */
    private int nextLine;
    /** Segment of the last crash. */
    private int crashSegment;
    /** Last second of the clock that ticked. */
    private int warned;

    /**
     * Creates the rules, with their road, before a first run.
     */
    public Race()
    {
        super();
    }

    /**
     * Starts a run: the roadster on the start line, the count running.
     *
     * @param level The difficulty of the run.
     */
    public void start(Difficulty level)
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
    public void startCruise()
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
        car.reset(course.getLine(0) - START_BACK);
        clock = difficulty.getStartSeconds();
        timer = 0.0;
        count = 0;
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
    public void update(double steering, boolean gas, boolean brake, boolean fire, double stepSeconds)
    {
        car.keep();
        events = pending;
        pending = 0;
        traffic.update(stepSeconds);
        switch (phase)
        {
            case COUNTDOWN -> countDown(stepSeconds);
            case RACING -> racing(steering, gas, brake, fire, stepSeconds);
            case COASTING -> coasting(steering, brake, stepSeconds);
            default -> end(stepSeconds);
        }
    }

    /**
     * Drives a step of the run: the turbo, the roadster, the traffic it meets and the clock.
     *
     * @param steering The steering asked for.
     * @param gas {@code true} while the throttle is held.
     * @param brake {@code true} while the brake is held.
     * @param fire {@code true} in the step the turbo is asked for.
     * @param stepSeconds The step, in seconds.
     */
    private void racing(double steering, boolean gas, boolean brake, boolean fire, double stepSeconds)
    {
        if (fire && car.fire())
        {
            events |= EVENT_TURBO;
        }
        drive(steering, gas, brake, stepSeconds);
        meet();
        tick(stepSeconds);
    }

    /**
     * Rolls a step with the clock at zero: the engine is cut, and the roadster slows down until it stops or reaches a
     * checkpoint.
     *
     * @param steering The steering asked for.
     * @param brake {@code true} while the brake is held.
     * @param stepSeconds The step, in seconds.
     */
    private void coasting(double steering, boolean brake, double stepSeconds)
    {
        car.slow(Tuning.TIME_UP_DRAG, stepSeconds);
        drive(steering, false, brake, stepSeconds);
        meet();
        stop();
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
     * Moves the roadster by one step, then lets it hit what stands in its way and cross the next line.
     *
     * @param steering The steering asked for.
     * @param gas {@code true} while the throttle is held.
     * @param brake {@code true} while the brake is held.
     * @param stepSeconds The step, in seconds.
     */
    private void drive(double steering, boolean gas, boolean brake, double stepSeconds)
    {
        bumpTime = Math.max(0.0, bumpTime - stepSeconds);
        chainTime = Math.max(0.0, chainTime - stepSeconds);
        car.move(steering, gas, brake, course.getBend(course.getSegment(car.getZ())), stepSeconds);
        hitRoadside();
        crossLines();
    }

    /**
     * Hits the roadside object the roadster drives into, off the road.
     */
    private void hitRoadside()
    {
        final int segment = course.getSegment(car.getZ());
        if (car.isOffRoad() && segment != crashSegment)
        {
            final double x = car.getX();
            final int side = x < 0.0 ? Roadside.LEFT : Roadside.RIGHT;
            final Prop prop = roadside.getProp(segment, side);
            final boolean post = roadside.getGantry(segment) != null
                                 && Math.abs(Math.abs(x) - Roadside.POST) < Roadside.POST_HALF + Tuning.CAR_HALF;
            if (post || isHit(prop, roadside.getX(segment, side)))
            {
                car.crash();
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
        return prop != null && Math.abs(car.getX() - place) < prop.getHalfWidth() + Tuning.CAR_HALF;
    }

    /**
     * Crosses the next line: a checkpoint gives time and a charge back and saves a run whose clock is at zero, the
     * goal ends the run.
     */
    private void crossLines()
    {
        if (nextLine < Course.LINES && car.getZ() >= course.getLine(nextLine))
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
                car.cutTurbo();
                events |= EVENT_GOAL;
            }
            else
            {
                phase = Phase.RACING;
                lastBonus = (int) difficulty.getBonusSeconds();
                clock += difficulty.getBonusSeconds();
                car.charge();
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
            final double side = car.getX();
            final double pace = car.getSpeed();
            reset();
            car.carry(side, pace);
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
            final double ahead = traffic.getZ(i) - car.getZ();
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
        final double before = traffic.getPreviousZ(index) - car.getPreviousZ();
        final double across = car.getX() - traffic.getX(index);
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
            car.holdBeside(traffic.getX(index) + Math.copySign(Tuning.CONTACT_WIDTH, across));
            bump(Tuning.SCRAPE_KEEP);
        }
        else if (ahead > 0.0)
        {
            car.holdBehind(traffic.getZ(index) - Tuning.CONTACT_LENGTH - CONTACT_MARGIN);
            chain = 0;
            bumpTime = 0.0;
            final double pace = Math.max(car.getSpeed(), CONTACT_MARGIN);
            bump(Math.min(1.0, traffic.getSpeed(index) * Tuning.BUMP_KEEP / pace));
        }
        else
        {
            traffic.hold(index, car.getZ() - Tuning.CONTACT_LENGTH - CONTACT_MARGIN);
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
            car.lose(keep);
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
        final boolean fast = car.getSpeed() - traffic.getSpeed(index) >= Tuning.CLOSE_SPEED;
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
                car.cutTurbo();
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
        if (phase == Phase.COASTING && car.getSpeed() <= 0.0)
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
            car.slow(GOAL_BRAKING, stepSeconds);
            drive(-car.getX() * GOAL_STEER, false, false, stepSeconds);
        }
    }

    /**
     * Returns the road.
     *
     * @return The road.
     */
    public Course getCourse()
    {
        return course;
    }

    /**
     * Returns what stands beside the road.
     *
     * @return The roadside.
     */
    public Roadside getRoadside()
    {
        return roadside;
    }

    /**
     * Returns the traffic.
     *
     * @return The traffic.
     */
    public Traffic getTraffic()
    {
        return traffic;
    }

    /**
     * Returns the phase of the run.
     *
     * @return The phase.
     */
    public Phase getPhase()
    {
        return phase;
    }

    /**
     * Tells whether the run is over and may be left.
     *
     * @return {@code true} once the run is won or lost and its last moment has passed.
     */
    public boolean isOver()
    {
        return (phase == Phase.OVER || phase == Phase.GOAL) && timer <= 0.0;
    }

    /**
     * Returns the distance of the roadster along the road.
     *
     * @return The distance from the first meter of the road, in meters.
     */
    public double getZ()
    {
        return car.getZ();
    }

    /**
     * Returns the distance of the roadster along the road before the last step.
     *
     * @return The distance from the first meter of the road, a step ago.
     */
    public double getPreviousZ()
    {
        return car.getPreviousZ();
    }

    /**
     * Returns the distance of the roadster from the axis of the road.
     *
     * @return The distance, in meters, negative to the left.
     */
    public double getX()
    {
        return car.getX();
    }

    /**
     * Returns the distance of the roadster from the axis of the road before the last step.
     *
     * @return The distance, a step ago.
     */
    public double getPreviousX()
    {
        return car.getPreviousX();
    }

    /**
     * Returns the speed of the roadster.
     *
     * @return The speed, in meters per second.
     */
    public double getSpeed()
    {
        return car.getSpeed();
    }

    /**
     * Returns the steering of the roadster.
     *
     * @return The steering, in {@code [-1, 1]}, negative to the left.
     */
    public double getSteer()
    {
        return car.getSteer();
    }

    /**
     * Tells whether the brakes slow the roadster.
     *
     * @return {@code true} while the brake is held and the roadster moves.
     */
    public boolean isBraking()
    {
        return car.isBraking();
    }

    /**
     * Tells whether the roadster is off the road.
     *
     * @return {@code true} on the verge.
     */
    public boolean isOffRoad()
    {
        return car.isOffRoad();
    }

    /**
     * Tells whether a turbo burns.
     *
     * @return {@code true} during a turbo.
     */
    public boolean isTurbo()
    {
        return car.isTurbo();
    }

    /**
     * Returns the turbo charges left.
     *
     * @return The number of charges.
     */
    public int getCharges()
    {
        return car.getCharges();
    }

    /**
     * Returns the time left on the clock.
     *
     * @return The time, in seconds.
     */
    public double getClock()
    {
        return clock;
    }

    /**
     * Returns the counts left before the start.
     *
     * @return The number shown during the count, {@code 0} after it.
     */
    public int getCount()
    {
        return count;
    }

    /**
     * Returns the score: the points and the meters driven since the start line.
     *
     * @return The score.
     */
    public int getScore()
    {
        final double driven = Math.min(car.getZ(), course.getGoal()) - course.getLine(0);
        return points + (int) Math.max(0.0, driven);
    }

    /**
     * Returns the part of the road driven, from the start line to the goal.
     *
     * @return The part, in {@code [0, 1]}.
     */
    public double getProgress()
    {
        final double start = course.getLine(0);
        return Math.clamp((car.getZ() - start) / (course.getGoal() - start), 0.0, 1.0);
    }

    /**
     * Returns the stretch the roadster drives.
     *
     * @return The stretch, from {@code 0}.
     */
    public int getStage()
    {
        return course.getStage(car.getZ());
    }

    /**
     * Returns the number of vehicles overtaken.
     *
     * @return The number of vehicles.
     */
    public int getPasses()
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
    public int getLastClose()
    {
        return lastClose;
    }

    /**
     * Returns the side the last vehicle overtaken was on.
     *
     * @return Its distance to the right of the roadster, in meters, negative to its left.
     */
    public double getLastSide()
    {
        return lastSide;
    }

    /**
     * Returns the seconds of the last line crossed.
     *
     * @return The seconds the last checkpoint gave back, or the seconds left at the goal.
     */
    public int getLastBonus()
    {
        return lastBonus;
    }

    /**
     * Returns the events of the last step.
     *
     * @return The flags {@code EVENT_*} of what happened.
     */
    public int getEvents()
    {
        return events;
    }
}
