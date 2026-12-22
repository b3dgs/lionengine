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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Test {@link FilterPass} (REQ-FILTER-007, REQ-FILTER-008, ADR-0135).
 */
final class FilterPassTest
{
    /** Fragment shader of the tests. */
    private static final ResourceKey FRAGMENT = new ResourceKey("shaders/pass.frag");
    /** Vertex shader of the tests. */
    private static final ResourceKey VERTEX = new ResourceKey("shaders/pass.vert");
    /** Libretro file of the tests. */
    private static final ResourceKey FILE = new ResourceKey("shaders/pass.glsl");
    /** Engine pass of the tests. */
    private static final FilterPass ENGINE = new FilterPass(FilterPass.Format.ENGINE,
                                                            FRAGMENT,
                                                            VERTEX,
                                                            PassScale.source(2.0F),
                                                            true,
                                                            0,
                                                            null);
    /** Libretro pass of the tests. */
    private static final FilterPass LIBRETRO = new FilterPass(FilterPass.Format.LIBRETRO,
                                                              FILE,
                                                              null,
                                                              PassScale.OUTPUT_SIZE,
                                                              false,
                                                              2,
                                                              "Linearized");

    /**
     * A pass keeps its values.
     */
    @Test
    void testValues()
    {
        assertEquals(FilterPass.Format.ENGINE, ENGINE.format());
        assertEquals(FRAGMENT, ENGINE.shader());
        assertEquals(VERTEX, ENGINE.vertexShader());
        assertEquals(PassScale.source(2.0F), ENGINE.scale());
        assertTrue(ENGINE.linear());
        assertEquals(0, ENGINE.frameCountModulo());
        assertNull(ENGINE.alias());
        assertEquals(FilterPass.Format.LIBRETRO, LIBRETRO.format());
        assertNull(LIBRETRO.vertexShader());
        assertEquals(2, LIBRETRO.frameCountModulo());
        assertEquals("Linearized", LIBRETRO.alias());
    }

    /**
     * The usual pass: the engine format, the vertex stage of the backend, nearest-neighbor, no modulo and no alias; a
     * missing shader or scale is refused (ADR-0460).
     */
    @Test
    void testEngine()
    {
        final PassScale scale = PassScale.source(2.0F);

        assertEquals(new FilterPass(FilterPass.Format.ENGINE, FRAGMENT, null, scale, false, 0, null),
                     FilterPass.engine(FRAGMENT, scale));
        assertThrows(IllegalArgumentException.class, () -> FilterPass.engine(null, scale));
        assertThrows(IllegalArgumentException.class, () -> FilterPass.engine(FRAGMENT, null));
    }

    /**
     * A pass without format, shader or scale, a libretro pass with a vertex shader, or a negative modulo is refused.
     */
    @Test
    void testRefused()
    {
        final PassScale scale = PassScale.OUTPUT_SIZE;
        final FilterPass.Format engine = FilterPass.Format.ENGINE;
        final FilterPass.Format libretro = FilterPass.Format.LIBRETRO;

        assertThrows(IllegalArgumentException.class, () -> new FilterPass(null, FRAGMENT, null, scale, false, 0, null));
        assertThrows(IllegalArgumentException.class, () -> new FilterPass(engine, null, null, scale, false, 0, null));
        assertThrows(IllegalArgumentException.class,
                     () -> new FilterPass(engine, FRAGMENT, null, null, false, 0, null));
        assertThrows(IllegalArgumentException.class,
                     () -> new FilterPass(libretro, FILE, VERTEX, scale, false, 0, null));
        assertThrows(IllegalArgumentException.class,
                     () -> new FilterPass(engine, FRAGMENT, null, scale, false, -1, null));
    }

    /**
     * An alias that is not a name of the rules of the parameters is refused.
     *
     * @param alias The refused alias.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "", "1pass", "gl_pass", "my pass", "a__b"
    })
    void testRefusedAlias(String alias)
    {
        final PassScale scale = PassScale.OUTPUT_SIZE;
        final FilterPass.Format libretro = FilterPass.Format.LIBRETRO;

        assertThrows(IllegalArgumentException.class,
                     () -> new FilterPass(libretro, FILE, null, scale, false, 0, alias));
    }

    /**
     * The passes of a filter are copied; a filter without passes has none.
     */
    @Test
    void testCheck()
    {
        final List<FilterPass> passes = new ArrayList<>(List.of(LIBRETRO, LIBRETRO));
        final List<FilterPass> checked = FilterPass.check(new PassFilter(null, null, passes));
        passes.clear();

        assertEquals(List.of(LIBRETRO, LIBRETRO), checked);
        assertThrows(UnsupportedOperationException.class, checked::clear);
        assertEquals(List.of(), FilterPass.check(new PassFilter(FRAGMENT, VERTEX, List.of())));
        assertEquals(List.of(ENGINE), FilterPass.check(new PassFilter(null, null, List.of(ENGINE))));
    }

    /**
     * Passes that are {@code null}, hold {@code null} or two formats, or come with a shader of the filter, are refused.
     */
    @Test
    void testCheckRefused()
    {
        final CustomFilter none = new PassFilter(null, null, null);
        final CustomFilter nullPass = new PassFilter(null, null, Arrays.asList(ENGINE, null));
        final CustomFilter mixed = new PassFilter(null, null, List.of(ENGINE, LIBRETRO));
        final CustomFilter fragment = new PassFilter(FRAGMENT, null, List.of(ENGINE));
        final CustomFilter vertex = new PassFilter(null, VERTEX, List.of(LIBRETRO));

        assertThrows(IllegalArgumentException.class, () -> FilterPass.check(null));
        assertThrows(IllegalArgumentException.class, () -> FilterPass.check(none));
        assertThrows(IllegalArgumentException.class, () -> FilterPass.check(nullPass));
        assertThrows(IllegalArgumentException.class, () -> FilterPass.check(mixed));
        assertThrows(IllegalArgumentException.class, () -> FilterPass.check(fragment));
        assertThrows(IllegalArgumentException.class, () -> FilterPass.check(vertex));
    }

    /**
     * Filter of the tests, with passes and shaders of its own.
     *
     * @param fragment The fragment shader, {@code null} for none.
     * @param vertex The vertex shader, {@code null} for none.
     * @param passes The passes.
     */
    private record PassFilter(ResourceKey fragment, ResourceKey vertex, List<FilterPass> passes) implements CustomFilter
    {
        @Override
        public OutputFilter getFilter()
        {
            return new OutputFilter("game:passes", FilterKind.SCALING);
        }

        @Override
        public ResourceKey getFragmentShader()
        {
            return fragment;
        }

        @Override
        public ResourceKey getVertexShader()
        {
            return vertex;
        }

        @Override
        public List<FilterPass> getPasses()
        {
            return passes;
        }
    }
}
