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
package com.b3dgs.lionengine.graphics;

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
 * Tests the declarations of {@link BackgroundSchema} an editor shows: the {@code basic} flags, the units, the ranges
 * and the steps of "The format" of the background file (REQ-EDIT-002, ADR-0331, ADR-0355). The contract suite checks
 * that the reader reads what the schema declares ({@link BackgroundSchemaContractTest}), the loader test that each
 * range is refused outside ({@code BackgroundLoaderTest}).
 */
final class BackgroundSchemaTest
{
    /**
     * Collects the members of a schema by path, groups and the elements of the lists included: a member of an element
     * of a list is named after the list ({@code parallax.factor.x}).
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
            else if (parameter.getElement() != null && parameter.getElement().getSchema() != null)
            {
                collect(parameter.getElement().getSchema(), member + '.', paths);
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
        collect(BackgroundSchema.SCHEMA, "", paths);
        return paths;
    }

    /**
     * Creates the test.
     */
    BackgroundSchemaTest()
    {
        super();
    }

    /**
     * The basic members are the horizon, the lists, the factors, the scales, the vertical offsets and the drift of a
     * plane, and no other member, those of the groups included.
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

        assertEquals(List.of("horizon",
                             "parallax",
                             "parallax.factor",
                             "parallax.y",
                             "perspective",
                             "perspective.factor",
                             "perspective.scale",
                             "perspective.y",
                             "perspective.drift"),
                     basic);
    }

    /**
     * The positions and sizes are in pixels, the drifts in pixels per second, the factors and the scales without unit.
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

        assertEquals(Map.ofEntries(Map.entry("horizon", Unit.PIXELS),
                                   Map.entry("parallax.bands.lines", Unit.PIXELS),
                                   Map.entry("parallax.x", Unit.PIXELS),
                                   Map.entry("parallax.y", Unit.PIXELS),
                                   Map.entry("parallax.drift.x", Unit.PIXELS_PER_SECOND),
                                   Map.entry("parallax.drift.y", Unit.PIXELS_PER_SECOND),
                                   Map.entry("perspective.x", Unit.PIXELS),
                                   Map.entry("perspective.y", Unit.PIXELS),
                                   Map.entry("perspective.drift", Unit.PIXELS_PER_SECOND),
                                   Map.entry("perspective.vanishing", Unit.PIXELS),
                                   Map.entry("perspective.width", Unit.PIXELS)),
                     units);
    }

    /**
     * The factors are in {@code [0, 2]} by {@code 0.01}, the scales above {@code 0} by {@code 0.05}, the horizon at
     * least {@code 0}, and every other number goes by {@code 1}.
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
                ranges.put(entry.getKey(),
                           parameter.getMin() + " " + parameter.getMax() + " " + parameter.getStep());
            }
        }

        final String factor = "0.0 2.0 0.01";
        final String scale = Double.MIN_VALUE + " null 0.05";
        final String pixel = "null null 1.0";
        assertEquals(Map.ofEntries(Map.entry("horizon", "0 null 1"),
                                   Map.entry("parallax.factor.x", factor),
                                   Map.entry("parallax.factor.y", factor),
                                   Map.entry("parallax.bands.lines", "1 null 1"),
                                   Map.entry("parallax.bands.factor", factor),
                                   Map.entry("parallax.x", pixel),
                                   Map.entry("parallax.y", pixel),
                                   Map.entry("parallax.drift.x", pixel),
                                   Map.entry("parallax.drift.y", pixel),
                                   Map.entry("parallax.layer", "null null 1"),
                                   Map.entry("perspective.factor.near", factor),
                                   Map.entry("perspective.factor.y", factor),
                                   Map.entry("perspective.scale.far", scale),
                                   Map.entry("perspective.scale.near", scale),
                                   Map.entry("perspective.x", pixel),
                                   Map.entry("perspective.y", pixel),
                                   Map.entry("perspective.drift", pixel),
                                   Map.entry("perspective.vanishing", pixel),
                                   Map.entry("perspective.width", "1 null 1"),
                                   Map.entry("perspective.layer", "null null 1")),
                     ranges);
    }

    /**
     * The names of the layers are texts of {@code 1} to {@code 32} characters, and the members a layer cannot do
     * without are required: the format, the version, the name and the image, and both members of a band.
     */
    @Test
    void testRequired()
    {
        final List<String> required = new ArrayList<>();
        for (final Map.Entry<String, Parameter<?>> entry : members().entrySet())
        {
            if (entry.getValue().isRequired())
            {
                required.add(entry.getKey());
            }
        }

        assertEquals(List.of("format",
                             "version",
                             "parallax.name",
                             "parallax.image",
                             "parallax.bands.lines",
                             "parallax.bands.factor",
                             "perspective.name",
                             "perspective.image"),
                     required);
        final Parameter<?> name = members().get("parallax.name");
        assertEquals(1, name.getMinLength());
        assertEquals(32, name.getMaxLength());
        assertTrue(members().get("perspective.orientation").getChoices().contains("CEILING"));
    }
}
