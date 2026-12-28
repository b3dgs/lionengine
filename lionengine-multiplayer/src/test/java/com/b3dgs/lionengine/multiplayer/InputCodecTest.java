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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionFrame;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * Test the message of the inputs of a client: its wire layout, its round trip, and the messages that fail the reader
 * (REQ-MP-009, ADR-0118).
 */
final class InputCodecTest
{
    /** The layout of the tests: 3 digital and 2 analog actions, 6 bytes a frame. */
    private static final InputLayout LAYOUT = new InputLayout(TestInputs.ACTIONS);

    /**
     * A message that breaks the layout.
     */
    enum Invalid
    {
        /** An acknowledgement above an {@code int}. */
        ACK_BEYOND(writer ->
        {
            writer.writeVarInt(-1);
            writer.writeVarInt(0);
        }),
        /** A newest tick above an {@code int}. */
        NEWEST_BEYOND(writer ->
        {
            writer.writeVarInt(0);
            writer.writeVarInt(-1);
        }),
        /** No frame count after a newest tick. */
        NO_COUNT(writer ->
        {
            writer.writeVarInt(0);
            writer.writeVarInt(5);
        }),
        /** A frame count of {@code 0} after a newest tick. */
        ZERO_COUNT(writer -> header(writer, 5, 0)),
        /** A frame count above 32. */
        TOO_MANY(writer ->
        {
            header(writer, 100, InputMessage.MAX_FRAMES + 1);
            frames(writer, InputMessage.MAX_FRAMES + 1);
        }),
        /** More frames than ticks from {@code 0}. */
        BEFORE_ZERO(writer ->
        {
            header(writer, 1, 3);
            frames(writer, 3);
        }),
        /** A frame missing. */
        SHORT(writer ->
        {
            header(writer, 10, 2);
            frames(writer, 1);
        }),
        /** The views of the frames missing. */
        NO_VIEW(writer ->
        {
            header(writer, 10, 1);
            for (int i = 0; i < LAYOUT.getSize(); i++)
            {
                writer.writeByte((byte) 0);
            }
        }),
        /** A byte left over. */
        LONG(writer ->
        {
            header(writer, 10, 1);
            frames(writer, 1);
            writer.writeByte((byte) 0);
        }),
        /** A byte after a message without frame. */
        TRAILING(writer ->
        {
            writer.writeVarInt(0);
            writer.writeVarInt(0);
            writer.writeByte((byte) 0);
        }),
        /** A padding bit set. */
        PADDING(writer ->
        {
            header(writer, 10, 1);
            writer.writeByte((byte) 0);
            writer.writeByte((byte) 0b10);
            writer.writeInt(0);
            writer.writeByte((byte) 0);
            writer.writeByte((byte) 0);
        }),
        /** An analog value of {@code -32768}. */
        ANALOG(writer ->
        {
            header(writer, 10, 1);
            writer.writeByte((byte) 0);
            writer.writeByte((byte) 0);
            writer.writeByte((byte) 0x80);
            writer.writeByte((byte) 0);
            writer.writeByte((byte) 0);
            writer.writeByte((byte) 0);
            writer.writeByte((byte) 0);
            writer.writeByte((byte) 0);
        });

        /**
         * Writes the header of a message with frames.
         *
         * @param writer The writer.
         * @param newest The newest tick.
         * @param count The count.
         */
        private static void header(NetWriter writer, int newest, int count)
        {
            writer.writeVarInt(0);
            writer.writeVarInt(newest + 1);
            writer.writeByte((byte) count);
        }

        /**
         * Writes frames at rest.
         *
         * @param writer The writer.
         * @param count The count.
         */
        private static void frames(NetWriter writer, int count)
        {
            for (int i = 0; i < count * (LAYOUT.getSize() + ViewDelay.BYTES); i++)
            {
                writer.writeByte((byte) 0);
            }
        }

        /** The writer of the message. */
        private final Consumer<NetWriter> content;

        /**
         * Creates a case.
         *
         * @param content The writer of the message.
         */
        Invalid(Consumer<NetWriter> content)
        {
            this.content = content;
        }
    }

    /**
     * Fills a message with frames of consecutive ticks, each frame holding its tick in its steering value.
     *
     * @param message The message.
     * @param ack The snapshot acknowledged.
     * @param newest The newest tick.
     * @param count The count.
     * @return The message.
     */
    static InputMessage fill(InputMessage message, int ack, int newest, int count)
    {
        final InputFrame frame = new InputFrame(LAYOUT);
        final ActionFrame source = new ActionFrame(TestInputs.ACTIONS);
        for (int i = 0; i < count; i++)
        {
            final int tick = newest - count + 1 + i;
            source.setValue(TestInputs.STEER, InputFrame.dequantize(tick % InputFrame.SCALE));
            source.setDigital(TestInputs.JUMP, tick % 2 == 0, tick % 3 == 0, false);
            frame.set(tick, source);
            frame.writeTo(message.getFrames(), i * LAYOUT.getSize());
            message.getViews()[i] = ViewDelay.NONE - i;
        }
        return message.set(ack, newest, count);
    }

    /**
     * A reset without frame takes two bytes; an acknowledgement with frames round trips, frames included.
     */
    @Test
    void testRoundTrip()
    {
        final InputCodec codec = new InputCodec(LAYOUT);
        final NetWriter writer = new NetWriter(2048);
        codec.write(writer, new InputMessage(LAYOUT));
        assertEquals(2, writer.getSize());
        final NetReader reader = new NetReader(2048);
        reader.load(writer);
        final InputMessage reset = codec.read(reader);
        assertFalse(reader.hasFailed());
        assertEquals(InputMessage.NONE, reset.getAck());
        assertEquals(InputMessage.NONE, reset.getNewest());
        assertEquals(0, reset.getCount());

        final InputMessage sent = fill(new InputMessage(LAYOUT), 300, 1000, InputMessage.MAX_FRAMES);
        writer.clear();
        codec.write(writer, sent);
        assertEquals(2 + 2 + 1 + InputMessage.MAX_FRAMES * (LAYOUT.getSize() + ViewDelay.BYTES), writer.getSize());
        reader.load(writer);
        final InputMessage received = codec.read(reader);
        assertFalse(reader.hasFailed());
        assertEquals(300, received.getAck());
        assertEquals(1000, received.getNewest());
        assertEquals(InputMessage.MAX_FRAMES, received.getCount());
        assertEquals(LAYOUT.getSize(), received.getFrameSize());
        assertArrayEquals(sent.getFrames(), received.getFrames());
        assertArrayEquals(sent.getViews(), received.getViews());
    }

    /**
     * A message breaking the layout fails the reader and is read as a reset without frame.
     *
     * @param invalid The case.
     */
    @ParameterizedTest
    @EnumSource(Invalid.class)
    void testInvalid(Invalid invalid)
    {
        final InputCodec codec = new InputCodec(LAYOUT);
        final NetWriter writer = new NetWriter(2048);
        invalid.content.accept(writer);
        final NetReader reader = new NetReader(2048);
        reader.load(writer);
        final InputMessage message = codec.read(reader);

        assertTrue(reader.hasFailed());
        assertEquals(0, message.getCount());
    }

    /**
     * Two codecs of the same actions are equal; codecs of other actions are not.
     */
    @Test
    void testEquality()
    {
        final InputCodec codec = new InputCodec(LAYOUT);
        final List<Action> other = Arrays.asList(TestInputs.JUMP, new Action(1, "fire", ActionKind.ANALOG));

        assertEquals(codec, new InputCodec(new InputLayout(TestInputs.ACTIONS)));
        assertEquals(codec.hashCode(), new InputCodec(new InputLayout(TestInputs.ACTIONS)).hashCode());
        assertNotEquals(codec, new InputCodec(new InputLayout(other)));
        final Object snapshot = new SnapshotCodec();
        assertNotEquals(codec, snapshot);
        assertEquals(LAYOUT, LAYOUT);
        final Object text = "layout";
        assertNotEquals(LAYOUT, text);
    }
}
