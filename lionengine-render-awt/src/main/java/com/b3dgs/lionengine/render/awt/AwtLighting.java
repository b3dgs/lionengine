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
package com.b3dgs.lionengine.render.awt;

import java.awt.image.WritableRaster;

import com.b3dgs.lionengine.render.RenderStage;

/**
 * Lighting stages of the AWT renderer: the frame inside the viewport of a stage multiplied by its light map, on the CPU
 * (ADR-0209, REQ-SPRITE-016, REQ-SPRITE-017).
 *
 * <p>
 * The light map holds one {@code int} per channel of each pixel of the viewport clipped to the frame, set to the
 * ambient color; each light adds, over its bounding square clipped to the viewport, {@code round(C * I * f(t) * D)}
 * per channel at the pixel centers, {@code f(t) = (1 - t) * (1 - t)} below a distance of one radius {@code t}, each
 * sum clamped to {@code 255}; the diffuse factor {@code D} is {@code max(0, n . normalize(x - p_x, p_y - y, h))} at a
 * pixel {@code p} of the normal image ({@link AwtNormals}) with a normal {@code n}, decoded from its 8 bits per
 * component, {@code h} the height of the light, and {@code 1} at a pixel with no normal, without normal image or when
 * the light is at the pixel center; what a light adds, {@code 255} at most, is multiplied by the part the occluders of
 * the stage let through ({@link AwtShadows}, REQ-SPRITE-023) before it is rounded; each channel of the frame then
 * becomes {@code (d * L + 127) / 255}, its product with the light map rounded half up, and the frame stays opaque. A
 * viewport outside the frame changes nothing. The arrays grow to
 * the largest viewport once, so a frame allocates nothing afterwards. Runtime thread only.
 * </p>
 */
final class AwtLighting
{
    /** Channels of a pixel. */
    private static final int CHANNELS = 3;
    /** Largest value of a channel. */
    private static final int MAX = 255;
    /** Shift of the red channel. */
    private static final int RED = 16;
    /** Shift of the green channel. */
    private static final int GREEN = 8;
    /** Mask of a channel. */
    private static final int MASK = 0xFF;
    /** Opaque alpha of a pixel. */
    private static final int ALPHA = 0xFF000000;
    /** Half a unit, to round half up. */
    private static final double HALF = 0.5;

    /**
     * Returns a channel of a light at a pixel, rounded half up and clamped to {@value #MAX}.
     *
     * @param channel The channel of the light color, in {@code [0, 255]}.
     * @param intensity The intensity times the falloff.
     * @param lit The part of the light that the occluders let through.
     * @return The value added to the light map.
     */
    private static int channel(int channel, double intensity, double lit)
    {
        return (int) (Math.min(channel * intensity, MAX) * lit + HALF);
    }

    /**
     * Multiplies a channel of the frame by a channel of the light map.
     *
     * @param pixel The pixel of the frame.
     * @param shift The shift of the channel.
     * @param light The channel of the light map, in {@code [0, 255]}.
     * @return The channel, at its shift.
     */
    private static int multiply(int pixel, int shift, int light)
    {
        return ((pixel >> shift & MASK) * light + MAX / 2) / MAX << shift;
    }

    /** Logical frame width in pixels. */
    private final int width;
    /** Logical frame height in pixels. */
    private final int height;
    /** Light map, three channels per pixel of the viewport, {@code null} until the first lighting. */
    private int[] map;
    /** Pixels of the viewport. */
    private int[] pixels;
    /** Normals of the frame, {@code null} without normal image. */
    private int[] normals;
    /** Shadows of the light being added. */
    private final AwtShadows shadows = new AwtShadows();
    /** Left edge of the viewport clipped to the frame. */
    private int left;
    /** Top edge of the viewport clipped to the frame. */
    private int top;
    /** Width of the viewport clipped to the frame. */
    private int areaWidth;
    /** Height of the viewport clipped to the frame. */
    private int areaHeight;

    /**
     * Creates the lighting of a logical frame.
     *
     * @param width The logical frame width in pixels.
     * @param height The logical frame height in pixels.
     */
    AwtLighting(int width, int height)
    {
        this.width = width;
        this.height = height;
    }

    /**
     * Runs a lighting stage on the frame.
     *
     * @param stage The stage.
     * @param raster The pixels of the logical frame.
     * @param frameNormals The normal image of the frame ({@link AwtNormals}), {@code null} for none.
     */
    void run(RenderStage stage, WritableRaster raster, int[] frameNormals)
    {
        normals = frameNormals;
        left = stage.getClipLeft(width);
        top = stage.getClipTop(height);
        areaWidth = stage.getClipRight(width) - left;
        areaHeight = stage.getClipBottom(height) - top;
        if (areaWidth > 0 && areaHeight > 0)
        {
            final int area = areaWidth * areaHeight;
            if (pixels == null || pixels.length < area)
            {
                pixels = new int[area];
                map = new int[area * CHANNELS];
            }
            fill(stage.getAmbient(), area);
            for (int light = 0; light < stage.getLightCount(); light++)
            {
                add(stage, light);
            }
            raster.getDataElements(left, top, areaWidth, areaHeight, pixels);
            for (int i = 0; i < area; i++)
            {
                final int pixel = pixels[i];
                final int base = i * CHANNELS;
                pixels[i] = ALPHA
                            | multiply(pixel, RED, map[base])
                            | multiply(pixel, GREEN, map[base + 1])
                            | multiply(pixel, 0, map[base + 2]);
            }
            raster.setDataElements(left, top, areaWidth, areaHeight, pixels);
        }
    }

    /**
     * Sets the light map of the area to the ambient color.
     *
     * @param ambient The ambient color, {@code 0xRRGGBB}.
     * @param area The number of pixels of the area.
     */
    private void fill(int ambient, int area)
    {
        final int red = ambient >> RED & MASK;
        final int green = ambient >> GREEN & MASK;
        final int blue = ambient & MASK;
        for (int i = 0; i < area; i++)
        {
            final int base = i * CHANNELS;
            map[base] = red;
            map[base + 1] = green;
            map[base + 2] = blue;
        }
    }

    /**
     * Returns the diffuse factor of a light at a pixel.
     *
     * @param i The column of the pixel.
     * @param j The row of the pixel.
     * @param x The horizontal position of the light in the frame.
     * @param y The vertical position of the light in the frame.
     * @param lightHeight The height of the light.
     * @return {@code max(0, n . normalize(x - p_x, p_y - y, h))} at a pixel with a normal {@code n}, {@code 1}
     *         otherwise.
     */
    private double diffuse(int i, int j, double x, double y, double lightHeight)
    {
        final int normal = normals == null ? AwtNormals.NONE : normals[j * width + i];
        final double dx = x - (i + HALF);
        final double dy = j + HALF - y;
        final double length = Math.sqrt(dx * dx + dy * dy + lightHeight * lightHeight);
        double diffuse = 1.0;
        if (normal != AwtNormals.NONE && Double.compare(length, 0.0) != 0)
        {
            final double nx = AwtNormals.decode(normal, RED);
            final double ny = AwtNormals.decode(normal, GREEN);
            final double nz = AwtNormals.decode(normal, 0);
            final double norm = Math.sqrt(nx * nx + ny * ny + nz * nz);
            diffuse = Math.max(0.0, (nx / norm * dx + ny / norm * dy + nz / norm * lightHeight) / length);
        }
        return diffuse;
    }

    /**
     * Adds a light to the light map, over its bounding square clipped to the area: its position, radius and height
     * multiplied by the zoom of the viewport of the stage, from the top-left corner of the viewport (ADR-0351),
     * the position turned with the view (ADR-0557).
     *
     * @param stage The stage.
     * @param light The light.
     */
    private void add(RenderStage stage, int light)
    {
        final double zoom = stage.getViewportZoom();
        final double x = stage.getPlacedLightX(light);
        final double y = stage.getPlacedLightY(light);
        final double radius = stage.getLightRadius(light) * zoom;
        final double intensity = stage.getLightIntensity(light);
        final double lightHeight = stage.getLightHeight(light) * zoom;
        final int color = stage.getLightColor(light);
        final int startX = Math.max((int) Math.floor(x - radius), left);
        final int endX = Math.min((int) Math.ceil(x + radius), left + areaWidth);
        final int startY = Math.max((int) Math.floor(y - radius), top);
        final int endY = Math.min((int) Math.ceil(y + radius), top + areaHeight);
        shadows.run(stage, light, startX, startY, endX, endY);
        for (int j = startY; j < endY; j++)
        {
            final double dy = j + HALF - y;
            for (int i = startX; i < endX; i++)
            {
                final double dx = i + HALF - x;
                final double t = Math.sqrt(dx * dx + dy * dy) / radius;
                if (t < 1.0)
                {
                    final double falloff = intensity * (1.0 - t) * (1.0 - t) * diffuse(i, j, x, y, lightHeight);
                    final double lit = shadows.getLit(i, j);
                    final int base = ((j - top) * areaWidth + i - left) * CHANNELS;
                    map[base] = Math.min(map[base] + channel(color >> RED & MASK, falloff, lit), MAX);
                    map[base + 1] = Math.min(map[base + 1] + channel(color >> GREEN & MASK, falloff, lit), MAX);
                    map[base + 2] = Math.min(map[base + 2] + channel(color & MASK, falloff, lit), MAX);
                }
            }
        }
    }
}
