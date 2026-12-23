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
package com.b3dgs.lionengine.editor.view;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.LevelData;
import com.b3dgs.lionengine.editor.ObjectSprite;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The sprites of the objects of a {@link LevelPreview} (level-format.md, "Level view", ADR-0387): for each object of
 * the level, the sprite the launcher pairs with its object file ({@link EditorRegistry#getObjectSprite}) or with its
 * object kind ({@link LevelData#getSprite(String)}), if any. Each sprite is one {@link SheetContent}: its sheet read
 * from the resources of the level file as the object preview reads it, its animation played from its first frame, and
 * drawn at the position of each object it is paired with.
 *
 * <p>
 * The sprites of the next level are prepared before they replace these ({@link #next(Level)}): a sprite already loaded
 * is kept with its animation, a new one loaded; a sprite that cannot be loaded releases what the preparation loaded and
 * leaves these sprites as they are. The sprites the next level does not use are released by
 * {@link #release(LevelSprites)}.
 * </p>
 */
final class LevelSprites
{
    /** The registry of the editor, which pairs the sprites. */
    private final EditorRegistry registry;
    /** The image cache of the view. */
    private final ImageCache cache;
    /** The resources of the level file, which serve the sheets and their images. */
    private final Resources resources;
    /** The sheets loaded, by sprite. */
    private final Map<ObjectSprite, SheetContent> contents = new HashMap<>();
    /** The sprites loaded, in the order of their first object. */
    private final List<ObjectSprite> loaded = new ArrayList<>();
    /** The sheet of each object of the level, in the order of the level, {@code null} for none. */
    private SheetContent[] byObject = new SheetContent[0];

    /**
     * Creates the sprites of a view, none loaded.
     *
     * @param registry The registry of the editor.
     * @param cache The image cache of the view.
     * @param resources The resources of the level file.
     */
    LevelSprites(EditorRegistry registry, ImageCache cache, Resources resources)
    {
        super();

        this.registry = registry;
        this.cache = cache;
        this.resources = resources;
    }

    /**
     * Prepares the sprites of a level, keeping those of this view the level still uses.
     *
     * @param level The level.
     * @return The sprites of the level.
     * @throws IllegalArgumentException If the sheet of a sprite lacks its animation.
     * @throws com.b3dgs.lionengine.DefinitionException If a sheet file is not valid.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a sheet file or its image is missing or cannot be
     *             read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If the image of a sheet cannot be decoded.
     */
    LevelSprites next(Level level)
    {
        final List<LevelObject> objects = level.getObjects();
        final LevelSprites next = new LevelSprites(registry, cache, resources);
        final int count = objects.size();
        next.byObject = new SheetContent[count];
        boolean prepared = false;
        try
        {
            for (int i = 0; i < count; i++)
            {
                next.byObject[i] = next.take(getSprite(objects.get(i)), this);
            }
            prepared = true;
        }
        finally
        {
            if (!prepared)
            {
                next.release(this);
            }
        }
        return next;
    }

    /**
     * Tells whether an object of the level is drawn with a sprite.
     *
     * @param object The index of the object in the order of the level.
     * @return {@code true} if it has a sprite.
     */
    boolean hasSprite(int object)
    {
        return byObject[object] != null;
    }

    /**
     * Plays one step of the animation of each sprite.
     *
     * @param stepSeconds The step, in seconds of game time.
     */
    void update(double stepSeconds)
    {
        final int count = loaded.size();
        for (int i = 0; i < count; i++)
        {
            contents.get(loaded.get(i)).getSprite().update(stepSeconds);
        }
    }

    /**
     * Draws the sprite of an object, if it has one.
     *
     * @param buffer The buffer of the frame.
     * @param object The index of the object in the order of the level.
     * @param x The horizontal position of the pivot, in pixels of the plane of the frame.
     * @param y The vertical position of the pivot, in pixels of the plane of the frame, Y down.
     */
    void render(CommandBuffer buffer, int object, double x, double y)
    {
        final SheetContent content = byObject[object];
        if (content != null)
        {
            content.renderSprite(buffer, x, y);
        }
    }

    /**
     * Releases the sprites of this view that another one does not hold.
     *
     * @param kept The sprites that replace or keep them, {@code null} to release all.
     */
    void release(LevelSprites kept)
    {
        final int count = loaded.size();
        for (int i = 0; i < count; i++)
        {
            final ObjectSprite sprite = loaded.get(i);
            final SheetContent content = contents.get(sprite);
            if (kept == null || kept.contents.get(sprite) != content)
            {
                content.release(sprite.sheet());
            }
        }
        contents.clear();
        loaded.clear();
    }

    /**
     * Returns the sprite the launcher pairs with an object.
     *
     * @param object The object.
     * @return The sprite of its file or of its kind, {@code null} if none.
     */
    private ObjectSprite getSprite(LevelObject object)
    {
        final ObjectSprite sprite;
        if (object.file() != null)
        {
            sprite = registry.getObjectSprite(object.file());
        }
        else
        {
            sprite = registry.getLevels().getSprite(object.id());
        }
        return sprite;
    }

    /**
     * Takes the sheet of a sprite: the one of these sprites, else of the previous ones, else loaded.
     *
     * @param sprite The sprite, {@code null} for none.
     * @param previous The previous sprites.
     * @return The sheet, {@code null} without a sprite.
     * @throws IllegalArgumentException If the sheet lacks the animation of the sprite.
     */
    private SheetContent take(ObjectSprite sprite, LevelSprites previous)
    {
        SheetContent content = null;
        if (sprite != null)
        {
            content = contents.get(sprite);
            if (content == null)
            {
                content = adopt(sprite, previous);
            }
        }
        return content;
    }

    /**
     * Adds the sheet of a sprite these sprites do not hold yet: the one of the previous sprites, else loaded.
     *
     * @param sprite The sprite.
     * @param previous The previous sprites.
     * @return The sheet.
     * @throws IllegalArgumentException If the sheet lacks the animation of the sprite.
     */
    private SheetContent adopt(ObjectSprite sprite, LevelSprites previous)
    {
        SheetContent content = previous.contents.get(sprite);
        if (content == null)
        {
            content = load(sprite);
        }
        contents.put(sprite, content);
        loaded.add(sprite);
        return content;
    }

    /**
     * Loads the sheet of a sprite and plays its animation from its first frame.
     *
     * @param sprite The sprite.
     * @return The sheet.
     * @throws IllegalArgumentException If the sheet lacks the animation.
     */
    private SheetContent load(ObjectSprite sprite)
    {
        final SheetContent content = new SheetContent(cache, resources, resources, sprite.sheet());
        if (!content.getSheet().hasAnimation(sprite.animation()))
        {
            content.release(sprite.sheet());
            throw new IllegalArgumentException("No animation " + sprite.animation() + " in " + sprite.sheet().path());
        }
        content.play(sprite.animation());
        return content;
    }
}
