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

import java.security.GeneralSecurityException;
import java.security.SecureRandom;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.network.Transport;

/**
 * Transport of a server that encrypts and authenticates its session over another transport, usually {@code
 * UdpTransport} (REQ-NET-022, ADR-0613). A {@code NetworkServer} takes it in the place of that transport.
 *
 * <p>
 * A client joins through a {@link SecureTransport}, to which the server proves its {@link HostKey}. One without it is
 * not heard, and gives up after its timeout. Everything of a session is encrypted with keys made for it: the names, the
 * authentication data, the messages, the chat. The information a server gives to who searches for it
 * ({@code Discovery}) stays in the clear, as it is for anyone; it is the only datagram this transport gives to
 * {@link #poll(NetReader)} without having authenticated it. Who listens still sees the addresses, and the size and
 * the time of each datagram.
 * </p>
 *
 * <p>
 * The maximum payload is {@value Wire#OVERHEAD} bytes under the one of the transport below. At most
 * {@value SecurePeers#MAX} clients are known at once; one silent for 70 s is forgotten, one that asked
 * and did not go on gives its place after 2 s. A client that used its session keeps it until then: a handshake asked
 * from its address meanwhile is dropped, whoever asks. Nothing is computed for an address that did not send back a
 * cookie, and one handshake is computed per 50 ms at most, so that strangers cannot stop the game. {@link
 * #getSendFailures()} also counts what is sent to an address without an encrypted link. Encrypting and decrypting
 * allocate in the platform.
 * </p>
 *
 * <p>
 * Runtime thread; not thread-safe. Owns the transport it was given, and closes it.
 * </p>
 *
 * @since 11.0.0
 */
public final class SecureServerTransport implements Transport
{
    /** Time between two handshakes computed, in nanoseconds. */
    private static final long INTERVAL = 50_000_000L;

    /** Datagrams. */
    private final Wire wire;
    /** Key of the host. */
    private final HostKey key;
    /** Time. */
    private final Clock clock;
    /** Cookies of the first messages. */
    private final HelloCookies cookies = new HelloCookies(new SecureRandom());
    /** Clients. */
    private final SecurePeers peers;
    /** Time of the last handshake computed, in nanoseconds. */
    private long lastHandshake;

    /**
     * Creates the transport of a server.
     *
     * @param transport The transport that carries the encrypted datagrams, its maximum payload at least {@code 541}.
     * @param key The key the players know the host by.
     * @param clock The time, the one of the session.
     * @throws IllegalArgumentException If an argument is missing or the maximum payload is too small.
     */
    public SecureServerTransport(Transport transport, HostKey key, Clock clock)
    {
        wire = new Wire(transport);
        this.key = Checks.notNull(key, "Key");
        this.clock = Checks.notNull(clock, "Clock");
        final long now = clock.nanoTime();
        peers = new SecurePeers(now);
        lastHandshake = now - INTERVAL;
    }

    @Override
    public void send(NetWriter datagram, NetAddress target)
    {
        wire.checkSend(datagram, target);
        final SecurePeer peer = peers.find(target);
        if (peer == null || !peer.isConfirmed())
        {
            wire.fail();
        }
        else
        {
            wire.send(peer.getSession(), datagram, target);
        }
    }

    @Override
    public void sendInformation(NetWriter datagram, NetAddress target)
    {
        wire.checkSend(datagram, target);
        wire.sendClear(datagram, target);
    }

    @Override
    public NetAddress poll(NetReader into)
    {
        wire.checkPoll(into);
        final long now = clock.nanoTime();
        NetAddress sender = wire.receive();
        while (sender != null && !read(sender, into, now))
        {
            sender = wire.receive();
        }
        if (sender == null)
        {
            peers.expire(now);
        }
        return sender;
    }

    /**
     * Returns the datagrams received and dropped, because they were not encrypted, not authentic, sent twice or came
     * from an unknown client.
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
        peers.clear();
        wire.close();
    }

    /**
     * Returns the count of clients known.
     *
     * @return The count.
     */
    int getPeerCount()
    {
        return peers.size();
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
        switch (wire.readKind())
        {
            case Wire.DATA ->
            {
                read = decrypt(peers.find(sender), into, now);
                valid = read;
            }
            case Wire.HELLO -> valid = wire.isMessage(Wire.HELLO_SIZE) && greet(sender, now);
            case Wire.INFORMATION ->
            {
                read = wire.copy(into);
                valid = read;
            }
            default -> valid = false;
        }
        if (!valid)
        {
            wire.drop();
        }
        return read;
    }

    /**
     * Decrypts the datagram received.
     *
     * @param peer The client, or {@code null}.
     * @param into Gets the datagram.
     * @param now The current time, in nanoseconds.
     * @return {@code true} if authentic and new.
     */
    private boolean decrypt(SecurePeer peer, NetReader into, long now)
    {
        final boolean read = peer != null && wire.decrypt(peer.getSession(), into);
        if (read)
        {
            peer.confirm();
            peer.touch(now);
        }
        return read;
    }

    /**
     * Reads the first message of a client: asks for a cookie, sends the last answer again, or computes one.
     *
     * @param sender The address of the client.
     * @param now The current time, in nanoseconds.
     * @return {@code true} if the message was answered.
     */
    private boolean greet(NetAddress sender, long now)
    {
        final long nonce = wire.getReader().readLong();
        final long cookie = wire.getReader().readLong();
        final byte[] hello = wire.readBytes(Handshake.HELLO_BYTES);
        final SecurePeer peer = peers.find(sender);
        boolean answered = true;
        if (!cookies.isValid(cookie, sender, nonce, now))
        {
            wire.sendRetry(nonce, cookies.create(sender, nonce, now), sender);
        }
        else if (peer != null && peer.isConfirmed())
        {
            answered = false;
        }
        else if (peer != null && peer.isAnswered(nonce, hello))
        {
            wire.send(Wire.ANSWER, nonce, peer.getAnswer(), sender);
        }
        else
        {
            answered = now - lastHandshake >= INTERVAL
                       && (peer != null || peers.makeRoom(now))
                       && answer(sender, nonce, hello, now);
        }
        return answered;
    }

    /**
     * Computes the answer to a client, which has a place, and sends it.
     *
     * @param sender The address of the client.
     * @param nonce The number of the session.
     * @param hello The key of the client.
     * @param now The current time, in nanoseconds.
     * @return {@code true} if the client sent a key.
     */
    // Dropped and counted, as anyone can send one: nothing to log or rethrow (S1166)
    @SuppressWarnings("java:S1166")
    private boolean answer(NetAddress sender, long nonce, byte[] hello, long now)
    {
        lastHandshake = now;
        boolean answered;
        try
        {
            final Handshake.Answer answer = Handshake.answer(key, nonce, hello);
            SecurePeer peer = peers.find(sender);
            if (peer == null)
            {
                peer = peers.add(sender, now);
            }
            peer.offer(hello, answer);
            wire.send(Wire.ANSWER, nonce, answer.message(), sender);
            answered = true;
        }
        catch (final GeneralSecurityException exception)
        {
            // Anyone can send such a message: it is dropped and counted.
            answered = false;
        }
        return answered;
    }
}
