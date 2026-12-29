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
package com.b3dgs.lionengine.render.opengl;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

import com.b3dgs.lionengine.render.LightShadows;
import com.b3dgs.lionengine.render.RenderStage;

/**
 * Shadows of the lights of the OpenGL renderer: the part of one light hidden from each pixel, added in the alpha of the
 * light map just before the light, which reads it there (ADR-0603, REQ-SPRITE-023).
 *
 * <p>
 * {@link #begin(RenderStage, int, GlTarget)} looks for a first shadow, so that a light without any is drawn as in a
 * stage without occluder. {@link #draw(Gl, int, float, float)} then draws the polygon of each shadow of
 * {@link LightShadows} as triangles: the fragment stage computes {@link LightShadows#getHidden(double, double)}, in
 * radius units, and the blend function {@code (ONE, ONE)} on the alpha adds the parts up, the target clamping the sum
 * at {@code 1}, while {@code (ZERO, ONE)} keeps the colors. The scissor test keeps them inside the pixels of the light,
 * whose quad sets the alpha back to {@code 0}. The program and the vertex buffer are made at the first shadow of each
 * context, the vertex values at the first shadow. Thread: the thread of the context.
 * </p>
 */
final class GlShadows
{
    /** Shadows drawn by one call. */
    static final int BATCH_SHADOWS = 128;
    /** Vertices of a triangle. */
    private static final int CORNERS = 3;
    /** Vertices of the triangles of a shadow, at most. */
    private static final int SHADOW_VERTICES = (LightShadows.MAX_POINTS - 2) * CORNERS;
    /** Values of a vertex: position, edge, size. */
    private static final int VERTEX_VALUES = 7;
    /** Index of the edge in the values of a vertex. */
    private static final int EDGE_VALUE = 2;
    /** Index of the size in the values of a vertex. */
    private static final int SIZE_VALUE = 6;
    /** Values of a batch. */
    private static final int BATCH_VALUES = BATCH_SHADOWS * SHADOW_VERTICES * VERTEX_VALUES;
    /** Bytes of a vertex. */
    private static final int STRIDE = VERTEX_VALUES * Float.BYTES;
    /** Components of a position. */
    private static final int PAIR = 2;
    /** Components of an edge. */
    private static final int QUADRUPLE = 4;
    /** Index of the size attribute. */
    private static final int SIZE_ATTRIBUTE = 2;

    /** Reader of the shadows. */
    private final LightShadows shadows = new LightShadows();
    /** Scratch array of names. */
    private final int[] names = new int[1];
    /** Source of the vertex shader, with its header. */
    private final String vertex;
    /** Source of the fragment shader, with its header. */
    private final String fragment;
    /** Vertex values of a batch, {@code null} until the first shadow. */
    private FloatBuffer values;
    /** Generation of the context the objects were made in, {@code 0} before. */
    private int generation;
    /** Shadow program. */
    private int program;
    /** Location of the frame uniform. */
    private int frameLocation;
    /** Location of the light uniform. */
    private int lightLocation;
    /** Location of the scale uniform. */
    private int scaleLocation;
    /** Vertex buffer. */
    private int vertexBuffer;
    /** Horizontal place of the light on the target. */
    private double lightX;
    /** Vertical place of the light on the target. */
    private double lightY;
    /** Radius of the light on the target. */
    private double radius;
    /** Left edge of the pixels of the light. */
    private int left;
    /** Top edge of the pixels of the light. */
    private int top;
    /** Right edge of the pixels of the light. */
    private int right;
    /** Bottom edge of the pixels of the light. */
    private int bottom;
    /** Height of the target in pixels. */
    private int height;

    /**
     * Creates the shadows; their objects are made at the first one.
     *
     * @param version The shading language version of the contexts, {@value GlShaders#ES_100} or
     *            {@value GlShaders#DESKTOP_120}.
     */
    GlShadows(int version)
    {
        vertex = GlShaders.vertexHeader(version) + GlShadowShaders.VERTEX;
        fragment = GlShaders.fragmentHeader(version) + GlShadowShaders.FRAGMENT;
    }

    /**
     * Chooses a light and looks for its first shadow.
     *
     * @param stage The lighting stage.
     * @param light The light.
     * @param map The light map.
     * @return {@code true} if it has one: {@link #draw(Gl, int, float, float)} is then called.
     */
    boolean begin(RenderStage stage, int light, GlTarget map)
    {
        boolean found = false;
        if (stage.getOccluderCount() > 0)
        {
            lightX = stage.getPlacedLightX(light);
            lightY = stage.getPlacedLightY(light);
            radius = stage.getLightRadius(light) * (double) stage.getViewportZoom();
            height = map.getHeight();
            left = Math.max((int) Math.floor(lightX - radius), stage.getClipLeft(map.getWidth()));
            right = Math.min((int) Math.ceil(lightX + radius), stage.getClipRight(map.getWidth()));
            top = Math.max((int) Math.floor(lightY - radius), stage.getClipTop(height));
            bottom = Math.min((int) Math.ceil(lightY + radius), stage.getClipBottom(height));
            if (left < right && top < bottom)
            {
                shadows.begin(stage, light, left, top, right, bottom);
                found = shadows.next();
            }
        }
        return found;
    }

    /**
     * Draws the shadows of the light in the alpha of the bound light map. The program, the buffer, the first three
     * attributes, the blend function and the scissor are changed.
     *
     * @param gl The binding.
     * @param current The generation of the current context.
     * @param frameX The horizontal scale from the pixels of the map to the clip coordinates.
     * @param frameY The vertical scale from the pixels of the map to the clip coordinates.
     */
    void draw(Gl gl, int current, float frameX, float frameY)
    {
        prepare(gl, current);
        gl.glUseProgram(program);
        gl.glUniform2f(frameLocation, frameX, frameY);
        gl.glUniform2f(lightLocation, (float) lightX, (float) (height - lightY));
        gl.glUniform1f(scaleLocation, (float) (1.0 / radius));
        gl.glBlendFuncSeparate(GlValues.ZERO, GlValues.ONE, GlValues.ONE, GlValues.ONE);
        GlScissor.set(gl, left, top, right, bottom, height);
        gl.glBindBuffer(GlValues.ARRAY_BUFFER, vertexBuffer);
        gl.glEnableVertexAttribArray(0);
        gl.glVertexAttribPointer(0, PAIR, GlValues.FLOAT, false, STRIDE, 0);
        gl.glEnableVertexAttribArray(1);
        gl.glVertexAttribPointer(1, QUADRUPLE, GlValues.FLOAT, false, STRIDE, EDGE_VALUE * Float.BYTES);
        gl.glEnableVertexAttribArray(SIZE_ATTRIBUTE);
        gl.glVertexAttribPointer(SIZE_ATTRIBUTE, 1, GlValues.FLOAT, false, STRIDE, SIZE_VALUE * Float.BYTES);
        int count = 0;
        boolean reading = true;
        while (reading)
        {
            count = write(count);
            reading = shadows.next();
            if (!reading || count > (BATCH_SHADOWS - 1) * SHADOW_VERTICES)
            {
                final int bytes = count * STRIDE;
                gl.glBufferData(GlValues.ARRAY_BUFFER, bytes, values, GlValues.DYNAMIC_DRAW);
                gl.glDrawArrays(GlValues.TRIANGLES, 0, count);
                count = 0;
            }
        }
    }

    /**
     * Returns the left edge of the pixels of the light.
     *
     * @return The first column.
     */
    int getLeft()
    {
        return left;
    }

    /**
     * Returns the top edge of the pixels of the light.
     *
     * @return The first line.
     */
    int getTop()
    {
        return top;
    }

    /**
     * Returns the right edge of the pixels of the light.
     *
     * @return The column after the last one.
     */
    int getRight()
    {
        return right;
    }

    /**
     * Returns the bottom edge of the pixels of the light.
     *
     * @return The line after the last one.
     */
    int getBottom()
    {
        return bottom;
    }

    /**
     * Writes the triangles of the shadow read after those of the batch.
     *
     * @param count The number of vertices of the batch.
     * @return The number of vertices with those of the shadow.
     */
    private int write(int count)
    {
        int written = count;
        for (int point = 2; point < shadows.getPointCount(); point++)
        {
            write(written, 0);
            write(written + 1, point - 1);
            write(written + 2, point);
            written += CORNERS;
        }
        return written;
    }

    /**
     * Writes a vertex.
     *
     * @param index The index of the vertex in the batch.
     * @param point The point of the polygon of the shadow read.
     */
    private void write(int index, int point)
    {
        int value = index * VERTEX_VALUES;
        values.put(value, (float) (lightX + shadows.getPointX(point)));
        values.put(value + 1, (float) (lightY + shadows.getPointY(point)));
        value += PAIR;
        values.put(value, (float) (shadows.getStartX() / radius));
        values.put(value + 1, (float) (shadows.getStartY() / radius));
        value += PAIR;
        values.put(value, (float) (shadows.getEndX() / radius));
        values.put(value + 1, (float) (shadows.getEndY() / radius));
        values.put(value + PAIR, (float) (shadows.getSize() / radius));
    }

    /**
     * Makes the program and the vertex buffer in a new context, and the vertex values at the first shadow.
     *
     * @param gl The binding.
     * @param current The generation of the current context.
     */
    private void prepare(Gl gl, int current)
    {
        if (values == null)
        {
            values = ByteBuffer.allocateDirect(BATCH_VALUES * Float.BYTES)
                               .order(ByteOrder.nativeOrder())
                               .asFloatBuffer();
        }
        if (generation != current)
        {
            program = GlPrograms.link(gl, vertex, fragment, GlShadowShaders.ATTRIBUTES);
            generation = current;
            frameLocation = gl.glGetUniformLocation(program, GlShaders.FRAME);
            lightLocation = gl.glGetUniformLocation(program, GlShadowShaders.LIGHT);
            scaleLocation = gl.glGetUniformLocation(program, GlShadowShaders.SCALE);
            gl.glGenBuffers(1, names, 0);
            vertexBuffer = names[0];
        }
    }
}
