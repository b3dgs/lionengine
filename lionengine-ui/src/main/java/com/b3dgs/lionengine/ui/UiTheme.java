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
 * padding, the value markers, the colors of a slider, the selection color of a list, the nine-slice images of each
 * state, the look of the image buttons and the tooltips, the colors of a gauge and the look of the frame of a page
 * (REQ-UI-006 to REQ-UI-008, ADR-0198 decisions 9 and 12, ADR-0201, ADR-0207, ADR-0216, ADR-0222, ADR-0276, ADR-0281,
 * ADR-0467).
 *
 * <p>
 * Immutable: {@link #UiTheme(BitmapFont)} gives the defaults, and each {@code with} method returns a new theme with one
 * value changed, so that one theme may serve several screens. Colors are packed {@code 0xAARRGGBB}, with their opacity.
 * The text colors tint the glyphs of the font, which are drawn in their own colors times the tint
 * ({@link com.b3dgs.lionengine.render.CommandBuffer#tint(int)}): white glyphs take the text color. A fill color is
 * drawn over the whole rectangle of a widget, {@link #NO_FILL} drawing none. Defaults: text {@code #FFFFFFFF} normal,
 * {@code #FFFFFF00} focused, {@code #FFFFC000} pressed, {@code #FF808080} disabled; fills none, {@code #40FFFFFF}
 * focused, {@code #60FFFFFF} pressed, none disabled; a padding of {@value #DEFAULT_PADDING} pixels; a scale of
 * {@value #DEFAULT_SCALE}; the value markers off, in {@code #FFFFFFFF} when on; a slider track in {@code #FF808080} and
 * a knob in {@code #FFFFFFFF}, {@value #DEFAULT_KNOB_WIDTH} pixels times the scale wide; the selected row of a list
 * filled in {@code #40FFFFFF}; no image; the key hint of an image button in {@code #FFFFC000}, its icon tinted
 * {@code #FF808080} when disabled; the tooltip box filled in {@code #E0181818}, without image; a gauge back in
 * {@code #FF202020} and a gauge filled in {@code #FF40C040}; the frame of a page filled as a tooltip box, without
 * image.
 * </p>
 *
 * <p>
 * The value markers are a {@code <} and a {@code >} drawn on each side of the value text of the focused value widget,
 * 5 pixels times the scale away from it, in a color of their own (the look of the showcase menus): a {@link Toggle}, a
 * {@link Choice} or a {@link Slider} drawn focused or pressed; a label or a button shows none. A slider draws its
 * track, a line {@code scale} pixels thick, in the track color, and its knob, {@code knobWidth * scale} pixels wide and
 * as tall as the line of the font times the scale, in the knob color ({@link Slider}). A {@link ListBox} fills its
 * selected row in the selection color, over the fill of its state, {@link #NO_FILL} drawing none. The font stays
 * owned by the game, which keeps the sheet of its glyphs until the screens that use the theme are closed.
 * </p>
 *
 * <p>
 * Images ({@link #withImage(WidgetState, NineSlice)}): a state may have a {@link NineSlice} image, drawn over the
 * rectangle of a widget in that state in place of its fill. A state without image of its own takes the image of
 * {@link WidgetState#NORMAL}, if any, and its fill is drawn over it, so that a theme with one frame image still shows
 * the focus; with no image either, the fill alone is drawn. The borders of an image are drawn times the scale of the
 * theme. The theme holds only the keys: a {@link UiScreen} acquires the images from its
 * {@link com.b3dgs.lionengine.graphics.ImageCache} when it is created and releases them at its close. The selected row
 * of a list keeps the selection color.
 * </p>
 *
 * <p>
 * Command panels (REQ-UI-007): an {@link ImageButton} draws its key hint in the hint color, and its icon multiplied by
 * the disabled icon tint while it is disabled. A tooltip box is filled with the tooltip color ({@link #NO_FILL} for
 * none), or drawn with the tooltip image ({@link #withTooltipImage(NineSlice)}) in place of that fill, acquired and
 * released with the images of the states; its lines are drawn in the text color of {@link WidgetState#NORMAL}.
 * </p>
 *
 * <p>
 * Gauges (REQ-UI-008): a {@link Gauge} fills its whole bar with the gauge back color, then its filled part with its own
 * color or, while it has none, the gauge color; {@link #NO_FILL} draws none.
 * </p>
 *
 * <p>
 * Frame of a page ({@link Page#setFrame(int, int, int, int)}): filled with the frame color ({@link #NO_FILL} for none),
 * or drawn with the frame image ({@link #withFrameImage(NineSlice)}) in place of that fill, acquired and released with
 * the images of the states.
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
    /** Default color of the track of a slider: opaque gray. */
    public static final int DEFAULT_TRACK_COLOR = 0xFF808080;
    /** Default color of the knob of a slider: opaque white. */
    public static final int DEFAULT_KNOB_COLOR = 0xFFFFFFFF;
    /** Default width of the knob of a slider, in pixels at scale {@code 1}. */
    public static final int DEFAULT_KNOB_WIDTH = 3;
    /** Default color of the selected row of a list: white at a quarter opacity. */
    public static final int DEFAULT_SELECTION_COLOR = 0x40FFFFFF;
    /** Default color of the key hint of an image button: opaque orange. */
    public static final int DEFAULT_HINT_COLOR = 0xFFFFC000;
    /** Default tint of the icon of a disabled image button: opaque gray, multiplied. */
    public static final int DEFAULT_DISABLED_ICON_TINT = 0xFF808080;
    /** Default fill color of a tooltip box: a very dark gray at seven eighths of opacity. */
    public static final int DEFAULT_TOOLTIP_COLOR = 0xE0181818;
    /** Default fill color of the frame of a page: the one of a tooltip box. */
    public static final int DEFAULT_FRAME_COLOR = DEFAULT_TOOLTIP_COLOR;
    /** Default color of the back of a gauge, under its filled part: an opaque very dark gray. */
    public static final int DEFAULT_GAUGE_BACK_COLOR = 0xFF202020;
    /** Default color of the filled part of a gauge without color of its own: an opaque green. */
    public static final int DEFAULT_GAUGE_COLOR = 0xFF40C040;

    /** Name of an image, for the messages. */
    private static final String NAME_IMAGE = "Image";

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
    /** The text color of each state, by ordinal. */
    private final int[] textColors;
    /** The fill color of each state, by ordinal. */
    private final int[] fillColors;
    /** The image of each state, by ordinal, {@code null} for none. */
    private final NineSlice[] images;
    /** The scale of the font, a whole factor; set only while a theme is created. */
    private int scale = DEFAULT_SCALE;
    /** The padding, in pixels; set only while a theme is created. */
    private int padding = DEFAULT_PADDING;
    /** {@code true} if the value markers are drawn; set only while a theme is created. */
    private boolean markers;
    /** The color of the value markers; set only while a theme is created. */
    private int markerColor = DEFAULT_MARKER_COLOR;
    /** The color of the track of a slider; set only while a theme is created. */
    private int trackColor = DEFAULT_TRACK_COLOR;
    /** The color of the knob of a slider; set only while a theme is created. */
    private int knobColor = DEFAULT_KNOB_COLOR;
    /** The width of the knob of a slider, in pixels at scale {@code 1}; set only while a theme is created. */
    private int knobWidth = DEFAULT_KNOB_WIDTH;
    /** The color of the selected row of a list; set only while a theme is created. */
    private int selectionColor = DEFAULT_SELECTION_COLOR;
    /** The color of the key hint of an image button; set only while a theme is created. */
    private int hintColor = DEFAULT_HINT_COLOR;
    /** The tint of the icon of a disabled image button; set only while a theme is created. */
    private int disabledIconTint = DEFAULT_DISABLED_ICON_TINT;
    /** The fill color of a tooltip box; set only while a theme is created. */
    private int tooltipColor = DEFAULT_TOOLTIP_COLOR;
    /** The image of a tooltip box, {@code null} for none; set only while a theme is created. */
    private NineSlice tooltipImage;
    /** The fill color of the frame of a page; set only while a theme is created. */
    private int frameColor = DEFAULT_FRAME_COLOR;
    /** The image of the frame of a page, {@code null} for none; set only while a theme is created. */
    private NineSlice frameImage;
    /** The color of the back of a gauge; set only while a theme is created. */
    private int gaugeBackColor = DEFAULT_GAUGE_BACK_COLOR;
    /** The color of the filled part of a gauge; set only while a theme is created. */
    private int gaugeColor = DEFAULT_GAUGE_COLOR;

    /**
     * Creates a theme with the default colors, padding, scale, markers, slider look, selection color, image button
     * look, tooltip look, page frame look and gauge colors.
     *
     * @param font The font of the labels and the value texts, which stays owned by the game (never {@code null}).
     * @throws IllegalArgumentException If the font is {@code null}.
     */
    public UiTheme(BitmapFont font)
    {
        super();

        if (font == null)
        {
            throw new IllegalArgumentException("Font must not be null");
        }
        this.font = font;
        textColors = new int[]
        {
            DEFAULT_TEXT_NORMAL, DEFAULT_TEXT_FOCUSED, DEFAULT_TEXT_PRESSED, DEFAULT_TEXT_DISABLED
        };
        fillColors = new int[]
        {
            NO_FILL, DEFAULT_FILL_FOCUSED, DEFAULT_FILL_PRESSED, NO_FILL
        };
        images = new NineSlice[textColors.length];
    }

    /**
     * Creates a copy of a theme, which a {@code with} method changes before returning it.
     *
     * @param other The theme copied.
     */
    private UiTheme(UiTheme other)
    {
        super();

        font = other.font;
        textColors = Arrays.copyOf(other.textColors, other.textColors.length);
        fillColors = Arrays.copyOf(other.fillColors, other.fillColors.length);
        images = Arrays.copyOf(other.images, other.images.length);
        scale = other.scale;
        padding = other.padding;
        markers = other.markers;
        markerColor = other.markerColor;
        trackColor = other.trackColor;
        knobColor = other.knobColor;
        knobWidth = other.knobWidth;
        selectionColor = other.selectionColor;
        hintColor = other.hintColor;
        disabledIconTint = other.disabledIconTint;
        tooltipColor = other.tooltipColor;
        tooltipImage = other.tooltipImage;
        frameColor = other.frameColor;
        frameImage = other.frameImage;
        gaugeBackColor = other.gaugeBackColor;
        gaugeColor = other.gaugeColor;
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
        final UiTheme theme = new UiTheme(this);
        theme.scale = scale;
        return theme;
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
        final UiTheme theme = new UiTheme(this);
        theme.padding = pixels;
        return theme;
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
        final int index = indexOf(state);
        final UiTheme theme = new UiTheme(this);
        theme.textColors[index] = argb;
        return theme;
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
        final int index = indexOf(state);
        final UiTheme theme = new UiTheme(this);
        theme.fillColors[index] = argb;
        return theme;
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
        final UiTheme theme = new UiTheme(this);
        theme.markers = shown;
        theme.markerColor = argb;
        return theme;
    }

    /**
     * Returns the color of the track of a slider.
     *
     * @return The color, packed {@code 0xAARRGGBB}, {@link #DEFAULT_TRACK_COLOR} by default.
     */
    public int getTrackColor()
    {
        return trackColor;
    }

    /**
     * Returns the color of the knob of a slider.
     *
     * @return The color, packed {@code 0xAARRGGBB}, {@link #DEFAULT_KNOB_COLOR} by default.
     */
    public int getKnobColor()
    {
        return knobColor;
    }

    /**
     * Returns a theme with other colors of a slider, every other value kept.
     *
     * @param trackArgb The color of the track, packed {@code 0xAARRGGBB}; its alpha is its opacity.
     * @param knobArgb The color of the knob, packed {@code 0xAARRGGBB}; its alpha is its opacity.
     * @return The new theme.
     */
    public UiTheme withSliderColors(int trackArgb, int knobArgb)
    {
        final UiTheme theme = new UiTheme(this);
        theme.trackColor = trackArgb;
        theme.knobColor = knobArgb;
        return theme;
    }

    /**
     * Returns the width of the knob of a slider.
     *
     * @return The width, in pixels at scale {@code 1}, drawn times the scale; {@value #DEFAULT_KNOB_WIDTH} by default.
     */
    public int getKnobWidth()
    {
        return knobWidth;
    }

    /**
     * Returns a theme with another width of the knob of a slider, every other value kept.
     *
     * @param pixels The width, in pixels at scale {@code 1}, drawn times the scale (at least {@code 1}).
     * @return The new theme.
     * @throws IllegalArgumentException If the width is below {@code 1}.
     */
    public UiTheme withKnobWidth(int pixels)
    {
        if (pixels < 1)
        {
            throw new IllegalArgumentException("Knob width below 1: " + pixels);
        }
        final UiTheme theme = new UiTheme(this);
        theme.knobWidth = pixels;
        return theme;
    }

    /**
     * Returns the color of the selected row of a list.
     *
     * @return The color, packed {@code 0xAARRGGBB}, {@link #DEFAULT_SELECTION_COLOR} by default, {@link #NO_FILL} for
     *         none.
     */
    public int getSelectionColor()
    {
        return selectionColor;
    }

    /**
     * Returns a theme with another color of the selected row of a list, every other value kept.
     *
     * @param argb The color, packed {@code 0xAARRGGBB}, its alpha being its opacity; {@link #NO_FILL} for none.
     * @return The new theme.
     */
    public UiTheme withSelectionColor(int argb)
    {
        final UiTheme theme = new UiTheme(this);
        theme.selectionColor = argb;
        return theme;
    }

    /**
     * Returns the image of a state, without the fallback to the image of {@link WidgetState#NORMAL}.
     *
     * @param state The state (never {@code null}).
     * @return The image, {@code null} for none (the default).
     * @throws IllegalArgumentException If the state is {@code null}.
     */
    public NineSlice getImage(WidgetState state)
    {
        return images[indexOf(state)];
    }

    /**
     * Returns a theme with an image for a state, drawn in place of its fill, every other value kept.
     *
     * @param state The state (never {@code null}).
     * @param image The image, acquired by each screen created with the theme (never {@code null}).
     * @return The new theme.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public UiTheme withImage(WidgetState state, NineSlice image)
    {
        final int index = indexOf(state);
        Widget.checkNotNull(image, NAME_IMAGE);
        final UiTheme theme = new UiTheme(this);
        theme.images[index] = image;
        return theme;
    }

    /**
     * Returns the color of the key hint of an image button.
     *
     * @return The color, packed {@code 0xAARRGGBB}, {@link #DEFAULT_HINT_COLOR} by default.
     */
    public int getHintColor()
    {
        return hintColor;
    }

    /**
     * Returns a theme with another color of the key hint of an image button, every other value kept.
     *
     * @param argb The color, packed {@code 0xAARRGGBB}, which tints the glyphs; its alpha is its opacity.
     * @return The new theme.
     */
    public UiTheme withHintColor(int argb)
    {
        final UiTheme theme = new UiTheme(this);
        theme.hintColor = argb;
        return theme;
    }

    /**
     * Returns the tint of the icon of a disabled image button.
     *
     * @return The tint, packed {@code 0xAARRGGBB}, multiplied with the pixels of the icon,
     *         {@link #DEFAULT_DISABLED_ICON_TINT} by default.
     */
    public int getDisabledIconTint()
    {
        return disabledIconTint;
    }

    /**
     * Returns a theme with another tint of the icon of a disabled image button, every other value kept.
     *
     * @param argb The tint, packed {@code 0xAARRGGBB}, multiplied with the pixels of the icon; its alpha is its
     *            opacity.
     * @return The new theme.
     */
    public UiTheme withDisabledIconTint(int argb)
    {
        final UiTheme theme = new UiTheme(this);
        theme.disabledIconTint = argb;
        return theme;
    }

    /**
     * Returns the fill color of a tooltip box.
     *
     * @return The color, packed {@code 0xAARRGGBB}, {@link #DEFAULT_TOOLTIP_COLOR} by default, {@link #NO_FILL} for
     *         none.
     */
    public int getTooltipColor()
    {
        return tooltipColor;
    }

    /**
     * Returns a theme with another fill color of a tooltip box, every other value kept.
     *
     * @param argb The color, packed {@code 0xAARRGGBB}, its alpha being its opacity; {@link #NO_FILL} for none.
     * @return The new theme.
     */
    public UiTheme withTooltipColor(int argb)
    {
        final UiTheme theme = new UiTheme(this);
        theme.tooltipColor = argb;
        return theme;
    }

    /**
     * Returns the image of a tooltip box.
     *
     * @return The image, {@code null} for none (the default).
     */
    public NineSlice getTooltipImage()
    {
        return tooltipImage;
    }

    /**
     * Returns a theme with an image for the tooltip box, drawn in place of its fill, every other value kept.
     *
     * @param image The image, acquired by each screen created with the theme (never {@code null}).
     * @return The new theme.
     * @throws IllegalArgumentException If the image is {@code null}.
     */
    public UiTheme withTooltipImage(NineSlice image)
    {
        Widget.checkNotNull(image, NAME_IMAGE);
        final UiTheme theme = new UiTheme(this);
        theme.tooltipImage = image;
        return theme;
    }

    /**
     * Returns the fill color of the frame of a page.
     *
     * @return The color, packed {@code 0xAARRGGBB}, {@link #DEFAULT_FRAME_COLOR} by default, {@link #NO_FILL} for none.
     */
    public int getFrameColor()
    {
        return frameColor;
    }

    /**
     * Returns a theme with a fill color of the frame of a page, every other value kept.
     *
     * @param argb The color, packed {@code 0xAARRGGBB}, {@link #NO_FILL} for none.
     * @return The new theme.
     */
    public UiTheme withFrameColor(int argb)
    {
        final UiTheme theme = new UiTheme(this);
        theme.frameColor = argb;
        return theme;
    }

    /**
     * Returns the image of the frame of a page.
     *
     * @return The nine-slice drawn in place of its fill, {@code null} for none (the default).
     */
    public NineSlice getFrameImage()
    {
        return frameImage;
    }

    /**
     * Returns a theme with an image of the frame of a page, every other value kept: drawn over the frame in place of
     * its fill, its borders times the scale of the theme.
     *
     * @param image The nine-slice (never {@code null}).
     * @return The new theme.
     * @throws IllegalArgumentException If the image is {@code null}.
     */
    public UiTheme withFrameImage(NineSlice image)
    {
        Widget.checkNotNull(image, NAME_IMAGE);
        final UiTheme theme = new UiTheme(this);
        theme.frameImage = image;
        return theme;
    }

    /**
     * Returns the color of the back of a gauge.
     *
     * @return The color, packed {@code 0xAARRGGBB}, {@link #DEFAULT_GAUGE_BACK_COLOR} by default, {@link #NO_FILL} for
     *         none.
     */
    public int getGaugeBackColor()
    {
        return gaugeBackColor;
    }

    /**
     * Returns the color of the filled part of a gauge without color of its own.
     *
     * @return The color, packed {@code 0xAARRGGBB}, {@link #DEFAULT_GAUGE_COLOR} by default, {@link #NO_FILL} for none.
     */
    public int getGaugeColor()
    {
        return gaugeColor;
    }

    /**
     * Returns a theme with other colors of a gauge, every other value kept.
     *
     * @param backArgb The color of the back of the bar, packed {@code 0xAARRGGBB}, its alpha being its opacity;
     *            {@link #NO_FILL} for none.
     * @param gaugeArgb The color of the filled part of a gauge without color of its own, packed {@code 0xAARRGGBB},
     *            its alpha being its opacity; {@link #NO_FILL} for none.
     * @return The new theme.
     */
    public UiTheme withGaugeColors(int backArgb, int gaugeArgb)
    {
        final UiTheme theme = new UiTheme(this);
        theme.gaugeBackColor = backArgb;
        theme.gaugeColor = gaugeArgb;
        return theme;
    }
}
