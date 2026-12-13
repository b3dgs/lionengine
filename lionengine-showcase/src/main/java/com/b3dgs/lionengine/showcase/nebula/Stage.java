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

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.Timer;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The rules of a flight: the moth crosses the nebula from the first wave to the last.
 *
 * <p>
 * Each update step steers the moth, shoots its bolts while the fire is held, sends the waves, runs the world of the
 * {@link Sky} once, then reads the contacts the collision found: a bolt hurts a foe and is spent, a foe that took
 * its last bolt bursts and scores, a rock breaking into two pebbles and every eighth foe leaving a spark; a spark
 * taken raises the power of the moth, from one bolt to two, then three. A foe shot down also drops, at random from
 * the seed, the pickup of a weapon, the spread or the all-round, which the moth takes by touching it: the weapon
 * shoots at the power the moth has ({@link Weapon}) and lasts until the moth is hurt, the bolts then being back. A
 * foe or an orb touching the moth costs it a shield, a power and its weapon, and makes it safe for a while. The
 * flight ends when the waves are over and the sky is empty, or when the last shield is lost. The events and the
 * bursts of a step tell the scene what to play and show.
 * </p>
 */
final class Stage
{
    /** Event: the moth shot. */
    static final int EVENT_SHOT = 1;
    /** Event: a foe took a bolt. */
    static final int EVENT_HIT = 1 << 1;
    /** Event: a foe burst. */
    static final int EVENT_BURST = 1 << 2;
    /** Event: a spark was taken. */
    static final int EVENT_SPARK = 1 << 3;
    /** Event: the moth lost a shield. */
    static final int EVENT_HURT = 1 << 4;
    /** Event: the nebula is crossed. */
    static final int EVENT_CROSSED = 1 << 5;
    /** Event: the last shield is lost. */
    static final int EVENT_LOST = 1 << 6;
    /** Event: a flight starts. */
    static final int EVENT_START = 1 << 7;
    /** Event: a weapon pickup was taken. */
    static final int EVENT_PICKUP = 1 << 8;
    /** Most bursts told in one step. */
    static final int BURSTS = 16;

    /** Slot of the bounds of the moth, after the movement (3000) and before the collision (4000). */
    private static final int BOUNDS_SLOT = 3500;
    /** Slot of the rules of the contacts, after the collision (4000) and before the lifetime (5000). */
    private static final int CONTACT_SLOT = 4500;
    /** Speed of the two pebbles of a broken rock, up and down, in meters per second. */
    private static final double BREAK_SPEED = 2.6;
    /** Distance of the bolts ahead of the center of the moth, in meters. */
    private static final double MUZZLE = 0.6;
    /** Percent. */
    private static final int PERCENT = 100;
    /** Added to the seed of a flight for the generator of the drops, so that it is not the one of the waves. */
    private static final long DROP_SALT = 0x5EED_D20BL;
    /** Weapons a foe drops, in the order of the draw. */
    private static final Weapon[] FOUND =
    {
        Weapon.SPREAD, Weapon.AROUND
    };

    /** Seed of the flights. */
    private final long seed;
    /** Horizontal center of each burst of the last step, in meters. */
    private final double[] burstX = new double[BURSTS];
    /** Vertical center of each burst of the last step, in meters. */
    private final double[] burstY = new double[BURSTS];
    /** Size of each burst of the last step, in meters. */
    private final double[] burstSize = new double[BURSTS];
    /** Bursts of the last step. */
    private int burstCount;
    /** Horizontal place of each bolt that hit a foe in the last step, in meters. */
    private final double[] hitX = new double[BURSTS];
    /** Vertical place of each bolt that hit a foe in the last step, in meters. */
    private final double[] hitY = new double[BURSTS];
    /** Hits of the last step. */
    private int hitCount;
    /** The objects of the current flight, once one started. */
    private Sky sky;
    /** The waves of the current flight, once one started. */
    private Waves waves;
    /** Flights started. */
    private int flights;
    /** Phase. */
    private Phase phase = Phase.READY;
    /** Time left of the phase, in seconds. */
    private double clock;
    /** Time flown, in seconds. */
    private double time;
    /** Shields at the start. */
    private int maxShields = Tuning.DEFAULT_SHIELDS;
    /** Shields left. */
    private int shields;
    /** Power of the moth: the bolts of a shot. */
    private int power;
    /** Weapon of the moth. */
    private Weapon weapon = Weapon.BOLT;
    /** Generator of the drops of the current flight, seeded from the seed of the flight. */
    private RandomSource drops = new RandomSource(0L);
    /** Time left without damage, in seconds. */
    private final Timer safe = new Timer();
    /** Time left before the next shot, in seconds. */
    private final Timer reload = new Timer();
    /** Score. */
    private int score;
    /** Foes destroyed. */
    private int kills;
    /** Events of the last step. */
    private int events;
    /** Events of the next step, raised between two steps. */
    private int pending;

    /**
     * Creates the stage; {@link #start(int)} starts its first flight.
     *
     * @param seed The seed of the flights: flight {@code n} draws its waves from {@code seed + n}.
     */
    Stage(long seed)
    {
        this.seed = seed;
    }

    /**
     * Starts a new flight.
     *
     * @param startShields The shields of the moth.
     */
    void start(int startShields)
    {
        sky = new Sky(seed + flights);
        drops = new RandomSource(seed + flights + DROP_SALT);
        flights++;
        waves = new Waves(sky);
        sky.addSystem(new FoeSystem(sky), FoeSystem.SLOT);
        sky.addSystem(stepSeconds -> confine(), BOUNDS_SLOT);
        sky.addSystem(stepSeconds -> resolve(), CONTACT_SLOT);
        maxShields = startShields;
        shields = startShields;
        power = 1;
        weapon = Weapon.BOLT;
        safe.stop();
        reload.stop();
        score = 0;
        kills = 0;
        time = 0.0;
        burstCount = 0;
        hitCount = 0;
        phase = Phase.READY;
        clock = Tuning.READY_TIME;
        pending = EVENT_START;
    }

    /**
     * Plays one step.
     *
     * @param moveX The horizontal move asked, in moth speeds: {@code -1} left to {@code 1} right for the keys and the
     *            stick, more while catching up with a drag of the pointer.
     * @param moveY The vertical move asked, in moth speeds, positive up.
     * @param fire {@code true} while the fire is held.
     * @param seconds The time of the step, in seconds.
     */
    void update(double moveX, double moveY, boolean fire, double seconds)
    {
        events = pending;
        pending = 0;
        burstCount = 0;
        hitCount = 0;
        clock = Math.max(0.0, clock - seconds);
        safe.update(seconds);
        reload.update(seconds);
        final Movable motion = sky.getMotion(sky.getMoth());
        switch (phase)
        {
            case READY ->
            {
                motion.setVelocity(moveX * Tuning.MOTH_SPEED, moveY * Tuning.MOTH_SPEED);
                phase = clock > 0.0 ? Phase.READY : Phase.FLYING;
            }
            case FLYING -> fly(motion, moveX, moveY, fire, seconds);
            case CROSSED -> motion.setVelocity(Tuning.MOTH_SPEED, 0.0);
            default -> motion.setVelocity(0.0, 0.0);
        }
        sky.update(seconds);
        if (phase == Phase.FLYING && time >= Tuning.FLIGHT_TIME && sky.getFoeQuery().getCount() == 0)
        {
            end(Phase.CROSSED, EVENT_CROSSED, shields * Tuning.SHIELD_POINTS);
        }
    }

    /**
     * Prepares a step of the flight: the moth takes the move asked and shoots, and the waves come.
     *
     * @param motion The velocity of the moth.
     * @param moveX The horizontal move asked, in moth speeds.
     * @param moveY The vertical move asked, in moth speeds.
     * @param fire {@code true} while the fire is held.
     * @param seconds The time of the step, in seconds.
     */
    private void fly(Movable motion, double moveX, double moveY, boolean fire, double seconds)
    {
        motion.setVelocity(moveX * Tuning.MOTH_SPEED, moveY * Tuning.MOTH_SPEED);
        time += seconds;
        if (fire && !reload.isRunning())
        {
            shoot();
        }
        if (time < Tuning.FLIGHT_TIME)
        {
            waves.update(time / Tuning.FLIGHT_TIME, seconds);
        }
    }

    /**
     * Shoots the bullets of the weapon of the moth.
     */
    private void shoot()
    {
        final Transformable moth = sky.getPosition(sky.getMoth());
        final double x = moth.getX() + MUZZLE;
        final double y = moth.getY();
        if (weapon == Weapon.BOLT)
        {
            shootBolts(x, y);
        }
        else
        {
            for (int i = 0; i < weapon.getCount(power); i++)
            {
                sky.addBolt(x, y, weapon, weapon.getVelocityX(power, i), weapon.getVelocityY(power, i));
            }
        }
        reload.start(weapon.getReload(), false);
        events |= EVENT_SHOT;
    }

    /**
     * Shoots the bolts of the power of the moth: one, two side by side, or three spreading.
     *
     * @param x The horizontal place of the bolts, in meters.
     * @param y The vertical center of the bolts, in meters.
     */
    private void shootBolts(double x, double y)
    {
        if (power == 2)
        {
            bolt(x, y + Tuning.BOLT_GAP, 0.0);
            bolt(x, y - Tuning.BOLT_GAP, 0.0);
        }
        else
        {
            bolt(x, y, 0.0);
        }
        if (power == Tuning.MAX_POWER)
        {
            bolt(x, y, Tuning.BOLT_SPREAD);
            bolt(x, y, -Tuning.BOLT_SPREAD);
        }
    }

    /**
     * Shoots a bolt.
     *
     * @param x The horizontal place, in meters.
     * @param y The vertical center, in meters.
     * @param velocityY The vertical velocity, in meters per second.
     */
    private void bolt(double x, double y, double velocityY)
    {
        sky.addBolt(x, y, Weapon.BOLT, Tuning.BOLT_SPEED, velocityY);
    }

    /**
     * Keeps the moth inside the world while it is steered.
     */
    private void confine()
    {
        if (phase == Phase.READY || phase == Phase.FLYING)
        {
            final Transformable moth = sky.getPosition(sky.getMoth());
            final double x = Math.clamp(moth.getX(), Tuning.MARGIN, Tuning.WIDTH - Tuning.MARGIN);
            final double y = Math.clamp(moth.getY(), Tuning.MARGIN, Tuning.HEIGHT - Tuning.MARGIN);
            moth.setPosition(x, y);
        }
    }

    /**
     * Applies the contacts found by the collision of this step.
     */
    private void resolve()
    {
        final long moth = sky.getMoth();
        final CollisionSystem collision = sky.getCollision();
        for (int pair = 0; pair < collision.getPairCount() && phase == Phase.FLYING; pair++)
        {
            final long a = collision.getObjectA(pair);
            final long b = collision.getObjectB(pair);
            if (a == moth || b == moth)
            {
                touch(a == moth ? b : a);
            }
            else if (sky.getLayer(a) == Sky.FOE_LAYER)
            {
                strike(a, b);
            }
            else
            {
                strike(b, a);
            }
        }
    }

    /**
     * Applies the contact of the moth with an object: a spark is taken, a foe or an orb hurts and is spent.
     *
     * @param other The object.
     */
    private void touch(long other)
    {
        final int layer = sky.getLayer(other);
        if (layer == Sky.PICKUP_LAYER)
        {
            take(sky.getWeapon(other));
            sky.remove(other);
        }
        else if (layer == Sky.SPARK_LAYER)
        {
            sky.remove(other);
            events |= EVENT_SPARK;
            if (power < Tuning.MAX_POWER)
            {
                power++;
            }
            else
            {
                score += Tuning.SPARK_POINTS;
            }
        }
        else if (!safe.isRunning() && !(layer == Sky.FOE_LAYER && sky.getFoe(other).isDestroyed()))
        {
            if (layer == Sky.FOE_LAYER)
            {
                sky.getFoe(other).destroy();
                burst(other);
            }
            sky.remove(other);
            hurt();
        }
    }

    /**
     * Takes the weapon of a pickup: the moth shoots it from now on; taking the weapon it holds gives points instead.
     *
     * @param taken The weapon of the pickup.
     */
    private void take(Weapon taken)
    {
        events |= EVENT_PICKUP;
        if (taken == weapon)
        {
            score += Tuning.PICKUP_POINTS;
        }
        else
        {
            weapon = taken;
            reload.stop();
        }
    }

    /**
     * Takes a shield, a power and the weapon from the moth; without shield left, the flight is lost.
     */
    private void hurt()
    {
        shields--;
        power = Math.max(1, power - 1);
        weapon = Weapon.BOLT;
        safe.start(Tuning.SAFE_TIME, false);
        events |= EVENT_HURT;
        if (shields <= 0)
        {
            burst(sky.getMoth());
            end(Phase.LOST, EVENT_LOST, 0);
        }
    }

    /**
     * Applies the contact of a bolt with a foe: the bolt is spent, the foe hurt, and it bursts on its last bolt.
     *
     * @param id The foe.
     * @param bolt The bolt.
     */
    private void strike(long id, long bolt)
    {
        final Foe foe = sky.getFoe(id);
        if (!foe.isDestroyed())
        {
            if (hitCount < BURSTS)
            {
                final Transformable place = sky.getPosition(bolt);
                hitX[hitCount] = place.getX();
                hitY[hitCount] = place.getY();
                hitCount++;
            }
            sky.remove(bolt);
            foe.hit(sky.getWeapon(bolt).getDamage());
            events |= EVENT_HIT;
            if (foe.isDestroyed())
            {
                destroy(id, foe.getKind());
            }
        }
    }

    /**
     * Bursts a foe shot down: it scores, a rock breaks into two pebbles, every few foes one leaves a spark, and one
     * in a few drops the pickup of a weapon.
     *
     * @param id The foe.
     * @param kind Its kind.
     */
    private void destroy(long id, Kind kind)
    {
        final Transformable position = sky.getPosition(id);
        final double speed = sky.getMotion(id).getVelocityX() - BREAK_SPEED / 2.0;
        final double spin = sky.getFoe(id).getAngle() > 0.0 ? Tuning.SPIN : -Tuning.SPIN;
        burst(id);
        sky.remove(id);
        score += kind.getPoints();
        kills++;
        final boolean spark = kills % Tuning.SPARK_EVERY == 0;
        if (spark)
        {
            sky.addSpark(position.getX(), position.getY());
        }
        drop(position, spark);
        if (kind == Kind.ROCK)
        {
            sky.addFoe(Kind.PEBBLE, position.getX(), position.getY(), speed, BREAK_SPEED).setSpin(spin);
            sky.addFoe(Kind.PEBBLE, position.getX(), position.getY(), speed, -BREAK_SPEED).setSpin(-spin);
        }
    }

    /**
     * Drops the pickup of a weapon with the chance of the tuning, drawn from the generator of the drops: it is drawn
     * for every foe shot down, so that the drops depend on the seed and on the number of foes shot down only.
     *
     * @param position The place of the foe.
     * @param spark {@code true} if a spark was dropped at the same place: the pickup then leaves a little above it.
     */
    private void drop(Transformable position, boolean spark)
    {
        final boolean dropped = drops.nextInt(PERCENT) < Tuning.DROP_CHANCE;
        final Weapon found = FOUND[drops.nextInt(FOUND.length)];
        if (dropped)
        {
            final double y = spark ? position.getY() + Tuning.PICKUP_SIZE : position.getY();
            sky.addPickup(position.getX(), Math.clamp(y, Tuning.MARGIN, Tuning.HEIGHT - Tuning.MARGIN), found);
        }
    }

    /**
     * Tells the burst of an object to the scene, at its place and of its size.
     *
     * @param id The object.
     */
    private void burst(long id)
    {
        events |= EVENT_BURST;
        if (burstCount < BURSTS)
        {
            final Transformable position = sky.getPosition(id);
            burstX[burstCount] = position.getX();
            burstY[burstCount] = position.getY();
            burstSize[burstCount] = Math.max(1.0, position.getWidth() * 2.0);
            burstCount++;
        }
    }

    /**
     * Ends the flight.
     *
     * @param next The phase: crossed or lost.
     * @param event The event of the end.
     * @param bonus The points of the end.
     */
    private void end(Phase next, int event, int bonus)
    {
        phase = next;
        clock = Tuning.END_TIME;
        score += bonus;
        events |= event;
    }

    /**
     * Returns the objects of the current flight.
     *
     * @return The objects.
     */
    Sky getSky()
    {
        return sky;
    }

    /**
     * Returns the phase.
     *
     * @return The phase.
     */
    Phase getPhase()
    {
        return phase;
    }

    /**
     * Tells whether the flight is over, crossed or lost, and its end was shown long enough to leave it.
     *
     * @return {@code true} once a key may go back to the menu.
     */
    boolean isOver()
    {
        return (phase == Phase.CROSSED || phase == Phase.LOST) && clock <= 0.0;
    }

    /**
     * Returns the events of the last step.
     *
     * @return A combination of the event flags.
     */
    int getEvents()
    {
        return events;
    }

    /**
     * Returns the part of the flight done.
     *
     * @return From {@code 0} at the start to {@code 1} once the waves are over.
     */
    double getProgress()
    {
        return Math.min(1.0, time / Tuning.FLIGHT_TIME);
    }

    /**
     * Sets the time flown, for the tests.
     *
     * @param seconds The time, in seconds.
     */
    void setTime(double seconds)
    {
        time = seconds;
    }

    /**
     * Returns the shields at the start of the flight.
     *
     * @return The shields.
     */
    int getMaxShields()
    {
        return maxShields;
    }

    /**
     * Returns the shields left.
     *
     * @return The shields.
     */
    int getShields()
    {
        return shields;
    }

    /**
     * Returns the power of the moth.
     *
     * @return The bolts of a shot, from {@code 1} to {@value Tuning#MAX_POWER}.
     */
    int getPower()
    {
        return power;
    }

    /**
     * Returns the weapon of the moth.
     *
     * @return The weapon, the bolts until a pickup is taken or the moth is hurt.
     */
    Weapon getWeapon()
    {
        return weapon;
    }

    /**
     * Returns the time the moth stays safe from damage, just hit.
     *
     * @return The time left without damage, in seconds.
     */
    double getSafe()
    {
        return safe.getRemaining();
    }

    /**
     * Returns the score.
     *
     * @return The score.
     */
    int getScore()
    {
        return score;
    }

    /**
     * Returns the number of bolts that hit a foe in the last step.
     *
     * @return The hits, at most {@value #BURSTS}.
     */
    int getHitCount()
    {
        return hitCount;
    }

    /**
     * Returns the horizontal place of a hit of the last step.
     *
     * @param index The hit.
     * @return The place of the bolt when it hit, in meters.
     */
    double getHitX(int index)
    {
        return hitX[index];
    }

    /**
     * Returns the vertical place of a hit of the last step.
     *
     * @param index The hit.
     * @return The place of the bolt when it hit, in meters.
     */
    double getHitY(int index)
    {
        return hitY[index];
    }

    /**
     * Returns the number of bursts of the last step.
     *
     * @return The number, {@value #BURSTS} at most.
     */
    int getBurstCount()
    {
        return burstCount;
    }

    /**
     * Returns the horizontal center of a burst of the last step.
     *
     * @param index The burst.
     * @return The center, in meters.
     */
    double getBurstX(int index)
    {
        return burstX[index];
    }

    /**
     * Returns the vertical center of a burst of the last step.
     *
     * @param index The burst.
     * @return The center, in meters.
     */
    double getBurstY(int index)
    {
        return burstY[index];
    }

    /**
     * Returns the size of a burst of the last step.
     *
     * @param index The burst.
     * @return The size, in meters.
     */
    double getBurstSize(int index)
    {
        return burstSize[index];
    }
}
