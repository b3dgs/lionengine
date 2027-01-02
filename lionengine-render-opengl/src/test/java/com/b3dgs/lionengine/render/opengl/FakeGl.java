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
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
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
 * to each program, the bindings (a texture per unit), the enabled capabilities, the blend factors, the viewport, the
 * scissor box, the clear color, each draw call with a copy of the vertices it read and the blend factors it used, and
 * each call giving data to a buffer (recording can be turned off for the allocation tests). The data of a buffer is
 * kept as bytes in the native order, a new storage of the same size zeroing the same array so that an orphaning each
 * frame allocates nothing; an indexed draw decodes its vertices with the attribute pointers {@code 0} to {@code 2} of
 * the sprite program, from the vertex of its first index. A read of pixels writes, whatever framebuffer is bound, the
 * block of the image a test set ({@link #setReadImage(int, byte[])}), zero bytes without one, and is recorded with the
 * framebuffer bound. It can refuse a compilation, a link or a framebuffer, cap the texture size, and lose every object
 * as a context loss would. Shaders compile and programs link unless refused; every
 * name of a uniform is active. Single-threaded, as a context.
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
    /** Unpack alignment of a new context. */
    public static final int DEFAULT_UNPACK_ALIGNMENT = 4;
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
    /** Index of the destination factor of the alpha among the blend factors. */
    private static final int DESTINATION_ALPHA = 3;
    /** Texture units tracked. */
    private static final int UNITS = 4;
    /** Vertex attributes tracked, those of the sprite program. */
    private static final int ATTRIBUTES = 3;
    /** Mask of an unsigned byte. */
    private static final int BYTE_MASK = 0xFF;
    /** Mask of an unsigned short. */
    private static final int SHORT_MASK = 0xFFFF;
    /** Maximum value of a normalized unsigned byte. */
    private static final float BYTE_MAX = 255.0F;

    /**
     * A recorded draw call.
     *
     * @param mode The primitive mode.
     * @param count The number of indices or vertices.
     * @param program The program in use.
     * @param framebuffer The bound framebuffer, {@code 0} for the surface.
     * @param texture The texture bound to unit {@code 0}.
     * @param texture1 The texture bound to unit {@code 1}, {@code 0} for none.
     * @param texture2 The texture bound to unit {@code 2}, {@code 0} for none.
     * @param viewport The viewport: x, y, width, height.
     * @param scissor The scissor box, {@code null} when the scissor test is off.
     * @param blend {@code true} if blending is on.
     * @param factors The blend factors given last by {@code glBlendFuncSeparate}: source and destination of the colors,
     *            then of the alpha ({@code ONE, ZERO, ONE, ZERO} before the first call, the defaults of OpenGL).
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
                       int texture2,
                       int[] viewport,
                       int[] scissor,
                       boolean blend,
                       int[] factors,
                       int filter,
                       float[] vertices)
    {
        // Values only.
    }

    /**
     * A recorded read of pixels.
     *
     * @param framebuffer The bound framebuffer, {@code 0} for the surface.
     * @param x The left edge in pixels.
     * @param y The bottom edge in pixels.
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @param format The format of the pixels.
     * @param type The type of the pixel components.
     */
    public record Read(int framebuffer, int x, int y, int width, int height, int format, int type)
    {
        // Values only.
    }

    /**
     * A recorded call giving data to a buffer.
     *
     * @param target The target, {@link GlValues#ARRAY_BUFFER} or {@link GlValues#ELEMENT_ARRAY_BUFFER}.
     * @param buffer The buffer bound to the target.
     * @param storage {@code true} for {@code glBufferData} (a new storage), {@code false} for {@code glBufferSubData}.
     * @param offset The byte offset, {@code 0} for a new storage.
     * @param size The size in bytes.
     * @param values {@code true} if data was given, {@code false} for a storage given without data (an orphaning).
     */
    public record BufferCall(int target, int buffer, boolean storage, int offset, int size, boolean values)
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
    /** Texture images by name, the bytes of their format, {@code null} without data. */
    private byte[][] images = new byte[NAMES][];
    /** Texture formats by name, {@code 0} before the first image. */
    private int[] formats = new int[NAMES];
    /** Unpack alignment: the multiple of bytes each row of an image given to a texture starts at. */
    private int unpackAlignment = DEFAULT_UNPACK_ALIGNMENT;
    /** Texture magnification filters by name. */
    private int[] filters = new int[NAMES];
    /** Data of the buffers by name, in the native order, {@code null} without storage. */
    private ByteBuffer[] buffers = new ByteBuffer[NAMES];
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
    /** Uniform values at each recorded draw, by location. */
    private final List<float[][]> drawUniforms = new ArrayList<>();
    /** Minification filters by texture name. */
    private int[] minFilters = new int[NAMES];
    /** Number of times the reduced images of each texture were made, by texture name. */
    private int[] mipmaps = new int[NAMES];
    /** Number of texture binding calls. */
    private int textureBinds;
    /** Number of calls setting a uniform of two values. */
    private int uniformCalls;
    /** Recorded draws. */
    private final List<Draw> draws = new ArrayList<>();
    /** Recorded calls giving data to a buffer. */
    private final List<BufferCall> bufferCalls = new ArrayList<>();
    /** Recorded reads of pixels. */
    private final List<Read> reads = new ArrayList<>();
    /** Texture attached to each framebuffer, by framebuffer name. */
    private final Map<Integer, Integer> attachments = new HashMap<>();
    /** Types of the vertex attributes. */
    private final int[] attributeTypes = new int[ATTRIBUTES];
    /** Components of the vertex attributes. */
    private final int[] attributeComponents = new int[ATTRIBUTES];
    /** Byte offsets of the vertex attributes in a vertex. */
    private final int[] attributeOffsets = new int[ATTRIBUTES];
    /** Whether the vertex attributes are normalized. */
    private final boolean[] attributeNormalized = new boolean[ATTRIBUTES];
    /** Enabled capabilities, {@link #enabledCount} from the start. */
    private final int[] enabled = new int[QUAD_VERTICES];
    /** Viewport. */
    private final int[] viewport = new int[QUAD_VERTICES];
    /** Scissor box. */
    private final int[] scissor = new int[QUAD_VERTICES];
    /** Clear color. */
    private final float[] clearColor = new float[QUAD_VERTICES];
    /** Blend factors: source and destination of the colors, then of the alpha. */
    private final int[] blendFactors =
    {
        GlValues.ONE, GlValues.ZERO, GlValues.ONE, GlValues.ZERO
    };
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
    /** Stride of the attribute {@code 0} in bytes. */
    private int strideBytes = PRESENT_VERTEX * Float.BYTES;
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
    /** Type of the shaders {@link #compileError} refuses, {@code 0} for all. */
    private int refusedType;
    /** Text of a refused link, {@code null} to link. */
    private String linkError;
    /** Status of the framebuffers. */
    private int framebufferStatus = COMPLETE;
    /** Maximum texture size. */
    private int maxTextureSize = DEFAULT_MAX_TEXTURE_SIZE;
    /** Image the reads of pixels copy from, RGBA bytes with row {@code 0} at the bottom, {@code null} for none. */
    private byte[] readImage;
    /** Width of {@link #readImage} in pixels. */
    private int readWidth;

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
     * Turns the recording of the draws and of the images given to the textures on or off; an upload is counted
     * either way.
     *
     * @param enabled {@code true} to record them.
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
        setCompileError(error, 0);
    }

    /**
     * Makes the next compilations of a type of shader fail.
     *
     * @param error The log of the failure, {@code null} to compile.
     * @param type The type of the shaders refused, {@code 0} for all.
     */
    public void setCompileError(String error, int type)
    {
        compileError = error;
        refusedType = type;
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
     * Sets the image the reads of pixels copy from, whatever framebuffer is bound.
     *
     * @param width The width of the image in pixels.
     * @param rgba The RGBA bytes, row {@code 0} at the bottom as OpenGL reads them, {@code null} to read zero bytes.
     */
    public void setReadImage(int width, byte[] rgba)
    {
        readWidth = width;
        readImage = rgba;
    }

    /**
     * Returns the recorded reads of pixels.
     *
     * @return The reads, in call order.
     */
    public List<Read> getReads()
    {
        return reads;
    }

    /**
     * Returns the recorded calls giving data to a buffer.
     *
     * @return The calls, in call order.
     */
    public List<BufferCall> getBufferCalls()
    {
        return bufferCalls;
    }

    /**
     * Forgets the recorded draws, the recorded buffer calls, the recorded reads and the clear count.
     */
    public void clearDraws()
    {
        draws.clear();
        drawUniforms.clear();
        bufferCalls.clear();
        reads.clear();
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
     * Returns the unpack alignment in effect.
     *
     * @return The alignment of the rows of the next image given to a texture, in bytes.
     */
    public int getUnpackAlignment()
    {
        return unpackAlignment;
    }

    /**
     * Returns the active texture unit.
     *
     * @return The unit, {@code 0} for the first one.
     */
    public int getActiveUnit()
    {
        return unit;
    }

    /**
     * Returns the number of texture images, and of bands of images, given with data.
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
     * Returns the format of the last image given to a texture.
     *
     * @param name The texture name.
     * @return The format, {@code 0} before the first image.
     */
    public int getFormat(int name)
    {
        return formats[name];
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
     * Returns the values a uniform of a program held when a draw was recorded.
     *
     * @param draw The index of the draw in {@link #getDraws()}.
     * @param name The program name.
     * @param uniform The uniform name.
     * @return The values at that draw, {@code null} if the location was not asked for before it.
     */
    public float[] getUniform(int draw, int name, String uniform)
    {
        final Integer location = locations.get(name + ":" + uniform);
        final float[][] snapshot = drawUniforms.get(draw);
        return location == null || location.intValue() >= snapshot.length ? null : snapshot[location.intValue()];
    }

    /**
     * Returns the number of calls that bound a texture.
     *
     * @return The number of {@code glBindTexture} calls.
     */
    public int getTextureBinds()
    {
        return textureBinds;
    }

    /**
     * Returns the number of calls that set a uniform of two values.
     *
     * @return The number of {@code glUniform2f} calls.
     */
    public int getUniformCalls()
    {
        return uniformCalls;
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
     * Returns the texture attached to a framebuffer.
     *
     * @param name The framebuffer name.
     * @return The texture name, {@code 0} if none was attached.
     */
    public int getAttachment(int name)
    {
        return attachments.getOrDefault(Integer.valueOf(name), Integer.valueOf(0)).intValue();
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
            formats = Arrays.copyOf(formats, size);
            filters = Arrays.copyOf(filters, size);
            minFilters = Arrays.copyOf(minFilters, size);
            mipmaps = Arrays.copyOf(mipmaps, size);
            buffers = Arrays.copyOf(buffers, size);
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
     * Copies the vertices of the bound array buffer from an index.
     *
     * @param from The index of the first value.
     * @param values The number of values.
     * @return The copy.
     */
    private float[] vertices(int from, int values)
    {
        final ByteBuffer data = buffers[arrayBuffer];
        if (data == null)
        {
            return new float[0];
        }
        final int length = data.capacity() / Float.BYTES;
        final int start = Math.min(from, length);
        final float[] copy = new float[Math.min(start + values, length) - start];
        for (int i = 0; i < copy.length; i++)
        {
            copy[i] = data.getFloat((start + i) * Float.BYTES);
        }
        return copy;
    }

    /**
     * Decodes the vertices an indexed draw reads, with the attribute pointers of the sprite program, from the vertex of
     * its first index.
     *
     * @param elements The number of indices.
     * @param indexOffset The byte offset of the first index.
     * @return The values, {@value #SPRITE_VERTEX} per vertex: position, texture coordinate, color.
     */
    private float[] sprites(int elements, int indexOffset)
    {
        final ByteBuffer data = buffers[arrayBuffer];
        final ByteBuffer indices = buffers[elementBuffer];
        if (data == null || indices == null)
        {
            return new float[0];
        }
        final int first = indices.getShort(indexOffset) & SHORT_MASK;
        final int count = elements / QUAD_INDICES * QUAD_VERTICES;
        final float[] values = new float[count * SPRITE_VERTEX];
        int value = 0;
        for (int vertex = first; vertex < first + count; vertex++)
        {
            for (int attribute = 0; attribute < ATTRIBUTES; attribute++)
            {
                final int base = vertex * strideBytes + attributeOffsets[attribute];
                for (int component = 0; component < attributeComponents[attribute]; component++)
                {
                    values[value] = component(data, attribute, base, component);
                    value++;
                }
            }
        }
        return values;
    }

    /**
     * Reads a component of a vertex attribute.
     *
     * @param data The data of the array buffer.
     * @param attribute The attribute index.
     * @param base The byte offset of the attribute in the vertex.
     * @param component The component rank.
     * @return The value, a normalized unsigned byte divided by 255.
     */
    private float component(ByteBuffer data, int attribute, int base, int component)
    {
        final float value;
        if (attributeTypes[attribute] == GlValues.UNSIGNED_BYTE)
        {
            final int read = data.get(base + component) & BYTE_MASK;
            value = attributeNormalized[attribute] ? read / BYTE_MAX : read;
        }
        else
        {
            value = data.getFloat(base + component * Float.BYTES);
        }
        return value;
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
        final float[][] snapshot = new float[uniformValues.size()][];
        for (int i = 0; i < snapshot.length; i++)
        {
            snapshot[i] = uniformValues.get(i).clone();
        }
        drawUniforms.add(snapshot);
        draws.add(new Draw(mode,
                           count,
                           program,
                           framebuffer,
                           textures[0],
                           textures[1],
                           textures[2],
                           viewport.clone(),
                           isEnabled(GlValues.SCISSOR_TEST) ? scissor.clone() : null,
                           isEnabled(GlValues.BLEND),
                           blendFactors.clone(),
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
    private void store(ByteBuffer target, int offset, int size, Buffer data)
    {
        if (data instanceof final FloatBuffer values)
        {
            for (int i = 0; i < size / Float.BYTES; i++)
            {
                target.putFloat(offset + i * Float.BYTES, values.get(values.position() + i));
            }
        }
        else if (data instanceof final IntBuffer values)
        {
            for (int i = 0; i < size / Integer.BYTES; i++)
            {
                target.putInt(offset + i * Integer.BYTES, values.get(values.position() + i));
            }
        }
        else if (data instanceof final ShortBuffer values)
        {
            for (int i = 0; i < size / Short.BYTES; i++)
            {
                target.putShort(offset + i * Short.BYTES, values.get(values.position() + i));
            }
        }
        else if (data instanceof final ByteBuffer values)
        {
            for (int i = 0; i < size; i++)
            {
                target.put(offset + i, values.get(values.position() + i));
            }
        }
    }

    /**
     * Returns the buffer bound to a target.
     *
     * @param target The target.
     * @return The buffer name.
     */
    private int bound(int target)
    {
        return target == GlValues.ARRAY_BUFFER ? arrayBuffer : elementBuffer;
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
        textureBinds++;
    }

    @Override
    public void glBlendFuncSeparate(int srcRgb, int dstRgb, int srcAlpha, int dstAlpha)
    {
        blendFactors[0] = srcRgb;
        blendFactors[1] = dstRgb;
        blendFactors[2] = srcAlpha;
        blendFactors[DESTINATION_ALPHA] = dstAlpha;
    }

    @Override
    public void glBufferData(int target, int size, Buffer data, int usage)
    {
        final int buffer = bound(target);
        if (buffers[buffer] == null || buffers[buffer].capacity() != size)
        {
            buffers[buffer] = ByteBuffer.allocate(size).order(ByteOrder.nativeOrder());
        }
        else
        {
            Arrays.fill(buffers[buffer].array(), (byte) 0);
        }
        if (recording)
        {
            bufferCalls.add(new BufferCall(target, buffer, true, 0, size, data != null));
        }
        if (data != null)
        {
            store(buffers[buffer], 0, size, data);
        }
    }

    @Override
    public void glBufferSubData(int target, int offset, int size, Buffer data)
    {
        final int buffer = bound(target);
        if (recording)
        {
            bufferCalls.add(new BufferCall(target, buffer, false, offset, size, data != null));
        }
        store(buffers[buffer], offset, size, data);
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
            addDraw(mode, elements, sprites(elements, indexOffset));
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
        attachments.put(Integer.valueOf(framebuffer), Integer.valueOf(name));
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
        final boolean refused = compileError != null && (refusedType == 0 || refusedType == types[shader]);
        values[offset] = refused ? 0 : 1;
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
        if (parameter == GlValues.UNPACK_ALIGNMENT)
        {
            unpackAlignment = param;
        }
    }

    /**
     * Reads the rows of an image as OpenGL unpacks them: each row starts at a multiple of the unpack alignment.
     *
     * @param bytes The data, read from its position.
     * @param rowBytes The bytes of a row.
     * @param rows The number of rows.
     * @return The bytes of the rows, without the padding between them.
     */
    private byte[] unpack(ByteBuffer bytes, int rowBytes, int rows)
    {
        final int rowStride = (rowBytes + unpackAlignment - 1) / unpackAlignment * unpackAlignment;
        final byte[] image = new byte[rowBytes * rows];
        for (int row = 0; row < rows; row++)
        {
            for (int i = 0; i < rowBytes; i++)
            {
                image[row * rowBytes + i] = bytes.get(bytes.position() + row * rowStride + i);
            }
        }
        return image;
    }

    @Override
    public void glReadPixels(int x, int y, int width, int height, int format, int type, Buffer pixels)
    {
        if (recording)
        {
            reads.add(new Read(framebuffer, x, y, width, height, format, type));
        }
        final ByteBuffer bytes = (ByteBuffer) pixels;
        final int start = bytes.position();
        for (int row = 0; row < height; row++)
        {
            for (int column = 0; column < width * QUAD_VERTICES; column++)
            {
                bytes.put(start + row * width * QUAD_VERTICES + column, readByte(x, y + row, column));
            }
        }
    }

    /**
     * Returns a byte of the image of the reads.
     *
     * @param x The left edge of the read in pixels.
     * @param y The row of the image, from the bottom.
     * @param column The byte in the row of the read.
     * @return The byte, {@code 0} outside the image or without one.
     */
    private byte readByte(int x, int y, int column)
    {
        final int index = (y * readWidth + x) * QUAD_VERTICES + column;
        if (readImage == null || index >= readImage.length)
        {
            return 0;
        }
        return readImage[index];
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
        formats[texture] = format;
        if (pixels instanceof final ByteBuffer bytes)
        {
            if (recording)
            {
                images[texture] = unpack(bytes, width * (format == GlValues.LUMINANCE ? 1 : QUAD_VERTICES), height);
            }
            uploads++;
        }
    }

    @Override
    public void glTexSubImage2D(int target, int y, int width, int height, int format, int type, Buffer pixels)
    {
        if (recording)
        {
            final int rowBytes = width * QUAD_VERTICES;
            if (images[texture] == null)
            {
                images[texture] = new byte[widths[texture] * heights[texture] * QUAD_VERTICES];
            }
            final byte[] rows = unpack((ByteBuffer) pixels, rowBytes, height);
            System.arraycopy(rows, 0, images[texture], y * rowBytes, rows.length);
        }
        uploads++;
    }

    @Override
    public void glTexParameteri(int target, int parameter, int param)
    {
        if (parameter == GlValues.TEXTURE_MAG_FILTER)
        {
            filters[texture] = param;
        }
        else if (parameter == GlValues.TEXTURE_MIN_FILTER)
        {
            minFilters[texture] = param;
        }
    }

    @Override
    public void glGenerateMipmap(int target)
    {
        mipmaps[texture]++;
    }

    /**
     * Returns the minification filter of a texture.
     *
     * @param name The name of the texture.
     * @return The last value set.
     */
    public int getMinFilter(int name)
    {
        return minFilters[name];
    }

    /**
     * Returns how many times the reduced images of a texture were made.
     *
     * @param name The name of the texture.
     * @return The number of {@code glGenerateMipmap} calls with it bound.
     */
    public int getMipmaps(int name)
    {
        return mipmaps[name];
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
        uniformCalls++;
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
            strideBytes = stride;
        }
        if (index < ATTRIBUTES)
        {
            attributeTypes[index] = type;
            attributeComponents[index] = components;
            attributeOffsets[index] = bufferOffset;
            attributeNormalized[index] = normalized;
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
