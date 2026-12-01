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
package com.b3dgs.lionengine.render.libretro;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.b3dgs.lionengine.render.FilterPass;
import com.b3dgs.lionengine.render.PassScale;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The passes and the parameter values a {@code .glslp} preset gives (ADR-0135, REQ-FILTER-007, REQ-FILTER-008).
 *
 * <p>
 * Keys, {@code N} being a pass from {@code 0}: {@code shaders} (the number of passes, from {@code 1});
 * {@code shaderN} (the path of the shader file, relative to the folder of the preset, {@code .} and {@code ..}
 * segments resolved within the resources); {@code filter_linearN} (the sampling of the source, nearest-neighbor by
 * default); {@code scale_typeN}, {@code scale_type_xN}, {@code scale_type_yN} ({@code source}, {@code viewport} or
 * {@code absolute}; {@code scale_typeN} gives both axes and wins, an axis without type is {@code source}) with
 * {@code scaleN}, {@code scale_xN}, {@code scale_yN} ({@code scaleN} gives both axes and wins, {@code 1} by default, a
 * whole number of pixels for {@code absolute}); a pass without any type key has the size of its source, the last one
 * the output size ({@code viewport}); {@code frame_count_modN}; {@code aliasN}; {@code parameters} (names separated by
 * {@code ;}), each named key giving the value of a parameter. Accepted only with the values the engine runs:
 * {@code wrap_modeN} {@code clamp_to_edge} or {@code clamp_to_border} (both run as clamp to edge, as libretro does on
 * OpenGL ES), {@code float_framebufferN}, {@code srgb_framebufferN} and {@code mipmap_inputN} false, {@code textures}
 * empty. Every other key is refused, naming the line.
 * </p>
 */
final class LibretroPreset
{
    /** A key of a pass: name, pass. */
    private static final Pattern PASS_KEY = Pattern.compile("^(shader|filter_linear|scale_type|scale_type_x"
                                                            + "|scale_type_y|scale|scale_x|scale_y|frame_count_mod"
                                                            + "|alias|wrap_mode|float_framebuffer|srgb_framebuffer"
                                                            + "|mipmap_input)(\\d+)$");
    /** Key of the number of passes. */
    private static final String SHADERS = "shaders";
    /** Key of the lookup textures. */
    private static final String TEXTURES = "textures";
    /** Key of the parameter names. */
    private static final String PARAMETERS = "parameters";
    /** Key of the shader of a pass. */
    private static final String SHADER = "shader";
    /** Key of the sampling of a pass. */
    private static final String FILTER_LINEAR = "filter_linear";
    /** Key of the scale type of both axes. */
    private static final String SCALE_TYPE = "scale_type";
    /** Key of the scale type of the horizontal axis. */
    private static final String SCALE_TYPE_X = "scale_type_x";
    /** Key of the scale type of the vertical axis. */
    private static final String SCALE_TYPE_Y = "scale_type_y";
    /** Key of the scale of both axes. */
    private static final String SCALE = "scale";
    /** Key of the scale of the horizontal axis. */
    private static final String SCALE_X = "scale_x";
    /** Key of the scale of the vertical axis. */
    private static final String SCALE_Y = "scale_y";
    /** Key of the frame count modulo. */
    private static final String FRAME_COUNT_MOD = "frame_count_mod";
    /** Key of the alias. */
    private static final String ALIAS = "alias";
    /** Key of the wrap mode. */
    private static final String WRAP_MODE = "wrap_mode";
    /** Refused keys when true. */
    private static final List<String> REFUSED_TRUE = List.of("float_framebuffer", "srgb_framebuffer", "mipmap_input");
    /** Accepted wrap modes. */
    private static final List<String> CLAMP = List.of("clamp_to_edge", "clamp_to_border");
    /** Scale types by preset name. */
    private static final Map<String, PassScale.Type> TYPES = Map.of("source",
                                                                    PassScale.Type.SOURCE,
                                                                    "viewport",
                                                                    PassScale.Type.OUTPUT,
                                                                    "absolute",
                                                                    PassScale.Type.ABSOLUTE);
    /** Separator of the parameter names. */
    private static final String NAME_SEPARATOR = ";";
    /** Path separator. */
    private static final char SEPARATOR = '/';
    /** Current folder segment. */
    private static final String CURRENT = ".";
    /** Parent folder segment. */
    private static final String PARENT = "..";
    /** Error of an invalid number of passes. */
    private static final String ERROR_SHADERS = "Number of passes from 1 expected: ";
    /** Error of an unknown key. */
    private static final String ERROR_KEY = "Unsupported key: ";
    /** Error of a refused feature. */
    private static final String ERROR_FEATURE = "Unsupported feature: ";
    /** Error of an invalid path. */
    private static final String ERROR_PATH = "Invalid shader path: ";
    /** Error of an invalid scale. */
    private static final String ERROR_SCALE = "Invalid scale: ";
    /** Error of an invalid pass. */
    private static final String ERROR_PASS = "Invalid pass: ";
    /** Error of an alias given twice. */
    private static final String ERROR_ALIAS = "Alias given twice: ";
    /** Error of an absolute scale without size. */
    private static final String ERROR_ABSOLUTE = "Absolute scale without size: ";
    /** Error of a negative modulo. */
    private static final String ERROR_MODULO = "Modulo from 0 expected: ";
    /** Longest number of a pass, in digits. */
    private static final int DIGITS = 6;
    /** Error of a parameter without value. */
    private static final String ERROR_VALUE = "Parameter without value: ";

    /**
     * Resolves the path of a shader against the folder of the preset.
     *
     * @param entries The entries of the preset.
     * @param key The key of the path.
     * @return The key of the shader.
     * @throws LibretroException If the path is absolute, holds a backslash, or leaves the resources.
     */
    private static ResourceKey resolve(LibretroEntries entries, String key)
    {
        final String path = entries.getRequired(key);
        final String preset = entries.getFile().path();
        final List<String> segments = new ArrayList<>();
        final int folder = preset.lastIndexOf(SEPARATOR);
        if (folder > 0)
        {
            Collections.addAll(segments, preset.substring(0, folder).split(String.valueOf(SEPARATOR)));
        }
        final boolean relative = !path.isEmpty() && path.charAt(0) != SEPARATOR;
        boolean valid = relative && path.indexOf('\\') < 0 && path.indexOf(':') < 0;
        final String[] parts = path.split(String.valueOf(SEPARATOR), -1);
        for (int i = 0; valid && i < parts.length; i++)
        {
            valid = resolve(segments, parts[i]);
        }
        if (!valid || segments.isEmpty())
        {
            throw entries.fail(ERROR_PATH, key, null);
        }
        final StringBuilder resolved = new StringBuilder(segments.get(0));
        for (int i = 1; i < segments.size(); i++)
        {
            resolved.append(SEPARATOR).append(segments.get(i));
        }
        return new ResourceKey(resolved.toString());
    }

    /**
     * Applies a segment of a relative path.
     *
     * @param segments The segments of the folder, changed.
     * @param segment The segment.
     * @return {@code false} if the segment is empty or goes above the root of the resources.
     */
    private static boolean resolve(List<String> segments, String segment)
    {
        boolean valid = !segment.isEmpty();
        if (PARENT.equals(segment))
        {
            valid = !segments.isEmpty();
            if (valid)
            {
                segments.remove(segments.size() - 1);
            }
        }
        else if (valid && !CURRENT.equals(segment))
        {
            segments.add(segment);
        }
        return valid;
    }

    /**
     * Returns the scale type of an axis.
     *
     * @param entries The entries.
     * @param both The key of the type of both axes.
     * @param axis The key of the type of the axis.
     * @return The type, {@link PassScale.Type#SOURCE} without key.
     * @throws LibretroException If the type is unknown.
     */
    private static PassScale.Type type(LibretroEntries entries, String both, String axis)
    {
        final String key = entries.has(both) ? both : axis;
        final String name = entries.getText(key);
        final PassScale.Type type = name == null ? PassScale.Type.SOURCE : TYPES.get(name);
        if (type == null)
        {
            throw entries.fail(ERROR_SCALE, key, null);
        }
        return type;
    }

    /**
     * Returns the scale factor of an axis.
     *
     * @param entries The entries.
     * @param both The key of the factor of both axes.
     * @param axis The key of the factor of the axis.
     * @param type The type of the axis.
     * @param typeKey The key of the type of the axis.
     * @return The factor, {@code 1} without key.
     * @throws LibretroException If the factor is not a number, or missing for an absolute type.
     */
    private static float factor(LibretroEntries entries, String both, String axis, PassScale.Type type, String typeKey)
    {
        final String key = entries.has(both) ? both : axis;
        if (type == PassScale.Type.ABSOLUTE && !entries.has(key))
        {
            throw entries.fail(ERROR_ABSOLUTE, typeKey, null);
        }
        return entries.has(key) ? entries.getNumber(key) : 1.0F;
    }

    /** The entries of the preset. */
    private final LibretroEntries entries;
    /** The number of passes. */
    private final int count;

    /**
     * Reads a preset from its lines.
     *
     * @param file The file.
     * @param lines The lines.
     * @throws LibretroException If a line is malformed or refused, the number of passes is invalid, or a key is
     *             unknown.
     */
    LibretroPreset(ResourceKey file, List<String> lines)
    {
        entries = new LibretroEntries(file, lines);
        count = entries.getInteger(SHADERS, 0);
        if (count < 1)
        {
            throw entries.fail(ERROR_SHADERS, SHADERS, null);
        }
        final String textures = entries.getText(TEXTURES);
        if (textures != null && !textures.trim().isEmpty())
        {
            throw entries.fail(ERROR_FEATURE, TEXTURES, null);
        }
        final List<String> names = getParameterNames();
        for (final String key : entries.getKeys())
        {
            if (!isKnown(key, names))
            {
                throw entries.fail(ERROR_KEY, key, null);
            }
        }
    }

    /**
     * Tells whether a key is known.
     *
     * @param key The key.
     * @param names The parameter names.
     * @return {@code true} for a key of the preset format of a pass of the preset, or a parameter name.
     */
    private boolean isKnown(String key, List<String> names)
    {
        final Matcher matcher = PASS_KEY.matcher(key);
        final boolean pass = matcher.matches()
                             && matcher.group(2).length() <= DIGITS
                             && Integer.parseInt(matcher.group(2)) < count;
        final boolean global = SHADERS.equals(key) || TEXTURES.equals(key) || PARAMETERS.equals(key);
        return pass || global || names.contains(key);
    }

    /**
     * Returns the file.
     *
     * @return The file.
     */
    ResourceKey getFile()
    {
        return entries.getFile();
    }

    /**
     * Returns the number of passes.
     *
     * @return The number of passes, from {@code 1}.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns the key of the shader file of a pass.
     *
     * @param pass The pass, from {@code 0}.
     * @return The key of its file, resolved against the folder of the preset.
     * @throws LibretroException If the path is missing or invalid.
     */
    ResourceKey getShader(int pass)
    {
        return resolve(entries, SHADER + pass);
    }

    /**
     * Returns the line of the shader of a pass.
     *
     * @param pass The pass, from {@code 0}.
     * @return The line, from {@code 1}.
     */
    int getShaderLine(int pass)
    {
        return entries.getLine(SHADER + pass);
    }

    /**
     * Returns a pass.
     *
     * @param pass The pass, from {@code 0}.
     * @param shader The key of its shader file.
     * @return The pass.
     * @throws LibretroException If a value is invalid or refused.
     */
    FilterPass getPass(int pass, ResourceKey shader)
    {
        checkFeatures(pass);
        final int modulo = entries.getInteger(FRAME_COUNT_MOD + pass, 0);
        if (modulo < 0)
        {
            throw entries.fail(ERROR_MODULO, FRAME_COUNT_MOD + pass, null);
        }
        final PassScale scale = getScale(pass);
        final boolean linear = entries.getBoolean(FILTER_LINEAR + pass);
        try
        {
            return new FilterPass(FilterPass.Format.LIBRETRO, shader, null, scale, linear, modulo, getAlias(pass));
        }
        catch (final IllegalArgumentException exception)
        {
            throw entries.fail(ERROR_PASS, ALIAS + pass, exception);
        }
    }

    /**
     * Returns the alias of a pass.
     *
     * @param pass The pass, from {@code 0}.
     * @return The alias, {@code null} for none.
     */
    String getAlias(int pass)
    {
        return entries.getText(ALIAS + pass);
    }

    /**
     * Checks that the aliases are given once.
     *
     * @throws LibretroException If two passes have the same alias.
     */
    void checkAliases()
    {
        final List<String> aliases = new ArrayList<>();
        for (int i = 0; i < count; i++)
        {
            final String alias = getAlias(i);
            if (alias != null && aliases.contains(alias))
            {
                throw entries.fail(ERROR_ALIAS, ALIAS + i, null);
            }
            aliases.add(alias);
        }
    }

    /**
     * Returns the parameter names of the preset.
     *
     * @return The names, without empty ones.
     */
    List<String> getParameterNames()
    {
        final List<String> names = new ArrayList<>();
        final String text = entries.getText(PARAMETERS);
        if (text != null)
        {
            for (final String name : text.split(NAME_SEPARATOR))
            {
                if (!name.trim().isEmpty())
                {
                    names.add(name.trim());
                }
            }
        }
        return names;
    }

    /**
     * Returns the value the preset gives to a parameter.
     *
     * @param name The name of a parameter of {@link #getParameterNames()}.
     * @return The value.
     * @throws LibretroException If the value is missing or not a number.
     */
    float getValue(String name)
    {
        if (!entries.has(name))
        {
            throw new LibretroException(ERROR_VALUE + name, getFile(), entries.getLine(PARAMETERS));
        }
        return entries.getNumber(name);
    }

    /**
     * Returns the line of the value of a parameter.
     *
     * @param name The name of the parameter.
     * @return The line, from {@code 1}.
     */
    int getValueLine(String name)
    {
        return entries.getLine(name);
    }

    /**
     * Returns the scale of a pass.
     *
     * @param pass The pass, from {@code 0}.
     * @return The scale.
     * @throws LibretroException If a type or a factor is invalid.
     */
    private PassScale getScale(int pass)
    {
        final String both = SCALE_TYPE + pass;
        final String typeX = SCALE_TYPE_X + pass;
        final String typeY = SCALE_TYPE_Y + pass;
        if (!entries.has(both) && !entries.has(typeX) && !entries.has(typeY))
        {
            return pass == count - 1 ? PassScale.OUTPUT_SIZE : PassScale.SOURCE_SIZE;
        }
        final String scale = SCALE + pass;
        final PassScale.Type x = type(entries, both, typeX);
        final PassScale.Type y = type(entries, both, typeY);
        final String typeKeyX = entries.has(both) ? both : typeX;
        final String typeKeyY = entries.has(both) ? both : typeY;
        final float factorX = factor(entries, scale, SCALE_X + pass, x, typeKeyX);
        final float factorY = factor(entries, scale, SCALE_Y + pass, y, typeKeyY);
        final PassScale horizontal = axis(x, factorX, entries.has(scale) ? scale : SCALE_X + pass);
        final PassScale vertical = axis(y, factorY, entries.has(scale) ? scale : SCALE_Y + pass);
        return new PassScale(horizontal.typeX(), horizontal.x(), vertical.typeY(), vertical.y());
    }

    /**
     * Returns the scale of one axis on both axes, checked.
     *
     * @param type The type of the axis.
     * @param factor The factor of the axis.
     * @param key The key of the factor.
     * @return The scale of the axis on both axes.
     * @throws LibretroException If the factor is not valid for the type.
     */
    private PassScale axis(PassScale.Type type, float factor, String key)
    {
        try
        {
            return new PassScale(type, factor, type, factor);
        }
        catch (final IllegalArgumentException exception)
        {
            throw entries.fail(ERROR_SCALE, key, exception);
        }
    }

    /**
     * Checks the keys of a pass accepted only with the values the engine runs.
     *
     * @param pass The pass, from {@code 0}.
     * @throws LibretroException If one asks for another value.
     */
    private void checkFeatures(int pass)
    {
        for (int i = 0; i < REFUSED_TRUE.size(); i++)
        {
            final String key = REFUSED_TRUE.get(i) + pass;
            if (entries.getBoolean(key))
            {
                throw entries.fail(ERROR_FEATURE, key, null);
            }
        }
        final String wrap = WRAP_MODE + pass;
        if (entries.has(wrap) && !CLAMP.contains(entries.getText(wrap)))
        {
            throw entries.fail(ERROR_FEATURE, wrap, null);
        }
    }
}
