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
 * The game code of {@link PredictionExample}: moves a sprinter from an {@link InputState}, the same code on the
 * server and on the client that predicts it; and the schema of the sprinters, a predicted object type (REQ-MP-005,
 * REQ-MP-011, ADR-0127).
 */
final class Sprinter
{
    /** The object type of the sprinters, predicted. */
    static final String TYPE = "demo:sprinter";
    /** Jump, a digital action. */
    static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Running, an analog action. */
    static final Action RUN = new Action(1, "run", ActionKind.ANALOG);
    /** The input action layout of the schema. */
    static final List<Action> ACTIONS = List.of(JUMP, RUN);
    /** Speed at full stick, in meters per second. */
    static final double SPEED = 6.0;
    /** Height of a jump, in meters. */
    static final double JUMP_HEIGHT = 0.5;

    /**
     * Builds the schema of one side: the position of a sprinter, its predicted object type and the input actions.
     *
     * @param factory The factory of the sprinters on this side.
     * @return The schema.
     */
    static ReplicationSchema schema(ReplicatedTypeFactory factory)
    {
        return new ReplicationSchemaBuilder().addTrait(BallTraits.POSITION)
                                             .addPredictedObjectType(TYPE, factory)
                                             .setActions(ACTIONS)
                                             .build();
    }

    /**
     * Creates the bindings of the player's devices: the space bar jumps, the left stick runs.
     *
     * @return The bindings.
     */
    static Bindings bindings()
    {
        return new BindingsBuilder().bind(JUMP, Key.SPACE)
                                    .bind(RUN, GamepadAxis.LEFT_X, 1, Bindings.DEFAULT_DEAD_ZONE)
                                    .build();
    }

    /**
     * Moves a sprinter for one tick: it runs with the stick and steps up at each jump.
     *
     * @param input The input of the tick: the input of its player on the server, the client world's input on the
     *            client.
     * @param position The position of the sprinter.
     * @param stepSeconds The step duration, in seconds.
     * @return {@code true} if it jumped in this tick, when a game plays the jump sound.
     */
    static boolean move(InputState input, Transformable position, double stepSeconds)
    {
        final boolean jumped = input.wasPressed(JUMP);
        double y = position.getY();
        if (jumped)
        {
            y += JUMP_HEIGHT;
        }
        position.setPosition(position.getX() + input.getValue(RUN) * SPEED * stepSeconds, y);
        return jumped;
    }

    /**
     * Private constructor.
     */
    private Sprinter()
    {
        throw new UnsupportedOperationException();
    }
}
