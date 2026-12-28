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
 * What a client sends at each update: the acknowledgement of the newest snapshot it applied and its unacknowledged
 * input frames with their views; the value of the message type {@value ReplicationSchema#INPUT_TYPE_ID} (REQ-MP-006,
 * REQ-MP-009, REQ-MP-018, ADR-0115, ADR-0118, ADR-0563).
 *
 * <p>
 * Wire layout: the snapshot acknowledgement (varint, {@code 0} for a reset, otherwise the tick plus one), the tick of
 * the newest frame plus one (varint, {@code 0} without frame, and nothing follows), the number of frames (one byte, in
 * {@code [1, }{@value #MAX_FRAMES}{@code ]}), then the frames of consecutive ticks, oldest first, each
 * {@link InputLayout#getSize()} bytes, then the {@link ViewDelay} of each frame (2 bytes each). Reused by the client to
 * send and by the codec to receive.
 * </p>
 */
final class InputMessage
{
    /** Most frames of a message: the unacknowledged frames repeated. */
    static final int MAX_FRAMES = 32;
    /** No tick: a reset, or no frame. */
    static final int NONE = PlayerBaseline.NONE;

    /** The size of a frame. */
    private final int frameSize;
    /** The bytes of the frames. */
    private final byte[] frames;
    /** The view delay of each frame. */
    private final int[] views = new int[MAX_FRAMES];
    /** The tick of the snapshot acknowledged, {@link #NONE} for a reset. */
    private int ack = NONE;
    /** The tick of the newest frame, {@link #NONE} without frame. */
    private int newest = NONE;
    /** The number of frames. */
    private int count;

    /**
     * Creates an empty message: a reset, without frame.
     *
     * @param layout The layout of the frames.
     */
    InputMessage(InputLayout layout)
    {
        frameSize = layout.getSize();
        frames = new byte[MAX_FRAMES * frameSize];
    }

    /**
     * Sets the acknowledgement and the frames.
     *
     * @param ackTick The tick of the snapshot acknowledged, or {@link #NONE} for a reset.
     * @param newestTick The tick of the newest frame, or {@link #NONE} without frame.
     * @param frameCount The number of frames, in {@code [0, }{@value #MAX_FRAMES}{@code ]}, {@code 0} without frame.
     * @return This message.
     */
    InputMessage set(int ackTick, int newestTick, int frameCount)
    {
        ack = ackTick;
        newest = newestTick;
        count = frameCount;
        return this;
    }

    /**
     * Returns the tick of the snapshot acknowledged.
     *
     * @return The tick, or {@link #NONE} for a reset.
     */
    int getAck()
    {
        return ack;
    }

    /**
     * Returns the tick of the newest frame.
     *
     * @return The tick, or {@link #NONE} without frame.
     */
    int getNewest()
    {
        return newest;
    }

    /**
     * Returns the number of frames.
     *
     * @return The count, {@code 0} without frame.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns the size of a frame.
     *
     * @return The bytes.
     */
    int getFrameSize()
    {
        return frameSize;
    }

    /**
     * Returns the bytes of the frames, frame {@code i} (oldest first) at {@code i * getFrameSize()}.
     *
     * @return The bytes, shared.
     */
    byte[] getFrames()
    {
        return frames;
    }

    /**
     * Returns the view delays of the frames, the one of frame {@code i} at {@code i}.
     *
     * @return The {@link ViewDelay} of each frame, shared.
     */
    int[] getViews()
    {
        return views;
    }
}
