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
package com.b3dgs.lionengine.editor.swing;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.editor.ObjectSprite;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The sprite sheets the pen of the drawings of the game draws frames of (ADR-0450): each sheet read once with the
 * resources of the level shown ({@link PenSheet}), kept while they are the same and read again once they change (a
 * change of the level). A sheet that cannot be read, an animation the sheet lacks or a frame outside the animation
 * draws nothing and is logged as a warning, once per message for the life of the view; the drawing goes on. Thread: the
 * Swing event thread.
 */
final class PenSprites
{
    /** The message of a sheet that cannot be read. */
    static final String NO_SHEET = "Sheet of a level drawing not read: ";
    /** The message of an animation the sheet lacks. */
    static final String NO_ANIMATION = "No animation of a level drawing in the sheet: ";
    /** The message of a frame outside its animation. */
    static final String NO_FRAME = "No frame of a level drawing in the animation: ";
    /** The message of a tileset that cannot be read. */
    static final String NO_TILES = "Tileset of a level drawing not read: ";
    /** The message of a tile the tileset lacks. */
    static final String NO_TILE = "No tile of a level drawing in the tileset: ";
    /** The separator of the parts of a message. */
    private static final String SEPARATOR = ": ";

    /** The sheets read, by key. */
    private final Map<ResourceKey, PenSheet> sheets = new HashMap<>();
    /** The tilesets read, by key. */
    private final Map<ResourceKey, PenTiles> tilesets = new HashMap<>();
    /** The keys of the sheets and tilesets that cannot be read with the resources. */
    private final Set<ResourceKey> refused = new HashSet<>();
    /** The messages already logged. */
    private final Set<String> logged = new HashSet<>();
    /** The log of the messages. */
    private final Log log;
    /** The resources the sheets are read with, {@code null} before the first paint. */
    private Resources resources;

    /**
     * Creates the sheets of a view, none read.
     *
     * @param log The log of the sheets, animations and frames not found.
     */
    PenSprites(Log log)
    {
        super();

        this.log = log;
    }

    /**
     * Gives the resources of the level shown: the sheets are read again when they change.
     *
     * @param given The resources of the level shown.
     */
    void setResources(Resources given)
    {
        if (given != resources)
        {
            resources = given;
            sheets.clear();
            tilesets.clear();
            refused.clear();
        }
    }

    /**
     * Returns the number of sheets read with the resources.
     *
     * @return The number of sheets kept.
     */
    int getCount()
    {
        return sheets.size();
    }

    /**
     * Returns a sheet: the one read, else read now.
     *
     * @param key The key of the sheet file.
     * @return The sheet, {@code null} if it cannot be read (logged once).
     */
    PenSheet getSheet(ResourceKey key)
    {
        PenSheet sheet = sheets.get(key);
        if (sheet == null && !refused.contains(key))
        {
            try
            {
                sheet = PenSheet.read(resources, key);
                sheets.put(key, sheet);
            }
            catch (final DefinitionException | ResourceException | ImageDecodingException exception)
            {
                refuse(NO_SHEET, key, exception);
            }
        }
        return sheet;
    }

    /**
     * Returns the tiles of a tileset that hold a tile: those read, else read now.
     *
     * @param key The key of the tileset file.
     * @param tile The tile wanted.
     * @return The tiles, {@code null} if they cannot be read or lack the tile (logged once).
     */
    PenTiles getTiles(ResourceKey key, int tile)
    {
        PenTiles tiles = tilesets.get(key);
        if (tiles == null && !refused.contains(key))
        {
            try
            {
                tiles = PenTiles.read(resources, key);
                tilesets.put(key, tiles);
            }
            catch (final DefinitionException | ResourceException | ImageDecodingException exception)
            {
                refuse(NO_TILES, key, exception);
            }
        }
        if (tiles != null && (tile < 0 || tile >= tiles.count()))
        {
            warn(NO_TILE + key.path() + SEPARATOR + tile);
            tiles = null;
        }
        return tiles;
    }

    /**
     * Refuses a file that cannot be read, logged once.
     *
     * @param message The start of the message.
     * @param key The key of the file.
     * @param exception What refused it.
     */
    private void refuse(String message, ResourceKey key, RuntimeException exception)
    {
        refused.add(key);
        final String text = message + key.path() + SEPARATOR + exception.getMessage();
        if (logged.add(text))
        {
            log.log(LogLevel.WARNING, text, exception);
        }
    }

    /**
     * Returns the cell of a frame of an animation.
     *
     * @param read The sheet read for the sprite.
     * @param sprite The sheet and its animation.
     * @param frame The index of the frame in the animation.
     * @return The cell, {@code -1} if the sheet lacks the animation or the animation the frame (logged once).
     */
    int getCell(PenSheet read, ObjectSprite sprite, int frame)
    {
        final SpriteSheet sheet = read.getSheet();
        int cell = -1;
        if (!sheet.hasAnimation(sprite.animation()))
        {
            warn(NO_ANIMATION + sprite.sheet().path() + SEPARATOR + sprite.animation());
        }
        else
        {
            final Animation animation = sheet.getAnimation(sprite.animation());
            if (frame < 0 || frame >= animation.getFrameCount())
            {
                warn(NO_FRAME + sprite.sheet().path() + SEPARATOR + sprite.animation() + SEPARATOR + frame);
            }
            else
            {
                cell = animation.getFrame(frame);
            }
        }
        return cell;
    }

    /**
     * Logs a warning once.
     *
     * @param message The message.
     */
    private void warn(String message)
    {
        if (logged.add(message))
        {
            log.log(LogLevel.WARNING, message);
        }
    }
}
