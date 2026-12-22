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
package com.b3dgs.lionengine.network;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Decisions of a server on connect requests: the checks in their order, and the last {@value Protocol#REJECTIONS}
 * refusals kept for the timeout so that a repeated request receives the same answer, the oldest forgotten first
 * beyond, its request being checked again (REQ-NET-005, REQ-NET-014, ADR-0039 section 4, ADR-0103, ADR-0466).
 *
 * <p>
 * Checks, the first failure being the reason: game id and version ({@link RejectReason#GAME_MISMATCH}), content hash
 * ({@link RejectReason#CONTENT_MISMATCH}), joinable ({@link RejectReason#NOT_JOINABLE}), capacity
 * ({@link RejectReason#SERVER_FULL}), name rules ({@link RejectReason#NAME_INVALID}), name free
 * ({@link RejectReason#NAME_TAKEN}), then the {@link Authenticator} ({@link RejectReason#AUTH_FAILED}). The protocol
 * version is checked before, by the checksum and the frozen prefix of the request. Runtime thread; not thread-safe.
 * </p>
 */
final class Admission
{
    /** No text. */
    private static final String NO_TEXT = "";

    /** Refusals by address, kept for the timeout, the oldest first. */
    private final Map<NetAddress, Rejection> rejections = new LinkedHashMap<>();
    /** Holder of the request being checked. */
    private final JoinRequest request = new JoinRequest();
    /** Configuration of the server. */
    private final ServerConfig config;
    /** Content hash of the server. */
    private final int contentHash;
    /** Time a refusal is kept, in nanoseconds. */
    private final long keep;
    /** Authenticator, {@code null} to accept every request that passes the other checks. */
    private Authenticator authenticator;
    /** {@code true} when the server accepts new players. */
    private boolean joinable = true;
    /** Refusal of the last request refused, {@code null} before. */
    private Rejection refusal;
    /** Trimmed name of the last request whose checks all passed. */
    private String admittedName = NO_TEXT;

    /**
     * Creates the admission of a server.
     *
     * @param config The configuration of the server.
     */
    Admission(ServerConfig config)
    {
        this.config = config;
        contentHash = config.getContentHash();
        keep = Protocol.nanos(config.getTimeout());
    }

    /**
     * Reads a connect request, kept until the next call.
     *
     * @param reader The reader, after the header.
     * @return {@code true} if well-formed and of the protocol version of the server.
     */
    boolean read(NetReader reader)
    {
        request.read(reader);
        return !reader.hasFailed() && request.getVersion() == PacketCodec.PROTOCOL_VERSION;
    }

    /**
     * Returns the nonce of the request read.
     *
     * @return The nonce.
     */
    long getNonce()
    {
        return request.getNonce();
    }

    /**
     * Returns the cookie of the request read.
     *
     * @return The cookie, {@code 0} for none.
     */
    long getCookie()
    {
        return request.getCookie();
    }

    /**
     * Returns the player name of the last request whose checks all passed.
     *
     * @return The name, trimmed and valid; empty before.
     */
    String getAdmittedName()
    {
        return admittedName;
    }

    /**
     * Decides on the request read from an address without connection: the refusal kept for the same nonce, otherwise
     * the checks; the refusal is kept for {@link #writeRejection(NetWriter)}.
     *
     * @param sender The address of the client.
     * @param connections The accepted connections.
     * @param now The current time, in nanoseconds.
     * @return {@code true} if accepted.
     * @throws IllegalStateException If the authenticator returns a text longer than {@value Protocol#MAX_TEXT}
     *             characters.
     */
    boolean admit(NetAddress sender, Connections connections, long now)
    {
        Rejection rejection = rejections.get(sender);
        if (rejection == null || rejection.nonce() != request.getNonce())
        {
            rejection = check(sender, connections, now);
        }
        refusal = rejection;
        return rejection == null;
    }

    /**
     * Writes the content of the refusal of the last request refused by {@link #admit(NetAddress, Connections, long)}.
     *
     * @param writer The writer, after the header.
     * @throws IllegalArgumentException If the text of the authenticator holds an unpaired surrogate.
     */
    void writeRejection(NetWriter writer)
    {
        SessionPacket.writeReject(writer, refusal.nonce(), refusal.reason(), refusal.text());
    }

    /**
     * Checks a request in order and keeps its refusal.
     *
     * @param sender The address of the client.
     * @param connections The accepted connections.
     * @param now The current time, in nanoseconds.
     * @return The refusal, or {@code null} if the request is accepted.
     * @throws IllegalStateException If the authenticator returns a text longer than {@value Protocol#MAX_TEXT}
     *             characters.
     */
    private Rejection check(NetAddress sender, Connections connections, long now)
    {
        final RejectReason reason = checkServer(connections);
        final Rejection rejection;
        if (reason == null)
        {
            rejection = checkPlayer(sender, connections, now);
        }
        else
        {
            rejection = reject(sender, reason, NO_TEXT, now);
        }
        return rejection;
    }

    /**
     * Forgets the refusal of an address, once it is accepted.
     *
     * @param sender The address.
     */
    void forget(NetAddress sender)
    {
        rejections.remove(sender);
    }

    /**
     * Forgets the refusals older than the timeout: the first ones, the refusals being kept in the order of their time,
     * so that the others are not read.
     *
     * @param now The current time, in nanoseconds.
     */
    void expire(long now)
    {
        if (!rejections.isEmpty())
        {
            final Iterator<Rejection> iterator = rejections.values().iterator();
            boolean expired = true;
            while (expired && iterator.hasNext())
            {
                expired = Protocol.elapsed(now, iterator.next().time(), keep);
                if (expired)
                {
                    iterator.remove();
                }
            }
        }
    }

    /**
     * Returns the number of refusals kept, for the tests of the package.
     *
     * @return The refusals, at most {@value Protocol#REJECTIONS}.
     */
    int getRejectionCount()
    {
        return rejections.size();
    }

    /**
     * Sets the authenticator.
     *
     * @param value The authenticator, {@code null} to accept every request that passes the other checks.
     */
    void setAuthenticator(Authenticator value)
    {
        authenticator = value;
    }

    /**
     * Opens or closes joining.
     *
     * @param value {@code true} to accept new players.
     */
    void setJoinable(boolean value)
    {
        joinable = value;
    }

    /**
     * Tells whether joining is open.
     *
     * @return {@code true} if new players are accepted.
     */
    boolean isJoinable()
    {
        return joinable;
    }

    /**
     * Checks the game, the content, the joinable state and the capacity.
     *
     * @param connections The accepted connections.
     * @return The first failing reason, or {@code null} if every check passed.
     */
    private RejectReason checkServer(Connections connections)
    {
        RejectReason reason = null;
        if (!config.getGameId().equals(request.getGameId()) || config.getGameVersion() != request.getGameVersion())
        {
            reason = RejectReason.GAME_MISMATCH;
        }
        else if (request.getContentHash() != contentHash)
        {
            reason = RejectReason.CONTENT_MISMATCH;
        }
        else if (!joinable)
        {
            reason = RejectReason.NOT_JOINABLE;
        }
        else if (connections.isFull())
        {
            reason = RejectReason.SERVER_FULL;
        }
        return reason;
    }

    /**
     * Checks the name and the authentication of the request.
     *
     * @param sender The address of the client.
     * @param connections The accepted connections.
     * @param now The current time, in nanoseconds.
     * @return The refusal, or {@code null} if accepted.
     */
    private Rejection checkPlayer(NetAddress sender, Connections connections, long now)
    {
        final String name = Names.validName(request.getPlayerName());
        Rejection rejection = null;
        if (name == null)
        {
            rejection = reject(sender, RejectReason.NAME_INVALID, NO_TEXT, now);
        }
        else if (connections.isNameTaken(Names.key(name), null))
        {
            rejection = reject(sender, RejectReason.NAME_TAKEN, NO_TEXT, now);
        }
        else if (authenticator != null)
        {
            rejection = authenticate(sender, name, now);
        }
        if (rejection == null)
        {
            admittedName = name;
        }
        return rejection;
    }

    /**
     * Asks the authenticator.
     *
     * @param sender The address of the client.
     * @param name The trimmed name.
     * @param now The current time, in nanoseconds.
     * @return The refusal, or {@code null} if accepted.
     * @throws IllegalStateException If the text is longer than {@value Protocol#MAX_TEXT} characters.
     */
    private Rejection authenticate(NetAddress sender, String name, long now)
    {
        final String text = authenticator.authenticate(sender, name, request.getAuthData());
        Rejection rejection = null;
        if (text != null)
        {
            if (text.length() > Protocol.MAX_TEXT)
            {
                throw new IllegalStateException("Refusal text over 128 characters: " + text.length());
            }
            rejection = reject(sender, RejectReason.AUTH_FAILED, text, now);
        }
        return rejection;
    }

    /**
     * Keeps a refusal of the request, forgetting the oldest one when full.
     *
     * @param sender The address of the client.
     * @param reason The reason.
     * @param text The text, empty when none.
     * @param now The current time, in nanoseconds.
     * @return The refusal.
     */
    private Rejection reject(NetAddress sender, RejectReason reason, String text, long now)
    {
        final Rejection rejection = new Rejection(request.getNonce(), reason, text, now);
        rejections.remove(sender);
        if (rejections.size() == Protocol.REJECTIONS)
        {
            final Iterator<Rejection> oldest = rejections.values().iterator();
            oldest.next();
            oldest.remove();
        }
        rejections.put(sender, rejection);
        return rejection;
    }
}
