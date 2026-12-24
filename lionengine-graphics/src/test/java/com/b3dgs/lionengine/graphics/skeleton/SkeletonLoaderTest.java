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
package com.b3dgs.lionengine.graphics.skeleton;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Tests of {@link SkeletonLoader}: a file with every member gives the definition built in code, a member left out its
 * default, and each mistake is reported with its file, line, path and field (REQ-SKEL-007, REQ-DEF-001, REQ-DEF-002).
 */
final class SkeletonLoaderTest
{
    /** Key of the definition. */
    private static final ResourceKey KEY = new ResourceKey("skeletons/robot.json");
    /** A file with every member. */
    private static final String FULL = """
        {
          "format": "lionengine.skeleton",
          "version": 1,
          "comment": "A robot",
          "sheet": "sheets/robot.json",
          "bones": [
            {"name": "body", "x": 1, "y": -40.5, "rotation": 5},
            {"name": "arm", "parent": "body", "x": 8, "comment": "the one in front"}
          ],
          "slots": [
            {"name": "body", "bone": "body", "attachments": {"plain": {"frame": 2}}},
            {
              "name": "tool",
              "bone": "arm",
              "empty": true,
              "attachments": {
                "comment": "what it holds",
                "saw": {"sheet": "sheets/tools.json", "frame": 0, "pivotX": 3, "pivotY": -1.5},
                "drill": {"frame": 1, "pivotY": 4}
              }
            }
          ],
          "animations": {
            "comment": "in seconds",
            "work": {
              "duration": 1.5,
              "loop": "ping-pong",
              "bones": {
                "comment": "one arm",
                "arm": [
                  {"time": 0, "rotation": 10, "x": 2, "y": 3, "scaleX": 2, "scaleY": 0.5, "easing": "QUAD_IN",
                   "turn": "AS_WRITTEN"},
                  {"time": 1, "rotation": 730},
                  {"time": 1.5}
                ]
              }
            },
            "rest": {"duration": 1, "loop": "once"}
          }
        }
        """;
    /** The bones of the files with a mistake, on the line 2. */
    private static final String BONES = "\"bones\": [{\"name\": \"a\"}, {\"name\": \"b\", \"parent\": \"a\"}]";

    /**
     * Returns the files with a mistake on their line 3, and the error.
     *
     * @return The cases: the member of the line 3, the path of the error, the field, the start of the message.
     */
    static Stream<Arguments> invalid()
    {
        final String slot = "\"slots\": [{\"name\": \"s\", \"bone\": \"a\", ";
        final String attachments = "\"attachments\": {\"p\": {\"frame\": 0, \"sheet\": \"s.json\"}}";
        final String animation = "\"animations\": {\"walk\": {\"duration\": 1, \"loop\": \"loop\", \"bones\": ";
        return Stream.of(Arguments.of("\"sheet\": \"/a\"", "$.sheet", "sheet", ""),
                         Arguments.of("\"sheet\": 3", "$.sheet", "sheet", ""),
                         Arguments.of("\"slots\": {}", "$.slots", "slots", ""),
                         Arguments.of("\"slots\": [{\"bone\": \"a\"}]", "$.slots[0]", "name", "Missing value"),
                         Arguments.of("\"slots\": [{\"name\": \"\"}]", "$.slots[0].name", "name", ""),
                         Arguments.of(slot + "\"attachments\": {}}]",
                                      "$.slots[0].attachments",
                                      "attachments",
                                      "Slot without attachment"),
                         Arguments.of(slot + "\"attachments\": {\"\": {\"frame\": 0, \"sheet\": \"s\"}}}]",
                                      "$.slots[0].attachments",
                                      "attachments",
                                      "Empty name"),
                         Arguments.of(slot + "\"attachments\": {\"p\": {\"frame\": 0}}}]",
                                      "$.slots[0].attachments.p",
                                      "sheet",
                                      "Missing value, and the file names no sheet"),
                         Arguments.of(slot + "\"attachments\": {\"p\": {\"sheet\": \"s\"}}}]",
                                      "$.slots[0].attachments.p",
                                      "frame",
                                      "Missing value"),
                         Arguments.of(slot + "\"attachments\": {\"p\": {\"sheet\": \"s\", \"frame\": -1}}}]",
                                      "$.slots[0].attachments.p.frame",
                                      "frame",
                                      ""),
                         Arguments.of(slot + "\"attachments\": {\"p\": {\"sheet\": \"a//b\", \"frame\": 0}}}]",
                                      "$.slots[0].attachments.p.sheet",
                                      "sheet",
                                      ""),
                         Arguments.of(slot + "\"empty\": 1, " + attachments + "}]", "$.slots[0].empty", "empty", ""),
                         Arguments.of(slot + "\"layer\": 1, " + attachments + "}]",
                                      "$.slots[0].layer",
                                      "layer",
                                      "Unknown field"),
                         Arguments.of(slot + attachments + "}, {\"name\": \"s\", \"bone\": \"a\", "
                                      + attachments
                                      + "}]",
                                      "$.slots[1].name",
                                      "name",
                                      "Slot declared twice: s"),
                         Arguments.of("\"slots\": [{\"name\": \"s\", \"bone\": \"c\", " + attachments + "}]",
                                      "$.slots[0].bone",
                                      "bone",
                                      "Bone not declared before: c"),
                         Arguments.of("\"animations\": []", "$.animations", "animations", ""),
                         Arguments.of("\"animations\": {\"\": {\"duration\": 1, \"loop\": \"once\"}}",
                                      "$.animations",
                                      "animations",
                                      "Empty name"),
                         Arguments.of("\"animations\": {\"walk\": {\"loop\": \"once\"}}",
                                      "$.animations.walk",
                                      "duration",
                                      "Missing value"),
                         Arguments.of("\"animations\": {\"walk\": {\"duration\": 0, \"loop\": \"once\"}}",
                                      "$.animations.walk.duration",
                                      "duration",
                                      ""),
                         Arguments.of("\"animations\": {\"walk\": {\"duration\": 1, \"loop\": \"LOOP\"}}",
                                      "$.animations.walk.loop",
                                      "loop",
                                      ""),
                         Arguments.of(animation + "{\"c\": [{\"time\": 0}]}}}",
                                      "$.animations.walk.bones.c",
                                      "c",
                                      "Bone not declared before: c"),
                         Arguments.of(animation + "{\"\": [{\"time\": 0}]}}}",
                                      "$.animations.walk.bones",
                                      "bones",
                                      "Empty name"),
                         Arguments.of(animation + "{\"a\": []}}}", "$.animations.walk.bones.a", "a", ""),
                         Arguments.of(animation + "{\"a\": [{}]}}}",
                                      "$.animations.walk.bones.a[0]",
                                      "time",
                                      "Missing value"),
                         Arguments.of(animation + "{\"a\": [{\"time\": -1}]}}}",
                                      "$.animations.walk.bones.a[0].time",
                                      "time",
                                      ""),
                         Arguments.of(animation + "{\"a\": [{\"time\": 1.25}]}}}",
                                      "$.animations.walk.bones.a[0].time",
                                      "time",
                                      "Key after the end of the animation: 1.25"),
                         Arguments.of(animation + "{\"a\": [{\"time\": 0.5}, {\"time\": 0.5}]}}}",
                                      "$.animations.walk.bones.a[1].time",
                                      "time",
                                      "Key not after the key before: 0.5"),
                         Arguments.of(animation + "{\"a\": [{\"time\": 0, \"scaleX\": -1}]}}}",
                                      "$.animations.walk.bones.a[0].scaleX",
                                      "scaleX",
                                      ""),
                         Arguments.of(animation + "{\"a\": [{\"time\": 0, \"easing\": \"linear\"}]}}}",
                                      "$.animations.walk.bones.a[0].easing",
                                      "easing",
                                      ""),
                         Arguments.of(animation + "{\"a\": [{\"time\": 0, \"turn\": \"LONGEST\"}]}}}",
                                      "$.animations.walk.bones.a[0].turn",
                                      "turn",
                                      ""),
                         Arguments.of(animation + "{\"a\": [{\"time\": 0, \"angle\": 3}]}}}",
                                      "$.animations.walk.bones.a[0].angle",
                                      "angle",
                                      "Unknown field"),
                         Arguments.of("\"skins\": {}", "$.skins", "skins", "Unknown field"));
    }

    /**
     * Returns the wrong bones on the line 3, and the error.
     *
     * @return The cases: the bones, the path of the error, the field, the start of the message.
     */
    static Stream<Arguments> invalidBones()
    {
        return Stream.of(Arguments.of("[]", "$.bones", "bones", ""),
                         Arguments.of("[{}]", "$.bones[0]", "name", "Missing value"),
                         Arguments.of("[{\"name\": \"a\"}, {\"name\": \"a\"}]",
                                      "$.bones[1].name",
                                      "name",
                                      "Bone declared twice: a"),
                         Arguments.of("[{\"name\": \"a\", \"parent\": \"b\"}, {\"name\": \"b\"}]",
                                      "$.bones[0].parent",
                                      "parent",
                                      "Bone not declared before: b"),
                         Arguments.of("[{\"name\": \"a\", \"parent\": \"a\"}]",
                                      "$.bones[0].parent",
                                      "parent",
                                      "Bone not declared before: a"),
                         Arguments.of("[{\"name\": \"a\", \"parent\": \"\"}]", "$.bones[0].parent", "parent", ""),
                         Arguments.of("[{\"name\": \"a\", \"x\": \"left\"}]", "$.bones[0].x", "x", ""),
                         Arguments.of("[{\"name\": \"a\", \"length\": 3}]",
                                      "$.bones[0].length",
                                      "length",
                                      "Unknown field"));
    }

    /** Provider of the definition. */
    private FakeResourceProvider provider;
    /** Resources of the definition. */
    private Resources resources;

    /**
     * Creates the resources.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        resources = new Resources(provider);
    }

    /**
     * Stores and loads a definition.
     *
     * @param text The text of the file.
     * @return The definition.
     */
    private SkeletonDefinition load(String text)
    {
        provider.put(KEY, text.getBytes(StandardCharsets.UTF_8));
        return new SkeletonLoader(resources).load(KEY);
    }

    /**
     * Loads a file with a mistake on its line 3.
     *
     * @param text The text of the file.
     * @param path The path of the error.
     * @param field The field of the error.
     * @param message The start of the message.
     */
    private void assertError(String text, String path, String field, String message)
    {
        final DefinitionException error = assertThrows(DefinitionException.class, () -> load(text));

        assertEquals(path, error.getPath());
        assertEquals(field, error.getParameter());
        assertEquals(KEY.path(), error.getSource());
        assertEquals(3, error.getLine());
        assertTrue(error.getMessage().startsWith(message), error::getMessage);
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * A file with every member gives its bones, its slots and its animations, with the defaults of what it leaves out.
     */
    @Test
    void testFull()
    {
        final SkeletonDefinition definition = load(FULL);
        final SkeletonSlot tool = definition.getSlots().get(1);
        final ResourceKey sheet = new ResourceKey("sheets/robot.json");
        final ResourceKey tools = new ResourceKey("sheets/tools.json");
        final SkeletonAnimation work = definition.getAnimation("work");
        final SkeletonAnimation rest = definition.getAnimation("rest");

        assertEquals(List.of(new SkeletonBone("body", null, 1.0, -40.5, 5.0),
                             new SkeletonBone("arm", "body", 8.0, 0.0, 0.0)),
                     definition.getBones());
        assertEquals(new SkeletonPicture(sheet, 2), definition.getSlots().get(0).attachments().get("plain"));
        assertEquals("tool", tool.name());
        assertEquals("arm", tool.bone());
        assertTrue(tool.empty());
        assertEquals(List.of("saw", "drill"), List.copyOf(tool.attachments().keySet()));
        assertEquals(new SkeletonPicture(tools, 0, 3.0, -1.5), tool.attachments().get("saw"));
        assertEquals(new SkeletonPicture(sheet, 1, SkeletonPicture.SHEET_PIVOT, 4.0), tool.attachments().get("drill"));
        assertEquals(List.of(sheet, tools), definition.getSheets());
        assertEquals(List.of("work", "rest"), definition.getAnimationNames());
        assertEquals(1.5, work.getDuration());
        assertEquals(AnimationLoop.PING_PONG, work.getLoop());
        assertEquals(List.of("arm"), work.getBones());
        assertEquals(AnimationLoop.ONCE, rest.getLoop());
        assertEquals(List.of(), rest.getBones());
    }

    /**
     * The keys of a file give the values of those built in code, their easing and their way of turning included.
     */
    @Test
    void testKeys()
    {
        final SkeletonTrack track = load(FULL).getAnimation("work").getTrack("arm");

        assertArrayEquals(new double[]
        {
            10.0 + 720.0 * 0.25, 1.5, 2.25, 1.75, 0.625
        }, SkeletonFixture.read(track, 0.5), SkeletonFixture.EPSILON);
        assertArrayEquals(new double[]
        {
            725.0, 0.0, 0.0, 1.0, 1.0
        }, SkeletonFixture.read(track, 1.25), SkeletonFixture.EPSILON);
    }

    /**
     * The smallest file: one bone, no slot, no animation.
     */
    @Test
    void testSmallest()
    {
        final SkeletonDefinition definition = load("{\"format\": \"lionengine.skeleton\", \"version\": 1,"
                                                   + " \"bones\": [{\"name\": \"a\"}]}");

        assertEquals(List.of(new SkeletonBone("a", null, 0.0, 0.0, 0.0)), definition.getBones());
        assertNull(definition.getBones().get(0).parent());
        assertEquals(List.of(), definition.getSlots());
        assertEquals(List.of(), definition.getAnimationNames());
        assertEquals(List.of(), definition.getSheets());
    }

    /**
     * Each mistake is reported at its place.
     *
     * @param member The member on the line 3.
     * @param path The path of the error.
     * @param field The field of the error.
     * @param message The start of the message.
     */
    @ParameterizedTest
    @MethodSource("invalid")
    void testInvalid(String member, String path, String field, String message)
    {
        assertError("{\"format\": \"lionengine.skeleton\", \"version\": 1,\n" + BONES + ",\n" + member + "}",
                    path,
                    field,
                    message);
    }

    /**
     * Each mistake of the bones is reported at its place.
     *
     * @param bones The bones on the line 3.
     * @param path The path of the error.
     * @param field The field of the error.
     * @param message The start of the message.
     */
    @ParameterizedTest
    @MethodSource("invalidBones")
    void testInvalidBones(String bones, String path, String field, String message)
    {
        assertError("{\"format\": \"lionengine.skeleton\",\n\"version\": 1,\n\"bones\": " + bones + "}",
                    path,
                    field,
                    message);
    }

    /**
     * Another format, a version that is not known, no bones, a missing file and the arguments left out are refused.
     */
    @Test
    void testRefused()
    {
        final SkeletonLoader loader = new SkeletonLoader(resources);
        final String other = "{\"format\": \"lionengine.sheet\", \"version\": 1}";
        final String later = "{\"format\": \"lionengine.skeleton\", \"version\": 2}";
        final String empty = "{\"format\": \"lionengine.skeleton\", \"version\": 1}";

        assertThrows(ResourceException.class, () -> loader.load(KEY));
        assertEquals("format", assertThrows(DefinitionException.class, () -> load(other)).getParameter());
        assertEquals("version", assertThrows(DefinitionException.class, () -> load(later)).getParameter());
        assertEquals("bones", assertThrows(DefinitionException.class, () -> load(empty)).getParameter());
        assertThrows(IllegalArgumentException.class, () -> loader.load(null));
        assertThrows(IllegalArgumentException.class, () -> new SkeletonLoader(null));
        assertThrows(IllegalArgumentException.class, () -> new SkeletonLoader(resources, null));
    }
}
