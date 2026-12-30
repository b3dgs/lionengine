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
package com.b3dgs.lionengine.showcase.ridge.app.net;

import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.secure.HostKey;
import com.b3dgs.lionengine.network.secure.SecureServerTransport;
import com.b3dgs.lionengine.network.secure.SecureTransport;

/**
 * Encrypts the matches of another link (REQ-NET-022, ADR-0621): nobody on the network reads or changes what the two
 * machines say to each other. Only the search stays in the clear, as anyone may look for a game.
 *
 * <p>
 * The host has a key, made the first time it hosts and forgotten when the game ends. A machine that joins accepts any
 * host, since the players of a local network have nothing to compare it with before; both show the same short
 * {@link #getCode() code} of this key, and two players who read different codes know that someone stands between them.
 * </p>
 *
 * @since 11.0.0
 */
public final class SecureLink implements Link
{
    /** The characters of a fingerprint shown: two groups of four digits and the dash. */
    private static final int SHOWN = 9;

    /** Opens the transports. */
    private final Link link;
    /** The time. */
    private final Clock time;
    /** The key of this machine, {@code null} before it hosts. */
    private HostKey key;
    /** The transport of the last match joined, {@code null} when the last one is hosted here. */
    private SecureTransport joined;
    /** The code of the last match, empty while it is not known. */
    private String code = "";

    /**
     * Encrypts a link.
     *
     * @param link The link that opens the transports.
     * @param time The time.
     */
    public SecureLink(Link link, Clock time)
    {
        super();
        this.link = link;
        this.time = time;
    }

    @Override
    public Transport openHost()
    {
        final Transport transport = link.openHost();
        if (key == null)
        {
            key = HostKey.generate();
        }
        joined = null;
        code = key.getFingerprint().substring(0, SHOWN);
        return new SecureServerTransport(transport, key, time);
    }

    @Override
    public Transport openGuest()
    {
        joined = new SecureTransport(link.openGuest(), (host, fingerprint) -> true, time);
        code = "";
        return joined;
    }

    @Override
    public Transport openSearch()
    {
        return link.openSearch();
    }

    @Override
    public String getCode()
    {
        if (code.isEmpty() && joined != null && !joined.getFingerprint().isEmpty())
        {
            code = joined.getFingerprint().substring(0, SHOWN);
        }
        return code;
    }
}
