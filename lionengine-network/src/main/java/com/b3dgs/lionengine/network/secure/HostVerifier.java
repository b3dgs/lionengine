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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.network.NetAddress;

/**
 * Tells a client whether the host it reached is the one its player wants (REQ-NET-022, ADR-0613).
 *
 * <p>
 * The host has proved that it holds the key of the fingerprint before the verifier is asked, and nothing of the session
 * was sent yet, neither the name of the player nor its authentication data. The encryption alone does not tell who is
 * at the other end: a verifier that accepts every host protects from who listens to the network, not from who answers
 * in the place of the host.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface HostVerifier
{
    /**
     * Creates a verifier that trusts known hosts only: the server of the game, or the one whose player gave its
     * fingerprint.
     *
     * @param fingerprints The fingerprints, as {@link HostKey#getFingerprint()} writes them, whatever their case, their
     *            dashes and their spaces.
     * @return The verifier.
     * @throws IllegalArgumentException If a fingerprint is missing or not one.
     */
    static HostVerifier trusting(String... fingerprints)
    {
        Checks.notNull(fingerprints, "Fingerprints");
        final List<String> trusted = new ArrayList<>(fingerprints.length);
        for (final String fingerprint : fingerprints)
        {
            trusted.add(Fingerprints.normalize(fingerprint));
        }
        return (server, fingerprint) -> trusted.contains(fingerprint);
    }

    /**
     * Tells whether to go on with a host. Called on the runtime thread by the poll that received the proof, again at
     * each attempt to join a refused host, and when the server was started again. It must not block: to
     * ask the player, refuse, show the fingerprint, then join again once it is accepted.
     *
     * @param server The address of the server.
     * @param fingerprint The fingerprint of its key, as {@link HostKey#getFingerprint()} writes it.
     * @return {@code true} to trust the host.
     */
    boolean isTrusted(NetAddress server, String fingerprint);
}
