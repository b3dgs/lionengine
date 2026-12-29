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

import com.b3dgs.lionengine.render.RenderStage;

/**
 * Lighting stages of the OpenGL renderer: the logical frame inside the viewport of a stage multiplied by its light map
 * (ADR-0209, REQ-SPRITE-016, REQ-SPRITE-017).
 *
 * <p>
 * The light map is a render target of the logical size, cleared to the ambient color inside the viewport, clipped to
 * the frame, with the scissor test. Each light is one quad of its bounding square, clipped to the viewport on the CPU,
 * drawn by the light program with the blend function {@code (ONE, ONE)} on the colors and {@code (ZERO, ONE)} on the
 * alpha, the target clamping each sum at {@code 1}: its vertices give the light color times its intensity, the
 * offset of each corner from the light and the height of the light, in radius units, from which the fragment stage
 * computes the falloff; in a frame with normals ({@link GlNormals}), the program with normals reads the normal image
 * on unit {@code 0} at the fragment coordinates and multiplies the light by its diffuse factor. The quads
 * are drawn in batches of at most {@link #BATCH_LIGHTS} lights. Then the light map is drawn over the frame inside the
 * viewport with the blend function {@code (DST_COLOR, ZERO)} on the colors and {@code (ZERO, ONE)} on the alpha: the
 * frame multiplied by the light map, still opaque.
 * </p>
 *
 * <p>
 * In a stage with occluders, the alpha of the map starts at {@code 0} and holds the part of one light hidden from each
 * pixel ({@link GlShadows}, ADR-0603, REQ-SPRITE-023): a light that has a shadow is drawn alone after its shadows, its
 * colors blended with {@code (ONE_MINUS_DST_ALPHA, ONE)} and the alpha set back to {@code 0}. The other lights keep
 * their batches.
 * </p>
 *
 * <p>
 * The programs, the vertex buffer and the target are made at the first
 * lighting of each context, the vertex values at the first lighting. Thread: the thread of the context.
 * </p>
 */
final class GlLights
{
    /** Lights drawn by one call. */
    static final int BATCH_LIGHTS = 256;
    /** Vertices of the quad of a light: two triangles. */
    private static final int VERTICES_PER_LIGHT = 6;
    /** Values of a vertex: position, offset, color, height. */
    private static final int VERTEX_VALUES = 8;
    /** Index of the offset in the values of a vertex. */
    private static final int OFFSET_VALUE = 2;
    /** Index of the color in the values of a vertex. */
    private static final int COLOR_VALUE = 4;
    /** Index of the height in the values of a vertex. */
    private static final int HEIGHT_VALUE = 7;
    /** Values of the quad of a light. */
    private static final int LIGHT_VALUES = VERTICES_PER_LIGHT * VERTEX_VALUES;
    /** Bytes of a {@code float}. */
    private static final int FLOAT_BYTES = 4;
    /** Bytes of a vertex. */
    private static final int STRIDE = VERTEX_VALUES * FLOAT_BYTES;
    /** Components of a position or an offset. */
    private static final int PAIR = 2;
    /** Components of a color. */
    private static final int RGB = 3;
    /** Index of the color attribute. */
    private static final int COLOR_ATTRIBUTE = 2;
    /** Index of the height attribute. */
    private static final int HEIGHT_ATTRIBUTE = 3;
    /** Largest value of a color channel. */
    private static final double CHANNEL_MAX = 255.0;
    /** Mask of a color channel. */
    private static final int MASK = 0xFF;
    /** Shift of the red channel. */
    private static final int RED = 16;
    /** Shift of the green channel. */
    private static final int GREEN = 8;
    /** Corners of the two triangles of a quad: {@code -1} for the low edge, {@code 1} for the high edge, x then y. */
    private static final int[] CORNERS =
    {
        -1, -1, 1, -1, 1, 1, -1, -1, 1, 1, -1, 1
    };

    /**
     * Returns a channel of a color, in {@code [0, 1]}.
     *
     * @param color The color, {@code 0xRRGGBB}.
     * @param shift The shift of the channel.
     * @return The channel.
     */
    private static double channel(int color, int shift)
    {
        return (color >> shift & MASK) / CHANNEL_MAX;
    }

    /** Light map. */
    private final GlTarget map = new GlTarget();
    /** Shadows of the lights. */
    private final GlShadows shadows;
    /** Scratch array of names. */
    private final int[] names = new int[1];
    /** Source of the vertex shader, with its header. */
    private final String vertex;
    /** Source of the fragment shader, with its header. */
    private final String fragment;
    /** Source of the fragment shader with normals, with its header. */
    private final String normalFragment;
    /** Vertex values of a batch, {@code null} until the first lighting. */
    private FloatBuffer values;
    /** Generation of the context the objects were made in, {@code 0} before. */
    private int generation;
    /** Light program. */
    private int program;
    /** Location of the frame uniform. */
    private int frameLocation;
    /** Light program with normals. */
    private int normalProgram;
    /** Location of the frame uniform of the program with normals. */
    private int normalFrameLocation;
    /** Location of the frame size uniform of the program with normals. */
    private int frameSizeLocation;
    /** Location of the normal image uniform of the program with normals. */
    private int normalsLocation;
    /** Vertex buffer. */
    private int vertexBuffer;

    /**
     * Creates the lighting; its objects are made at the first lighting.
     *
     * @param version The shading language version of the contexts, {@value GlShaders#ES_100} or
     *            {@value GlShaders#DESKTOP_120}.
     */
    GlLights(int version)
    {
        shadows = new GlShadows(version);
        vertex = GlShaders.vertexHeader(version) + GlShaders.LIGHT_VERTEX;
        fragment = GlShaders.fragmentHeader(version) + GlShaders.LIGHT_FRAGMENT;
        normalFragment = GlShaders.fragmentHeader(version) + GlShaders.LIGHT_NORMAL_FRAGMENT;
    }

    /**
     * Runs a lighting stage on the logical frame. A viewport outside the frame changes nothing. The frame stays bound,
     * with the scissor test and blending on when the lighting ran.
     *
     * @param gl The binding.
     * @param presenter The presenter, prepared, drawing the light map over the frame.
     * @param frame The logical frame, drawn up to the stage.
     * @param stage The stage.
     * @param current The generation of the current context.
     * @param normals The texture name of the normal image, {@link GlNormals#NONE} for none.
     * @return {@code true} if the lighting ran and changed the state of the binding.
     */
    boolean run(Gl gl, GlPresenter presenter, GlTarget frame, RenderStage stage, int current, int normals)
    {
        final int width = frame.getWidth();
        final int height = frame.getHeight();
        final boolean visible = GlScissor.isVisible(stage, width, height);
        if (visible)
        {
            prepare(gl, current);
            map.ensure(gl, width, height, current);
            map.bind(gl);
            GlScissor.set(gl, stage, width, height);
            final int ambient = stage.getAmbient();
            gl.glClearColor((float) channel(ambient, RED),
                            (float) channel(ambient, GREEN),
                            (float) channel(ambient, 0),
                            stage.getOccluderCount() > 0 ? 0.0F : 1.0F);
            gl.glClear(GlValues.COLOR_BUFFER_BIT);
            gl.glEnable(GlValues.BLEND);
            if (stage.getLightCount() > 0)
            {
                begin(gl, normals);
                drawLights(gl, stage, normals);
            }
            frame.bind(gl);
            gl.glBlendFuncSeparate(GlValues.DST_COLOR, GlValues.ZERO, GlValues.ZERO, GlValues.ONE);
            presenter.draw(gl, map.getTexture(), GlValues.NEAREST);
        }
        return visible;
    }

    /**
     * Sets the state that draws the lights into the bound light map: program, blending and vertex buffer.
     *
     * @param gl The binding.
     * @param normals The texture name of the normal image, {@link GlNormals#NONE} for none.
     */
    private void begin(Gl gl, int normals)
    {
        use(gl, normals);
        gl.glBlendFuncSeparate(GlValues.ONE, GlValues.ONE, GlValues.ZERO, GlValues.ONE);
        gl.glBindBuffer(GlValues.ARRAY_BUFFER, vertexBuffer);
        gl.glEnableVertexAttribArray(0);
        gl.glVertexAttribPointer(0, PAIR, GlValues.FLOAT, false, STRIDE, 0);
        gl.glEnableVertexAttribArray(1);
        gl.glVertexAttribPointer(1, PAIR, GlValues.FLOAT, false, STRIDE, OFFSET_VALUE * FLOAT_BYTES);
        gl.glEnableVertexAttribArray(COLOR_ATTRIBUTE);
        gl.glVertexAttribPointer(COLOR_ATTRIBUTE, RGB, GlValues.FLOAT, false, STRIDE, COLOR_VALUE * FLOAT_BYTES);
        gl.glEnableVertexAttribArray(HEIGHT_ATTRIBUTE);
        gl.glVertexAttribPointer(HEIGHT_ATTRIBUTE, 1, GlValues.FLOAT, false, STRIDE, HEIGHT_VALUE * FLOAT_BYTES);
    }

    /**
     * Draws the lights of a stage into the bound light map, in batches, those that have a shadow one by one.
     *
     * @param gl The binding.
     * @param stage The stage.
     * @param normals The texture name of the normal image, {@link GlNormals#NONE} for none.
     */
    private void drawLights(Gl gl, RenderStage stage, int normals)
    {
        int quads = 0;
        for (int light = 0; light < stage.getLightCount(); light++)
        {
            if (quads == BATCH_LIGHTS)
            {
                draw(gl, quads);
                quads = 0;
            }
            if (shadows.begin(stage, light, map))
            {
                draw(gl, quads);
                quads = 0;
                drawShadowed(gl, stage, light, normals);
            }
            else if (write(stage, light, quads))
            {
                quads++;
            }
        }
        draw(gl, quads);
        gl.glDisableVertexAttribArray(HEIGHT_ATTRIBUTE);
    }

    /**
     * Draws a light after its shadows. Its quad holds every pixel whose center it may reach, so that each alpha its
     * shadows wrote is set back.
     *
     * @param gl The binding.
     * @param stage The stage.
     * @param light The light.
     * @param normals The texture name of the normal image, {@link GlNormals#NONE} for none.
     */
    private void drawShadowed(Gl gl, RenderStage stage, int light, int normals)
    {
        shadows.draw(gl, generation, (float) (2.0 / map.getWidth()), (float) (2.0 / map.getHeight()));
        begin(gl, normals);
        gl.glBlendFuncSeparate(GlValues.ONE_MINUS_DST_ALPHA, GlValues.ONE, GlValues.ZERO, GlValues.ZERO);
        write(stage, light, 0, shadows.getLeft(), shadows.getTop(), shadows.getRight(), shadows.getBottom());
        draw(gl, 1);
        gl.glBlendFuncSeparate(GlValues.ONE, GlValues.ONE, GlValues.ZERO, GlValues.ONE);
        GlScissor.set(gl, stage, map.getWidth(), map.getHeight());
    }

    /**
     * Uses the light program, the one with normals when the frame has a normal image, bound on unit {@code 0}.
     *
     * @param gl The binding.
     * @param normals The texture name of the normal image, {@link GlNormals#NONE} for none.
     */
    private void use(Gl gl, int normals)
    {
        final float frameX = (float) (2.0 / map.getWidth());
        final float frameY = (float) (2.0 / map.getHeight());
        if (normals == GlNormals.NONE)
        {
            gl.glUseProgram(program);
            gl.glUniform2f(frameLocation, frameX, frameY);
        }
        else
        {
            gl.glUseProgram(normalProgram);
            gl.glUniform2f(normalFrameLocation, frameX, frameY);
            gl.glUniform2f(frameSizeLocation, (float) map.getWidth(), (float) map.getHeight());
            gl.glUniform1i(normalsLocation, 0);
            gl.glActiveTexture(GlValues.TEXTURE0);
            gl.glBindTexture(GlValues.TEXTURE_2D, normals);
        }
    }

    /**
     * Writes the quad of a light, its bounding square clipped to the viewport, after the quads of the batch: its
     * position, radius and height multiplied by the zoom of the viewport, from its top-left corner (ADR-0351),
     * the position turned with the view (ADR-0557).
     *
     * @param stage The stage.
     * @param light The light.
     * @param quad The rank of the quad in the batch.
     * @return {@code true} if written, {@code false} if the light is outside the viewport.
     */
    private boolean write(RenderStage stage, int light, int quad)
    {
        final double zoom = stage.getViewportZoom();
        final double x = stage.getPlacedLightX(light);
        final double y = stage.getPlacedLightY(light);
        final double radius = stage.getLightRadius(light) * zoom;
        final double startX = Math.max(x - radius, stage.getClipLeft(map.getWidth()));
        final double endX = Math.min(x + radius, stage.getClipRight(map.getWidth()));
        final double startY = Math.max(y - radius, stage.getClipTop(map.getHeight()));
        final double endY = Math.min(y + radius, stage.getClipBottom(map.getHeight()));
        final boolean inside = startX < endX && startY < endY;
        if (inside)
        {
            write(stage, light, quad, startX, startY, endX, endY);
        }
        return inside;
    }

    /**
     * Writes a quad of a light after the quads of the batch.
     *
     * @param stage The stage.
     * @param light The light.
     * @param quad The rank of the quad in the batch.
     * @param startX The left edge of the quad in pixels.
     * @param startY The top edge of the quad in pixels.
     * @param endX The right edge of the quad in pixels.
     * @param endY The bottom edge of the quad in pixels.
     */
    private void write(RenderStage stage, int light, int quad, double startX, double startY, double endX, double endY)
    {
        final double zoom = stage.getViewportZoom();
        final double x = stage.getPlacedLightX(light);
        final double y = stage.getPlacedLightY(light);
        final double radius = stage.getLightRadius(light) * zoom;
        final double intensity = stage.getLightIntensity(light);
        final int color = stage.getLightColor(light);
        final float red = (float) (channel(color, RED) * intensity);
        final float green = (float) (channel(color, GREEN) * intensity);
        final float blue = (float) (channel(color, 0) * intensity);
        final float height = (float) (stage.getLightHeight(light) * zoom / radius);
        int index = quad * LIGHT_VALUES;
        for (int corner = 0; corner < CORNERS.length; corner += PAIR)
        {
            final double cornerX = CORNERS[corner] < 0 ? startX : endX;
            final double cornerY = CORNERS[corner + 1] < 0 ? startY : endY;
            values.put(index, (float) cornerX);
            values.put(index + 1, (float) cornerY);
            values.put(index + OFFSET_VALUE, (float) ((cornerX - x) / radius));
            values.put(index + OFFSET_VALUE + 1, (float) ((cornerY - y) / radius));
            values.put(index + COLOR_VALUE, red);
            values.put(index + COLOR_VALUE + 1, green);
            values.put(index + COLOR_VALUE + 2, blue);
            values.put(index + HEIGHT_VALUE, height);
            index += VERTEX_VALUES;
        }
    }

    /**
     * Sends the quads of a batch to the vertex buffer and draws them.
     *
     * @param gl The binding.
     * @param quads The number of quads, none to draw nothing.
     */
    private void draw(Gl gl, int quads)
    {
        if (quads > 0)
        {
            gl.glBufferData(GlValues.ARRAY_BUFFER, quads * LIGHT_VALUES * FLOAT_BYTES, values, GlValues.DYNAMIC_DRAW);
            gl.glDrawArrays(GlValues.TRIANGLES, 0, quads * VERTICES_PER_LIGHT);
        }
    }

    /**
     * Makes the program and the vertex buffer in a new context, and the vertex values at the first lighting.
     *
     * @param gl The binding.
     * @param current The generation of the current context.
     */
    private void prepare(Gl gl, int current)
    {
        if (values == null)
        {
            values = ByteBuffer.allocateDirect(BATCH_LIGHTS * LIGHT_VALUES * FLOAT_BYTES)
                               .order(ByteOrder.nativeOrder())
                               .asFloatBuffer();
        }
        if (generation != current)
        {
            program = GlPrograms.link(gl, vertex, fragment, GlShaders.LIGHT_ATTRIBUTES);
            generation = current;
            frameLocation = gl.glGetUniformLocation(program, GlShaders.FRAME);
            normalProgram = GlPrograms.link(gl, vertex, normalFragment, GlShaders.LIGHT_ATTRIBUTES);
            normalFrameLocation = gl.glGetUniformLocation(normalProgram, GlShaders.FRAME);
            frameSizeLocation = gl.glGetUniformLocation(normalProgram, GlShaders.FRAME_SIZE);
            normalsLocation = gl.glGetUniformLocation(normalProgram, GlShaders.NORMALS);
            gl.glGenBuffers(1, names, 0);
            vertexBuffer = names[0];
        }
    }
}
