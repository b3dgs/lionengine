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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.ecs.TraitReader;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.network.MessageType;
import com.b3dgs.lionengine.network.NetworkServer;

/**
 * The server side of a replicated world: wraps a {@link World} and a {@link NetworkServer}, marks the replicated
 * objects and sends snapshots of them to every client, each a delta against the last snapshot that client acknowledged,
 * and drives the input of each player from the input frames its client sends (REQ-MP-004, REQ-MP-005, REQ-MP-006,
 * REQ-MP-009, REQ-MP-012, REQ-MP-015, REQ-MP-018, REQ-MP-019, ADR-0038, ADR-0113, ADR-0115, ADR-0118, ADR-0130,
 * ADR-0466, ADR-0563).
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
 * <b>Step.</b> Called once per loop step instead of {@code world.update}, {@link #update(double)}, whose step is the
 * one of the step rate of the configuration ({@link com.b3dgs.lionengine.network.ServerConfig#withStepRate(int)}, 60 Hz
 * by default), which the clients use to align their tick and their interpolation:
 * </p>
 * <ol>
 * <li>updates the session ({@link NetworkServer#update()}: joins, messages, chat; its listeners run): the input frames
 * of the clients are buffered, and the commands of the game, its {@code RELIABLE} game messages, reach their listeners,
 * which apply them during this tick ({@link #getTick()} is the tick they apply to);</li>
 * <li>sets the input of each player ({@link #inputOf(int)}) from its frame of the current tick;</li>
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
 * <b>Inputs.</b> Each client sends at every update its input frames not acknowledged yet, and each snapshot it receives
 * acknowledges the newest frame the server took. The frames of each player are buffered {@value #FRAME_BUFFER} ticks
 * ahead and the frame of the current tick is applied: a missing frame repeats the {@code down} states and analog values
 * of the previous frame, without edges; the {@code pressed} and {@code released} edges of a frame arriving after its
 * tick are added to the next frame applied, so that a press is never lost, at most delayed; a frame more than
 * {@value #FRAME_BUFFER} ticks after the last tick applied is dropped and counted by {@link #getDroppedFrames()}. The
 * input of a player is an {@link InputState} driven by those frames, read by the systems as in a local game; it exists
 * from the player's join, every action up until its first frame, and at the tick the player leaves every action down is
 * released; it is forgotten at the next update.
 * </p>
 *
 * <p>
 * <b>Lag compensation.</b> Each input frame tells the tick its player saw ({@link #getViewTick(int)}), older than the
 * tick that applies it by the interpolation of the client and the network. A system that decides whether a player hit
 * something reads the targets as that player saw them, with a {@link PlayerViewReader} of
 * {@link #createViewReader(ReplicatedTrait)}, up to the longest rewind ({@link #setMaxRewind(double)}). Nothing in the
 * world moves; a game that uses no reader is not changed.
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
 * <b>World epoch.</b> Every snapshot carries the world epoch given at construction ({@value #FIRST_EPOCH} by default),
 * and a client world applies only the snapshots of its own epoch, so that after a level change a client never applies
 * a snapshot of the previous world. A level change is a game message of the server: each side then closes its world
 * and attaches a new one with the next epoch, which the game carries in that message (and in what it sends a player
 * joining during the level); {@link Host} numbers the worlds it attaches itself.
 * </p>
 *
 * <p>
 * The tick starts at the tick of the session at construction. The steady state of the capture, of the snapshots and of
 * the inputs allocates nothing; the input of a player is created at its join (a warm-up cost).
 * </p>
 *
 * <p>
 * The session stays open after {@link #close()}, for the next world. Not thread-safe: created and used on the runtime
 * thread only (ADR-0018).
 * </p>
 *
 * @since 11.0.0
 */
public final class ServerWorld implements AutoCloseable
{
    /** Default snapshot limit, in fragments of a player's connection. */
    public static final int DEFAULT_SNAPSHOT_FRAGMENTS = 64;
    /** Largest snapshot limit, in fragments. */
    public static final int MAX_SNAPSHOT_FRAGMENTS = 255;
    /** Ticks of the frame buffer of each player. */
    public static final int FRAME_BUFFER = PlayerInput.BUFFER;
    /** The world epoch of a server world created without one: the first world of a session. */
    public static final int FIRST_EPOCH = 0;
    /** The view tick of a player whose view is unknown, or when the lag compensation is off. */
    public static final double NO_VIEW = -1.0;
    /** The default longest rewind of the lag compensation, in seconds. */
    public static final double DEFAULT_MAX_REWIND = 0.5;
    /** The largest longest rewind, in seconds. */
    public static final double MAX_REWIND = 1.0;

    /**
     * Largest difference between the step and the one of the step rate, as a fraction: far above the rounding of a loop
     * to the nanosecond, far below two step rates a game chooses between (ADR-0466).
     */
    private static final double STEP_TOLERANCE = 0.01;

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
    /** The inputs of the players. */
    private final ServerInputs inputs;
    /** The views of the players. */
    private final ServerViews views;
    /** The snapshot interval, in ticks. */
    private final int snapshotInterval;
    /** The world epoch. */
    private final int epoch;
    /** The current tick. */
    private int tick;
    /** The next network id. */
    private int nextNetworkId = 1;
    /** {@code true} once the first update registered the replicated traits. */
    private boolean started;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates the server world of a world and a session, of the world epoch {@value #FIRST_EPOCH}, and registers
     * {@link Replicated} in the world.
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
        this(world, server, schema, FIRST_EPOCH);
    }

    /**
     * Creates the server world of a world and a session, of a world epoch, and registers {@link Replicated} in the
     * world.
     *
     * @param world The world (never {@code null}), {@link Replicated} not registered in it yet.
     * @param server The session (never {@code null}), open, created with the configuration returned by the
     *            {@code configure} method of this schema.
     * @param schema The schema (never {@code null}).
     * @param epoch The world epoch, not negative: carried by every snapshot, it differs from the epoch of the previous
     *            server world of the session (the next one, by convention), and the client worlds of this world are
     *            created with it.
     * @throws IllegalArgumentException If an argument is {@code null}, the epoch is negative, or the configuration of
     *             the session does not come from this schema.
     * @throws IllegalStateException If the world failed or is flushing.
     * @since 11.0.0
     */
    public ServerWorld(World world, NetworkServer server, ReplicationSchema schema, int epoch)
    {
        checkArguments(world, server, schema);
        Checks.notNegative(epoch, "World epoch");
        if (server.getConfig().getExtraContentHash() != schema.hash())
        {
            throw new IllegalArgumentException("Server configuration not made by the configure method of the schema");
        }
        checkRegistered(server, schema.getSnapshotType());
        checkRegistered(server, schema.getInputType());
        this.world = world;
        this.server = server;
        this.schema = schema;
        this.epoch = epoch;
        replicated = world.register(Replicated.TYPE);
        traits = new WorldTraits(world, schema);
        final TraitReader<Replicated> replicatedReader = replicated.createReader(world.createQuery(replicated));
        snapshots = new ServerSnapshots(server, schema, new SnapshotEncoder(traits, replicatedReader), epoch);
        snapshotInterval = server.getConfig().getSnapshotInterval();
        tick = server.getTick();
        inputs = new ServerInputs(server.getPlayers(), schema.getLayout(), snapshots);
        views = new ServerViews(world,
                                schema,
                                replicated,
                                snapshots.getHistory(),
                                inputs,
                                server.getConfig().getStepRate());
        server.addMessageListener(schema.getInputType(), inputs);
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
     * Runs one step: the session, the inputs, the world, the snapshots, the tick (see the class description).
     *
     * @param stepSeconds The step duration, in seconds, as {@link World#update(double)} takes it: one second divided by
     *            the step rate of the configuration of the session, within 1 %.
     * @throws IllegalStateException If closed, if the session is closed, or if the world fails.
     * @throws IllegalArgumentException If the step duration is not the one of the step rate announced to the clients,
     *             or a codec writes more than 65,536 bytes for one trait.
     */
    public void update(double stepSeconds)
    {
        checkOpen();
        checkStep(stepSeconds);
        if (!started)
        {
            traits.registerAll();
            started = true;
        }
        inputs.begin(tick);
        server.update();
        inputs.apply();
        world.update(stepSeconds);
        if (Math.floorMod(tick, snapshotInterval) == 0)
        {
            snapshots.send(tick, inputs);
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
     * Closes this server world: later updates and changes fail, and the inputs of the clients are no longer listened
     * to. The world and the session stay as they are, owned by the game. Idempotent.
     */
    @Override
    public void close()
    {
        if (!closed)
        {
            closed = true;
            server.removeMessageListener(schema.getInputType(), inputs);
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
     * Returns the tick a player saw when it made the input of the current tick: the presentation tick of its client
     * ({@link ClientWorld#getPresentationTick()}) at the input frame applied, at a missing frame the one of the
     * previous frame moved with the tick, and at a tick receiving the edges of late frames the one of the newest of
     * them.
     *
     * <p>
     * The client tells this tick: it is kept within the longest rewind ({@link #getMaxRewind()}) and the snapshots
     * kept, so that a client that lies gains no more than a slow connection gives.
     * </p>
     *
     * @param playerId The id of a connected player, or of a player that left during the last update.
     * @return The server tick, fractional, at most the one of the newest snapshot, or {@link #NO_VIEW}: no input frame
     *         or no snapshot yet, a client that showed nothing yet, or a longest rewind of {@code 0}.
     * @throws IllegalArgumentException If the player is not connected and did not leave during the last update.
     */
    public double getViewTick(int playerId)
    {
        return views.getTick(playerId);
    }

    /**
     * Creates a reader of a replicated trait as the players saw it, for the lag compensation of the systems of the
     * game.
     *
     * @param <T> The trait class.
     * @param trait The replicated trait, of the schema (never {@code null}).
     * @return A new reader, to create once with the system that uses it.
     * @throws IllegalArgumentException If the trait is {@code null} or not in the schema.
     */
    public <T> PlayerViewReader<T> createViewReader(ReplicatedTrait<T> trait)
    {
        final int rank = schema.rankOf(trait);
        if (rank < 0)
        {
            throw new IllegalArgumentException("Replicated trait not in the schema: " + trait);
        }
        return new PlayerViewReader<>(trait, rank, views);
    }

    /**
     * Sets the longest rewind of the lag compensation: a player who saw an older tick is compensated by this much only,
     * and misses by the rest. A longer one favors the players of slow connections, and lets a player be hit longer
     * after it took cover.
     *
     * @param seconds The seconds, in {@code [0, }{@value #MAX_REWIND}{@code ]}, {@code 0} to turn the compensation off;
     *            {@value #DEFAULT_MAX_REWIND} by default. The 64 captures kept may hold less.
     * @throws IllegalArgumentException If out of range.
     */
    public void setMaxRewind(double seconds)
    {
        if (!(seconds >= 0.0 && seconds <= MAX_REWIND))
        {
            throw new IllegalArgumentException("Longest rewind out of [0, " + MAX_REWIND + "] s: " + seconds);
        }
        views.setMaxRewind(seconds);
    }

    /**
     * Returns the longest rewind of the lag compensation.
     *
     * @return The seconds, in {@code [0, }{@value #MAX_REWIND}{@code ]}.
     */
    public double getMaxRewind()
    {
        return views.getMaxRewind();
    }

    /**
     * Returns the input of a player: the {@link InputState} driven by the input frames of its client, over bindings of
     * the actions of the schema without codes. Its pointers stay outside and it sees no device edge: a frame carries
     * actions only.
     *
     * @param playerId The id of a connected player, or of a player that left during the last update.
     * @return The state, the same instance from the player's join until it left; the game reads it, it does not advance
     *         or rebind it.
     * @throws IllegalArgumentException If the player is not connected and did not leave during the last update.
     */
    public InputState inputOf(int playerId)
    {
        return inputs.inputOf(playerId);
    }

    /**
     * Returns the input frame applied to a player at the current tick, after the missing and late rules.
     *
     * @param playerId The id of a connected player, or of a player that left during the last update.
     * @return The frame, owned by this server world and overwritten at each update: read it, do not change it; at rest
     *         with {@link InputFrame#NO_TICK} before the first update of the player.
     * @throws IllegalArgumentException If the player is not connected and did not leave during the last update.
     */
    public InputFrame frameOf(int playerId)
    {
        return inputs.frameOf(playerId);
    }

    /**
     * Returns the input frames dropped because they were more than {@value #FRAME_BUFFER} ticks after the last tick
     * applied to their player.
     *
     * @return The count since the creation, one per frame received and dropped (a frame sent again counts again).
     */
    public int getDroppedFrames()
    {
        return inputs.getDropped();
    }

    /**
     * Returns the world epoch, carried by every snapshot of this server world.
     *
     * @return The epoch given at construction.
     */
    public int getEpoch()
    {
        return epoch;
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
     * Returns the input of a player.
     *
     * @param playerId The player id.
     * @return The input, or {@code null} if none.
     */
    PlayerInput findInput(int playerId)
    {
        return inputs.find(playerId);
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
        Checks.notNegative(ownerId, "Owner player id");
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
     * Checks a step duration against the step rate announced to the clients.
     *
     * @param stepSeconds The step duration, in seconds.
     * @throws IllegalArgumentException If it is not the duration of a step at this rate, within
     *             {@value #STEP_TOLERANCE} of it.
     */
    private void checkStep(double stepSeconds)
    {
        final int rate = server.getConfig().getStepRate();
        if (!isStep(stepSeconds, rate))
        {
            throw new IllegalArgumentException("Step of " + stepSeconds + " s, but the clients are told " + rate
                                               + " steps per second: set ServerConfig.withStepRate");
        }
    }

    /**
     * Tells whether a duration is the one of a step at a step rate, for the server world and its client worlds.
     *
     * @param stepSeconds The duration, in seconds.
     * @param rate The step rate, in Hz.
     * @return {@code true} if it is, within {@value #STEP_TOLERANCE} of it.
     */
    static boolean isStep(double stepSeconds, int rate)
    {
        return Math.abs(stepSeconds * rate - 1.0) <= STEP_TOLERANCE;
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
        Checks.notNull(world, "World");
        Checks.notNull(server, "Server");
        Checks.notNull(schema, "Schema");
    }

    /**
     * Checks that the session registered a message type of a schema.
     *
     * @param server The session.
     * @param type The type.
     * @throws IllegalArgumentException If the type is not registered.
     */
    private static void checkRegistered(NetworkServer server, MessageType<?> type)
    {
        if (!server.getConfig().isRegistered(type))
        {
            throw new IllegalArgumentException("Message type not registered in the server configuration: " + type.id());
        }
    }
}
