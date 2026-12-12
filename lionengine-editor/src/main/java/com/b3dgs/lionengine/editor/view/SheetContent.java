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

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.live.SheetReloader;
import com.b3dgs.lionengine.graphics.AnimatedSprite;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * What a {@link SheetPreview} draws from one load of its sheet file: the sheet in its own {@link SheetGroup}, a sprite
 * of its whole image for the sheet mode, an {@link AnimatedSprite} of its cells for the animation mode, and the
 * {@link SheetReloader} that knows them. Built again by the preview when the reloader refuses a change of the file.
 * The {@link ObjectPreview} loads the sheet of the sprite of its object through it too.
 */
final class SheetContent
{
    /** Group holding the sheet, released with the content. */
    private final SheetGroup group;
    /** Sheet loaded from the file. */
    private final SpriteSheet sheet;
    /** Sprite of the whole image of the sheet, its pivot at its top-left corner. */
    private final Sprite image;
    /** Animated sprite of the cells of the sheet, with the pivot of the sheet. */
    private final AnimatedSprite sprite;
    /** Reloader that knows the sheet and the animated sprite. */
    private final SheetReloader reloader;
    /** Name of the animation played, {@code null} if none. */
    private String animation;

    /**
     * Loads the sheet of a file.
     *
     * @param cache The image cache of the preview, over the resources of the file.
     * @param definition The resources serving the content of the document under its key.
     * @param resources The resources of the file, which serve its image.
     * @param key The key of the file.
     * @throws com.b3dgs.lionengine.DefinitionException If the sheet reader refuses the content.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the image is missing or cannot be read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If the image cannot be decoded.
     */
    SheetContent(ImageCache cache, Resources definition, Resources resources, ResourceKey key)
    {
        super();

        final SheetGroup loading = new SheetGroup(cache);
        boolean loaded = false;
        try
        {
            sheet = new SheetLoader(definition).load(loading, key);
            loaded = true;
        }
        finally
        {
            if (!loaded)
            {
                loading.release();
            }
        }
        group = loading;
        image = new Sprite(sheet.getImage());
        image.setPivot(0.0, 0.0);
        sprite = new AnimatedSprite(new Sprite(sheet));
        reloader = new SheetReloader(resources);
        reloader.add(key, sheet, sprite);
    }

    /**
     * Returns the sheet.
     *
     * @return The sheet, released with the content.
     */
    SpriteSheet getSheet()
    {
        return sheet;
    }

    /**
     * Returns the animated sprite of the cells.
     *
     * @return The sprite.
     */
    AnimatedSprite getSprite()
    {
        return sprite;
    }

    /**
     * Returns the name of the animation played.
     *
     * @return The name, {@code null} if none.
     */
    String getAnimation()
    {
        return animation;
    }

    /**
     * Plays an animation of the sheet from its first frame, or the first animation of the sheet.
     *
     * @param name The name of the animation, {@code null} or absent from the sheet for its first animation; none is
     *            played if the sheet has no animation.
     */
    void play(String name)
    {
        String played = null;
        if (name != null && sheet.hasAnimation(name))
        {
            played = name;
        }
        else if (!sheet.getAnimationNames().isEmpty())
        {
            played = sheet.getAnimationNames().get(0);
        }
        if (played != null)
        {
            sprite.play(sheet.getAnimation(played));
        }
        animation = played;
    }

    /**
     * Gives the sheet and the sprite the animations of the document, through the reloader.
     *
     * @param document The document of the file.
     * @throws IllegalArgumentException If the document describes other cells, or lacks the animation played.
     * @throws com.b3dgs.lionengine.DefinitionException If the sheet reader refuses the content.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the file cannot be read.
     */
    void reload(EditDocument document)
    {
        reloader.reload(document);
    }

    /**
     * Scales both sprites by the zoom.
     *
     * @param zoom The whole zoom.
     */
    void setZoom(int zoom)
    {
        image.setScale(zoom, zoom);
        sprite.getSprite().setScale(zoom, zoom);
    }

    /**
     * Adds the command of the whole image.
     *
     * @param buffer The buffer of the frame.
     * @param x The horizontal position of the top-left corner of the image, in logical-frame pixels.
     * @param y The vertical position of the top-left corner of the image, in logical-frame pixels, Y down.
     */
    void renderImage(CommandBuffer buffer, double x, double y)
    {
        image.render(buffer, x, y);
    }

    /**
     * Adds the command of the current frame of the animated sprite.
     *
     * @param buffer The buffer of the frame.
     * @param x The horizontal position of the pivot, in logical-frame pixels.
     * @param y The vertical position of the pivot, in logical-frame pixels, Y down.
     */
    void renderSprite(CommandBuffer buffer, double x, double y)
    {
        sprite.render(buffer, x, y);
    }

    /**
     * Forgets the sprite in the reloader and releases the group, with the image of the sheet when no other content
     * holds it.
     *
     * @param key The key of the file.
     */
    void release(ResourceKey key)
    {
        reloader.remove(key, sprite);
        group.release();
    }
}
