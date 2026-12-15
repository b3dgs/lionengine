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

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.function.Consumer;

/**
 * The texts one side sends, cut into parts of at most {@value SessionProtocol#PART_SIZE} bytes and sent at most
 * {@value SessionProtocol#WINDOW} parts ahead of those the other side said it received, so that the reliable queue of
 * {@code network} never overflows. Runtime thread.
 */
final class TextSender
{
    /** The parts not sent yet, in order. */
    private final Deque<Part> queue = new ArrayDeque<>();
    /** The transfers numbered. */
    private int transfers;
    /** The parts sent and not yet received. */
    private int inFlight;

    /**
     * Creates an empty sender.
     */
    TextSender()
    {
        super();
    }

    /**
     * Queues a text.
     *
     * @param kind The kind of the text.
     * @param number The number of the group of the editor, {@code 0} for any other text.
     * @param bytes The bytes of the text.
     * @return {@code true} if queued, {@code false} if it is over {@value SessionProtocol#MAX_TEXT_SIZE} bytes.
     */
    boolean add(int kind, int number, byte[] bytes)
    {
        final boolean added = bytes.length <= SessionProtocol.MAX_TEXT_SIZE;
        if (added)
        {
            transfers++;
            final int count = Math.max(1, (bytes.length + SessionProtocol.PART_SIZE - 1) / SessionProtocol.PART_SIZE);
            for (int i = 0; i < count; i++)
            {
                final int from = i * SessionProtocol.PART_SIZE;
                final int to = Math.min(bytes.length, from + SessionProtocol.PART_SIZE);
                queue.add(new Part(transfers, kind, number, i, count, Arrays.copyOfRange(bytes, from, to)));
            }
        }
        return added;
    }

    /**
     * Sends the parts the window allows.
     *
     * @param output The sending of a part.
     */
    void flush(Consumer<Part> output)
    {
        while (inFlight < SessionProtocol.WINDOW && !queue.isEmpty())
        {
            output.accept(queue.poll());
            inFlight++;
        }
    }

    /**
     * Counts a part the other side received.
     */
    void received()
    {
        if (inFlight > 0)
        {
            inFlight--;
        }
    }

    /**
     * Returns the parts not received yet by the other side.
     *
     * @return The parts queued or in flight.
     */
    int getPending()
    {
        return queue.size() + inFlight;
    }

    /**
     * Drops every part, at the end of a session.
     */
    void clear()
    {
        queue.clear();
        inFlight = 0;
    }
}
