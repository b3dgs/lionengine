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
 * Binds the {@link TransportContract} to the transports of a {@link LoopbackNetwork}: delivered at the next poll
 * (REQ-NET-002, REQ-NET-017, ADR-0045, ADR-0101).
 */
final class LoopbackContractTest extends TransportContract
{
    /** Network of the test. */
    private final LoopbackNetwork network = new LoopbackNetwork();

    @Override
    protected Transport create(int port, int maxPayload)
    {
        return network.open(port, maxPayload);
    }

    @Override
    protected NetAddress address(int port)
    {
        return NetAddress.parse("100::", port);
    }
}
