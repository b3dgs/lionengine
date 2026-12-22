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
package com.b3dgs.lionengine.examples.ui;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.ui.NineSlice;
import com.b3dgs.lionengine.ui.UiTheme;
import com.b3dgs.lionengine.ui.WidgetState;

/**
 * The image keys and the themes of {@link MenuDemoScene}: the theme of the menus and the theme of the pause dialog,
 * with their nine-slice images, generated for the demonstrator under the folder {@code ui/desktop} of the examples
 * (REQ-UI-006, ADR-0222).
 */
final class MenuDemoThemes
{
    /** Key of the frame of a widget, 16 by 16 pixels with borders of 4. */
    static final ResourceKey FRAME = new ResourceKey("menu/frame.png");
    /** Key of the frame of a focused widget. */
    static final ResourceKey FRAME_FOCUSED = new ResourceKey("menu/frame_focused.png");
    /** Key of the frame of a pressed widget. */
    static final ResourceKey FRAME_PRESSED = new ResourceKey("menu/frame_pressed.png");
    /** Key of the frame of the pause dialog, 24 by 24 pixels with borders of 8. */
    static final ResourceKey DIALOG = new ResourceKey("menu/dialog.png");
    /** Key of the backdrop, 320 by 180 pixels. */
    static final ResourceKey BACKDROP = new ResourceKey("menu/backdrop.png");
    /** Key of the font file, a proportional BMFont of 10 pixels per line. */
    static final ResourceKey FONT = new ResourceKey("fonts/proportional.fnt");

    /** Border of the frames of the widgets, in pixels of the image. */
    private static final int FRAME_BORDER = 4;
    /** Border of the frame of the dialog, in pixels of the image. */
    private static final int DIALOG_BORDER = 8;
    /** Padding of the texts inside the frames, room left for the value markers. */
    private static final int PADDING = 12;
    /** Text color of a focused widget: light gold. */
    private static final int TEXT_FOCUSED = 0xFFFFE680;
    /** Fill of a disabled widget over the normal frame: black at half opacity. */
    private static final int FILL_DISABLED = 0x80000000;
    /** Color of the value markers: gold. */
    private static final int MARKERS = 0xFFF4CC54;

    /**
     * Creates the theme of the menus: the frame image in the normal state, the focused and pressed frames, the disabled
     * state falling back to the normal frame dimmed by its fill, light gold focused texts and the value markers.
     *
     * @param font The font of the game.
     * @return The theme.
     */
    static UiTheme createTheme(BitmapFont font)
    {
        return new UiTheme(font).withPadding(PADDING)
                                .withTextColor(WidgetState.FOCUSED, TEXT_FOCUSED)
                                .withFillColor(WidgetState.DISABLED, FILL_DISABLED)
                                .withMarkers(true, MARKERS)
                                .withImage(WidgetState.NORMAL, frame(FRAME))
                                .withImage(WidgetState.FOCUSED, frame(FRAME_FOCUSED))
                                .withImage(WidgetState.PRESSED, frame(FRAME_PRESSED));
    }

    /**
     * Creates the theme of the pause dialog: the theme of the menus, the disabled state drawing the frame of the
     * dialog, the backdrop of the dialog being a disabled label.
     *
     * @param font The font of the game.
     * @return The theme.
     */
    static UiTheme createDialogTheme(BitmapFont font)
    {
        final int border = DIALOG_BORDER;
        final NineSlice dialog = new NineSlice(DIALOG, border, border, border, border);
        return createTheme(font).withImage(WidgetState.DISABLED, dialog);
    }

    /**
     * Creates the style of the texts drawn outside the menus: centered, in the colors of the font.
     *
     * @param layer The layer of the texts.
     * @return The style.
     */
    static TextStyle createTextStyle(int layer)
    {
        return new TextStyle().align(TextAlign.CENTER).layer(layer);
    }

    /**
     * Returns the nine-slice of a frame of a widget.
     *
     * @param key The key of the frame image.
     * @return The nine-slice, borders of 4 pixels.
     */
    private static NineSlice frame(ResourceKey key)
    {
        return new NineSlice(key, FRAME_BORDER, FRAME_BORDER, FRAME_BORDER, FRAME_BORDER);
    }

    /**
     * Private constructor.
     */
    private MenuDemoThemes()
    {
        throw new UnsupportedOperationException();
    }
}
