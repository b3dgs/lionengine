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
 * One entry read from a {@link CommandBuffer}: every value of the entry, copied after a single check by
 * {@link CommandBuffer#read(int, RenderCommand)} in drawing order, or by
 * {@link CommandBuffer#readEntry(int, RenderCommand)} in submission order (ADR-0156, ADR-0026, ADR-0196, ADR-0209,
 * ADR-0245, ADR-0351, ADR-0485, ADR-0557).
 *
 * <p>
 * A backend keeps one instance and reads each entry of the frame into it, in drawing order. The values are those the
 * setters of the buffer gave to the entry, or their defaults; they are meaningless before the first read, and the next
 * read replaces them. Not thread-safe: owned by the code that reads the frame.
 * </p>
 *
 * @since 11.0.0
 */
public final class RenderCommand
{
    /** The texture handle. */
    int texture;
    /** The left edge of the source rectangle, in texels. */
    int sourceX;
    /** The top edge of the source rectangle, in texels. */
    int sourceY;
    /** The width of the source rectangle, in texels. */
    int sourceWidth;
    /** The height of the source rectangle, in texels. */
    int sourceHeight;
    /** The horizontal position of the pivot, in logical-frame pixels of the viewport. */
    float x;
    /** The vertical position of the pivot, in logical-frame pixels of the viewport. */
    float y;
    /** The horizontal scale. */
    float scaleX;
    /** The vertical scale. */
    float scaleY;
    /** The rotation about the pivot, in degrees. */
    float rotation;
    /** The horizontal pivot, in texels from the left edge of the source rectangle. */
    float pivotX;
    /** The vertical pivot, in texels from the top edge of the source rectangle. */
    float pivotY;
    /** The tint, as ARGB. */
    int tint;
    /** The opacity. */
    float alpha;
    /** The layer. */
    int layer;
    /** The blend mode, {@code null} before the first read. */
    BlendMode blend;
    /** The normal-map texture handle, {@link CommandBuffer#NO_NORMAL_MAP} for none. */
    int normalMap;
    /** Raster: the index-map handle in the high half, the line-palette handle in the low half. */
    long raster;
    /** Line table, {@code null} for an entry drawn as a quad. */
    LineTable lineTable;
    /** Width drawn through the line table, in pixels; read only with a line table. */
    int lineWidth;
    /** What a line shows beyond the source rectangle; read only with a line table. */
    WrapMode lineWrap;
    /** Mesh, {@code null} for an entry drawn as a quad. */
    Mesh mesh;
    /** What a vertex shows beyond the source rectangle; read only with a mesh. */
    WrapMode meshWrap;
    /** Number of the material in the buffer, {@code 0} for none. */
    int material;
    /** Shader, {@code null} without material. */
    CustomShader shader;
    /** Second texture of the material; read only with a material. */
    int detail;
    /** Values of the materials of the buffer; read only with a material. */
    float[] values;
    /** Index of the first value of the material; read only with a material. */
    int firstValue;
    /** Number of values of the material; read only with a material. */
    int valueCount;
    /** The viewport values, held once for the life of the instance so that a read allocates nothing. */
    final ReadViewport viewport = new ReadViewport();

    /**
     * Creates a command holder, to be filled by {@link CommandBuffer#read(int, RenderCommand)} or
     * {@link CommandBuffer#readEntry(int, RenderCommand)}.
     */
    public RenderCommand()
    {
        super();
    }

    /**
     * Returns the texture handle.
     *
     * @return The texture handle.
     */
    public int getTexture()
    {
        return texture;
    }

    /**
     * Returns the left edge of the source rectangle, in texels.
     *
     * @return The left edge of the source rectangle, in texels.
     */
    public int getSourceX()
    {
        return sourceX;
    }

    /**
     * Returns the top edge of the source rectangle, in texels.
     *
     * @return The top edge of the source rectangle, in texels.
     */
    public int getSourceY()
    {
        return sourceY;
    }

    /**
     * Returns the width of the source rectangle, in texels.
     *
     * @return The width of the source rectangle, in texels.
     */
    public int getSourceWidth()
    {
        return sourceWidth;
    }

    /**
     * Returns the height of the source rectangle, in texels.
     *
     * @return The height of the source rectangle, in texels.
     */
    public int getSourceHeight()
    {
        return sourceHeight;
    }

    /**
     * Returns the horizontal position of the pivot, in logical-frame pixels of the viewport.
     *
     * @return The horizontal position of the pivot, in logical-frame pixels of the viewport.
     */
    public float getX()
    {
        return x;
    }

    /**
     * Returns the vertical position of the pivot, in logical-frame pixels of the viewport.
     *
     * @return The vertical position of the pivot, in logical-frame pixels of the viewport.
     */
    public float getY()
    {
        return y;
    }

    /**
     * Returns the horizontal scale.
     *
     * @return The horizontal scale.
     */
    public float getScaleX()
    {
        return scaleX;
    }

    /**
     * Returns the vertical scale.
     *
     * @return The vertical scale.
     */
    public float getScaleY()
    {
        return scaleY;
    }

    /**
     * Returns the rotation about the pivot, in degrees.
     *
     * @return The rotation about the pivot, in degrees.
     */
    public float getRotation()
    {
        return rotation;
    }

    /**
     * Returns the horizontal pivot, in texels from the left edge of the source rectangle.
     *
     * @return The horizontal pivot, in texels from the left edge of the source rectangle.
     */
    public float getPivotX()
    {
        return pivotX;
    }

    /**
     * Returns the vertical pivot, in texels from the top edge of the source rectangle.
     *
     * @return The vertical pivot, in texels from the top edge of the source rectangle.
     */
    public float getPivotY()
    {
        return pivotY;
    }

    /**
     * Returns the tint, as ARGB.
     *
     * @return The tint, as ARGB.
     */
    public int getTint()
    {
        return tint;
    }

    /**
     * Returns the opacity.
     *
     * @return The opacity.
     */
    public float getAlpha()
    {
        return alpha;
    }

    /**
     * Returns the layer.
     *
     * @return The layer.
     */
    public int getLayer()
    {
        return layer;
    }

    /**
     * Returns the blend mode: how the entry is combined with the frame under it.
     *
     * @return The blend mode, {@code null} before the first read.
     */
    public BlendMode getBlend()
    {
        return blend;
    }

    /**
     * Returns the normal-map texture handle (ADR-0209, REQ-SPRITE-017): read with the source rectangle, the transform
     * and the sampling of the texture of the entry.
     *
     * @return The normal-map texture handle, {@link CommandBuffer#NO_NORMAL_MAP} for none.
     */
    public int getNormalMap()
    {
        return normalMap;
    }

    /**
     * Returns the index map of the raster of the entry (ADR-0245, REQ-RASTER-001).
     *
     * @return The index-map handle, {@link CommandBuffer#NO_RASTER} for none.
     */
    public int getIndexMap()
    {
        return (int) (raster >>> Integer.SIZE);
    }

    /**
     * Returns the line palette of the raster of the entry (ADR-0245, REQ-RASTER-001).
     *
     * @return The line-palette handle, {@link CommandBuffer#NO_RASTER} for none.
     */
    public int getLinePalette()
    {
        return (int) raster;
    }

    /**
     * Returns the line table the entry is drawn through (ADR-0256, REQ-FLOOR-002).
     *
     * @return The table, {@code null} for an entry drawn as a quad.
     */
    public LineTable getLineTable()
    {
        return lineTable;
    }

    /**
     * Returns the width an entry drawn through a line table covers.
     *
     * @return The width in pixels of the logical frame, {@code 0} for an entry drawn as a quad.
     */
    public int getLineWidth()
    {
        return lineTable == null ? 0 : lineWidth;
    }

    /**
     * Returns what a line of an entry drawn through a line table shows beyond its source rectangle.
     *
     * @return The wrap mode, {@link WrapMode#REPEAT} for an entry drawn as a quad.
     */
    public WrapMode getLineWrap()
    {
        return lineTable == null ? WrapMode.REPEAT : lineWrap;
    }

    /**
     * Returns the mesh the entry is drawn through (ADR-0582).
     *
     * @return The mesh, {@code null} for an entry drawn as a rectangle.
     */
    public Mesh getMesh()
    {
        return mesh;
    }

    /**
     * Returns what a vertex of the mesh shows beyond the source rectangle.
     *
     * @return The wrap mode, {@link WrapMode#CLAMP} for an entry without mesh.
     */
    public WrapMode getMeshWrap()
    {
        return mesh == null ? WrapMode.CLAMP : meshWrap;
    }

    /**
     * Returns the number of the material in the buffer (ADR-0581): two entries with the same number have the same
     * shader, values and second texture, and can be drawn together.
     *
     * @return The number, positive, or {@code 0} for an entry without material.
     */
    public int getMaterial()
    {
        return material;
    }

    /**
     * Returns the shader of the material.
     *
     * @return The shader, {@code null} for an entry without material.
     */
    public CustomShader getShader()
    {
        return shader;
    }

    /**
     * Returns the second texture of the material.
     *
     * @return The texture handle, {@link Material#NO_DETAIL} for none or for an entry without material.
     */
    public int getDetail()
    {
        return shader == null ? Material.NO_DETAIL : detail;
    }

    /**
     * Returns the value a parameter of the shader had when the material was given to the entry.
     *
     * @param index The index of the parameter in {@link CustomShader#getParameters()}.
     * @return The value.
     * @throws IndexOutOfBoundsException If the entry has no material, or its shader no parameter of that index.
     */
    public float getValue(int index)
    {
        if (shader == null || index < 0 || index >= valueCount)
        {
            throw new IndexOutOfBoundsException("Value " + index + " of the shader " + shader);
        }
        return values[firstValue + index];
    }

    /**
     * Returns the left edge of the viewport in pixels of the drawing target, {@code 0} for the whole frame without
     * guard: the column of the logical frame moved right by the guard of the buffer ({@link CommandBuffer#getGuard()},
     * ADR-0452), the column {@code 0} of the logical frame being the column {@code getGuard()} of the target.
     *
     * @return The left edge of the viewport in pixels of the drawing target, {@code 0} for the whole frame without
     *         guard.
     */
    public int getViewportX()
    {
        return viewport.x;
    }

    /**
     * Returns the top edge of the viewport in logical-frame pixels, {@code 0} for the whole frame.
     *
     * @return The top edge of the viewport in logical-frame pixels, {@code 0} for the whole frame.
     */
    public int getViewportY()
    {
        return viewport.y;
    }

    /**
     * Returns the width of the viewport in pixels, the logical frame width for the whole frame.
     *
     * @return The width of the viewport in pixels, the logical frame width for the whole frame.
     */
    public int getViewportWidth()
    {
        return viewport.width;
    }

    /**
     * Returns the height of the viewport in pixels, the logical frame height for the whole frame.
     *
     * @return The height of the viewport in pixels, the logical frame height for the whole frame.
     */
    public int getViewportHeight()
    {
        return viewport.height;
    }

    /**
     * Returns the left edge of the viewport clipped to the target the backend draws on (ADR-0460): with the three other
     * clip bounds, the pixels an entry may write. The rectangle is empty when the viewport is outside the target:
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
     * Returns the zoom of the viewport of the entry (ADR-0351, REQ-SPRITE-018): the entry is drawn with its position
     * and its scale multiplied by it, from the top-left corner of the viewport, its pivot at
     * {@code (getViewportX() + getX() * zoom, getViewportY() + getY() * zoom)} of the logical frame and its scale
     * {@code (getScaleX() * zoom, getScaleY() * zoom)}, computed in {@code double} so that the edges of two entries
     * placed side by side meet; its pivot, rotation, colors, layer and blend mode are unchanged, and its clip is the
     * rectangle of the viewport. An entry drawn through a line table ({@link #getLineTable()}) is not zoomed.
     *
     * @return The zoom, finite and positive, {@link Viewport#NO_ZOOM} for a viewport without zoom.
     */
    public float getViewportZoom()
    {
        return viewport.zoom;
    }

    /**
     * Returns the rotation of the view shown in the viewport of the entry
     * ({@link CommandBuffer#setViewport(Viewport, double)}, ADR-0557, REQ-SPRITE-019). A backend draws the entry at
     * {@link #getPlacedX()}, {@link #getPlacedY()} with the rotation {@link #getPlacedRotation()}, which include it.
     *
     * @return The rotation in degrees, counter-clockwise, in {@code [0, 360)}, {@code 0} for a view not rotated.
     */
    public double getViewportRotation()
    {
        return viewport.rotation;
    }

    /**
     * Returns the horizontal position the pivot of the entry is drawn at: {@code getViewportX() + getX() * zoom},
     * then turned about the center of the viewport by the opposite of the rotation of the view (ADR-0351, ADR-0557).
     * Computed in {@code double}, so that the edges of two entries placed side by side meet. An entry drawn through a
     * line table ({@link #getLineTable()}) does not use it.
     *
     * @return The position in pixels of the drawing target.
     */
    public double getPlacedX()
    {
        return viewport.placeX(x, y);
    }

    /**
     * Returns the vertical position the pivot of the entry is drawn at, as {@link #getPlacedX()}.
     *
     * @return The position in pixels of the drawing target, Y down.
     */
    public double getPlacedY()
    {
        return viewport.placeY(x, y);
    }

    /**
     * Returns the rotation the entry is drawn with about its pivot: its own rotation minus the one of the view
     * (ADR-0557). The normals of its normal map turn with it.
     *
     * @return The rotation in degrees, counter-clockwise on screen: {@link #getRotation()} in a view not rotated.
     */
    public double getPlacedRotation()
    {
        return viewport.placeRotation(rotation);
    }
}
