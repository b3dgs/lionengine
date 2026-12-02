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

import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Steers the foes. Slot {@value #SLOT}, before the standard movement (3000), which applies the velocities set here.
 *
 * <p>
 * A stone keeps the drift it was given and bounces off the top and the bottom of the world. A drone flies left and
 * weaves: its vertical velocity follows the cosine of its age, so its height follows the sine around the line it
 * started on at age {@code 0}. A wasp flies in, stops and hovers, shoots an orb at the moth each time its wait is over,
 * then flies on to the left. A foe that left the world by the left is removed.
 * </p>
 */
final class FoeSystem implements GameSystem
{
    /** Slot of the system. */
    static final int SLOT = 1500;

    /** Part of the weave of a drone a hovering wasp bobs. */
    private static final double BOB = 0.4;
    /** Speed of a wasp flying on, in wasp speeds. */
    private static final double LEAVE = 1.5;
    /** Shortest distance to aim along, in meters. */
    private static final double NEAR = 0.01;

    /** The objects. */
    private final Sky sky;

    /**
     * Creates the system.
     *
     * @param sky The objects.
     */
    FoeSystem(Sky sky)
    {
        this.sky = sky;
    }

    @Override
    public void update(double stepSeconds)
    {
        final Query query = sky.getFoeQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            final Foe foe = sky.getFoe(id);
            final Transformable position = sky.getPosition(id);
            foe.tick(stepSeconds);
            if (position.getX() < Tuning.GONE_X)
            {
                sky.remove(id);
            }
            else if (foe.getKind().isStone())
            {
                drift(position, sky.getMotion(id));
            }
            else
            {
                fly(foe, position, sky.getMotion(id));
            }
        }
    }

    /**
     * Keeps a stone inside the world from top to bottom: it bounces back.
     *
     * @param position Its position.
     * @param motion Its velocity.
     */
    private static void drift(Transformable position, Movable motion)
    {
        final double half = position.getHeight() / 2.0;
        final boolean low = position.getY() < half && motion.getVelocityY() < 0.0;
        final boolean high = position.getY() > Tuning.HEIGHT - half && motion.getVelocityY() > 0.0;
        if (low || high)
        {
            motion.setVelocity(motion.getVelocityX(), -motion.getVelocityY());
        }
    }

    /**
     * Steers a drone or a wasp around its line.
     *
     * @param foe The foe.
     * @param position Its position.
     * @param motion Its velocity.
     */
    private void fly(Foe foe, Transformable position, Movable motion)
    {
        final double weave = Tuning.WEAVE * Tuning.WEAVE_PULSE * Math.cos(foe.getAge() * Tuning.WEAVE_PULSE);
        if (foe.getKind() == Kind.DRONE)
        {
            motion.setVelocity(-Tuning.DRONE_SPEED, weave);
        }
        else if (foe.getAge() > Tuning.WASP_STAY)
        {
            motion.setVelocity(-Tuning.WASP_SPEED * LEAVE, 0.0);
        }
        else if (position.getX() > Tuning.WASP_HOVER_X)
        {
            motion.setVelocity(-Tuning.WASP_SPEED, 0.0);
        }
        else
        {
            motion.setVelocity(0.0, weave * BOB);
            if (foe.shoot())
            {
                shoot(position);
            }
        }
    }

    /**
     * Shoots an orb from a wasp at the moth.
     *
     * @param from The position of the wasp.
     */
    private void shoot(Transformable from)
    {
        final Transformable moth = sky.getPosition(sky.getMoth());
        final double dx = moth.getX() - from.getX();
        final double dy = moth.getY() - from.getY();
        final double distance = Math.max(NEAR, Math.sqrt(dx * dx + dy * dy));
        sky.addOrb(from.getX(), from.getY(), dx / distance * Tuning.ORB_SPEED, dy / distance * Tuning.ORB_SPEED);
    }
}
