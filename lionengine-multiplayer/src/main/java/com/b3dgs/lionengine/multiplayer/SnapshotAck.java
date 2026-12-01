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

/**
 * The acknowledgement a client sends for the newest snapshot it applied, or a reset when it holds no baseline the
 * server may use: the value of the message type {@code lionengine:snapshot-ack} (REQ-MP-006, ADR-0114).
 *
 * <p>
 * On the wire, one varint: {@code 0} for a reset, otherwise the tick plus one. Reused by the client to send and by the
 * codec to receive.
 * </p>
 */
final class SnapshotAck
{
    /** The tick of a reset. */
    static final int RESET = PlayerBaseline.NONE;

    /** The tick acknowledged, {@link #RESET} for a reset. */
    private int tick = RESET;

    /**
     * Creates a reset.
     */
    SnapshotAck()
    {
        super();
    }

    /**
     * Sets the tick.
     *
     * @param value The tick of the newest snapshot applied, not negative, or {@link #RESET}.
     * @return This acknowledgement.
     */
    SnapshotAck set(int value)
    {
        tick = value;
        return this;
    }

    /**
     * Returns the tick.
     *
     * @return The tick of the newest snapshot applied, or {@link #RESET}.
     */
    int getTick()
    {
        return tick;
    }
}
