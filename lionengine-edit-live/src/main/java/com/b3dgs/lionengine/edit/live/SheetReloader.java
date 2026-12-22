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
package com.b3dgs.lionengine.edit.live;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.graphics.AnimatedSprite;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The live reloader of the sprite sheet files ({@value SheetLoader#FORMAT}): gives the sprites built from a changed
 * sheet file its new animations (ADR-0335 decision 2, ADR-0349, REQ-EDIT-004).
 *
 * <p>
 * The game tells which sheet was loaded from which file and which animated sprites draw from it
 * ({@link #add(ResourceKey, SpriteSheet, AnimatedSprite)}), and forgets what it closes
 * ({@link #remove(ResourceKey, AnimatedSprite)}). When the document of such a file changed,
 * {@link #reload(EditDocument)} reads its animations again with {@link SheetLoader#loadAnimations}, through resources
 * that serve the bytes of the document under its key, checked against the sheet, gives them to the sheet
 * ({@link SpriteSheet#setAnimations(Map)}), then replaces, in each sprite that plays an animation of the sheet, that
 * animation by the one of the same name in the new file ({@link AnimatedSprite#replace(Animation)}): the new frames
 * and durations apply from the next update, the state, the frame index and the time spent kept, no animation
 * restarted. A sprite that plays an animation not of the sheet, or none yet, is left alone.
 * </p>
 *
 * <p>
 * The cells never change: a file that describes other cells than the sheet (cell size, columns, rows, margin, spacing,
 * pivot), a frame outside them, or without the animation a sprite plays, is refused for all, none changed; the image
 * named by the file is not read again. One sheet per file key. The sheets and sprites stay the game's: never closed
 * here.
 * </p>
 *
 * <p>
 * Runtime thread only, with the {@link LiveEditor} it is registered on; a reload allocates (the file read again), at
 * the rate of the changes, never at the updates.
 * </p>
 *
 * @since 11.0.0
 */
public final class SheetReloader implements LiveReloader
{
    /** The resources of the game. */
    private final Resources resources;
    /** The sheets, by the key of their file. */
    private final Map<ResourceKey, SpriteSheet> sheets = new HashMap<>();
    /** The sprites, by the key of the file of their sheet. */
    private final ReloadTargets<AnimatedSprite> sprites = new ReloadTargets<>("Sprite");

    /**
     * Creates a reloader with no sheet.
     *
     * @param resources The resources of the game, which serve the sheet files (never {@code null}).
     * @throws IllegalArgumentException If {@code resources} is {@code null}.
     */
    public SheetReloader(Resources resources)
    {
        if (resources == null)
        {
            throw new IllegalArgumentException("Resources must not be null");
        }
        this.resources = resources;
    }

    /**
     * Tells the reloader that an animated sprite draws from a sheet loaded from a file.
     *
     * @param key The key of the sheet file (never {@code null}).
     * @param sheet The sheet loaded from it, a grid sheet (never {@code null}); the same for every sprite of the key.
     * @param sprite The animated sprite over the sheet (never {@code null}); added once.
     * @throws IllegalArgumentException If an argument is {@code null}, the sheet differs from the one already added
     *             for the key, or the sprite is already added for the key.
     */
    public void add(ResourceKey key, SpriteSheet sheet, AnimatedSprite sprite)
    {
        if (sheet == null)
        {
            throw new IllegalArgumentException("Sheet must not be null");
        }
        final SpriteSheet known = sheets.get(key);
        if (known != null && known != sheet)
        {
            throw new IllegalArgumentException("Another sheet is added for " + key);
        }
        sprites.add(key, sprite);
        sheets.put(key, sheet);
    }

    /**
     * Forgets a sprite, for example before the game drops it.
     *
     * @param key The key of its sheet file (never {@code null}).
     * @param sprite The sprite (never {@code null}).
     * @return {@code true} if it was added for the key.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public boolean remove(ResourceKey key, AnimatedSprite sprite)
    {
        return sprites.remove(key, sprite);
    }

    /**
     * Returns the number of sprites of a file.
     *
     * @param key The key of the file.
     * @return The number of sprites added for it and not removed.
     */
    public int getCount(ResourceKey key)
    {
        return sprites.count(key);
    }

    /**
     * Gives the new animations of the file to its sheet and sprites; a file without sprite is left alone.
     *
     * @param document The document of the sheet file, just changed (never {@code null}).
     * @throws DefinitionException If the sheet reader refuses the new content, or a frame is outside the cells.
     * @throws ResourceException If the file cannot be read.
     * @throws IllegalArgumentException If the file describes other cells than the sheet, or lacks the animation a
     *             sprite plays; nothing is changed then.
     */
    @Override
    public void reload(EditDocument document)
    {
        final ResourceKey key = document.getKey();
        final List<AnimatedSprite> list = sprites.get(key);
        if (!list.isEmpty())
        {
            final SpriteSheet sheet = sheets.get(key);
            final SheetLoader loader = new SheetLoader(document.over(resources));
            final Map<String, Animation> animations = loader.loadAnimations(sheet, key);
            final List<String> names = playedNames(sheet, list, animations, key);
            sheet.setAnimations(animations);
            for (int i = 0; i < names.size(); i++)
            {
                final String name = names.get(i);
                if (name != null)
                {
                    list.get(i).replace(animations.get(name));
                }
            }
        }
    }

    /**
     * Finds the animation each sprite plays, and checks that the new file still has it.
     *
     * @param sheet The sheet, not yet changed.
     * @param sprites The sprites that draw from it.
     * @param animations The new animations.
     * @param key The key of the file, for the message.
     * @return The name of the animation each sprite plays, {@code null} for a sprite that plays none of the sheet.
     * @throws IllegalArgumentException If the new file lacks the animation of a sprite.
     */
    private static List<String> playedNames(SpriteSheet sheet,
                                            List<AnimatedSprite> sprites,
                                            Map<String, Animation> animations,
                                            ResourceKey key)
    {
        final List<String> names = new ArrayList<>(sprites.size());
        for (int i = 0; i < sprites.size(); i++)
        {
            final String name = nameOf(sheet, sprites.get(i).getAnimation());
            if (name != null && !animations.containsKey(name))
            {
                throw new IllegalArgumentException("Animation " + name + " is not in " + key + " any more");
            }
            names.add(name);
        }
        return names;
    }

    /**
     * Finds the name of an animation of a sheet.
     *
     * @param sheet The sheet.
     * @param animation The animation, {@code null} if none.
     * @return The name, {@code null} if the animation is none or not one of the sheet.
     */
    private static String nameOf(SpriteSheet sheet, Animation animation)
    {
        String found = null;
        if (animation != null)
        {
            final List<String> names = sheet.getAnimationNames();
            for (int i = 0; found == null && i < names.size(); i++)
            {
                if (sheet.getAnimation(names.get(i)).equals(animation))
                {
                    found = names.get(i);
                }
            }
        }
        return found;
    }
}
