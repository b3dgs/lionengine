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
package com.b3dgs.lionengine.showcase.hollow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageAtlas;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.hollow.Bag;
import com.b3dgs.lionengine.showcase.hollow.Kind;
import com.b3dgs.lionengine.showcase.hollow.Phase;
import com.b3dgs.lionengine.showcase.hollow.Tuning;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the images of the game packed into shared pages when it is created (REQ-ATLAS-001, REQ-ATLAS-002,
 * ADR-0228): every image it loads in one page, every entry drawn from the page read inside its image, and the texture
 * changes of a frame counted on the recording backend in presentation order, the batches of the OpenGL renderer.
 */
final class PackedImagesTest
{
    /** One frame at 60 frames per second, in nanoseconds. */
    private static final long FRAME = 16_666_667L;
    /** Frames per second. */
    private static final int SECOND = 60;
    /** Seed of the hunts. */
    private static final long SEED = 4L;
    /** A display mode of the monitor. */
    private static final DisplayMode MODE = new DisplayMode(1920, 1080, 60, 32);
    /** The images the game loads, all packed. */
    private static final int PACKED = 52;
    /** The images cached beside them: the knight, the brute and the letters of the messages. */
    private static final int UNPACKED = 3;
    /**
     * Texture changes of the first frame of the hunt when every image had a texture of its own, measured before the
     * images were packed ({@code docs/features/texture-atlas.md}).
     */
    private static final int CHANGES_BEFORE = 57;
    /**
     * Texture changes of the same frame packed: the page, and the knight and the brute, baked with textures of their
     * own, each drawn twice between sprites of the page.
     */
    private static final int CHANGES_PACKED = 9;

    /**
     * Counts the texture changes of a frame in presentation order, as {@code AtlasExample.countTextureChanges} counts
     * them on a command buffer: the batches of the OpenGL renderer, which also cuts a batch at a change of blend mode.
     *
     * @param frame The commands of the frame, in presentation order.
     * @return The texture changes, the first texture included.
     */
    private static int countTextureChanges(List<RecordedCommand> frame)
    {
        int changes = 0;
        int texture = 0;
        for (int rank = 0; rank < frame.size(); rank++)
        {
            final int entry = frame.get(rank).getTexture();
            if (rank == 0 || entry != texture)
            {
                texture = entry;
                changes++;
            }
        }
        return changes;
    }

    /** The time of the clock, in nanoseconds. */
    private final long[] now = new long[1];
    /** The platform. */
    private HeadlessPlatform platform;
    /** The renderer. */
    private RecordingBackend renderer;
    /** The game. */
    private Game game;

    /**
     * Creates the test.
     */
    PackedImagesTest()
    {
        super();
    }

    /**
     * Creates and starts the game on the menu.
     */
    @BeforeEach
    void start()
    {
        renderer = new RecordingBackend(OutputFilter.CRT);
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        new Log().getSink());
        platform.setDisplayModes(List.of(MODE));
        platform.attach(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()),
                           Assets.createResources(),
                           SEED);
        game.start();
        frames(2);
    }

    /**
     * Closes the game.
     */
    @AfterEach
    void close()
    {
        game.close();
    }

    /**
     * Runs frames.
     *
     * @param count The frames.
     */
    private void frames(int count)
    {
        for (int i = 0; i < count; i++)
        {
            now[0] += FRAME;
            platform.iterate();
        }
    }

    /**
     * Presses and releases a key, one frame each.
     *
     * @param code The key.
     */
    private void tap(int code)
    {
        game.getInput().press(code);
        frames(1);
        game.getInput().release(code);
        frames(1);
    }

    /**
     * Starts a hunt and runs it to its first frame of play.
     */
    private void hunt()
    {
        tap(Key.ENTER);
        frames((int) (Tuning.READY_TIME * SECOND) + 2);
        final PlayScene scene = assertInstanceOf(PlayScene.class, game.getScenes().getActive());
        assertEquals(Phase.HUNTING, scene.getStage().getPhase());
    }

    /**
     * Checks that every entry of a frame drawn from the page reads inside one packed image, so that every drawer of
     * the game took the place of its image in the page, and counts the entries drawn from the white pixel of the
     * particles.
     *
     * @param frame The commands of the frame.
     * @return The entries of one pixel read from the white image: the particles.
     */
    private int assertInsideImages(List<RecordedCommand> frame)
    {
        final ImageAtlas atlas = game.getAssets().getAtlas();
        final List<ResourceKey> keys = Assets.listPacked();
        final Image white = game.getAssets().getWhite();
        int specks = 0;
        for (final RecordedCommand command : frame)
        {
            if (command.getTexture() == white.getTexture())
            {
                Image read = null;
                for (int i = 0; i < keys.size() && read == null; i++)
                {
                    final Image image = atlas.get(keys.get(i));
                    read = isInside(command, image) ? image : null;
                }
                final int x = command.getSourceX();
                final int y = command.getSourceY();
                assertNotNull(read, () -> "Outside the images: " + x + ", " + y);
                final boolean speck = command.getSourceWidth() == 1 && command.getSourceHeight() == 1;
                specks += speck && isInside(command, white) ? 1 : 0;
            }
        }
        return specks;
    }

    /**
     * Tells whether the source rectangle of an entry lies inside an image, in the texture of the image.
     *
     * @param command The entry.
     * @param image The image.
     * @return {@code true} if the entry reads the image only.
     */
    private static boolean isInside(RecordedCommand command, Image image)
    {
        final int left = command.getSourceX() - image.getTextureX();
        final int top = command.getSourceY() - image.getTextureY();
        final boolean across = left >= 0 && left + command.getSourceWidth() <= image.getWidth();
        return across && top >= 0 && top + command.getSourceHeight() <= image.getHeight();
    }

    /**
     * Every image the game loads is packed into one page of 2048 pixels before the sheets, the font, the tiles and the
     * panels acquire it; only the knight and the brute, baked from packed images, and the letters drawn from the TrueType
     * font have textures of their own.
     */
    @Test
    void testPacked()
    {
        final Assets assets = game.getAssets();
        final ImageAtlas atlas = assets.getAtlas();
        final int page = assets.getWhite().getTexture();

        assertEquals(1, atlas.getPageCount());
        assertEquals(PACKED, atlas.size());
        assertEquals(PACKED, Assets.listPacked().size());
        assertEquals(PACKED + UNPACKED, assets.getCache().size());
        for (final ResourceKey key : Assets.listPacked())
        {
            assertTrue(atlas.isPacked(key), key::path);
            assertEquals(page, atlas.get(key).getTexture(), key::path);
        }
        assertEquals(page, assets.getSoldier().getImage().getTexture());
        assertEquals(page, assets.getSpeck().getImage().getTexture());
        assertEquals(page, assets.getFont().getSheet().getImage().getTexture());
        assertEquals(page, assets.getLevel().getThings().getTileset().getSheet().getImage().getTexture());
        assertEquals(page, assets.getWorn(Bag.RUSTY_SWORD).getTexture());
        assertNotEquals(page, assets.getMonsterImage(Kind.KNIGHT).getTexture());
        assertNotEquals(page, assets.getMonsterImage(Kind.BRUTE).getTexture());
    }

    /**
     * The menu is drawn from one texture; the first frame of a hunt changes texture 9 times instead of 57, only for
     * the baked monsters; every entry drawn from the page, the particles included, reads inside its image.
     */
    @Test
    void testTextureChanges()
    {
        assertEquals(1, countTextureChanges(renderer.getLastFrame()));
        assertInsideImages(renderer.getLastFrame());

        hunt();
        final List<RecordedCommand> frame = renderer.getLastFrame();
        final int changes = countTextureChanges(frame);

        assertEquals(CHANGES_PACKED, changes);
        assertTrue(changes < CHANGES_BEFORE);
        assertTrue(assertInsideImages(frame) > 0);
    }

    /**
     * With the backpack open, the panels, the items and their texts are drawn from the page too.
     */
    @Test
    void testBackpack()
    {
        hunt();
        final int closed = renderer.getLastFrame().size();
        tap(Key.I);

        final List<RecordedCommand> frame = renderer.getLastFrame();
        assertTrue(frame.size() > closed);
        assertEquals(CHANGES_PACKED, countTextureChanges(frame));
        assertInsideImages(frame);
    }
}
