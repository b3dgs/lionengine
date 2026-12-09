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

import com.b3dgs.lionengine.multiplayer.ReplicatedTrait;
import com.b3dgs.lionengine.multiplayer.TraitCodec;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * The replicated traits of the game and their codecs (ADR-0288): the fields of a unit, a building, a mine, a shot, a
 * body and a side that the view reads, every {@code double} written exactly, no state kept between two calls.
 *
 * <p>
 * The kinds, sides, facings and loads are written as bytes and checked when read: a value out of range, the kind of a
 * building for a unit or the kind of a unit for a building fails the reader ({@link NetReader#fail()}), and so does a
 * {@code double} that is not finite. The view reads only these fields
 * on a client: a unit's kind, side, health, facing, walk and pose time, the load it carries and its amount, its
 * action, whether it is inside a mine, its strike and the time of its attack; a building's kind, side, footprint,
 * health, stage, work, queue and training; a mine's footprint, gold and workers inside; a shot's kind, side and aim; a
 * body's kind, side, facing and age; a side's resources, food, statistics, end and the time of the match. What the
 * rules alone read (paths, targets, timers, the buildings each side has seen) is not written: each player's view sees
 * by its own fog (ADR-0272 decision 4). No codec interpolates: the poses change at the rate of the snapshots, the
 * positions are interpolated by the standard codec of {@code Transformable}.
 * </p>
 */
final class Codecs
{
    /** The unit of a unit object. */
    static final ReplicatedTrait<Unit> UNIT = new ReplicatedTrait<>(Wire.UNIT, Unit.TYPE, new UnitCodec());
    /** The building of a building object. */
    static final ReplicatedTrait<Building> BUILDING = new ReplicatedTrait<>(Wire.BUILDING,
                                                                            Building.TYPE,
                                                                            new BuildingCodec());
    /** The mine of a mine object. */
    static final ReplicatedTrait<Mine> MINE = new ReplicatedTrait<>(Wire.MINE, Mine.TYPE, new MineCodec());
    /** The shot of a shot object. */
    static final ReplicatedTrait<Shot> SHOT = new ReplicatedTrait<>(Wire.SHOT, Shot.TYPE, new ShotCodec());
    /** The body of a body object. */
    static final ReplicatedTrait<Body> BODY = new ReplicatedTrait<>(Wire.BODY, Body.TYPE, new BodyCodec());
    /** The side of a side object. */
    static final ReplicatedTrait<Side> SIDE = new ReplicatedTrait<>(Wire.SIDE, Side.TYPE, new SideCodec());

    /** The kinds, by ordinal. */
    private static final Kind[] KINDS = Kind.values();
    /** The facings, by ordinal. */
    private static final Facing[] FACINGS = Facing.values();
    /** The loads, by ordinal. */
    private static final Load[] LOADS = Load.values();
    /** The factions, by ordinal. */
    private static final Faction[] FACTIONS = Faction.values();
    /** The most actions of a chore. */
    private static final int ACTIONS = Chore.BUILD;
    /** The last stage of a building. */
    private static final int STAGES = Building.GONE;
    /** Mask of a byte read as unsigned. */
    private static final int BYTE = 0xFF;

    /**
     * Reads an enumeration value written as its ordinal, failing the reader when out of range.
     *
     * @param <E> The enumeration.
     * @param reader The reader.
     * @param values The values, by ordinal.
     * @return The value, the first one when out of range.
     */
    static <E> E readValue(NetReader reader, E[] values)
    {
        final int index = reader.readByte() & BYTE;
        E value = values[0];
        if (index < values.length)
        {
            value = values[index];
        }
        else
        {
            reader.fail();
        }
        return value;
    }

    /**
     * Reads the kind of a unit or of a building, failing the reader when it is of the other sort.
     *
     * @param reader The reader.
     * @param unit {@code true} for a unit, {@code false} for a building.
     * @return The kind, the first kind of that sort when refused.
     */
    static Kind readKind(NetReader reader, boolean unit)
    {
        final Kind kind = readValue(reader, KINDS);
        Kind read = kind;
        if (kind.isUnit() != unit)
        {
            reader.fail();
            read = unit ? Kind.GOBLIN_DIGGER : Kind.GREAT_HUT;
        }
        return read;
    }

    /**
     * Reads a number written as a byte, failing the reader when above a maximum.
     *
     * @param reader The reader.
     * @param max The maximum.
     * @return The number, {@code 0} when out of range.
     */
    static int readSmall(NetReader reader, int max)
    {
        final int value = reader.readByte() & BYTE;
        int read = 0;
        if (value <= max)
        {
            read = value;
        }
        else
        {
            reader.fail();
        }
        return read;
    }

    /**
     * Reads a finite {@code double}, failing the reader otherwise.
     *
     * @param reader The reader.
     * @return The value, {@code 0} when not finite.
     */
    static double readFinite(NetReader reader)
    {
        final double value = reader.readDouble();
        double read = 0.0;
        if (Double.isFinite(value))
        {
            read = value;
        }
        else
        {
            reader.fail();
        }
        return read;
    }

    /**
     * Writes a number as a byte.
     *
     * @param writer The writer.
     * @param value The number, in {@code [0, 255]}.
     */
    static void writeSmall(NetWriter writer, int value)
    {
        writer.writeByte((byte) value);
    }

    /**
     * Private constructor.
     */
    private Codecs()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Writes the chore of a unit: its load, the amount carried, its action, inside a mine.
     *
     * @param writer The writer.
     * @param chore The chore.
     */
    static void writeChore(NetWriter writer, Chore chore)
    {
        writeSmall(writer, chore.getLoad().ordinal());
        writer.writeVarInt(chore.getAmount());
        writeSmall(writer, chore.getAction());
        writer.writeBoolean(chore.isHidden());
    }

    /**
     * Reads the chore of a unit; fails the reader on a load or an action out of range.
     *
     * @param reader The reader.
     * @param chore The chore read into.
     */
    static void readChore(NetReader reader, Chore chore)
    {
        final Load load = readValue(reader, LOADS);
        final int amount = reader.readVarInt();
        final int action = readSmall(reader, ACTIONS);
        chore.mirror(load, amount, action, reader.readBoolean());
    }

    /**
     * Writes the queue of a building: its size and the kinds queued.
     *
     * @param writer The writer.
     * @param building The building.
     */
    static void writeQueue(NetWriter writer, Building building)
    {
        writeSmall(writer, building.getQueueSize());
        for (int slot = 0; slot < building.getQueueSize(); slot++)
        {
            writeSmall(writer, building.getQueued(slot).ordinal());
        }
    }

    /**
     * Reads the queue of a building; fails the reader on a size or a kind out of range.
     *
     * @param reader The reader.
     * @param building The building read into, its queue emptied.
     */
    static void readQueue(NetReader reader, Building building)
    {
        final int size = readSmall(reader, Building.QUEUE);
        for (int slot = 0; slot < size; slot++)
        {
            building.enqueue(readKind(reader, true));
        }
    }

    /**
     * Writes the statistics of a side.
     *
     * @param writer The writer.
     * @param side The side.
     */
    static void writeCounts(NetWriter writer, Side side)
    {
        for (int statistic = 0; statistic < Side.STATISTICS; statistic++)
        {
            writer.writeVarInt(side.getCount(statistic));
        }
    }

    /**
     * Reads the statistics of a side.
     *
     * @param reader The reader.
     * @param side The side read into.
     */
    static void readCounts(NetReader reader, Side side)
    {
        for (int statistic = 0; statistic < Side.STATISTICS; statistic++)
        {
            side.setCount(statistic, reader.readVarInt());
        }
    }

    /**
     * The codec of a unit: kind, side, health, facing, walk, pose time, strike, attack time, load, amount, action,
     * inside a mine.
     */
    private static final class UnitCodec implements TraitCodec<Unit>
    {
        /**
         * Creates the codec.
         */
        UnitCodec()
        {
            super();
        }

        @Override
        public void write(Unit trait, NetWriter writer)
        {
            writeSmall(writer, trait.getKind().ordinal());
            writeSmall(writer, trait.getSide());
            writer.writeSignedVarInt(trait.getHealth());
            writeSmall(writer, trait.getFacing().ordinal());
            writer.writeBoolean(trait.isWalking());
            writer.writeDouble(trait.getPoseTime());
            writer.writeBoolean(trait.getFight().isStriking());
            writer.writeDouble(trait.getFight().getTime());
            writeChore(writer, trait.getChore());
        }

        @Override
        public void read(NetReader reader, Unit trait)
        {
            final Kind kind = readKind(reader, true);
            final int side = readSmall(reader, Side.COUNT);
            final int health = reader.readSignedVarInt();
            final Facing facing = readValue(reader, FACINGS);
            final boolean walking = reader.readBoolean();
            final double pose = readFinite(reader);
            trait.mirror(kind, side, health, facing, walking, pose);
            final boolean striking = reader.readBoolean();
            trait.getFight().mirror(striking, readFinite(reader));
            readChore(reader, trait.getChore());
        }
    }

    /**
     * The codec of a building: kind, side, footprint, health, stage, work, training of the head, started, queue.
     */
    private static final class BuildingCodec implements TraitCodec<Building>
    {
        /**
         * Creates the codec.
         */
        BuildingCodec()
        {
            super();
        }

        @Override
        public void write(Building trait, NetWriter writer)
        {
            writeSmall(writer, trait.getKind().ordinal());
            writeSmall(writer, trait.getSide());
            writer.writeSignedVarInt(trait.getCellX());
            writer.writeSignedVarInt(trait.getCellY());
            writer.writeSignedVarInt(trait.getHealth());
            writeSmall(writer, trait.getStage());
            writer.writeDouble(trait.getWork());
            writer.writeDouble(trait.getTraining());
            writer.writeBoolean(trait.isTraining());
            writeQueue(writer, trait);
        }

        @Override
        public void read(NetReader reader, Building trait)
        {
            final Kind kind = readKind(reader, false);
            final int side = readSmall(reader, Side.COUNT);
            final int x = reader.readSignedVarInt();
            trait.mirror(kind, side, x, reader.readSignedVarInt());
            final int health = reader.readSignedVarInt();
            final int stage = readSmall(reader, STAGES);
            final double work = readFinite(reader);
            final double training = readFinite(reader);
            trait.mirror(health, stage, work, training, reader.readBoolean());
            readQueue(reader, trait);
        }
    }

    /**
     * The codec of a mine: footprint, gold left, workers inside.
     */
    private static final class MineCodec implements TraitCodec<Mine>
    {
        /**
         * Creates the codec.
         */
        MineCodec()
        {
            super();
        }

        @Override
        public void write(Mine trait, NetWriter writer)
        {
            writer.writeSignedVarInt(trait.getCellX());
            writer.writeSignedVarInt(trait.getCellY());
            writer.writeVarInt(trait.getGold());
            writer.writeVarInt(trait.getInside());
        }

        @Override
        public void read(NetReader reader, Mine trait)
        {
            final int x = reader.readSignedVarInt();
            final int y = reader.readSignedVarInt();
            final int gold = reader.readVarInt();
            trait.mirror(x, y, gold, reader.readVarInt());
        }
    }

    /**
     * The codec of a shot: kind of the shooter, side, aim.
     */
    private static final class ShotCodec implements TraitCodec<Shot>
    {
        /**
         * Creates the codec.
         */
        ShotCodec()
        {
            super();
        }

        @Override
        public void write(Shot trait, NetWriter writer)
        {
            writeSmall(writer, trait.getKind().ordinal());
            writeSmall(writer, trait.getSide());
            writer.writeDouble(trait.getAimX());
            writer.writeDouble(trait.getAimY());
        }

        @Override
        public void read(NetReader reader, Shot trait)
        {
            final Kind kind = readKind(reader, true);
            final int side = readSmall(reader, Side.COUNT);
            final double x = readFinite(reader);
            final double y = readFinite(reader);
            trait.launch(kind, side, Fight.NONE, Fight.NONE, 0);
            trait.aim(x, y);
        }
    }

    /**
     * The codec of a body: kind, side, facing, age.
     */
    private static final class BodyCodec implements TraitCodec<Body>
    {
        /**
         * Creates the codec.
         */
        BodyCodec()
        {
            super();
        }

        @Override
        public void write(Body trait, NetWriter writer)
        {
            writeSmall(writer, trait.getKind().ordinal());
            writeSmall(writer, trait.getSide());
            writeSmall(writer, trait.getFacing().ordinal());
            writer.writeDouble(trait.getTime());
        }

        @Override
        public void read(NetReader reader, Body trait)
        {
            final Kind kind = readKind(reader, true);
            final int side = readSmall(reader, Side.COUNT);
            final Facing facing = readValue(reader, FACINGS);
            final double time = readFinite(reader);
            trait.lay(kind, side, facing);
            trait.age(time);
        }
    }

    /**
     * The codec of a side: number, faction, gold, wood, food used and provided, statistics, surrender, defeat, time of
     * the match.
     */
    private static final class SideCodec implements TraitCodec<Side>
    {
        /**
         * Creates the codec.
         */
        SideCodec()
        {
            super();
        }

        @Override
        public void write(Side trait, NetWriter writer)
        {
            writeSmall(writer, trait.getNumber());
            writeSmall(writer, trait.getFaction().ordinal());
            writer.writeSignedVarInt(trait.getGold());
            writer.writeSignedVarInt(trait.getWood());
            writer.writeVarInt(trait.getFoodUsed());
            writer.writeVarInt(trait.getFoodProvided());
            writeCounts(writer, trait);
            writer.writeBoolean(trait.hasSurrendered());
            writer.writeBoolean(trait.isDefeated());
            writer.writeDouble(trait.getTime());
        }

        @Override
        public void read(NetReader reader, Side trait)
        {
            final int number = readSmall(reader, Side.COUNT);
            trait.seat(number, readValue(reader, FACTIONS));
            final int gold = reader.readSignedVarInt();
            final int wood = reader.readSignedVarInt();
            final int used = reader.readVarInt();
            trait.mirror(gold, wood, used, reader.readVarInt());
            readCounts(reader, trait);
            final boolean surrendered = reader.readBoolean();
            final boolean defeated = reader.readBoolean();
            trait.mirror(surrendered, defeated, readFinite(reader));
        }
    }
}
