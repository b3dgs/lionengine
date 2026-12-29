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

import com.b3dgs.lionengine.Checks;

/**
 * A {@link CustomShader} with the values of its parameters and its second texture, given to entries with
 * {@link CommandBuffer#material(Material)} (ADR-0581, REQ-SPRITE-020).
 *
 * <p>
 * The game keeps it and changes it at any time: the values are copied by the entry when it is given, so one material
 * can draw a first sprite with a value and a second with another in the same frame. Consecutive entries with the same
 * shader, values and second texture are drawn together. Runtime thread; nothing is allocated after the creation.
 * </p>
 *
 * @since 11.0.0
 */
public final class Material
{
    /** No second texture; texture handles are positive ({@link TextureStore#create(int, int, int[])}). */
    public static final int NO_DETAIL = 0;

    /** Shader. */
    private final CustomShader shader;
    /** Values of the parameters. */
    private final FilterValues values;
    /** Second texture, {@link #NO_DETAIL} for none. */
    private int detail;

    /**
     * Creates a material with the default values of the parameters and no second texture.
     *
     * @param shader The shader, registered on the backend by the game (never {@code null}).
     * @throws IllegalArgumentException If {@code shader} is {@code null} or its parameters are refused
     *             ({@link FilterValues#FilterValues(java.util.List)}).
     */
    public Material(CustomShader shader)
    {
        super();

        Checks.notNull(shader, "Shader");
        this.shader = shader;
        values = new FilterValues(shader.getParameters());
    }

    /**
     * Returns the shader.
     *
     * @return The shader (never {@code null}).
     */
    public CustomShader getShader()
    {
        return shader;
    }

    /**
     * Sets the value of a parameter for the entries given this material from now on.
     *
     * @param name The name of the parameter.
     * @param value The value, within the range of the parameter.
     * @throws IllegalArgumentException If the shader has no parameter of that name, or the value is not a number or is
     *             outside its range; nothing is changed.
     */
    public void setValue(String name, float value)
    {
        values.setValue(name, value);
    }

    /**
     * Returns the value of a parameter.
     *
     * @param name The name of the parameter.
     * @return The value, the default one until it is set.
     * @throws IllegalArgumentException If the shader has no parameter of that name.
     */
    public float getValue(String name)
    {
        return values.getValue(name);
    }

    /**
     * Sets the second texture the shader may read, for example a noise or a ramp of colors: the whole texture, so an
     * image packed in an atlas is not one. A texture that is not alive when drawn is no second texture.
     *
     * @param texture The texture handle of the store of the backend, {@link #NO_DETAIL} for none.
     */
    public void setDetail(int texture)
    {
        detail = texture;
    }

    /**
     * Returns the second texture.
     *
     * @return The texture handle, {@link #NO_DETAIL} for none.
     */
    public int getDetail()
    {
        return detail;
    }

    /**
     * Returns the values in the order of the parameters.
     *
     * @return The values.
     */
    FilterValues getValues()
    {
        return values;
    }
}
