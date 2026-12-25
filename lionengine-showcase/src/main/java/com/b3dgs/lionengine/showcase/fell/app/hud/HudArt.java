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
package com.b3dgs.lionengine.showcase.fell.app.hud;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.fell.Side;

/**
 * The pictures of the display, loaded once: the frame of the bars, the arms of the armies, the marks, the board of the
 * clock, and the strips stretched into the bars. They are drawn by {@code src/assets/generate-fell-hud.py}
 * (ADR-0504).
 */
final class HudArt
{
    /** Mark of an attack the endurance allows. */
    static final int BLADE_READY = 0;
    /** Mark of an attack the endurance does not allow. */
    static final int BLADE_DARK = 1;
    /** Mark of an attack that was refused, and of an exhausted soldier. */
    static final int BLADE_REFUSED = 2;
    /** Mark of a round to win. */
    static final int PIP_OPEN = 3;
    /** Mark of a round won by the left army; that of the right one follows. */
    static final int PIP_WON = 4;
    /** Marks of the shield of the left army, from whole to nearly broken; those of the right one follow. */
    static final int SHIELD = 6;
    /** Number of marks of a shield. */
    static final int SHIELD_STATES = 4;
    /** Arrows of a blow landed, by zone. */
    static final int ARROW = SHIELD + 2 * SHIELD_STATES;
    /** Arrows of a blow to strike, by zone. */
    static final int ARROW_NEXT = ARROW + 3;
    /** Height of the strip of the health, in pixels. */
    static final int HEALTH_HEIGHT = 10;
    /** Height of the strip of the endurance, in pixels. */
    static final int ENDURANCE_HEIGHT = 9;

    /** First row of the plain strip. */
    private static final int PLAIN_ROW = 21;
    /** Rows read of the plain strip, inside it. */
    private static final int PLAIN_ROWS = 2;
    /** The frame of the bars. */
    private static final ResourceKey FRAME = new ResourceKey("hud/frame.png");
    /** The board of the clock. */
    private static final ResourceKey PLAQUE = new ResourceKey("hud/plaque.png");
    /** The strips. */
    private static final ResourceKey BARS = new ResourceKey("hud/bars.png");
    /** The arms of the armies. */
    private static final ResourceKey EMBLEMS = new ResourceKey("hud/emblems-sheet.json");
    /** The marks. */
    private static final ResourceKey MARKS = new ResourceKey("hud/marks-sheet.json");

    /** The sheets. */
    private final SheetGroup sheets;
    /** The frame of the bars. */
    private final Image frameImage;
    /** The board of the clock. */
    private final Image plaqueImage;
    /** The strips. */
    private final Image barsImage;
    /** The arms of the armies. */
    private final SpriteSheet emblemSheet;
    /** The marks. */
    private final SpriteSheet markSheet;
    /** {@code true} once released. */
    private boolean released;

    /**
     * Loads the pictures.
     *
     * @param resources The resources of the game.
     * @param textures The texture store of the render backend.
     */
    HudArt(Resources resources, TextureStore textures)
    {
        final ImageCache cache = new ImageCache(resources, textures);
        final SheetLoader loader = new SheetLoader(resources);
        sheets = new SheetGroup(cache);
        emblemSheet = loader.load(sheets, EMBLEMS);
        markSheet = loader.load(sheets, MARKS);
        frameImage = cache.load(FRAME);
        plaqueImage = cache.load(PLAQUE);
        barsImage = cache.load(BARS);
    }

    /**
     * Draws the frame of the bars of a side, the outer end on its edge.
     *
     * @param commands The render commands.
     * @param side The side; the right one is mirrored.
     * @param edge The outer edge, in pixels.
     * @param y The top edge, in pixels.
     * @param layer The layer.
     */
    void drawFrame(CommandBuffer commands, Side side, int edge, int y, int layer)
    {
        frameImage.draw(commands).position((float) edge, (float) y).scale((float) side.getFacing(), 1.0F).layer(layer);
    }

    /**
     * Draws the arms of an army.
     *
     * @param commands The render commands.
     * @param side The side.
     * @param x The left edge, in pixels.
     * @param y The top edge, in pixels.
     * @param layer The layer.
     */
    void drawEmblem(CommandBuffer commands, Side side, int x, int y, int layer)
    {
        emblemSheet.draw(commands, side.ordinal()).position((float) x, (float) y).layer(layer);
    }

    /**
     * Draws the board of the clock.
     *
     * @param commands The render commands.
     * @param center The middle, in pixels.
     * @param layer The layer.
     */
    void drawPlaque(CommandBuffer commands, int center, int layer)
    {
        plaqueImage.draw(commands).position((float) (center - plaqueImage.getWidth() / 2.0), 0.0F).layer(layer);
    }

    /**
     * Draws a mark.
     *
     * @param commands The render commands.
     * @param mark The mark.
     * @param x The left edge, in pixels.
     * @param y The top edge, in pixels.
     * @param layer The layer.
     */
    void drawMark(CommandBuffer commands, int mark, int x, int y, int layer)
    {
        markSheet.draw(commands, mark).position((float) x, (float) y).layer(layer);
    }

    /**
     * Draws a mark that looks at the opponent.
     *
     * @param commands The render commands.
     * @param side The side; the mark of the right one is mirrored.
     * @param mark The mark.
     * @param edge The outer edge of the mark, in pixels.
     * @param y The top edge, in pixels.
     * @param layer The layer.
     */
    void drawMirrored(CommandBuffer commands, Side side, int mark, int edge, int y, int layer)
    {
        markSheet.draw(commands, mark)
                 .position((float) edge, (float) y)
                 .scale((float) side.getFacing(), 1.0F)
                 .layer(layer);
    }

    /**
     * Adds a stretch of the bar of the health, lit from above, to be tinted.
     *
     * @param commands The render commands.
     * @param x The left edge, in pixels.
     * @param y The top edge, in pixels.
     * @param width The width, in pixels.
     * @return The render commands, on what was added.
     */
    CommandBuffer drawHealth(CommandBuffer commands, int x, int y, int width)
    {
        return stretch(commands, 0, HEALTH_HEIGHT, x, y, width, HEALTH_HEIGHT);
    }

    /**
     * Adds a stretch of the bar of the endurance, lit from above, to be tinted.
     *
     * @param commands The render commands.
     * @param x The left edge, in pixels.
     * @param y The top edge, in pixels.
     * @param width The width, in pixels.
     * @return The render commands, on what was added.
     */
    CommandBuffer drawEndurance(CommandBuffer commands, int x, int y, int width)
    {
        return stretch(commands, HEALTH_HEIGHT, ENDURANCE_HEIGHT, x, y, width, ENDURANCE_HEIGHT);
    }

    /**
     * Adds a plain rectangle, white, to be tinted.
     *
     * @param commands The render commands.
     * @param x The left edge, in pixels.
     * @param y The top edge, in pixels.
     * @param width The width, in pixels.
     * @param height The height, in pixels.
     * @return The render commands, on what was added.
     */
    CommandBuffer drawPlain(CommandBuffer commands, int x, int y, int width, int height)
    {
        return stretch(commands, PLAIN_ROW, PLAIN_ROWS, x, y, width, height);
    }

    /**
     * Adds rows of the strips, stretched.
     *
     * @param commands The render commands.
     * @param row The first row.
     * @param rows The number of rows.
     * @param x The left edge, in pixels.
     * @param y The top edge, in pixels.
     * @param width The width, in pixels.
     * @param height The height, in pixels.
     * @return The render commands, on what was added.
     */
    private CommandBuffer stretch(CommandBuffer commands, int row, int rows, int x, int y, int width, int height)
    {
        return barsImage.draw(commands, 0, row, barsImage.getWidth(), rows)
                   .position((float) x, (float) y)
                   .scale((float) (width / (double) barsImage.getWidth()), (float) (height / (double) rows));
    }

    /**
     * Releases the pictures; calling it again does nothing.
     */
    void release()
    {
        if (!released)
        {
            released = true;
            sheets.release();
            frameImage.release();
            plaqueImage.release();
            barsImage.release();
        }
    }
}
