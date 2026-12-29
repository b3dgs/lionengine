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
package com.b3dgs.lionengine.network.secure;

import java.security.SecureRandom;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.network.Transport;

/**
 * Transport of a client that encrypts and authenticates its session over another transport, usually {@code
 * UdpTransport}, with a server that listens through a {@link SecureServerTransport} (REQ-NET-022, ADR-0613). A {@code
 * NetworkClient} takes it in the place of that transport.
 *
 * <p>
 * The first datagram starts the handshake, the last one sent meanwhile being kept. The server proves its key, and the
 * {@link HostVerifier} tells whether it is the wanted one; nothing of the session leaves before. When it is not,
 * {@link #getState()} is {@link SecureState#REFUSED} and the session goes on without answer until its timeout: a game
 * looks at the state while it joins, leaves with {@code NetworkClient.disconnect()}, and shows the
 * {@link #getFingerprint() fingerprint}. Joining again one
 * second later or more asks the verifier again.
 * </p>
 *
 * <p>
 * The keys are made for a session and serve to its end. When the server was silent for 3 s, a new handshake is asked,
 * for one that was started again; a server that was only late does not answer it, and its session goes on. The maximum
 * payload is {@value Wire#OVERHEAD} bytes under the one of the transport below. The transport speaks with one server at
 * a time: a datagram to another one forgets the first. Encrypting and decrypting allocate in the platform. A page of a
 * browser has none of these algorithms at hand: it joins over {@code wss://}.
 * </p>
 *
 * <p>
 * Runtime thread; not thread-safe. Owns the transport it was given, and closes it.
 * </p>
 *
 * @since 11.0.0
 */
public final class SecureTransport implements Transport
{
    /** Time before a new handshake after a refused host, in nanoseconds. */
    private static final long RETRY = 1_000_000_000L;
    /** Silence of the server that starts a new handshake, in nanoseconds. */
    private static final long SILENCE = 3_000_000_000L;
    /** No fingerprint. */
    private static final String NONE = "";

    /** Datagrams. */
    private final Wire wire;
    /** Tells the hosts to trust. */
    private final HostVerifier verifier;
    /** Time. */
    private final Clock clock;
    /** Numbers of the sessions. */
    private final SecureRandom random = new SecureRandom();
    /** Last datagram sent before the link is encrypted. */
    private final NetWriter waiting;
    /** Bytes of the last datagram sent before the link is encrypted. */
    private final byte[] buffer;
    /** The server. */
    private NetAddress server;
    /** Session in use. */
    private SecureSession current;
    /** Handshake under way. */
    private Greeting greeting;
    /** Fingerprint of the last server that proved its key. */
    private String fingerprint = NONE;
    /** {@code true} if the last server that proved its key was refused. */
    private boolean refused;
    /** Time of the last refusal, in nanoseconds. */
    private long refusal;
    /** Time of the last authentic datagram, in nanoseconds. */
    private long lastReceive;

    /**
     * Creates the transport of a client.
     *
     * @param transport The transport that carries the encrypted datagrams, its maximum payload at least {@code 541}.
     * @param verifier Tells whether a server is the wanted one.
     * @param clock The time, the one of the session.
     * @throws IllegalArgumentException If an argument is missing or the maximum payload is too small.
     */
    public SecureTransport(Transport transport, HostVerifier verifier, Clock clock)
    {
        wire = new Wire(transport);
        this.verifier = Checks.notNull(verifier, "Verifier");
        this.clock = Checks.notNull(clock, "Clock");
        waiting = new NetWriter(wire.getMaxPayload());
        buffer = new byte[wire.getMaxPayload()];
    }

    @Override
    public void send(NetWriter datagram, NetAddress target)
    {
        wire.checkSend(datagram, target);
        if (!target.equals(server))
        {
            forget();
            server = target;
        }
        if (current == null)
        {
            datagram.copyTo(buffer, 0);
            waiting.clear();
            waiting.writeBytes(buffer, 0, datagram.getSize());
        }
        else
        {
            wire.send(current, datagram, server);
        }
        final long now = clock.nanoTime();
        if (greeting == null && isDue(now))
        {
            refused = false;
            greeting = new Greeting(random.nextLong(), now);
            greeting.send(wire, server, now);
        }
    }

    @Override
    public NetAddress poll(NetReader into)
    {
        wire.checkPoll(into);
        final long now = clock.nanoTime();
        if (greeting != null)
        {
            if (greeting.isOver(now))
            {
                greeting = null;
            }
            else
            {
                greeting.update(wire, server, now);
            }
        }
        NetAddress sender = wire.receive();
        while (sender != null && !read(sender, into, now))
        {
            sender = wire.receive();
        }
        return sender;
    }

    /**
     * Returns the state of the link.
     *
     * @return The state.
     */
    public SecureState getState()
    {
        final SecureState state;
        if (current != null)
        {
            state = SecureState.SECURED;
        }
        else if (refused)
        {
            state = SecureState.REFUSED;
        }
        else if (greeting != null)
        {
            state = SecureState.CONNECTING;
        }
        else
        {
            state = SecureState.IDLE;
        }
        return state;
    }

    /**
     * Returns the fingerprint of the last server that proved its key, trusted or not: what a game shows to its player,
     * or keeps to know the host next time.
     *
     * @return The fingerprint, as {@link HostKey#getFingerprint()} writes it, empty if none did.
     */
    public String getFingerprint()
    {
        return fingerprint;
    }

    /**
     * Returns the datagrams received and dropped, because they were not encrypted, not authentic, sent twice or came
     * from elsewhere.
     *
     * @return The number of datagrams dropped since the creation.
     */
    public int getDrops()
    {
        return wire.getDrops();
    }

    @Override
    public NetAddress getLocalAddress()
    {
        return wire.getTransport().getLocalAddress();
    }

    @Override
    public int getMaxPayload()
    {
        return wire.getMaxPayload();
    }

    @Override
    public int getOversizedDrops()
    {
        return wire.getTransport().getOversizedDrops();
    }

    @Override
    public int getSendFailures()
    {
        return wire.getFailures();
    }

    @Override
    public void close()
    {
        forget();
        wire.close();
    }

    /**
     * Checks whether a handshake must start.
     *
     * @param now The current time, in nanoseconds.
     * @return {@code true} without keys, or with old ones, or when the server is silent.
     */
    private boolean isDue(long now)
    {
        return (current == null || now - lastReceive >= SILENCE)
               && (!refused || now - refusal >= RETRY);
    }

    /**
     * Reads the datagram received.
     *
     * @param sender Its sender.
     * @param into Gets a datagram of the session.
     * @param now The current time, in nanoseconds.
     * @return {@code true} if the datagram is one of the session.
     */
    private boolean read(NetAddress sender, NetReader into, long now)
    {
        boolean read = false;
        boolean valid = false;
        if (sender.equals(server))
        {
            switch (wire.readKind())
            {
                case Wire.DATA ->
                {
                    read = wire.decrypt(current, into);
                    valid = read;
                }
                case Wire.RETRY -> valid = retry(now);
                case Wire.ANSWER -> valid = finish(now);
                default -> valid = false;
            }
        }
        if (read)
        {
            lastReceive = now;
            greeting = null;
        }
        else if (!valid)
        {
            wire.drop();
        }
        return read;
    }

    /**
     * Reads a cookie, and sends the first message again with it.
     *
     * @param now The current time, in nanoseconds.
     * @return {@code true} if it is for the handshake under way.
     */
    private boolean retry(long now)
    {
        final boolean valid = wire.isMessage(Wire.RETRY_SIZE) && isExpected();
        if (valid && greeting.take(wire.getReader().readLong()))
        {
            greeting.send(wire, server, now);
        }
        return valid;
    }

    /**
     * Reads the answer of the server, and asks whether to trust it.
     *
     * @param now The current time, in nanoseconds.
     * @return {@code true} if it is for the handshake under way.
     */
    private boolean finish(long now)
    {
        Handshake.Proof proof = null;
        if (wire.isMessage(Wire.ANSWER_SIZE) && isExpected())
        {
            proof = greeting.finish(wire.readBytes(Handshake.ANSWER_BYTES));
        }
        if (proof != null)
        {
            greeting = null;
            fingerprint = proof.fingerprint();
            refused = !verifier.isTrusted(server, fingerprint);
            if (refused)
            {
                refusal = now;
            }
            else
            {
                secure(proof.session(), now);
            }
        }
        return proof != null;
    }

    /**
     * Checks that the message received names the handshake under way.
     *
     * @return {@code true} if so.
     */
    private boolean isExpected()
    {
        return greeting != null && wire.getReader().readLong() == greeting.getNonce();
    }

    /**
     * Uses new keys, and sends the datagram that waited.
     *
     * @param session The session.
     * @param now The current time, in nanoseconds.
     */
    private void secure(SecureSession session, long now)
    {
        current = session;
        lastReceive = now;
        if (waiting.getSize() > 0)
        {
            wire.send(current, waiting, server);
            waiting.clear();
        }
    }

    /**
     * Forgets the server and the keys.
     */
    private void forget()
    {
        current = null;
        greeting = null;
        refused = false;
        fingerprint = NONE;
        waiting.clear();
    }
}
