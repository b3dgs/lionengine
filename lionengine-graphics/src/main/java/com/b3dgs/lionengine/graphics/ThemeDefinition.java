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
package com.b3dgs.lionengine.graphics;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The definition of a theme of a level, read from a theme file by
 * {@link ThemeLoader#load(com.b3dgs.lionengine.resources.Resources, ResourceKey)} (REQ-RASTER-006, ADR-0439): the
 * colors of its sky line by line, the colors of its tiles by level line, a tint per group of drawn objects, and the
 * background file and the water file it names, read with it.
 *
 * <p>
 * Immutable. Every color is quantized to the color depth when read. A {@link Theme} is built from it; the definition
 * itself loads no image and creates no texture.
 * </p>
 *
 * @since 11.0.0
 */
public final class ThemeDefinition
{
    /** Bits per component of every color: {@code 8} or {@code 4}. */
    private final int colorDepth;
    /** Steps of a fade from this theme. */
    private final int steps;
    /** The sky, {@code null} for none. */
    private final ThemeSky sky;
    /** The gradation, {@code null} for none. */
    private final ThemeGradation gradation;
    /** The tints. */
    private final ThemeTints tints;
    /** The key of the background file, {@code null} for none. */
    private final ResourceKey backgroundKey;
    /** The background, {@code null} for none. */
    private final BackgroundDefinition background;
    /** The key of the water file, {@code null} for none. */
    private final ResourceKey waterKey;
    /** The water, {@code null} for none. */
    private final WaterDefinition water;

    /**
     * Reads the definition of the root of a theme file.
     *
     * @param file The configuration of the root object (never {@code null}).
     * @param files The files the theme names (never {@code null}).
     * @throws DefinitionException If the format or the version is not the expected one, or a member is unknown, of
     *             the wrong kind, refused by its parameter or by a rule between members, or a file it names is not
     *             valid.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a file it names is missing or cannot be read.
     */
    ThemeDefinition(Configuration file, ThemeFiles files)
    {
        ThemeSchema.KIND.read(file);
        ThemeSchema.FILE_VERSION.readInt(file);
        colorDepth = ThemeSchema.COLOR_DEPTH.readInt(file);
        if (colorDepth != ThemeSchema.DEPTH_FULL && colorDepth != ThemeSchema.DEPTH_LOW)
        {
            throw file.createError(ThemeSchema.COLOR_DEPTH.getName(), ThemeLoader.ERROR_DEPTH + colorDepth);
        }
        steps = ThemeSchema.STEPS.readInt(file);
        final Configuration skyGroup = ThemeSchema.SKY_GROUP.read(file);
        sky = skyGroup == null ? null : new ThemeSky(skyGroup, colorDepth);
        final Configuration gradationGroup = ThemeSchema.GRADATION_GROUP.read(file);
        gradation = gradationGroup == null ? null : new ThemeGradation(gradationGroup, files, colorDepth);
        tints = new ThemeTints(ThemeSchema.TINTS.read(file), colorDepth);
        backgroundKey = readKey(file, ThemeSchema.BACKGROUND);
        background = backgroundKey == null ? null : files.background(backgroundKey);
        waterKey = readKey(file, ThemeSchema.WATER);
        water = waterKey == null ? null : files.water(waterKey);
    }

    /**
     * Reads an optional resource key.
     *
     * @param file The configuration of the root object.
     * @param parameter The parameter of the key.
     * @return The key, {@code null} when absent.
     * @throws DefinitionException If the key is not a valid resource key.
     */
    private static ResourceKey readKey(Configuration file, Parameter<String> parameter)
    {
        ResourceKey key = null;
        if (parameter.isPresent(file))
        {
            key = BackgroundParallax.readImage(file, parameter);
        }
        return key;
    }

    /**
     * Returns the color depth.
     *
     * @return {@code 8} or {@code 4} bits per component.
     */
    public int getColorDepth()
    {
        return colorDepth;
    }

    /**
     * Returns the number of steps of a fade from this theme ({@link ThemeFade}).
     *
     * @return The number of steps, in {@code [2, 64]}.
     */
    public int getSteps()
    {
        return steps;
    }

    /**
     * Returns the key of the background file the theme names.
     *
     * @return The key, {@code null} when the theme has no background.
     */
    public ResourceKey getBackgroundKey()
    {
        return backgroundKey;
    }

    /**
     * Returns the key of the water file the theme names.
     *
     * @return The key, {@code null} when the theme has no water.
     */
    public ResourceKey getWaterKey()
    {
        return waterKey;
    }

    /**
     * Returns the key of the raster palette image of the gradation.
     *
     * @return The key, {@code null} when the theme has no gradation.
     */
    public ResourceKey getPaletteKey()
    {
        return gradation == null ? null : gradation.getPaletteKey();
    }

    /**
     * Returns the sky.
     *
     * @return The sky, {@code null} for none.
     */
    ThemeSky getSky()
    {
        return sky;
    }

    /**
     * Returns the gradation.
     *
     * @return The gradation, {@code null} for none.
     */
    ThemeGradation getGradation()
    {
        return gradation;
    }

    /**
     * Returns the tints.
     *
     * @return The tints (never {@code null}).
     */
    ThemeTints getTints()
    {
        return tints;
    }

    /**
     * Returns the background.
     *
     * @return The background, {@code null} for none.
     */
    BackgroundDefinition getBackground()
    {
        return background;
    }

    /**
     * Returns the water.
     *
     * @return The water, {@code null} for none.
     */
    WaterDefinition getWater()
    {
        return water;
    }

    /**
     * Returns the horizon of the background, which a sky anchored to it counts from.
     *
     * @return The horizon, in lines from the top of the frame, {@code 0} without background.
     */
    int getHorizon()
    {
        return background == null ? 0 : background.getHorizon();
    }
}
