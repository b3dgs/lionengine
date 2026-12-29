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

/**
 * Mesh and material of a {@link RenderCommand}, as read for a backend (ADR-0581, ADR-0582).
 *
 * <p>
 * Mutable: held once for the life of its holder, so that a read allocates nothing.
 * </p>
 */
final class ReadShape
{
    /** Mesh, {@code null} for an entry drawn as a quad. */
    Mesh mesh;
    /** What a vertex shows beyond the source rectangle; read only with a mesh. */
    WrapMode wrap;
    /** Number of the material in the buffer, {@code 0} for none. */
    int material;
    /** Shader, {@code null} without material. */
    CustomShader shader;
    /** Second texture of the material; read only with a material. */
    int detail;
    /** Values of the materials of the buffer; read only with a material. */
    float[] values;
    /** Index of the first value of the material; read only with a material. */
    int firstValue;
    /** Number of values of the material; read only with a material. */
    int valueCount;

    /**
     * Creates the values, without mesh nor material until the first read.
     */
    ReadShape()
    {
        super();
    }
}
