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
package com.b3dgs.lionengine.scenery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;

/**
 * Tests the declarations of {@link WaterSchema} an editor shows: the {@code basic} flags, the units, the ranges, the
 * steps and the colors of the format (background-file.md, "Files and formats"; REQ-EDIT-002, ADR-0331, ADR-0357). The
 * contract suite checks that the reader reads what the schema declares ({@link WaterSchemaContractTest}), the loader
 * test that each range is refused outside ({@code WaterLoaderTest}).
 */
final class WaterSchemaTest
{
    /**
     * Collects the members of a schema by path, groups included ({@code tide.lines}).
     *
     * @param schema The schema.
     * @param path The path of the schema, empty for the file.
     * @param paths The receiver.
     */
    private static void collect(Schema schema, String path, Map<String, Parameter<?>> paths)
    {
        for (int i = 0; i < schema.getCount(); i++)
        {
            final Parameter<?> parameter = schema.get(i);
            final String member = path + parameter.getName();
            paths.put(member, parameter);
            if (parameter.getSchema() != null)
            {
                collect(parameter.getSchema(), member + '.', paths);
            }
        }
    }

    /**
     * Returns the members of the file by path.
     *
     * @return The members, in the order of the schema.
     */
    private static Map<String, Parameter<?>> members()
    {
        final Map<String, Parameter<?>> paths = new LinkedHashMap<>();
        collect(WaterSchema.SCHEMA, "", paths);
        return paths;
    }

    /**
     * Creates the test.
     */
    WaterSchemaTest()
    {
        super();
    }

    /**
     * The basic members are the rest line and the groups of the tide, of the ripple, of the tint and of the surface
     * line, and no other member, those of the groups included.
     */
    @Test
    void testBasic()
    {
        final List<String> basic = new ArrayList<>();
        for (final Map.Entry<String, Parameter<?>> entry : members().entrySet())
        {
            if (entry.getValue().isBasic())
            {
                basic.add(entry.getKey());
            }
        }

        assertEquals(List.of("line", "tide", "ripple", "tint", "surface"), basic);
    }

    /**
     * The lines and the shifts are in pixels, the period of the tide in seconds, the speed of the ripple, the
     * opacities and the layer without unit.
     */
    @Test
    void testUnits()
    {
        final Map<String, Unit> units = new LinkedHashMap<>();
        for (final Map.Entry<String, Parameter<?>> entry : members().entrySet())
        {
            final Unit unit = entry.getValue().getUnit();
            if (unit != null && unit != Unit.NONE)
            {
                units.put(entry.getKey(), unit);
            }
        }

        assertEquals(Map.ofEntries(Map.entry("line", Unit.PIXELS),
                                   Map.entry("band", Unit.PIXELS),
                                   Map.entry("tide.lines", Unit.PIXELS),
                                   Map.entry("tide.seconds", Unit.SECONDS),
                                   Map.entry("ripple.amplitude", Unit.PIXELS),
                                   Map.entry("ripple.length", Unit.PIXELS),
                                   Map.entry("ripple.strip", Unit.PIXELS)),
                     units);
        assertTrue(members().get("ripple.speed").getDescription().contains("Lines per second"));
    }

    /**
     * The ranges and the steps of the format: the lines at least {@code 0} or {@code 1} by {@code 1}, the period of the
     * tide above {@code 0} by {@code 0.5}, the amplitude at least {@code 0} by {@code 0.5}, the wavelength above
     * {@code 0} by {@code 1}, the speed by {@code 1}, the opacities in {@code [0, 1]} by {@code 0.01}.
     */
    @Test
    void testRangesAndSteps()
    {
        final Map<String, String> ranges = new LinkedHashMap<>();
        for (final Map.Entry<String, Parameter<?>> entry : members().entrySet())
        {
            final Parameter<?> parameter = entry.getValue();
            final Parameter.Type type = parameter.getType();
            if ((type == Parameter.Type.REAL || type == Parameter.Type.INTEGER) && !"version".equals(entry.getKey()))
            {
                ranges.put(entry.getKey(), parameter.getMin() + " " + parameter.getMax() + " " + parameter.getStep());
            }
        }

        final String opacity = "0.0 1.0 0.01";
        assertEquals(Map.ofEntries(Map.entry("line", "0 null 1"),
                                   Map.entry("band", "1 null 1"),
                                   Map.entry("tide.lines", "0 null 1"),
                                   Map.entry("tide.seconds", Double.MIN_VALUE + " null 0.5"),
                                   Map.entry("ripple.amplitude", "0.0 null 0.5"),
                                   Map.entry("ripple.length", Double.MIN_VALUE + " null 1.0"),
                                   Map.entry("ripple.speed", "null null 1.0"),
                                   Map.entry("ripple.strip", "1 null 1"),
                                   Map.entry("tint.opacity", opacity),
                                   Map.entry("surface.opacity", opacity),
                                   Map.entry("layer", "null null 1")),
                     ranges);
    }

    /**
     * The format, the version and the rest line are required (ADR-0483); the two colors are opaque, white by default.
     */
    @Test
    void testRequiredAndColors()
    {
        final List<String> required = new ArrayList<>();
        for (final Map.Entry<String, Parameter<?>> entry : members().entrySet())
        {
            if (entry.getValue().isRequired())
            {
                required.add(entry.getKey());
            }
        }

        assertEquals(List.of("format", "version", "line"), required);
        final Parameter<?> tint = members().get("tint.color");
        final Parameter<?> surface = members().get("surface.color");
        assertEquals(Parameter.Type.COLOR, tint.getType());
        assertTrue(tint.isOpaque());
        assertTrue(surface.isOpaque());
        assertEquals(Integer.valueOf(0xFFFFFFFF), tint.getDefault());
        assertEquals(Integer.valueOf(0xFFFFFFFF), surface.getDefault());
    }
}
