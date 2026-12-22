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
package com.b3dgs.lionengine.edit.session;

import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.network.Transport;

/**
 * A transport over another one that tells whether it was closed.
 */
final class ClosingTransport implements Transport
{
    /** The transport used. */
    private final Transport delegate;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates the transport.
     *
     * @param delegate The transport used.
     */
    ClosingTransport(Transport delegate)
    {
        this.delegate = delegate;
    }

    /**
     * Tells whether the transport was closed.
     *
     * @return {@code true} once closed.
     */
    boolean isClosed()
    {
        return closed;
    }

    @Override
    public void send(NetWriter datagram, NetAddress target)
    {
        delegate.send(datagram, target);
    }

    @Override
    public NetAddress poll(NetReader into)
    {
        return delegate.poll(into);
    }

    @Override
    public NetAddress getLocalAddress()
    {
        return delegate.getLocalAddress();
    }

    @Override
    public int getMaxPayload()
    {
        return delegate.getMaxPayload();
    }

    @Override
    public int getOversizedDrops()
    {
        return delegate.getOversizedDrops();
    }

    @Override
    public int getSendFailures()
    {
        return delegate.getSendFailures();
    }

    @Override
    public void close()
    {
        closed = true;
        delegate.close();
    }
}
