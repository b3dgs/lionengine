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
package com.b3dgs.lionengine.showcase.meadow;

import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Moves the monsters. Slot {@value #SLOT}, between the jump (1000) and the gravity (2000), as the patrol recipe of the
 * game development guide.
 *
 * <p>
 * A walker turns back when a wall stopped it at the previous step (the collision zeroed its speed), and also
 * when no ground is under its feet one tile ahead, so that it never walks off a ledge or into the water; the gravity,
 * the movement and the collision of the standard traits do the rest. A monster is removed once it fell out of the
 * level. A bee flies left and right around its
 * spawn, bobbing; a bat flies up and down. A defeated monster is left to its fall or its squash.
 * </p>
 */
final class MonsterSystem implements GameSystem
{
    /** Slot of the system. */
    static final int SLOT = 1500;

    /** Frequency of the bob of a bee, in radians per second. */
    private static final double BOB_PULSE = 5.0;
    /** Height under which a monster fell out of the level, in meters. */
    private static final double LOST = -3.0;
    /** Distance under the feet where a walker looks for ground, in meters. */
    private static final double LOOK = 0.1;
    /** Distance ahead of its body a walker looks for ground under its feet, one tile. */
    private static final double LEDGE = 1.0;

    /** The objects. */
    private final Actors actors;
    /** The level, for the ground ahead of the hedgehogs. */
    private final Level level;

    /**
     * Creates the system.
     *
     * @param actors The objects.
     * @param level The level.
     */
    MonsterSystem(Actors actors, Level level)
    {
        this.actors = actors;
        this.level = level;
    }

    @Override
    public void update(double stepSeconds)
    {
        final Query query = actors.getMonsterQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            final Monster monster = actors.getMonsters().get(id);
            final Transformable transformable = actors.getTransformables().get(id);
            if (transformable.getY() < LOST)
            {
                actors.getWorld().remove(id);
            }
            else if (!monster.isDefeated())
            {
                final Movable movable = actors.getMovables().get(id);
                if (monster.getKind().isWalker())
                {
                    walk(monster, transformable, movable, actors.getJumpables().get(id));
                }
                else
                {
                    fly(monster, transformable, movable, stepSeconds);
                }
            }
        }
    }

    /**
     * Moves a walker.
     *
     * @param monster The monster.
     * @param transformable Its position.
     * @param movable Its velocity.
     * @param jumpable Its ground contact.
     */
    private void walk(Monster monster, Transformable transformable, Movable movable, Jumpable jumpable)
    {
        final boolean blocked = Double.compare(movable.getVelocityX(), 0.0) == 0;
        final boolean ledge = jumpable.isGrounded() && !hasGround(transformable, monster);
        if (blocked || ledge)
        {
            monster.turn();
        }
        movable.setVelocity(monster.getDirection() * monster.getKind().getSpeed(), movable.getVelocityY());
    }

    /**
     * Tells whether there is ground just ahead of the feet of a walker. A walker on the slope of a hill also takes the
     * ground one row lower ahead, where the hill comes down to (ADR-0268): it walks down a hill without turning.
     *
     * @param transformable Its position.
     * @param monster The monster.
     * @return {@code true} if a solid tile, a plank or a slope is ahead, under its feet.
     */
    private boolean hasGround(Transformable transformable, Monster monster)
    {
        final double ahead = transformable.getX() + monster.getDirection() * (transformable.getWidth() / 2.0 + LEDGE);
        final int x = (int) Math.floor(ahead);
        final int y = (int) Math.floor(transformable.getY() - transformable.getHeight() / 2.0 - LOOK);
        final boolean hill = level.isSlope((int) Math.floor(transformable.getX()), y);
        return level.isGround(x, y) || hill && level.isGround(x, y - 1);
    }

    /**
     * Moves a flyer around its spawn.
     *
     * @param monster The monster.
     * @param transformable Its position.
     * @param movable Its velocity.
     * @param seconds The time of the step, in seconds.
     */
    private static void fly(Monster monster, Transformable transformable, Movable movable, double seconds)
    {
        final boolean bee = monster.getKind() == Kind.BEE;
        final double position = bee ? transformable.getX() : transformable.getY();
        final double origin = bee ? monster.getOriginX() : monster.getOriginY();
        final double range = bee ? Tuning.BEE_RANGE : Tuning.BAT_RANGE;
        final boolean far = monster.getDirection() > 0 ? position > origin + range : position < origin - range;
        final boolean stopped = bee && Double.compare(movable.getVelocityX(), 0.0) == 0;
        if (far || stopped)
        {
            monster.turn();
        }
        final double speed = monster.getDirection() * monster.getKind().getSpeed();
        if (bee)
        {
            final double bob = Tuning.BEE_BOB * BOB_PULSE * Math.cos(monster.advance(seconds) * BOB_PULSE);
            movable.setVelocity(speed, bob);
        }
        else
        {
            movable.setVelocity(0.0, speed);
        }
    }
}
