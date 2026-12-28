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
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.network.ConnectionState;
import com.b3dgs.lionengine.network.DisconnectReason;
import com.b3dgs.lionengine.network.NetworkClient;

/**
 * The client side of a replicated world: wraps a {@link World} and a {@link NetworkClient}, mirrors the replicated
 * objects of the server as proxies, and sends the input frames of the local player (REQ-MP-004, REQ-MP-006, REQ-MP-007,
 * REQ-MP-008, REQ-MP-009, REQ-MP-010, REQ-MP-011, REQ-MP-015, ADR-0030, ADR-0038, ADR-0113, ADR-0115, ADR-0118,
 * ADR-0123, ADR-0125, ADR-0128, ADR-0130, ADR-0466, ADR-0474).
 *
 * <p>
 * <b>Setup.</b> The session is created with the configuration returned by the {@code configure} method of the
 * {@link ReplicationSchema}. The constructor registers {@link Replicated} and {@link NetProxy} in the world;
 * {@link #register(ReplicatedTrait)} registers a replicated trait type and returns its storage, for the systems of the
 * game; the replicated traits the game did not register are registered by the first {@link #update(double)}.
 * Client-only trait types are registered on the world as usual. Every simulation system of the client world excludes
 * {@link #getProxies()}, so that a proxy is never simulated (REQ-STD-011); the predicted objects do not carry
 * {@link NetProxy}, so that the same systems simulate them (see below).
 * </p>
 *
 * <p>
 * <b>Step.</b> Called once per loop step instead of {@code world.update}, {@link #update(double)}:
 * </p>
 * <ol>
 * <li>updates the session ({@link NetworkClient#update()}): the snapshots received are kept, the newest only;</li>
 * <li>if a snapshot newer than the last applied one was received, takes its complete form: the snapshot itself, or for
 * a delta the snapshot rebuilt from its baseline, one of the last 64 snapshots applied (a delta whose baseline is not
 * kept is dropped, counted by {@link ClientWorldStats#getDroppedSnapshots()}, and a reset is sent so that the server
 * sends a complete snapshot next);</li>
 * <li>applies that complete form between two world updates: the changes game code recorded since the last update are
 * flushed first; then the replicated objects absent from the snapshot are removed and those it brings are created with
 * {@link Replicated}, {@link NetProxy} (unless predicted) and the traits of their factory, and the world is flushed;
 * then every replicated trait the snapshot holds is written (added if missing), those it no longer holds are removed,
 * and the world is flushed again (explicit flushes, ADR-0030 decision 2); the predicted objects are reconciled with
 * their prediction (see below);</li>
 * <li>runs one world tick, or two or none when the tick alignment adjusts (see below); each tick samples the input
 * frame of the client tick from the input source ({@link #setInputSource(InputState)}), quantizes it, advances the
 * local input ({@link #getInput()}) with the decoded frame, runs {@code world.update(stepSeconds)} (the systems, then
 * the flush), records the frame and the state of the predicted objects in the prediction history, and advances the
 * client tick;</li>
 * <li>while connected, sends to the server once per update (before the world update of its last tick, or alone in an
 * update without tick) the acknowledgement of the newest snapshot applied, the baseline of its next deltas to this
 * client (a reset until the first snapshot applied), and the input frames the server has not acknowledged, up to the
 * 32 newest;</li>
 * <li>sets the replicated traits of every proxy to their value at the presentation tick (see below).</li>
 * </ol>
 *
 * <p>
 * <b>Convergence.</b> After an applied snapshot of tick {@code T}, the replicated objects of the client are those the
 * server sent for tick {@code T}, and the replicated traits of the proxies hold the values of the server at tick
 * {@code T} exactly, as their codecs carry them, whatever was lost, duplicated, reordered or delayed before: every
 * replicated trait of every proxy is written at each snapshot applied, deltas included. The systems of the update that
 * applies it see these values; the last step then replaces them with the presented values. With an interpolation delay
 * of {@code 0}, the presented values are the values of the newest snapshot applied, exactly. The predicted objects
 * hold the server values of tick {@code T} only when their prediction was wrong, and then until the replay (see
 * below).
 * </p>
 *
 * <p>
 * <b>Interpolation.</b> A proxy is shown {@link #getInterpolationDelay()} behind the newest snapshot applied: at each
 * update the presentation tick {@link #getPresentationTick()} is the tick of that snapshot, plus the updates since it
 * was applied, minus the delay in ticks (fractional). It never decreases and stays between the oldest of the
 * {@value #INTERPOLATION_BUFFER} newest snapshots applied and the newest: a larger delay is reached by holding, a
 * smaller one by jumping forward, and without a newer snapshot the proxies hold the values of the newest one. For each
 * proxy and each replicated trait it has, with {@code A} the newest of these snapshots at or before the presentation
 * tick and {@code B} the one after it: a trait {@code A} holds takes its value, then, between {@code A} and
 * {@code B} when {@code B} holds it too, the value {@link TraitCodec#interpolate(Object, Object, double, Object)} gives
 * (a codec that does not interpolate leaves the value of {@code A}); a trait {@code A} lacks, for an object that
 * appeared since, takes the value of the oldest of these snapshots after the presentation tick that holds it. The world
 * follows the newest snapshot: an object it removed is gone at once, one it brought exists at once. Only the proxies
 * are presented: a predicted object shows its predicted state.
 * </p>
 *
 * <p>
 * <b>Prediction.</b> A replicated object is predicted when its type is declared predicted
 * ({@link ReplicationSchemaBuilder#addPredictedObjectType(String, ReplicatedTypeFactory)}) and its owner is the local
 * player ({@link NetworkClient#getPlayerId()}): it does not carry {@link NetProxy}, so the client systems simulate it
 * at once with the local input, ahead of the server, and the marker follows a change of owner. Once the client tick
 * started, each world tick records its frame and the encoded replicated state of the predicted objects after its world
 * update; the last {@value #PREDICTION_HISTORY} ticks are kept, an update without tick records nothing, and a start or
 * a jump of the client tick clears the history. When a snapshot of tick {@code T} is applied, the predicted objects it
 * holds (by type and owner), with their trait masks and the bytes of their traits, are compared with the state
 * recorded at {@code T}:
 * </p>
 * <ul>
 * <li>equal: the prediction was right; the predicted objects keep their predicted state;</li>
 * <li>different (bytes, masks, or which objects are predicted): the server values of tick {@code T} are written into
 * every predicted object, then the world is updated again for the ticks {@code T + 1} to the last tick run, each with
 * its recorded frame driving {@link #getInput()} and shown by {@link #getFrame()}, while {@link #isReplaying()} is
 * {@code true}, and the state of these ticks is recorded again ({@link ClientWorldStats#getCorrections()});</li>
 * <li>{@code T} not in the history (older, not reached, or cleared): the server values of tick {@code T} are written
 * without replay ({@link ClientWorldStats#getSnaps()}, counted when the snapshot holds a predicted object).</li>
 * </ul>
 *
 * <p>
 * A replay runs every system of the client world again: a game system playing sounds or spawning effects skips them
 * while {@link #isReplaying()} is {@code true}. During a replay the proxies hold the values of the snapshot applied,
 * nothing is sent and the input source is not read.
 * </p>
 *
 * <p>
 * <b>Input.</b> The game advances the {@link InputState} of the local player from its devices as in a local game and
 * gives it as the input source; the systems of the client world read {@link #getInput()} instead, a state driven by
 * the decoded input frames, so that the client simulates with the input the server receives, never with the raw device
 * values, and a local game and a networked game read input with the same code. Before the client tick starts (see
 * below), frames drive {@link #getInput()} and are not sent. Commands (RTS orders, build requests) are game messages
 * of the session sent with {@code RELIABLE} delivery; the server applies them during the tick in which it receives
 * them.
 * </p>
 *
 * <p>
 * <b>Tick alignment.</b> The client runs ahead of the server so that its frame of a tick reaches the server before the
 * tick runs. The client tick starts at the first update that applies a snapshot once the session measured a round trip,
 * at the destination tick: the tick of that snapshot, plus one, plus the round trip in ticks rounded up, plus the
 * target input lead ({@link #setTargetInputLead(int)}); it advances by one per world tick. With each snapshot the
 * server reports the input lead of this client ({@link ClientWorldStats#getInputLead()}): the smallest margin, in
 * ticks, by which the frames it took since the previous snapshot arrived before their tick ran ({@code 0} for a frame
 * applied at once, negative for a late one). With a lead arrived since the previous update, an update runs two world
 * ticks when the lead is below {@code 1} ({@link ClientWorldStats#getDoubleUpdates()}), none when it is above the
 * target plus {@code 3} ({@link ClientWorldStats#getSkippedUpdates()}), and at most one update in {@code 10} runs other
 * than one tick. The extra tick of a two-tick update runs first, its frame repeating the held states of the previous
 * frame without edges; an update without tick sends its message all the same, and the edges of the input source it
 * captured go into the next frame, so that no press is lost. At each update that applies a snapshot, a client tick more
 * than {@code 60} ticks away from the destination jumps there ({@link ClientWorldStats#getJumps()}): the frames kept
 * are no longer sent, the prediction history is cleared, and the leads that arrive during one round trip plus two
 * snapshot intervals are ignored, since they measure frames sent before the jump. The interpolation counts updates, not
 * world ticks: a two-tick update, an update without tick and a jump each advance the presentation tick by one update.
 * </p>
 *
 * <p>
 * <b>Step rate.</b> The alignment and the interpolation count in ticks of the server, whose step rate the session
 * announces ({@link NetworkClient#getStepRate()}): the loop of the client runs at the same rate. When the step given to
 * {@link #update(double)} differs from it by more than 1 %, {@link #hasStepRateMismatch()} is {@code true} from the
 * first update after the join, and a warning is logged once per connection; the client goes on, with a wrong alignment
 * and a wrong interpolation delay, and the game decides whether to leave ({@link NetworkClient#disconnect()}). A server
 * cannot stop its clients with a rate (ADR-0474).
 * </p>
 *
 * <p>
 * <b>World epoch.</b> A client world is created with the world epoch of the server world it mirrors
 * ({@link ServerWorld#FIRST_EPOCH} by default), which the game carries in its level-change message and in what it sends
 * a player joining during the level. A snapshot of another epoch, sent by the previous server world of the session or
 * arriving late after a level change, is dropped whole, its acknowledgement of the input frames and its input lead
 * included, and counted by {@link ClientWorldStats#getForeignSnapshots()}.
 * </p>
 *
 * <p>
 * <b>Structural rule.</b> Game code on a client does not create or remove replicated objects, nor remove their
 * replicated traits: adding or removing {@link Replicated} or {@link NetProxy}, removing a replicated object, or
 * removing a replicated trait of the schema from it fails at the flush with {@link IllegalStateException}, and the
 * world is undefined afterwards (ADR-0030). Client-only traits may be added to and removed from replicated objects;
 * client-only presentation objects are created and removed freely in the same world.
 * </p>
 *
 * <p>
 * <b>Invalid snapshot.</b> A snapshot whose structure is invalid, delta included, or that holds a value its codec
 * refuses ({@link com.b3dgs.lionengine.network.NetReader#fail()}) or does not read whole, comes from a server that
 * breaks the protocol: it is dropped before the world changes and the session leaves the server with
 * {@link DisconnectReason#PROTOCOL_ERROR}, told to its {@link com.b3dgs.lionengine.network.ConnectionListener}s like
 * any other end; the world keeps its last state and its updates go on, without snapshot. A value refused logs a
 * warning with the id of its trait, since a codec of the game that does not read what it wrote gives the same end. To
 * know it in time, each trait of a snapshot is read once outside the world, then into its object (ADR-0520).
 * </p>
 *
 * <p>
 * The steady state of the application allocates nothing. The session stays open after {@link #close()}, for the next
 * world. Not thread-safe: created and used on the runtime thread only (ADR-0018).
 * </p>
 *
 * @since 11.0.0
 */
public final class ClientWorld implements AutoCloseable
{
    /** The snapshot tick before any snapshot is applied. */
    public static final int NO_SNAPSHOT = -1;
    /** The largest interpolation delay, in seconds. */
    public static final double MAX_INTERPOLATION_DELAY = 1.0;
    /** The default interpolation delay, in snapshot intervals of the session. */
    public static final int DEFAULT_INTERPOLATION_INTERVALS = 2;
    /** The number of newest snapshots applied that the interpolation uses. */
    public static final int INTERPOLATION_BUFFER = ProxyInterpolator.BUFFER;
    /** The default target input lead, in ticks. */
    public static final int DEFAULT_TARGET_INPUT_LEAD = TickPacer.DEFAULT_TARGET;
    /** The largest target input lead, in ticks. */
    public static final int MAX_TARGET_INPUT_LEAD = TickPacer.MAX_TARGET;
    /** The number of client ticks the prediction history keeps. */
    public static final int PREDICTION_HISTORY = PredictionHistory.SIZE;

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
    /** The measurements. */
    private final ClientWorldStats stats;
    /** The log of the step rate mismatch. */
    private final Log log;
    /** The snapshots received, applied and acknowledged. */
    private final ClientSnapshots snapshots;
    /** The application of the snapshots. */
    private final SnapshotApplier applier;
    /** The input of the local player. */
    private final ClientInput input;
    /** The interpolation of the proxies. */
    private final ProxyInterpolator interpolator;
    /** The tick alignment. */
    private final TickPacer pacer;
    /** The prediction history. */
    private final PredictionHistory history;
    /** The interpolation delay set, in seconds. */
    private double interpolationDelay;
    /** {@code true} once an interpolation delay is set, instead of the default. */
    private boolean delaySet;
    /** The server tick of the snapshot applied last. */
    private int snapshotTick = NO_SNAPSHOT;
    /** {@code true} once the first update registered the replicated traits. */
    private boolean started;
    /** {@code true} while the predicted ticks are run again. */
    private boolean replaying;
    /** {@code true} while the step of this client is not the one of its server. */
    private boolean mismatched;
    /** {@code true} once the mismatch was logged for this connection. */
    private boolean warned;
    /** The world epoch. */
    private final int epoch;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates the client world of a world and a session, of the world epoch {@link ServerWorld#FIRST_EPOCH}, registers
     * {@link Replicated} and {@link NetProxy} in the world, and starts listening to the snapshots.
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
        this(world, client, schema, ServerWorld.FIRST_EPOCH);
    }

    /**
     * Creates the client world of a world and a session, of a world epoch, registers {@link Replicated} and
     * {@link NetProxy} in the world, and starts listening to the snapshots.
     *
     * @param world The world (never {@code null}), {@link Replicated} and {@link NetProxy} not registered in it yet.
     * @param client The session (never {@code null}), created with the configuration returned by the
     *            {@code configure} method of this schema.
     * @param schema The schema (never {@code null}).
     * @param epoch The world epoch of the server world this world mirrors ({@link ServerWorld#getEpoch()}), not
     *            negative: only its snapshots are applied.
     * @throws IllegalArgumentException If an argument is {@code null}, the epoch is negative, or the configuration of
     *             the session does not come from this schema.
     * @throws IllegalStateException If the world failed or is flushing.
     * @since 11.0.0
     */
    public ClientWorld(World world, NetworkClient client, ReplicationSchema schema, int epoch)
    {
        this(world, client, schema, epoch, new Log());
    }

    /**
     * Creates the client world of a world and a session, of a world epoch, which logs to the log of the game; the other
     * constructors log to a {@link Log} of their own, whose warnings go to {@code System.err}.
     *
     * @param world The world (never {@code null}), {@link Replicated} and {@link NetProxy} not registered in it yet.
     * @param client The session (never {@code null}), created with the configuration returned by the
     *            {@code configure} method of this schema.
     * @param schema The schema (never {@code null}).
     * @param epoch The world epoch of the server world this world mirrors ({@link ServerWorld#getEpoch()}), not
     *            negative: only its snapshots are applied.
     * @param log The log of the runtime thread (never {@code null}), which receives the warnings of a step rate that is
     *            not the one of the server and of a value refused by a codec.
     * @throws IllegalArgumentException If an argument is {@code null}, the epoch is negative, or the configuration of
     *             the session does not come from this schema.
     * @throws IllegalStateException If the world failed or is flushing.
     * @since 11.0.0
     */
    public ClientWorld(World world, NetworkClient client, ReplicationSchema schema, int epoch, Log log)
    {
        Checks.notNull(world, "World");
        Checks.notNull(client, "Client");
        Checks.notNull(schema, "Schema");
        Checks.notNull(log, "Log");
        Checks.notNegative(epoch, "World epoch");
        if (client.getConfig().getExtraContentHash() != schema.hash())
        {
            throw new IllegalArgumentException("Client configuration not made by the configure method of the schema");
        }
        if (!client.getConfig().isRegistered(schema.getInputType()))
        {
            throw new IllegalArgumentException("Message type of the inputs not registered in the client configuration");
        }
        snapshots = new ClientSnapshots(schema, epoch);
        stats = snapshots.getStats();
        pacer = new TickPacer(stats);
        this.epoch = epoch;
        this.log = log;
        client.addMessageListener(schema.getSnapshotType(), snapshots.getInbox());
        this.world = world;
        this.client = client;
        this.schema = schema;
        replicated = world.register(Replicated.TYPE);
        proxies = world.register(NetProxy.TYPE);
        applier = new SnapshotApplier(world, schema, replicated, proxies);
        traits = applier.getTraits();
        guard = applier.getGuard();
        world.addTraitListener(guard);
        input = new ClientInput(schema.getLayout());
        interpolator = new ProxyInterpolator(traits, proxies, schema.getTraitCount());
        history = new PredictionHistory(traits, schema.getLayout());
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
     * Runs one step: the session, the newest snapshot, the input, the world (see the class description).
     *
     * @param stepSeconds The step duration, in seconds, as {@link World#update(double)} takes it: one second divided by
     *            the step rate of the server ({@link #hasStepRateMismatch()} otherwise).
     * @throws IllegalStateException If closed, if the session is closed, if a codec reads the same bytes
     *             otherwise the second time, if game code broke the structural rule, if the input source was rebound
     *             to bindings lacking an action of the schema, or if the world fails.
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
        checkStepRate(stepSeconds);
        final SnapshotMessage complete = receive();
        boolean aligned = false;
        if (complete != null)
        {
            world.flush();
            aligned = apply(complete, stepSeconds);
        }
        input.setView(interpolator.getTick());
        final int lead = snapshots.takeLead();
        int ticks = 1;
        if (input.isStarted() && !aligned)
        {
            ticks = pacer.next(lead);
        }
        if (ticks == 0)
        {
            input.skip();
            send();
        }
        else
        {
            if (ticks == 2)
            {
                input.sampleExtra();
                world.update(stepSeconds);
                storeTick();
            }
            input.sample();
            send();
            world.update(stepSeconds);
            storeTick();
        }
        interpolator.present(snapshots.getHistory(), applier.getObjects(), getDelayTicks());
    }

    /**
     * Tells whether this client runs at another step rate than its server: the step of the last {@link #update(double)}
     * is not the one of the step rate the server announced, within 1 %. Known at the first update after the join.
     *
     * @return {@code true} while connected with another step rate, {@code false} otherwise and while not connected.
     */
    public boolean hasStepRateMismatch()
    {
        return mismatched;
    }

    /**
     * Returns the measurements of this client world: the prediction, the tick alignment and the snapshots dropped.
     *
     * @return The measurements, the same instance for the life of this client world, updated in place.
     */
    public ClientWorldStats getStats()
    {
        return stats;
    }

    /**
     * Tells whether the world update running is a replay of a predicted tick, after a snapshot that corrected the
     * prediction. A game system that plays sounds, spawns effects or does anything else that must happen once per
     * predicted tick skips it while this is {@code true}.
     *
     * @return {@code true} during the world updates of a replay, {@code false} otherwise.
     */
    public boolean isReplaying()
    {
        return replaying;
    }

    /**
     * Sets the target input lead: how many ticks before its tick runs a frame of this client should reach the server.
     * A larger lead hides more jitter and loss at the cost of input latency. It applies from the next pacing decision,
     * and to the start and the jumps of the client tick.
     *
     * @param ticks The lead, in {@code [0, }{@link #MAX_TARGET_INPUT_LEAD}{@code ]}; the default is
     *            {@link #DEFAULT_TARGET_INPUT_LEAD}.
     * @throws IllegalArgumentException If out of range.
     */
    public void setTargetInputLead(int ticks)
    {
        pacer.setTarget(ticks);
    }

    /**
     * Returns the target input lead.
     *
     * @return The lead, in ticks.
     */
    public int getTargetInputLead()
    {
        return pacer.getTarget();
    }

    /**
     * Sets the interpolation delay of the proxies: how far behind the newest snapshot applied they are shown. A larger
     * delay hides more loss and jitter, a smaller one shows the server state sooner; {@code 0} shows the newest
     * snapshot applied, without interpolation.
     *
     * @param seconds The delay, in seconds, in {@code [0, }{@link #MAX_INTERPOLATION_DELAY}{@code ]}; the default is
     *            {@link #DEFAULT_INTERPOLATION_INTERVALS} snapshot intervals of the session (0.1 s at the defaults).
     * @throws IllegalArgumentException If the delay is out of range or not a number.
     */
    public void setInterpolationDelay(double seconds)
    {
        if (!(seconds >= 0.0 && seconds <= MAX_INTERPOLATION_DELAY))
        {
            throw new IllegalArgumentException("Interpolation delay out of [0, 1] s: " + seconds);
        }
        interpolationDelay = seconds;
        delaySet = true;
    }

    /**
     * Returns the interpolation delay of the proxies.
     *
     * @return The delay set, in seconds, or else {@link #DEFAULT_INTERPOLATION_INTERVALS} snapshot intervals of the
     *         session in seconds, {@code 0} before the session is accepted.
     */
    public double getInterpolationDelay()
    {
        final double delay;
        if (delaySet)
        {
            delay = interpolationDelay;
        }
        else if (client.getStepRate() == 0)
        {
            delay = 0.0;
        }
        else
        {
            delay = getDelayTicks() / client.getStepRate();
        }
        return delay;
    }

    /**
     * Returns the presentation tick of the proxies, set by the last update.
     *
     * @return The server tick at which the proxies are shown, fractional, or {@link #NO_SNAPSHOT} before the first
     *         snapshot applied.
     */
    public double getPresentationTick()
    {
        return interpolator.getTick();
    }

    /**
     * Sets the input source: the {@link InputState} of the local player, advanced by the game from its devices once per
     * step before this world's update, as in a local game. At each update its action states are captured, quantized
     * into the frame of the client tick and decoded into {@link #getInput()}. A rebinding of the source is followed.
     *
     * @param source The state, whose bindings declare every action of the schema (they may declare more), or
     *            {@code null} for none (the default): at the next update every action down is released, then every
     *            action stays up and every value {@code 0}.
     * @throws IllegalArgumentException If the bindings of the state lack an action of the schema.
     */
    public void setInputSource(InputState source)
    {
        input.setSource(source);
    }

    /**
     * Returns the input of the local player as the simulation sees it: an {@link InputState} driven by the decoded
     * input frames, over bindings of the actions of the schema without codes, advanced by each update. Its pointers
     * stay outside and it sees no device edge: read those from the source.
     *
     * @return The state, the same instance for the life of this client world; the game reads it, it does not advance or
     *         rebind it.
     */
    public InputState getInput()
    {
        return input.getState();
    }

    /**
     * Returns the input frame of the current client tick, as quantized and sent.
     *
     * @return The frame, owned by this client world and overwritten at each update: read it, do not change it; its tick
     *         is {@link InputFrame#NO_TICK} before the client tick starts.
     */
    public InputFrame getFrame()
    {
        return input.getFrame();
    }

    /**
     * Closes this client world: it stops listening to the snapshots and to the structural changes, stops sending input
     * frames, and later updates fail. The world and the session stay as they are, owned by the game. Idempotent.
     *
     * @throws IllegalStateException If the world is flushing.
     */
    @Override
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
     * Returns the world epoch: only the snapshots of this epoch are applied.
     *
     * @return The epoch given at construction.
     */
    public int getEpoch()
    {
        return epoch;
    }

    /**
     * Compares the step of this client with the step rate its server announced, while connected, and logs a warning
     * the first time they differ in a connection.
     *
     * @param stepSeconds The step duration, in seconds.
     */
    private void checkStepRate(double stepSeconds)
    {
        final int rate = client.getStepRate();
        final boolean connected = client.getState() == ConnectionState.CONNECTED;
        mismatched = connected && !ServerWorld.isStep(stepSeconds, rate);
        warned &= connected;
        if (mismatched && !warned)
        {
            warned = true;
            log.log(LogLevel.WARNING,
                    "Client loop and server at different step rates (server, then client, in steps per second):",
                    rate,
                    Math.round(1.0 / stepSeconds));
        }
    }

    /**
     * Takes the newest snapshot received, checked; an invalid one is dropped and the server that sent it left.
     *
     * @return The complete form of the snapshot to apply, or {@code null} if none.
     */
    private SnapshotMessage receive()
    {
        SnapshotMessage complete = snapshots.next();
        if (snapshots.isInvalid() || complete != null && !applier.check(complete, client.getPlayerId()))
        {
            complete = null;
            snapshots.drop();
            if (client.getState() == ConnectionState.CONNECTED)
            {
                logRefused();
                client.disconnect(DisconnectReason.PROTOCOL_ERROR);
            }
        }
        return complete;
    }

    /**
     * Logs the trait whose codec refused the snapshot dropped, if one did.
     */
    private void logRefused()
    {
        final String trait = applier.getRefusedTrait();
        if (trait != null)
        {
            log.log(LogLevel.WARNING, "Server left, value refused or not read whole by the codec of trait:", trait);
        }
    }

    /**
     * Applies a snapshot and reconciles the prediction: the client tick starts or jumps first, then the predicted
     * objects are kept, corrected and replayed, or snapped.
     *
     * @param complete The complete form of the snapshot, checked last by {@link #receive()}.
     * @param stepSeconds The step duration, in seconds.
     * @return {@code true} if the client tick started or jumped at this update.
     * @throws IllegalStateException If the snapshot is read back wrongly, or the world fails.
     */
    private boolean apply(SnapshotMessage complete, double stepSeconds)
    {
        snapshotTick = applier.getDecoder().getTick();
        final boolean aligned = align();
        final boolean kept = history.contains(snapshotTick);
        final boolean right = kept && history.matches(snapshotTick, applier, complete);
        applier.apply(complete, right);
        snapshots.applied(snapshotTick);
        interpolator.applied(snapshotTick);
        if (kept && !right)
        {
            stats.correct();
            replay(stepSeconds);
        }
        else if (!kept && applier.getPredicted().size() > 0)
        {
            stats.snap();
        }
        return aligned;
    }

    /**
     * Runs the world again for the ticks after the snapshot applied up to the last tick run, with their recorded
     * frames, and records their state again.
     *
     * @param stepSeconds The step duration, in seconds.
     * @throws IllegalStateException If the world fails.
     */
    private void replay(double stepSeconds)
    {
        final int now = input.getTick();
        replaying = true;
        try
        {
            for (int tick = snapshotTick + 1; tick < now; tick++)
            {
                input.replay(history.getFrame(tick));
                world.update(stepSeconds);
                history.storeState(tick, applier.getPredicted());
            }
        }
        finally
        {
            replaying = false;
        }
    }

    /**
     * Records the tick run in the prediction history once the client tick started, then advances the client tick.
     */
    private void storeTick()
    {
        if (input.isStarted())
        {
            history.store(input.getTick(), input.getFrame(), applier.getPredicted());
        }
        input.advance();
    }

    /**
     * Starts the client tick or makes it jump, at an update that applies a snapshot, once a round trip is measured;
     * either clears the prediction history.
     *
     * @return {@code true} if the client tick started or jumped at this update.
     */
    private boolean align()
    {
        final double roundTrip = client.getStats().getRoundTrip();
        boolean aligned = false;
        if (roundTrip > 0.0)
        {
            final int roundTripTicks = TickPacer.toTicks(roundTrip, client.getStepRate());
            final int destination = pacer.destination(snapshotTick, roundTripTicks);
            if (!input.isStarted()
                || pacer.jump(input.getTick(), destination, roundTripTicks, client.getSnapshotInterval()))
            {
                input.restart(destination);
                history.clear();
                aligned = true;
            }
        }
        return aligned;
    }

    /**
     * Sends the input message of this update while connected: the snapshot acknowledgement and the frames the server
     * has not acknowledged.
     */
    private void send()
    {
        if (client.getState() == ConnectionState.CONNECTED)
        {
            client.send(schema.getInputType(), input.getMessage(snapshots.getAck(), snapshots.getFrameAck()));
        }
    }

    /**
     * Returns the interpolation delay in ticks.
     *
     * @return The delay set times the step rate, or else the default number of snapshot intervals in ticks.
     */
    private double getDelayTicks()
    {
        final double ticks;
        if (delaySet)
        {
            ticks = interpolationDelay * client.getStepRate();
        }
        else
        {
            ticks = (double) DEFAULT_INTERPOLATION_INTERVALS * client.getSnapshotInterval();
        }
        return ticks;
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
