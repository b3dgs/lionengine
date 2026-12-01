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
package com.b3dgs.lionengine.multiplayer;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.network.MessageListener;
import com.b3dgs.lionengine.network.NetworkClient;

/**
 * The client side of a replicated world: wraps a {@link World} and a {@link NetworkClient}, and mirrors the replicated
 * objects of the server as proxies (REQ-MP-004, REQ-MP-006, REQ-MP-007, REQ-MP-008, ADR-0030, ADR-0038, ADR-0113,
 * ADR-0115).
 *
 * <p>
 * <b>Setup.</b> The session is created with the configuration returned by the {@code configure} method of the
 * {@link ReplicationSchema}. The constructor registers {@link Replicated} and {@link NetProxy} in the world;
 * {@link #register(ReplicatedTrait)} registers a replicated trait type and returns its storage, for the systems of the
 * game; the replicated traits the game did not register are registered by the first {@link #update(double)}.
 * Client-only trait types are registered on the world as usual. Every simulation system of the client world excludes
 * {@link #getProxies()}, so that a proxy is never simulated (REQ-STD-011).
 * </p>
 *
 * <p>
 * <b>Step.</b> Called once per loop step instead of {@code world.update}, {@link #update(double)}:
 * </p>
 * <ol>
 * <li>updates the session ({@link NetworkClient#update()}): the snapshots received are kept, the newest only;</li>
 * <li>if a snapshot newer than the last applied one was received, takes its complete form: the snapshot itself, or for
 * a delta the snapshot rebuilt from its baseline, one of the last 64 snapshots applied (a delta whose baseline is not
 * kept is dropped, counted by {@link #getDroppedSnapshots()}, and a reset is sent so that the server sends a complete
 * snapshot next);</li>
 * <li>applies that complete form between two world updates: the changes game code recorded since the last update are
 * flushed first; then the replicated objects absent from the snapshot are removed and those it brings are created with
 * {@link Replicated}, {@link NetProxy} and the traits of their factory, and the world is flushed; then every replicated
 * trait the snapshot holds is written (added if missing), those it no longer holds are removed, and the world is
 * flushed again (explicit flushes, ADR-0030 decision 2);</li>
 * <li>while connected, acknowledges the snapshot applied to the server, which uses it as the baseline of its next
 * deltas to this client (a reset at the first update);</li>
 * <li>runs {@code world.update(stepSeconds)}: the systems, then the flush.</li>
 * </ol>
 *
 * <p>
 * <b>Convergence.</b> After an applied snapshot of tick {@code T}, the replicated objects of the client are those the
 * server sent for tick {@code T}, and the replicated traits of the proxies hold the values of the server at tick
 * {@code T} exactly, as their codecs carry them, whatever was lost, duplicated, reordered or delayed before: every
 * replicated trait of every proxy is written at each snapshot applied, deltas included. Interpolation, prediction and
 * input frames come with later batches.
 * </p>
 *
 * <p>
 * <b>Structural rule.</b> Game code on a client does not create or remove replicated objects, nor remove their
 * replicated traits: adding or removing {@link Replicated} or {@link NetProxy}, removing a replicated object, or
 * removing a replicated trait of the schema from it fails at the flush with {@link IllegalStateException}, and the
 * world is undefined afterwards (ADR-0030). Client-only traits may be added to and removed from replicated objects;
 * client-only presentation objects live in another world.
 * </p>
 *
 * <p>
 * A snapshot whose structure is invalid, delta included, fails the update with {@link IllegalStateException} before
 * the world changes; a codec that reads back more or fewer bytes than it wrote, or fails its reader, fails it while
 * the traits are written. The steady state of the application allocates nothing. The session stays open after
 * {@link #close()}, for the next world. Not thread-safe: created and used on the runtime thread only (ADR-0018).
 * </p>
 *
 * @since 11.0.0
 */
public final class ClientWorld
{
    /** The snapshot tick before any snapshot is applied. */
    public static final int NO_SNAPSHOT = -1;

    /** The world. */
    private final World world;
    /** The session. */
    private final NetworkClient client;
    /** The schema. */
    private final ReplicationSchema schema;
    /** The replication traits. */
    private final TraitStorage<Replicated> replicated;
    /** The proxy markers. */
    private final TraitStorage<NetProxy> proxies;
    /** The replicated traits of the schema. */
    private final WorldTraits traits;
    /** The structural rule. */
    private final StructuralGuard guard;
    /** The snapshots received, applied and acknowledged. */
    private final ClientSnapshots snapshots;
    /** The application of the snapshots. */
    private final SnapshotApplier applier;
    /** The server tick of the snapshot applied last. */
    private int snapshotTick = NO_SNAPSHOT;
    /** {@code true} once the first update registered the replicated traits. */
    private boolean started;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates the client world of a world and a session, registers {@link Replicated} and {@link NetProxy} in the
     * world, and starts listening to the snapshots.
     *
     * @param world The world (never {@code null}), {@link Replicated} and {@link NetProxy} not registered in it yet.
     * @param client The session (never {@code null}), created with the configuration returned by the
     *            {@code configure} method of this schema.
     * @param schema The schema (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}, or the configuration of the session does not
     *             come from this schema.
     * @throws IllegalStateException If the world failed or is flushing.
     */
    public ClientWorld(World world, NetworkClient client, ReplicationSchema schema)
    {
        if (world == null || client == null || schema == null)
        {
            throw new IllegalArgumentException("Missing world, client or schema");
        }
        if (client.getConfig().getExtraContentHash() != schema.hash())
        {
            throw new IllegalArgumentException("Client configuration not made by the configure method of the schema");
        }
        final MessageListener<SnapshotAck> probe = (senderId, message) ->
        {
            // Only checks the registration of the acknowledgements: added then removed at once.
        };
        client.addMessageListener(schema.getAckType(), probe);
        client.removeMessageListener(schema.getAckType(), probe);
        snapshots = new ClientSnapshots(schema);
        client.addMessageListener(schema.getSnapshotType(), snapshots.getInbox());
        this.world = world;
        this.client = client;
        this.schema = schema;
        replicated = world.register(Replicated.TYPE);
        proxies = world.register(NetProxy.TYPE);
        traits = new WorldTraits(world, schema);
        guard = new StructuralGuard(replicated, proxies, traits);
        world.addTraitListener(guard);
        applier = new SnapshotApplier(world, schema, traits, replicated, proxies, guard);
    }

    /**
     * Registers a replicated trait type of the schema in the world and returns its storage.
     *
     * @param <T> The trait class.
     * @param trait The replicated trait, registered in the schema.
     * @return The storage of its trait type in the world.
     * @throws IllegalArgumentException If the trait is {@code null} or not in the schema, or its trait type is already
     *             registered in the world by the game.
     * @throws IllegalStateException If the trait is already registered by this client world (the first update
     *             registers those left), or the world failed or is flushing.
     */
    public <T> TraitStorage<T> register(ReplicatedTrait<T> trait)
    {
        return traits.register(trait);
    }

    /**
     * Runs one step: the session, the newest snapshot, the world (see the class description).
     *
     * @param stepSeconds The step duration, in seconds, as {@link World#update(double)} takes it.
     * @throws IllegalStateException If closed, if the session is closed, if a snapshot is invalid or read back wrongly
     *             by a codec, if game code broke the structural rule, or if the world fails.
     * @throws IllegalArgumentException If the step duration is refused by the world.
     */
    public void update(double stepSeconds)
    {
        if (closed)
        {
            throw new IllegalStateException("Client world closed");
        }
        if (!started)
        {
            traits.registerAll();
            started = true;
        }
        client.update();
        if (snapshots.getInbox().isInvalid())
        {
            throw new IllegalStateException("Malformed snapshot from the server");
        }
        final SnapshotMessage complete = snapshots.next();
        if (complete != null)
        {
            world.flush();
            snapshotTick = applier.apply(complete);
            snapshots.applied(snapshotTick);
        }
        snapshots.acknowledge(client, schema.getAckType());
        world.update(stepSeconds);
    }

    /**
     * Closes this client world: it stops listening to the snapshots and to the structural changes, and later updates
     * fail. The world and the session stay as they are, owned by the game. Idempotent.
     *
     * @throws IllegalStateException If the world is flushing.
     */
    public void close()
    {
        if (!closed)
        {
            closed = true;
            client.removeMessageListener(schema.getSnapshotType(), snapshots.getInbox());
            world.removeTraitListener(guard);
        }
    }

    /**
     * Returns the replication traits, to read the network id, type and owner of a replicated object.
     *
     * @return The storage of {@link Replicated} in the world.
     */
    public TraitStorage<Replicated> getReplicated()
    {
        return replicated;
    }

    /**
     * Returns the proxy markers, to exclude from the simulation systems of the client world.
     *
     * @return The storage of {@link NetProxy} in the world.
     */
    public TraitStorage<NetProxy> getProxies()
    {
        return proxies;
    }

    /**
     * Returns the server tick of the snapshot applied last.
     *
     * @return The tick, or {@link #NO_SNAPSHOT} before the first snapshot.
     */
    public int getSnapshotTick()
    {
        return snapshotTick;
    }

    /**
     * Returns the delta snapshots dropped because their baseline was not among the snapshots this client world applied
     * (a delta meant for a previous client world on the same session, for example); a reset follows each.
     *
     * @return The count since the creation.
     */
    public int getDroppedSnapshots()
    {
        return snapshots.getDropped();
    }

    /**
     * Finds the replicated object of a network id, without allocation.
     *
     * @param networkId The network id.
     * @return The object ID, or {@link World#NO_OBJECT} if no replicated object of the world has this network id.
     */
    public long findObject(int networkId)
    {
        return applier.find(networkId);
    }
}
