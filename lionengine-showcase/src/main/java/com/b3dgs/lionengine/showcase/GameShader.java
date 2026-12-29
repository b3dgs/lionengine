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
package com.b3dgs.lionengine.showcase;

import java.util.List;

import com.b3dgs.lionengine.render.CpuShader;
import com.b3dgs.lionengine.render.CustomShader;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.Material;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.ShaderInput;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The shaders shared by the games of the showcase, given to single sprites through a {@link Material} (ADR-0581,
 * ADR-0599). Each takes a color and an amount, and has a fragment shader, a file of the common folder
 * ({@link PackagedResources#COMMON}), and the same computation in Java for a renderer without a graphics card.
 *
 * <p>
 * {@link ShowcaseGame} registers them all; the launcher of a platform gives the renderer the resources of the files.
 * </p>
 *
 * @since 11.0.0
 */
public enum GameShader implements CustomShader
{
    /** The picture mixed with the color, its opacity kept: {@code 0} leaves it, {@code 1} is a silhouette. */
    FLASH("flash", GameShader::flash),
    /**
     * A line of one texel around the picture, of the opacity {@code amount}. It is drawn inside the cell of the
     * picture: a picture that touches the border of its cell has no line there.
     */
    OUTLINE("outline", GameShader::outline),
    /** The picture eaten grain by grain, each grain taking the color before it goes: gone at {@code 1}. */
    DISSOLVE("dissolve", GameShader::dissolve);

    /** Name of the parameter that says how much of the effect is shown, from {@code 0} to {@code 1}. */
    public static final String AMOUNT = "amount";

    /** Index of the amount among the parameters. */
    private static final int AMOUNT_INDEX = 3;
    /** Names of the channels of the color among the parameters. */
    private static final String[] CHANNELS =
    {
        "red", "green", "blue"
    };
    /** Bits of a channel. */
    private static final int BITS = 8;
    /** Most of a channel. */
    private static final int MOST = 0xFF;
    /** Place of the opacity in a color. */
    private static final int ALPHA = 24;
    /** Opacity from which a texel is part of the picture, the half. */
    private static final int COVERED = 128;
    /** Widest band of the grains that burn, as a share of the amount. */
    private static final double BURN = 0.2;
    /** First factor of the grain: interleaved gradient noise. */
    private static final double GRAIN = 52.9829189;
    /** Factor of the column in the grain. */
    private static final double GRAIN_X = 0.06711056;
    /** Factor of the row in the grain. */
    private static final double GRAIN_Y = 0.00583715;
    /** Parameters of every shader: the color, then the amount. */
    private static final List<FilterParameter> PARAMETERS = List.of(new FilterParameter(CHANNELS[0], 1.0F, 0.0F, 1.0F),
                                                                    new FilterParameter(CHANNELS[1], 1.0F, 0.0F, 1.0F),
                                                                    new FilterParameter(CHANNELS[2], 1.0F, 0.0F, 1.0F),
                                                                    new FilterParameter(AMOUNT, 1.0F, 0.0F, 1.0F));

    /**
     * Registers every shader on the renderer of a game, once.
     *
     * @param renderer The renderer.
     */
    static void register(RenderBackend renderer)
    {
        for (final GameShader shader : values())
        {
            renderer.registerShader(shader);
        }
    }

    /**
     * Sets the color of a material of one of these shaders.
     *
     * @param material The material.
     * @param rgb The color, packed {@code 0xRRGGBB}; its opacity is ignored.
     */
    public static void setColor(Material material, int rgb)
    {
        for (int i = 0; i < CHANNELS.length; i++)
        {
            material.setValue(CHANNELS[i], (float) (channel(rgb, 2 - i) / (double) MOST));
        }
    }

    /**
     * Returns a channel of a color.
     *
     * @param argb The color.
     * @param rank The rank of the channel, {@code 0} for the blue, {@code 2} for the red.
     * @return The channel, up to {@code 255}.
     */
    private static int channel(int argb, int rank)
    {
        return argb >>> rank * BITS & MOST;
    }

    /**
     * Returns the color of the material a pixel is drawn with.
     *
     * @param input The pixel.
     * @param alpha The opacity, up to {@code 255}.
     * @return The color.
     */
    private static int color(ShaderInput input, int alpha)
    {
        int color = alpha;
        for (int i = 0; i < CHANNELS.length; i++)
        {
            color = color << BITS | toChannel(input.getValue(i));
        }
        return color;
    }

    /**
     * Returns a value of a material as a channel.
     *
     * @param value The value, from {@code 0} to {@code 1}.
     * @return The channel, up to {@code 255}.
     */
    private static int toChannel(double value)
    {
        return (int) Math.rint(value * MOST);
    }

    /**
     * Tells whether a texel is part of the picture.
     *
     * @param argb The color of the texel.
     * @return {@code true} from half opaque.
     */
    private static boolean isCovered(int argb)
    {
        return argb >>> ALPHA >= COVERED;
    }

    /**
     * Tells whether a point is in the picture.
     *
     * @param input The pixel drawn.
     * @param x The horizontal place of the point, in texels.
     * @param y The vertical place of the point, in texels.
     * @return {@code true} from half opaque.
     */
    private static boolean isCovered(ShaderInput input, double x, double y)
    {
        return isCovered(input.getTexel((float) x, (float) y));
    }

    /**
     * Computes a pixel of {@link #FLASH}.
     *
     * @param input The pixel.
     * @return The color.
     */
    private static int flash(ShaderInput input)
    {
        final int from = input.getColor();
        final int target = color(input, from >>> ALPHA);
        final double amount = input.getValue(AMOUNT_INDEX);
        int color = from >>> ALPHA;
        for (int rank = 2; rank >= 0; rank--)
        {
            final int first = channel(from, rank);
            color = color << BITS | (int) Math.rint(first + (channel(target, rank) - first) * amount);
        }
        return color;
    }

    /**
     * Computes a pixel of {@link #OUTLINE}.
     *
     * @param input The pixel.
     * @return The color.
     */
    private static int outline(ShaderInput input)
    {
        final double x = input.getX();
        final double y = input.getY();
        final int color = input.getColor();
        final boolean beside = isCovered(input, x - 1.0, y) || isCovered(input, x + 1.0, y);
        final boolean above = isCovered(input, x, y - 1.0) || isCovered(input, x, y + 1.0);
        final boolean edge = !isCovered(color) && (beside || above);
        return edge ? color(input, toChannel(input.getValue(AMOUNT_INDEX))) : color;
    }

    /**
     * Computes a pixel of {@link #DISSOLVE}.
     *
     * @param input The pixel.
     * @return The color.
     */
    private static int dissolve(ShaderInput input)
    {
        final double amount = input.getValue(AMOUNT_INDEX);
        final double column = Math.floor(input.getX());
        final double row = Math.floor(input.getY());
        final double grain = fraction(GRAIN * fraction(GRAIN_X * column + GRAIN_Y * row));
        final int color;
        if (grain < amount)
        {
            color = 0;
        }
        else if (grain < amount + Math.min(amount, BURN))
        {
            color = color(input, input.getColor() >>> ALPHA);
        }
        else
        {
            color = input.getColor();
        }
        return color;
    }

    /**
     * Returns the part of a value after its point.
     *
     * @param value The value, positive.
     * @return The part, below {@code 1}.
     */
    private static double fraction(double value)
    {
        return value - Math.floor(value);
    }

    /** File of the fragment shader. */
    private final ResourceKey file;
    /** The same computation in Java. */
    private final CpuShader cpu;

    /**
     * Creates a shader.
     *
     * @param name The name of its file.
     * @param cpu The same computation in Java.
     */
    GameShader(String name, CpuShader cpu)
    {
        file = new ResourceKey("shaders/" + name + ".frag");
        this.cpu = cpu;
    }

    /**
     * Creates a material of this shader.
     *
     * @param rgb The color, packed {@code 0xRRGGBB}; its opacity is ignored.
     * @return The material, its amount at {@code 1}.
     */
    public Material createMaterial(int rgb)
    {
        return createMaterial(rgb, 1.0F);
    }

    /**
     * Creates a material of this shader.
     *
     * @param rgb The color, packed {@code 0xRRGGBB}; its opacity is ignored.
     * @param amount How much of the effect is shown, from {@code 0} to {@code 1}.
     * @return The material.
     */
    public Material createMaterial(int rgb, float amount)
    {
        final Material material = new Material(this);
        setColor(material, rgb);
        material.setValue(AMOUNT, amount);
        return material;
    }

    @Override
    public ResourceKey getFragmentShader()
    {
        return file;
    }

    @Override
    public CpuShader getCpuShader()
    {
        return cpu;
    }

    @Override
    public List<FilterParameter> getParameters()
    {
        return PARAMETERS;
    }
}
