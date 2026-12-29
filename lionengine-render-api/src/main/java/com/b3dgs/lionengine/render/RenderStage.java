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
package com.b3dgs.lionengine.render;

/**
 * One stage read from a {@link CommandBuffer}, for a render backend: a step run between the entries of two layers,
 * copied by {@link CommandBuffer#readStage(int, RenderStage)} (ADR-0209, ADR-0351, ADR-0557, REQ-FILTER-009,
 * REQ-SPRITE-016, REQ-SPRITE-017, REQ-SPRITE-018, REQ-SPRITE-019).
 *
 * <p>
 * A backend keeps one instance and reads each stage of the frame into it, in the order the stages run: by ascending
 * layer, then in the order added. A stage runs after every entry of a layer up to its own and before every entry of a
 * higher layer. An {@link StageKind#EFFECT} runs its filter on the logical frame drawn so far, at the logical size,
 * and its output replaces the frame inside the viewport of the stage. A {@link StageKind#LIGHTING} multiplies the frame
 * inside its viewport by its light map: per channel {@code c}, {@code L_c = min(255, A_c + sum of T_k,c)}, with
 * {@code A} its ambient color and {@code T_k,c = round(C_k,c * I_k * f(d_k / r_k) * D_k)} for each light {@code k}
 * of color {@code C}, intensity {@code I} and radius {@code r} at the distance {@code d} of the pixel center
 * {@code p} ({@code i + 0.5}, {@code j + 0.5} from the top-left corner of the viewport),
 * {@code f(t) = (1 - t) * (1 - t)} below {@code 1} and {@code 0} beyond, and the diffuse factor
 * {@code D_k = max(0, n . normalize(x_k - p_x, p_y - y_k, h_k))} at a pixel where an entry drawn before the stage
 * wrote a normal {@code n} from its normal map, {@code h} the height of the light, {@code 1} elsewhere
 * (REQ-SPRITE-017); each channel of the frame becomes {@code d * L_c / 255}, rounded half up on the CPU, within 2
 * units on a GPU, and stays opaque. The lights are read from the buffer, not copied: they are valid until the buffer
 * changes. The occluders of the stage take a part of each light away ({@link LightShadows}, REQ-SPRITE-023). The
 * values are meaningless before the first read. Not thread-safe: owned by the backend that
 * reads the frame.
 * </p>
 *
 * @since 11.0.0
 */
public final class RenderStage
{
    /** Middle of the message of an index refused. */
    private static final String OUTSIDE = " outside [0, ";

    /** The layer after which the stage runs. */
    int layer;
    /** The kind, {@code null} before the first read. */
    StageKind kind;
    /** The filter of an effect, {@code null} for another stage and before the first read. */
    OutputFilter filter;
    /** Line table of a line scroll, {@code null} for another stage. */
    LineTable lineTable;
    /** The ambient color of a lighting, {@code 0xRRGGBB}, {@code 0} for another stage. */
    int ambient;
    /** The lights of the buffer, {@code null} before the first read. */
    CommandLights lights;
    /** The index of the first light of the stage in {@link #lights}. */
    int firstLight;
    /** The number of lights of the stage, {@code 0} unless a lighting. */
    int lightCount;
    /** The occluders of the buffer, {@code null} before the first read. */
    CommandOccluders occluders;
    /** The index of the first occluder of the stage in {@link #occluders}. */
    int firstOccluder;
    /** The number of occluders of the stage, {@code 0} unless a lighting. */
    int occluderCount;
    /** The viewport values, held once for the life of the instance so that a read allocates nothing. */
    final ReadViewport viewport = new ReadViewport();

    /**
     * Creates a stage holder, to be filled by {@link CommandBuffer#readStage(int, RenderStage)}.
     */
    public RenderStage()
    {
        super();
    }

    /**
     * Returns the layer after which the stage runs.
     *
     * @return The layer.
     */
    public int getLayer()
    {
        return layer;
    }

    /**
     * Returns the kind of the stage.
     *
     * @return The kind.
     */
    public StageKind getKind()
    {
        return kind;
    }

    /**
     * Returns the filter of an effect: a custom post filter, run on the logical frame drawn so far.
     *
     * @return The filter, {@code null} for a stage of another kind.
     */
    public OutputFilter getFilter()
    {
        return filter;
    }

    /**
     * Returns the line table of a line scroll (ADR-0256, REQ-RASTER-002).
     *
     * @return The table, {@code null} for a stage of another kind.
     */
    public LineTable getLineTable()
    {
        return lineTable;
    }

    /**
     * Returns the ambient color of a lighting: the light map where no light reaches.
     *
     * @return The color, {@code 0xRRGGBB}, {@code 0} for a stage of another kind.
     */
    public int getAmbient()
    {
        return ambient;
    }

    /**
     * Returns the number of lights of a lighting.
     *
     * @return The number of lights, {@code 0} for a stage of another kind.
     */
    public int getLightCount()
    {
        return lightCount;
    }

    /**
     * Returns the horizontal position of a light.
     *
     * @param light The light, in {@code [0, getLightCount())}.
     * @return The position in logical-frame pixels, relative to the viewport of the stage.
     * @throws IndexOutOfBoundsException If {@code light} is outside {@code [0, getLightCount())}.
     */
    public float getLightX(int light)
    {
        return lights.getX(index(light));
    }

    /**
     * Returns the vertical position of a light.
     *
     * @param light The light, in {@code [0, getLightCount())}.
     * @return The position in logical-frame pixels, relative to the viewport of the stage.
     * @throws IndexOutOfBoundsException If {@code light} is outside {@code [0, getLightCount())}.
     */
    public float getLightY(int light)
    {
        return lights.getY(index(light));
    }

    /**
     * Returns the radius of a light.
     *
     * @param light The light, in {@code [0, getLightCount())}.
     * @return The radius in pixels, finite and positive.
     * @throws IndexOutOfBoundsException If {@code light} is outside {@code [0, getLightCount())}.
     */
    public float getLightRadius(int light)
    {
        return lights.getRadius(index(light));
    }

    /**
     * Returns the color of a light.
     *
     * @param light The light, in {@code [0, getLightCount())}.
     * @return The color, {@code 0xRRGGBB}.
     * @throws IndexOutOfBoundsException If {@code light} is outside {@code [0, getLightCount())}.
     */
    public int getLightColor(int light)
    {
        return lights.getColor(index(light));
    }

    /**
     * Returns the intensity of a light.
     *
     * @param light The light, in {@code [0, getLightCount())}.
     * @return The intensity, finite and not negative.
     * @throws IndexOutOfBoundsException If {@code light} is outside {@code [0, getLightCount())}.
     */
    public float getLightIntensity(int light)
    {
        return lights.getIntensity(index(light));
    }

    /**
     * Returns the height of a light of a lighting stage (ADR-0209, REQ-SPRITE-017): the {@code z} of the light above
     * the frame plane in the diffuse factor of the normal maps.
     *
     * @param light The light, in {@code [0, getLightCount())}.
     * @return The height in pixels, finite and not negative: half the radius unless set by
     *         {@link CommandBuffer#lightHeight(float)}.
     * @throws IndexOutOfBoundsException If {@code light} is outside {@code [0, getLightCount())}.
     */
    public float getLightHeight(int light)
    {
        return lights.getHeight(index(light));
    }

    /**
     * Returns the size of the source of a light, from which the softness of its shadows comes (ADR-0603,
     * REQ-SPRITE-023). It is multiplied by the zoom of the viewport, as the radius.
     *
     * @param light The light, in {@code [0, getLightCount())}.
     * @return The half length in pixels, in {@code [0, getLightRadius(light)]}: {@code 0} unless set by
     *         {@link CommandBuffer#lightSize(float)}.
     * @throws IndexOutOfBoundsException If {@code light} is outside {@code [0, getLightCount())}.
     */
    public float getLightSize(int light)
    {
        return lights.getSize(index(light));
    }

    /**
     * Tells whether the occluders of the stage stop a light (ADR-0603, REQ-SPRITE-023).
     *
     * @param light The light, in {@code [0, getLightCount())}.
     * @return {@code true} unless set otherwise by {@link CommandBuffer#lightShadows(boolean)}.
     * @throws IndexOutOfBoundsException If {@code light} is outside {@code [0, getLightCount())}.
     */
    public boolean isLightShadowed(int light)
    {
        return lights.isShadowed(index(light));
    }

    /**
     * Returns the number of occluders of a lighting (ADR-0603, REQ-SPRITE-023).
     *
     * @return The number of occluders, {@code 0} for a stage of another kind.
     */
    public int getOccluderCount()
    {
        return occluderCount;
    }

    /**
     * Returns the shape of an occluder, not copied.
     *
     * @param occluder The occluder, in {@code [0, getOccluderCount())}.
     * @return The shape.
     * @throws IndexOutOfBoundsException If {@code occluder} is outside {@code [0, getOccluderCount())}.
     */
    public Occluder getOccluder(int occluder)
    {
        return occluders.getShape(occluderIndex(occluder));
    }

    /**
     * Returns the horizontal position of an occluder.
     *
     * @param occluder The occluder, in {@code [0, getOccluderCount())}.
     * @return The position in logical-frame pixels, relative to the viewport of the stage.
     * @throws IndexOutOfBoundsException If {@code occluder} is outside {@code [0, getOccluderCount())}.
     */
    public float getOccluderX(int occluder)
    {
        return occluders.getX(occluderIndex(occluder));
    }

    /**
     * Returns the vertical position of an occluder.
     *
     * @param occluder The occluder, in {@code [0, getOccluderCount())}.
     * @return The position in logical-frame pixels, relative to the viewport of the stage.
     * @throws IndexOutOfBoundsException If {@code occluder} is outside {@code [0, getOccluderCount())}.
     */
    public float getOccluderY(int occluder)
    {
        return occluders.getY(occluderIndex(occluder));
    }

    /**
     * Returns the rotation of an occluder about its position.
     *
     * @param occluder The occluder, in {@code [0, getOccluderCount())}.
     * @return The rotation in degrees, counter-clockwise.
     * @throws IndexOutOfBoundsException If {@code occluder} is outside {@code [0, getOccluderCount())}.
     */
    public float getOccluderRotation(int occluder)
    {
        return occluders.getRotation(occluderIndex(occluder));
    }

    /**
     * Returns the index of an occluder of the stage in the occluders of the buffer.
     *
     * @param occluder The occluder, in {@code [0, getOccluderCount())}.
     * @return The index.
     * @throws IndexOutOfBoundsException If {@code occluder} is outside {@code [0, getOccluderCount())}.
     */
    private int occluderIndex(int occluder)
    {
        if (occluder < 0 || occluder >= occluderCount)
        {
            throw new IndexOutOfBoundsException("Occluder " + occluder + OUTSIDE + occluderCount + ')');
        }
        return firstOccluder + occluder;
    }

    /**
     * Returns the left edge of the viewport the stage writes into, in pixels of the drawing target: the column of the
     * logical frame moved right by the guard of the buffer ({@link CommandBuffer#getGuard()}, ADR-0452).
     *
     * @return The left edge in pixels of the drawing target, {@code 0} for the whole frame without guard.
     */
    public int getViewportX()
    {
        return viewport.x;
    }

    /**
     * Returns the top edge of the viewport the stage writes into.
     *
     * @return The top edge in logical-frame pixels, {@code 0} for the whole frame.
     */
    public int getViewportY()
    {
        return viewport.y;
    }

    /**
     * Returns the width of the viewport the stage writes into.
     *
     * @return The width in pixels, the logical frame width for the whole frame.
     */
    public int getViewportWidth()
    {
        return viewport.width;
    }

    /**
     * Returns the height of the viewport the stage writes into.
     *
     * @return The height in pixels, the logical frame height for the whole frame.
     */
    public int getViewportHeight()
    {
        return viewport.height;
    }

    /**
     * Returns the left edge of the viewport clipped to the target the backend draws on (ADR-0460): with the three other
     * clip bounds, the pixels the stage may write. The rectangle is empty when the viewport is outside the target:
     * its left and right bounds, or its top and bottom ones, are then equal.
     *
     * @param targetWidth The width of the drawing target in pixels, the guard band included on both sides: the logical
     *            frame width plus twice {@link CommandBuffer#getGuard()} (positive).
     * @return The first column, in {@code [0, targetWidth]}.
     * @since 11.0.0
     */
    public int getClipLeft(int targetWidth)
    {
        return viewport.getClipLeft(targetWidth);
    }

    /**
     * Returns the top edge of the viewport clipped to the target the backend draws on, as {@link #getClipLeft(int)}.
     *
     * @param targetHeight The height of the drawing target in pixels, the logical frame height (positive).
     * @return The first line, in {@code [0, targetHeight]}.
     * @since 11.0.0
     */
    public int getClipTop(int targetHeight)
    {
        return viewport.getClipTop(targetHeight);
    }

    /**
     * Returns the right edge of the viewport clipped to the target the backend draws on, as {@link #getClipLeft(int)}.
     *
     * @param targetWidth The width of the drawing target in pixels, the guard band included on both sides (positive).
     * @return The column after the last one, in {@code [getClipLeft(targetWidth), targetWidth]}.
     * @since 11.0.0
     */
    public int getClipRight(int targetWidth)
    {
        return viewport.getClipRight(targetWidth);
    }

    /**
     * Returns the bottom edge of the viewport clipped to the target the backend draws on, as
     * {@link #getClipLeft(int)}.
     *
     * @param targetHeight The height of the drawing target in pixels, the logical frame height (positive).
     * @return The line after the last one, in {@code [getClipTop(targetHeight), targetHeight]}.
     * @since 11.0.0
     */
    public int getClipBottom(int targetHeight)
    {
        return viewport.getClipBottom(targetHeight);
    }

    /**
     * Returns the zoom of the viewport of the stage (ADR-0351, REQ-SPRITE-018). The lights of a lighting are drawn
     * with their position, radius and height multiplied by it, from the top-left corner of the viewport: the light
     * {@code k} at {@code (getViewportX() + getLightX(k) * zoom, getViewportY() + getLightY(k) * zoom)} of the
     * logical frame, of radius {@code getLightRadius(k) * zoom} and height {@code getLightHeight(k) * zoom}. An effect
     * and a line scroll change the frame drawn so far inside the rectangle of the viewport, whatever its zoom.
     *
     * @return The zoom, finite and positive, {@link Viewport#NO_ZOOM} for a viewport without zoom.
     */
    public float getViewportZoom()
    {
        return viewport.zoom;
    }

    /**
     * Returns the index of a light of the stage in the lights of the buffer.
     *
     * @param light The light, in {@code [0, getLightCount())}.
     * @return The index.
     * @throws IndexOutOfBoundsException If {@code light} is outside {@code [0, getLightCount())}.
     */
    private int index(int light)
    {
        if (light < 0 || light >= lightCount)
        {
            throw new IndexOutOfBoundsException("Light " + light + OUTSIDE + lightCount + ')');
        }
        return firstLight + light;
    }

    /**
     * Returns the rotation of the view shown in the viewport of the stage
     * ({@link CommandBuffer#setViewport(Viewport, double)}, ADR-0557, REQ-SPRITE-019). The lights of a lighting are
     * drawn at {@link #getPlacedLightX(int)} and {@link #getPlacedLightY(int)}, which include it. An effect and a line
     * scroll change the frame drawn so far inside the rectangle of the viewport, whatever the rotation.
     *
     * @return The rotation in degrees, counter-clockwise, in {@code [0, 360)}, {@code 0} for a view not rotated.
     */
    public double getViewportRotation()
    {
        return viewport.rotation;
    }

    /**
     * Returns the horizontal position a light is drawn at: {@code getViewportX() + getLightX(light) * zoom}, then
     * turned about the center of the viewport by the opposite of the rotation of the view (ADR-0351, ADR-0557).
     *
     * @param light The light, in {@code [0, getLightCount())}.
     * @return The position in pixels of the drawing target.
     * @throws IndexOutOfBoundsException If {@code light} is outside {@code [0, getLightCount())}.
     */
    public double getPlacedLightX(int light)
    {
        return viewport.placeX(getLightX(light), getLightY(light));
    }

    /**
     * Returns the vertical position a light is drawn at, as {@link #getPlacedLightX(int)}.
     *
     * @param light The light, in {@code [0, getLightCount())}.
     * @return The position in pixels of the drawing target, Y down.
     * @throws IndexOutOfBoundsException If {@code light} is outside {@code [0, getLightCount())}.
     */
    public double getPlacedLightY(int light)
    {
        return viewport.placeY(getLightX(light), getLightY(light));
    }
}
