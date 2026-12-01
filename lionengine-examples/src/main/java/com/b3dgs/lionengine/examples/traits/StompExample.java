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
package com.b3dgs.lionengine.examples.traits;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionListener;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.ContactSide;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A stomp told from a hit by the side of a contact (REQ-STD-013, ADR-0030, ADR-0135).
 *
 * <p>
 * A guard of one meter stands at the origin. A falling hero comes down onto it from above, a walking hero runs into it
 * from its left. A {@link CollisionListener} receives each start of contact and asks {@link ContactSide} from which
 * side the hero met the guard, from their boxes at the previous step: {@code ABOVE} is a stomp, {@code LEFT} a hit.
 * Object versus object stays detection only: the listener decides. Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class StompExample
{
    /** Tolerance of the stomp, in meters: a little forgiving. */
    public static final double TOLERANCE = 0.1;

    /** Step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Speed of the heroes, in meters per second. */
    private static final double SPEED = 3.0;
    /** Distance of the heroes from the guard at the start, in meters. */
    private static final double DISTANCE = 3.0;
    /** Most steps played: one second. */
    private static final int STEPS = 60;

    /**
     * Private constructor.
     */
    private StompExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the example.
     *
     * @return The side of the falling hero, then of the walking one.
     */
    public static ContactSide[] run()
    {
        final World world = new World();
        final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
        final TraitStorage<Movable> movables = world.register(Movable.TYPE);
        final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        final CollisionSystem collision = new CollisionSystem(world, transformables, collidables);
        world.addSystem(collision, CollisionSystem.SLOT);
        final double[][] starts =
        {
            {
                0.0, 0.0, 0.0, 0.0
            },
            {
                0.0, DISTANCE, 0.0, -SPEED
            },
            {
                -DISTANCE, 0.0, SPEED, 0.0
            }
        };
        final int velocityY = 3;
        final long[] ids = new long[starts.length];
        for (int i = 0; i < starts.length; i++)
        {
            ids[i] = world.create();
            final Transformable transformable = transformables.add(ids[i]);
            transformable.setPosition(starts[i][0], starts[i][1]);
            transformable.setPreviousPosition(starts[i][0], starts[i][1]);
            movables.add(ids[i]).setVelocity(starts[i][2], starts[i][velocityY]);
            collidables.add(ids[i]).setSize(1.0, 1.0);
        }
        final long guard = ids[0];
        final long faller = ids[1];
        final ContactSide[] sides = new ContactSide[2];
        collision.addListener(new CollisionListener()
        {
            @Override
            public void onEnter(long objectA, long objectB)
            {
                final long hero = objectA == guard ? objectB : objectA;
                final ContactSide side = ContactSide.of(transformables.get(hero),
                                                        collidables.get(hero),
                                                        transformables.get(guard),
                                                        collidables.get(guard),
                                                        TOLERANCE);
                sides[hero == faller ? 0 : 1] = side;
            }
        });
        world.flush();
        for (int step = 0; step < STEPS && (sides[0] == null || sides[1] == null); step++)
        {
            world.update(STEP);
        }
        return sides;
    }
}
