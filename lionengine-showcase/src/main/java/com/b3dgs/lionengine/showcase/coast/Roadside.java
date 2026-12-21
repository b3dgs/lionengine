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
package com.b3dgs.lionengine.showcase.coast;

/**
 * What stands beside the road: at most one object on each side of a segment, and the gantries over the lines
 * (ADR-0454).
 *
 * <p>
 * The objects are placed once from the road and a fixed sequence of numbers, so every run meets the same ones: palms,
 * umbrellas, bushes and billboards along the seaside, cacti, rocks and pillars in the canyon, lamps, bollards, houses
 * and cranes in the harbor. A marked bend has its warnings on its outer side, pointing the way it turns. Immutable once
 * built.
 * </p>
 */
final class Roadside
{
    /** Side of the road: the left. */
    static final int LEFT = 0;
    /** Side of the road: the right. */
    static final int RIGHT = 1;
    /** Distance of the posts of a gantry from the axis, in meters. */
    static final double POST = 7.0;
    /** Half the width of a post of a gantry, in meters. */
    static final double POST_HALF = 0.3;

    /** Bend from which a segment has warnings, in meters of drift per segment squared. */
    private static final double MARKED_BEND = 0.045;
    /** Segments between two warnings of a bend. */
    private static final int SIGN_EVERY = 4;
    /** Distance of a warning from the axis. */
    private static final double SIGN_X = 7.6;
    /** Distance of a lamp from the axis. */
    private static final double LAMP_X = 7.4;
    /** Segments between two lamps of one side. */
    private static final int LAMP_EVERY = 10;
    /** Segments without objects at each end of the road. */
    private static final int CLEAR = 4;
    /** Multiplier of the sequence of numbers. */
    private static final long MULTIPLIER = 6364136223846793005L;
    /** Increment of the sequence of numbers. */
    private static final long INCREMENT = 1442695040888963407L;
    /** Bits dropped from a number of the sequence. */
    private static final int SHIFT = 33;
    /** First number of the sequence. */
    private static final long SEED = 20261221L;
    /** Objects of the left of the seaside, between the road and the sea, with their distance from the axis. */
    private static final Spot[] SEA_SIDE =
    {
        new Spot(Prop.PALM, 8.4), new Spot(Prop.UMBRELLA, 8.8), new Spot(Prop.PALM_SMALL, 8.0),
        new Spot(Prop.UMBRELLA, 9.2)
    };
    /** Objects of the right of the seaside. */
    private static final Spot[] DUNE_SIDE =
    {
        new Spot(Prop.PALM, 8.6), new Spot(Prop.BUSH, 8.2), new Spot(Prop.PALM_SMALL, 9.4),
        new Spot(Prop.BILLBOARD_A, 12.5), new Spot(Prop.BUSH, 10.0), new Spot(Prop.PALM, 11.0),
        new Spot(Prop.BILLBOARD_B, 12.5), new Spot(Prop.PALM_SMALL, 8.4)
    };
    /** Objects of both sides of the canyon. */
    private static final Spot[] CANYON_SIDE =
    {
        new Spot(Prop.CACTUS, 8.4), new Spot(Prop.ROCK, 8.8), new Spot(Prop.BUTTE, 13.5),
        new Spot(Prop.DEAD_TREE, 9.0), new Spot(Prop.ROCK, 10.5), new Spot(Prop.CACTUS, 10.0),
        new Spot(Prop.BUTTE, 16.0)
    };
    /** Objects of the left of the harbor, on the quay. */
    private static final Spot[] QUAY_SIDE =
    {
        new Spot(Prop.BOLLARD, 9.2)
    };
    /** Objects of the right of the harbor, the town. */
    private static final Spot[] TOWN_SIDE =
    {
        new Spot(Prop.HOUSE, 12.5), new Spot(Prop.TOWER, 12.0), new Spot(Prop.HOUSE, 13.5),
        new Spot(Prop.CRANE, 15.0), new Spot(Prop.TOWER, 13.0)
    };
    /** Segments between two objects of each side, by stretch then side. */
    private static final int[][] EVERY =
    {
        {5, 3}, {3, 3}, {4, 6}
    };

    /** Object of each side of each segment, {@code null} for none: the left one then the right one. */
    private final Prop[] props;
    /** Distance of each object from the axis, negative to the left. */
    private final double[] offsets;
    /** Gantry of each line. */
    private final Prop[] gantries = new Prop[Course.LINES];
    /** Segment of each line. */
    private final int[] lines = new int[Course.LINES];
    /** Last number of the sequence. */
    private long sequence = SEED;

    /**
     * Places the objects along a road.
     *
     * @param course The road.
     */
    Roadside(Course course)
    {
        final int count = course.getSegmentCount();
        props = new Prop[count * 2];
        offsets = new double[count * 2];
        for (int line = 0; line < Course.LINES; line++)
        {
            lines[line] = course.getLineSegment(line);
            gantries[line] = Prop.GANTRY_CHECK;
        }
        gantries[0] = Prop.GANTRY_START;
        gantries[Course.STAGES] = Prop.GANTRY_GOAL;
        for (int segment = CLEAR; segment < count - CLEAR; segment++)
        {
            if (getGantry(segment) == null)
            {
                place(course, segment);
            }
        }
    }

    /**
     * Places the objects of a segment.
     *
     * @param course The road.
     * @param segment The segment.
     */
    private void place(Course course, int segment)
    {
        final int stage = course.getStage(segment * Tuning.SEGMENT);
        final double bend = course.getBend(segment);
        if (Math.abs(bend) >= MARKED_BEND)
        {
            if (segment % SIGN_EVERY == 0)
            {
                final int side = bend > 0.0 ? LEFT : RIGHT;
                set(segment, side, bend > 0.0 ? Prop.SIGN_RIGHT : Prop.SIGN_LEFT, SIGN_X);
            }
        }
        else if (stage == Course.STAGES - 1 && segment % (LAMP_EVERY / 2) == 0)
        {
            final int side = segment % LAMP_EVERY == 0 ? LEFT : RIGHT;
            set(segment, side, side == LEFT ? Prop.LAMP_LEFT : Prop.LAMP_RIGHT, LAMP_X);
        }
        else
        {
            scatter(segment, stage, LEFT);
            scatter(segment, stage, RIGHT);
        }
    }

    /**
     * Places the object of a side of a segment, where its stretch has one.
     *
     * @param segment The segment.
     * @param stage The stretch of the segment.
     * @param side The side.
     */
    private void scatter(int segment, int stage, int side)
    {
        final Spot[] choices = getChoices(stage, side);
        final int number = next();
        if ((segment + side) % EVERY[stage][side] == 0)
        {
            final Spot choice = choices[number % choices.length];
            set(segment, side, choice.prop(), choice.distance());
        }
    }

    /**
     * Returns the objects of a side of a stretch.
     *
     * @param stage The stretch.
     * @param side The side.
     * @return The objects, each with its distance from the axis.
     */
    private static Spot[] getChoices(int stage, int side)
    {
        final Spot[] choices;
        if (stage == 0)
        {
            choices = side == LEFT ? SEA_SIDE : DUNE_SIDE;
        }
        else if (stage == 1)
        {
            choices = CANYON_SIDE;
        }
        else
        {
            choices = side == LEFT ? QUAY_SIDE : TOWN_SIDE;
        }
        return choices;
    }

    /**
     * Sets the object of a side of a segment.
     *
     * @param segment The segment.
     * @param side The side.
     * @param prop The object.
     * @param distance Its distance from the axis, positive.
     */
    private void set(int segment, int side, Prop prop, double distance)
    {
        props[segment * 2 + side] = prop;
        offsets[segment * 2 + side] = side == LEFT ? -distance : distance;
    }

    /**
     * Returns the next number of the sequence.
     *
     * @return A number, positive or zero.
     */
    private int next()
    {
        sequence = sequence * MULTIPLIER + INCREMENT;
        return (int) (sequence >>> SHIFT);
    }

    /**
     * Returns the object of a side of a segment.
     *
     * @param segment The segment; one outside the road has no object.
     * @param side The side, {@link #LEFT} or {@link #RIGHT}.
     * @return The object, {@code null} for none.
     */
    Prop getProp(int segment, int side)
    {
        final int index = segment * 2 + side;
        return index >= 0 && index < props.length ? props[index] : null;
    }

    /**
     * Returns the place of the object of a side of a segment.
     *
     * @param segment The segment, with an object on that side.
     * @param side The side, {@link #LEFT} or {@link #RIGHT}.
     * @return Its distance from the axis, in meters, negative to the left.
     */
    double getX(int segment, int side)
    {
        return offsets[segment * 2 + side];
    }

    /**
     * Returns the gantry of a segment.
     *
     * @param segment The segment.
     * @return The gantry of the line the segment starts, {@code null} for a segment without a line.
     */
    Prop getGantry(int segment)
    {
        Prop gantry = null;
        for (int line = 0; line < Course.LINES; line++)
        {
            if (lines[line] == segment)
            {
                gantry = gantries[line];
            }
        }
        return gantry;
    }

    /**
     * An object a stretch may place on one of its sides.
     *
     * @param prop The object.
     * @param distance Its distance from the axis, in meters, positive.
     */
    private record Spot(Prop prop, double distance)
    {
    }
}
