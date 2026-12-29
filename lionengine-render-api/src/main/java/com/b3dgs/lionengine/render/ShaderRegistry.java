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

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import com.b3dgs.lionengine.Checks;

/**
 * Shaders registered on a render backend, with the rules every backend shares (ADR-0581, REQ-SPRITE-020).
 *
 * @since 11.0.0
 */
public final class ShaderRegistry
{
    /** Name of a shader, for the message of a refusal. */
    static final String NAME = "Shader";
    /** Names the engine gives a fragment shader, which a parameter cannot have. */
    private static final Set<String> RESERVED = Set.of("shade", "texel", "detail", "pictureSize", "main");

    /** Shaders registered. */
    private final Set<CustomShader> shaders = Collections.newSetFromMap(new IdentityHashMap<>());

    /**
     * Creates an empty registry.
     */
    public ShaderRegistry()
    {
        super();
    }

    /**
     * Checks a shader about to be registered.
     *
     * @param shader The shader.
     * @throws IllegalArgumentException If {@code shader} is {@code null}, is already registered, has no implementation,
     *             or has parameters that are refused ({@link FilterValues#FilterValues(java.util.List)}) or named as a
     *             function of the fragment shaders.
     */
    public void check(CustomShader shader)
    {
        Checks.notNull(shader, NAME);
        if (shaders.contains(shader))
        {
            throw new IllegalArgumentException("Shader already registered: " + shader);
        }
        if (shader.getFragmentShader() == null && shader.getCpuShader() == null)
        {
            throw new IllegalArgumentException("Shader without implementation: " + shader);
        }
        for (final FilterParameter parameter : new FilterValues(shader.getParameters()).getParameters())
        {
            if (RESERVED.contains(parameter.name()))
            {
                throw new IllegalArgumentException("Parameter named as a function of the shaders: "
                                                   + parameter.name());
            }
        }
    }

    /**
     * Registers a shader.
     *
     * @param shader The shader.
     * @throws IllegalArgumentException If the shader is refused by {@link #check(CustomShader)}; nothing is registered.
     */
    public void add(CustomShader shader)
    {
        check(shader);
        shaders.add(shader);
    }

    /**
     * Tells whether a shader is registered.
     *
     * @param shader The shader.
     * @return {@code true} if it is registered.
     */
    public boolean contains(CustomShader shader)
    {
        return shaders.contains(shader);
    }
}
