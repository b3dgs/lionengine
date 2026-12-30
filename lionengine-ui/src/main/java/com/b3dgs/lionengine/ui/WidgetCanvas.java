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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.GlyphLine;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;

/**
 * What a widget draws itself on: filled rectangles, icons and texts in the theme of its {@link UiScreen}, on the two
 * layers of the page (REQ-UI-005, REQ-UI-006, ADR-0198 decision 9, ADR-0467).
 *
 * <p>
 * The screen owns one canvas and gives it to each visible widget of the top page, in order, once it has drawn the image
 * or the fill of the state of the widget over its rectangle. The fills and the icons go to the layer given to
 * {@link UiScreen#render(CommandBuffer, int)}, the texts to the layer above, at the scale of the theme, so that a text
 * is over every fill of the page. A widget of a game ({@link CustomWidget}) uses it as the widgets of the module do; it
 * may also add its own commands to {@link #getCommands()} on {@link #getLayer()}.
 * </p>
 *
 * <p>
 * Positions and sizes are whole pixels of the logical frame relative to the viewport, origin top-left, Y down. On a
 * mirrored screen ({@link UiScreen#setMirror(int)}), they are those of the page all the same: what a widget draws here
 * goes to the other side of the frame, a text aligned to the left ends at the right, an icon is moved and not turned.
 * Only the commands a widget adds itself take their place from {@link #mirrorX(int, int)}. Valid
 * during the call that gives it only; runtime thread only. Drawing allocates nothing once the image of each icon was
 * acquired.
 * </p>
 *
 * @since 11.0.0
 */
public final class WidgetCanvas
{
    /** Name of an icon, for the messages. */
    private static final String NAME_ICON = "Icon";

    /** The theme. */
    private final UiTheme theme;
    /** The shapes of the fills, owned by the screen. */
    private final Shapes shapes;
    /** The images of the theme, owned by the screen. */
    private final ThemeImages images;
    /** The mirror of the screen. */
    private final Mirror mirror = new Mirror();
    /** The images of the icons. */
    private final IconImages icons;
    /** The style of the texts, at the scale of the theme on the layer above the fills. */
    private final TextStyle style = new TextStyle();
    /** The commands of the frame drawn, {@code null} before the first one. */
    private CommandBuffer commands;
    /** The layer of the fills. */
    private int layer;

    /**
     * Creates the canvas of a screen.
     *
     * @param theme The theme of the screen.
     * @param shapes The shapes of the screen.
     * @param images The images of the theme of the screen.
     * @param cache The image cache of the game, from which the images of the icons are acquired.
     */
    WidgetCanvas(UiTheme theme, Shapes shapes, ThemeImages images, ImageCache cache)
    {
        super();

        this.theme = theme;
        this.shapes = shapes;
        this.images = images;
        icons = new IconImages(cache);
        style.scale(theme.getScale());
    }

    /**
     * Returns the theme of the screen: its colors, its font, its scale and its padding.
     *
     * @return The theme.
     */
    public UiTheme getTheme()
    {
        return theme;
    }

    /**
     * Returns the command buffer of the frame, for a widget that draws more than fills, icons and texts.
     *
     * @return The buffer while a widget is drawn, {@code null} before the first frame.
     */
    public CommandBuffer getCommands()
    {
        return commands;
    }

    /**
     * Returns the layer of the fills and the icons.
     *
     * @return The layer; the texts are on the layer above.
     */
    public int getLayer()
    {
        return layer;
    }

    /**
     * Returns the mirror of the screen.
     *
     * @return The mirror, off at first.
     */
    Mirror getMirror()
    {
        return mirror;
    }

    /**
     * Tells whether the screen is mirrored, for a widget that draws a sign which shows a side, such as an arrow.
     *
     * @return {@code true} if it is.
     */
    public boolean isMirrored()
    {
        return mirror.isActive();
    }

    /**
     * Returns where a rectangle of the page is in the frame, for the commands a widget adds itself.
     *
     * @param x The left edge in the page.
     * @param width The width of the rectangle, {@code 0} for a point.
     * @return The left edge in the frame, {@code x} on a screen without mirror.
     */
    public int mirrorX(int x, int width)
    {
        return mirror.place(x, width);
    }

    /**
     * Fills a rectangle on the layer of the fills; draws nothing for the color {@link UiTheme#NO_FILL} or a size below
     * {@code 1}.
     *
     * @param x The left edge.
     * @param y The top edge.
     * @param width The width.
     * @param height The height.
     * @param argb The color, packed {@code 0xAARRGGBB}, its alpha being the opacity.
     */
    public void fill(int x, int y, int width, int height, int argb)
    {
        fillFrame(mirror.place(x, width), y, width, height, argb);
    }

    /**
     * Fills a rectangle of the frame, whatever the mirror.
     *
     * @param x The left edge in the frame.
     * @param y The top edge.
     * @param width The width.
     * @param height The height.
     * @param argb The color, packed {@code 0xAARRGGBB}.
     */
    void fillFrame(int x, int y, int width, int height, int argb)
    {
        if (argb != UiTheme.NO_FILL && width > 0 && height > 0)
        {
            shapes.color(argb).fillRectangle(commands, (float) x, (float) y, (float) width, (float) height);
        }
    }

    /**
     * Draws a line of text on the layer of the texts, in the font and at the scale of the theme.
     *
     * @param text The text (never {@code null}); an empty text draws nothing.
     * @param x The left edge, the center or the right edge of the text, as the alignment says.
     * @param y The top edge of the line, {@link #getTextTop(int, int)} to center it in a rectangle.
     * @param align What {@code x} is (never {@code null}).
     * @param argb The color, packed {@code 0xAARRGGBB}.
     * @throws IllegalArgumentException If the text or the alignment is {@code null}.
     * @throws IllegalStateException If the image of the font is released.
     */
    public void drawText(CharSequence text, int x, int y, TextAlign align, int argb)
    {
        theme.getFont().draw(commands, text, mirror.place(x, 0), y, style.align(turn(align)).tint(argb));
    }

    /**
     * Returns the alignment of a text in the frame.
     *
     * @param align The alignment in the page.
     * @return The other side for the left and the right on a mirrored screen, else the alignment.
     */
    private TextAlign turn(TextAlign align)
    {
        TextAlign turned = align;
        if (mirror.isActive() && align == TextAlign.LEFT)
        {
            turned = TextAlign.RIGHT;
        }
        else if (mirror.isActive() && align == TextAlign.RIGHT)
        {
            turned = TextAlign.LEFT;
        }
        return turned;
    }

    /**
     * Draws the glyphs of a line that stand whole between two positions, on the layer of the texts.
     *
     * @param line The line, laid out with the font of the theme.
     * @param x The left edge of the line in the frame, whatever the mirror, drawn or not.
     * @param y The top edge of the line.
     * @param from The first position, in pixels at scale {@code 1} from the left edge of the line.
     * @param to The last position.
     * @param argb The color, packed {@code 0xAARRGGBB}.
     */
    void drawLine(GlyphLine line, int x, int y, int from, int to, int argb)
    {
        line.draw(commands, x, y, style.tint(argb), from, to);
    }

    /**
     * Returns the top edge of a line of text centered vertically in a rectangle.
     *
     * @param y The top edge of the rectangle.
     * @param height The height of the rectangle.
     * @return {@code y + floorDiv(height - lineHeight * scale, 2)}.
     */
    public int getTextTop(int y, int height)
    {
        return y + Math.floorDiv(height - getTextHeight(), 2);
    }

    /**
     * Returns the height of a line of text at the scale of the theme.
     *
     * @return The height, in pixels.
     */
    public int getTextHeight()
    {
        return theme.getFont().getLineHeight() * theme.getScale();
    }

    /**
     * Returns the width of a text at the scale of the theme.
     *
     * @param text The text (never {@code null}).
     * @return The width, in pixels.
     * @throws IllegalArgumentException If the text is {@code null}.
     */
    public int getTextWidth(CharSequence text)
    {
        final BitmapFont font = theme.getFont();
        return font.getWidth(text, theme.getScale());
    }

    /**
     * Draws an icon on the layer of the fills, at the scale of the theme. Its image is acquired the first time an icon
     * of its key is drawn, unless {@link #acquire(Icon)} did before, and released at the close of the screen.
     *
     * @param icon The icon (never {@code null}).
     * @param x The left edge.
     * @param y The top edge.
     * @param tint The tint, multiplied, packed {@code 0xAARRGGBB}; {@link CommandBuffer#NO_TINT} for none.
     * @throws IllegalArgumentException If the icon is {@code null}.
     * @throws IllegalStateException If the rectangle of the icon leaves its image (the message names its key), or if
     *             its image would exceed the limit of the cache.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the image is missing or cannot be read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If the image cannot be decoded.
     */
    public void drawIcon(Icon icon, int x, int y, int tint)
    {
        Checks.notNull(icon, NAME_ICON);
        final Image image = icons.acquire(icon);
        final float scale = (float) theme.getScale();
        final int left = mirror.place(x, icon.width() * theme.getScale());
        image.draw(commands, icon.x(), icon.y(), icon.width(), icon.height())
             .position((float) left, (float) y)
             .scale(scale, scale)
             .layer(layer)
             .tint(tint);
    }

    /**
     * Acquires the image of an icon before it is drawn, so that no frame reads and decodes a file: called when the page
     * of a widget opens. Does nothing for an image already acquired.
     *
     * @param icon The icon (never {@code null}).
     * @throws IllegalArgumentException If the icon is {@code null}.
     * @throws IllegalStateException If the rectangle of the icon leaves its image (the message names its key), or if
     *             its image would exceed the limit of the cache.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the image is missing or cannot be read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If the image cannot be decoded.
     */
    public void acquire(Icon icon)
    {
        Checks.notNull(icon, NAME_ICON);
        icons.acquire(icon);
    }

    /**
     * Starts the frame of a page.
     *
     * @param buffer The command buffer of the frame.
     * @param fillLayer The layer of the fills; the texts go to the layer above.
     */
    void begin(CommandBuffer buffer, int fillLayer)
    {
        commands = buffer;
        layer = fillLayer;
        shapes.layer(fillLayer);
        style.layer(fillLayer + 1);
    }

    /**
     * Draws a widget: the image of its state, or its fill, over its rectangle, then what the widget draws itself.
     *
     * @param widget The widget.
     * @param state The state of the widget.
     */
    void draw(Widget widget, WidgetState state)
    {
        final int left = mirror.place(widget.getX(), widget.getWidth());
        final boolean imaged = images.draw(commands, state, widget, left, layer);
        if (!imaged || !images.hasOwn(state))
        {
            final int color = theme.getFillColor(state);
            fill(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight(), color);
        }
        widget.draw(this, state);
    }

    /**
     * Draws the frame of a page: the frame image of the theme, or its frame color.
     *
     * @param x The left edge.
     * @param y The top edge.
     * @param width The width, nothing drawn below {@code 1}.
     * @param height The height.
     */
    void drawFrame(int x, int y, int width, int height)
    {
        if (width > 0 && !images.drawFrame(commands, mirror.place(x, width), y, width, height, layer))
        {
            fill(x, y, width, height, theme.getFrameColor());
        }
    }

    /**
     * Releases the images of the icons. Idempotent.
     */
    void release()
    {
        icons.close();
    }
}
