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

import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.ShortBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Fake {@link Gl} binding for the JVM tests of the OpenGL renderer (ADR-0045, ADR-0114).
 *
 * <p>
 * It keeps the state a test reads instead of drawing pixels: the objects by name (one counter for every kind, from
 * {@code 1}) and whether they were deleted or lost, the image of each texture as RGBA bytes with its filters, the data
 * of each buffer, the source of each shader, the uniform values of each program by name, the attribute indices bound
 * to each program, the bindings (a texture per unit), the enabled capabilities, the viewport, the scissor box, the
 * clear color, and each draw call with a copy of the vertices it read (recording can be turned off for the allocation
 * tests). It can refuse a compilation, a link or a framebuffer, cap
 * the texture size, and lose every object as a context loss would. Shaders compile and programs link unless refused;
 * every name of a uniform is active. Single-threaded, as a context.
 * </p>
 *
 * @since 11.0.0
 */
public final class FakeGl implements Gl
{
    /** Value returned for a complete framebuffer. */
    public static final int COMPLETE = GlValues.FRAMEBUFFER_COMPLETE;
    /** Default maximum texture size. */
    public static final int DEFAULT_MAX_TEXTURE_SIZE = 4096;
    /** Kind of a texture name. */
    private static final int TEXTURE = 1;
    /** Kind of a buffer name. */
    private static final int BUFFER = 2;
    /** Kind of a framebuffer name. */
    private static final int FRAMEBUFFER = 3;
    /** Kind of a shader name. */
    private static final int SHADER = 4;
    /** Kind of a program name. */
    private static final int PROGRAM = 5;
    /** Initial number of names. */
    private static final int NAMES = 64;
    /** Values of a uniform. */
    private static final int UNIFORM_VALUES = 2;
    /** Values of a vertex of the sprite program. */
    private static final int SPRITE_VERTEX = 8;
    /** Values of a vertex of the present program. */
    private static final int PRESENT_VERTEX = 4;
    /** Indices of a quad. */
    private static final int QUAD_INDICES = 6;
    /** Vertices of a quad. */
    private static final int QUAD_VERTICES = 4;
    /** Texture units tracked. */
    private static final int UNITS = 2;

    /**
     * A recorded draw call.
     *
     * @param mode The primitive mode.
     * @param count The number of indices or vertices.
     * @param program The program in use.
     * @param framebuffer The bound framebuffer, {@code 0} for the surface.
     * @param texture The texture bound to unit {@code 0}.
     * @param texture1 The texture bound to unit {@code 1}, {@code 0} for none.
     * @param viewport The viewport: x, y, width, height.
     * @param scissor The scissor box, {@code null} when the scissor test is off.
     * @param blend {@code true} if blending is on.
     * @param filter The magnification filter of the texture.
     * @param vertices The vertex values read: 8 per vertex for indexed draws (sprites), otherwise the values of each
     *            vertex from the first one, as many per vertex as the stride of the attribute {@code 0} (4 for the
     *            present quads, 8 for the libretro quads).
     */
    public record Draw(int mode,
                       int count,
                       int program,
                       int framebuffer,
                       int texture,
                       int texture1,
                       int[] viewport,
                       int[] scissor,
                       boolean blend,
                       int filter,
                       float[] vertices)
    {
        // Values only.
    }

    /** Kinds by name. */
    private int[] kinds = new int[NAMES];
    /** Lost or deleted names. */
    private boolean[] gone = new boolean[NAMES];
    /** Texture widths by name. */
    private int[] widths = new int[NAMES];
    /** Texture heights by name. */
    private int[] heights = new int[NAMES];
    /** Texture images by name, RGBA bytes, {@code null} without data. */
    private byte[][] images = new byte[NAMES][];
    /** Texture magnification filters by name. */
    private int[] filters = new int[NAMES];
    /** Float data of the buffers by name. */
    private float[][] floats = new float[NAMES][];
    /** Short data of the buffers by name. */
    private short[][] shorts = new short[NAMES][];
    /** Shader sources by name. */
    private String[] sources = new String[NAMES];
    /** Shader types by name. */
    private int[] types = new int[NAMES];
    /** Shaders attached to the programs, by program name. */
    private List<List<Integer>> attached = new ArrayList<>();
    /** Uniform locations by program and name. */
    private final Map<String, Integer> locations = new HashMap<>();
    /** Attribute indices by program and name. */
    private final Map<String, Integer> attributes = new HashMap<>();
    /** Bound textures, by unit. */
    private final int[] textures = new int[UNITS];
    /** Uniform names by location. */
    private final List<String> uniformNames = new ArrayList<>();
    /** Uniform values by location. */
    private final List<float[]> uniformValues = new ArrayList<>();
    /** Recorded draws. */
    private final List<Draw> draws = new ArrayList<>();
    /** Enabled capabilities, {@link #enabledCount} from the start. */
    private final int[] enabled = new int[QUAD_VERTICES];
    /** Viewport. */
    private final int[] viewport = new int[QUAD_VERTICES];
    /** Scissor box. */
    private final int[] scissor = new int[QUAD_VERTICES];
    /** Clear color. */
    private final float[] clearColor = new float[QUAD_VERTICES];
    /** Number of enabled capabilities. */
    private int enabledCount;
    /** Last name given. */
    private int last;
    /** Bound texture of the active unit. */
    private int texture;
    /** Active texture unit, from {@code 0}. */
    private int unit;
    /** Stride of the attribute {@code 0} in values. */
    private int stride = PRESENT_VERTEX;
    /** Bound array buffer. */
    private int arrayBuffer;
    /** Bound element array buffer. */
    private int elementBuffer;
    /** Bound framebuffer. */
    private int framebuffer;
    /** Program in use. */
    private int program;
    /** Number of clears. */
    private int clears;
    /** Number of texture uploads with data. */
    private int uploads;
    /** Whether draws are recorded. */
    private boolean recording = true;
    /** Text of a refused compilation, {@code null} to compile. */
    private String compileError;
    /** Text of a refused link, {@code null} to link. */
    private String linkError;
    /** Status of the framebuffers. */
    private int framebufferStatus = COMPLETE;
    /** Maximum texture size. */
    private int maxTextureSize = DEFAULT_MAX_TEXTURE_SIZE;

    /**
     * Creates a binding without objects.
     */
    public FakeGl()
    {
        super();
    }

    /**
     * Loses every object, as a context loss does: their names stay known but they are gone.
     */
    public void lose()
    {
        Arrays.fill(gone, 0, last + 1, true);
        texture = 0;
        Arrays.fill(textures, 0);
        arrayBuffer = 0;
        elementBuffer = 0;
        framebuffer = 0;
        program = 0;
    }

    /**
     * Turns the recording of the draws on or off.
     *
     * @param enabled {@code true} to record the draws.
     */
    public void setRecording(boolean enabled)
    {
        recording = enabled;
    }

    /**
     * Makes the next compilations fail, or succeed again.
     *
     * @param error The log of the failure, {@code null} to compile.
     */
    public void setCompileError(String error)
    {
        compileError = error;
    }

    /**
     * Makes the next links fail, or succeed again.
     *
     * @param error The log of the failure, {@code null} to link.
     */
    public void setLinkError(String error)
    {
        linkError = error;
    }

    /**
     * Sets the status returned for the framebuffers.
     *
     * @param status The status, {@link #COMPLETE} by default.
     */
    public void setFramebufferStatus(int status)
    {
        framebufferStatus = status;
    }

    /**
     * Sets the maximum texture size.
     *
     * @param size The size in pixels.
     */
    public void setMaxTextureSize(int size)
    {
        maxTextureSize = size;
    }

    /**
     * Returns the recorded draws.
     *
     * @return The draws, in call order.
     */
    public List<Draw> getDraws()
    {
        return draws;
    }

    /**
     * Forgets the recorded draws and the clear count.
     */
    public void clearDraws()
    {
        draws.clear();
        clears = 0;
    }

    /**
     * Returns the number of clears since the last {@link #clearDraws()}.
     *
     * @return The number of clears.
     */
    public int getClears()
    {
        return clears;
    }

    /**
     * Returns the number of texture images given with data.
     *
     * @return The number of uploads.
     */
    public int getUploads()
    {
        return uploads;
    }

    /**
     * Returns the number of living textures: created, not deleted, not lost.
     *
     * @return The number of textures.
     */
    public int getLiveTextures()
    {
        int count = 0;
        for (int name = 1; name <= last; name++)
        {
            if (kinds[name] == TEXTURE && !gone[name])
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Tells whether an object is gone: deleted or lost.
     *
     * @param name The name.
     * @return {@code true} if gone.
     */
    public boolean isGone(int name)
    {
        return gone[name];
    }

    /**
     * Returns the image of a texture.
     *
     * @param name The texture name.
     * @return The RGBA bytes, {@code null} if given without data.
     */
    public byte[] getImage(int name)
    {
        return images[name];
    }

    /**
     * Returns the width of a texture.
     *
     * @param name The texture name.
     * @return The width in pixels.
     */
    public int getWidth(int name)
    {
        return widths[name];
    }

    /**
     * Returns the height of a texture.
     *
     * @param name The texture name.
     * @return The height in pixels.
     */
    public int getHeight(int name)
    {
        return heights[name];
    }

    /**
     * Returns the source of the fragment shader attached to a program.
     *
     * @param name The program name.
     * @return The source, {@code null} if none.
     */
    public String getFragmentSource(int name)
    {
        for (final Integer shader : attached.get(name))
        {
            if (types[shader] == GlValues.FRAGMENT_SHADER)
            {
                return sources[shader];
            }
        }
        return null;
    }

    /**
     * Returns the source of the vertex shader attached to a program.
     *
     * @param name The program name.
     * @return The source, {@code null} if none.
     */
    public String getVertexSource(int name)
    {
        for (final Integer shader : attached.get(name))
        {
            if (types[shader] == GlValues.VERTEX_SHADER)
            {
                return sources[shader];
            }
        }
        return null;
    }

    /**
     * Returns the values last set for a uniform of a program.
     *
     * @param name The program name.
     * @param uniform The uniform name.
     * @return The values ({@code [x, y]}, only {@code x} for one value), {@code null} if never located.
     */
    public float[] getUniform(int name, String uniform)
    {
        final Integer location = locations.get(name + ":" + uniform);
        return location == null ? null : uniformValues.get(location);
    }

    /**
     * Returns the index bound to an attribute of a program.
     *
     * @param name The program name.
     * @param attribute The attribute name.
     * @return The index, {@code -1} if none was bound.
     */
    public int getAttribute(int name, String attribute)
    {
        final Integer index = attributes.get(name + ":" + attribute);
        return index == null ? -1 : index.intValue();
    }

    /**
     * Returns the clear color.
     *
     * @return The red, green, blue and alpha values.
     */
    public float[] getClearColor()
    {
        return clearColor.clone();
    }

    /**
     * Returns the bound framebuffer.
     *
     * @return The framebuffer name, {@code 0} for the surface.
     */
    public int getFramebuffer()
    {
        return framebuffer;
    }

    /**
     * Tells whether a capability is enabled.
     *
     * @param cap The capability.
     * @return {@code true} if enabled.
     */
    public boolean isEnabled(int cap)
    {
        return indexOf(cap) >= 0;
    }

    /**
     * Returns the index of an enabled capability.
     *
     * @param cap The capability.
     * @return The index in {@link #enabled}, {@code -1} if disabled.
     */
    private int indexOf(int cap)
    {
        for (int i = 0; i < enabledCount; i++)
        {
            if (enabled[i] == cap)
            {
                return i;
            }
        }
        return -1;
    }

    /**
     * Gives the next name.
     *
     * @param kind The kind of the object.
     * @return The name.
     */
    private int next(int kind)
    {
        last++;
        if (last == kinds.length)
        {
            final int size = kinds.length * 2;
            kinds = Arrays.copyOf(kinds, size);
            gone = Arrays.copyOf(gone, size);
            widths = Arrays.copyOf(widths, size);
            heights = Arrays.copyOf(heights, size);
            images = Arrays.copyOf(images, size);
            filters = Arrays.copyOf(filters, size);
            floats = Arrays.copyOf(floats, size);
            shorts = Arrays.copyOf(shorts, size);
            sources = Arrays.copyOf(sources, size);
            types = Arrays.copyOf(types, size);
        }
        kinds[last] = kind;
        while (attached.size() <= last)
        {
            attached.add(new ArrayList<>());
        }
        return last;
    }

    /**
     * Gives names.
     *
     * @param kind The kind of the objects.
     * @param count The number of names.
     * @param names The array receiving them.
     * @param offset The index of the first.
     */
    private void generate(int kind, int count, int[] names, int offset)
    {
        for (int i = 0; i < count; i++)
        {
            names[offset + i] = next(kind);
        }
    }

    /**
     * Deletes names.
     *
     * @param count The number of names.
     * @param names The names.
     * @param offset The index of the first.
     */
    private void delete(int count, int[] names, int offset)
    {
        for (int i = 0; i < count; i++)
        {
            gone[names[offset + i]] = true;
        }
    }

    /**
     * Copies the vertices a draw reads from the bound array buffer.
     *
     * @param values The number of values.
     * @return The copy.
     */
    private float[] vertices(int values)
    {
        return vertices(0, values);
    }

    /**
     * Copies the vertices of the bound array buffer from an index.
     *
     * @param from The index of the first value.
     * @param values The number of values.
     * @return The copy.
     */
    private float[] vertices(int from, int values)
    {
        final float[] data = floats[arrayBuffer];
        if (data == null)
        {
            return new float[0];
        }
        final int start = Math.min(from, data.length);
        return Arrays.copyOfRange(data, start, Math.min(start + values, data.length));
    }

    /**
     * Records a draw.
     *
     * @param mode The primitive mode.
     * @param count The number of indices or vertices.
     * @param vertices The vertices read.
     */
    private void addDraw(int mode, int count, float[] vertices)
    {
        draws.add(new Draw(mode,
                           count,
                           program,
                           framebuffer,
                           textures[0],
                           textures[1],
                           viewport.clone(),
                           isEnabled(GlValues.SCISSOR_TEST) ? scissor.clone() : null,
                           isEnabled(GlValues.BLEND),
                           filters[textures[0]],
                           vertices));
    }

    /**
     * Stores buffer data at an offset in bytes.
     *
     * @param offset The byte offset.
     * @param size The size in bytes.
     * @param data The data.
     */
    private void store(int offset, int size, Buffer data)
    {
        if (data instanceof final FloatBuffer values)
        {
            final int start = offset / Float.BYTES;
            for (int i = 0; i < size / Float.BYTES; i++)
            {
                floats[arrayBuffer][start + i] = values.get(values.position() + i);
            }
        }
        else if (data instanceof final ShortBuffer values)
        {
            final int start = offset / Short.BYTES;
            for (int i = 0; i < size / Short.BYTES; i++)
            {
                shorts[elementBuffer][start + i] = values.get(values.position() + i);
            }
        }
    }

    @Override
    public void glActiveTexture(int unit)
    {
        this.unit = unit - GlValues.TEXTURE0;
        texture = textures[this.unit];
    }

    @Override
    public void glAttachShader(int name, int shader)
    {
        attached.get(name).add(Integer.valueOf(shader));
    }

    @Override
    public void glBindAttribLocation(int name, int index, String attribute)
    {
        attributes.put(name + ":" + attribute, Integer.valueOf(index));
    }

    @Override
    public void glBindBuffer(int target, int buffer)
    {
        if (target == GlValues.ARRAY_BUFFER)
        {
            arrayBuffer = buffer;
        }
        else
        {
            elementBuffer = buffer;
        }
    }

    @Override
    public void glBindFramebuffer(int target, int name)
    {
        framebuffer = name;
    }

    @Override
    public void glBindTexture(int target, int name)
    {
        texture = name;
        textures[unit] = name;
    }

    @Override
    public void glBlendFuncSeparate(int srcRgb, int dstRgb, int srcAlpha, int dstAlpha)
    {
        // The factors of the renderer are fixed.
    }

    @Override
    public void glBufferData(int target, int size, Buffer data, int usage)
    {
        if (target == GlValues.ARRAY_BUFFER)
        {
            floats[arrayBuffer] = new float[size / Float.BYTES];
        }
        else
        {
            shorts[elementBuffer] = new short[size / Short.BYTES];
        }
        if (data != null)
        {
            store(0, size, data);
        }
    }

    @Override
    public void glBufferSubData(int target, int offset, int size, Buffer data)
    {
        store(offset, size, data);
    }

    @Override
    public int glCheckFramebufferStatus(int target)
    {
        return framebufferStatus;
    }

    @Override
    public void glClear(int mask)
    {
        clears++;
    }

    @Override
    public void glClearColor(float red, float green, float blue, float alpha)
    {
        clearColor[0] = red;
        clearColor[1] = green;
        clearColor[2] = blue;
        clearColor[QUAD_VERTICES - 1] = alpha;
    }

    @Override
    public void glCompileShader(int shader)
    {
        // Compiled when the status is read.
    }

    @Override
    public int glCreateProgram()
    {
        return next(PROGRAM);
    }

    @Override
    public int glCreateShader(int type)
    {
        final int name = next(SHADER);
        types[name] = type;
        return name;
    }

    @Override
    public void glDeleteBuffers(int count, int[] names, int offset)
    {
        delete(count, names, offset);
    }

    @Override
    public void glDeleteFramebuffers(int count, int[] names, int offset)
    {
        delete(count, names, offset);
    }

    @Override
    public void glDeleteProgram(int name)
    {
        gone[name] = true;
    }

    @Override
    public void glDeleteShader(int shader)
    {
        gone[shader] = true;
    }

    @Override
    public void glDeleteTextures(int count, int[] names, int offset)
    {
        delete(count, names, offset);
    }

    @Override
    public void glDisable(int cap)
    {
        final int index = indexOf(cap);
        if (index >= 0)
        {
            enabledCount--;
            enabled[index] = enabled[enabledCount];
        }
    }

    @Override
    public void glDisableVertexAttribArray(int index)
    {
        // Attributes are not tracked.
    }

    @Override
    public void glDrawArrays(int mode, int first, int vertices)
    {
        if (recording)
        {
            addDraw(mode, vertices, vertices(first * stride, vertices * stride));
        }
    }

    @Override
    public void glDrawElements(int mode, int elements, int type, int indexOffset)
    {
        if (recording)
        {
            addDraw(mode, elements, vertices(elements / QUAD_INDICES * QUAD_VERTICES * SPRITE_VERTEX));
        }
    }

    @Override
    public void glEnable(int cap)
    {
        if (!isEnabled(cap))
        {
            enabled[enabledCount] = cap;
            enabledCount++;
        }
    }

    @Override
    public void glEnableVertexAttribArray(int index)
    {
        // Attributes are not tracked.
    }

    @Override
    public void glFramebufferTexture2D(int target, int attachment, int textureTarget, int name, int level)
    {
        // The attachment is not tracked.
    }

    @Override
    public void glGenBuffers(int count, int[] names, int offset)
    {
        generate(BUFFER, count, names, offset);
    }

    @Override
    public void glGenFramebuffers(int count, int[] names, int offset)
    {
        generate(FRAMEBUFFER, count, names, offset);
    }

    @Override
    public void glGenTextures(int count, int[] names, int offset)
    {
        generate(TEXTURE, count, names, offset);
    }

    @Override
    public void glGetIntegerv(int parameter, int[] values, int offset)
    {
        values[offset] = maxTextureSize;
    }

    @Override
    public String glGetProgramInfoLog(int name)
    {
        return linkError == null ? "" : linkError;
    }

    @Override
    public void glGetProgramiv(int name, int parameter, int[] values, int offset)
    {
        values[offset] = linkError == null ? 1 : 0;
    }

    @Override
    public String glGetShaderInfoLog(int shader)
    {
        return compileError == null ? "" : compileError;
    }

    @Override
    public void glGetShaderiv(int shader, int parameter, int[] values, int offset)
    {
        values[offset] = compileError == null ? 1 : 0;
    }

    @Override
    public int glGetUniformLocation(int name, String uniform)
    {
        final String key = name + ":" + uniform;
        final Integer known = locations.get(key);
        if (known != null)
        {
            return known.intValue();
        }
        final int location = uniformNames.size();
        uniformNames.add(uniform);
        uniformValues.add(new float[UNIFORM_VALUES]);
        locations.put(key, Integer.valueOf(location));
        return location;
    }

    @Override
    public void glLinkProgram(int name)
    {
        // Linked when the status is read.
    }

    @Override
    public void glPixelStorei(int parameter, int param)
    {
        // Rows are packed.
    }

    @Override
    public void glScissor(int x, int y, int width, int height)
    {
        scissor[0] = x;
        scissor[1] = y;
        scissor[2] = width;
        scissor[QUAD_VERTICES - 1] = height;
    }

    @Override
    public void glShaderSource(int shader, String source)
    {
        sources[shader] = source;
    }

    @Override
    public void glTexImage2D(int target,
                             int internalFormat,
                             int width,
                             int height,
                             int format,
                             int type,
                             Buffer pixels)
    {
        widths[texture] = width;
        heights[texture] = height;
        if (pixels instanceof final ByteBuffer bytes)
        {
            final byte[] image = new byte[width * height * QUAD_VERTICES];
            for (int i = 0; i < image.length; i++)
            {
                image[i] = bytes.get(bytes.position() + i);
            }
            images[texture] = image;
            uploads++;
        }
    }

    @Override
    public void glTexParameteri(int target, int parameter, int param)
    {
        if (parameter == GlValues.TEXTURE_MAG_FILTER)
        {
            filters[texture] = param;
        }
    }

    @Override
    public void glUniform1f(int location, float value)
    {
        uniformValues.get(location)[0] = value;
    }

    @Override
    public void glUniform1i(int location, int value)
    {
        uniformValues.get(location)[0] = (float) value;
    }

    @Override
    public void glUniform2f(int location, float vx, float vy)
    {
        final float[] values = uniformValues.get(location);
        values[0] = vx;
        values[1] = vy;
    }

    @Override
    public void glUniformMatrix4fv(int location, float[] values)
    {
        if (uniformValues.get(location).length != values.length)
        {
            uniformValues.set(location, new float[values.length]);
        }
        System.arraycopy(values, 0, uniformValues.get(location), 0, values.length);
    }

    @Override
    public void glUseProgram(int name)
    {
        program = name;
    }

    @Override
    public void glVertexAttribPointer(int index,
                                      int components,
                                      int type,
                                      boolean normalized,
                                      int stride,
                                      int bufferOffset)
    {
        if (index == 0)
        {
            this.stride = stride / Float.BYTES;
        }
    }

    @Override
    public void glViewport(int x, int y, int width, int height)
    {
        viewport[0] = x;
        viewport[1] = y;
        viewport[2] = width;
        viewport[QUAD_VERTICES - 1] = height;
    }
}
