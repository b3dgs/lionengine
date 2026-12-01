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
package com.b3dgs.lionengine.examples.multiplayer;

import java.util.List;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.multiplayer.ReplicatedTypeFactory;
import com.b3dgs.lionengine.multiplayer.ReplicationSchema;
import com.b3dgs.lionengine.multiplayer.ReplicationSchemaBuilder;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The game code of {@link NetworkInputExample}: steers a car from an {@link InputState} and counts its jumps, the same
 * code in a local game and in a networked one; and the schema of the cars with their input actions (REQ-MP-005,
 * REQ-MP-009, ADR-0117).
 */
final class Driver
{
    /** The object type of the cars. */
    static final String CAR = "demo:car";
    /** Jump, a digital action. */
    static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Steering, an analog action. */
    static final Action STEER = new Action(1, "steer", ActionKind.ANALOG);
    /** The input action layout of the schema. */
    static final List<Action> ACTIONS = List.of(JUMP, STEER);
    /** Speed at full steering, in meters per second. */
    static final double SPEED = 4.0;

    /**
     * Builds the schema of one side: the position of a car, its object type and the input actions.
     *
     * @param factory The factory of the cars on this side.
     * @return The schema.
     */
    static ReplicationSchema schema(ReplicatedTypeFactory factory)
    {
        return new ReplicationSchemaBuilder().addTrait(BallTraits.POSITION)
                                             .addObjectType(CAR, factory)
                                             .setActions(ACTIONS)
                                             .build();
    }

    /**
     * Creates the bindings of the player's devices: the space bar jumps, the left stick steers.
     *
     * @return The bindings.
     */
    static Bindings bindings()
    {
        return new BindingsBuilder().bind(JUMP, Key.SPACE)
                                    .bind(STEER, GamepadAxis.LEFT_X, 1, Bindings.DEFAULT_DEAD_ZONE)
                                    .build();
    }

    /** The jumps. */
    private int jumps;

    /**
     * Creates a driver.
     */
    Driver()
    {
        super();
    }

    /**
     * Drives a car for one step.
     *
     * @param input The input of the step: the device state in a local game, the input of the player on the server.
     * @param position The position of the car.
     * @param stepSeconds The step duration, in seconds.
     */
    void drive(InputState input, Transformable position, double stepSeconds)
    {
        if (input.wasPressed(JUMP))
        {
            jumps++;
        }
        position.setPosition(position.getX() + input.getValue(STEER) * SPEED * stepSeconds, position.getY());
    }

    /**
     * Returns the jumps.
     *
     * @return The count.
     */
    int getJumps()
    {
        return jumps;
    }
}
