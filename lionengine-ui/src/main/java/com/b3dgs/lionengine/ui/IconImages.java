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
package com.b3dgs.lionengine.ui;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The images of the icons a screen has drawn, acquired from the image cache the first time an icon of their key is
 * drawn and released at the close of the screen, and the drawing of the icon and the key hint of an
 * {@link ImageButton} (REQ-UI-007, ADR-0276).
 *
 * <p>
 * An icon is one entry of the texture of its image: its rectangle in the image, at the place of the image in its
 * texture, positioned in the middle of the button, scaled by the scale of the theme, on the layer of the fills, tinted
 * with the disabled icon tint of the theme for a disabled button and without tint otherwise. The images are found by an
 * indexed search of their keys, so that drawing an icon already acquired allocates nothing.
 * </p>
 */
final class IconImages implements AutoCloseable
{
    /** The image cache of the game. */
    private final ImageCache cache;
    /** The keys of the images acquired, in the order of their acquisition. */
    private final List<ResourceKey> keys = new ArrayList<>();
    /** The images acquired, at the index of their key. */
    private final List<Image> images = new ArrayList<>();
    /** The style of the key hints. */
    private final TextStyle style = new TextStyle().align(TextAlign.RIGHT);

    /**
     * Creates the images of a screen, none acquired.
     *
     * @param cache The image cache of the game.
     */
    IconImages(ImageCache cache)
    {
        super();

        this.cache = cache;
    }

    /**
     * Draws the icon of an image button on the layer of the fills, and its key hint on the layer above.
     *
     * @param commands The command buffer.
     * @param button The button.
     * @param state The state of the button.
     * @param theme The theme of the screen.
     * @param layer The layer of the fills.
     * @throws IllegalStateException If the rectangle of the icon leaves its image, or if the image would exceed the
     *             limit of the cache.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the image is missing or cannot be read.
     */
    void draw(CommandBuffer commands, ImageButton button, WidgetState state, UiTheme theme, int layer)
    {
        final Icon icon = button.getIcon();
        final int scale = theme.getScale();
        if (icon != null)
        {
            final Image image = acquire(icon);
            final int left = button.getX() + Math.floorDiv(button.getWidth() - icon.width() * scale, 2);
            final int top = button.getY() + Math.floorDiv(button.getHeight() - icon.height() * scale, 2);
            image.draw(commands, icon.x(), icon.y(), icon.width(), icon.height())
                 .position((float) left, (float) top)
                 .scale((float) scale, (float) scale)
                 .layer(layer);
            if (state == WidgetState.DISABLED)
            {
                commands.tint(theme.getDisabledIconTint());
            }
        }
        final CharSequence hint = button.getHint();
        if (!Widget.isEmpty(hint))
        {
            final BitmapFont font = theme.getFont();
            final int padding = theme.getPadding();
            final int right = button.getX() + button.getWidth() - padding;
            final int top = button.getY() + button.getHeight() - padding - font.getLineHeight() * scale;
            style.scale(scale).tint(theme.getHintColor()).layer(layer + 1);
            font.draw(commands, hint, right, top, style);
        }
    }

    /**
     * Releases the images acquired. Idempotent.
     */
    @Override
    public void close()
    {
        final int count = images.size();
        for (int i = 0; i < count; i++)
        {
            images.get(i).release();
        }
        images.clear();
        keys.clear();
    }

    /**
     * Returns the image of an icon, acquired from the cache the first time, and checks the rectangle of the icon.
     *
     * @param icon The icon.
     * @return The image.
     * @throws IllegalStateException If the rectangle leaves the image.
     */
    private Image acquire(Icon icon)
    {
        final ResourceKey key = icon.key();
        Image image = null;
        final int count = keys.size();
        for (int i = 0; i < count && image == null; i++)
        {
            if (keys.get(i).equals(key))
            {
                image = images.get(i);
            }
        }
        if (image == null)
        {
            image = cache.load(key);
            keys.add(key);
            images.add(image);
        }
        final boolean wide = icon.x() + icon.width() <= image.getWidth();
        if (!wide || icon.y() + icon.height() > image.getHeight())
        {
            throw new IllegalStateException("Icon outside its image " + key + ": " + icon);
        }
        return image;
    }
}
