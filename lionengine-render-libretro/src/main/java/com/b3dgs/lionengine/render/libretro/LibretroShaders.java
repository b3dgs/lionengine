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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.FilterPass;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.PassScale;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Loads libretro GLSL shader files and {@code .glslp} presets as custom output filters (ADR-0131, ADR-0135,
 * REQ-FILTER-007, REQ-FILTER-008).
 *
 * <p>
 * The loaded filter has passes of the {@link FilterPass.Format#LIBRETRO} format, run by GPU backends, and no CPU
 * implementation: a CPU backend skips it and reports it. Its parameters are the {@code #pragma parameter} lines of its
 * files, in the order of the passes then of the lines; a parameter declared again with the same values is kept once,
 * with other values it is refused. The game registers the filter on its render backend
 * ({@link com.b3dgs.lionengine.render.RenderBackend#register(CustomFilter)}), whose resources must hold the same files:
 * the backend reads the shader files again. The engine ships no libretro file: a game that uses one records its
 * license as an asset of its own repository (ADR-0023). The files are read through {@link Resources}, as UTF-8; their
 * rules are listed by ADR-0135. Thread: any thread, usually the runtime thread at startup; reading blocks on the
 * resources.
 * </p>
 *
 * @since 11.0.0
 */
public final class LibretroShaders
{
    /** Error of invalid arguments. */
    private static final String ERROR_ARGUMENTS = "Resources, file and custom filter identifier expected: ";
    /** Error of a parameter declared twice with other values. */
    private static final String ERROR_TWICE = "Parameter declared again with other values: ";
    /** Error of a value of a parameter no shader declares. */
    private static final String ERROR_UNKNOWN = "Parameter not declared by the shaders: ";
    /** Error of a value outside the range of its parameter. */
    private static final String ERROR_RANGE = "Parameter value outside its range: ";

    /**
     * Loads a preset: its passes, their shader files and their parameters, with the values the preset gives as their
     * defaults.
     *
     * @param resources The resources holding the preset and its shader files (never {@code null}).
     * @param preset The {@code .glslp} preset (never {@code null}).
     * @param filter The identifier of the filter, a custom one, of the kind the game uses it as (never {@code null}).
     * @return The filter, to register on the render backend.
     * @throws IllegalArgumentException If an argument is {@code null} or the identifier is a standard one.
     * @throws ResourceException If the preset or a shader file is missing or cannot be read.
     * @throws LibretroException If a line of a file is malformed or refused, or a file is larger than 1 MiB.
     */
    public static CustomFilter loadPreset(Resources resources, ResourceKey preset, OutputFilter filter)
    {
        check(resources, preset, filter);
        final LibretroPreset file = new LibretroPreset(preset, LibretroText.read(resources, preset));
        file.checkAliases();
        final List<FilterPass> passes = new ArrayList<>();
        final List<LibretroShader> shaders = new ArrayList<>();
        for (int i = 0; i < file.getCount(); i++)
        {
            final ResourceKey shader = file.getShader(i);
            passes.add(file.getPass(i, shader));
            shaders.add(LibretroShader.read(resources, shader));
        }
        for (int i = 0; i < shaders.size(); i++)
        {
            shaders.get(i).checkInputs(i + 1, others(file, i));
        }
        final Map<String, LibretroDeclaration> declared = declarations(shaders);
        final List<String> names = file.getParameterNames();
        for (int i = 0; i < names.size(); i++)
        {
            override(file, declared, names.get(i));
        }
        return new LibretroFilter(filter, passes, parameters(declared));
    }

    /**
     * Loads one shader file as a filter of one pass, of the output size, reading its source nearest-neighbor.
     *
     * @param resources The resources holding the shader file (never {@code null}).
     * @param shader The libretro {@code .glsl} file (never {@code null}).
     * @param filter The identifier of the filter, a custom one, of the kind the game uses it as (never {@code null}).
     * @return The filter, to register on the render backend.
     * @throws IllegalArgumentException If an argument is {@code null} or the identifier is a standard one.
     * @throws ResourceException If the shader file is missing or cannot be read.
     * @throws LibretroException If a line of the file is malformed or refused, or the file is larger than 1 MiB.
     */
    public static CustomFilter loadShader(Resources resources, ResourceKey shader, OutputFilter filter)
    {
        check(resources, shader, filter);
        final LibretroShader file = LibretroShader.read(resources, shader);
        file.checkInputs(1, List.of());
        final FilterPass pass = new FilterPass(FilterPass.Format.LIBRETRO,
                                               shader,
                                               null,
                                               PassScale.OUTPUT_SIZE,
                                               false,
                                               0,
                                               null);
        return new LibretroFilter(filter, List.of(pass), parameters(declarations(List.of(file))));
    }

    /**
     * Checks the arguments of a load.
     *
     * @param resources The resources.
     * @param file The file.
     * @param filter The identifier.
     * @throws IllegalArgumentException If an argument is {@code null} or the identifier is a standard one.
     */
    private static void check(Resources resources, ResourceKey file, OutputFilter filter)
    {
        if (resources == null || file == null || filter == null || filter.isStandard())
        {
            throw new IllegalArgumentException(ERROR_ARGUMENTS + file + ' ' + filter);
        }
    }

    /**
     * Returns the aliases a pass may not read: those of every pass but the previous one.
     *
     * @param preset The preset.
     * @param pass The pass, from {@code 0}.
     * @return The aliases.
     */
    private static List<String> others(LibretroPreset preset, int pass)
    {
        final List<String> aliases = new ArrayList<>();
        for (int i = 0; i < preset.getCount(); i++)
        {
            final String alias = preset.getAlias(i);
            if (alias != null && i != pass - 1)
            {
                aliases.add(alias);
            }
        }
        return aliases;
    }

    /**
     * Merges the parameters of the shaders.
     *
     * @param shaders The shaders, in the order of the passes.
     * @return The declarations by name, in their order.
     * @throws LibretroException If a parameter is declared again with other values.
     */
    private static Map<String, LibretroDeclaration> declarations(List<LibretroShader> shaders)
    {
        final Map<String, LibretroDeclaration> declared = new LinkedHashMap<>();
        for (int i = 0; i < shaders.size(); i++)
        {
            final List<LibretroDeclaration> parameters = shaders.get(i).getParameters();
            for (int j = 0; j < parameters.size(); j++)
            {
                final LibretroDeclaration declaration = parameters.get(j);
                final FilterParameter parameter = declaration.parameter();
                final LibretroDeclaration first = declared.get(parameter.name());
                if (first == null)
                {
                    declared.put(parameter.name(), declaration);
                }
                else if (!first.parameter().equals(parameter))
                {
                    throw new LibretroException(ERROR_TWICE + parameter.name(), declaration.file(), declaration.line());
                }
            }
        }
        return declared;
    }

    /**
     * Applies the value a preset gives to a parameter as its default.
     *
     * @param preset The preset.
     * @param declared The declarations by name, changed.
     * @param name The name of the parameter.
     * @throws LibretroException If no shader declares the parameter, or the value is missing or outside its range.
     */
    private static void override(LibretroPreset preset, Map<String, LibretroDeclaration> declared, String name)
    {
        final LibretroDeclaration declaration = declared.get(name);
        final int line = preset.getValueLine(name);
        if (declaration == null)
        {
            throw new LibretroException(ERROR_UNKNOWN + name, preset.getFile(), line);
        }
        final float value = preset.getValue(name);
        final FilterParameter parameter = declaration.parameter();
        if (!parameter.accepts(value))
        {
            throw new LibretroException(ERROR_RANGE + name + " = " + value, preset.getFile(), line);
        }
        declared.put(name,
                     new LibretroDeclaration(new FilterParameter(name, value, parameter.minimum(), parameter.maximum()),
                                             preset.getFile(),
                                             line));
    }

    /**
     * Returns the parameters of declarations.
     *
     * @param declared The declarations by name, in their order.
     * @return The parameters, in their order.
     */
    private static List<FilterParameter> parameters(Map<String, LibretroDeclaration> declared)
    {
        final List<FilterParameter> parameters = new ArrayList<>(declared.size());
        for (final LibretroDeclaration declaration : declared.values())
        {
            parameters.add(declaration.parameter());
        }
        return parameters;
    }

    /**
     * Private constructor.
     */
    private LibretroShaders()
    {
        throw new AssertionError();
    }
}
