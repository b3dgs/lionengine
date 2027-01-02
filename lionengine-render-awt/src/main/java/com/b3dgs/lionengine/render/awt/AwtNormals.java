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

import java.awt.geom.AffineTransform;
import java.util.Arrays;

import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.LitEntries;
import com.b3dgs.lionengine.render.RenderCommand;

/**
 * Normal image of the AWT renderer: the normals the entries with a normal map write for the lighting stages after
 * them, on the CPU (ADR-0209, REQ-SPRITE-017).
 *
 * <p>
 * The image holds one {@code int} per pixel of the logical frame: {@link #NONE} for no normal, otherwise an opaque
 * {@code 0xFFRRGGBB} normal encoded as the file convention, {@code (n + 1) / 2 * 255} rounded half up per component,
 * red to the right, green up, blue toward the viewer. It is drawn only in a frame that has a lighting stage and an
 * entry with a normal map at a layer up to the one of its last lighting stage, and cleared at the start of such a
 * frame. Each {@link BlendMode#NORMAL} entry up to that layer is drawn with the transform of its colors
 * ({@link AwtSampler}): each pixel of the frame inside its viewport whose center maps into its source rectangle inside
 * its texture reads the texel there; where the texel alpha times the tint alpha times the alpha is at least one half,
 * the pixel gets the normal of the texel of the normal map at the same place, decoded to
 * {@code normalize(2 * c / 255 - 1)}, flipped on the axes of negative scale, then rotated by the rotation of the entry
 * (counter-clockwise on screen, {@code y} up); or no normal when the entry has no normal map alive, the texel is
 * outside it or decodes to a zero vector. The image is made at the first frame that needs it, so a frame allocates
 * nothing afterwards. Runtime thread only.
 * </p>
 */
final class AwtNormals
{
    /** No normal at a pixel. */
    static final int NONE = 0;

    /** Opaque alpha of a normal. */
    private static final int OPAQUE = 0xFF000000;
    /** Shift of the alpha component. */
    private static final int ALPHA_SHIFT = 24;
    /** Shift of the red component. */
    private static final int RED = 16;
    /** Shift of the green component. */
    private static final int GREEN = 8;
    /** Mask of a component. */
    private static final int MASK = 0xFF;
    /** Largest value of a component. */
    private static final double MAX = 255.0;
    /** Half the largest value of a component, to encode a normal. */
    private static final double HALF_MAX = 127.5;
    /** Half a unit, to round half up. */
    private static final double HALF = 0.5;

    /**
     * Decodes a component of a normal: {@code 2 * c / 255 - 1}.
     *
     * @param pixel The pixel holding the normal.
     * @param shift The shift of the component.
     * @return The component, in {@code [-1, 1]}.
     */
    static double decode(int pixel, int shift)
    {
        return 2.0 * (pixel >> shift & MASK) / MAX - 1.0;
    }

    /**
     * Encodes a component of a normal: {@code (n + 1) / 2 * 255}, rounded half up.
     *
     * @param value The component, in {@code [-1, 1]}.
     * @return The component, in {@code [0, 255]}.
     */
    private static int encode(double value)
    {
        return (int) ((value + 1.0) * HALF_MAX + HALF);
    }

    /** Mapping of the pixels to the texels of the entry drawn. */
    private final AwtSampler sampler = new AwtSampler();
    /** Entries of the frame that write normals, none when its lighting stages read no normal. */
    private final LitEntries lit = new LitEntries();
    /** Logical frame width in pixels. */
    private final int width;
    /** Logical frame height in pixels. */
    private final int height;
    /** Normals, one per pixel of the logical frame, {@code null} until the first frame that needs them. */
    private int[] image;
    /** Pixels of the texture of the entry drawn. */
    private int[] colors;
    /** Width of the texture of the entry drawn. */
    private int colorWidth;
    /** Pixels of the normal map of the entry drawn, {@code null} for none. */
    private int[] normals;
    /** Width of the normal map of the entry drawn. */
    private int normalWidth;
    /** Height of the normal map of the entry drawn. */
    private int normalHeight;
    /** Reading of the texture of the entry drawn when it is smooth, {@code null} otherwise. */
    private AwtSmooth smoothColors;
    /** Reading of its normal map when it is smooth, {@code null} otherwise. */
    private AwtSmooth smoothNormals;
    /** How reduced the texture of the entry drawn is. */
    private double reduction;
    /** Tint alpha times alpha of the entry drawn, in {@code [0, 1]}. */
    private double opacity;
    /** Cosine of the rotation of the entry drawn. */
    private double cos;
    /** Sine of the rotation of the entry drawn. */
    private double sin;
    /** {@code -1} when the entry drawn has a negative horizontal scale, {@code 1} otherwise. */
    private double flipX;
    /** {@code -1} when the entry drawn has a negative vertical scale, {@code 1} otherwise. */
    private double flipY;

    /**
     * Creates the normals of a logical frame.
     *
     * @param width The logical frame width in pixels.
     * @param height The logical frame height in pixels.
     */
    AwtNormals(int width, int height)
    {
        this.width = width;
        this.height = height;
    }

    /**
     * Starts a frame: the normals are drawn when it has a lighting stage and an entry with a normal map at a layer up
     * to the one of its last lighting stage, other than an entry given a line table, which does not use its normal
     * map (ADR-0256); the image is then cleared to no normal.
     *
     * @param commands The render commands of the frame.
     */
    void begin(CommandBuffer commands)
    {
        lit.read(commands);
        if (!lit.isEmpty())
        {
            if (image == null)
            {
                image = new int[width * height];
            }
            Arrays.fill(image, NONE);
        }
    }

    /**
     * Returns the normals of the frame.
     *
     * @return The normals, one per pixel of the logical frame, row-major; {@code null} when not drawn in this frame.
     */
    int[] getImage()
    {
        return lit.isEmpty() ? null : image;
    }

    /**
     * Returns the normals an entry covers: those of the frame when they are drawn in this frame and the entry writes
     * normals, a {@link BlendMode#NORMAL} entry of a layer up to the one of the last lighting stage.
     *
     * @param command The entry.
     * @return The normals, one per pixel of the logical frame, row-major; {@code null} when the entry covers none.
     */
    int[] getCovered(RenderCommand command)
    {
        return lit.contains(command) ? image : null;
    }

    /**
     * Draws the normals of an entry, if they are drawn in this frame and the entry writes normals.
     *
     * @param command The entry, its texture alive.
     * @param transform The transform of its colors, from its source rectangle to the frame.
     * @param textures The textures.
     */
    void draw(RenderCommand command, AffineTransform transform, AwtTextures textures)
    {
        final int texture = command.getTexture();
        if (getCovered(command) != null
            && sampler.prepare(command,
                               transform,
                               textures.getWidth(texture),
                               textures.getHeight(texture),
                               width,
                               height))
        {
            read(command, textures);
            for (int j = sampler.getStartY(); j < sampler.getEndY(); j++)
            {
                for (int i = sampler.getStartX(); i < sampler.getEndX(); i++)
                {
                    drawPixel(i, j);
                }
            }
        }
    }

    /**
     * Reads the values of an entry used at each pixel.
     *
     * @param command The entry, its texture alive.
     * @param textures The textures.
     */
    private void read(RenderCommand command, AwtTextures textures)
    {
        final int texture = command.getTexture();
        colors = textures.getPixels(texture);
        colorWidth = textures.getWidth(texture);
        smoothColors = textures.getSmooth(texture);
        reduction = sampler.getReduction();
        final int normalMap = command.getNormalMap();
        final boolean mapped = textures.isAlive(normalMap);
        smoothNormals = mapped ? textures.getSmooth(normalMap) : null;
        normals = mapped ? textures.getPixels(normalMap) : null;
        normalWidth = mapped ? textures.getWidth(normalMap) : 0;
        normalHeight = mapped ? textures.getHeight(normalMap) : 0;
        opacity = (command.getTint() >>> ALPHA_SHIFT) / MAX * command.getAlpha();
        final double radians = Math.toRadians(command.getPlacedRotation());
        cos = Math.cos(radians);
        sin = Math.sin(radians);
        flipX = command.getScaleX() < 0.0F ? -1.0 : 1.0;
        flipY = command.getScaleY() < 0.0F ? -1.0 : 1.0;
    }

    /**
     * Writes the normal of the entry drawn at a pixel, if the pixel maps to a texel covered with an opacity of at
     * least one half.
     *
     * @param i The column of the pixel.
     * @param j The row of the pixel.
     */
    private void drawPixel(int i, int j)
    {
        if (sampler.locate(i, j))
        {
            final int x = sampler.getTexelX();
            final int y = sampler.getTexelY();
            final int texel = read(smoothColors, colors, y * colorWidth + x);
            if ((texel >>> ALPHA_SHIFT) * opacity >= HALF_MAX)
            {
                image[j * width + i] = normal(x, y);
            }
        }
    }

    /**
     * Reads the color of the pixel located: its nearest texel, or the texels around it in a smooth texture (ADR-0643).
     *
     * @param smooth The reading of the texture, {@code null} for a sharp one.
     * @param pixels The pixels of the texture.
     * @param index The index of the nearest texel.
     * @return The straight color.
     */
    private int read(AwtSmooth smooth, int[] pixels, int index)
    {
        return smooth == null ? pixels[index] : smooth.read(sampler.getPointX(), sampler.getPointY(), reduction);
    }

    /**
     * Returns the normal of the entry drawn at a texel, flipped and rotated with it, encoded.
     *
     * @param x The column of the texel.
     * @param y The row of the texel.
     * @return The normal, {@link #NONE} for none.
     */
    private int normal(int x, int y)
    {
        int normal = NONE;
        if (normals != null && x < normalWidth && y < normalHeight)
        {
            final int texel = read(smoothNormals, normals, y * normalWidth + x);
            final double nx = decode(texel, RED);
            final double ny = decode(texel, GREEN);
            final double nz = decode(texel, 0);
            final double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (Double.compare(length, 0.0) != 0)
            {
                final double flippedX = nx / length * flipX;
                final double flippedY = ny / length * flipY;
                final int red = encode(flippedX * cos - flippedY * sin);
                final int green = encode(flippedX * sin + flippedY * cos);
                normal = OPAQUE | red << RED | green << GREEN | encode(nz / length);
            }
        }
        return normal;
    }
}
