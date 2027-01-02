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
package com.b3dgs.lionengine.showcase.demos.system;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.ui.NineSlice;
import com.b3dgs.lionengine.ui.UiTheme;
import com.b3dgs.lionengine.ui.WidgetState;

/**
 * The look of the widgets of their demo.
 *
 * @since 11.0.0
 */
final class WidgetsTheme
{
    /** The font of the widgets. */
    private static final ResourceKey FONT = new ResourceKey("fonts/proportional.fnt");
    /** The start of the names of the frames of the widgets. */
    private static final String FRAMES = "widgets-";
    /** The corner of the frames, in pixels. */
    private static final int CORNER = 6;
    /** The space around the text of a widget, in pixels. */
    private static final int PADDING = 9;
    /** The color of the texts. */
    private static final int TEXT = 0xFFC8D4F0;
    /** The color of the chosen text. */
    private static final int WHITE = 0xFFFFFFFF;
    /** The color of the track of the slider. */
    private static final int TRACK = 0xFF141A30;
    /** The color of the part selected of a text. */
    private static final int SELECTED = 0xFF7A52C8;

    /**
     * Creates the look of the widgets: one frame by state, whose corners keep their size.
     *
     * @param kit What the demo is given.
     * @return The theme.
     */
    static UiTheme create(DemoKit kit)
    {
        final BitmapFont font = new FontLoader(kit.getResources()).load(kit.getSheets(), FONT);
        final NineSlice normal = createFrame("normal");
        final NineSlice focused = createFrame("focused");
        return new UiTheme(font).withPadding(PADDING)
                                .withTextColor(WidgetState.NORMAL, TEXT)
                                .withTextColor(WidgetState.FOCUSED, WHITE)
                                .withTextColor(WidgetState.PRESSED, WHITE)
                                .withImage(WidgetState.NORMAL, normal)
                                .withImage(WidgetState.FOCUSED, focused)
                                .withImage(WidgetState.PRESSED, createFrame("pressed"))
                                .withMarkers(true, WHITE)
                                .withSliderColors(TRACK, WHITE)
                                .withSelectionColor(SELECTED);
    }

    /**
     * Returns the frame of a state.
     *
     * @param state The end of the name of its image.
     * @return The frame.
     */
    private static NineSlice createFrame(String state)
    {
        return new NineSlice(DemoKit.image(FRAMES + state), CORNER, CORNER, CORNER, CORNER);
    }

    /**
     * No instance.
     */
    private WidgetsTheme()
    {
        throw new UnsupportedOperationException();
    }
}
