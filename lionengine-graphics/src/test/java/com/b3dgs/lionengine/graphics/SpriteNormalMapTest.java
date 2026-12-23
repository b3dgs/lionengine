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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test the normal map of {@link Sprite} and {@link AnimatedSprite}: none by default, written on every entry, the size
 * check, the released image and the absence of allocation (REQ-SPRITE-017, ADR-0209, ADR-0223).
 */
final class SpriteNormalMapTest
{
    /** Key of the hero image: 64 by 32 pixels. */
    private static final ResourceKey HERO = new ResourceKey("sprites/hero.png");
    /** Key of the normal map of the hero: 64 by 32 pixels. */
    private static final ResourceKey HERO_NORMAL = new ResourceKey("sprites/hero-normal.png");
    /** Key of an image of another size: 6 by 4 pixels. */
    private static final ResourceKey SIGN = new ResourceKey("sprites/sign.png");
    /** Id of the hero sheet. */
    private static final ResourceKey HERO_SHEET = new ResourceKey("sheets/hero");
    /** Frames of the allocation measurement. */
    private static final int FRAMES = 1000;
    /** Bytes tolerated for the measurement itself: far below one allocation per call. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** The render backend: texture store and recorder of the presented frames. */
    private RecordingBackend backend;
    /** The image cache. */
    private ImageCache cache;
    /** The command buffer. */
    private CommandBuffer commands;

    /**
     * Creates the cache, the backend and the buffer of each test, with the hero, its normal map and a sign.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(HERO, PngWriter.rgba(64, 32, new int[64 * 32]).write());
        provider.put(HERO_NORMAL, PngWriter.rgba(64, 32, new int[64 * 32]).write());
        provider.put(SIGN, PngWriter.rgba(6, 4, new int[6 * 4]).write());
        backend = new RecordingBackend();
        cache = new ImageCache(new Resources(provider), backend);
        commands = new CommandBuffer(160, 120, 4);
    }

    /**
     * Renders a sprite and returns the command presented.
     *
     * @param sprite The sprite.
     * @return The command of the frame.
     */
    private RecordedCommand present(Sprite sprite)
    {
        commands.clear();
        sprite.render(commands);
        backend.present(commands);
        final List<RecordedCommand> frame = backend.getLastFrame();
        assertEquals(1, frame.size());
        return frame.get(0);
    }

    /**
     * A sprite has no normal map by default and its entry carries none.
     */
    @Test
    void testNoneByDefault()
    {
        final Sprite sprite = new Sprite(cache.load(HERO));

        assertNull(sprite.getNormalMap());
        assertEquals(CommandBuffer.NO_NORMAL_MAP, present(sprite).getNormalMap());
    }

    /**
     * The normal map is written on every entry, whatever the frame, and cleared by {@code null}.
     */
    @Test
    void testWrittenOnEveryEntry()
    {
        final SheetGroup group = new SheetGroup(cache);
        final SpriteSheet sheet = group.add(HERO_SHEET, HERO, new SheetGrid(16, 16));
        final Image normal = cache.load(HERO_NORMAL);
        final Sprite sprite = new Sprite(sheet);

        sprite.setNormalMap(normal);
        sprite.setFrame(5);
        final RecordedCommand first = present(sprite);
        sprite.setFrame(2);
        final RecordedCommand second = present(sprite);

        assertSame(normal, sprite.getNormalMap());
        assertEquals(normal.getTexture(), first.getNormalMap());
        assertEquals(normal.getTexture(), second.getNormalMap());
        assertEquals(16, first.getSourceX());
        assertEquals(16, first.getSourceY());
        sprite.setNormalMap(null);
        assertNull(sprite.getNormalMap());
        assertEquals(CommandBuffer.NO_NORMAL_MAP, present(sprite).getNormalMap());
        group.release();
    }

    /**
     * The size of the normal map is checked against the image the frames are drawn from, a variant included; a
     * refusal changes nothing.
     */
    @Test
    void testSizeMismatch()
    {
        final SheetGroup group = new SheetGroup(cache);
        final SpriteSheet sheet = group.add(HERO_SHEET, HERO, new SheetGrid(16, 16));
        final Image flash = cache.bake(sheet.getImage(), ColorTransform.NONE.withMask(0xFFFFFF, 1.0));
        final Image sign = cache.load(SIGN);
        final Image normal = cache.load(HERO_NORMAL);
        final Sprite sprite = new Sprite(sheet, flash);
        sprite.setNormalMap(normal);

        assertThrows(IllegalArgumentException.class, () -> sprite.setNormalMap(sign));
        assertSame(normal, sprite.getNormalMap());
        assertEquals(normal.getTexture(), present(sprite).getNormalMap());
        group.release();
    }

    /**
     * A normal map that is released is refused when set; once set and released, the sprite adds nothing and throws.
     */
    @Test
    void testReleased()
    {
        final Sprite sprite = new Sprite(cache.load(HERO));
        final Image normal = cache.load(HERO_NORMAL);
        final Image other = cache.load(HERO_NORMAL);
        sprite.setNormalMap(normal);
        other.release();

        normal.release();

        assertThrows(IllegalStateException.class, () -> sprite.setNormalMap(other));
        assertThrows(IllegalStateException.class, () -> sprite.render(commands));
        assertEquals(0, commands.size());
    }

    /**
     * Every frame of the animation of an animated sprite carries the normal map of its sprite.
     */
    @Test
    void testAnimatedSprite()
    {
        final SheetGroup group = new SheetGroup(cache);
        final SpriteSheet sheet = group.add(HERO_SHEET, HERO, new SheetGrid(16, 16));
        final Image normal = cache.load(HERO_NORMAL);
        final Sprite sprite = new Sprite(sheet);
        final AnimatedSprite hero = new AnimatedSprite(sprite);
        hero.play(new Animation(new int[]
        {
            4, 5
        }, 0.25, AnimationLoop.LOOP));

        hero.getSprite().setNormalMap(normal);
        hero.update(0.25);
        commands.clear();
        hero.render(commands);
        backend.present(commands);

        assertSame(normal, sprite.getNormalMap());
        assertEquals(normal.getTexture(), backend.getLastFrame().get(0).getNormalMap());
        assertEquals(16, backend.getLastFrame().get(0).getSourceX());
        final Image sign = cache.load(SIGN);
        assertThrows(IllegalArgumentException.class, () -> sprite.setNormalMap(sign));
        group.release();
    }

    /**
     * Rendering sprites with a normal map allocates nothing in steady state (ADR-0019).
     */
    @Test
    void testSteadyStateAllocatesNothing()
    {
        final Sprite sprite = new Sprite(cache.load(HERO));
        sprite.setNormalMap(cache.load(HERO_NORMAL));
        final long[] checksum = new long[1];
        checksum[0] = frames(sprite);

        final long allocated = AllocationMeasure.steadyState(() -> checksum[0] = frames(sprite),
                                                             ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(checksum[0] > 0L);
    }

    /**
     * Renders a sprite during many frames.
     *
     * @param sprite The sprite.
     * @return A checksum of what was rendered.
     */
    private long frames(Sprite sprite)
    {
        long checksum = 0L;
        final RenderCommand command = new RenderCommand();
        for (int frame = 0; frame < FRAMES; frame++)
        {
            commands.clear();
            sprite.setPosition(frame, frame);
            sprite.render(commands);
            commands.read(0, command);
            checksum += command.getNormalMap();
        }
        return checksum;
    }
}
