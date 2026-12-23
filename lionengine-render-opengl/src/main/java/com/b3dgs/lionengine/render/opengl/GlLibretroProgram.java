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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.FilterValues;

/**
 * Program of a pass of a filter in the libretro format: one GLSL file holding both stages, compiled twice after the
 * header of the renderer, made at its first use or its preparation in each context (ADR-0131, ADR-0135,
 * ADR-0479, REQ-FILTER-007, REQ-FILTER-008).
 *
 * <p>
 * The vertex stage is the header of the vertex shader of a filter ({@link GlShaders#filterVertexHeader(int)}),
 * {@code #define VERTEX}, {@code #define PARAMETER_UNIFORM} and the file; the fragment stage is the header of the
 * fragment shaders, {@code #define FRAGMENT}, {@code #define PARAMETER_UNIFORM} and the file. The {@code #version}
 * lines and the default precision statements of the file are replaced by empty lines: the header gives the version of
 * the context and the precision of both stages (ADR-0131), and the libretro compatibility macros test
 * {@code __VERSION__}.
 * </p>
 *
 * <p>
 * Attributes, bound before the link: {@code VertexCoord} ({@code 0}), {@code TexCoord} ({@code 1}), {@code COLOR}
 * ({@code 2}), the texture coordinate of the original frame ({@code 3}: {@code OrigTexCoord} and
 * {@code PassPrev<n>TexCoord}) and, from the second pass, the one of the previous pass ({@code 4}:
 * {@code PassPrev1TexCoord}, {@code Pass<n-1>TexCoord} and {@code <alias>TexCoord}). Uniforms: {@code MVPMatrix} (the
 * projection of the quad from {@code (0, 0)} to {@code (1, 1)} onto the viewport); for the source on texture unit
 * {@code 0} and the original frame on texture unit {@code 1}, the sampler {@code <prefix>Texture} and the sizes
 * {@code <prefix>TextureSize} and {@code <prefix>InputSize} in pixels, under each prefix naming them (the source:
 * none, then from the second pass {@code PassPrev1}, {@code Pass<n-1>} and the alias of the previous pass; the
 * original frame: {@code Orig} and {@code PassPrev<n>}); {@code OutputSize}; {@code FrameCount} (reduced by the modulo
 * of the pass); {@code FrameDirection} ({@code 1}, the frames always go forward); and one {@code float} per parameter
 * of the filter. A uniform the shaders do not declare is skipped. Thread: the thread of the context.
 * </p>
 */
final class GlLibretroProgram implements GlPassProgram
{
    /** Attribute of the position, from {@code (0, 0)} to {@code (1, 1)}. */
    static final String VERTEX_COORD = "VertexCoord";
    /** Suffix of an attribute of a texture coordinate, and attribute of the texture coordinate of the source. */
    static final String TEX_COORD = "TexCoord";
    /** Attribute of the color, opaque white. */
    static final String COLOR = "COLOR";
    /** Uniform of the projection of the quad. */
    static final String MVP_MATRIX = "MVPMatrix";
    /** Suffix of a sampler uniform, and sampler of the source. */
    static final String TEXTURE = "Texture";
    /** Suffix of the uniform of the size of a texture. */
    static final String TEXTURE_SIZE = "TextureSize";
    /** Suffix of the uniform of the size of an image in its texture. */
    static final String INPUT_SIZE = "InputSize";
    /** Uniform of the output size of the pass. */
    static final String OUTPUT_SIZE = "OutputSize";
    /** Uniform of the frame count. */
    static final String FRAME_COUNT = "FrameCount";
    /** Uniform of the direction of the frames. */
    static final String FRAME_DIRECTION = "FrameDirection";
    /** Prefix of the original frame. */
    static final String ORIG = "Orig";
    /** Prefix of a pass counted back from the current one. */
    static final String PASS_PREV = "PassPrev";
    /** Prefix of a pass counted from the first one. */
    static final String PASS = "Pass";
    /** Index of the attribute of the color. */
    static final int COLOR_INDEX = 2;
    /** Index of the attribute of the texture coordinate of the original frame. */
    static final int ORIGINAL_INDEX = 3;
    /** Index of the attribute of the texture coordinate of the previous pass. */
    static final int PREVIOUS_INDEX = 4;

    /** Defines of the vertex stage. */
    private static final String VERTEX_DEFINES = "#define VERTEX\n#define PARAMETER_UNIFORM\n";
    /** Defines of the fragment stage. */
    private static final String FRAGMENT_DEFINES = "#define FRAGMENT\n#define PARAMETER_UNIFORM\n";
    /** Start of a version line. */
    private static final String VERSION = "#version";
    /** Start of a default precision statement. */
    private static final String PRECISION = "precision ";
    /** End of a statement. */
    private static final char END = ';';
    /** Line separator. */
    private static final char LINE = '\n';
    /** Uniforms of an image under a prefix: texture, texture size, input size. */
    private static final int IMAGE_UNIFORMS = 3;
    /** Index of the input size in the uniforms of an image. */
    private static final int INPUT_SIZE_INDEX = 2;
    /** Projection of the quad from {@code (0, 0)} to {@code (1, 1)} onto clip coordinates, column after column. */
    private static final float[] PROJECTION =
    {
        2.0F, 0.0F, 0.0F, 0.0F, 0.0F, 2.0F, 0.0F, 0.0F, 0.0F, 0.0F, -1.0F, 0.0F, -1.0F, -1.0F, 0.0F, 1.0F
    };

    /**
     * Replaces the {@code #version} lines and the default precision statements of a file by empty lines.
     *
     * @param file The text of the file.
     * @return The text without them, with the same number of lines.
     */
    static String strip(String file)
    {
        final StringBuilder text = new StringBuilder(file.length());
        int start = 0;
        while (start <= file.length())
        {
            final int separator = file.indexOf(LINE, start);
            final int end = separator < 0 ? file.length() : separator;
            final String line = file.substring(start, end);
            if (!isHeaderLine(line.trim()))
            {
                text.append(line);
            }
            if (separator >= 0)
            {
                text.append(LINE);
            }
            start = end + 1;
        }
        return text.toString();
    }

    /**
     * Tells whether a line belongs to the header the renderer gives.
     *
     * @param line The line, trimmed.
     * @return {@code true} for a {@code #version} line or a lone default precision statement.
     */
    private static boolean isHeaderLine(String line)
    {
        final boolean precision = line.startsWith(PRECISION) && line.indexOf(END) == line.length() - 1;
        return line.startsWith(VERSION) || precision;
    }

    /**
     * Sets the uniforms of an image under each of its prefixes.
     *
     * @param gl The binding.
     * @param locations The locations, by prefix then uniform.
     * @param unit The texture unit of the image.
     * @param width The width of the image in pixels.
     * @param height The height of the image in pixels.
     */
    private static void setImage(Gl gl, int[] locations, int unit, int width, int height)
    {
        for (int index = 0; index < locations.length; index += IMAGE_UNIFORMS)
        {
            gl.glUniform1i(locations[index], unit);
            gl.glUniform2f(locations[index + 1], (float) width, (float) height);
            gl.glUniform2f(locations[index + INPUT_SIZE_INDEX], (float) width, (float) height);
        }
    }

    /** Source of the vertex stage, with its header. */
    private final String vertex;
    /** Source of the fragment stage, with its header. */
    private final String fragment;
    /** Values of the parameters of the filter, read at each pass. */
    private final FilterValues values;
    /** Attribute names, bound to {@link #indices}. */
    private final String[] attributes;
    /** Attribute indices, by attribute. */
    private final int[] indices;
    /** Prefixes naming the source of the pass. */
    private final String[] sourcePrefixes;
    /** Prefixes naming the original frame. */
    private final String[] originalPrefixes;
    /** Locations of the uniforms of the source, by prefix then uniform. */
    private final int[] sourceLocations;
    /** Locations of the uniforms of the original frame, by prefix then uniform. */
    private final int[] originalLocations;
    /** Location of each parameter uniform, by parameter index. */
    private final int[] parameterLocations;
    /** Generation of the context the program was made in, {@code 0} before. */
    private int generation;
    /** Program name. */
    private int program;
    /** Location of the projection uniform. */
    private int projectionLocation;
    /** Location of the output size uniform. */
    private int outputSizeLocation;
    /** Location of the frame count uniform. */
    private int frameCountLocation;
    /** Location of the frame direction uniform. */
    private int frameDirectionLocation;

    /**
     * Creates the program of a pass.
     *
     * @param file The text of the libretro file holding both stages.
     * @param version The shading language version of the contexts, {@value GlShaders#ES_100} or
     *            {@value GlShaders#DESKTOP_120}.
     * @param values The values of the parameters of the filter.
     * @param pass The number of the pass in its filter, from {@code 1}.
     * @param previousAlias The alias of the previous pass, {@code null} for none.
     */
    GlLibretroProgram(String file, int version, FilterValues values, int pass, String previousAlias)
    {
        final String body = strip(file);
        vertex = GlShaders.filterVertexHeader(version) + VERTEX_DEFINES + body;
        fragment = GlShaders.fragmentHeader(version) + FRAGMENT_DEFINES + body;
        this.values = values;
        final List<String> source = new ArrayList<>();
        source.add("");
        final List<String> names = new ArrayList<>(List.of(VERTEX_COORD, TEX_COORD, COLOR));
        final List<Integer> bound = new ArrayList<>(List.of(Integer.valueOf(0),
                                                            Integer.valueOf(1),
                                                            Integer.valueOf(COLOR_INDEX)));
        originalPrefixes = new String[]
        {
            ORIG, PASS_PREV + pass
        };
        for (final String prefix : originalPrefixes)
        {
            names.add(prefix + TEX_COORD);
            bound.add(Integer.valueOf(ORIGINAL_INDEX));
        }
        if (pass > 1)
        {
            source.add(PASS_PREV + 1);
            source.add(PASS + (pass - 1));
            if (previousAlias != null)
            {
                source.add(previousAlias);
            }
            for (int i = 1; i < source.size(); i++)
            {
                names.add(source.get(i) + TEX_COORD);
                bound.add(Integer.valueOf(PREVIOUS_INDEX));
            }
        }
        sourcePrefixes = source.toArray(new String[0]);
        attributes = names.toArray(new String[0]);
        indices = new int[bound.size()];
        for (int i = 0; i < indices.length; i++)
        {
            indices[i] = bound.get(i).intValue();
        }
        sourceLocations = new int[sourcePrefixes.length * IMAGE_UNIFORMS];
        originalLocations = new int[originalPrefixes.length * IMAGE_UNIFORMS];
        parameterLocations = new int[values.getParameters().size()];
    }

    /**
     * Reads the locations of the uniforms of an image under each of its prefixes.
     *
     * @param gl The binding.
     * @param prefixes The prefixes.
     * @param locations The locations, by prefix then uniform.
     */
    private void locate(Gl gl, String[] prefixes, int[] locations)
    {
        for (int i = 0; i < prefixes.length; i++)
        {
            final int index = i * IMAGE_UNIFORMS;
            locations[index] = gl.glGetUniformLocation(program, prefixes[i] + TEXTURE);
            locations[index + 1] = gl.glGetUniformLocation(program, prefixes[i] + TEXTURE_SIZE);
            locations[index + INPUT_SIZE_INDEX] = gl.glGetUniformLocation(program, prefixes[i] + INPUT_SIZE);
        }
    }

    /**
     * Reads the locations of the uniforms of the program made.
     *
     * @param gl The binding.
     */
    private void locate(Gl gl)
    {
        projectionLocation = gl.glGetUniformLocation(program, MVP_MATRIX);
        outputSizeLocation = gl.glGetUniformLocation(program, OUTPUT_SIZE);
        frameCountLocation = gl.glGetUniformLocation(program, FRAME_COUNT);
        frameDirectionLocation = gl.glGetUniformLocation(program, FRAME_DIRECTION);
        locate(gl, sourcePrefixes, sourceLocations);
        locate(gl, originalPrefixes, originalLocations);
        final List<FilterParameter> parameters = values.getParameters();
        for (int i = 0; i < parameterLocations.length; i++)
        {
            parameterLocations[i] = gl.glGetUniformLocation(program, parameters.get(i).name());
        }
    }

    @Override
    public String make(Gl gl, int current)
    {
        String error = GlPrograms.BUILT;
        if (generation != current)
        {
            final int[] name = new int[1];
            error = GlPrograms.build(gl, vertex, fragment, attributes, indices, name);
            if (error.isEmpty())
            {
                program = name[0];
                generation = current;
                locate(gl);
            }
        }
        return error;
    }

    @Override
    public void use(Gl gl, GlPassValues pass)
    {
        final String error = make(gl, pass.current);
        if (!error.isEmpty())
        {
            throw new IllegalStateException(error);
        }
        gl.glUseProgram(program);
        gl.glUniformMatrix4fv(projectionLocation, PROJECTION);
        setImage(gl, sourceLocations, 0, pass.sourceWidth, pass.sourceHeight);
        setImage(gl, originalLocations, 1, pass.originalWidth, pass.originalHeight);
        gl.glUniform2f(outputSizeLocation, (float) pass.outputWidth, (float) pass.outputHeight);
        gl.glUniform1i(frameCountLocation, pass.frameCount);
        gl.glUniform1i(frameDirectionLocation, 1);
        for (int i = 0; i < parameterLocations.length; i++)
        {
            gl.glUniform1f(parameterLocations[i], values.getValue(i));
        }
    }
}
