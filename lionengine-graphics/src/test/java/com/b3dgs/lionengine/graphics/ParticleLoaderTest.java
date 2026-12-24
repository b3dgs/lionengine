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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Easing;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.ParameterBuilder;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Tests of {@link ParticleLoader}: a file with every field gives the definition built in code, a missing field its
 * default, and each wrong field, kind, range, name or format is reported with its file, line, column and field
 * (REQ-PART-004, REQ-DEF-001, ADR-0211, ADR-0032).
 */
final class ParticleLoaderTest
{
    /** Key of the definition. */
    private static final ResourceKey KEY = new ResourceKey("particles/sparks.json");
    /** Header of a valid definition, without its braces. */
    private static final String HEADER = "\"format\": \"lionengine.particles\", \"version\": 1";

    /**
     * Builds a definition from the header and one member.
     *
     * @param member The member, {@code null} for the header alone.
     * @return The definition text, on one line.
     */
    private static String definition(String member)
    {
        final String text;
        if (member == null)
        {
            text = "{" + HEADER + "}";
        }
        else
        {
            text = "{" + HEADER + ", " + member + "}";
        }
        return text;
    }

    /**
     * Returns the invalid members, the path of the error and the field it names.
     *
     * @return The cases: member, JSON path, field.
     */
    static Stream<Arguments> invalid()
    {
        return Stream.of(Arguments.of("\"rate\": -1", "$.rate", "rate"),
                         Arguments.of("\"rate\": \"fast\"", "$.rate", "rate"),
                         Arguments.of("\"rate\": [1]", "$.rate", "rate"),
                         Arguments.of("\"area\": 3", "$.area", "area"),
                         Arguments.of("\"area\": {\"shape\": \"SQUARE\"}", "$.area.shape", "area.shape"),
                         Arguments.of("\"area\": {\"shape\": 3}", "$.area.shape", "area.shape"),
                         Arguments.of("\"area\": {\"width\": \"wide\"}", "$.area.width", "area.width"),
                         Arguments.of("\"area\": {\"width\": -1}", "$.area.width", "area.width"),
                         Arguments.of("\"area\": {\"depth\": 1}", "$.area.depth", "area.depth"),
                         Arguments.of("\"direction\": {\"spread\": 361}", "$.direction.spread", "direction.spread"),
                         Arguments.of("\"direction\": {\"angle\": \"up\"}", "$.direction.angle", "direction.angle"),
                         Arguments.of("\"direction\": []", "$.direction", "direction"),
                         Arguments.of("\"speed\": [2, 1]", "$.speed", "speed"),
                         Arguments.of("\"speed\": [1, 2, 3]", "$.speed", "speed"),
                         Arguments.of("\"speed\": [1, \"a\"]", "$.speed[1]", "speed"),
                         Arguments.of("\"speed\": -1", "$.speed", "speed"),
                         Arguments.of("\"speed\": {}", "$.speed", "speed"),
                         Arguments.of("\"life\": 0", "$.life", "life"),
                         Arguments.of("\"life\": \"1\"", "$.life", "life"),
                         Arguments.of("\"gravity\": [0]", "$.gravity", "gravity"),
                         Arguments.of("\"gravity\": 9.8", "$.gravity", "gravity"),
                         Arguments.of("\"gravity\": [0, null]", "$.gravity[1]", "gravity"),
                         Arguments.of("\"drag\": -0.5", "$.drag", "drag"),
                         Arguments.of("\"ground\": \"STAY\"", "$.ground", "ground"),
                         Arguments.of("\"ground\": {\"contact\": \"stay\"}", "$.ground.contact", "ground.contact"),
                         Arguments.of("\"ground\": {\"bounces\": -1}", "$.ground.bounces", "ground.bounces"),
                         Arguments.of("\"ground\": {\"bounces\": 1.5}", "$.ground.bounces", "ground.bounces"),
                         Arguments.of("\"ground\": {\"restitution\": 1.5}",
                                      "$.ground.restitution",
                                      "ground.restitution"),
                         Arguments.of("\"ground\": {\"friction\": -0.1}", "$.ground.friction", "ground.friction"),
                         Arguments.of("\"ground\": {\"height\": 1}", "$.ground.height", "ground.height"),
                         Arguments.of("\"size\": {\"start\": -1}", "$.size.start", "size.start"),
                         Arguments.of("\"size\": {\"end\": [1, 0]}", "$.size.end", "size.end"),
                         Arguments.of("\"size\": {\"middle\": 1}", "$.size.middle", "size.middle"),
                         Arguments.of("\"color\": {\"start\": \"red\"}", "$.color.start", "color.start"),
                         Arguments.of("\"color\": {\"start\": \"#FFF\"}", "$.color.start", "color.start"),
                         Arguments.of("\"color\": {\"end\": \"#GG0000\"}", "$.color.end", "color.end"),
                         Arguments.of("\"color\": {\"end\": \"#80FF0000\"}", "$.color.end", "color.end"),
                         Arguments.of("\"color\": {\"end\": 16711680}", "$.color.end", "color.end"),
                         Arguments.of("\"opacity\": {\"start\": 1.5}", "$.opacity.start", "opacity.start"),
                         Arguments.of("\"opacity\": {\"end\": -0.1}", "$.opacity.end", "opacity.end"),
                         Arguments.of("\"easing\": \"linear\"", "$.easing", "easing"),
                         Arguments.of("\"easing\": 1", "$.easing", "easing"),
                         Arguments.of("\"rotation\": {\"spin\": [3, 1]}", "$.rotation.spin", "rotation.spin"),
                         Arguments.of("\"rotation\": {\"start\": \"a\"}", "$.rotation.start", "rotation.start"),
                         Arguments.of("\"rotation\": {\"aligned\": 1}", "$.rotation.aligned", "rotation.aligned"),
                         Arguments.of("\"frames\": {\"first\": 2, \"last\": 1}", "$.frames.last", "frames.last"),
                         Arguments.of("\"frames\": {\"first\": -1}", "$.frames.first", "frames.first"),
                         Arguments.of("\"frames\": {\"first\": 1.5}", "$.frames.first", "frames.first"),
                         Arguments.of("\"frames\": {\"choice\": \"ONCE\"}", "$.frames.choice", "frames.choice"),
                         Arguments.of("\"blend\": \"SCREEN\"", "$.blend", "blend"),
                         Arguments.of("\"blend\": true", "$.blend", "blend"),
                         Arguments.of("\"particles\": 1", "$.particles", "particles"));
    }

    /** Provider of the definition. */
    private FakeResourceProvider provider;
    /** Resources of the definition. */
    private Resources resources;

    /**
     * Creates the provider and the resources of each test.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        resources = new Resources(provider);
    }

    /**
     * Stores the definition.
     *
     * @param text The definition text.
     */
    private void define(String text)
    {
        provider.put(KEY, text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Loads the definition, expects a definition error, and checks that no stream stays open.
     *
     * @return The error.
     */
    private DefinitionException assertDefinitionError()
    {
        final ParticleLoader loader = new ParticleLoader(resources);
        final DefinitionException error = assertThrows(DefinitionException.class, () -> loader.load(KEY));
        assertEquals(0, provider.getUnclosed());
        assertEquals(KEY.path(), error.getSource());
        return error;
    }

    /**
     * Checks that two definitions have the same values.
     *
     * @param expected The expected definition.
     * @param actual The actual definition.
     */
    private static void assertSameValues(ParticleDefinition expected, ParticleDefinition actual)
    {
        assertEquals(expected.getRate(), actual.getRate());
        assertEquals(expected.getArea(), actual.getArea());
        assertEquals(expected.getAreaWidth(), actual.getAreaWidth());
        assertEquals(expected.getAreaHeight(), actual.getAreaHeight());
        assertEquals(expected.getDirection(), actual.getDirection());
        assertEquals(expected.getSpread(), actual.getSpread());
        assertEquals(expected.getSpeed(), actual.getSpeed());
        assertEquals(expected.getLife(), actual.getLife());
        assertEquals(expected.getGravityX(), actual.getGravityX());
        assertEquals(expected.getGravityY(), actual.getGravityY());
        assertEquals(expected.getDrag(), actual.getDrag());
        assertEquals(expected.getContact(), actual.getContact());
        assertEquals(expected.getBounces(), actual.getBounces());
        assertEquals(expected.getRestitution(), actual.getRestitution());
        assertEquals(expected.getFriction(), actual.getFriction());
        assertEquals(expected.getSizeStart(), actual.getSizeStart());
        assertEquals(expected.getSizeEnd(), actual.getSizeEnd());
        assertEquals(expected.getColorStart(), actual.getColorStart());
        assertEquals(expected.getColorEnd(), actual.getColorEnd());
        assertEquals(expected.getOpacityStart(), actual.getOpacityStart());
        assertEquals(expected.getOpacityEnd(), actual.getOpacityEnd());
        assertEquals(expected.getEasing(), actual.getEasing());
        assertEquals(expected.getRotation(), actual.getRotation());
        assertEquals(expected.getSpin(), actual.getSpin());
        assertEquals(expected.isAligned(), actual.isAligned());
        assertEquals(expected.getFirstFrame(), actual.getFirstFrame());
        assertEquals(expected.getLastFrame(), actual.getLastFrame());
        assertEquals(expected.getFrames(), actual.getFrames());
        assertEquals(expected.getBlend(), actual.getBlend());
    }

    /**
     * A file with every field gives the definition built in code with the same values; comments are allowed at
     * every level; a number and a range are both read as ranges.
     */
    @Test
    void testFullDefinition()
    {
        define("""
            {
              "format": "lionengine.particles",
              "version": 1,
              "comment": "Sparks of a hit",
              "rate": 12.5,
              "area": {"shape": "CIRCLE", "width": 2, "height": 1.5, "comment": "Around the hit"},
              "direction": {"angle": 90, "spread": 45},
              "speed": [1.5, 3],
              "life": 0.75,
              "gravity": [0.5, -9.8],
              "drag": 0.25,
              "ground": {"contact": "STAY", "bounces": 2, "restitution": 0.375, "friction": 0.75},
              "size": {"start": [0.25, 0.5], "end": 0},
              "color": {"start": "#FFE060", "end": "#c02000"},
              "opacity": {"start": 1, "end": 0.25},
              "easing": "QUAD_OUT",
              "rotation": {"start": [0, 360], "spin": [-90, 90], "aligned": true},
              "frames": {"first": 1, "last": 4, "choice": "LIFE"},
              "blend": "ADDITIVE"
            }
            """);
        final ParticleDefinition expected = new ParticleDefinitionBuilder().rate(12.5)
                                                                           .area(ParticleArea.CIRCLE, 2.0, 1.5)
                                                                           .direction(90.0, 45.0)
                                                                           .speed(new ParticleRange(1.5, 3.0))
                                                                           .life(ParticleRange.of(0.75))
                                                                           .gravity(0.5, -9.8)
                                                                           .drag(0.25)
                                                                           .ground(ParticleContact.STAY, 2, 0.375, 0.75)
                                                                           .size(new ParticleRange(0.25, 0.5),
                                                                                 ParticleRange.of(0.0))
                                                                           .color(0xFFE060, 0xC02000)
                                                                           .opacity(1.0, 0.25)
                                                                           .easing(Easing.QUAD_OUT)
                                                                           .rotation(new ParticleRange(0.0, 360.0),
                                                                                     new ParticleRange(-90.0, 90.0))
                                                                           .aligned(true)
                                                                           .frames(1, 4, ParticleFrames.LIFE)
                                                                           .blend(BlendMode.ADDITIVE)
                                                                           .build();

        final ParticleDefinition definition = new ParticleLoader(resources).load(KEY);

        assertSameValues(expected, definition);
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * A definition with the header alone, and one with empty groups, are the defaults of the builder.
     */
    @Test
    void testDefaults()
    {
        final ParticleDefinition expected = new ParticleDefinitionBuilder().build();

        define(definition(null));
        assertSameValues(expected, new ParticleLoader(resources).load(KEY));

        define(definition("\"area\": {}, \"direction\": {}, \"ground\": {}, \"size\": {}, \"color\": {}, "
                          + "\"opacity\": {}, \"rotation\": {}, \"frames\": {}, \"comment\": \"Defaults\""));
        assertSameValues(expected, new ParticleLoader(resources).load(KEY));
    }

    /**
     * A member missing from a group keeps its default.
     */
    @Test
    void testPartialGroups()
    {
        define(definition("\"area\": {\"shape\": \"RECTANGLE\", \"width\": 3}, \"direction\": {\"angle\": 45}, "
                          + "\"ground\": {\"bounces\": 1}, "
                          + "\"size\": {\"end\": 1}, \"color\": {\"start\": \"#FF0000\"}, "
                          + "\"opacity\": {\"end\": 0}, \"rotation\": {\"spin\": 10}, \"frames\": {\"last\": 3}"));
        final ParticleDefinition expected = new ParticleDefinitionBuilder().area(ParticleArea.RECTANGLE, 3.0, 0.0)
                                                                           .direction(45.0, 360.0)
                                                                           .ground(ParticleContact.DIE, 1, 0.5, 0.5)
                                                                           .size(ParticleRange.of(0.25),
                                                                                 ParticleRange.of(1.0))
                                                                           .color(0xFF0000, 0xFFFFFF)
                                                                           .opacity(1.0, 0.0)
                                                                           .rotation(ParticleRange.of(0.0),
                                                                                     ParticleRange.of(10.0))
                                                                           .frames(0, 3, ParticleFrames.RANDOM)
                                                                           .build();

        assertSameValues(expected, new ParticleLoader(resources).load(KEY));
    }

    /**
     * An invalid or unknown field is an error located at the faulty value, with the file, the line, the column, the
     * path and the field.
     *
     * @param member The member added to the header.
     * @param path The expected JSON path of the error.
     * @param field The expected field.
     */
    @ParameterizedTest
    @MethodSource("invalid")
    void testInvalid(String member, String path, String field)
    {
        define(definition(member));

        final DefinitionException error = assertDefinitionError();
        assertEquals(path, error.getPath(), error.getMessage());
        assertEquals(field, error.getParameter(), error.getMessage());
        assertEquals(1, error.getLine());
        assertTrue(error.getColumn() > 1, error.getMessage());
    }

    /**
     * A value out of range is refused by its parameter, located at the member and its path, with no cause; a wrong
     * kind too.
     */
    @Test
    void testRefusedAtMember()
    {
        define(definition("\"drag\": -0.5"));
        final DefinitionException refused = assertDefinitionError();
        assertEquals("$.drag", refused.getPath());
        assertEquals("drag", refused.getParameter());
        assertNull(refused.getCause());

        define(definition("\"drag\": \"none\""));
        assertNull(assertDefinitionError().getCause());
    }

    /**
     * The line of an error is the line of the faulty value.
     */
    @Test
    void testLine()
    {
        define("{\n  \"format\": \"lionengine.particles\",\n  \"version\": 1,\n  \"size\": {\n    \"end\": \"big\"\n  }\n}");

        final DefinitionException error = assertDefinitionError();

        assertEquals(5, error.getLine());
        assertEquals("$.size.end", error.getPath());
        assertEquals("size.end", error.getParameter());
    }

    /**
     * A missing or unknown format or version is an error located at its member or at the object.
     */
    @Test
    void testHeader()
    {
        define("{\"version\": 1}");
        DefinitionException error = assertDefinitionError();
        assertEquals("$", error.getPath());
        assertEquals("format", error.getParameter());

        define("{\"format\": \"lionengine.sheet\", \"version\": 1}");
        error = assertDefinitionError();
        assertEquals("$.format", error.getPath());

        define("{\"format\": \"lionengine.particles\"}");
        error = assertDefinitionError();
        assertEquals("version", error.getParameter());

        define("{\"format\": \"lionengine.particles\", \"version\": 2}");
        error = assertDefinitionError();
        assertEquals("$.version", error.getPath());
        assertEquals("version", error.getParameter());
    }

    /**
     * A document that is not a JSON object, or not JSON at all, is an error with its position.
     */
    @Test
    void testNotAnObject()
    {
        define("[1, 2]");
        assertEquals("$", assertDefinitionError().getPath());

        define("{\n  \"format\": \"lionengine.particles\",\n  \"version\": 1,\n}");
        assertEquals(4, assertDefinitionError().getLine());
    }

    /**
     * A document above the limit of the reader is refused, with the reader given to the load.
     */
    @Test
    void testReaderLimit()
    {
        define(definition("\"comment\": \"" + "x".repeat(4096) + "\""));
        final JsonReader small = new JsonReader(32, 8, 32);

        final ParticleLoader limited = new ParticleLoader(resources, small);
        assertThrows(DefinitionException.class, () -> limited.load(KEY));
        assertEquals(0, provider.getUnclosed());
        assertSameValues(new ParticleDefinitionBuilder().build(), new ParticleLoader(resources).load(KEY));
    }

    /**
     * A missing or unreadable file raises the resource exception of its key; a {@code null} argument is refused.
     */
    @Test
    void testResourceErrors()
    {
        final ParticleLoader loader = new ParticleLoader(resources);
        final ResourceException missing = assertThrows(ResourceException.class, () -> loader.load(KEY));
        assertEquals(ResourceException.Reason.MISSING, missing.getReason());
        assertEquals(KEY, missing.getKey());

        define(definition(null));
        provider.failOn(KEY);
        final ResourceException unreadable = assertThrows(ResourceException.class, () -> loader.load(KEY));
        assertEquals(ResourceException.Reason.INACCESSIBLE, unreadable.getReason());
        assertEquals(0, provider.getUnclosed());

        assertThrows(IllegalArgumentException.class, () -> new ParticleLoader(null));
        assertThrows(IllegalArgumentException.class, () -> loader.load(null));
        assertThrows(IllegalArgumentException.class, () -> new ParticleLoader(resources, null));
    }

    /**
     * Tests that the published schema is closed: no parameter can be declared on it.
     */
    @Test
    void testSchemaClosed()
    {
        final ParameterBuilder<String> builder = ParticleLoader.getSchema().text("extra");

        assertThrows(IllegalStateException.class, () -> builder.defaultValue("x"));
    }
}
