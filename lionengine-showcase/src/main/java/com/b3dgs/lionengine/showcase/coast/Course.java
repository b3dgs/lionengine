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
 * The road: its bends and its heights, segment by segment, and the lines painted across it, the start, the two
 * checkpoints and the goal (ADR-0455).
 *
 * <p>
 * The road is built once from three lists of sections, one per stretch: the seaside, the canyon and the harbor. A
 * section is a number of segments entering a bend, holding it and leaving it, the bend itself, in thousandths of a
 * meter of drift per segment squared and positive to the right, and the height the road gains over the section, in
 * meters. A straight is a section whose bend is {@code 0}. The bend eases in and out and the height follows a smooth
 * step, so that neither jumps from a segment to the next. The first line is the start; each stretch ends on a line, the
 * last one on the goal, and a run-out follows it. Immutable once built: the same road at each run.
 * </p>
 *
 * @since 11.0.0
 */
public final class Course
{
    /** Number of stretches. */
    public static final int STAGES = 3;
    /** Number of lines: the start, two checkpoints and the goal. */
    public static final int LINES = STAGES + 1;
    /** Length of a line painted across the road, in meters. */
    static final double LINE_LENGTH = 4.0;

    /** Segment of the start line. */
    private static final int START_SEGMENT = 12;
    /** Segments after the goal. */
    private static final int RUN_OUT = 160;
    /** Bend of a section, in meters per segment squared, for one unit of its list. */
    private static final double BEND_UNIT = 0.001;
    /** Height a section gains, in meters, for one unit of its list. */
    private static final double RISE_UNIT = 1.1;
    /** Smooth step: the factor of its square. */
    private static final double SMOOTH_SQUARE = 3.0;
    /** Sections of the seaside: enter, hold, leave, bend, rise. */
    private static final int[][] SEASIDE =
    {
        {0, 34, 0, 0, 0}, {20, 30, 20, 30, 0}, {0, 25, 0, 0, 6}, {20, 40, 20, -60, 0}, {0, 30, 0, 0, -6},
        {20, 30, 20, 60, 10}, {15, 20, 15, -60, 0}, {15, 20, 15, 60, 0}, {0, 40, 0, 0, -10}, {25, 60, 25, -40, 4},
        {0, 30, 0, 0, 8}, {20, 25, 20, 90, -4}, {0, 46, 0, 0, -8}
    };
    /** Sections of the canyon. */
    private static final int[][] CANYON =
    {
        {0, 30, 0, 0, 12}, {20, 30, 20, -80, 6}, {0, 20, 0, 0, -14}, {20, 25, 20, 90, 8}, {15, 15, 15, -90, 0},
        {0, 30, 0, 0, 16}, {25, 50, 25, 50, -10}, {0, 24, 0, 0, -12}, {20, 30, 20, -100, 6}, {15, 20, 15, 80, 0},
        {0, 36, 0, 0, 14}, {20, 40, 20, -60, -12}, {20, 20, 20, 100, 0}, {0, 40, 0, 0, -14}
    };
    /** Sections of the harbor. */
    private static final int[][] HARBOR =
    {
        {0, 40, 0, 0, 0}, {30, 60, 30, 40, 0}, {0, 30, 0, 0, 10}, {0, 30, 0, 0, -10}, {25, 40, 25, -70, 0},
        {0, 26, 0, 0, 0}, {15, 20, 15, 90, 0}, {15, 20, 15, -90, 0}, {0, 40, 0, 0, 8}, {30, 50, 30, 50, -8},
        {20, 25, 20, -100, 0}, {0, 30, 0, 0, 6}, {20, 30, 20, 80, -6}, {0, 44, 0, 0, 0}
    };
    /** Index of the segments entering the bend in a section. */
    private static final int ENTER = 0;
    /** Index of the segments holding the bend in a section. */
    private static final int HOLD = 1;
    /** Index of the segments leaving the bend in a section. */
    private static final int LEAVE = 2;
    /** Index of the bend in a section. */
    private static final int BEND = 3;
    /** Index of the rise in a section. */
    private static final int RISE = 4;

    /**
     * Counts the segments of a list of sections.
     *
     * @param sections The sections.
     * @return The number of segments.
     */
    private static int count(int[]... sections)
    {
        int total = 0;
        for (final int[] section : sections)
        {
            total += section[ENTER] + section[HOLD] + section[LEAVE];
        }
        return total;
    }

    /**
     * Eases a value between {@code 0} and {@code 1}: slow at both ends.
     *
     * @param t The position, in {@code [0, 1]}.
     * @return The eased position.
     */
    private static double smooth(double t)
    {
        return t * t * (SMOOTH_SQUARE - 2.0 * t);
    }

    /** Bend of each segment, in meters of drift per segment squared, positive to the right. */
    private final double[] bends;
    /** Height of the road at the start of each segment, one more than the segments, in meters. */
    private final double[] heights;
    /** Segment of each line: the start, the checkpoints and the goal. */
    private final int[] lineSegments = new int[LINES];
    /** Number of segments written so far, then the number of segments. */
    private int size;

    /**
     * Builds the road.
     */
    public Course()
    {
        final int total = count(SEASIDE) + count(CANYON) + count(HARBOR) + RUN_OUT;
        bends = new double[total];
        heights = new double[total + 1];
        lineSegments[0] = START_SEGMENT;
        lineSegments[1] = add(SEASIDE);
        lineSegments[2] = add(CANYON);
        lineSegments[STAGES] = add(HARBOR);
        final int[] end =
        {
            0, RUN_OUT, 0, 0, 0
        };
        add(end);
    }

    /**
     * Adds the sections of a stretch after the segments written so far.
     *
     * @param sections The sections.
     * @return The segment that follows them.
     */
    private int add(int[]... sections)
    {
        for (final int[] section : sections)
        {
            final int length = section[ENTER] + section[HOLD] + section[LEAVE];
            final double bend = section[BEND] * BEND_UNIT;
            final double base = heights[size];
            final double rise = section[RISE] * RISE_UNIT;
            for (int i = 0; i < length; i++)
            {
                bends[size + i] = bend * ease(section, i);
                heights[size + i + 1] = base + rise * smooth((i + 1.0) / length);
            }
            size += length;
        }
        return size;
    }

    /**
     * Returns how much of its bend a section holds at one of its segments.
     *
     * @param section The section.
     * @param index The segment in the section, from {@code 0}.
     * @return The part of the bend, in {@code [0, 1]}.
     */
    private static double ease(int[] section, int index)
    {
        final int enter = section[ENTER];
        final int leaving = index - enter - section[HOLD];
        final double part;
        if (index < enter)
        {
            part = smooth((index + 1.0) / enter);
        }
        else if (leaving >= 0)
        {
            part = 1.0 - smooth((leaving + 1.0) / section[LEAVE]);
        }
        else
        {
            part = 1.0;
        }
        return part;
    }

    /**
     * Returns the number of segments.
     *
     * @return The number of segments of the road, its run-out included.
     */
    public int getSegmentCount()
    {
        return size;
    }

    /**
     * Returns the segment of a distance, kept on the road.
     *
     * @param z The distance from the first meter of the road.
     * @return The segment, in {@code [0, getSegmentCount())}.
     */
    public int getSegment(double z)
    {
        return Math.clamp((long) Math.floor(z / Tuning.SEGMENT), 0, size - 1);
    }

    /**
     * Returns the bend of a segment.
     *
     * @param segment The segment; one outside the road is straight.
     * @return The bend, in meters of drift per segment squared, positive to the right.
     */
    public double getBend(int segment)
    {
        return segment >= 0 && segment < size ? bends[segment] : 0.0;
    }

    /**
     * Returns the height of the road at the start of a segment.
     *
     * @param segment The segment; one before the road has the height of its first meter, one after it the height of
     *            its last meter.
     * @return The height, in meters.
     */
    public double getHeight(int segment)
    {
        return heights[Math.clamp(segment, 0, size)];
    }

    /**
     * Returns the height of the road at a distance.
     *
     * @param z The distance from the first meter of the road.
     * @return The height, in meters, between the heights of the ends of its segment.
     */
    public double getHeightAt(double z)
    {
        final int segment = getSegment(z);
        final double part = Math.clamp(z / Tuning.SEGMENT - segment, 0.0, 1.0);
        return heights[segment] + (heights[segment + 1] - heights[segment]) * part;
    }

    /**
     * Returns the distance of a line.
     *
     * @param line The line: {@code 0} the start, then the checkpoints, the last one the goal.
     * @return The distance of the line from the first meter of the road.
     */
    public double getLine(int line)
    {
        return lineSegments[line] * Tuning.SEGMENT;
    }

    /**
     * Returns the segment of a line.
     *
     * @param line The line: {@code 0} the start, then the checkpoints, the last one the goal.
     * @return The segment the line starts.
     */
    public int getLineSegment(int line)
    {
        return lineSegments[line];
    }

    /**
     * Returns the distance of the goal.
     *
     * @return The distance of the goal line from the first meter of the road.
     */
    public double getGoal()
    {
        return getLine(STAGES);
    }

    /**
     * Returns the stretch of a distance.
     *
     * @param z The distance from the first meter of the road.
     * @return The stretch, from {@code 0}: the one whose line is not reached yet, the last one after the goal.
     */
    public int getStage(double z)
    {
        int stage = 0;
        while (stage < STAGES - 1 && z >= getLine(stage + 1))
        {
            stage++;
        }
        return stage;
    }

    /**
     * Tells whether a distance is on a line painted across the road.
     *
     * @param z The distance from the first meter of the road.
     * @return The distance into the line, in meters, in {@code [0, LINE_LENGTH)}, or a negative value off the lines.
     */
    public double getLineOffset(double z)
    {
        double offset = -1.0;
        for (int line = 0; line < LINES; line++)
        {
            final double into = z - getLine(line);
            if (into >= 0.0 && into < LINE_LENGTH)
            {
                offset = into;
            }
        }
        return offset;
    }
}
