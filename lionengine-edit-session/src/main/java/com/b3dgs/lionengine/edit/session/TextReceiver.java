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

import java.io.ByteArrayOutputStream;

/**
 * Reassembles the texts of the other side from their parts, which arrive in order (reliable and ordered messages), one
 * transfer after the other. Runtime thread.
 */
final class TextReceiver
{
    /** The most parts of a text. */
    static final int MAX_PARTS = SessionProtocol.MAX_TEXT_SIZE / SessionProtocol.PART_SIZE;

    /** The bytes of the text received so far, {@code null} between two texts. */
    private ByteArrayOutputStream bytes;
    /** The transfer received. */
    private int transfer;
    /** The next index expected. */
    private int next;

    /**
     * Creates a receiver.
     */
    TextReceiver()
    {
        super();
    }

    /**
     * Tells whether a part is valid where it arrives: a known kind, a count in {@code [1, MAX_PARTS]}, the first part
     * of a new transfer or the next one of the current transfer.
     *
     * @param part The part.
     * @return {@code true} if valid.
     */
    private boolean isValid(Part part)
    {
        final boolean kind = part.getKind() >= 0 && part.getKind() <= Part.LAST_KIND;
        final boolean count = part.getCount() >= 1 && part.getCount() <= MAX_PARTS;
        final boolean header = kind && count && part.getIndex() < part.getCount();
        final boolean order;
        if (bytes == null)
        {
            order = part.getIndex() == 0;
        }
        else
        {
            order = part.getTransfer() == transfer && part.getIndex() == next;
        }
        return header && order;
    }

    /**
     * Receives a part.
     *
     * @param part The part.
     * @param input The text, told once its last part arrived.
     * @return {@code false} if the part is invalid where it arrives: the text received so far is dropped.
     */
    boolean receive(Part part, TextInput input)
    {
        final boolean valid = isValid(part);
        if (valid)
        {
            if (bytes == null)
            {
                bytes = new ByteArrayOutputStream(Math.min(part.getCount(), 2) * SessionProtocol.PART_SIZE);
                transfer = part.getTransfer();
            }
            bytes.write(part.getBytes(), 0, part.getBytes().length);
            next = part.getIndex() + 1;
            if (next == part.getCount())
            {
                final byte[] text = bytes.toByteArray();
                clear();
                input.text(part.getKind(), part.getNumber(), text);
            }
        }
        else
        {
            clear();
        }
        return valid;
    }

    /**
     * Drops the text received so far.
     */
    void clear()
    {
        bytes = null;
        next = 0;
    }

    /**
     * Receives a whole text.
     */
    @FunctionalInterface
    interface TextInput
    {
        /**
         * Receives a text.
         *
         * @param kind The kind of the text.
         * @param number The number of the group of the editor, {@code 0} for any other text.
         * @param text The UTF-8 bytes of the text, owned by the receiver.
         */
        void text(int kind, int number, byte[] text);
    }
}
