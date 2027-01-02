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

import com.b3dgs.lionengine.render.CpuShader;
import com.b3dgs.lionengine.render.Material;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.ShaderInput;
import com.b3dgs.lionengine.render.WrapMode;

/**
 * Picture of an entry read by its pixels, with the maths of the shaders of the OpenGL backend (ADR-0581).
 */
final class AwtShaderInput implements ShaderInput
{
    /** Color of a point of the second picture when the material has none. */
    private static final int WHITE = 0xFFFFFFFF;
    /** Distance kept from the right and bottom sides of the picture, in pixels. */
    private static final double INSIDE = 1.0 / 256.0;
    /** Half a texel: the center of a texel. */
    private static final double HALF = 0.5;
    /** Bits of the fraction of a point of the picture that moves along a row. */
    private static final int BITS = 32;
    /** One texel in such a point. */
    private static final double ONE = (double) (1L << BITS);
    /** Position of the alpha in a color. */
    private static final int ALPHA_SHIFT = 24;

    /** Entry drawn. */
    private RenderCommand command;
    /** Colors of the texels on the line drawn, by the raster of the entry. */
    private final AwtShapeColors colors = new AwtShapeColors();
    /** Shader of the entry, {@code null} for none. */
    private CpuShader shader;
    /** Reading of the texture when its texels are mixed, {@code null} to read the nearest one. */
    private AwtSmooth smooth;
    /** How reduced the texture is on the triangle drawn. */
    private double reduction;
    /** Reading of the second picture when it is smooth, {@code null} to read its nearest pixel. */
    private AwtSmooth smoothDetail;
    /** Pixels of the texture. */
    private int[] pixels;
    /** Width of the texture in pixels. */
    private int textureWidth;
    /** Height of the texture in pixels. */
    private int textureHeight;
    /** Left side of the picture in the texture. */
    private int left;
    /** Top side of the picture in the texture. */
    private int top;
    /** Width of the picture in pixels. */
    private int width;
    /** Height of the picture in pixels. */
    private int height;
    /** Whether the picture is repeated. */
    private boolean repeated;
    /** Pixels of the second picture, {@code null} for none. */
    private int[] details;
    /** Width of the second picture in pixels. */
    private int detailWidth;
    /** Height of the second picture in pixels. */
    private int detailHeight;
    /** Horizontal position of the pixel in the picture. */
    private float pointX;
    /** Vertical position of the pixel in the picture. */
    private float pointY;
    /** Color of the picture at the pixel. */
    private int color;

    /**
     * Creates the input.
     */
    AwtShaderInput()
    {
        super();
    }

    /**
     * Reads the picture of an entry.
     *
     * @param entry The entry, its texture alive.
     * @param textures The textures.
     * @param entryShader The shader that colors it, {@code null} for none.
     */
    void read(RenderCommand entry, AwtTextures textures, CpuShader entryShader)
    {
        command = entry;
        shader = entryShader;
        colors.read(entry, textures);
        final int texture = entry.getTexture();
        pixels = textures.getPixels(texture);
        textureWidth = textures.getWidth(texture);
        textureHeight = textures.getHeight(texture);
        left = entry.getSourceX();
        top = entry.getSourceY();
        width = entry.getSourceWidth();
        height = entry.getSourceHeight();
        repeated = entry.getMeshWrap() == WrapMode.REPEAT;
        final int detail = entry.getDetail();
        final boolean detailed = detail != Material.NO_DETAIL && textures.isAlive(detail);
        smooth = colors.isActive() ? null : textures.getSmooth(texture);
        smoothDetail = detailed ? textures.getSmooth(detail) : null;
        details = detailed ? textures.getPixels(detail) : null;
        detailWidth = detailed ? textures.getWidth(detail) : 0;
        detailHeight = detailed ? textures.getHeight(detail) : 0;
    }

    /**
     * Chooses the line of the frame drawn next, whose colors the raster of the entry takes (ADR-0618).
     *
     * @param line The line, from {@code 0} at the top.
     */
    void setLine(int line)
    {
        colors.setLine(line);
    }

    /**
     * Tells how the point of the picture changes across the triangle drawn next, for a smooth texture (ADR-0643). A
     * picture that repeats is not reduced, as on the OpenGL backend.
     *
     * @param rightU The change of the horizontal point to the pixel at the right, in texels.
     * @param rightV The change of the vertical point to the pixel at the right.
     * @param downU The change of the horizontal point to the pixel below.
     * @param downV The change of the vertical point to the pixel below.
     */
    void setReduction(double rightU, double rightV, double downU, double downV)
    {
        if (smooth != null)
        {
            reduction = repeated ? 0.0 : AwtSmooth.reduction(rightU, rightV, downU, downV);
        }
    }

    /**
     * Returns the color of a point of the picture, by the shader when there is one.
     *
     * @param u The horizontal position in the picture, in pixels.
     * @param v The vertical position in the picture, in pixels.
     * @return The straight color.
     */
    int shade(double u, double v)
    {
        final double x = inside(u, width);
        final double y = inside(v, height);
        color = smooth == null ? pixel((int) x, (int) y) : mixed(x, y);
        if (shader == null)
        {
            return color;
        }
        pointX = (float) x;
        pointY = (float) y;
        return shader.shade(this);
    }

    /**
     * Writes the pixels of a part of a row, whose point of the picture moves by the same step from one to the next.
     *
     * @param output What is done of each pixel.
     * @param target The pixels of the picture drawn on.
     * @param index The index of the first pixel.
     * @param count The number of pixels.
     * @param u The horizontal point of the picture at the first pixel, in texels.
     * @param v The vertical point of the picture at the first pixel, in texels.
     * @param rightU The change of the horizontal point to the next pixel.
     * @param rightV The change of the vertical point to the next pixel.
     */
    void write(AwtShapeOutput output,
               int[] target,
               int index,
               int count,
               double u,
               double v,
               double rightU,
               double rightV)
    {
        final double x = repeated ? u - Math.floor(u / width) * width : u;
        final double y = repeated ? v - Math.floor(v / height) * height : v;
        final double endX = x + rightU * (count - 1);
        final double endY = y + rightV * (count - 1);
        if (shader == null
            && smooth == null
            && isInside(x, endX, -left, Math.min(width, textureWidth - left))
            && isInside(y, endY, -top, Math.min(height, textureHeight - top)))
        {
            writeTexels(output, target, index, count, left + x, top + y, rightU, rightV);
        }
        else
        {
            for (int i = 0; i < count; i++)
            {
                final int texel = shade(u + rightU * i, v + rightV * i);
                if (texel >>> ALPHA_SHIFT != 0)
                {
                    output.write(target, index + i, texel);
                }
            }
        }
    }

    /**
     * Checks if every point from one to another is in the picture and in its texture, without repeating it.
     *
     * @param first The first position.
     * @param last The last position.
     * @param start The position in the picture where the texture starts.
     * @param end The position in the picture where the picture or the texture ends, excluded.
     * @return {@code true} if so.
     */
    private static boolean isInside(double first, double last, int start, int end)
    {
        return Math.min(first, last) >= Math.max(start, 0) && Math.max(first, last) < end;
    }

    /**
     * Writes the pixels of a part of a row from points of the texture that are all in the picture, without shader.
     *
     * @param output What is done of each pixel.
     * @param target The pixels of the picture drawn on.
     * @param index The index of the first pixel.
     * @param count The number of pixels.
     * @param x The horizontal position in the texture at the first pixel.
     * @param y The vertical position in the texture at the first pixel.
     * @param rightX The change of the horizontal position to the next pixel.
     * @param rightY The change of the vertical position to the next pixel.
     */
    private void writeTexels(AwtShapeOutput output,
                             int[] target,
                             int index,
                             int count,
                             double x,
                             double y,
                             double rightX,
                             double rightY)
    {
        final int[] source = pixels;
        final boolean rastered = colors.isActive();
        final long stepX = (long) (rightX * ONE);
        final long stepY = (long) (rightY * ONE);
        long placeX = (long) (x * ONE);
        long placeY = (long) (y * ONE);
        for (int i = 0; i < count; i++)
        {
            final int column = (int) (placeX >> BITS);
            final int row = (int) (placeY >> BITS);
            final int texel = source[row * textureWidth + column];
            if (texel >>> ALPHA_SHIFT != 0)
            {
                output.write(target, index + i, rastered ? colors.get(column, row, texel) : texel);
            }
            placeX += stepX;
            placeY += stepY;
        }
    }

    /**
     * Brings a position inside the picture.
     *
     * @param position The position in pixels.
     * @param size The size of the picture in pixels.
     * @return The position from {@code 0} to {@code size}, excluded.
     */
    private double inside(double position, int size)
    {
        final boolean beyond = repeated && (position < 0.0 || position >= size);
        final double place = beyond ? position - Math.floor(position / size) * size : position;
        return Math.clamp(place, 0.0, size - INSIDE);
    }

    /**
     * Reads a pixel of the picture; the side of the texture is repeated outside it.
     *
     * @param x The horizontal position in the picture.
     * @param y The vertical position in the picture.
     * @return The straight color.
     */
    private int pixel(int x, int y)
    {
        final int column = Math.clamp((long) left + x, 0, textureWidth - 1);
        final int row = Math.clamp((long) top + y, 0, textureHeight - 1);
        return colors.get(column, row, pixels[row * textureWidth + column]);
    }

    /**
     * Mixes the texels of the picture around a point, never those beyond its sides.
     *
     * @param x The horizontal position in the picture, in pixels.
     * @param y The vertical position in the picture, in pixels.
     * @return The straight color.
     */
    private int mixed(double x, double y)
    {
        return smooth.read(left + Math.clamp(x, HALF, width - HALF),
                           top + Math.clamp(y, HALF, height - HALF),
                           reduction);
    }

    @Override
    public float getX()
    {
        return pointX;
    }

    @Override
    public float getY()
    {
        return pointY;
    }

    @Override
    public int getWidth()
    {
        return width;
    }

    @Override
    public int getHeight()
    {
        return height;
    }

    @Override
    public int getColor()
    {
        return color;
    }

    @Override
    public int getTexel(float x, float y)
    {
        final int column = (int) Math.floor(x);
        final int row = (int) Math.floor(y);
        final int result;
        if (smooth != null)
        {
            result = getMixed(x, y);
        }
        else if (repeated)
        {
            result = pixel(Math.floorMod(column, width), Math.floorMod(row, height));
        }
        else if (column >= 0 && row >= 0 && column < width && row < height)
        {
            result = pixel(column, row);
        }
        else
        {
            result = 0;
        }
        return result;
    }

    /**
     * Mixes the texels of the picture around any point, as {@link #getTexel(float, float)} reads the nearest one.
     *
     * @param x The horizontal position in the picture, in pixels.
     * @param y The vertical position in the picture, in pixels.
     * @return The straight color, transparent beyond the sides of a picture that is not repeated.
     */
    private int getMixed(float x, float y)
    {
        final double column = repeated ? x - Math.floor((double) x / width) * width : x;
        final double row = repeated ? y - Math.floor((double) y / height) * height : y;
        final boolean across = column >= 0.0 && column < width;
        return across && row >= 0.0 && row < height ? mixed(column, row) : 0;
    }

    @Override
    public int getDetail(float u, float v)
    {
        if (details == null)
        {
            return WHITE;
        }
        final double x = (u - Math.floor(u)) * detailWidth;
        final double y = (v - Math.floor(v)) * detailHeight;
        return smoothDetail != null
                ? smoothDetail.read(x, y, 0.0)
                : details[Math.min((int) y, detailHeight - 1) * detailWidth + Math.min((int) x, detailWidth - 1)];
    }

    @Override
    public float getValue(int index)
    {
        return command.getValue(index);
    }
}
