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

import java.util.List;

import com.b3dgs.lionengine.render.CustomShader;
import com.b3dgs.lionengine.render.Material;

/**
 * Copy of the material of an entry presented to the {@link RecordingBackend} (ADR-0581, REQ-SPRITE-020).
 *
 * @param shader The shader.
 * @param detail The texture handle of the second picture, {@link Material#NO_DETAIL} for none.
 * @param values The values of the parameters of the shader, in the order it declares them.
 * @since 11.0.0
 */
public record RecordedMaterial(CustomShader shader, int detail, List<Float> values)
{
    /**
     * Creates a copy of a material.
     *
     * @param shader The shader.
     * @param detail The texture handle of the second picture, {@link Material#NO_DETAIL} for none.
     * @param values The values of the parameters of the shader, in the order it declares them.
     */
    public RecordedMaterial
    {
        values = List.copyOf(values);
    }
}
