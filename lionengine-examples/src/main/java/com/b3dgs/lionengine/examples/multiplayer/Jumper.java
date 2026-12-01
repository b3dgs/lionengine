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

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.multiplayer.ClientWorld;
import com.b3dgs.lionengine.multiplayer.Replicated;
import com.b3dgs.lionengine.multiplayer.ReplicatedTrait;
import com.b3dgs.lionengine.multiplayer.ServerWorld;
import com.b3dgs.lionengine.multiplayer.StandardCodecs;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.GravitySystem;
import com.b3dgs.lionengine.traits.JumpSystem;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The game code of {@link PlatformerExample}, the same in every world: jumpers made of standard traits replicated with
 * the standard codecs ({@link Jumpers#schema()}), run by the standard systems and by two game systems, the controls
 * and the ground (REQ-MP-011, REQ-MP-013, REQ-STD-011, ADR-0130).
 *
 * <p>
 * The controls set the horizontal velocity of each jumper from the stick of its player and the jump held from its
 * jump button, before {@link JumpSystem}; the ground, after {@link MovementSystem}, stops a jumper falling below
 * {@code 0} and tells {@link JumpSystem} it stands. On the server the input of a jumper is the input of its owner
 * ({@code ServerWorld.inputOf}); on a client, the proxies are excluded from every system, so that only the jumper of
 * the local player, predicted, runs, with the client world's input.
 * </p>
 */
final class Jumper
{
    /** Speed at full stick, in meters per second. */
    static final double SPEED = 4.0;
    /** Upward velocity of a jump, in meters per second. */
    static final double IMPULSE = 7.0;
    /** Gravity, in meters per second squared. */
    static final double GRAVITY = -20.0;

    /** The slot of the controls, before the jumps. */
    private static final int CONTROL_SLOT = JumpSystem.SLOT - 1;
    /** The slot of the ground, after the movement. */
    private static final int GROUND_SLOT = MovementSystem.SLOT + 1;

    /**
     * Sets up the game code of the server world.
     *
     * @param replica The server world.
     * @param world Its world.
     * @return The game code.
     */
    static Jumper onServer(ServerWorld replica, World world)
    {
        return new Jumper(world, replica::register, replica.getReplicated(), Jumpers.NONE, replica::inputOf);
    }

    /**
     * Sets up the game code of a client world: the player's devices as its input source, the proxies excluded.
     *
     * @param replica The client world.
     * @param world Its world.
     * @param devices The player's devices.
     * @return The game code.
     */
    static Jumper onClient(ClientWorld replica, World world, InputState devices)
    {
        replica.setInputSource(devices);
        final TraitStorage<?>[] proxies =
        {
            replica.getProxies()
        };
        return new Jumper(world, replica::register, replica.getReplicated(), proxies, ownerId -> replica.getInput());
    }

    /** The positions. */
    private final TraitStorage<Transformable> transforms;
    /** The velocities. */
    private final TraitStorage<Movable> moves;
    /** The gravities. */
    private final TraitStorage<Gravity> gravities;
    /** The jumps. */
    private final TraitStorage<Jumpable> jumps;
    /** The replication traits. */
    private final TraitStorage<Replicated> replicated;
    /** The jumpers this world simulates. */
    private final Query jumpers;
    /** The input of each owner. */
    private final Inputs inputs;

    /**
     * Registers the traits of the jumpers and adds the systems to a world.
     *
     * @param world The world.
     * @param registrar The registration of the replicated traits: the server or client world's {@code register}.
     * @param replicated The replication traits.
     * @param excluded The objects no system runs: none on the server, the proxies on a client.
     * @param inputs The input of each owner.
     */
    private Jumper(World world,
           Registrar registrar,
           TraitStorage<Replicated> replicated,
           TraitStorage<?>[] excluded,
           Inputs inputs)
    {
        this.replicated = replicated;
        this.inputs = inputs;
        transforms = registrar.register(StandardCodecs.TRANSFORMABLE);
        moves = registrar.register(StandardCodecs.MOVABLE);
        gravities = registrar.register(StandardCodecs.GRAVITY);
        jumps = registrar.register(StandardCodecs.JUMPABLE);
        jumpers = world.createQuery(new TraitStorage<?>[]
        {
            replicated, transforms, moves, jumps
        }, excluded);
        world.addSystem(new TransformCaptureSystem(world, transforms, excluded), TransformCaptureSystem.SLOT);
        world.addSystem(this::control, CONTROL_SLOT);
        world.addSystem(new JumpSystem(world, moves, jumps, excluded), JumpSystem.SLOT);
        world.addSystem(new GravitySystem(world, moves, gravities, excluded), GravitySystem.SLOT);
        world.addSystem(new MovementSystem(world, transforms, moves, excluded), MovementSystem.SLOT);
        world.addSystem(this::ground, GROUND_SLOT);
    }

    /**
     * Gives a new jumper of the server its traits: standing at a position.
     *
     * @param objectId The jumper, pending.
     * @param x The horizontal position, in meters.
     */
    void spawn(long objectId, double x)
    {
        final Transformable transform = transforms.add(objectId);
        transform.setPosition(x, 0.0);
        transform.setPreviousPosition(x, 0.0);
        transform.setSize(1.0, 2.0);
        moves.add(objectId);
        gravities.add(objectId).setAcceleration(GRAVITY);
        final Jumpable jump = jumps.add(objectId);
        jump.setImpulse(IMPULSE);
        jump.setGrounded(true);
    }

    /**
     * Returns the position of a jumper.
     *
     * @param objectId The jumper, alive.
     * @return Its position.
     */
    Transformable positionOf(long objectId)
    {
        return transforms.get(objectId);
    }

    /**
     * The controls: the stick and the jump button of each jumper's player.
     *
     * @param stepSeconds The step duration, in seconds.
     */
    private void control(double stepSeconds)
    {
        for (int i = 0; i < jumpers.getCount(); i++)
        {
            final long objectId = jumpers.getId(i);
            final InputState input = inputs.inputOf(replicated.get(objectId).getOwnerId());
            final Movable move = moves.get(objectId);
            move.setVelocity(input.getValue(Jumpers.RUN) * SPEED, move.getVelocityY());
            jumps.get(objectId).setJumpHeld(input.isDown(Jumpers.JUMP));
        }
    }

    /**
     * The ground at {@code 0}: a jumper below it stands on it.
     *
     * @param stepSeconds The step duration, in seconds.
     */
    private void ground(double stepSeconds)
    {
        for (int i = 0; i < jumpers.getCount(); i++)
        {
            final long objectId = jumpers.getId(i);
            final Transformable transform = transforms.get(objectId);
            final boolean below = transform.getY() <= 0.0;
            if (below)
            {
                transform.setPosition(transform.getX(), 0.0);
                final Movable move = moves.get(objectId);
                move.setVelocity(move.getVelocityX(), Math.max(move.getVelocityY(), 0.0));
            }
            jumps.get(objectId).setGrounded(below);
        }
    }

    /**
     * Gives the input of the owner of a jumper.
     */
    @FunctionalInterface
    interface Inputs
    {
        /**
         * Returns the input of a player.
         *
         * @param ownerId The owner of a jumper.
         * @return Its input for the current tick.
         */
        InputState inputOf(int ownerId);
    }

    /**
     * Registers a replicated trait in a server or client world.
     */
    interface Registrar
    {
        /**
         * Registers a replicated trait.
         *
         * @param <T> The trait class.
         * @param trait The trait.
         * @return Its storage.
         */
        <T> TraitStorage<T> register(ReplicatedTrait<T> trait);
    }
}
