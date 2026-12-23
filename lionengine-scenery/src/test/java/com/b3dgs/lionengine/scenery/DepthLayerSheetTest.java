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

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.graphics.AnimatedSprite;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetFrame;
import com.b3dgs.lionengine.graphics.SheetFrames;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link DepthLayer} drawing the sprites of sheets: the source rectangle of the frame shown and read at each
 * rendering, the trimmed frames of a frame sheet with their pivot and their place computed from the full frame, the
 * empty frame, the normal map, sprites shared or not, and an animated sprite (REQ-DEPTH-002, ADR-0237, ADR-0250).
 *
 * <p>
 * The frame is 320 by 180 pixels and the view 20 meters wide: 16 pixels per meter at the reference depth of 20 m,
 * vanishing point {@code (160, 90)}, camera at the origin. An object at {@code z = 20} has a depth scale of exactly
 * {@code 1} and one at {@code z = 10} of exactly {@code 2}: {@code toScreenX(x, z) = 160 + x * scale * 16} and
 * {@code toScreenY(y, z) = 90 - y * scale * 16}. The image is 64 by 32 pixels. The grid sheet has cells of 16 by 16
 * pixels, so 4 columns and 2 rows, the cell {@code n} at {@code (16 * (n % 4), 16 * (n / 4))}, pivot at the center
 * {@code (8, 8)}. The frame sheet has a frame size of 16 by 24 pixels with a full frame, a trimmed one and an empty
 * one, and its pivot at {@code (6, 20)}.
 * </p>
 */
final class DepthLayerSheetTest
{
    /** Key of the image: 64 by 32 pixels. */
    private static final ResourceKey IMAGE = new ResourceKey("sprites/hero.png");
    /** Key of the normal map: 64 by 32 pixels. */
    private static final ResourceKey NORMAL = new ResourceKey("sprites/hero-normal.png");
    /** Id of the grid sheet. */
    private static final ResourceKey GRID = new ResourceKey("sheets/grid");
    /** Id of the frame sheet. */
    private static final ResourceKey FRAME_SHEET = new ResourceKey("sheets/frames");
    /** Width of the frame. */
    private static final int WIDTH = 320;
    /** Height of the frame. */
    private static final int HEIGHT = 180;
    /** Step of the animation, in seconds, exact in binary. */
    private static final double STEP = 0.25;
    /** The walk: the cells of the second row, looping. */
    private static final Animation WALK = new Animation(new int[]
    {
        4, 5, 6, 7
    }, STEP, AnimationLoop.LOOP);
    /** The frames: a full one, a trimmed one at (20, 4) of 6 by 10 offset by (3, 5), an empty one. */
    private static final SheetFrames FRAMES = new SheetFrames(16, 24, List.of(new SheetFrame(0, 0, 16, 24),
                                                                              new SheetFrame(20, 4, 6, 10, 3, 5),
                                                                              new SheetFrame(0, 0, 0, 0)));

    /** The group of the sheets. */
    private SheetGroup group;
    /** The normal map. */
    private Image normal;
    /** The grid sheet. */
    private SpriteSheet grid;
    /** The frame sheet. */
    private SpriteSheet frames;
    /** The projection. */
    private Projection projection;
    /** The layer. */
    private DepthLayer layer;
    /** The commands. */
    private CommandBuffer commands;

    /**
     * Creates the test.
     */
    DepthLayerSheetTest()
    {
        super();
    }

    /**
     * Loads the sheets and the normal map and creates the projection, the layer and the commands.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(64, 32, new int[64 * 32]).write());
        provider.put(NORMAL, PngWriter.rgba(64, 32, new int[64 * 32]).write());
        final ImageCache cache = new ImageCache(new Resources(provider), new RecordingBackend());
        group = new SheetGroup(cache);
        grid = group.add(GRID, IMAGE, new SheetGrid(16, 16));
        frames = group.add(FRAME_SHEET, IMAGE, FRAMES, 6.0, 20.0);
        normal = cache.load(NORMAL);
        projection = new Projection(WIDTH, HEIGHT, 20.0);
        layer = new DepthLayer(projection, 4);
        commands = new CommandBuffer(WIDTH, HEIGHT, 4);
    }

    /**
     * Releases the sheets and the normal map.
     */
    @AfterEach
    void release()
    {
        normal.release();
        group.release();
    }

    /**
     * Draws the layer into cleared commands.
     *
     * @return The number of commands written.
     */
    private int render()
    {
        commands.clear();
        layer.render(commands);
        assertEquals(commands.size(), layer.getDrawn());
        return commands.size();
    }

    /**
     * Checks the source rectangle of a command of the grid sheet.
     *
     * @param entry The command.
     * @param cell The cell the command must show.
     */
    private void assertCell(int entry, int cell)
    {
        final RenderCommand command = new RenderCommand();
        commands.readEntry(entry, command);
        assertEquals(16 * (cell % 4), command.getSourceX());
        assertEquals(16 * (cell / 4), command.getSourceY());
        assertEquals(16, command.getSourceWidth());
        assertEquals(16, command.getSourceHeight());
    }

    /**
     * The command has the source rectangle of the frame of the sprite, and a change of frame between two renderings
     * changes it, the sprite being read at each rendering. The default anchor is the bottom center {@code (8, 16)}
     * and the pivot {@code (8, 8)}: at {@code z = 20} the pivot is drawn 8 pixels above the projected point
     * {@code (160, 90)}. Cell 1 is at {@code (16, 0)}, cell 6 at {@code (32, 16)}.
     */
    @Test
    void testGridFrameReadAtRendering()
    {
        final Sprite sprite = new Sprite(grid);
        sprite.setFrame(1);
        layer.add(sprite, 0.0, 0.0, 20.0);

        assertEquals(1, render());
        assertCell(0, 1);
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(16, command.getSourceX());
        assertEquals(0, command.getSourceY());
        assertEquals(160.0F, command.getX());
        assertEquals(90.0F - 8.0F, command.getY());
        assertEquals(8.0F, command.getPivotX());
        assertEquals(8.0F, command.getPivotY());

        sprite.setFrame(6);

        assertEquals(1, render());
        assertCell(0, 6);
        commands.readEntry(0, command);
        assertEquals(32, command.getSourceX());
        assertEquals(16, command.getSourceY());
        assertEquals(160.0F, command.getX());
        assertEquals(90.0F - 8.0F, command.getY());
    }

    /**
     * A trimmed frame has its trimmed source rectangle and the pivot minus the trim offset, here
     * {@code (6 - 3, 20 - 5) = (3, 15)}, while the place and the scale come from the full frame of 16 by 24 pixels:
     * the anchor {@code A = (0.5 * 16, 1.0 * 24) = (8, 24)} and the pivot {@code (6, 20)} give
     * {@code A - pivot = (2, 4)}, and the position is {@code P' - S * (A - pivot)}.
     *
     * <ul>
     * <li>{@code z = 20}, object at {@code (0, 0)}: {@code P' = (160, 90)}, {@code S = 1}, position
     * {@code (158, 86)};</li>
     * <li>the same mirrored, {@code S = (-1, 1)}: {@code (160 + 2, 86) = (162, 86)};</li>
     * <li>{@code z = 10}, object at {@code (1, 0.5)}: {@code S = 2} and
     * {@code P' = (160 + 1 * 2 * 16, 90 - 0.5 * 2 * 16) = (192, 74)}, position {@code (192 - 4, 74 - 8) = (188, 66)};
     * </li>
     * <li>the same mirrored, {@code S = (-2, 2)}: {@code (192 + 4, 66) = (196, 66)}.</li>
     * </ul>
     *
     * @param z The depth.
     * @param x The horizontal world position.
     * @param y The vertical world position.
     * @param mirror The horizontal scale of the object.
     * @param expectedX The expected horizontal position of the command.
     * @param expectedY The expected vertical position of the command.
     * @param expectedScale The expected horizontal scale of the command.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "20.0, 0.0, 0.0, 1.0, 158.0, 86.0, 1.0", "20.0, 0.0, 0.0, -1.0, 162.0, 86.0, -1.0",
        "10.0, 1.0, 0.5, 1.0, 188.0, 66.0, 2.0", "10.0, 1.0, 0.5, -1.0, 196.0, 66.0, -2.0"
    })
    void testTrimmedFrame(double z, double x, double y, double mirror, float expectedX, float expectedY,
                          float expectedScale)
    {
        final Sprite sprite = new Sprite(frames);
        sprite.setFrame(1);
        final int handle = layer.add(sprite, x, y, z);
        layer.setScale(handle, mirror, 1.0);

        assertEquals(1, render());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(20, command.getSourceX());
        assertEquals(4, command.getSourceY());
        assertEquals(6, command.getSourceWidth());
        assertEquals(10, command.getSourceHeight());
        assertEquals(3.0F, command.getPivotX());
        assertEquals(15.0F, command.getPivotY());
        assertEquals(expectedX, command.getX());
        assertEquals(expectedY, command.getY());
        assertEquals(expectedScale, command.getScaleX());
        assertEquals(Math.abs(expectedScale), command.getScaleY());
    }

    /**
     * A full frame of the frame sheet is placed by the same rule, with its whole rectangle and the pivot
     * {@code (6, 20)} unchanged: at {@code z = 20} the position is {@code (160 - 2, 90 - 4)}.
     */
    @Test
    void testFullFrameOfFrameSheet()
    {
        layer.add(new Sprite(frames), 0.0, 0.0, 20.0);

        assertEquals(1, render());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(0, command.getSourceX());
        assertEquals(0, command.getSourceY());
        assertEquals(16, command.getSourceWidth());
        assertEquals(24, command.getSourceHeight());
        assertEquals(6.0F, command.getPivotX());
        assertEquals(20.0F, command.getPivotY());
        assertEquals(158.0F, command.getX());
        assertEquals(86.0F, command.getY());
    }

    /**
     * An empty frame writes no command and is not counted as drawn; the objects around it in the draw order, the
     * farther full frame and the nearer trimmed one, are still drawn, and the empty one is drawn once it shows a
     * full frame.
     */
    @Test
    void testEmptyFrame()
    {
        final Sprite full = new Sprite(frames);
        final Sprite empty = new Sprite(frames);
        empty.setFrame(2);
        final Sprite trimmed = new Sprite(frames);
        trimmed.setFrame(1);
        layer.add(full, -1.0, 0.0, 30.0);
        layer.add(empty, 0.0, 0.0, 20.0);
        layer.add(trimmed, 1.0, 0.0, 10.0);

        assertEquals(2, render());
        assertEquals(3, layer.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(16, command.getSourceWidth());
        commands.readEntry(1, command);
        assertEquals(6, command.getSourceWidth());

        empty.setFrame(0);

        assertEquals(3, render());
    }

    /**
     * The command keeps the normal map texture the sprite writes; a sprite without one writes none.
     */
    @Test
    void testNormalMap()
    {
        final Sprite lit = new Sprite(grid);
        lit.setNormalMap(normal);
        lit.setFrame(3);
        final Sprite plain = new Sprite(grid);
        layer.add(lit, -1.0, 0.0, 20.0);
        layer.add(plain, 1.0, 0.0, 20.0);

        assertEquals(2, render());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(normal.getTexture(), command.getNormalMap());
        assertCell(0, 3);
        commands.readEntry(1, command);
        assertEquals(CommandBuffer.NO_NORMAL_MAP, command.getNormalMap());
        assertCell(1, 0);
    }

    /**
     * Two objects sharing one sprite on its frame 5 and a third with its own sprite on the frame 2 write three
     * commands with their rectangles: cell 5 is at {@code (16, 16)}, cell 2 at {@code (32, 0)}. At {@code z = 20}
     * the objects at {@code -1}, {@code 1} and {@code 3} meters are at {@code 160 - 16 = 144}, {@code 176} and
     * {@code 208} pixels, the pivot being at the horizontal center of the anchor. Moving the shared sprite to the cell
     * 0 changes both of its objects and not the third.
     */
    @Test
    void testSharedAndOwnSprites()
    {
        final Sprite shared = new Sprite(grid);
        shared.setFrame(5);
        final Sprite own = new Sprite(grid);
        own.setFrame(2);
        layer.add(shared, -1.0, 0.0, 20.0);
        layer.add(shared, 1.0, 0.0, 20.0);
        layer.add(own, 3.0, 0.0, 20.0);

        assertEquals(3, render());
        assertCell(0, 5);
        assertCell(1, 5);
        assertCell(2, 2);
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(144.0F, command.getX());
        commands.readEntry(1, command);
        assertEquals(176.0F, command.getX());
        commands.readEntry(2, command);
        assertEquals(208.0F, command.getX());
        commands.readEntry(0, command);
        assertEquals(16, command.getSourceX());
        commands.readEntry(1, command);
        assertEquals(16, command.getSourceY());
        commands.readEntry(2, command);
        assertEquals(32, command.getSourceX());
        assertEquals(0, command.getSourceY());

        shared.setFrame(0);

        assertEquals(3, render());
        assertCell(0, 0);
        assertCell(1, 0);
        assertCell(2, 2);
    }

    /**
     * The sprite of an animated sprite is read at each rendering: the walk starts at the cell 4, at {@code (0, 16)},
     * one step later shows the cell 5, at {@code (16, 16)}, then the cell 7, at {@code (48, 16)}, two steps on.
     */
    @Test
    void testAnimatedSprite()
    {
        final AnimatedSprite hero = new AnimatedSprite(grid);
        hero.play(WALK);
        layer.add(hero.getSprite(), 0.0, 0.0, 20.0);

        assertEquals(1, render());
        assertCell(0, 4);
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(0, command.getSourceX());
        assertEquals(16, command.getSourceY());

        hero.update(STEP);

        assertEquals(1, render());
        assertCell(0, 5);
        commands.readEntry(0, command);
        assertEquals(16, command.getSourceX());

        hero.update(2 * STEP);

        assertEquals(1, render());
        assertCell(0, 7);
        commands.readEntry(0, command);
        assertEquals(48, command.getSourceX());
    }
}
