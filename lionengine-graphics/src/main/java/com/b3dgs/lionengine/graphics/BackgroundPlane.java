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
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The definition of a plane of a background file: the values of the setters of a {@link PerspectiveLayer}, read
 * through the parameters of {@link BackgroundSchema} (ADR-0355).
 *
 * <p>
 * Immutable. The offset is kept as written: its anchor is applied by {@link Background}. The vanishing point and the
 * width are optional: absent, the plane takes the width of the frame of each render and its vanishing point is the
 * center of its width, the defaults of the layer.
 * </p>
 *
 * @since 11.0.0
 */
final class BackgroundPlane
{
    /** Name, unique in the file. */
    final String name;
    /** Key of the image. */
    final ResourceKey image;
    /** Side of the view. */
    final PerspectiveLayer.Orientation orientation;
    /** Speed of the near edge relative to the horizontal scroll. */
    final double factorNear;
    /** Part of the vertical scroll followed. */
    final double factorY;
    /** Scale of the far edge, in frame pixels per texel. */
    final double scaleFar;
    /** Scale of the near edge, in frame pixels per texel. */
    final double scaleNear;
    /** Horizontal offset, in pixels. */
    final double x;
    /** Vertical offset of the top row, in pixels, Y down, from the top of the frame or from the horizon. */
    final double y;
    /** {@code true} if {@link #y} counts from the horizon, {@code false} from the top of the frame. */
    final boolean fromHorizon;
    /** Drift speed of the near edge, in pixels per second, positive to the right. */
    final double drift;
    /** {@code true} if the vanishing point is given. */
    final boolean hasVanishing;
    /** Vanishing point, in pixels from the left edge of the plane, when {@link #hasVanishing}. */
    final double vanishing;
    /** Width of the plane, in pixels, {@code 0} for the width of the frame. */
    final int width;
    /** Render layer. */
    final int layer;

    /**
     * Reads the definition of a plane.
     *
     * @param element The configuration of the element of the list of planes (never {@code null}).
     * @throws DefinitionException If a member is missing, of the wrong kind or refused by its parameter.
     */
    BackgroundPlane(Configuration element)
    {
        name = BackgroundSchema.PLANE_NAME.read(element);
        image = BackgroundParallax.readImage(element, BackgroundSchema.PLANE_IMAGE);
        orientation = PerspectiveLayer.Orientation.valueOf(BackgroundSchema.ORIENTATION.read(element));
        final Configuration factor = BackgroundSchema.PLANE_FACTOR.read(element);
        factorNear = factor == null ? BackgroundSchema.FACTOR_NEAR.getDefault().doubleValue()
                                    : BackgroundSchema.FACTOR_NEAR.readDouble(factor);
        factorY = factor == null ? BackgroundSchema.PLANE_FACTOR_Y.getDefault().doubleValue()
                                 : BackgroundSchema.PLANE_FACTOR_Y.readDouble(factor);
        final Configuration scale = BackgroundSchema.SCALE.read(element);
        scaleFar = scale == null ? BackgroundSchema.SCALE_FAR.getDefault().doubleValue()
                                 : BackgroundSchema.SCALE_FAR.readDouble(scale);
        scaleNear = scale == null ? BackgroundSchema.SCALE_NEAR.getDefault().doubleValue()
                                  : BackgroundSchema.SCALE_NEAR.readDouble(scale);
        x = BackgroundSchema.PLANE_X.readDouble(element);
        y = BackgroundSchema.PLANE_Y.readDouble(element);
        fromHorizon = BackgroundSchema.HORIZON.equals(BackgroundSchema.PLANE_ANCHOR.read(element));
        drift = BackgroundSchema.PLANE_DRIFT.readDouble(element);
        hasVanishing = BackgroundSchema.VANISHING.isPresent(element);
        vanishing = hasVanishing ? BackgroundSchema.VANISHING.readDouble(element) : 0.0;
        width = BackgroundSchema.WIDTH.isPresent(element) ? BackgroundSchema.WIDTH.readInt(element) : 0;
        layer = BackgroundSchema.PLANE_LAYER.readInt(element);
    }

    /**
     * Returns the vertical position of the top row at a scroll of {@code 0}.
     *
     * @param horizonLine The horizon of the background, in pixels from the top of the frame.
     * @return The position, in pixels, Y down.
     */
    double getTop(int horizonLine)
    {
        return fromHorizon ? y + horizonLine : y;
    }

    /**
     * Returns the horizontal factor of a layer that follows the far edge of this plane.
     *
     * @return The part of the horizontal scroll the far edge moves by: {@code factor.near * scale.far / scale.near}.
     */
    double getFarFactor()
    {
        return factorNear * scaleFar / scaleNear;
    }
}
