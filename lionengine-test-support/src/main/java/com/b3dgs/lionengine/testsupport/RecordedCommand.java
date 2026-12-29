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
package com.b3dgs.lionengine.testsupport;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.CustomShader;
import com.b3dgs.lionengine.render.Mesh;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.render.WrapMode;

/**
 * Copy of one render command presented to the {@link RecordingBackend} (ADR-0045, ADR-0196, ADR-0209,
 * REQ-SPRITE-010, REQ-SPRITE-014, REQ-SPRITE-017).
 *
 * <p>
 * Holds the values of the entry as written in the {@link CommandBuffer}, its blend mode, its normal map and its
 * viewport included. Immutable.
 * </p>
 *
 * @since 11.0.0
 */
public final class RecordedCommand
{
    /** Texture handle. */
    private final int texture;
    /** Source rectangle left edge. */
    private final int sourceX;
    /** Source rectangle top edge. */
    private final int sourceY;
    /** Source rectangle width. */
    private final int sourceWidth;
    /** Source rectangle height. */
    private final int sourceHeight;
    /** Horizontal position. */
    private final float x;
    /** Vertical position. */
    private final float y;
    /** Horizontal scale. */
    private final float scaleX;
    /** Vertical scale. */
    private final float scaleY;
    /** Rotation in degrees. */
    private final float rotation;
    /** Horizontal pivot. */
    private final float pivotX;
    /** Vertical pivot. */
    private final float pivotY;
    /** Tint. */
    private final int tint;
    /** Opacity. */
    private final float alpha;
    /** Layer. */
    private final int layer;
    /** Blend mode. */
    private final BlendMode blend;
    /** Normal-map texture handle. */
    private final int normalMap;
    /** Index-map handle. */
    private final int indexMap;
    /** Line-palette handle. */
    private final int linePalette;
    /** Viewport. */
    private final Viewport viewport;
    /** Rotation of the viewport, in degrees. */
    private final double viewportRotation;
    /** Copy of the line table, {@code null} for an entry drawn as a quad. */
    private final RecordedLineTable lineTable;
    /** Width drawn through the line table. */
    private final int lineWidth;
    /** Wrap mode of the line table. */
    private final WrapMode lineWrap;
    /** Material and mesh. */
    private final Shape shape;

    /**
     * Copies an entry of a buffer.
     *
     * @param read The entry, as a backend reads it.
     * @param guard The guard of the buffer in pixels, which the read adds to the left edge of the viewport.
     */
    RecordedCommand(RenderCommand read, int guard)
    {
        texture = read.getTexture();
        sourceX = read.getSourceX();
        sourceY = read.getSourceY();
        sourceWidth = read.getSourceWidth();
        sourceHeight = read.getSourceHeight();
        x = read.getX();
        y = read.getY();
        scaleX = read.getScaleX();
        scaleY = read.getScaleY();
        rotation = read.getRotation();
        pivotX = read.getPivotX();
        pivotY = read.getPivotY();
        tint = read.getTint();
        alpha = read.getAlpha();
        layer = read.getLayer();
        blend = read.getBlend();
        normalMap = read.getNormalMap();
        indexMap = read.getIndexMap();
        linePalette = read.getLinePalette();
        viewport = new Viewport(read.getViewportX() - guard,
                                read.getViewportY(),
                                read.getViewportWidth(),
                                read.getViewportHeight(),
                                read.getViewportZoom());
        viewportRotation = read.getViewportRotation();
        lineTable = read.getLineTable() == null ? null : RecordedLineTable.of(read.getLineTable());
        lineWidth = read.getLineWidth();
        lineWrap = read.getLineWrap();
        shape = new Shape(material(read), read.getMesh() == null ? null : copy(read.getMesh()), read.getMeshWrap());
    }

    /**
     * Copies the material of an entry.
     *
     * @param read The entry.
     * @return The copy, {@code null} for none.
     */
    private static RecordedMaterial material(RenderCommand read)
    {
        final CustomShader shader = read.getShader();
        if (shader == null)
        {
            return null;
        }
        final List<Float> values = new ArrayList<>();
        for (int i = 0; i < shader.getParameters().size(); i++)
        {
            values.add(Float.valueOf(read.getValue(i)));
        }
        return new RecordedMaterial(shader, read.getDetail(), values);
    }

    /**
     * Copies a mesh, the one of an entry being read again at the next frame.
     *
     * @param mesh The mesh.
     * @return The copy.
     */
    private static Mesh copy(Mesh mesh)
    {
        final Mesh copy = new Mesh(Math.max(1, mesh.getVertexCount()), Math.max(1, mesh.getTriangleCount()));
        for (int i = 0; i < mesh.getVertexCount(); i++)
        {
            copy.setColor(copy.addVertex(mesh.getX(i), mesh.getY(i), mesh.getU(i), mesh.getV(i)), mesh.getColor(i));
        }
        for (int i = 0; i < mesh.getTriangleCount(); i++)
        {
            copy.addTriangle(mesh.getVertex(i, 0), mesh.getVertex(i, 1), mesh.getVertex(i, 2));
        }
        return copy;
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
     * Returns the left edge of the source rectangle.
     *
     * @return The left edge in texture pixels.
     */
    public int getSourceX()
    {
        return sourceX;
    }

    /**
     * Returns the top edge of the source rectangle.
     *
     * @return The top edge in texture pixels.
     */
    public int getSourceY()
    {
        return sourceY;
    }

    /**
     * Returns the width of the source rectangle.
     *
     * @return The width in pixels.
     */
    public int getSourceWidth()
    {
        return sourceWidth;
    }

    /**
     * Returns the height of the source rectangle.
     *
     * @return The height in pixels.
     */
    public int getSourceHeight()
    {
        return sourceHeight;
    }

    /**
     * Returns the horizontal position of the pivot.
     *
     * @return The position in logical-frame pixels, relative to the viewport.
     */
    public float getX()
    {
        return x;
    }

    /**
     * Returns the vertical position of the pivot.
     *
     * @return The position in logical-frame pixels, relative to the viewport.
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
     * Returns the rotation.
     *
     * @return The rotation in degrees, counter-clockwise on screen.
     */
    public float getRotation()
    {
        return rotation;
    }

    /**
     * Returns the horizontal pivot.
     *
     * @return The pivot in pixels from the left edge of the source rectangle.
     */
    public float getPivotX()
    {
        return pivotX;
    }

    /**
     * Returns the vertical pivot.
     *
     * @return The pivot in pixels from the top edge of the source rectangle.
     */
    public float getPivotY()
    {
        return pivotY;
    }

    /**
     * Returns the tint.
     *
     * @return The tint, packed {@code 0xAARRGGBB}.
     */
    public int getTint()
    {
        return tint;
    }

    /**
     * Returns the opacity.
     *
     * @return The opacity in {@code [0, 1]}.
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
     * Returns the blend mode.
     *
     * @return The blend mode, {@link BlendMode#NORMAL} by default.
     */
    public BlendMode getBlend()
    {
        return blend;
    }

    /**
     * Returns the normal-map texture handle.
     *
     * @return The normal-map texture handle, {@link CommandBuffer#NO_NORMAL_MAP} by default.
     */
    public int getNormalMap()
    {
        return normalMap;
    }

    /**
     * Returns the index map of the raster of the entry (ADR-0245).
     *
     * @return The index-map handle, {@link CommandBuffer#NO_RASTER} by default.
     */
    public int getIndexMap()
    {
        return indexMap;
    }

    /**
     * Returns the line palette of the raster of the entry (ADR-0245).
     *
     * @return The line-palette handle, {@link CommandBuffer#NO_RASTER} by default.
     */
    public int getLinePalette()
    {
        return linePalette;
    }

    /**
     * Returns the line table the entry is drawn through (ADR-0256, REQ-FLOOR-002).
     *
     * @return The copy of the table as it was at the present, {@code null} for an entry drawn as a quad.
     */
    public RecordedLineTable getLineTable()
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
        return lineWidth;
    }

    /**
     * Returns what a line of an entry drawn through a line table shows beyond its source rectangle.
     *
     * @return The wrap mode, {@link WrapMode#REPEAT} for an entry drawn as a quad.
     */
    public WrapMode getLineWrap()
    {
        return lineWrap;
    }

    /**
     * Returns the material of the entry (ADR-0581, REQ-SPRITE-020).
     *
     * @return The copy of the material as it was at the present, {@code null} for none.
     */
    public RecordedMaterial getMaterial()
    {
        return shape.material();
    }

    /**
     * Returns the mesh the entry is drawn on (ADR-0582, REQ-SPRITE-021).
     *
     * @return A copy of the mesh as it was at the present, {@code null} for an entry drawn as a rectangle.
     */
    public Mesh getMesh()
    {
        return shape.mesh();
    }

    /**
     * Returns what a mesh shows beyond the source rectangle.
     *
     * @return The wrap mode, {@link WrapMode#CLAMP} for an entry without mesh.
     */
    public WrapMode getMeshWrap()
    {
        return shape.wrap();
    }

    /**
     * Returns the viewport, with its zoom (ADR-0351).
     *
     * @return The viewport, the whole logical frame without zoom by default.
     */
    public Viewport getViewport()
    {
        return viewport;
    }

    /**
     * Returns the rotation of the viewport (ADR-0557). The position and the rotation of the entry are the ones it was
     * given, before this rotation.
     *
     * @return The rotation, in degrees counter-clockwise, 0 by default.
     */
    public double getViewportRotation()
    {
        return viewportRotation;
    }

    /**
     * Material and mesh of an entry.
     *
     * @param material The material, {@code null} for none.
     * @param mesh The mesh, {@code null} for none.
     * @param wrap What the mesh shows beyond the source rectangle.
     */
    private record Shape(RecordedMaterial material, Mesh mesh, WrapMode wrap)
    {
    }
}
