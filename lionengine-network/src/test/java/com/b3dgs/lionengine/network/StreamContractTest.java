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

/**
 * Binds the {@link TransportContract} to {@link StreamTransport} listening on the local loopback address
 * {@code 127.0.0.1} (REQ-NET-018, ADR-0400).
 */
final class StreamContractTest extends TransportContract
{
    /** Local loopback address. */
    private static final String LOOPBACK = "127.0.0.1";

    @Override
    protected Transport create(int port, int maxPayload)
    {
        return StreamTransport.open(NetAddress.parse(LOOPBACK, port), maxPayload);
    }

    @Override
    protected NetAddress address(int port)
    {
        return NetAddress.parse(LOOPBACK, port);
    }

    @Override
    protected void flush(Transport transport)
    {
        ((StreamTransport) transport).flush();
    }

    @Override
    protected boolean isImmediate()
    {
        return false;
    }
}
