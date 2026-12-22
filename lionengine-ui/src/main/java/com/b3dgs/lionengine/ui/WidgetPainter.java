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

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;

/**
 * Draws the widgets of a {@link UiScreen}: the image or the fill of each widget, the icon and the key hint of an
 * {@link ImageButton}, the rows of a {@link ListBox}, the bar and the centered label of a {@link Gauge}, the parts and
 * the centered value text of a {@link Stepper}, the texts, the
 * value markers and the slider of another widget, as the class documentation of the screen describes.
 * Holds the images of the icons drawn, released at the close.
 */
final class WidgetPainter implements AutoCloseable
{
    /** Marker drawn before the value text of a focused value widget. */
    private static final String MARKER_BEFORE = "<";
    /** Marker drawn after the value text of a focused value widget. */
    private static final String MARKER_AFTER = ">";
    /** Distance between a value text and its markers, in pixels at scale {@code 1}. */
    private static final int MARKER_GAP = 5;

    /** The theme. */
    private final UiTheme theme;
    /** The shapes of the fills, owned by the screen. */
    private final Shapes shapes;
    /** The images of the theme, owned by the screen. */
    private final ThemeImages images;
    /** The images of the icons drawn. */
    private final IconImages icons;
    /** The style of the texts, at the scale of the theme on the layer above the fills. */
    private final TextStyle style = new TextStyle();

    /**
     * Creates the painter of a screen.
     *
     * @param theme The theme of the screen.
     * @param shapes The shapes of the screen, on the layer of the fills while drawing.
     * @param images The images of the theme of the screen.
     * @param cache The image cache of the game, from which the images of the icons are acquired.
     */
    WidgetPainter(UiTheme theme, Shapes shapes, ThemeImages images, ImageCache cache)
    {
        super();

        this.theme = theme;
        this.shapes = shapes;
        this.images = images;
        icons = new IconImages(cache);
    }

    /**
     * Adds the image or the fill of a widget, then the rows of a list or the texts of another widget.
     *
     * @param commands The command buffer.
     * @param widget The widget.
     * @param state The state of the widget.
     */
    void draw(CommandBuffer commands, Widget widget, WidgetState state)
    {
        final int layer = shapes.getLayer();
        style.scale(theme.getScale()).layer(layer + 1);
        final boolean imaged = images.draw(commands, state, widget, layer);
        if (!imaged || !images.hasOwn(state))
        {
            fill(commands, widget, widget.getY(), widget.getHeight(), theme.getFillColor(state));
        }
        switch (widget)
        {
            case final ImageButton button -> icons.draw(commands, button, state, theme, layer);
            case final ListBox list -> renderList(commands, list, state);
            case final Gauge gauge -> renderGauge(commands, gauge, state);
            case final Stepper stepper -> renderStepper(commands, stepper, state);
            default -> renderTexts(commands, widget, state);
        }
    }

    /**
     * Fills a band of the width of a widget, unless the color is {@link UiTheme#NO_FILL}.
     *
     * @param commands The command buffer.
     * @param widget The widget.
     * @param top The top edge of the band.
     * @param height The height of the band.
     * @param argb The color.
     */
    private void fill(CommandBuffer commands, Widget widget, int top, int height, int argb)
    {
        if (argb != UiTheme.NO_FILL)
        {
            final int x = widget.getX();
            final int width = widget.getWidth();
            shapes.color(argb).fillRectangle(commands, (float) x, (float) top, (float) width, (float) height);
        }
    }

    /**
     * Adds the bar of a gauge inside its padding on the layer of the fills, its back then its filled part from the
     * left, and its label centered over it on the layer of the texts. A gauge no wider or higher than twice the
     * padding draws no bar.
     *
     * @param commands The command buffer.
     * @param gauge The gauge.
     * @param state The state of the gauge.
     */
    private void renderGauge(CommandBuffer commands, Gauge gauge, WidgetState state)
    {
        final int padding = theme.getPadding();
        final int barX = gauge.getX() + padding;
        final int barY = gauge.getY() + padding;
        final int barWidth = gauge.getWidth() - 2 * padding;
        final int barHeight = gauge.getHeight() - 2 * padding;
        if (barWidth > 0 && barHeight > 0)
        {
            fillBar(commands, barX, barY, barWidth, barHeight, theme.getGaugeBackColor());
            int color = gauge.getColor();
            if (color == Gauge.THEME_COLOR)
            {
                color = theme.getGaugeColor();
            }
            fillBar(commands, barX, barY, gauge.getFillWidth(barWidth), barHeight, color);
        }
        final BitmapFont font = theme.getFont();
        final int scale = theme.getScale();
        final int center = gauge.getX() + Math.floorDiv(gauge.getWidth(), 2);
        final int top = gauge.getY() + Math.floorDiv(gauge.getHeight() - font.getLineHeight() * scale, 2);
        style.align(TextAlign.CENTER).tint(theme.getTextColor(state));
        font.draw(commands, gauge.getLabel(), center, top, style);
    }

    /**
     * Adds the label of a stepper, its value text centered between its parts, and its {@code -} and {@code +} parts
     * on the layer of the fills: each a filled rectangle in the track color with its sign in the knob color, inverted
     * for the part pressed while the stepper is drawn pressed, the sign in the disabled text color for a disabled
     * stepper.
     *
     * @param commands The command buffer.
     * @param stepper The stepper.
     * @param state The state of the stepper.
     */
    private void renderStepper(CommandBuffer commands, Stepper stepper, WidgetState state)
    {
        final int partWidth = stepper.getPartWidth();
        final int minusX = stepper.getControlX();
        final int plusX = stepper.getX() + stepper.getWidth() - partWidth;
        int pressed = Stepper.NO_PART;
        if (state == WidgetState.PRESSED)
        {
            pressed = stepper.getPressedPart();
        }
        renderPart(commands, stepper, minusX, Stepper.MINUS, pressed, state);
        renderPart(commands, stepper, plusX, Stepper.PLUS, pressed, state);
        final BitmapFont font = theme.getFont();
        final int scale = theme.getScale();
        final int top = stepper.getY() + Math.floorDiv(stepper.getHeight() - font.getLineHeight() * scale, 2);
        final int center = Math.floorDiv(minusX + partWidth + plusX, 2);
        final double labelX = (double) stepper.getX() + theme.getPadding();
        style.tint(theme.getTextColor(state));
        font.draw(commands, stepper.getLabel(), labelX, top, style.align(TextAlign.LEFT));
        font.draw(commands, stepper.getValueText(), center, top, style.align(TextAlign.CENTER));
    }

    /**
     * Adds a part of a stepper: its filled rectangle then its sign, a bar of {@code scale} pixels thick, crossed by a
     * vertical bar for the {@code +}.
     *
     * @param commands The command buffer.
     * @param stepper The stepper.
     * @param left The left edge of the part.
     * @param part {@link Stepper#MINUS} or {@link Stepper#PLUS}.
     * @param pressed The part pressed while the stepper is drawn pressed, {@link Stepper#NO_PART} for none.
     * @param state The state of the stepper.
     */
    private void renderPart(CommandBuffer commands, Stepper stepper, int left, int part, int pressed,
                            WidgetState state)
    {
        int fill = theme.getTrackColor();
        int sign = theme.getKnobColor();
        if (part == pressed)
        {
            fill = theme.getKnobColor();
            sign = theme.getTrackColor();
        }
        else if (state == WidgetState.DISABLED)
        {
            sign = theme.getTextColor(state);
        }
        final int width = stepper.getPartWidth();
        final int top = stepper.getY();
        final int height = stepper.getHeight();
        shapes.color(fill).fillRectangle(commands, (float) left, (float) top, (float) width, (float) height);
        final int side = Math.min(width, height);
        final int thickness = Math.min(theme.getScale(), side);
        final int length = Math.clamp(side / 2, thickness, side);
        final int barLeft = left + Math.floorDiv(width - length, 2);
        final int barTop = top + Math.floorDiv(height - thickness, 2);
        shapes.color(sign).fillRectangle(commands, (float) barLeft, (float) barTop, (float) length, (float) thickness);
        if (part == Stepper.PLUS)
        {
            final int crossLeft = left + Math.floorDiv(width - thickness, 2);
            final int crossTop = top + Math.floorDiv(height - length, 2);
            shapes.color(sign)
                  .fillRectangle(commands, (float) crossLeft, (float) crossTop, (float) thickness, (float) length);
        }
    }

    /**
     * Fills a rectangle of a gauge, unless it is empty or the color is {@link UiTheme#NO_FILL}.
     *
     * @param commands The command buffer.
     * @param x The left edge.
     * @param y The top edge.
     * @param width The width, nothing drawn below {@code 1}.
     * @param height The height.
     * @param argb The color.
     */
    private void fillBar(CommandBuffer commands, int x, int y, int width, int height, int argb)
    {
        if (width > 0 && argb != UiTheme.NO_FILL)
        {
            shapes.color(argb).fillRectangle(commands, (float) x, (float) y, (float) width, (float) height);
        }
    }

    /**
     * Adds the label and the value text of a widget, the track and the knob of a slider, and the value markers.
     *
     * @param commands The command buffer.
     * @param widget The widget.
     * @param state The state of the widget.
     */
    private void renderTexts(CommandBuffer commands, Widget widget, WidgetState state)
    {
        final int x = widget.getX();
        final int y = widget.getY();
        final int width = widget.getWidth();
        final int height = widget.getHeight();
        final BitmapFont font = theme.getFont();
        final int scale = theme.getScale();
        final int padding = theme.getPadding();
        final int top = y + Math.floorDiv(height - font.getLineHeight() * scale, 2);
        final int left = x + padding;
        final int right = x + width - padding;
        if (widget instanceof final Slider slider)
        {
            renderSlider(commands, slider, top);
        }
        final CharSequence value = widget.getValueText();
        style.tint(theme.getTextColor(state));
        font.draw(commands, widget.getLabel(), left, top, style.align(TextAlign.LEFT));
        font.draw(commands, value, right, top, style.align(TextAlign.RIGHT));
        if (theme.hasMarkers() && widget.hasValueMarkers() && isHighlighted(state))
        {
            final int gap = MARKER_GAP * scale;
            final int before = right - font.getWidth(value, scale) - gap;
            final int after = right + gap;
            style.tint(theme.getMarkerColor());
            font.draw(commands, MARKER_BEFORE, before, top, style.align(TextAlign.RIGHT));
            font.draw(commands, MARKER_AFTER, after, top, style.align(TextAlign.LEFT));
        }
    }

    /**
     * Adds the visible rows of a list: the selection fill over the selected row on the layer of the fills, and the text
     * of each row on the layer above.
     *
     * @param commands The command buffer.
     * @param list The list.
     * @param state The state of the list.
     */
    private void renderList(CommandBuffer commands, ListBox list, WidgetState state)
    {
        final int first = list.getFirstVisible();
        final int selected = list.getSelected();
        final int shown = Math.min(list.getVisibleRows(), list.getRows().size() - first);
        final int rowHeight = list.getRowHeight();
        final BitmapFont font = theme.getFont();
        final int scale = theme.getScale();
        final int left = list.getX() + theme.getPadding();
        final int offset = Math.floorDiv(rowHeight - font.getLineHeight() * scale, 2);
        final int rowColor = getRowColor(state);
        style.align(TextAlign.LEFT);
        for (int rank = 0; rank < shown; rank++)
        {
            final int index = first + rank;
            final int top = list.getY() + rank * rowHeight;
            int color = rowColor;
            if (index == selected)
            {
                fill(commands, list, top, rowHeight, theme.getSelectionColor());
                color = theme.getTextColor(state);
            }
            final int textTop = top + offset;
            font.draw(commands, list.getRowText(index), left, textTop, style.tint(color));
        }
    }

    /**
     * Returns the text color of the rows of a list that are not selected.
     *
     * @param state The state of the list.
     * @return The disabled text color for a disabled list, the normal one otherwise.
     */
    private int getRowColor(WidgetState state)
    {
        final WidgetState rows;
        if (state == WidgetState.DISABLED)
        {
            rows = WidgetState.DISABLED;
        }
        else
        {
            rows = WidgetState.NORMAL;
        }
        return theme.getTextColor(rows);
    }

    /**
     * Tells whether a state is drawn with the value markers.
     *
     * @param state The state.
     * @return {@code true} for {@link WidgetState#FOCUSED} and {@link WidgetState#PRESSED}.
     */
    private static boolean isHighlighted(WidgetState state)
    {
        return state == WidgetState.FOCUSED || state == WidgetState.PRESSED;
    }

    /**
     * Adds the track and the knob of a slider on the layer of the fills.
     *
     * @param commands The command buffer.
     * @param slider The slider.
     * @param top The top of its texts, the top of the knob.
     */
    private void renderSlider(CommandBuffer commands, Slider slider, int top)
    {
        final int scale = theme.getScale();
        final int trackX = slider.getTrackX();
        final int trackWidth = slider.getTrackWidth(theme);
        final int trackY = slider.getY() + Math.floorDiv(slider.getHeight() - scale, 2);
        shapes.color(theme.getTrackColor())
              .fillRectangle(commands, (float) trackX, (float) trackY, (float) trackWidth, (float) scale);
        final int knobWidth = theme.getKnobWidth() * scale;
        final int knobX = trackX + slider.getKnobOffset(trackWidth) - Math.floorDiv(knobWidth, 2);
        final int knobHeight = theme.getFont().getLineHeight() * scale;
        shapes.color(theme.getKnobColor())
              .fillRectangle(commands, (float) knobX, (float) top, (float) knobWidth, (float) knobHeight);
    }

    /**
     * Releases the images of the icons drawn.
     */
    @Override
    public void close()
    {
        icons.close();
    }
}
