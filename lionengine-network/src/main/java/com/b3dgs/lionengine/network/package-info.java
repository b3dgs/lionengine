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

/**
 * Network: wire encoding of values with {@link com.b3dgs.lionengine.network.NetWriter} and
 * {@link com.b3dgs.lionengine.network.NetReader}, packet header with its salted checksum, sequence numbers and
 * acknowledgements (ADR-0038, ADR-0039, ADR-0100); datagram transports behind
 * {@link com.b3dgs.lionengine.network.Transport}: UDP, in-process loopback and simulated network conditions, with
 * peer addresses as {@link com.b3dgs.lionengine.network.NetAddress} and time from
 * {@link com.b3dgs.lionengine.network.NetworkTime} (ADR-0101); sessions: a
 * {@link com.b3dgs.lionengine.network.NetworkServer} that clients join with a
 * {@link com.b3dgs.lionengine.network.NetworkClient}, with reject and disconnect reasons, session tokens, keepalives,
 * timeouts and per-connection {@link com.b3dgs.lionengine.network.ConnectionStats} (ADR-0103); channels carrying
 * reliable-ordered messages and unreliable streams, fragmented to the datagram size of each connection (ADR-0106).
 * Everything runs on the runtime thread; no thread is started.
 */
package com.b3dgs.lionengine.network;
