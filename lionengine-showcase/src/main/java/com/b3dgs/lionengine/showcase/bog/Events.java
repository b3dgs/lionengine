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
package com.b3dgs.lionengine.showcase.bog;

import java.util.Arrays;

import com.b3dgs.lionengine.network.Delivery;
import com.b3dgs.lionengine.network.MessageCodec;
import com.b3dgs.lionengine.network.MessageType;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * The events of a step that the view hears and shows (ADR-0272, "World, steps and orders"): each a kind, the side it
 * concerns and a place, in arrays reused at every step, so that nothing is allocated. An event is an order refused, a
 * moment of the economy, a blow, a shot, a hit, a death or a fall (ADR-0286), or a message of a side (from
 * {@value #FIRST_MESSAGE}).
 *
 * <p>
 * In network play the events of each step of the server go to every player as {@code bog:events} ({@link #TYPE}),
 * unreliably: a lost one is not heard (ADR-0288). Encoding: the count (a varint, at most {@value #MAX_SENT}, the
 * first ones of the step), then each event as its kind and side (a byte each) and its place as two {@code float}
 * values, enough for a sound or a particle.
 * </p>
 *
 * @since 11.0.0
 */
public final class Events
{
    /** The message type, registered after the replication of the schema on both sides. */
    public static final MessageType<Events> TYPE = new MessageType<>("bog:events", Delivery.UNRELIABLE, new Codec());
    /** The most events of a step sent, within one datagram. */
    public static final int MAX_SENT = 64;

    /** An order refused: nothing changed (a sound and, with a message event, a text for its side). */
    public static final int REFUSED = 0;
    /** A stroke on a tree: one wood taken. */
    public static final int STROKE = 1;
    /** A tree felled, its cell opened. */
    public static final int FELLED = 2;
    /** Gold dropped at a town hall. */
    public static final int GOLD_DROPPED = 3;
    /** Wood dropped at a town hall. */
    public static final int WOOD_DROPPED = 4;
    /** A worker gone into a mine. */
    public static final int ENTERED = 5;
    /** A worker out of a mine with gold. */
    public static final int GLINT = 6;
    /** A hammer stroke on a site. */
    public static final int HAMMER = 7;
    /** A site started on its footprint. */
    public static final int STARTED = 8;
    /** A building complete. */
    public static final int BUILT = 9;
    /** A unit trained, out of its building. */
    public static final int TRAINED = 10;
    /** A mine caved in, its gold gone. */
    public static final int CAVED = 11;
    /** A building placed: the order to build it accepted. */
    public static final int PLACED = 12;
    /** A blow of a goblin, at the attacker: the cleaver. */
    public static final int CLEAVER = 13;
    /** A blow of a skeleton, at the attacker: the sword. */
    public static final int SWORD = 14;
    /** A sling stone that leaves, at the slinger. */
    public static final int SLING = 15;
    /** An arrow that leaves, at the archer. */
    public static final int BOW = 16;
    /** A goblin hurt, at it: its side the side of the goblin. */
    public static final int HIT_FLESH = 17;
    /** A skeleton hurt, at it. */
    public static final int HIT_BONE = 18;
    /** A building or a site hurt, at its middle. */
    public static final int HIT_BUILDING = 19;
    /** A sling stone that hits or falls, where it lands. */
    public static final int PEBBLE = 20;
    /** A goblin that dies, at its feet. */
    public static final int GOBLIN_DEATH = 21;
    /** A skeleton that falls apart, at its feet. */
    public static final int SKELETON_DEATH = 22;
    /** A building or a site that falls, at its middle. */
    public static final int FALLEN = 23;
    /**
     * An enemy its side sees hurt one of its buildings or workers (ADR-0287): the side hurt and the place of the
     * blow, heard by its computer player; no sound, no particle.
     */
    static final int ASSAULT = 24;
    /** The first message of a side: the kinds from it are texts shown to the side. */
    public static final int FIRST_MESSAGE = 32;
    /** Message: the side lacks gold. */
    static final int NOT_ENOUGH_GOLD = FIRST_MESSAGE;
    /** Message: the side lacks wood. */
    static final int NOT_ENOUGH_WOOD = NOT_ENOUGH_GOLD + 1;
    /** Message: a training waits for food. */
    static final int NOT_ENOUGH_FOOD = NOT_ENOUGH_WOOD + 1;
    /** Message: a footprint that cannot be built. */
    public static final int CANNOT_BUILD = NOT_ENOUGH_FOOD + 1;
    /** Message: a site cancelled after waiting for its footprint. */
    static final int IN_THE_WAY = CANNOT_BUILD + 1;
    /** Message: a mine with workers inside caved in. */
    static final int EXHAUSTED = IN_THE_WAY + 1;
    /** Message: a unit trained. */
    static final int TRAINING_COMPLETE = EXHAUSTED + 1;
    /** Message: a building complete. */
    public static final int CONSTRUCTION_COMPLETE = TRAINING_COMPLETE + 1;
    /** Message: a unit or a building of the side was hurt, at most once every {@value Combat#ALARM} s. */
    public static final int UNDER_ATTACK = CONSTRUCTION_COMPLETE + 1;
    /** The keys of the texts of the messages, by kind from {@value #FIRST_MESSAGE}. */
    private static final String[] MESSAGES =
    {
        "message.gold", "message.wood", "message.food", "message.cannot_build", "message.in_the_way",
        "message.exhausted", "message.trained", "message.built", "message.attacked"
    };
    /** Events kept at first; the arrays grow beyond. */
    private static final int CAPACITY = 32;

    /** The kind of each event. */
    private int[] kinds = new int[CAPACITY];
    /** The side of each event. */
    private int[] sides = new int[CAPACITY];
    /** The horizontal coordinate of each event, in meters. */
    private double[] xs = new double[CAPACITY];
    /** The vertical coordinate of each event, in meters. */
    private double[] ys = new double[CAPACITY];
    /** Number of events of the step. */
    private int count;

    /**
     * Creates the events, none.
     */
    public Events()
    {
        super();
    }

    /**
     * Forgets the events of the previous step.
     */
    public void clear()
    {
        count = 0;
    }

    /**
     * Adds an event.
     *
     * @param kind The kind, such as {@link #REFUSED}.
     * @param side The side it concerns.
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     */
    public void add(int kind, int side, double x, double y)
    {
        if (count == kinds.length)
        {
            kinds = Arrays.copyOf(kinds, count * 2);
            sides = Arrays.copyOf(sides, count * 2);
            xs = Arrays.copyOf(xs, count * 2);
            ys = Arrays.copyOf(ys, count * 2);
        }
        kinds[count] = kind;
        sides[count] = side;
        xs[count] = x;
        ys[count] = y;
        count++;
    }

    /**
     * Returns the number of events of the step.
     *
     * @return The count.
     */
    public int getCount()
    {
        return count;
    }

    /**
     * Returns the kind of an event.
     *
     * @param index The rank of the event in the step.
     * @return The kind.
     */
    public int getKind(int index)
    {
        return kinds[index];
    }

    /**
     * Returns the side of an event.
     *
     * @param index The rank of the event in the step.
     * @return The side.
     */
    public int getSide(int index)
    {
        return sides[index];
    }

    /**
     * Returns the horizontal coordinate of an event.
     *
     * @param index The rank of the event in the step.
     * @return The coordinate, in meters.
     */
    public double getX(int index)
    {
        return xs[index];
    }

    /**
     * Returns the vertical coordinate of an event.
     *
     * @param index The rank of the event in the step.
     * @return The coordinate, in meters.
     */
    public double getY(int index)
    {
        return ys[index];
    }

    /**
     * Tells whether an event kind is a message of a side.
     *
     * @param kind The kind.
     * @return {@code true} for a message.
     */
    public static boolean isMessage(int kind)
    {
        return kind >= FIRST_MESSAGE && kind < FIRST_MESSAGE + MESSAGES.length;
    }

    /**
     * Tells whether an event is a blow or a shot.
     *
     * @param kind The kind of the event.
     * @return {@code true} for a blow or a shot that leaves.
     */
    public static boolean isFight(int kind)
    {
        return kind >= CLEAVER && kind <= BOW;
    }

    /**
     * Returns the key of the text of a message.
     *
     * @param kind The kind of a message ({@link #isMessage(int)}).
     * @return The key of its text.
     */
    public static String getMessageKey(int kind)
    {
        return MESSAGES[kind - FIRST_MESSAGE];
    }

    /**
     * Adds the events of another list after these.
     *
     * @param other The events added.
     */
    public void addAll(Events other)
    {
        for (int i = 0; i < other.count; i++)
        {
            add(other.kinds[i], other.sides[i], other.xs[i], other.ys[i]);
        }
    }

    /**
     * Reads an event; fails the reader on a kind or a side out of range and a place not finite.
     *
     * @param reader The reader.
     * @param events The events read into.
     */
    static void readEvent(NetReader reader, Events events)
    {
        final int kind = Codecs.readSmall(reader, UNDER_ATTACK);
        final int side = Codecs.readSmall(reader, Side.COUNT);
        final float x = reader.readFloat();
        final float y = reader.readFloat();
        if (!Float.isFinite(x) || !Float.isFinite(y))
        {
            reader.fail();
        }
        events.add(kind, side, x, y);
    }

    /**
     * The codec of the events of a step; refuses a count above {@value #MAX_SENT}, a side out of range and a place
     * not finite.
     */
    private static final class Codec implements MessageCodec<Events>
    {
        /**
         * Creates the codec.
         */
        Codec()
        {
            super();
        }

        @Override
        public void write(NetWriter writer, Events message)
        {
            final int sent = Math.min(MAX_SENT, message.count);
            writer.writeVarInt(sent);
            for (int i = 0; i < sent; i++)
            {
                Codecs.writeSmall(writer, message.kinds[i]);
                Codecs.writeSmall(writer, message.sides[i]);
                writer.writeFloat((float) message.xs[i]);
                writer.writeFloat((float) message.ys[i]);
            }
        }

        @Override
        public Events read(NetReader reader)
        {
            final int count = reader.readVarInt();
            if (count < 0 || count > MAX_SENT)
            {
                reader.fail();
            }
            final Events events = new Events();
            for (int i = 0; i < count && !reader.hasFailed(); i++)
            {
                readEvent(reader, events);
            }
            return events;
        }
    }
}
