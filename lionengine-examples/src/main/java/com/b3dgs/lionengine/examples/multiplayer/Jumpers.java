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

import com.b3dgs.lionengine.ecs.TraitStorage;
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
import com.b3dgs.lionengine.multiplayer.StandardCodecs;

/**
 * The rules of {@link PlatformerExample} shared by every program: the schema of the jumpers, four standard traits with
 * their standard codecs and a predicted object type, the input actions and the bindings of a player's devices
 * (REQ-MP-005, REQ-MP-013, ADR-0130).
 */
final class Jumpers
{
    /** The object type of the jumpers, predicted. */
    static final String TYPE = "demo:jumper";
    /** Jump, a digital action. */
    static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Running, an analog action. */
    static final Action RUN = new Action(1, "run", ActionKind.ANALOG);
    /** No excluded objects: the server simulates every jumper. */
    static final TraitStorage<?>[] NONE = new TraitStorage<?>[0];

    /** The input action layout of the schema. */
    private static final List<Action> ACTIONS = List.of(JUMP, RUN);
    /** The factory of the jumpers: the traits come from the server game code and the snapshots. */
    private static final ReplicatedTypeFactory NO_TRAIT = (objectId, ownerId) ->
    {
        // The server game code gives a jumper its traits; the snapshots bring them to the clients.
    };

    /**
     * Builds the schema of one side: the four standard traits of a jumper, its predicted type and the input actions.
     *
     * @return The schema.
     */
    static ReplicationSchema schema()
    {
        return new ReplicationSchemaBuilder().addTrait(StandardCodecs.TRANSFORMABLE)
                                             .addTrait(StandardCodecs.MOVABLE)
                                             .addTrait(StandardCodecs.GRAVITY)
                                             .addTrait(StandardCodecs.JUMPABLE)
                                             .addPredictedObjectType(TYPE, NO_TRAIT)
                                             .setActions(ACTIONS)
                                             .build();
    }

    /**
     * Creates the bindings of a player's devices: the space bar jumps, the left stick runs.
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
     * Plays a player's devices for one step and advances them.
     *
     * @param devices The devices.
     * @param stick The left stick.
     * @param jump {@code true} to hold the space bar down, {@code false} to have it up.
     */
    static void play(InputState devices, double stick, boolean jump)
    {
        if (jump)
        {
            devices.press(Key.SPACE);
        }
        else
        {
            devices.release(Key.SPACE);
        }
        devices.setAxis(GamepadAxis.LEFT_X, stick);
        devices.advance();
    }

    /**
     * Private constructor.
     */
    private Jumpers()
    {
        throw new UnsupportedOperationException();
    }
}
