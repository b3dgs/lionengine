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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Test {@link FilterRegistry} (ADR-0064, ADR-0131, ADR-0460, REQ-FILTER-003, REQ-FILTER-005).
 */
final class FilterRegistryTest
{
    /** Identifier of the tests. */
    private static final OutputFilter GLOW = new OutputFilter("game:glow", FilterKind.POST);
    /** Same identifier, another kind. */
    private static final OutputFilter GLOW_SCALING = new OutputFilter("game:glow", FilterKind.SCALING);
    /** Parameter of the tests. */
    private static final FilterParameter STRENGTH = new FilterParameter("strength", 0.5F, 0.0F, 1.0F);

    /** Registry of the test. */
    private final FilterRegistry registry = new FilterRegistry();

    /**
     * A new registry holds no custom filter; it knows the parameters of the standard CRT, and no other.
     */
    @Test
    void testEmpty()
    {
        assertFalse(registry.isRegistered(GLOW));
        assertFalse(registry.isRegistered(OutputFilter.CRT));
        assertSame(FilterValues.NONE, registry.getValues(GLOW));
        assertSame(FilterValues.NONE, registry.getValues(OutputFilter.NONE));
        assertEquals(FilterParameter.standard(OutputFilter.CRT),
                     registry.getValues(OutputFilter.CRT).getParameters());
        assertThrows(IllegalArgumentException.class, () -> registry.isRegistered(null));
        assertThrows(IllegalArgumentException.class, () -> registry.getValues(null));
    }

    /**
     * A standard filter is ready, {@code HQ2X} and {@code HQ3X} once their rules are added, a custom filter never
     * (ADR-0567).
     */
    @Test
    void testHqx()
    {
        assertTrue(registry.isStandardReady(OutputFilter.BILINEAR));
        assertTrue(registry.isStandardReady(OutputFilter.CRT));
        assertFalse(registry.isStandardReady(OutputFilter.HQ2X));
        assertFalse(registry.isStandardReady(OutputFilter.HQ3X));
        assertThrows(IllegalArgumentException.class, () -> registry.addHqx(null));
        assertThrows(IllegalArgumentException.class, () -> registry.isStandardReady(null));

        final HqxRules rules = new TestHqxRules();
        registry.addHqx(rules);

        assertTrue(registry.isStandardReady(OutputFilter.HQ2X));
        assertTrue(registry.isStandardReady(OutputFilter.HQ3X));
        assertFalse(registry.isStandardReady(GLOW));
        assertThrows(IllegalArgumentException.class, () -> registry.addHqx(rules));
    }

    /**
     * A check registers nothing; an added filter is registered under its identifier and kind, its values those of the
     * check, and its identifier is refused from then on, whatever the kind.
     */
    @Test
    void testAdd()
    {
        final CustomFilter glow = new Filter(GLOW, "glow.frag", null);
        final FilterValues parameters = registry.check(glow);
        assertFalse(registry.isRegistered(GLOW));
        assertEquals(0.5F, parameters.getValue("strength"));

        registry.add(glow, parameters);

        assertTrue(registry.isRegistered(GLOW));
        assertSame(parameters, registry.getValues(GLOW));
        assertFalse(registry.isRegistered(GLOW_SCALING));
        assertSame(FilterValues.NONE, registry.getValues(GLOW_SCALING));
        final CustomFilter scaling = new Filter(GLOW_SCALING, "glow.frag", null);
        assertThrows(IllegalArgumentException.class, () -> registry.check(glow));
        assertThrows(IllegalArgumentException.class, () -> registry.check(scaling));
        assertThrows(IllegalArgumentException.class, () -> registry.add(glow, parameters));
    }

    /**
     * A filter is refused without identifier, with a standard one, or without any implementation; one implementation
     * is enough.
     */
    @Test
    void testCheck()
    {
        final CustomFilter anonymous = new Filter(null, "glow.frag", null);
        final CustomFilter standard = new Filter(OutputFilter.CRT, "glow.frag", null);
        final CustomFilter none = new Filter(GLOW, null, null);
        final CustomFilter cpu = new Filter(GLOW, null, (source, sw, sh, target, tw, th) -> target[0] = source[0]);

        assertThrows(IllegalArgumentException.class, () -> registry.check(null));
        assertThrows(IllegalArgumentException.class, () -> registry.check(anonymous));
        assertThrows(IllegalArgumentException.class, () -> registry.check(standard));
        assertThrows(IllegalArgumentException.class, () -> registry.check(none));
        assertThrows(IllegalArgumentException.class, () -> registry.add(cpu, null));
        assertFalse(registry.isRegistered(GLOW));
        assertEquals(List.of(STRENGTH), registry.check(cpu).getParameters());
    }

    /**
     * Filter of the tests, with one parameter.
     *
     * @param filter The identifier.
     * @param shader The name of the fragment shader, {@code null} for none.
     * @param cpu The CPU implementation, {@code null} for none.
     */
    private record Filter(OutputFilter filter, String shader, CpuFilter cpu) implements CustomFilter
    {
        @Override
        public OutputFilter getFilter()
        {
            return filter;
        }

        @Override
        public ResourceKey getFragmentShader()
        {
            return shader == null ? null : new ResourceKey(shader);
        }

        @Override
        public List<FilterParameter> getParameters()
        {
            return List.of(STRENGTH);
        }

        @Override
        public CpuFilter getCpuFilter()
        {
            return cpu;
        }
    }
}
