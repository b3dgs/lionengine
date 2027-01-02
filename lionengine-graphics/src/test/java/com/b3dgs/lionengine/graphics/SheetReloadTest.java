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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test the parts of the live reload of a sprite sheet (REQ-EDIT-004): {@link Animator#replace(Animation)},
 * {@link AnimatedSprite#replace(Animation)}, {@link SpriteSheet#setAnimations(Map)} and
 * {@link SheetLoader#loadAnimations(SpriteSheet, ResourceKey)}.
 */
final class SheetReloadTest
{
    /** Key of the definition. */
    private static final ResourceKey KEY = new ResourceKey("sheets/hero.json");
    /** Key of the image, 64 by 32 pixels: 8 cells of 16 pixels. */
    private static final ResourceKey IMAGE = new ResourceKey("sprites/hero.png");
    /** Start of a definition, up to the animations. */
    private static final String HEAD = "{\"format\": \"lionengine.sheet\", \"version\": 1, "
                                       + "\"image\": \"sprites/hero.png\", \"cellWidth\": 16, \"cellHeight\": 16, ";
    /** Step in seconds, exact in binary. */
    private static final double STEP = 0.25;
    /** Steps of the allocation measurement. */
    private static final int ITERATIONS = 100_000;
    /** Bytes tolerated for the measurement itself. */
    private static final long TOLERANCE = 1024L;

    /** Provider of the definition and the image. */
    private FakeResourceProvider provider;
    /** Loader under test. */
    private SheetLoader loader;
    /** The sheet loaded from the first definition. */
    private SpriteSheet sheet;

    /**
     * Loads a sheet of a walk of two frames of 0.25 seconds for each test.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(64, 32, new int[64 * 32]).write());
        final Resources resources = new Resources(provider);
        loader = new SheetLoader(resources);
        define(walk("[0, 1]", "0.25", "loop"));
        sheet = loader.load(new SheetGroup(new ImageCache(resources, new RecordingBackend())), KEY);
    }

    /**
     * Stores a definition.
     *
     * @param text The text.
     */
    private void define(String text)
    {
        provider.put(KEY, text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Builds a definition of one animation named {@code walk}.
     *
     * @param frames The frames, as JSON.
     * @param duration The duration of a frame.
     * @param loop The loop mode.
     * @return The definition.
     */
    private static String walk(String frames, String duration, String loop)
    {
        return HEAD
               + "\"animations\": {\"walk\": {\"frames\": "
               + frames
               + ", \"frameDuration\": "
               + duration
               + ", \"loop\": \""
               + loop
               + "\"}}}";
    }

    /**
     * A longer duration is followed by a playing animation: the frame and the time spent are kept.
     */
    @Test
    void testAnimatorReplaceKeepsPlayback()
    {
        final Animator animator = new Animator();
        animator.play(sheet.getAnimation("walk"));
        animator.update(STEP);
        animator.update(STEP / 2);

        animator.replace(new Animation(new int[]
        {
            0, 1
        }, 1.0, AnimationLoop.LOOP));
        animator.update(STEP);

        assertEquals(1, animator.getFrameIndex());
        assertEquals(0.375, animator.getFrameTime(), 0.0);
        assertEquals(AnimatorState.PLAYING, animator.getState());
    }

    /**
     * An animation with fewer frames puts the animator on its last frame; a paused or finished state is kept.
     */
    @Test
    void testAnimatorReplaceShorter()
    {
        final Animator animator = new Animator();
        animator.play(new Animation(new int[]
        {
            0, 1, 2
        }, STEP, AnimationLoop.ONCE));
        animator.update(STEP * 2);
        animator.update(STEP / 2);
        animator.pause();

        animator.replace(new Animation(new int[]
        {
            4
        }, STEP, AnimationLoop.ONCE));

        assertEquals(0, animator.getFrameIndex());
        assertEquals(0.0, animator.getFrameTime(), 0.0);
        assertEquals(AnimatorState.PAUSED, animator.getState());
        assertEquals(4, animator.getFrame());
    }

    /**
     * An animator without animation refuses a replacement, and a null animation.
     */
    @Test
    void testAnimatorReplaceRefused()
    {
        final Animator animator = new Animator();
        final Animation animation = sheet.getAnimation("walk");

        assertThrows(IllegalStateException.class, () -> animator.replace(animation));
        animator.play(animation);
        assertThrows(IllegalArgumentException.class, () -> animator.replace(null));
        assertSame(animation, animator.getAnimation());
    }

    /**
     * The animated sprite shows the cell of the new animation at once, and refuses a frame outside its sprite.
     */
    @Test
    void testAnimatedSpriteReplace()
    {
        final AnimatedSprite hero = new AnimatedSprite(sheet);
        hero.play(sheet.getAnimation("walk"));
        hero.update(STEP);
        assertEquals(1, hero.getSprite().getFrame());

        hero.replace(new Animation(new int[]
        {
            5, 6
        }, STEP, AnimationLoop.LOOP));
        assertEquals(6, hero.getSprite().getFrame());

        final Animation outside = new Animation(new int[]
        {
            8
        }, STEP, AnimationLoop.LOOP);
        assertThrows(IllegalArgumentException.class, () -> hero.replace(outside));
        assertEquals(6, hero.getSprite().getFrame());
        final AnimatedSprite fresh = new AnimatedSprite(sheet);
        final Animation walk = sheet.getAnimation("walk");
        assertThrows(IllegalStateException.class, () -> fresh.replace(walk));
    }

    /**
     * The animation of a living sprite follows a changed duration, without allocating at the updates.
     */
    @Test
    void testDurationFollowedWithoutAllocation()
    {
        final AnimatedSprite hero = new AnimatedSprite(sheet);
        hero.play(sheet.getAnimation("walk"));
        hero.update(STEP);
        assertEquals(1, hero.getSprite().getFrame());
        define(walk("[0, 1]", "100.0", "loop"));

        final Map<String, Animation> animations = loader.loadAnimations(sheet, KEY);
        sheet.setAnimations(animations);
        hero.replace(sheet.getAnimation("walk"));
        hero.update(STEP);

        assertEquals(100.0, hero.getAnimation().getFrameDuration(0), 0.0);
        assertEquals(1, hero.getSprite().getFrame());
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < ITERATIONS; i++)
            {
                hero.update(STEP);
            }
        }, TOLERANCE);
        assertTrue(allocated < TOLERANCE, "Allocated " + allocated + " bytes");
    }

    /**
     * The sheet takes new animations, names included, and refuses a frame outside its cells, changing nothing.
     */
    @Test
    void testSetAnimations()
    {
        final Animation jump = new Animation(new int[]
        {
            7
        }, STEP, AnimationLoop.ONCE);
        sheet.setAnimations(Map.of("jump", jump));

        assertEquals(java.util.List.of("jump"), sheet.getAnimationNames());
        assertFalse(sheet.hasAnimation("walk"));
        assertSame(jump, sheet.getAnimation("jump"));
        final Map<String, Animation> outside = Map.of("far", new Animation(new int[]
        {
            8
        }, STEP, AnimationLoop.ONCE));
        assertThrows(IllegalArgumentException.class, () -> sheet.setAnimations(outside));
        assertThrows(IllegalArgumentException.class, () -> sheet.setAnimations(null));
        assertSame(jump, sheet.getAnimation("jump"));
    }

    /**
     * The loader reads the animations of the file against the sheet and changes nothing of the sheet.
     */
    @Test
    void testLoadAnimations()
    {
        define(walk("[3, 2, 1]", "0.5", "ping-pong"));

        final Animation animation = loader.loadAnimations(sheet, KEY).get("walk");

        assertEquals(3, animation.getFrameCount());
        assertEquals(AnimationLoop.PING_PONG, animation.getLoop());
        assertEquals(2, sheet.getAnimation("walk").getFrameCount());
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * The loader refuses a file whose cells differ, a frame outside the cells and arguments that are not valid.
     */
    @Test
    void testLoadAnimationsRefused()
    {
        define(walk("[0, 8]", "0.5", "loop"));
        assertThrows(DefinitionException.class, () -> loader.loadAnimations(sheet, KEY));
        define(walk("[0]", "0.5", "loop").replace("\"cellWidth\": 16", "\"cellWidth\": 32"));
        assertThrows(IllegalArgumentException.class, () -> loader.loadAnimations(sheet, KEY));
        define(walk("[0]", "0.5", "loop").replace("\"cellHeight\": 16,", "\"cellHeight\": 16, \"pivotX\": 1,"));
        assertThrows(IllegalArgumentException.class, () -> loader.loadAnimations(sheet, KEY));
        assertThrows(IllegalArgumentException.class, () -> loader.loadAnimations(null, KEY));
        assertThrows(IllegalArgumentException.class, () -> loader.loadAnimations(sheet, null));
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * The loader refuses a file that changes only the margin, the spacing or one coordinate of the pivot, the cells
     * keeping their size and their count, and takes the one that changes none of them.
     *
     * @param change The field changed.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "\"margin\": 1", "\"spacing\": 1", "\"pivotX\": 1", "\"pivotY\": 1"
    })
    void testLoadAnimationsRefusedForOneField(String change)
    {
        final String cells = walk("[0]", "0.5", "loop").replace("16", "12");
        final Resources resources = new Resources(provider);
        define(cells);
        final SpriteSheet small = loader.load(new SheetGroup(new ImageCache(resources, new RecordingBackend())), KEY);
        assertEquals(10, small.getColumns() * small.getRows());
        assertEquals(1, loader.loadAnimations(small, KEY).size());

        define(cells.replace("\"cellHeight\": 12,", "\"cellHeight\": 12, " + change + ","));

        assertThrows(IllegalArgumentException.class, () -> loader.loadAnimations(small, KEY));
    }
}
