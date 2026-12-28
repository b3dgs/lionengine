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
package com.b3dgs.lionengine.examples.multiplayer.shooting;

import java.util.List;

import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.examples.multiplayer.BallTraits;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.multiplayer.PlayerViewReader;
import com.b3dgs.lionengine.multiplayer.ReplicationSchema;
import com.b3dgs.lionengine.multiplayer.ReplicationSchemaBuilder;
import com.b3dgs.lionengine.multiplayer.ServerWorld;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The server of {@link ShootingExample}: a target that goes back and forth across the sight, and the judge of the
 * shots, which reads the target as the shooter saw it (REQ-MP-018, ADR-0563).
 */
final class Range
{
    /** The action that shoots. */
    static final Action FIRE = new Action(0, "fire", ActionKind.DIGITAL);
    /** Half the width of the target, in meters. */
    static final double HALF_WIDTH = 0.25;

    /** The object type of the target. */
    private static final String TARGET_TYPE = "demo:target";
    /** The speed of the target, in meters per second. */
    private static final double SPEED = 6.0;
    /** The largest distance from the sight, in meters. */
    private static final double EXTENT = 4.0;
    /** The slot of the system that moves the target. */
    private static final int MOVE_SLOT = 1000;
    /** The slot of the system that judges the shots. */
    private static final int SHOT_SLOT = 2000;

    /** The session. */
    private final NetworkServer server;
    /** The server world. */
    private final ServerWorld replica;
    /** The positions of the present. */
    private final TraitStorage<Transformable> positions;
    // #region reader
    /** The positions as the players saw them. */
    private final PlayerViewReader<Transformable> seenPositions;
    /** The target as the shooter saw it. */
    private final Transformable seen = Transformable.TYPE.create();
    // #endregion
    /** The target. */
    private final long target;
    /** The velocity of the target, in meters per second. */
    private double velocity = SPEED;
    /** The shots. */
    private int shots;
    /** The shots that hit the target the shooter saw. */
    private int hits;
    /** The shots that would have hit the target of the present. */
    private int presentHits;
    /** The ages of what the shooters saw, added, in ticks. */
    private double rewinds;

    /**
     * Creates the range.
     *
     * @param transport The transport.
     * @param time The time.
     */
    Range(Transport transport, Clock time)
    {
        final ReplicationSchema schema = schema();
        server = new NetworkServer(schema.configure(new ServerConfig("Range",
                                                                     ShootingExample.GAME,
                                                                     ShootingExample.VERSION)),
                                   transport,
                                   time);
        final World world = new World();
        replica = new ServerWorld(world, server, schema);
        positions = replica.register(BallTraits.POSITION);
        seenPositions = replica.createViewReader(BallTraits.POSITION);
        target = replica.create(TARGET_TYPE, 0);
        positions.add(target);
        world.flush();
        world.addSystem(this::move, MOVE_SLOT);
        world.addSystem(stepSeconds -> judge(), SHOT_SLOT);
    }

    /**
     * Builds the schema of both sides: the position of the target and the action that shoots.
     *
     * @return The schema.
     */
    static ReplicationSchema schema()
    {
        return new ReplicationSchemaBuilder().addTrait(BallTraits.POSITION)
                                             .addObjectType(TARGET_TYPE, (objectId, ownerId) ->
                                             {
                                                 // The server gives the target its position, the snapshots bring it.
                                             })
                                             .setActions(List.of(FIRE))
                                             .build();
    }

    /**
     * Runs one step of the server world.
     *
     * @param stepSeconds The step duration, in seconds.
     */
    void update(double stepSeconds)
    {
        replica.update(stepSeconds);
    }

    /**
     * Returns the outcome.
     *
     * @return The shots, the hits and the mean rewind.
     */
    ShootingResult getResult()
    {
        final double ticks = rewinds / Math.max(1, shots);
        return new ShootingResult(shots, hits, presentHits, ticks / ShootingExample.STEPS_PER_SECOND);
    }

    /**
     * Closes the server world and the session.
     */
    void close()
    {
        replica.close();
        server.close();
    }

    /**
     * Moves the target, back at each end.
     *
     * @param stepSeconds The step duration, in seconds.
     */
    private void move(double stepSeconds)
    {
        final Transformable position = positions.get(target);
        final double x = position.getX() + velocity * stepSeconds;
        position.setPosition(x, 0.0);
        if (Math.abs(x) > EXTENT)
        {
            velocity = -Math.copySign(SPEED, x);
        }
    }

    /**
     * Judges the shots of this tick.
     */
    private void judge()
    {
        for (int i = 0; i < server.getPlayers().size(); i++)
        {
            final int playerId = server.getPlayers().get(i).getId();
            if (replica.inputOf(playerId).wasPressed(FIRE))
            {
                shoot(playerId);
            }
        }
    }

    // #region shoot
    /**
     * Judges a shot at the sight, the position {@code 0}.
     *
     * @param playerId The shooter.
     */
    private void shoot(int playerId)
    {
        final Transformable present = positions.get(target);
        Transformable judged = present;
        if (seenPositions.read(playerId, target, seen))
        {
            judged = seen;
            rewinds += replica.getTick() - replica.getViewTick(playerId);
        }
        shots++;
        if (isHit(judged))
        {
            hits++;
        }
        if (isHit(present))
        {
            presentHits++;
        }
    }
    // #endregion

    /**
     * Tells whether a target covers the sight.
     *
     * @param position The position of the target.
     * @return {@code true} if hit.
     */
    private static boolean isHit(Transformable position)
    {
        return Math.abs(position.getX()) <= HALF_WIDTH;
    }
}
