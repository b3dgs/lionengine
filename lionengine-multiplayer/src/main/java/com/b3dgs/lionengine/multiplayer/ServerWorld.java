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
import com.b3dgs.lionengine.network.MessageType;
import com.b3dgs.lionengine.network.NetworkServer;

/**
 * The server side of a replicated world: wraps a {@link World} and a {@link NetworkServer}, marks the replicated
 * objects and sends snapshots of them to every client, each a delta against the last snapshot that client acknowledged
 * (REQ-MP-004, REQ-MP-005, REQ-MP-006, REQ-MP-012, ADR-0038, ADR-0113, ADR-0114).
 *
 * <p>
 * <b>Setup.</b> The session is created with the configuration returned by the {@code configure} method of the
 * {@link ReplicationSchema}, which carries the schema hash and the message type of the snapshots. The constructor
 * registers {@link Replicated} in the world; {@link #register(ReplicatedTrait)} registers a replicated trait type and
 * returns its storage, for the systems of the game; the replicated traits the game did not register are registered by
 * the first {@link #update(double)}. Server-only trait types are registered on the world as usual.
 * </p>
 *
 * <p>
 * <b>Replicated objects.</b> Only the server creates and removes them and decides outcomes.
 * {@link #create(String, int)} creates an object of a type of the schema and runs its factory;
 * {@link #replicate(long, String, int)} marks an object the game built. Both add {@link Replicated} with the next
 * network id ({@code 1} first, never reused by this world) and the owner player id ({@code 0} for the server). An
 * object stops being replicated when it is removed or loses {@link Replicated}; the clients then remove it.
 * </p>
 *
 * <p>
 * <b>Step.</b> Called once per loop step instead of {@code world.update}, {@link #update(double)}:
 * </p>
 * <ol>
 * <li>updates the session ({@link NetworkServer#update()}: joins, messages, chat; its listeners run);</li>
 * <li>runs {@code world.update(stepSeconds)}: the systems, then the flush;</li>
 * <li>if the tick is a multiple of the snapshot interval of the configuration (3 by default), captures the replicated
 * state of every object carrying {@link Replicated}, then sends to each connected player the snapshot of the objects
 * relevant to it: a delta against its baseline, or a complete snapshot without one; unreliably, newest wins;</li>
 * <li>advances the tick and gives it to the session ({@link NetworkServer#setTick(int)}).</li>
 * </ol>
 *
 * <p>
 * <b>Deltas.</b> The captures of the last 64 snapshot ticks are kept, the current one included. Each client
 * acknowledges the newest snapshot it applied; that snapshot becomes its baseline when this world still keeps it and
 * sent it to that client. An object or trait whose bytes equal the baseline is left out, an object of the baseline no
 * longer relevant or replicated is sent as removed; a client without baseline, or whose baseline is older than the
 * kept captures, receives a complete snapshot.
 * </p>
 *
 * <p>
 * <b>Relevance and size.</b> A {@link RelevanceFilter} decides which objects each player receives (every object by
 * default). A snapshot is cut into fragments of the player's connection; one larger than the snapshot limit
 * ({@value #DEFAULT_SNAPSHOT_FRAGMENTS} fragments by default, and 65,536 bytes at most) is not sent to that player,
 * is counted by {@link #getOversizedSnapshots()} and is reported to the {@link OversizedSnapshotListener}.
 * </p>
 *
 * <p>
 * The tick starts at the tick of the session at construction. The steady state of the capture and of the snapshots
 * allocates nothing.
 * </p>
 *
 * <p>
 * The session stays open after {@link #close()}, for the next world. Not thread-safe: created and used on the runtime
 * thread only (ADR-0018).
 * </p>
 *
 * @since 11.0.0
 */
public final class ServerWorld
{
    /** Default snapshot limit, in fragments of a player's connection. */
    public static final int DEFAULT_SNAPSHOT_FRAGMENTS = 64;
    /** Largest snapshot limit, in fragments. */
    public static final int MAX_SNAPSHOT_FRAGMENTS = 255;

    /** The world. */
    private final World world;
    /** The session. */
    private final NetworkServer server;
    /** The schema. */
    private final ReplicationSchema schema;
    /** The replication traits. */
    private final TraitStorage<Replicated> replicated;
    /** The replicated traits of the schema. */
    private final WorldTraits traits;
    /** The snapshots. */
    private final ServerSnapshots snapshots;
    /** The snapshot interval, in ticks. */
    private final int snapshotInterval;
    /** The current tick. */
    private int tick;
    /** The next network id. */
    private int nextNetworkId = 1;
    /** {@code true} once the first update registered the replicated traits. */
    private boolean started;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates the server world of a world and a session, and registers {@link Replicated} in the world.
     *
     * @param world The world (never {@code null}), {@link Replicated} not registered in it yet.
     * @param server The session (never {@code null}), open, created with the configuration returned by the
     *            {@code configure} method of this schema.
     * @param schema The schema (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}, or the configuration of the session does not
     *             come from this schema.
     * @throws IllegalStateException If the world failed or is flushing.
     */
    public ServerWorld(World world, NetworkServer server, ReplicationSchema schema)
    {
        checkArguments(world, server, schema);
        if (server.getConfig().getExtraContentHash() != schema.hash())
        {
            throw new IllegalArgumentException("Server configuration not made by the configure method of the schema");
        }
        checkRegistered(server, schema.getSnapshotType());
        checkRegistered(server, schema.getAckType());
        this.world = world;
        this.server = server;
        this.schema = schema;
        replicated = world.register(Replicated.TYPE);
        traits = new WorldTraits(world, schema);
        snapshots = new ServerSnapshots(server,
                                        schema,
                                        new SnapshotEncoder(traits, replicated, world.createQuery(replicated)));
        snapshotInterval = server.getConfig().getSnapshotInterval();
        tick = server.getTick();
        server.addMessageListener(schema.getAckType(), snapshots);
    }

    /**
     * Registers a replicated trait type of the schema in the world and returns its storage.
     *
     * @param <T> The trait class.
     * @param trait The replicated trait, registered in the schema.
     * @return The storage of its trait type in the world.
     * @throws IllegalArgumentException If the trait is {@code null} or not in the schema, or its trait type is already
     *             registered in the world by the game.
     * @throws IllegalStateException If the trait is already registered by this server world (the first update
     *             registers those left), or the world failed or is flushing.
     */
    public <T> TraitStorage<T> register(ReplicatedTrait<T> trait)
    {
        return traits.register(trait);
    }

    /**
     * Creates a replicated object of a type: a new object of the world, pending until the next flush (ADR-0030),
     * carrying {@link Replicated}, then the factory of the type adds its traits.
     *
     * @param typeId The object type id, registered in the schema.
     * @param ownerId The owner player id, {@code 0} for the server, not negative.
     * @return The ID of the new object.
     * @throws IllegalArgumentException If the type is not in the schema or the owner is negative.
     * @throws IllegalStateException If closed, if the network ids are exhausted, or if the world refuses the creation.
     */
    public long create(String typeId, int ownerId)
    {
        final int typeRank = checkReplication(typeId, ownerId);
        final long objectId = mark(world.create(), typeRank, ownerId);
        schema.getFactory(typeRank).create(objectId, ownerId);
        return objectId;
    }

    /**
     * Marks an object the game built as replicated: adds {@link Replicated} with the next network id, at the next
     * flush. The factory of the type is not called.
     *
     * @param objectId The object, alive or pending, not replicated yet (for a pending object marked twice before the
     *            flush, the last mark wins).
     * @param typeId The object type id, registered in the schema.
     * @param ownerId The owner player id, {@code 0} for the server, not negative.
     * @throws IllegalArgumentException If the type is not in the schema, the owner is negative, the object ID is stale
     *             or never valid, or the object is alive and already replicated.
     * @throws IllegalStateException If closed, if the network ids are exhausted, or if the world refuses the change.
     */
    public void replicate(long objectId, String typeId, int ownerId)
    {
        if (world.isAlive(objectId) && replicated.has(objectId))
        {
            throw new IllegalArgumentException("Object already replicated: " + objectId);
        }
        mark(objectId, checkReplication(typeId, ownerId), ownerId);
    }

    /**
     * Runs one step: the session, the world, the snapshots, the tick (see the class description).
     *
     * @param stepSeconds The step duration, in seconds, as {@link World#update(double)} takes it.
     * @throws IllegalStateException If closed, if the session is closed, or if the world fails.
     * @throws IllegalArgumentException If the step duration is refused by the world, or a codec writes more than 65,536
     *             bytes for one trait.
     */
    public void update(double stepSeconds)
    {
        checkOpen();
        if (!started)
        {
            traits.registerAll();
            started = true;
        }
        server.update();
        world.update(stepSeconds);
        if (Math.floorMod(tick, snapshotInterval) == 0)
        {
            snapshots.send(tick);
        }
        tick++;
        server.setTick(tick);
    }

    /**
     * Sets the relevance filter: which replicated objects each player receives, from the next snapshot.
     *
     * @param filter The filter, {@code null} for every object (the default).
     * @throws IllegalStateException If closed.
     */
    public void setRelevanceFilter(RelevanceFilter filter)
    {
        checkOpen();
        snapshots.setFilter(filter);
    }

    /**
     * Sets the listener of the snapshots not sent because they exceed the snapshot limit.
     *
     * @param listener The listener, {@code null} for none (the default).
     * @throws IllegalStateException If closed.
     */
    public void setOversizedListener(OversizedSnapshotListener listener)
    {
        checkOpen();
        snapshots.setListener(listener);
    }

    /**
     * Sets the snapshot limit: a snapshot larger than this number of fragments of a player's connection (and than
     * 65,536 bytes) is not sent to that player, from the next snapshot.
     *
     * @param fragments The fragments, in [{@code 1}, {@value #MAX_SNAPSHOT_FRAGMENTS}]; {@code 1} keeps the snapshots
     *            within one datagram.
     * @throws IllegalArgumentException If out of range.
     * @throws IllegalStateException If closed.
     */
    public void setMaxSnapshotFragments(int fragments)
    {
        checkOpen();
        if (fragments < 1 || fragments > MAX_SNAPSHOT_FRAGMENTS)
        {
            throw new IllegalArgumentException("Snapshot fragments out of [1, " + MAX_SNAPSHOT_FRAGMENTS + "]: "
                                               + fragments);
        }
        snapshots.setMaxFragments(fragments);
    }

    /**
     * Returns the snapshot limit.
     *
     * @return The fragments, {@value #DEFAULT_SNAPSHOT_FRAGMENTS} by default.
     */
    public int getMaxSnapshotFragments()
    {
        return snapshots.getMaxFragments();
    }

    /**
     * Closes this server world: later updates and changes fail, and the acknowledgements of the clients are no longer
     * listened to. The world and the session stay as they are, owned by the game. Idempotent.
     */
    public void close()
    {
        if (!closed)
        {
            closed = true;
            server.removeMessageListener(schema.getAckType(), snapshots);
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
     * Returns the current tick: the tick the next update runs.
     *
     * @return The tick.
     */
    public int getTick()
    {
        return tick;
    }

    /**
     * Returns the snapshots not sent to a player because they exceeded the snapshot limit.
     *
     * @return The count since the creation, one per player and snapshot.
     */
    public int getOversizedSnapshots()
    {
        return snapshots.getOversized();
    }

    /**
     * Returns the tick of the baseline of a player: the last snapshot it acknowledged, kept and sent to it.
     *
     * @param playerId The player id.
     * @return The tick, or {@code -1} if none (its next snapshot is complete).
     */
    int getBaseline(int playerId)
    {
        final PlayerBaseline player = snapshots.find(playerId);
        int baseline = PlayerBaseline.NONE;
        if (player != null)
        {
            baseline = player.getBaseline();
        }
        return baseline;
    }

    /**
     * Checks the arguments of a replication.
     *
     * @param typeId The object type id.
     * @param ownerId The owner player id.
     * @return The rank of the type.
     * @throws IllegalArgumentException If the type is not in the schema or the owner is negative.
     * @throws IllegalStateException If closed or if the network ids are exhausted.
     */
    private int checkReplication(String typeId, int ownerId)
    {
        checkOpen();
        if (ownerId < 0)
        {
            throw new IllegalArgumentException("Owner player id is negative: " + ownerId);
        }
        if (nextNetworkId == Integer.MAX_VALUE)
        {
            throw new IllegalStateException("Network ids exhausted");
        }
        return schema.checkedTypeRank(typeId);
    }

    /**
     * Adds {@link Replicated} to an object with the next network id.
     *
     * @param objectId The object.
     * @param typeRank The rank of its type.
     * @param ownerId The owner player id.
     * @return The object.
     */
    private long mark(long objectId, int typeRank, int ownerId)
    {
        replicated.add(objectId).set(nextNetworkId, typeRank, schema.getTypeId(typeRank), ownerId);
        nextNetworkId++;
        return objectId;
    }

    /**
     * Checks that this server world is open.
     *
     * @throws IllegalStateException If closed.
     */
    private void checkOpen()
    {
        if (closed)
        {
            throw new IllegalStateException("Server world closed");
        }
    }

    /**
     * Checks the constructor arguments.
     *
     * @param world The world.
     * @param server The session.
     * @param schema The schema.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    private static void checkArguments(World world, NetworkServer server, ReplicationSchema schema)
    {
        if (world == null || server == null || schema == null)
        {
            throw new IllegalArgumentException("Missing world, server or schema");
        }
    }

    /**
     * Checks that the session registered a message type of a schema.
     *
     * @param <T> The message type.
     * @param server The session.
     * @param type The type.
     * @throws IllegalArgumentException If the type is not registered.
     */
    private static <T> void checkRegistered(NetworkServer server, MessageType<T> type)
    {
        final MessageListener<T> probe = (senderId, message) ->
        {
            // Only checks the registration: added then removed at once.
        };
        server.addMessageListener(type, probe);
        server.removeMessageListener(type, probe);
    }
}
