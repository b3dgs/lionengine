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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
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
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.ParameterBuilder;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Tests of {@link BackgroundLoader}: a file with every member gives every value, a missing member the default of the
 * setter of its layer, the background of Fox Hop of the feature page is read, and each mistake of the format (a
 * value out of its range, an unknown member, a name missing or given twice, a {@code follow} with {@code factor.x} or
 * naming no plane, a missing image) is reported with its file, line, JSON path and field (REQ-EDIT-002, REQ-DEF-001,
 * REQ-DEF-002, ADR-0032, ADR-0355).
 */
final class BackgroundLoaderTest
{
    /** Key of the file. */
    private static final ResourceKey KEY = new ResourceKey("backgrounds/meadow.json");
    /** Header of a valid file, without its braces. */
    private static final String HEADER = "\"format\": \"lionengine.background\", \"version\": 1";
    /** A parallax layer with its required members only. */
    private static final String LAYER = "{\"name\": \"sky\", \"image\": \"sky.png\"";
    /** A plane with its required members only. */
    private static final String PLANE = "{\"name\": \"plain\", \"image\": \"plain.png\"";
    /** Tolerance of a value read. */
    private static final double TOLERANCE = 1.0e-12;

    /**
     * Builds a file from the header and members.
     *
     * @param members The members, {@code null} for the header alone.
     * @return The file text, on one line.
     */
    private static String file(String members)
    {
        final String text;
        if (members == null)
        {
            text = "{" + HEADER + "}";
        }
        else
        {
            text = "{" + HEADER + ", " + members + "}";
        }
        return text;
    }

    /**
     * Builds a file of one parallax layer with more members.
     *
     * @param members The members of the layer after its name and its image.
     * @return The file text, on one line.
     */
    private static String layer(String members)
    {
        return file("\"parallax\": [" + LAYER + ", " + members + "}]");
    }

    /**
     * Builds a file of one plane with more members.
     *
     * @param members The members of the plane after its name and its image.
     * @return The file text, on one line.
     */
    private static String plane(String members)
    {
        return file("\"perspective\": [" + PLANE + ", " + members + "}]");
    }

    /**
     * Returns the invalid files, the path of the error and the field it names.
     *
     * @return The cases: file, JSON path, field.
     */
    static Stream<Arguments> invalid()
    {
        return Stream.of(Arguments.of(file("\"horizon\": -1"), "$.horizon", "horizon"),
                         Arguments.of(file("\"horizon\": 1.5"), "$.horizon", "horizon"),
                         Arguments.of(file("\"parallax\": {}"), "$.parallax", "parallax"),
                         Arguments.of(file("\"parallax\": [1]"), "$.parallax[0]", "parallax"),
                         Arguments.of(file("\"parallax\": [{\"image\": \"a.png\"}]"), "$.parallax[0]", "parallax.name"),
                         Arguments.of(file("\"parallax\": [{\"name\": \"a\"}]"), "$.parallax[0]", "parallax.image"),
                         Arguments.of(file("\"parallax\": [{\"name\": \"\", \"image\": \"a.png\"}]"),
                                      "$.parallax[0].name",
                                      "parallax.name"),
                         Arguments.of(file("\"parallax\": [{\"name\": \"" + "n".repeat(33)
                                           + "\", \"image\": \"a.png\"}]"),
                                      "$.parallax[0].name",
                                      "parallax.name"),
                         Arguments.of(file("\"parallax\": [{\"name\": \"a\", \"image\": \"../a.png\"}]"),
                                      "$.parallax[0].image",
                                      "parallax.image"),
                         Arguments.of(layer("\"factor\": {\"x\": 2.5}"), "$.parallax[0].factor.x", "parallax.factor.x"),
                         Arguments.of(layer("\"factor\": {\"y\": -0.1}"),
                                      "$.parallax[0].factor.y",
                                      "parallax.factor.y"),
                         Arguments.of(layer("\"factor\": {\"z\": 1}"), "$.parallax[0].factor.z", "parallax.factor.z"),
                         Arguments.of(layer("\"follow\": \"plain\""), "$.parallax[0].follow", "parallax.follow"),
                         Arguments.of(layer("\"anchor\": \"BOTTOM\""), "$.parallax[0].anchor", "parallax.anchor"),
                         Arguments.of(layer("\"align\": \"HORIZON\""), "$.parallax[0].align", "parallax.align"),
                         Arguments.of(layer("\"x\": \"left\""), "$.parallax[0].x", "parallax.x"),
                         Arguments.of(layer("\"drift\": {\"x\": \"fast\"}"),
                                      "$.parallax[0].drift.x",
                                      "parallax.drift.x"),
                         Arguments.of(layer("\"repeat\": {\"x\": 1}"), "$.parallax[0].repeat.x", "parallax.repeat.x"),
                         Arguments.of(layer("\"layer\": 0.5"), "$.parallax[0].layer", "parallax.layer"),
                         Arguments.of(layer("\"orientation\": \"FLOOR\""),
                                      "$.parallax[0].orientation",
                                      "parallax.orientation"),
                         Arguments.of(file("\"parallax\": [" + LAYER + "}, " + LAYER + "}]"),
                                      "$.parallax[1].name",
                                      "parallax.name"),
                         Arguments.of(file("\"parallax\": [" + LAYER + "}], \"perspective\": [{\"name\": \"sky\","
                                           + " \"image\": \"a.png\"}]"),
                                      "$.perspective[0].name",
                                      "perspective.name"),
                         Arguments.of(file("\"perspective\": [" + PLANE + "}, " + PLANE + "}]"),
                                      "$.perspective[1].name",
                                      "perspective.name"),
                         Arguments.of(plane("\"orientation\": \"WALL\""),
                                      "$.perspective[0].orientation",
                                      "perspective.orientation"),
                         Arguments.of(plane("\"factor\": {\"near\": 3}"),
                                      "$.perspective[0].factor.near",
                                      "perspective.factor.near"),
                         Arguments.of(plane("\"factor\": {\"x\": 1}"),
                                      "$.perspective[0].factor.x",
                                      "perspective.factor.x"),
                         Arguments.of(plane("\"scale\": {\"far\": 0}"),
                                      "$.perspective[0].scale.far",
                                      "perspective.scale.far"),
                         Arguments.of(plane("\"scale\": {\"near\": -1}"),
                                      "$.perspective[0].scale.near",
                                      "perspective.scale.near"),
                         Arguments.of(plane("\"width\": 0"), "$.perspective[0].width", "perspective.width"),
                         Arguments.of(plane("\"vanishing\": \"middle\""),
                                      "$.perspective[0].vanishing",
                                      "perspective.vanishing"),
                         Arguments.of(plane("\"align\": \"TOP\""), "$.perspective[0].align", "perspective.align"),
                         Arguments.of(plane("\"drift\": {\"x\": 1}"), "$.perspective[0].drift", "perspective.drift"),
                         Arguments.of(file("\"water\": 1"), "$.water", "water"),
                         Arguments.of("{\"format\": \"lionengine.particles\", \"version\": 1}", "$.format", "format"),
                         Arguments.of("{\"format\": \"lionengine.background\", \"version\": 2}",
                                      "$.version",
                                      "version"));
    }

    /** Provider of the file. */
    private FakeResourceProvider provider;
    /** Resources of the file. */
    private Resources resources;

    /**
     * Creates the test.
     */
    BackgroundLoaderTest()
    {
        super();
    }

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
     * Stores the file.
     *
     * @param text The file text.
     */
    private void define(String text)
    {
        provider.put(KEY, text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Loads the file, expects a definition error, and checks that no stream stays open.
     *
     * @return The error.
     */
    private DefinitionException assertDefinitionError()
    {
        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> new BackgroundLoader(resources).load(KEY));
        assertEquals(0, provider.getUnclosed());
        assertEquals(KEY.path(), error.getSource());
        return error;
    }

    /**
     * A file with every member gives every value of its layers; comments are allowed at every level.
     */
    @Test
    void testFullParallax()
    {
        define("""
            {
              "format": "lionengine.background",
              "version": 1,
              "comment": "A valley",
              "horizon": 200,
              "parallax": [
                { "name": "hills", "image": "images/hills.png", "factor": { "x": 0.25, "y": 0.5, "comment": "slow" },
                  "x": 3.5, "y": -40.0, "anchor": "HORIZON", "align": "BOTTOM", "drift": { "x": 4.0, "y": -2.0 },
                  "repeat": { "x": false, "y": true }, "layer": 3, "comment": "The hills" }
              ]
            }
            """);

        final BackgroundDefinition definition = new BackgroundLoader(resources).load(KEY);

        assertEquals(200, definition.getHorizon());
        assertEquals(1, definition.getParallaxCount());
        assertEquals(0, definition.getPerspectiveCount());
        final BackgroundParallax hills = definition.getParallax(0);
        assertEquals("hills", hills.name);
        assertEquals(new ResourceKey("images/hills.png"), hills.image);
        assertEquals(0.25, hills.factorX, TOLERANCE);
        assertEquals(0.5, hills.factorY, TOLERANCE);
        assertNull(hills.follow);
        assertEquals(3.5, hills.x, TOLERANCE);
        assertEquals(-40.0, hills.y, TOLERANCE);
        assertTrue(hills.fromHorizon);
        assertTrue(hills.alignBottom);
        assertEquals(4.0, hills.driftX, TOLERANCE);
        assertEquals(-2.0, hills.driftY, TOLERANCE);
        assertFalse(hills.repeatX);
        assertTrue(hills.repeatY);
        assertEquals(3, hills.layer);
        assertEquals(200.0 - 40.0 - 64.0, hills.getTop(definition.getHorizon(), 64), TOLERANCE);
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * A file with every member of a plane gives every value.
     */
    @Test
    void testFullPlane()
    {
        define("""
            {
              "format": "lionengine.background",
              "version": 1,
              "horizon": 216,
              "perspective": [
                { "name": "clouds", "image": "images/clouds.png", "orientation": "CEILING",
                  "factor": { "near": 0.3, "y": 0.25 }, "scale": { "far": 0.5, "near": 2.0 }, "x": 8.0, "y": 12.0,
                  "anchor": "HORIZON", "drift": -7.0, "vanishing": 100.5, "width": 320, "layer": 1 }
              ]
            }
            """);

        final BackgroundPlane clouds = new BackgroundLoader(resources).load(KEY).getPlane(0);

        assertEquals("clouds", clouds.name);
        assertEquals(new ResourceKey("images/clouds.png"), clouds.image);
        assertEquals(PerspectiveLayer.Orientation.CEILING, clouds.orientation);
        assertEquals(0.3, clouds.factorNear, TOLERANCE);
        assertEquals(0.25, clouds.factorY, TOLERANCE);
        assertEquals(0.5, clouds.scaleFar, TOLERANCE);
        assertEquals(2.0, clouds.scaleNear, TOLERANCE);
        assertEquals(8.0, clouds.x, TOLERANCE);
        assertEquals(12.0, clouds.y, TOLERANCE);
        assertTrue(clouds.fromHorizon);
        assertEquals(228.0, clouds.getTop(216), TOLERANCE);
        assertEquals(-7.0, clouds.drift, TOLERANCE);
        assertTrue(clouds.hasVanishing);
        assertEquals(100.5, clouds.vanishing, TOLERANCE);
        assertEquals(320, clouds.width);
        assertEquals(1, clouds.layer);
        assertEquals(0.3 * 0.5 / 2.0, clouds.getFarFactor(), TOLERANCE);
    }

    /**
     * The header alone has no layer and a horizon of {@code 0}; a layer and a plane with their name and image only
     * have the defaults of the setters of their layers, and so do empty groups.
     */
    @Test
    void testDefaults()
    {
        define(file(null));
        final BackgroundDefinition empty = new BackgroundLoader(resources).load(KEY);
        assertEquals(0, empty.getHorizon());
        assertEquals(0, empty.getParallaxCount());
        assertEquals(0, empty.getPerspectiveCount());

        define(file("\"parallax\": [" + LAYER + "}], \"perspective\": [" + PLANE + "}]"));
        final BackgroundDefinition definition = new BackgroundLoader(resources).load(KEY);
        final BackgroundParallax sky = definition.getParallax(0);
        final String layer = describe(sky.factorX, sky.factorY, sky.follow, sky.x, sky.y, sky.fromHorizon);
        assertEquals("1.0 1.0 null 0.0 0.0 false", layer);
        assertEquals("false 0.0 0.0 true false 0",
                     describe(sky.alignBottom, sky.driftX, sky.driftY, sky.repeatX, sky.repeatY, sky.layer));
        final BackgroundPlane plain = definition.getPlane(0);
        final String plane = describe(plain.orientation, plain.factorNear, plain.factorY, plain.scaleFar);
        assertEquals("FLOOR 1.0 1.0 1.0", plane);
        assertEquals("1.0 0.0 0.0 false 0.0",
                     describe(plain.scaleNear, plain.x, plain.y, plain.fromHorizon, plain.drift));
        assertEquals("false 0 0", describe(plain.hasVanishing, plain.width, plain.layer));

        define(layer("\"factor\": {}, \"drift\": {}, \"repeat\": {}"));
        final BackgroundParallax groups = new BackgroundLoader(resources).load(KEY).getParallax(0);
        assertEquals("1.0 1.0 0.0 0.0 true false",
                     describe(groups.factorX,
                              groups.factorY,
                              groups.driftX,
                              groups.driftY,
                              groups.repeatX,
                              groups.repeatY));
    }

    /**
     * Describes values, separated by a space.
     *
     * @param values The values.
     * @return The description.
     */
    private static String describe(Object... values)
    {
        final StringBuilder text = new StringBuilder();
        String separator = "";
        for (final Object value : values)
        {
            text.append(separator).append(value);
            separator = " ";
        }
        return text.toString();
    }

    /**
     * The background of Fox Hop written in the feature page is read: the far trees follow the far edge of the plain,
     * which moves at {@code 0.8 * 0.5 / 2.0 = 0.2} of the scroll, without a horizontal factor of their own.
     */
    @Test
    void testFoxHop()
    {
        define("""
            {
              "format": "lionengine.background",
              "version": 1,
              "horizon": 216,
              "parallax": [
                { "name": "sky", "image": "images/sky.png", "factor": { "x": 0.0, "y": 0.0 },
                  "repeat": { "x": false, "y": false }, "layer": 0 },
                { "name": "mountains", "image": "images/mountains.png", "factor": { "x": 0.06, "y": 0.0 },
                  "anchor": "HORIZON", "y": -150.0, "layer": 1 },
                { "name": "hills", "image": "images/hills.png", "factor": { "x": 0.12, "y": 0.0 },
                  "anchor": "HORIZON", "y": -100.0, "layer": 1 },
                { "name": "grove", "image": "images/grove.png", "follow": "plain", "factor": { "y": 0.0 },
                  "anchor": "HORIZON", "align": "BOTTOM", "layer": 1 }
              ],
              "perspective": [
                { "name": "clouds", "image": "images/clouds.png", "orientation": "CEILING",
                  "factor": { "near": 0.3, "y": 0.0 }, "scale": { "far": 0.5, "near": 2.0 }, "drift": -7.0,
                  "layer": 1 },
                { "name": "plain", "image": "images/plain.png",
                  "factor": { "near": 0.8, "y": 0.0 }, "scale": { "far": 0.5, "near": 2.0 }, "anchor": "HORIZON",
                  "layer": 2 }
              ]
            }
            """);

        final BackgroundDefinition definition = new BackgroundLoader(resources).load(KEY);

        assertEquals(216, definition.getHorizon());
        assertEquals(4, definition.getParallaxCount());
        assertEquals(2, definition.getPerspectiveCount());
        final BackgroundParallax grove = definition.getParallax(3);
        assertEquals("plain", grove.follow);
        assertEquals(0.0, grove.factorY, TOLERANCE);
        assertEquals(1, definition.indexOfPlane(grove.follow));
        assertEquals(0.2, definition.getPlane(1).getFarFactor(), TOLERANCE);
        assertEquals(-1, definition.indexOfPlane("grove"));
        assertEquals(3, definition.indexOfParallax("grove"));
        assertEquals(-1, definition.indexOfParallax("plain"));
    }

    /**
     * A layer that follows a plane may give its vertical factor; with its horizontal factor, or naming no plane, it is
     * refused at its {@code follow}, with the message of the rule.
     */
    @Test
    void testFollow()
    {
        define(file("\"parallax\": [" + LAYER + ", \"follow\": \"plain\", \"factor\": {\"y\": 0.5}}],"
                    + " \"perspective\": [" + PLANE + ", \"scale\": {\"far\": 1, \"near\": 4}}]"));
        final BackgroundDefinition definition = new BackgroundLoader(resources).load(KEY);
        assertEquals("plain", definition.getParallax(0).follow);
        assertEquals(0.5, definition.getParallax(0).factorY, TOLERANCE);
        assertEquals(0.25, definition.getPlane(0).getFarFactor(), TOLERANCE);

        define(file("\"parallax\": [" + LAYER + ", \"follow\": \"plain\", \"factor\": {\"x\": 0.5}}],"
                    + " \"perspective\": [" + PLANE + "}]"));
        final DefinitionException factor = assertDefinitionError();
        assertTrue(factor.getMessage().startsWith(BackgroundParallax.ERROR_FOLLOW_FACTOR), factor.getMessage());
        assertEquals("$.parallax[0].follow", factor.getPath());

        define(layer("\"follow\": \"river\""));
        final DefinitionException missing = assertDefinitionError();
        assertTrue(missing.getMessage().startsWith(BackgroundDefinitionFile.ERROR_FOLLOW + "river"),
                   missing.getMessage());
    }

    /**
     * A name given twice is refused at the second one, with the message of the rule.
     */
    @Test
    void testNameTwice()
    {
        define(file("\"parallax\": [" + LAYER + "}], \"perspective\": [{\"name\": \"sky\", \"image\": \"a.png\"}]"));

        final DefinitionException error = assertDefinitionError();

        assertTrue(error.getMessage().startsWith(BackgroundDefinitionFile.ERROR_NAME + "sky"), error.getMessage());
    }

    /**
     * Each invalid file is reported at its value or at the object missing a member, with its field and line.
     *
     * @param text The file.
     * @param path The JSON path of the error.
     * @param field The field named.
     */
    @ParameterizedTest
    @MethodSource("invalid")
    void testInvalid(String text, String path, String field)
    {
        define(text);

        final DefinitionException error = assertDefinitionError();
        assertEquals(path, error.getPath(), error.getMessage());
        assertEquals(field, error.getParameter(), error.getMessage());
        assertEquals(1, error.getLine());
        assertTrue(error.getColumn() > 1, error.getMessage());
    }

    /**
     * A mistake on a later line is reported on that line.
     */
    @Test
    void testLine()
    {
        define("""
            {
              "format": "lionengine.background",
              "version": 1,
              "perspective": [
                { "name": "plain", "image": "plain.png",
                  "scale": { "far": 0.5, "near": 0.0 } }
              ]
            }
            """);

        final DefinitionException error = assertDefinitionError();

        assertEquals(6, error.getLine());
        assertEquals("perspective.scale.near", error.getParameter());
    }

    /**
     * A missing file is a resource error; a {@code null} argument is refused; a reader of chosen limits refuses a
     * file too large for them.
     */
    @Test
    void testArguments()
    {
        assertThrows(ResourceException.class, () -> new BackgroundLoader(resources).load(KEY));
        assertThrows(IllegalArgumentException.class, () -> new BackgroundLoader(null));
        final BackgroundLoader loader = new BackgroundLoader(resources);
        assertThrows(IllegalArgumentException.class, () -> loader.load(null));
        assertThrows(IllegalArgumentException.class, () -> new BackgroundLoader(resources, null));

        define(file(null));
        assertNotNull(new BackgroundLoader(resources, new JsonReader()).load(KEY));
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * The schema of the format is published, the same instance at every call, and closed.
     */
    @Test
    void testSchema()
    {
        assertSame(BackgroundSchema.SCHEMA, BackgroundLoader.getSchema());
        assertSame(BackgroundLoader.getSchema(), BackgroundLoader.getSchema());
        assertEquals("lionengine.background", BackgroundLoader.FORMAT);
        assertEquals(1, BackgroundLoader.VERSION);
        final ParameterBuilder<Integer> late = BackgroundLoader.getSchema().integer("late").description("Late.");
        assertThrows(IllegalStateException.class, late::required);
    }
}
