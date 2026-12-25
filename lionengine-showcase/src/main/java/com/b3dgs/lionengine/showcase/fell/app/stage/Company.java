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
package com.b3dgs.lionengine.showcase.fell.app.stage;

/**
 * A company of the far battle: some men who move and fight as one.
 */
final class Company
{
    /** Pace of the march, in meters per second. */
    private static final double PACE = 1.6;
    /** Pace of a charge and of a flight, in meters per second. */
    private static final double RUN = 3.4;
    /** Way under which a company does not bother to move, in meters. */
    private static final double SLACK = 0.3;

    /** The way it looks: {@code 1} to the right, {@code -1} to the left. */
    private final int look;
    /** Its picture among those of its row. */
    private final int kind;
    /** Its place, in meters. */
    private double x;
    /** Its velocity, in meters per second. */
    private double velocity;
    /** Whether it goes to its place. */
    private boolean moving;
    /** Whether it runs. */
    private boolean running;
    /** What it does. */
    private Pose pose = Pose.STAND;

    /**
     * Creates a company.
     *
     * @param look The way it looks: {@code 1} to the right, {@code -1} to the left.
     * @param kind Its picture among those of its row.
     */
    Company(int look, int kind)
    {
        super();

        this.look = look;
        this.kind = kind;
    }

    /**
     * Puts the company at a place.
     *
     * @param place The place, in meters.
     */
    void start(double place)
    {
        x = place;
        velocity = 0.0;
        moving = false;
        running = false;
        pose = Pose.STAND;
    }

    /**
     * Makes the company run to its place, until it is there.
     */
    void run()
    {
        running = true;
        moving = true;
    }

    /**
     * Goes to a place, then does something there.
     *
     * @param step The step, in seconds.
     * @param place The place, in meters.
     * @param there What it does there.
     */
    void update(double step, double place, Pose there)
    {
        final double way = place - x;
        moving = Math.abs(way) > SLACK || moving && Math.abs(way) > 0.0;
        if (moving)
        {
            final double pace = running ? RUN : PACE;
            velocity = Math.clamp(way / step, -pace, pace);
            x = Math.abs(way) <= pace * step ? place : x + velocity * step;
            pose = there == Pose.FIGHT && Math.abs(way) < SLACK ? there : Pose.MARCH;
        }
        else
        {
            velocity = 0.0;
            running = false;
            pose = there;
        }
    }

    /**
     * Tells whether the company is at its place.
     *
     * @return {@code true} once it stopped.
     */
    boolean isThere()
    {
        return !moving;
    }

    /**
     * Tells whether the company shows its back to the enemy.
     *
     * @return {@code true} while it flees.
     */
    boolean isFleeing()
    {
        return running && velocity * look < 0.0;
    }

    /**
     * Returns the place of the company.
     *
     * @param lag The time since the last step, in seconds, {@code 0} or negative.
     * @return The place, in meters.
     */
    double getX(double lag)
    {
        return x + velocity * lag;
    }

    /**
     * Returns its picture.
     *
     * @return The number among those of its row.
     */
    int getKind()
    {
        return kind;
    }

    /**
     * Returns what it does.
     *
     * @return The pose.
     */
    Pose getPose()
    {
        return pose;
    }
}
