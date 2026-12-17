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

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The definition of a parallax layer of a background file: the values of the setters of a {@link ParallaxLayer}, read
 * through the parameters of {@link BackgroundSchema} (ADR-0355).
 *
 * <p>
 * Immutable. The offset is kept as written: its anchor and its alignment are applied by {@link Background}, which
 * knows the height of the image. A layer that follows a plane keeps the name of the plane, checked by
 * {@link BackgroundDefinitionFile}; its horizontal factor is then computed from the plane.
 * </p>
 *
 * @since 11.0.0
 */
final class BackgroundParallax
{
    /** Error: a layer that follows a plane and has a horizontal factor. */
    static final String ERROR_FOLLOW_FACTOR = "A layer that follows a plane has no factor.x";

    /**
     * Reads the image key of a layer.
     *
     * @param element The configuration of the layer.
     * @param image The parameter of the image.
     * @return The key.
     * @throws DefinitionException If the key is missing or not a valid resource key.
     */
    static ResourceKey readImage(Configuration element, Parameter<String> image)
    {
        final String path = image.read(element);
        try
        {
            return new ResourceKey(path);
        }
        catch (final IllegalArgumentException exception)
        {
            final DefinitionException error = element.createError(image.getName(), exception.getMessage());
            error.initCause(exception);
            throw error;
        }
    }

    /**
     * Reads the bands of a layer.
     *
     * @param bands The configurations of the elements of the {@code bands} list.
     * @param lines The array receiving the rows of each band.
     * @param factors The array receiving the factor of each band.
     * @throws DefinitionException If a member of a band is missing, of the wrong kind or refused by its parameter.
     */
    private static void readBands(List<Configuration> bands, int[] lines, double[] factors)
    {
        final int count = bands.size();
        for (int i = 0; i < count; i++)
        {
            lines[i] = BackgroundSchema.BAND_LINES.readInt(bands.get(i));
            factors[i] = BackgroundSchema.BAND_FACTOR.readDouble(bands.get(i));
        }
    }

    /** Name, unique in the file. */
    final String name;
    /** Key of the image. */
    final ResourceKey image;
    /** Part of the horizontal scroll followed, unless {@link #follow} is given. */
    final double factorX;
    /** Part of the vertical scroll followed. */
    final double factorY;
    /** Name of the plane whose far edge the layer follows, {@code null} for none. */
    final String follow;
    /** Horizontal offset, in pixels. */
    final double x;
    /** Vertical offset, in pixels, Y down, from the top of the frame or from the horizon. */
    final double y;
    /** {@code true} if {@link #y} counts from the horizon, {@code false} from the top of the frame. */
    final boolean fromHorizon;
    /** {@code true} if {@link #y} places the bottom edge of the image, {@code false} its top edge. */
    final boolean alignBottom;
    /** Horizontal drift speed, in pixels per second, positive to the right. */
    final double driftX;
    /** Vertical drift speed, in pixels per second, positive up. */
    final double driftY;
    /** {@code true} to repeat the image on X. */
    final boolean repeatX;
    /** {@code true} to repeat the image on Y. */
    final boolean repeatY;
    /** Render layer. */
    final int layer;
    /** Rows of each band of the image, from its top; empty for none. */
    final int[] bandLines;
    /** Part of the horizontal scroll each band follows. */
    final double[] bandFactors;

    /**
     * Reads the definition of a layer.
     *
     * @param element The configuration of the element of the list of parallax layers (never {@code null}).
     * @throws DefinitionException If a member is missing, of the wrong kind or refused by its parameter, or the layer
     *             follows a plane and has a horizontal factor.
     */
    BackgroundParallax(Configuration element)
    {
        name = BackgroundSchema.PARALLAX_NAME.read(element);
        image = readImage(element, BackgroundSchema.PARALLAX_IMAGE);
        final Configuration factor = BackgroundSchema.PARALLAX_FACTOR.read(element);
        follow = BackgroundSchema.FOLLOW.read(element);
        if (factor == null)
        {
            factorX = BackgroundSchema.FACTOR_X.getDefault().doubleValue();
            factorY = BackgroundSchema.FACTOR_Y.getDefault().doubleValue();
        }
        else
        {
            if (follow != null && BackgroundSchema.FACTOR_X.isPresent(factor))
            {
                throw element.createError(BackgroundSchema.FOLLOW.getName(), ERROR_FOLLOW_FACTOR);
            }
            factorX = BackgroundSchema.FACTOR_X.readDouble(factor);
            factorY = BackgroundSchema.FACTOR_Y.readDouble(factor);
        }
        x = BackgroundSchema.PARALLAX_X.readDouble(element);
        y = BackgroundSchema.PARALLAX_Y.readDouble(element);
        fromHorizon = BackgroundSchema.HORIZON.equals(BackgroundSchema.PARALLAX_ANCHOR.read(element));
        alignBottom = BackgroundSchema.BOTTOM.equals(BackgroundSchema.ALIGN.read(element));
        final Configuration drift = BackgroundSchema.PARALLAX_DRIFT.read(element);
        driftX = drift == null ? BackgroundSchema.DRIFT_X.getDefault().doubleValue()
                               : BackgroundSchema.DRIFT_X.readDouble(drift);
        driftY = drift == null ? BackgroundSchema.DRIFT_Y.getDefault().doubleValue()
                               : BackgroundSchema.DRIFT_Y.readDouble(drift);
        final Configuration repeat = BackgroundSchema.REPEAT.read(element);
        repeatX = repeat == null ? BackgroundSchema.REPEAT_X.getDefault().booleanValue()
                                 : BackgroundSchema.REPEAT_X.readBoolean(repeat);
        repeatY = repeat == null ? BackgroundSchema.REPEAT_Y.getDefault().booleanValue()
                                 : BackgroundSchema.REPEAT_Y.readBoolean(repeat);
        layer = BackgroundSchema.PARALLAX_LAYER_INDEX.readInt(element);
        final List<Configuration> bands = BackgroundSchema.BANDS.read(element);
        bandLines = new int[bands.size()];
        bandFactors = new double[bands.size()];
        readBands(bands, bandLines, bandFactors);
    }

    /**
     * Returns the vertical position of the top edge of the image at a scroll of {@code 0}.
     *
     * @param horizonLine The horizon of the background, in pixels from the top of the frame.
     * @param height The height of the image, in pixels.
     * @return The position, in pixels, Y down.
     */
    double getTop(int horizonLine, int height)
    {
        double top = y;
        if (fromHorizon)
        {
            top += horizonLine;
        }
        if (alignBottom)
        {
            top -= height;
        }
        return top;
    }
}
