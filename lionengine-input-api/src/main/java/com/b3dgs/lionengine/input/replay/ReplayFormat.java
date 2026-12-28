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
package com.b3dgs.lionengine.input.replay;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.CRC32;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionFrame;
import com.b3dgs.lionengine.input.ActionKind;

/**
 * The file of a replay (REQ-DET-004, ADR-0560), big-endian.
 *
 * <p>
 * The bytes {@code LERP}, the version of the format, the texts of the information (game, version, setup), the seed, the
 * bits of the step duration, the players, the actions (count, then id, kind and name), the number of steps, the steps,
 * and the CRC32 of all that. A text is the count of its UTF-8 bytes then these bytes; a count takes 7 bits per byte,
 * the lowest first.
 * </p>
 *
 * <p>
 * A step starts with its flags: {@link #INPUTS}, for each player the count of the actions that changed since the step
 * before, then for each its rank in the actions and its value (the 3 state bits of a digital one, the exact
 * {@code double} of an analog one); {@link #COMMANDS}, the count of the commands, then for each its player, its length
 * and its bytes; {@link #HASH}, the hash of the state after the step. The flags {@code 0} are followed by a count of
 * steps in a row where nothing changed.
 * </p>
 */
final class ReplayFormat
{
    /** Flag of a step where an action changed. */
    static final int INPUTS = 1;
    /** Flag of a step with commands. */
    static final int COMMANDS = 1 << 1;
    /** Flag of a step with the hash of the state. */
    static final int HASH = 1 << 2;
    /** The first bytes of the file. */
    private static final int MAGIC = 0x4C455250;
    /** The version of the format. */
    private static final int VERSION = 1;
    /** The fewest bytes of a file: its first bytes, its version and its checksum. */
    private static final int MIN_SIZE = Integer.BYTES + 1 + Integer.BYTES;
    /** State bit: down. */
    private static final int DOWN = 1;
    /** State bit: pressed. */
    private static final int PRESSED = 1 << 1;
    /** State bit: released. */
    private static final int RELEASED = 1 << 2;

    /**
     * Private constructor.
     */
    private ReplayFormat()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Encodes a replay.
     *
     * @param info The information.
     * @param steps The number of steps.
     * @param body The bytes of the steps.
     * @return The file.
     */
    static byte[] encode(ReplayInfo info, int steps, byte[] body)
    {
        final ReplayWriter writer = new ReplayWriter();
        writer.writeInt(MAGIC);
        writer.writeByte(VERSION);
        writer.writeText(info.game());
        writer.writeText(info.version());
        writer.writeText(info.setup());
        writer.writeLong(info.seed());
        writer.writeLong(Double.doubleToLongBits(info.stepSeconds()));
        writer.writeCount(info.players());
        writer.writeCount(info.actions().size());
        for (final Action action : info.actions())
        {
            writer.writeCount(action.id());
            writer.writeByte(Boolean.compare(action.kind() == ActionKind.ANALOG, false));
            writer.writeText(action.name());
        }
        writer.writeCount(steps);
        writer.writeBytes(body, 0, body.length);
        writer.writeInt(checksum(writer.toArray(), writer.getSize()));
        return writer.toArray();
    }

    /**
     * Decodes a replay and reads all its steps once.
     *
     * @param data The file.
     * @return The replay.
     * @throws IllegalArgumentException If the data is not a replay, is of another version of the format, or is cut or
     *             altered.
     */
    static Replay decode(byte[] data)
    {
        if (data.length < MIN_SIZE || new ReplayCursor(data, data.length).readInt() != MAGIC)
        {
            throw new IllegalArgumentException("Not a replay");
        }
        final int end = data.length - Integer.BYTES;
        final ReplayCursor content = new ReplayCursor(data, end);
        content.readInt();
        final int version = content.readByte();
        if (version != VERSION)
        {
            throw new IllegalArgumentException("Unknown version of the replay format: " + version);
        }
        if (checksum(data, end) != ByteBuffer.wrap(data).getInt(end))
        {
            throw new IllegalArgumentException("Replay cut or altered");
        }
        final ReplayInfo info = readInfo(content);
        final int steps = content.readCount(Integer.MAX_VALUE);
        final Replay replay = new Replay(info, steps, content.readRest());
        replay.check();
        return replay;
    }

    /**
     * Writes the actions of a player that changed.
     *
     * @param writer The destination.
     * @param before The frame of the step before, which takes the values of the other one.
     * @param now The frame of the step.
     */
    static void writeChanges(ReplayWriter writer, ActionFrame before, ActionFrame now)
    {
        final List<Action> actions = now.getActions();
        int count = 0;
        for (int i = 0; i < actions.size(); i++)
        {
            count += Boolean.compare(getValue(before, actions.get(i)) != getValue(now, actions.get(i)), false);
        }
        writer.writeCount(count);
        for (int i = 0; i < actions.size(); i++)
        {
            final Action action = actions.get(i);
            final long value = getValue(now, action);
            if (value != getValue(before, action))
            {
                writer.writeCount(i);
                if (action.kind() == ActionKind.DIGITAL)
                {
                    writer.writeByte((int) value);
                }
                else
                {
                    writer.writeLong(value);
                }
            }
        }
        before.copy(now);
    }

    /**
     * Reads the actions of a player that changed.
     *
     * @param cursor The source.
     * @param frame The frame to change.
     * @throws IllegalArgumentException If a value is one that no recorder writes.
     */
    static void readChanges(ReplayCursor cursor, ActionFrame frame)
    {
        final List<Action> actions = frame.getActions();
        final int count = cursor.readCount(actions.size());
        for (int i = 0; i < count; i++)
        {
            final Action action = actions.get(cursor.readCount(actions.size() - 1));
            if (action.kind() == ActionKind.DIGITAL)
            {
                final int bits = cursor.readByte();
                cursor.check(bits <= (DOWN | PRESSED | RELEASED));
                frame.setDigital(action, (bits & DOWN) != 0, (bits & PRESSED) != 0, (bits & RELEASED) != 0);
            }
            else
            {
                frame.setValue(action, Double.longBitsToDouble(cursor.readLong()));
            }
        }
    }

    /**
     * Returns the value of an action as it is written.
     *
     * @param frame The frame.
     * @param action The action.
     * @return The state bits of a digital action, the bits of the value of an analog one.
     */
    private static long getValue(ActionFrame frame, Action action)
    {
        final long value;
        if (action.kind() == ActionKind.DIGITAL)
        {
            value = (long) Boolean.compare(frame.isDown(action), false) * DOWN
                    + Boolean.compare(frame.wasPressed(action), false) * PRESSED
                    + Boolean.compare(frame.wasReleased(action), false) * RELEASED;
        }
        else
        {
            value = Double.doubleToLongBits(frame.getValue(action));
        }
        return value;
    }

    /**
     * Reads the information.
     *
     * @param cursor The source.
     * @return The information.
     * @throws IllegalArgumentException If a value is invalid.
     */
    private static ReplayInfo readInfo(ReplayCursor cursor)
    {
        final String game = cursor.readText();
        final String version = cursor.readText();
        final String setup = cursor.readText();
        final long seed = cursor.readLong();
        final double stepSeconds = Double.longBitsToDouble(cursor.readLong());
        final int players = cursor.readCount(ReplayInfo.MAX_PLAYERS);
        final int count = cursor.readCount(Action.MAX_ID + 1);
        final List<Action> actions = new ArrayList<>(count);
        for (int i = 0; i < count; i++)
        {
            final int id = cursor.readCount(Action.MAX_ID);
            final ActionKind kind = cursor.readByte() == 0 ? ActionKind.DIGITAL : ActionKind.ANALOG;
            actions.add(new Action(id, cursor.readText(), kind));
        }
        return new ReplayInfo(game, version, setup, seed, stepSeconds, players, actions);
    }

    /**
     * Returns the checksum of bytes.
     *
     * @param data The bytes.
     * @param length The number of bytes.
     * @return The CRC32.
     */
    private static int checksum(byte[] data, int length)
    {
        final CRC32 crc = new CRC32();
        crc.update(data, 0, length);
        return (int) crc.getValue();
    }
}
