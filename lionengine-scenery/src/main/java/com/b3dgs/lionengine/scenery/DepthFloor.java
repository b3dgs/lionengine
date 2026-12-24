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
package com.b3dgs.lionengine.scenery;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.render.WrapMode;

/**
 * The ground of a world with depth: a horizontal plane covered by an image seen from above, drawn in perspective by
 * the {@link Projection} that places the sprites of a {@link DepthLayer}, so that they stand on it wherever its camera
 * goes, sideways, up, down and forward or backward (REQ-FLOOR-004, ADR-0506).
 *
 * <pre>
 * final DepthFloor ground = new DepthFloor(projection, slabs, 32.0);
 * ground.setDensity(32.0, 16.0);
 * // each frame:
 * projection.setCamera(cameraX, 1.6, cameraZ);
 * ground.render(commands);
 * scene.render(commands);
 * </pre>
 *
 * <p>
 * Units and axes are those of the projection: the world in meters, X to the right, Y up, Z away from the viewer; the
 * screen in pixels of the logical frame, Y down. The image, {@code W} by {@code H} pixels, is a map of the plane: its
 * columns go along X and its rows along Z, the bottom row the nearest. With {@code (originX, originZ)} the world point
 * of its bottom-left corner and {@code (densityX, densityZ)} its texels per meter, the point {@code (x, z)} of the
 * plane is at the column {@code (x - originX) * densityX} from its left edge and at the row {@code (z - originZ) *
 * densityZ} from its bottom edge. Outside the image, each axis repeats it ({@link WrapMode#REPEAT}, the default) or
 * shows its nearest edge ({@link WrapMode#CLAMP}): a border of transparent pixels then ends the plane.
 * </p>
 *
 * <p>
 * <b>Drawing.</b> The center of the line {@code y} of the frame looks at the plane at the distance
 * {@code d = (cameraY - height) * f / (y + 0.5 - vanishingY)}, {@code f} the pixels a meter takes at a distance of one
 * meter ({@code getScaleAtDistance(1) * getPixelsPerUnit()}): the inverse of {@link Projection#toScreenY}. The line
 * shows the row of the image at {@code cameraZ + d}, one pixel being {@code d / f} meters wide. Every line under the
 * horizon is drawn: the plane has no end, and the limits of the projection, which hide sprites, do not cut it. Nothing
 * is drawn when the camera is at the height of the plane; a plane above the camera is a ceiling, on the lines above
 * the horizon. The whole is one entry drawn through a {@link LineTable}: a position in {@code 1 / LineTable.ONE} of a
 * texel, computed at the left edge of the frame, and a step rounded to that unit, so the right end of a line is off by
 * at most the width of the frame over {@code 2 * LineTable.ONE} of a texel. The nearest texel is shown: far lines skip
 * texels, so an image without fine contrast, or with fewer texels per meter along Z, is the quietest.
 * </p>
 *
 * <p>
 * The floor refers to its projection and to its image and owns neither: the caller keeps the image loaded and releases
 * it. It is rendered once per frame, its table being read at the present: two views of one frame take a floor each.
 * Nothing is allocated after the creation, but the table again at the first rendering after the height of the frame of
 * the projection changed. Runtime thread only, in the render phase.
 * </p>
 *
 * @since 11.0.0
 */
public final class DepthFloor
{
    /** Half a pixel, the center of a pixel and of a line; the rounding to the nearest. */
    private static final double HALF = 0.5;
    /** Source row of a line that shows nothing. */
    private static final int NO_ROW = -1;

    /** The projection. */
    private final Projection projection;
    /** The image, kept loaded by the caller. */
    private final Image image;
    /** Line table of the frame, written at each rendering. */
    private LineTable table;
    /** Texels per meter along X. */
    private double densityX;
    /** Texels per meter along Z. */
    private double densityZ;
    /** Position along X of the left edge of the image, in meters. */
    private double originX;
    /** Position along Z of the bottom edge of the image, in meters. */
    private double originZ;
    /** Height of the plane, in meters. */
    private double height;
    /** What is shown left and right of the image. */
    private WrapMode wrapX = WrapMode.REPEAT;
    /** What is shown before and beyond the image. */
    private WrapMode wrapZ = WrapMode.REPEAT;
    /** Render layer of the entry. */
    private int layer;
    /** Tint of the entry, {@code 0xAARRGGBB}. */
    private int tint = CommandBuffer.NO_TINT;

    /**
     * Creates a floor at the height {@code 0}, the bottom-left corner of its image at the origin of the world, repeated
     * on both axes, without tint, at the render layer {@code 0}.
     *
     * @param projection The projection that draws the world, shared with its depth layers (never {@code null}).
     * @param image The image of the plane seen from above, kept loaded by the caller (never {@code null}).
     * @param texelsPerUnit The texels of the image per meter, along X and Z, positive and finite.
     * @throws IllegalArgumentException If the projection or the image is {@code null}, or the texels are not positive
     *             and finite.
     */
    public DepthFloor(Projection projection, Image image, double texelsPerUnit)
    {
        super();

        Checks.notNull(projection, "Projection");
        Checks.notNull(image, "Image");
        checkDensity(texelsPerUnit, texelsPerUnit);
        this.projection = projection;
        this.image = image;
        densityX = texelsPerUnit;
        densityZ = texelsPerUnit;
        table = new LineTable(projection.getFrameHeight());
    }

    /**
     * Checks the texels per meter.
     *
     * @param x The texels along X.
     * @param z The texels along Z.
     * @throws IllegalArgumentException If a value is not positive and finite.
     */
    private static void checkDensity(double x, double z)
    {
        Checks.positive(x, "Texels per meter along X");
        Checks.positive(z, "Texels per meter along Z");
    }

    /**
     * Returns the texel of a position, on an axis of the image.
     *
     * @param position The position from the first edge of the image, in texels.
     * @param size The size of the image on the axis, in texels.
     * @param wrap What is outside the image.
     * @return The texel from that edge, in {@code [0, size)}; {@code 0} for a position that is not a number.
     */
    private static int texel(double position, int size, WrapMode wrap)
    {
        final double inside;
        if (wrap == WrapMode.REPEAT)
        {
            inside = PerspectiveLayer.wrap(position, size);
        }
        else
        {
            inside = Math.max(0.0, Math.min(position, size - 1.0));
        }
        return (int) inside;
    }

    /**
     * Sets the size of a texel of the image on the plane, along each axis: fewer texels per meter along Z than along X
     * make a smaller image and quieter far lines, since the view flattens the plane along Z.
     *
     * @param x The texels per meter along X, positive and finite.
     * @param z The texels per meter along Z, positive and finite.
     * @throws IllegalArgumentException If a value is not positive and finite; nothing is changed.
     */
    public void setDensity(double x, double z)
    {
        checkDensity(x, z);
        densityX = x;
        densityZ = z;
    }

    /**
     * Returns the texels per meter along X.
     *
     * @return The texels per meter, those of the constructor by default.
     */
    public double getDensityX()
    {
        return densityX;
    }

    /**
     * Returns the texels per meter along Z.
     *
     * @return The texels per meter, those of the constructor by default.
     */
    public double getDensityZ()
    {
        return densityZ;
    }

    /**
     * Sets the world point of the bottom-left corner of the image: its smallest X and its smallest Z.
     *
     * @param x The position along X, in meters, finite.
     * @param z The position along Z, in meters, finite.
     * @throws IllegalArgumentException If a value is not finite; nothing is changed.
     */
    public void setOrigin(double x, double z)
    {
        Checks.finite(x, z, "Origin");
        originX = x;
        originZ = z;
    }

    /**
     * Returns the position along X of the left edge of the image.
     *
     * @return The position, in meters, {@code 0} by default.
     */
    public double getOriginX()
    {
        return originX;
    }

    /**
     * Returns the position along Z of the bottom edge of the image.
     *
     * @return The position, in meters, {@code 0} by default.
     */
    public double getOriginZ()
    {
        return originZ;
    }

    /**
     * Sets the height of the plane.
     *
     * @param y The height in the world, in meters, Y up, finite; above the camera for a ceiling.
     * @throws IllegalArgumentException If the height is not finite; nothing is changed.
     */
    public void setHeight(double y)
    {
        Checks.finite(y, "Height");
        height = y;
    }

    /**
     * Returns the height of the plane.
     *
     * @return The height, in meters, {@code 0} by default.
     */
    public double getHeight()
    {
        return height;
    }

    /**
     * Sets what the plane shows outside the image, on each axis.
     *
     * @param x Along X: {@link WrapMode#REPEAT} for the image again, {@link WrapMode#CLAMP} for its first or its last
     *            column (never {@code null}).
     * @param z Along Z: {@link WrapMode#REPEAT} for the image again, {@link WrapMode#CLAMP} for its first or its last
     *            row (never {@code null}).
     * @throws IllegalArgumentException If a mode is {@code null}; nothing is changed.
     */
    public void setWrap(WrapMode x, WrapMode z)
    {
        Checks.notNull(x, "Wrap mode along X");
        Checks.notNull(z, "Wrap mode along Z");
        wrapX = x;
        wrapZ = z;
    }

    /**
     * Returns what the plane shows left and right of the image.
     *
     * @return The wrap mode, {@link WrapMode#REPEAT} by default.
     */
    public WrapMode getWrapX()
    {
        return wrapX;
    }

    /**
     * Returns what the plane shows before and beyond the image.
     *
     * @return The wrap mode, {@link WrapMode#REPEAT} by default.
     */
    public WrapMode getWrapZ()
    {
        return wrapZ;
    }

    /**
     * Sets the render layer of the entry of the plane.
     *
     * @param layer The layer.
     */
    public void setLayer(int layer)
    {
        this.layer = layer;
    }

    /**
     * Returns the render layer of the entry of the plane.
     *
     * @return The layer, {@code 0} by default.
     */
    public int getLayer()
    {
        return layer;
    }

    /**
     * Sets the tint of the entry of the plane, multiplied with the colors and the opacity of the image: the color of
     * the hour ({@link ThemeView#getTintColor(String)}). An entry drawn through a line table takes no raster.
     *
     * @param argb The tint, packed {@code 0xAARRGGBB}; {@link CommandBuffer#NO_TINT} for none.
     */
    public void setTint(int argb)
    {
        tint = argb;
    }

    /**
     * Returns the tint of the entry of the plane.
     *
     * @return The tint, {@code 0xAARRGGBB}, {@link CommandBuffer#NO_TINT} by default.
     */
    public int getTint()
    {
        return tint;
    }

    /**
     * Draws the plane for the camera of the projection: one entry as wide as its frame, none when no line of the frame
     * sees the plane.
     *
     * @param commands The render commands of the frame (never {@code null}).
     * @throws IllegalArgumentException If the commands are {@code null}.
     * @throws IllegalStateException If the image is released; nothing is added.
     */
    public void render(CommandBuffer commands)
    {
        Checks.notNull(commands, "Commands");
        final int lines = projection.getFrameHeight();
        if (table.getLineCount() != lines)
        {
            table = new LineTable(lines);
        }
        if (write(lines))
        {
            image.draw(commands).layer(layer).tint(tint).lines(table, projection.getFrameWidth(), wrapX);
        }
    }

    /**
     * Writes the lines of the table for the camera of the projection.
     *
     * @param lines The number of lines.
     * @return {@code true} if a line shows the plane.
     */
    private boolean write(int lines)
    {
        final double focal = projection.getScaleAtDistance(1.0) * projection.getPixelsPerUnit();
        final double drop = (projection.getCameraY() - height) * focal;
        boolean shown = false;
        for (int line = 0; line < lines; line++)
        {
            // Negative over the horizon, infinite on it, zero or not a number at the height of the plane.
            final double distance = drop / (line + HALF - projection.getVanishingY());
            if (distance > 0.0 && distance < Double.POSITIVE_INFINITY)
            {
                writeLine(line, distance, distance / focal);
                shown = true;
            }
            else
            {
                table.set(line, NO_ROW, 0, 0);
            }
        }
        return shown;
    }

    /**
     * Writes a line that shows the plane.
     *
     * @param line The line.
     * @param distance The distance the line looks at, in meters.
     * @param pixel The width of a pixel at that distance, in meters.
     */
    private void writeLine(int line, double distance, double pixel)
    {
        final int rows = image.getHeight();
        final double z = projection.getCameraZ() + distance - originZ;
        final double x = projection.getCameraX() + (HALF - projection.getVanishingX()) * pixel - originX;
        double first = x * densityX;
        if (wrapX == WrapMode.REPEAT)
        {
            first = PerspectiveLayer.wrap(first, image.getWidth());
        }
        // The casts keep a start and a step within the range of an int.
        table.set(line,
                  rows - 1 - texel(z * densityZ, rows, wrapZ),
                  (int) Math.floor(first * LineTable.ONE),
                  (int) Math.floor(pixel * densityX * LineTable.ONE + HALF));
    }
}
