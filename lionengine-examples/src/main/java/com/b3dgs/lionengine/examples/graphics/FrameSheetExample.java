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
package com.b3dgs.lionengine.examples.graphics;

import java.util.List;

import com.b3dgs.lionengine.examples.DrawnEntries;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetFrame;
import com.b3dgs.lionengine.graphics.SheetFrames;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Describes the frames of an image exported trimmed, adds them to a sheet group as a frame sheet and draws each frame
 * with a sprite (REQ-ATLAS-003, ADR-0237).
 *
 * <p>
 * A packing tool or an editor such as Aseprite exports each frame cut to its visible pixels, anywhere in the image,
 * with its offset inside a frame size common to the animation. {@link SheetFrames} lists those rectangles in cell
 * order and {@link SheetGroup#add(ResourceKey, ResourceKey, SheetFrames)} makes the sheet; sprites, animated sprites
 * and particles then draw it as a grid sheet of the untrimmed frames: each entry reads only the rectangle of its frame,
 * drawn at its offset under the pivot of the full frame, so scaling, rotating and flipping keep the picture. An empty
 * frame (a size of {@code 0}) adds no entry. Tile maps and grid fonts refuse a frame sheet.
 * </p>
 *
 * @since 11.0.0
 */
public final class FrameSheetExample
{
    /** Key of the image of the explosion, exported trimmed, in the game data. */
    public static final ResourceKey IMAGE = new ResourceKey("sprites/explosion.png");
    /** Width of the image, in pixels. */
    public static final int IMAGE_WIDTH = 48;
    /** Height of the image, in pixels. */
    public static final int IMAGE_HEIGHT = 28;
    /** Side of a full frame, in pixels. */
    public static final int FRAME = 32;
    /** The frames of the explosion, each trimmed to its visible pixels: a spark, a burst, a blast, then nothing. */
    public static final SheetFrames FRAMES = new SheetFrames(FRAME,
                                                             FRAME,
                                                             List.of(new SheetFrame(32, 14, 6, 6, 13, 13),
                                                                     new SheetFrame(32, 0, 14, 12, 9, 10),
                                                                     new SheetFrame(0, 0, 30, 28, 1, 2),
                                                                     new SheetFrame(0, 0, 0, 0)));
    /** Id of the sheet. */
    private static final ResourceKey SHEET = new ResourceKey("sheets/explosion");
    /** Width of the frame, in pixels. */
    private static final int WIDTH = 320;
    /** Height of the frame, in pixels. */
    private static final int HEIGHT = 180;

    /**
     * Private constructor.
     */
    private FrameSheetExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Adds the frame sheet, draws each of its frames doubled at the center of the screen, then releases it.
     *
     * @param cache The image cache of the game, whose resources hold the {@link #IMAGE}.
     * @return The frames, the entries added and the pixels they read.
     */
    public static Result run(ImageCache cache)
    {
        final SheetGroup group = new SheetGroup(cache);
        final Sprite sprite = new Sprite(group.add(SHEET, IMAGE, FRAMES));
        sprite.setScale(2.0, 2.0);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        int entries = 0;
        long pixels = 0L;
        for (int frame = 0; frame < sprite.getFrameCount(); frame++)
        {
            commands.clear();
            sprite.setFrame(frame);
            sprite.render(commands, WIDTH / 2.0, HEIGHT / 2.0);
            for (int entry = 0; entry < commands.size(); entry++)
            {
                entries++;
                final RenderCommand command = DrawnEntries.added(commands, entry);
                pixels += (long) command.getSourceWidth() * command.getSourceHeight();
            }
        }
        final int frames = sprite.getFrameCount();
        group.release();
        return new Result(frames, entries, pixels, (long) FRAME * FRAME * frames);
    }

    /**
     * Result of the example.
     *
     * @param frames The frames of the sheet.
     * @param entries The entries added: one per frame but the empty one.
     * @param pixelsRead The pixels the entries read: the trimmed rectangles.
     * @param pixelsFull The pixels of the untrimmed frames.
     * @since 11.0.0
     */
    public record Result(int frames, int entries, long pixelsRead, long pixelsFull)
    {
        // Value type of the example.
    }
}
