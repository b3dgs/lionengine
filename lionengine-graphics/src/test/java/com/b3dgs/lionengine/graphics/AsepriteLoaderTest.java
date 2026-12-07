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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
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
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test of {@link AsepriteLoader}: the hash and array forms of the JSON data Aseprite exports, read into a frame sheet
 * with its tags as animations, its pivot and its errors (ADR-0228 decision 5, ADR-0240, REQ-ATLAS-004).
 *
 * <p>
 * The documents are written in the layout Aseprite 1.3 exports, over the images of {@link FrameSheetDrawingTest}: the
 * trimmed export packs the visible part of each frame, the untrimmed one places each full frame side by side.
 * </p>
 */
final class AsepriteLoaderTest
{
    /** Key of the trimmed export, beside its image {@link FrameSheetDrawingTest#TRIMMED}. */
    private static final ResourceKey KEY = new ResourceKey("sprites/trimmed.json");
    /** Key of the untrimmed export, beside its image {@link FrameSheetDrawingTest#FULL}. */
    private static final ResourceKey FULL = new ResourceKey("sprites/full.json");
    /** Path of the first frame of the hash form, in the errors. */
    private static final String FIRST = "$.frames['hero 0.aseprite']";
    /** Path of the first tag, in the errors. */
    private static final String TAG = "$.meta.frameTags[0]";
    /** Path of the metadata, in the errors. */
    private static final String META = "$.meta";
    /** Path of the first slice key with a pivot, in the errors. */
    private static final String KEY_PIVOT = "$.meta.slices[1].keys[0]";
    /** Rotation member of the first frame. */
    private static final String ROTATED = "\"rotated\": false";
    /** Duration member of the first frame. */
    private static final String DURATION = "\"duration\": 125";
    /** Duration of each frame in milliseconds: exact in seconds as binary fractions. */
    private static final int[] DURATIONS =
    {
        125, 250, 375, 500
    };
    /** The tags of the documents: name, from, to, direction, then the repeat member or nothing. */
    private static final String[][] TAGS =
    {
        {
            "walk", "0", "2", "forward", ""
        },
        {
            "back", "0", "2", "reverse", ""
        },
        {
            "bounce", "0", "2", "pingpong", ""
        },
        {
            "bounceBack", "0", "2", "pingpong_reverse", ""
        },
        {
            "once", "1", "2", "forward", "\"repeat\": \"1\", "
        },
        {
            "twice", "0", "2", "pingpong", "\"repeat\": \"2\", "
        },
        {
            "thrice", "0", "2", "pingpong", "\"repeat\": \"3\", "
        },
        {
            "backTwice", "0", "2", "pingpong_reverse", "\"repeat\": \"2\", "
        },
        {
            "reverseTwice", "0", "1", "reverse", "\"repeat\": \"2\", "
        },
        {
            "still", "3", "3", "pingpong", "\"repeat\": \"2\", "
        },
        {
            "endless", "0", "3", "forward", "\"repeat\": \"0\", "
        },
        {
            "number", "0", "0", "forward", "\"repeat\": 2, "
        }
    };
    /** The slices of the documents: the first has no pivot, the second gives the pivot (3, 5). */
    private static final String SLICES = """
          "slices": [
           { "name": "hitbox", "color": "#ff0000ff",
             "keys": [{ "frame": 0, "bounds": {"x": 0, "y": 0, "w": 8, "h": 6 } }] },
           { "name": "feet", "color": "#0000ffff", "data": "pivot",
             "keys": [{ "frame": 0, "bounds": {"x": 2, "y": 3, "w": 4, "h": 3 }, "pivot": {"x": 1, "y": 2 } },
                      { "frame": 2, "bounds": {"x": 0, "y": 0, "w": 8, "h": 6 }, "pivot": {"x": 7, "y": 7 } }] }
          ]
        """;

    /**
     * Returns a document in the layout Aseprite exports.
     *
     * @param trimmed {@code true} for the trimmed export, {@code false} for the untrimmed one.
     * @param array {@code true} for the array form, {@code false} for the hash form.
     * @param slices The slices member, or an empty string.
     * @return The document.
     */
    private static String document(boolean trimmed, boolean array, String slices)
    {
        final StringBuilder text = new StringBuilder("{ \"frames\": ").append(array ? "[\n" : "{\n");
        for (int i = 0; i < FrameSheetDrawingTest.VISIBLE.length; i++)
        {
            appendFrame(text, i, trimmed, array);
            text.append(i + 1 < FrameSheetDrawingTest.VISIBLE.length ? ",\n" : "\n");
        }
        text.append(array ? " ],\n" : " },\n");
        final String image = trimmed ? "trimmed.png" : "full.png";
        final int width = trimmed ? FrameSheetDrawingTest.TRIMMED_WIDTH : 32;
        final int height = trimmed ? FrameSheetDrawingTest.TRIMMED_HEIGHT : FrameSheetDrawingTest.FRAME_HEIGHT;
        text.append(" \"meta\": {\n  \"app\": \"https://www.aseprite.org/\",\n  \"version\": \"1.3.7-x64\",\n");
        text.append("  \"image\": \"").append(image).append("\",\n  \"format\": \"RGBA8888\",\n");
        text.append("  \"size\": { \"w\": ").append(width).append(", \"h\": ").append(height).append(" },\n");
        text.append("  \"scale\": \"1\",\n  \"frameTags\": [\n");
        for (int i = 0; i < TAGS.length; i++)
        {
            final String[] tag = TAGS[i];
            text.append("   { \"name\": \"").append(tag[0]).append("\", \"from\": ").append(tag[1]);
            text.append(", \"to\": ").append(tag[2]).append(", \"direction\": \"").append(tag[3]).append("\", ");
            text.append(tag[4]).append("\"color\": \"#000000ff\" }").append(i + 1 < TAGS.length ? ",\n" : "\n");
        }
        text.append("  ],\n  \"layers\": [\n");
        text.append("   { \"name\": \"Layer 1\", \"opacity\": 255, \"blendMode\": \"normal\" }\n");
        text.append("  ]").append(slices.isEmpty() ? "" : ",\n" + slices).append("\n }\n}\n");
        return text.toString();
    }

    /**
     * Appends a frame in the layout Aseprite exports.
     *
     * @param text The document.
     * @param index The frame.
     * @param trimmed {@code true} for the trimmed export.
     * @param array {@code true} for the array form.
     */
    private static void appendFrame(StringBuilder text, int index, boolean trimmed, boolean array)
    {
        final int[] visible = FrameSheetDrawingTest.VISIBLE[index];
        final String name = "\"hero " + index + ".aseprite\"";
        if (array)
        {
            text.append("   {\n    \"filename\": ").append(name).append(",\n");
        }
        else
        {
            text.append("   ").append(name).append(": {\n");
        }
        final int width = FrameSheetDrawingTest.FRAME_WIDTH;
        final int height = FrameSheetDrawingTest.FRAME_HEIGHT;
        if (trimmed)
        {
            appendRectangle(text, "frame", visible[4], visible[5], visible[2], visible[3]);
            text.append("    \"rotated\": false,\n    \"trimmed\": true,\n");
            appendRectangle(text, "spriteSourceSize", visible[0], visible[1], visible[2], visible[3]);
        }
        else
        {
            appendRectangle(text, "frame", index * width, 0, width, height);
            text.append("    \"rotated\": false,\n    \"trimmed\": false,\n");
            appendRectangle(text, "spriteSourceSize", 0, 0, width, height);
        }
        text.append("    \"sourceSize\": { \"w\": ").append(width).append(", \"h\": ").append(height).append(" },\n");
        text.append("    \"duration\": ").append(DURATIONS[index]).append("\n   }");
    }

    /**
     * Appends a rectangle member.
     *
     * @param text The document.
     * @param name The member.
     * @param x The left edge.
     * @param y The top edge.
     * @param width The width.
     * @param height The height.
     */
    private static void appendRectangle(StringBuilder text, String name, int x, int y, int width, int height)
    {
        text.append("    \"").append(name).append("\": { \"x\": ").append(x).append(", \"y\": ").append(y);
        text.append(", \"w\": ").append(width).append(", \"h\": ").append(height).append(" },\n");
    }

    /**
     * Replaces the first occurrence of a text, which must be present.
     *
     * @param text The text.
     * @param old The text to replace.
     * @param replacement The replacement.
     * @return The text replaced.
     */
    private static String replace(String text, String old, String replacement)
    {
        final int index = text.indexOf(old);
        assertTrue(index >= 0, old);
        return text.substring(0, index) + replacement + text.substring(index + old.length());
    }

    /**
     * Returns the expected frames and loop of each tag.
     *
     * @return The cases: tag, frames, loop.
     */
    static Stream<Arguments> tags()
    {
        return Stream.of(Arguments.of("walk", new int[] {0, 1, 2}, AnimationLoop.LOOP),
                         Arguments.of("back", new int[] {2, 1, 0}, AnimationLoop.LOOP),
                         Arguments.of("bounce", new int[] {0, 1, 2}, AnimationLoop.PING_PONG),
                         Arguments.of("bounceBack", new int[] {2, 1, 0}, AnimationLoop.PING_PONG),
                         Arguments.of("once", new int[] {1, 2}, AnimationLoop.ONCE),
                         Arguments.of("twice", new int[] {0, 1, 2, 1, 0}, AnimationLoop.ONCE),
                         Arguments.of("thrice", new int[] {0, 1, 2, 1, 0, 1, 2}, AnimationLoop.ONCE),
                         Arguments.of("backTwice", new int[] {2, 1, 0, 1, 2}, AnimationLoop.ONCE),
                         Arguments.of("reverseTwice", new int[] {1, 0, 1, 0}, AnimationLoop.ONCE),
                         Arguments.of("still", new int[] {3, 3}, AnimationLoop.ONCE),
                         Arguments.of("endless", new int[] {0, 1, 2, 3}, AnimationLoop.LOOP),
                         Arguments.of("number", new int[] {0, 0}, AnimationLoop.ONCE));
    }

    /**
     * Returns the fields Aseprite always writes that the loader needs, each removed from the document.
     *
     * @return The cases: member removed, path of the error, field.
     */
    static Stream<Arguments> missing()
    {
        return Stream.of(Arguments.of("\"meta\": {", "$", "meta"),
                         Arguments.of("\"image\": \"trimmed.png\",", META, "image"),
                         Arguments.of("\"size\": { \"w\": 10, \"h\": 12 },", META, "size"),
                         Arguments.of("\"frame\": { \"x\": 1, \"y\": 7, \"w\": 5, \"h\": 3 },", FIRST, "frame"),
                         Arguments.of("\"x\": 1, \"y\": 7, ", FIRST + ".frame", "x"),
                         Arguments.of("\"spriteSourceSize\": { \"x\": 1, \"y\": 2, \"w\": 5, \"h\": 3 },",
                                      FIRST,
                                      "spriteSourceSize"),
                         Arguments.of("\"sourceSize\": { \"w\": 8, \"h\": 6 },", FIRST, "sourceSize"),
                         Arguments.of(",\n    \"duration\": 125", FIRST, "duration"),
                         Arguments.of("\"name\": \"walk\", ", TAG, "name"),
                         Arguments.of("\"from\": 0, ", TAG, "from"),
                         Arguments.of("\"to\": 2, ", TAG, "to"),
                         Arguments.of("\"direction\": \"forward\", ", TAG, "direction"),
                         Arguments.of(",\n     \"keys\": [{ \"frame\": 0, \"bounds\": "
                                      + "{\"x\": 0, \"y\": 0, \"w\": 8, \"h\": 6 } }]",
                                      "$.meta.slices[0]",
                                      "keys"),
                         Arguments.of("\"bounds\": {\"x\": 2, \"y\": 3, \"w\": 4, \"h\": 3 },", KEY_PIVOT, "bounds"));
    }

    /**
     * Returns the invalid values of the frames and the metadata, each with the path and field of its error.
     *
     * @return The cases: text replaced, replacement, path of the error, field.
     */
    static Stream<Arguments> invalidFrames()
    {
        final String frame = "\"x\": 1, \"y\": 7, \"w\": 5";
        final String trim = "\"x\": 1, \"y\": 2, \"w\": 5";
        final String trimPath = FIRST + ".spriteSourceSize";
        final String second = "\"w\": 8, \"h\": 6 },\n    \"duration\": 250";
        final String image = "\"image\": \"trimmed.png\"";
        final String width = "\"size\": { \"w\": 10";
        return Stream.of(Arguments.of(ROTATED, "\"rotated\": true", FIRST + ".rotated", "rotated"),
                         Arguments.of(ROTATED, "\"rotated\": \"no\"", FIRST + ".rotated", "rotated"),
                         Arguments.of(DURATION, "\"duration\": 0", FIRST + ".duration", "duration"),
                         Arguments.of(DURATION, "\"duration\": 12.5", FIRST + ".duration", "duration"),
                         Arguments.of(frame, "\"x\": 6, \"y\": 7, \"w\": 5", FIRST + ".frame", "frame"),
                         Arguments.of(frame, "\"x\": -1, \"y\": 7, \"w\": 5", FIRST + ".frame.x", "x"),
                         Arguments.of(frame + ", \"h\": 3", frame + ", \"h\": 6", FIRST + ".frame", "frame"),
                         Arguments.of(trim, "\"x\": 1, \"y\": 2, \"w\": 4", trimPath, "spriteSourceSize"),
                         Arguments.of(trim, "\"x\": 4, \"y\": 2, \"w\": 5", trimPath, "spriteSourceSize"),
                         Arguments.of(trim, "\"x\": 1, \"y\": -2, \"w\": 5", trimPath + ".y", "y"),
                         Arguments.of("\"w\": 8, \"h\": 6 }", "\"w\": 0, \"h\": 6 }", FIRST + ".sourceSize.w", "w"),
                         Arguments.of(second,
                                      "\"w\": 9, \"h\": 6 },\n    \"duration\": 250",
                                      "$.frames['hero 1.aseprite'].sourceSize",
                                      "sourceSize"),
                         Arguments.of("{ \"frames\": {\n   \"hero 0.aseprite\": {",
                                      "{ \"frames\": {\n   \"hero 0.aseprite\": 1, \"other\": {",
                                      FIRST,
                                      "hero 0.aseprite"),
                         Arguments.of("{ \"frames\": {", "{ \"frames\": 1, \"other\": {", "$.frames", "frames"),
                         Arguments.of(image, "\"image\": \"\"", META + ".image", "image"),
                         Arguments.of(image, "\"image\": \"../trimmed.png\"", META + ".image", "image"),
                         Arguments.of(image, "\"image\": 1", META + ".image", "image"),
                         Arguments.of(width, "\"size\": { \"w\": -10", META + ".size.w", "w"),
                         Arguments.of(width, "\"size\": { \"w\": 11", META + ".size", "size"),
                         Arguments.of("\"meta\": {", "\"meta\": [], \"other\": {", META, "meta"));
    }

    /**
     * Returns the invalid values of the tags and the slices, each with the path and field of its error.
     *
     * @return The cases: text replaced, replacement, path of the error, field.
     */
    static Stream<Arguments> invalidTags()
    {
        final String once = "$.meta.frameTags[4]";
        final String repeat = "\"repeat\": \"1\"";
        final String direction = "\"direction\": \"forward\"";
        final String name = "\"name\": \"walk\"";
        final String pivot = "\"pivot\": {\"x\": 1";
        final String keys = "\"keys\": [{ \"frame\": 0, \"bounds\": {\"x\": 2";
        return Stream.of(Arguments.of(direction, "\"direction\": \"backward\"", TAG + ".direction", "direction"),
                         Arguments.of(direction, "\"direction\": 1", TAG + ".direction", "direction"),
                         Arguments.of("\"from\": 0", "\"from\": -1", TAG + ".from", "from"),
                         Arguments.of("\"from\": 0", "\"from\": \"0\"", TAG + ".from", "from"),
                         Arguments.of("\"to\": 2", "\"to\": 4", TAG + ".to", "to"),
                         Arguments.of("\"from\": 1, \"to\": 2", "\"from\": 2, \"to\": 1", once + ".to", "to"),
                         Arguments.of(name, "\"name\": \"\"", TAG + ".name", "name"),
                         Arguments.of(name, "\"name\": 3", TAG + ".name", "name"),
                         Arguments.of("\"name\": \"back\"", name, "$.meta.frameTags[1].name", "name"),
                         Arguments.of(repeat, "\"repeat\": \"once\"", once + ".repeat", "repeat"),
                         Arguments.of(repeat, "\"repeat\": \"-1\"", once + ".repeat", "repeat"),
                         Arguments.of(repeat, "\"repeat\": 1.5", once + ".repeat", "repeat"),
                         Arguments.of(repeat, "\"repeat\": \"32768\"", once + ".repeat", "repeat"),
                         Arguments.of("\"frameTags\": [",
                                      "\"frameTags\": {}, \"other\": [",
                                      META + ".frameTags",
                                      "frameTags"),
                         Arguments.of("\"frameTags\": [\n   {", "\"frameTags\": [\n   1, {", TAG, null),
                         Arguments.of("\"slices\": [", "\"slices\": 1, \"other\": [", META + ".slices", "slices"),
                         Arguments.of("\"slices\": [\n   {", "\"slices\": [\n   0, {", "$.meta.slices[0]", null),
                         Arguments.of(keys, "\"keys\": [1, { \"frame\": 0, \"bounds\": {\"x\": 2", KEY_PIVOT, null),
                         Arguments.of(pivot, "\"pivot\": {\"x\": 1.5", KEY_PIVOT + ".pivot.x", "x"),
                         Arguments.of(pivot, "\"pivot\": [1], \"other\": {\"x\": 1", KEY_PIVOT + ".pivot", "pivot"));
    }

    /** Provider of the data files and the images. */
    private FakeResourceProvider provider;
    /** Image cache. */
    private ImageCache cache;
    /** Group receiving the sheets. */
    private SheetGroup group;
    /** Loader under test. */
    private AsepriteLoader loader;
    /** The texture store. */
    private RecordingBackend backend;

    /**
     * Creates the provider holding the images, the cache, the group and the loader of each test.
     */
    @BeforeEach
    void prepare()
    {
        provider = FrameSheetDrawingTest.provider();
        final Resources resources = new Resources(provider);
        backend = new RecordingBackend();
        cache = new ImageCache(resources, backend);
        group = new SheetGroup(cache);
        loader = new AsepriteLoader(resources);
    }

    /**
     * Stores a data file.
     *
     * @param key The key of the file.
     * @param text The document.
     */
    private void define(ResourceKey key, String text)
    {
        provider.put(key, text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Loads the trimmed export, expects a definition error located in its file, and checks that nothing was added or
     * cached.
     *
     * @param text The document.
     * @return The error.
     */
    private DefinitionException assertDefinitionError(String text)
    {
        define(KEY, text);
        final DefinitionException error = assertThrows(DefinitionException.class, () -> loader.load(group, KEY));
        assertEquals(KEY.path(), error.getSource(), error.getMessage());
        assertEquals(0, group.size());
        assertEquals(0, cache.size());
        assertEquals(0, provider.getUnclosed());
        return error;
    }

    /**
     * The hash form gives a frame sheet of the frames of the file, in their order, trimmed ones with their offset, the
     * pivot of the first slice key with one, and the tags as animations in the order of the file.
     */
    @Test
    void testHash()
    {
        define(KEY, document(true, false, SLICES));

        final SpriteSheet sheet = loader.load(group, KEY);

        assertSame(sheet, group.get(KEY));
        assertFalse(sheet.isGrid());
        assertEquals(FrameSheetDrawingTest.TRIMMED, sheet.getImage().getKey());
        assertEquals(FrameSheetDrawingTest.FRAME_WIDTH, sheet.getCellWidth());
        assertEquals(FrameSheetDrawingTest.FRAME_HEIGHT, sheet.getCellHeight());
        assertEquals(FrameSheetDrawingTest.VISIBLE.length, sheet.getCellCount());
        for (int i = 0; i < FrameSheetDrawingTest.VISIBLE.length; i++)
        {
            final int[] visible = FrameSheetDrawingTest.VISIBLE[i];
            assertEquals(visible[4], sheet.getCellX(i));
            assertEquals(visible[5], sheet.getCellY(i));
            assertEquals(visible[2], sheet.getCellWidth(i));
            assertEquals(visible[3], sheet.getCellHeight(i));
            assertEquals(visible[0], sheet.getCellOffsetX(i));
            assertEquals(visible[1], sheet.getCellOffsetY(i));
        }
        assertEquals(3.0, sheet.getPivotX());
        assertEquals(5.0, sheet.getPivotY());
        assertEquals(List.of("walk",
                             "back",
                             "bounce",
                             "bounceBack",
                             "once",
                             "twice",
                             "thrice",
                             "backTwice",
                             "reverseTwice",
                             "still",
                             "endless",
                             "number"),
                     sheet.getAnimationNames());
        assertTrue(sheet.getTemplateNames().isEmpty());
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * The array form of the same export gives the same sheet and animations.
     */
    @Test
    void testArrayEqualsHash()
    {
        define(KEY, document(true, false, SLICES));
        final ResourceKey array = new ResourceKey("sprites/array.json");
        define(array, document(true, true, SLICES));

        final SpriteSheet hash = loader.load(group, KEY);
        final SpriteSheet other = loader.load(group, array);

        assertEquals(hash.getImage().getKey(), other.getImage().getKey());
        assertEquals(hash.getCellWidth(), other.getCellWidth());
        assertEquals(hash.getCellHeight(), other.getCellHeight());
        assertEquals(hash.getCellCount(), other.getCellCount());
        for (int i = 0; i < hash.getCellCount(); i++)
        {
            assertEquals(hash.getCellX(i), other.getCellX(i));
            assertEquals(hash.getCellY(i), other.getCellY(i));
            assertEquals(hash.getCellWidth(i), other.getCellWidth(i));
            assertEquals(hash.getCellHeight(i), other.getCellHeight(i));
            assertEquals(hash.getCellOffsetX(i), other.getCellOffsetX(i));
            assertEquals(hash.getCellOffsetY(i), other.getCellOffsetY(i));
        }
        assertEquals(hash.getPivotX(), other.getPivotX());
        assertEquals(hash.getPivotY(), other.getPivotY());
        assertEquals(hash.getAnimationNames(), other.getAnimationNames());
        for (final String name : hash.getAnimationNames())
        {
            assertEquals(hash.getAnimation(name), other.getAnimation(name), name);
        }
    }

    /**
     * Each direction and repeat count gives the frames Aseprite plays, with the duration of each frame in seconds;
     * without a repeat count the tag loops, with one it plays once.
     *
     * @param name The tag.
     * @param frames The expected frames.
     * @param loop The expected loop.
     */
    @ParameterizedTest
    @MethodSource("tags")
    void testTag(String name, int[] frames, AnimationLoop loop)
    {
        define(KEY, document(true, false, SLICES));

        final Animation animation = loader.load(group, KEY).getAnimation(name);

        final int[] actual = new int[animation.getFrameCount()];
        for (int i = 0; i < actual.length; i++)
        {
            actual[i] = animation.getFrame(i);
            assertEquals(DURATIONS[actual[i]] / 1000.0, animation.getFrameDuration(i));
        }
        assertArrayEquals(frames, actual, name);
        assertEquals(loop, animation.getLoop());
    }

    /**
     * A tag with a repeat count plays its frames once, for the durations of the file, then stops on its last frame.
     */
    @Test
    void testRepeatPlaysThenStops()
    {
        define(KEY, document(true, false, SLICES));
        final SpriteSheet sheet = loader.load(group, KEY);
        final AnimatedSprite sprite = new AnimatedSprite(new Sprite(sheet));
        sprite.play(sheet.getAnimation("thrice"));

        final int[] expected =
        {
            0, 1, 2, 1, 0, 1, 2
        };
        for (final int frame : expected)
        {
            assertEquals(AnimatorState.PLAYING, sprite.getState());
            assertEquals(frame, sprite.getSprite().getFrame());
            sprite.update(DURATIONS[frame] / 1000.0);
        }
        assertEquals(AnimatorState.FINISHED, sprite.getState());
        assertEquals(2, sprite.getSprite().getFrame());
    }

    /**
     * Each frame of the trimmed export, and its tags played by an animated sprite, draw the picture of the untrimmed
     * export, under every transform, about the pivot of the slice.
     */
    @Test
    void testTrimmedDrawsLikeUntrimmed()
    {
        define(KEY, document(true, false, SLICES));
        define(FULL, document(false, true, SLICES));
        final SpriteSheet trimmed = loader.load(group, KEY);
        final SpriteSheet full = loader.load(group, FULL);
        final CommandBuffer commands = new CommandBuffer(FrameSheetDrawingTest.WIDTH, FrameSheetDrawingTest.HEIGHT, 4);

        assertEquals(full.isGrid(), trimmed.isGrid());
        assertEquals(full.getPivotX(), trimmed.getPivotX());
        assertEquals(full.getPivotY(), trimmed.getPivotY());
        for (int frame = 0; frame < FrameSheetDrawingTest.VISIBLE.length; frame++)
        {
            for (final double[] transform : FrameSheetDrawingTest.TRANSFORMS)
            {
                final int[] expected = draw(commands, full, frame, transform);
                final int[] actual = draw(commands, trimmed, frame, transform);

                assertEquals(frame != FrameSheetDrawingTest.EMPTY, FrameSheetDrawingTest.drawn(expected) > 0);
                assertArrayEquals(expected, actual, "Frame " + frame);
            }
        }
        final AnimatedSprite expected = new AnimatedSprite(new Sprite(full));
        final AnimatedSprite actual = new AnimatedSprite(new Sprite(trimmed));
        expected.play(full.getAnimation("backTwice"));
        actual.play(trimmed.getAnimation("backTwice"));
        while (actual.getState() == AnimatorState.PLAYING)
        {
            assertArrayEquals(picture(commands, expected), picture(commands, actual));
            expected.update(0.125);
            actual.update(0.125);
        }
        assertEquals(AnimatorState.FINISHED, expected.getState());
    }

    /**
     * Draws a frame of a sheet with a sprite, under a transform.
     *
     * @param commands The commands.
     * @param sheet The sheet.
     * @param frame The frame.
     * @param transform The scale x, scale y and rotation.
     * @return The picture.
     */
    private int[] draw(CommandBuffer commands, SpriteSheet sheet, int frame, double[] transform)
    {
        commands.clear();
        final Sprite sprite = new Sprite(sheet);
        sprite.setFrame(frame);
        sprite.setScale(transform[0], transform[1]);
        sprite.setRotation(transform[2]);
        sprite.render(commands, FrameSheetDrawingTest.X, FrameSheetDrawingTest.Y);
        return FrameSheetDrawingTest.picture(backend, commands);
    }

    /**
     * Draws an animated sprite.
     *
     * @param commands The commands.
     * @param sprite The sprite.
     * @return The picture.
     */
    private int[] picture(CommandBuffer commands, AnimatedSprite sprite)
    {
        commands.clear();
        sprite.render(commands, FrameSheetDrawingTest.X, FrameSheetDrawingTest.Y);
        return FrameSheetDrawingTest.picture(backend, commands);
    }

    /**
     * Without slice, or without a slice key with a pivot, the pivot is the center of the full frame; a document
     * without tags has no animation.
     */
    @Test
    void testDefaults()
    {
        final String text = replace(document(true, false, ""), "\"frameTags\": [", "\"other\": [");
        define(KEY, text);
        final SpriteSheet sheet = loader.load(group, KEY);
        assertEquals(FrameSheetDrawingTest.FRAME_WIDTH / 2.0, sheet.getPivotX());
        assertEquals(FrameSheetDrawingTest.FRAME_HEIGHT / 2.0, sheet.getPivotY());
        assertTrue(sheet.getAnimationNames().isEmpty());

        final ResourceKey other = new ResourceKey("sprites/other.json");
        define(other, replace(document(true, false, SLICES), "\"pivot\": {\"x\": 1", "\"point\": {\"x\": 1"));
        final SpriteSheet second = loader.load(group, other);
        assertEquals(7.0, second.getPivotX());
        assertEquals(7.0, second.getPivotY());

        final ResourceKey none = new ResourceKey("sprites/none.json");
        final String keys = "\"keys\": [{ \"frame\": 0, \"bounds\": {\"x\": 2";
        final String empty = "\"keys\": [], \"other\": " + keys.substring("\"keys\": ".length());
        define(none, replace(document(true, false, SLICES), keys, empty));
        final SpriteSheet center = loader.load(group, none);
        assertEquals(FrameSheetDrawingTest.FRAME_WIDTH / 2.0, center.getPivotX());
        assertEquals(FrameSheetDrawingTest.FRAME_HEIGHT / 2.0, center.getPivotY());
    }

    /**
     * Unknown fields are ignored, at every level, so that the exports of later Aseprite versions are read; a data
     * file at the root of the resources finds its image at the root.
     */
    @Test
    void testUnknownFieldsIgnored()
    {
        String text = document(true, false, SLICES);
        text = replace(text, "{ \"frames\": {", "{ \"future\": [1, 2], \"frames\": {");
        text = replace(text, "\"duration\": 125", "\"duration\": 125, \"opacity\": 0.5");
        text = replace(text, "\"scale\": \"1\"", "\"scale\": \"2\", \"layers2\": {}");
        text = replace(text, "\"color\": \"#000000ff\"", "\"color\": \"#000000ff\", \"data\": \"user\"");
        define(KEY, text);

        assertEquals(12, loader.load(group, KEY).getAnimationNames().size());

        final ResourceKey root = new ResourceKey("hero.json");
        provider.put(new ResourceKey("hero.png"),
                     PngWriter.rgba(FrameSheetDrawingTest.TRIMMED_WIDTH,
                                    FrameSheetDrawingTest.TRIMMED_HEIGHT,
                                    FrameSheetDrawingTest.trimmedPixels())
                              .write());
        define(root, document(true, false, "").replace("trimmed.png", "hero.png"));
        assertEquals(new ResourceKey("hero.png"), loader.load(group, root).getImage().getKey());
    }

    /**
     * A missing field is an error naming the field, located at the object that misses it.
     *
     * @param member The member removed.
     * @param path The expected path.
     * @param field The expected field.
     */
    @ParameterizedTest
    @MethodSource("missing")
    void testMissing(String member, String path, String field)
    {
        String text = document(true, false, SLICES);
        if ("\"meta\": {".equals(member))
        {
            text = replace(text, member, "\"other\": {");
        }
        else
        {
            text = replace(text, member, "");
        }

        final DefinitionException error = assertDefinitionError(text);
        assertEquals(path, error.getPath(), error.getMessage());
        assertEquals(field, error.getParameter(), error.getMessage());
        assertTrue(error.getLine() > 0, error.getMessage());
    }

    /**
     * An invalid value is an error located at the value, or at the object it breaks, with the file, line, column and
     * field.
     *
     * @param old The text replaced.
     * @param replacement The invalid text.
     * @param path The expected path.
     * @param field The expected field, {@code null} for an element of an array.
     */
    @ParameterizedTest
    @MethodSource(
    {
        "invalidFrames", "invalidTags"
    })
    void testInvalid(String old, String replacement, String path, String field)
    {
        final String text = replace(document(true, false, SLICES), old, replacement);
        final DefinitionException error = assertDefinitionError(text);

        assertEquals(path, error.getPath(), error.getMessage());
        assertEquals(field, error.getParameter(), error.getMessage());
        assertTrue(error.getLine() > 0, error.getMessage());
        assertTrue(error.getColumn() > 1, error.getMessage());
        assertTrue(error.getMessage().contains(KEY.path()), error.getMessage());
    }

    /**
     * Frames that are empty, or that are not an object in the array form, are errors of the frames.
     */
    @Test
    void testInvalidFrames()
    {
        final String array = document(true, true, SLICES);
        assertEquals("$.frames[0]",
                     assertDefinitionError(replace(array, "{ \"frames\": [\n", "{ \"frames\": [\n 1,\n")).getPath());
        assertEquals("$.frames[0].rotated",
                     assertDefinitionError(replace(array, "\"rotated\": false", "\"rotated\": true")).getPath());

        final String meta = " \"meta\": { \"image\": \"trimmed.png\", \"size\": { \"w\": 10, \"h\": 12 } } }";
        final DefinitionException empty = assertDefinitionError("{ \"frames\": [],\n" + meta);
        assertEquals("$.frames", empty.getPath());
        assertEquals("frames", empty.getParameter());
        final DefinitionException hash = assertDefinitionError("{ \"frames\": {},\n" + meta);
        assertEquals("$.frames", hash.getPath());
        final DefinitionException none = assertDefinitionError("{" + meta);
        assertEquals("$", none.getPath());
        assertEquals("frames", none.getParameter());
    }

    /**
     * A document that is not a JSON object, or not JSON at all, is an error with its position; a document above the
     * limit of the reader is refused.
     */
    @Test
    void testNotAnObject()
    {
        assertEquals("$", assertDefinitionError("[1, 2]").getPath());
        assertEquals(2, assertDefinitionError("{ \"frames\": {},\n}").getLine());

        final AsepriteLoader small = new AsepriteLoader(new Resources(provider), new JsonReader(32, 8, 32));
        define(KEY, document(true, false, SLICES));
        assertThrows(DefinitionException.class, () -> small.load(group, KEY));
        assertEquals(0, provider.getUnclosed());
        assertEquals(0, group.size());
    }

    /**
     * A missing data file or image raises the resource exception of its key, the image resolved beside the data file;
     * an image of another size than {@code meta.size} is released and nothing is added.
     */
    @Test
    void testResourceErrors()
    {
        final ResourceException missing = assertThrows(ResourceException.class, () -> loader.load(group, KEY));
        assertEquals(ResourceException.Reason.MISSING, missing.getReason());
        assertEquals(KEY, missing.getKey());

        define(KEY, document(true, false, SLICES).replace("trimmed.png", "absent.png"));
        final ResourceException image = assertThrows(ResourceException.class, () -> loader.load(group, KEY));
        assertEquals(new ResourceKey("sprites/absent.png"), image.getKey());
        assertEquals(0, group.size());
        assertEquals(0, cache.size());

        final DefinitionException size = assertDefinitionError(document(true, false, SLICES).replace("trimmed.png",
                                                                                                     "full.png"));
        assertEquals("$.meta.size", size.getPath());
        assertEquals("size", size.getParameter());
    }

    /**
     * A data file already in the group is refused; a released group is refused before anything is read; the
     * arguments must not be {@code null}.
     */
    @Test
    void testGroupRules()
    {
        define(KEY, document(true, false, SLICES));
        loader.load(group, KEY);
        assertThrows(IllegalStateException.class, () -> loader.load(group, KEY));
        assertEquals(1, group.size());

        final int opened = provider.getOpened();
        group.release();
        assertThrows(IllegalStateException.class, () -> loader.load(group, KEY));
        assertEquals(opened, provider.getOpened());

        final Resources resources = new Resources(provider);
        final JsonReader reader = new JsonReader();
        assertThrows(IllegalArgumentException.class, () -> new AsepriteLoader(null));
        assertThrows(IllegalArgumentException.class, () -> new AsepriteLoader(resources, null));
        assertThrows(IllegalArgumentException.class, () -> new AsepriteLoader(null, reader));
        final SheetGroup other = new SheetGroup(cache);
        assertThrows(IllegalArgumentException.class, () -> loader.load(null, KEY));
        assertThrows(IllegalArgumentException.class, () -> loader.load(other, null));
    }
}
