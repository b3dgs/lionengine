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

import java.util.Arrays;

import com.b3dgs.lionengine.graphics.BitmapFont;

/**
 * The look of a {@link UiScreen}: the font and its scale, the text and fill colors of each {@link WidgetState}, the
 * padding and the value markers (REQ-UI-006, ADR-0198 decisions 9 and 12, ADR-0201).
 *
 * <p>
 * Immutable: {@link #UiTheme(BitmapFont)} gives the defaults, and each {@code with} method returns a new theme with one
 * value changed, so that one theme may serve several screens. Colors are packed {@code 0xAARRGGBB}, with their opacity.
 * The text colors tint the glyphs of the font, which are drawn in their own colors times the tint
 * ({@link com.b3dgs.lionengine.render.CommandBuffer#tint(int)}): white glyphs take the text color. A fill color is
 * drawn over the whole rectangle of a widget, {@link #NO_FILL} drawing none. Defaults: text {@code #FFFFFFFF} normal,
 * {@code #FFFFFF00} focused, {@code #FFFFC000} pressed, {@code #FF808080} disabled; fills none, {@code #40FFFFFF}
 * focused, {@code #60FFFFFF} pressed, none disabled; a padding of {@value #DEFAULT_PADDING} pixels; a scale of
 * {@value #DEFAULT_SCALE}; the value markers off, in {@code #FFFFFFFF} when on.
 * </p>
 *
 * <p>
 * The value markers are a {@code <} and a {@code >} drawn on each side of the value text of the focused value widget,
 * 5 pixels times the scale away from it, in a color of their own (the look of the showcase menus); a label or a button
 * shows none. The font stays owned by the game, which keeps the sheet of its glyphs until the screens that use the
 * theme are closed.
 * </p>
 *
 * @since 11.0.0
 */
public final class UiTheme
{
    /** Color meaning no fill. */
    public static final int NO_FILL = 0;
    /** Default text color of a normal widget: opaque white. */
    public static final int DEFAULT_TEXT_NORMAL = 0xFFFFFFFF;
    /** Default text color of a focused widget: opaque yellow. */
    public static final int DEFAULT_TEXT_FOCUSED = 0xFFFFFF00;
    /** Default text color of a pressed widget: opaque orange. */
    public static final int DEFAULT_TEXT_PRESSED = 0xFFFFC000;
    /** Default text color of a disabled widget: opaque gray. */
    public static final int DEFAULT_TEXT_DISABLED = 0xFF808080;
    /** Default fill color of a focused widget: white at a quarter of opacity. */
    public static final int DEFAULT_FILL_FOCUSED = 0x40FFFFFF;
    /** Default fill color of a pressed widget: white at three eighths of opacity. */
    public static final int DEFAULT_FILL_PRESSED = 0x60FFFFFF;
    /** Default color of the value markers: opaque white. */
    public static final int DEFAULT_MARKER_COLOR = 0xFFFFFFFF;
    /** Default space between the edges of a widget and its texts, in pixels. */
    public static final int DEFAULT_PADDING = 2;
    /** Default scale of the font, a whole factor. */
    public static final int DEFAULT_SCALE = 1;

    /**
     * Checks a state.
     *
     * @param state The state.
     * @return The ordinal of the state.
     * @throws IllegalArgumentException If the state is {@code null}.
     */
    private static int indexOf(WidgetState state)
    {
        if (state == null)
        {
            throw new IllegalArgumentException("State must not be null");
        }
        return state.ordinal();
    }

    /** The font of the texts, owned by the game. */
    private final BitmapFont font;
    /** The scale of the font, a whole factor. */
    private final int scale;
    /** The padding, in pixels. */
    private final int padding;
    /** The text color of each state, by ordinal. */
    private final int[] textColors;
    /** The fill color of each state, by ordinal. */
    private final int[] fillColors;
    /** {@code true} if the value markers are drawn. */
    private final boolean markers;
    /** The color of the value markers. */
    private final int markerColor;

    /**
     * Creates a theme with the default colors, padding, scale and markers.
     *
     * @param font The font of the labels and the value texts, which stays owned by the game (never {@code null}).
     * @throws IllegalArgumentException If the font is {@code null}.
     */
    public UiTheme(BitmapFont font)
    {
        this(font,
             DEFAULT_SCALE,
             DEFAULT_PADDING,
             new int[]
             {
                 DEFAULT_TEXT_NORMAL, DEFAULT_TEXT_FOCUSED, DEFAULT_TEXT_PRESSED, DEFAULT_TEXT_DISABLED
             },
             new int[]
             {
                 NO_FILL, DEFAULT_FILL_FOCUSED, DEFAULT_FILL_PRESSED, NO_FILL
             },
             false,
             DEFAULT_MARKER_COLOR);
    }

    /**
     * Creates a theme from all its values, the arrays owned by the new theme.
     *
     * @param font The font.
     * @param scale The scale.
     * @param padding The padding.
     * @param textColors The text colors, by state ordinal.
     * @param fillColors The fill colors, by state ordinal.
     * @param markers {@code true} if the value markers are drawn.
     * @param markerColor The color of the value markers.
     * @throws IllegalArgumentException If the font is {@code null}.
     */
    private UiTheme(BitmapFont font,
                    int scale,
                    int padding,
                    int[] textColors,
                    int[] fillColors,
                    boolean markers,
                    int markerColor)
    {
        super();

        if (font == null)
        {
            throw new IllegalArgumentException("Font must not be null");
        }
        this.font = font;
        this.scale = scale;
        this.padding = padding;
        this.textColors = textColors;
        this.fillColors = fillColors;
        this.markers = markers;
        this.markerColor = markerColor;
    }

    /**
     * Returns the font of the labels and the value texts.
     *
     * @return The font, owned by the game.
     */
    public BitmapFont getFont()
    {
        return font;
    }

    /**
     * Returns the scale of the font.
     *
     * @return The scale, a whole factor, {@value #DEFAULT_SCALE} by default.
     */
    public int getScale()
    {
        return scale;
    }

    /**
     * Returns a theme with another scale of the font, every other value kept.
     *
     * @param scale The scale, a whole factor so the pixels stay sharp (at least {@code 1}).
     * @return The new theme.
     * @throws IllegalArgumentException If the scale is below {@code 1}.
     */
    public UiTheme withScale(int scale)
    {
        if (scale < 1)
        {
            throw new IllegalArgumentException("Scale below 1: " + scale);
        }
        return new UiTheme(font, scale, padding, copy(textColors), copy(fillColors), markers, markerColor);
    }

    /**
     * Returns the space between the edges of a widget and its texts.
     *
     * @return The padding, in pixels, {@value #DEFAULT_PADDING} by default.
     */
    public int getPadding()
    {
        return padding;
    }

    /**
     * Returns a theme with another padding, every other value kept.
     *
     * @param pixels The space between the edges of a widget and its texts, in pixels (at least {@code 0}).
     * @return The new theme.
     * @throws IllegalArgumentException If the padding is negative.
     */
    public UiTheme withPadding(int pixels)
    {
        if (pixels < 0)
        {
            throw new IllegalArgumentException("Padding negative: " + pixels);
        }
        return new UiTheme(font, scale, pixels, copy(textColors), copy(fillColors), markers, markerColor);
    }

    /**
     * Returns the text color of a state.
     *
     * @param state The state (never {@code null}).
     * @return The color, packed {@code 0xAARRGGBB}, which tints the glyphs.
     * @throws IllegalArgumentException If the state is {@code null}.
     */
    public int getTextColor(WidgetState state)
    {
        return textColors[indexOf(state)];
    }

    /**
     * Returns a theme with another text color for a state, every other value kept.
     *
     * @param state The state (never {@code null}).
     * @param argb The color, packed {@code 0xAARRGGBB}; its alpha is its opacity.
     * @return The new theme.
     * @throws IllegalArgumentException If the state is {@code null}.
     */
    public UiTheme withTextColor(WidgetState state, int argb)
    {
        final int[] colors = copy(textColors);
        colors[indexOf(state)] = argb;
        return new UiTheme(font, scale, padding, colors, copy(fillColors), markers, markerColor);
    }

    /**
     * Returns the fill color of a state.
     *
     * @param state The state (never {@code null}).
     * @return The color, packed {@code 0xAARRGGBB}, {@link #NO_FILL} for none.
     * @throws IllegalArgumentException If the state is {@code null}.
     */
    public int getFillColor(WidgetState state)
    {
        return fillColors[indexOf(state)];
    }

    /**
     * Returns a theme with another fill color for a state, every other value kept.
     *
     * @param state The state (never {@code null}).
     * @param argb The color, packed {@code 0xAARRGGBB}, its alpha being its opacity; {@link #NO_FILL} for none.
     * @return The new theme.
     * @throws IllegalArgumentException If the state is {@code null}.
     */
    public UiTheme withFillColor(WidgetState state, int argb)
    {
        final int[] colors = copy(fillColors);
        colors[indexOf(state)] = argb;
        return new UiTheme(font, scale, padding, copy(textColors), colors, markers, markerColor);
    }

    /**
     * Tells whether the value markers are drawn around the value text of the focused value widget.
     *
     * @return {@code true} if drawn, {@code false} by default.
     */
    public boolean hasMarkers()
    {
        return markers;
    }

    /**
     * Returns the color of the value markers.
     *
     * @return The color, packed {@code 0xAARRGGBB}, {@link #DEFAULT_MARKER_COLOR} by default.
     */
    public int getMarkerColor()
    {
        return markerColor;
    }

    /**
     * Returns a theme with the value markers on or off, every other value kept.
     *
     * @param shown {@code true} to draw the markers.
     * @param argb The color of the markers, packed {@code 0xAARRGGBB}; its alpha is its opacity.
     * @return The new theme.
     */
    public UiTheme withMarkers(boolean shown, int argb)
    {
        return new UiTheme(font, scale, padding, copy(textColors), copy(fillColors), shown, argb);
    }

    /**
     * Copies colors.
     *
     * @param colors The colors.
     * @return A copy.
     */
    private static int[] copy(int[] colors)
    {
        return Arrays.copyOf(colors, colors.length);
    }
}
