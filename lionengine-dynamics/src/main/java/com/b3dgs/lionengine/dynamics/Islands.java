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
package com.b3dgs.lionengine.dynamics;

/**
 * The islands of a step and their sleep (REQ-DYN-003, ADR-0221, ADR-0233).
 *
 * <p>
 * An island is a set of dynamic bodies linked by their contacts and their joints: the contacts without a trigger and
 * the joints between two dynamic bodies. Static and kinematic bodies, tiles and triggers never join two islands.
 * {@link #link(Bodies, ContactSet, Joints, DynamicsSettings)} builds them by union in ascending contact key, then in
 * joint creation order, each island named by its body of lowest index, wakes every island that has an awake body (a
 * contact or a joint with an awake body wakes a sleeping one) and every dynamic body touching or jointed to a moving
 * kinematic body, then marks the contacts the step solves: those without a trigger that have an awake dynamic body.
 * {@link #sleep(Bodies, ContactSet, Joints, DynamicsSettings, double)} counts the time each awake dynamic body stays
 * under the sleep speeds, and puts to sleep every island whose bodies all stayed still for the sleep time and that
 * touches no moving kinematic body, by a contact or a joint. Allocates nothing (ADR-0239).
 * </p>
 */
final class Islands
{
    /**
     * Builds the islands, wakes them and marks the solved contacts.
     *
     * @param bodies The bodies, their awake flags set.
     * @param contacts The contacts of the step.
     * @param joints The joints, bound to the bodies of the step.
     * @param settings The settings.
     */
    static void link(Bodies bodies, ContactSet contacts, Joints joints, DynamicsSettings settings)
    {
        final boolean enabled = settings.isSleepEnabled();
        for (int i = 0; i < bodies.count; i++)
        {
            bodies.island[i] = i;
            bodies.islandAwake[i] = false;
            if (!enabled)
            {
                bodies.wake(i);
            }
        }
        for (int c = 0; c < contacts.count; c++)
        {
            if (!contacts.isTrigger(c) && contacts.indexB[c] != ContactSet.TILE)
            {
                link(bodies, contacts.indexA[c], contacts.indexB[c]);
            }
        }
        for (int j = 0; j < joints.getCount(); j++)
        {
            final Joint joint = joints.get(j);
            if (joint.isBound())
            {
                link(bodies, joint.indexA, joint.indexB);
            }
        }
        wakeIslands(bodies);
        markSolved(bodies, contacts);
    }

    /**
     * Marks the contacts without a trigger: solved when one of their dynamic bodies is awake, resting otherwise.
     *
     * @param bodies The bodies, their islands woken.
     * @param contacts The contacts of the step.
     */
    private static void markSolved(Bodies bodies, ContactSet contacts)
    {
        for (int c = 0; c < contacts.count; c++)
        {
            final int b = contacts.indexB[c];
            final boolean awakeB = b != ContactSet.TILE && isAwakeDynamic(bodies, b);
            if (!contacts.isTrigger(c))
            {
                final boolean awake = isAwakeDynamic(bodies, contacts.indexA[c]) || awakeB;
                contacts.state[c] = awake ? ContactSet.SOLVED : ContactSet.RESTING;
            }
        }
    }

    /**
     * Wakes every island that has an awake dynamic body.
     *
     * @param bodies The bodies, their islands linked.
     */
    private static void wakeIslands(Bodies bodies)
    {
        for (int i = 0; i < bodies.count; i++)
        {
            if (bodies.awake[i] && bodies.isDynamic(i))
            {
                bodies.islandAwake[find(bodies.island, i)] = true;
            }
        }
        for (int i = 0; i < bodies.count; i++)
        {
            if (bodies.isDynamic(i) && bodies.islandAwake[find(bodies.island, i)])
            {
                bodies.wake(i);
            }
        }
    }

    /**
     * Counts the time each awake dynamic body stays still and puts the still islands to sleep: their velocities set to
     * {@code 0}, their traits asleep.
     *
     * @param bodies The bodies, their velocities solved.
     * @param contacts The contacts of the step, linked by {@link #link(Bodies, ContactSet, Joints, DynamicsSettings)}.
     * @param joints The joints, bound to the bodies of the step.
     * @param settings The settings.
     * @param step The step, in seconds.
     */
    static void sleep(Bodies bodies, ContactSet contacts, Joints joints, DynamicsSettings settings, double step)
    {
        countStill(bodies, settings, step);
        for (int c = 0; c < contacts.count; c++)
        {
            if (!contacts.isTrigger(c) && contacts.indexB[c] != ContactSet.TILE)
            {
                keepAwake(bodies, contacts.indexA[c], contacts.indexB[c]);
            }
        }
        for (int j = 0; j < joints.getCount(); j++)
        {
            final Joint joint = joints.get(j);
            if (joint.isBound())
            {
                keepAwake(bodies, joint.indexA, joint.indexB);
            }
        }
        for (int i = 0; i < bodies.count; i++)
        {
            if (isAwakeDynamic(bodies, i) && bodies.islandTime[find(bodies.island, i)] >= settings.getSleepTime())
            {
                bodies.velocityX[i] = 0.0;
                bodies.velocityY[i] = 0.0;
                bodies.spin[i] = 0.0;
                bodies.traits[i].setSleeping(true);
            }
        }
    }

    /**
     * Counts the time each awake dynamic body stays under the sleep speeds, and keeps the least one of each island.
     *
     * @param bodies The bodies, their velocities solved.
     * @param settings The settings.
     * @param step The step, in seconds.
     */
    private static void countStill(Bodies bodies, DynamicsSettings settings, double step)
    {
        final boolean enabled = settings.isSleepEnabled();
        final double speed = settings.getSleepSpeed();
        final double spin = Radians.fromDegrees(settings.getSleepSpin());
        for (int i = 0; i < bodies.count; i++)
        {
            bodies.islandTime[i] = Double.POSITIVE_INFINITY;
        }
        for (int i = 0; i < bodies.count; i++)
        {
            if (isAwakeDynamic(bodies, i))
            {
                final boolean still = enabled && isStill(bodies, i, speed, spin);
                final double time = still ? bodies.traits[i].motion.sleepTime + step : 0.0;
                bodies.traits[i].motion.sleepTime = time;
                final int root = find(bodies.island, i);
                bodies.islandTime[root] = Math.min(bodies.islandTime[root], time);
            }
        }
    }

    /**
     * Returns the island of a body, halving the paths on the way.
     *
     * @param parent The parents of the union.
     * @param i The body index.
     * @return The index naming its island.
     */
    static int find(int[] parent, int i)
    {
        int root = i;
        while (parent[root] != root)
        {
            parent[root] = parent[parent[root]];
            root = parent[root];
        }
        return root;
    }

    /**
     * Links the bodies of a contact or a joint: two dynamic bodies join their islands, a dynamic body touching a moving
     * kinematic body wakes.
     *
     * @param bodies The bodies.
     * @param a The body index of {@code A}.
     * @param b The body index of {@code B}.
     */
    private static void link(Bodies bodies, int a, int b)
    {
        final boolean dynamicA = bodies.isDynamic(a);
        final boolean dynamicB = bodies.isDynamic(b);
        if (dynamicA && dynamicB)
        {
            final int rootA = find(bodies.island, a);
            final int rootB = find(bodies.island, b);
            bodies.island[Math.max(rootA, rootB)] = Math.min(rootA, rootB);
        }
        else if (dynamicA && bodies.awake[b])
        {
            bodies.wake(a);
        }
        else if (dynamicB && bodies.awake[a])
        {
            bodies.wake(b);
        }
    }

    /**
     * Keeps awake the island of a dynamic body touching, or jointed to, a moving kinematic body.
     *
     * @param bodies The bodies.
     * @param a The body index of {@code A}.
     * @param b The body index of {@code B}.
     */
    private static void keepAwake(Bodies bodies, int a, int b)
    {
        final boolean kinematicA = !bodies.isDynamic(a) && bodies.awake[a];
        final boolean kinematicB = !bodies.isDynamic(b) && bodies.awake[b];
        if (kinematicA && bodies.isDynamic(b))
        {
            bodies.islandTime[find(bodies.island, b)] = 0.0;
        }
        else if (kinematicB && bodies.isDynamic(a))
        {
            bodies.islandTime[find(bodies.island, a)] = 0.0;
        }
    }

    /**
     * Tells whether a body is dynamic and awake.
     *
     * @param bodies The bodies.
     * @param i The body index.
     * @return {@code true} for an awake dynamic body.
     */
    private static boolean isAwakeDynamic(Bodies bodies, int i)
    {
        return bodies.awake[i] && bodies.isDynamic(i);
    }

    /**
     * Tells whether a body moves under the sleep speeds.
     *
     * @param bodies The bodies.
     * @param i The body index.
     * @param speed The linear speed, in meters per second.
     * @param spin The angular speed, in radians per second.
     * @return {@code true} if both its speeds are under the limits.
     */
    private static boolean isStill(Bodies bodies, int i, double speed, double spin)
    {
        final double vx = bodies.velocityX[i];
        final double vy = bodies.velocityY[i];
        return vx * vx + vy * vy < speed * speed && Math.abs(bodies.spin[i]) < spin;
    }

    /**
     * No instance.
     */
    private Islands()
    {
        throw new UnsupportedOperationException();
    }
}
