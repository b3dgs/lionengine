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
package com.b3dgs.lionengine.showcase.coast.app;

import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.showcase.coast.Course;
import com.b3dgs.lionengine.showcase.coast.Tuning;

/**
 * The view of the road from behind the roadster: where each stretch of road falls on the screen, and the line table
 * that draws it (ADR-0455, ADR-0256).
 *
 * <p>
 * The camera looks along the road from {@value #CAMERA_HEIGHT} m above it, {@value #CAR_DISTANCE} m behind the
 * roadster, with a focal length of {@value #FOCAL} pixels: a point {@code d} meters ahead is drawn at
 * {@code FOCAL / d} pixels per meter, and the flat ground meets the sky on the screen row {@value #HORIZON}. Each
 * frame, {@link #project(double, double)} walks the {@value #DRAW} segments ahead, from the nearest to the farthest,
 * adding up their bends into the place of the axis and reading their heights, and gives each screen row its piece of
 * road: a row of the road texture chosen by the distance, which makes the road move, read from a start and with a
 * step that give the row its width and its place, which makes its perspective, its bends and its hills. A row a
 * nearer rise hides keeps what it shows, so a crest hides the road behind it, and the row the road never reaches
 * shows nothing. {@link #locate(double, double)} then places what stands on the road: its position on the screen, its
 * scale, and the row below which the ground hides it.
 * </p>
 *
 * <p>
 * Nothing is allocated after the creation. The same camera gives the same table on every platform.
 * </p>
 */
final class Projector
{
    /** Screen row of the horizon of a flat ground. */
    static final int HORIZON = 150;
    /** Focal length of the camera, in pixels. */
    static final double FOCAL = 300.0;
    /** Height of the camera above the road under the roadster, in meters. */
    static final double CAMERA_HEIGHT = 2.6;
    /** Distance of the roadster ahead of the camera, in meters. */
    static final double CAR_DISTANCE = 4.8;
    /** Segments drawn ahead of the camera. */
    static final int DRAW = 100;
    /** Texels of the road texture per meter across the road. */
    static final double TEXELS = 8.0;
    /** Rows of the road texture per stretch. */
    static final int BLOCK = 48;

    /** Nearest distance drawn, in meters. */
    private static final double NEAR = 1.2;
    /** Column of the road texture on the axis of the road. */
    private static final double AXIS = 128.0;
    /** Length of road of a row of the texture, in meters. */
    private static final double ROW_LENGTH = 0.5;
    /** Rows of a period of the road. */
    private static final int PERIOD = 32;
    /** First row of the line painted across the road. */
    private static final int LINE_ROW = 32;
    /** Row of the mean colors of a period, shown where a screen row covers too much road. */
    private static final int FAR_ROW = 40;
    /** Length of road a screen row covers from which it shows the mean colors, in meters. */
    private static final double FAR_SPAN = 7.0;
    /** Middle of a pixel. */
    private static final double HALF = 0.5;
    /** Row of the table that shows nothing. */
    private static final int NO_ROW = -1;

    /** The road. */
    private final Course course;
    /** Width of the frame, in pixels. */
    private final int width;
    /** The line table of the road, one line per row of the frame. */
    private final LineTable table;
    /** Distance of each segment boundary ahead of the camera, in meters. */
    private final double[] depths = new double[DRAW + 1];
    /** Place of the axis of the road at each boundary, to the right of the camera's own axis, in meters. */
    private final double[] centers = new double[DRAW + 1];
    /** Height of the road at each boundary above the camera, in meters: negative under it. */
    private final double[] rises = new double[DRAW + 1];
    /** Screen row from which the ground nearer than each segment hides what stands on it. */
    private final int[] clips = new int[DRAW + 1];
    /** Segment the camera is in, which may be before the road. */
    private int base;
    /** Distance of the camera along the road. */
    private double cameraZ;
    /** Distance of the camera from the axis of the road. */
    private double cameraX;
    /** Highest row of the frame the road reached. */
    private int top;
    /** Horizontal position of the last point located, in pixels. */
    private double screenX;
    /** Vertical position of the last point located, in pixels. */
    private double screenY;
    /** Scale of the last point located, in pixels per meter. */
    private double scale;
    /** Row from which the ground hides the last point located. */
    private int clip;

    /**
     * Creates the view of a road.
     *
     * @param course The road.
     * @param width The width of the frame, in pixels.
     * @param height The height of the frame, in pixels.
     */
    Projector(Course course, int width, int height)
    {
        this.course = course;
        this.width = width;
        table = new LineTable(height);
    }

    /**
     * Places the camera behind the roadster and writes the line table of the road.
     *
     * @param carZ The distance of the roadster along the road.
     * @param carX The distance of the roadster from the axis of the road.
     */
    void project(double carZ, double carX)
    {
        cameraZ = carZ - CAR_DISTANCE;
        cameraX = carX;
        base = (int) Math.floor(cameraZ / Tuning.SEGMENT);
        final double part = cameraZ / Tuning.SEGMENT - base;
        final double cameraY = course.getHeightAt(carZ) + CAMERA_HEIGHT;
        double center = 0.0;
        double drift = -course.getBend(base) * part;
        for (int i = 0; i <= DRAW; i++)
        {
            depths[i] = (i - part) * Tuning.SEGMENT;
            centers[i] = center;
            rises[i] = course.getHeight(base + i) - cameraY;
            center += drift;
            drift += course.getBend(base + i);
        }
        final int lines = table.getLineCount();
        for (int line = 0; line < lines; line++)
        {
            table.set(line, NO_ROW, 0, LineTable.ONE);
        }
        top = lines;
        for (int i = 0; i < DRAW; i++)
        {
            clips[i] = top;
            fill(i);
        }
        clips[DRAW] = top;
    }

    /**
     * Gives a segment the rows of the frame it shows, above the rows nearer segments took.
     *
     * @param index The segment, from the camera.
     */
    private void fill(int index)
    {
        final double far = depths[index + 1];
        if (far > NEAR)
        {
            final double near = Math.max(NEAR, depths[index]);
            final double cut = (near - depths[index]) / Tuning.SEGMENT;
            final double rise = rises[index] + (rises[index + 1] - rises[index]) * cut;
            final double bottom = HORIZON - rise * FOCAL / near;
            final double edge = HORIZON - rises[index + 1] * FOCAL / far;
            final int first = Math.min(top - 1, (int) Math.ceil(bottom - HALF) - 1);
            final int last = Math.max(0, (int) Math.ceil(edge - HALF));
            for (int row = first; row >= last; row--)
            {
                final double along = (bottom - (row + HALF)) / (bottom - edge);
                final double inverse = 1.0 / near + (1.0 / far - 1.0 / near) * along;
                write(row, index, 1.0 / inverse);
            }
            if (last <= first)
            {
                top = last;
            }
        }
    }

    /**
     * Writes the line of a row of the frame.
     *
     * @param row The row of the frame.
     * @param index The segment the row shows.
     * @param depth The distance of the road the row shows, ahead of the camera, in meters.
     */
    private void write(int row, int index, double depth)
    {
        final double part = (depth - depths[index]) / Tuning.SEGMENT;
        final double center = centers[index] + (centers[index + 1] - centers[index]) * part;
        final double pixels = FOCAL / depth;
        final double step = TEXELS / pixels;
        final double middle = width / 2.0 + (center - cameraX) * pixels;
        final double start = (AXIS + (HALF - middle) * step) * LineTable.ONE;
        table.set(row, getTextureRow(cameraZ + depth, depth), (int) Math.floor(start),
                  (int) Math.round(step * LineTable.ONE));
    }

    /**
     * Returns the row of the road texture a distance shows.
     *
     * @param z The distance along the road.
     * @param depth The same distance ahead of the camera.
     * @return The row: of the line painted there, of the mean colors far away, or of the period of the road.
     */
    private int getTextureRow(double z, double depth)
    {
        final double line = course.getLineOffset(z);
        final int row;
        if (line >= 0.0)
        {
            row = LINE_ROW + (int) (line / ROW_LENGTH);
        }
        else if (depth * depth / (CAMERA_HEIGHT * FOCAL) > FAR_SPAN)
        {
            row = FAR_ROW;
        }
        else
        {
            row = (int) Math.floorMod((long) Math.floor(z / ROW_LENGTH), (long) PERIOD);
        }
        return course.getStage(z) * BLOCK + row;
    }

    /**
     * Places a point standing on the road.
     *
     * @param z The distance of the point along the road.
     * @param x The distance of the point from the axis of the road, negative to the left.
     * @return {@code true} if the point is ahead of the camera and within the distance drawn: its position, its scale
     *         and its clip are then read with the getters.
     */
    boolean locate(double z, double x)
    {
        final double depth = z - cameraZ;
        final int index = (int) Math.floor(z / Tuning.SEGMENT) - base;
        final boolean seen = depth > NEAR && index >= 0 && index < DRAW;
        if (seen)
        {
            final double part = (depth - depths[index]) / Tuning.SEGMENT;
            final double center = centers[index] + (centers[index + 1] - centers[index]) * part;
            final double rise = rises[index] + (rises[index + 1] - rises[index]) * part;
            scale = FOCAL / depth;
            screenX = width / 2.0 + (center + x - cameraX) * scale;
            screenY = HORIZON - rise * scale;
            clip = clips[index];
        }
        return seen;
    }

    /**
     * Returns the line table of the road.
     *
     * @return The table, one line per row of the frame, written by the last {@link #project(double, double)}.
     */
    LineTable getTable()
    {
        return table;
    }

    /**
     * Returns the segment the camera is in.
     *
     * @return The segment, which may be before the road.
     */
    int getBase()
    {
        return base;
    }

    /**
     * Returns the distance of the camera along the road.
     *
     * @return The distance, in meters.
     */
    double getCameraZ()
    {
        return cameraZ;
    }

    /**
     * Returns the highest row of the frame the road reached.
     *
     * @return The row, the number of rows when the road shows nowhere.
     */
    int getTop()
    {
        return top;
    }

    /**
     * Returns the horizontal position of the last point located.
     *
     * @return The position, in pixels of the frame.
     */
    double getScreenX()
    {
        return screenX;
    }

    /**
     * Returns the vertical position of the last point located.
     *
     * @return The position, in pixels of the frame.
     */
    double getScreenY()
    {
        return screenY;
    }

    /**
     * Returns the scale of the last point located.
     *
     * @return The scale, in pixels per meter.
     */
    double getScale()
    {
        return scale;
    }

    /**
     * Returns the row from which the ground hides the last point located.
     *
     * @return The row of the frame; the point shows above it only.
     */
    int getClip()
    {
        return clip;
    }
}
