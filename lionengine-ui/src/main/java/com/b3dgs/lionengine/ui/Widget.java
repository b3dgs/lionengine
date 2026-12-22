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

import com.b3dgs.lionengine.graphics.TextAlign;

/**
 * The state every widget shares: an id, a rectangle, a label, a value text, enabled and visible (REQ-UI-005, ADR-0198
 * decision 6, ADR-0201, ADR-0207, ADR-0216, ADR-0276).
 *
 * <p>
 * Id: a non-empty text given at creation, unique among the widgets of a screen ({@link Page#add(Widget)} refuses a
 * duplicate); the listener tells widgets apart by their id or by reference. Rectangle: its top-left corner and its size
 * in whole pixels of the logical frame, origin top-left, Y down, sizes at least {@code 1}; {@code (0, 0, 1, 1)} until
 * the game sets it ({@link #setBounds(int, int, int, int)}) or a page places it ({@link Page#column(int, int, int, int,
 * int)}, {@link Page#row(int, int, int, int, int)}). Label: drawn at the left of the rectangle; value text: drawn at
 * its right edge (a key name, a resolution), empty by default; both are read at each frame and never copied, so that a
 * game may change a reused {@link StringBuilder}, and an empty text draws nothing.
 * </p>
 *
 * <p>
 * Enabled ({@code true} by default): a disabled widget is drawn in the disabled look and skipped by the focus.
 * Visible ({@code true} by default): a hidden widget is neither drawn nor focusable nor pressed. A widget made disabled
 * or hidden while focused passes the focus on at the next update of its screen ({@link UiScreen}).
 * </p>
 *
 * <p>
 * The widgets of the module are {@link Label}, {@link Button} and {@link ImageButton}, the value widgets
 * {@link Toggle}, {@link Choice}, {@link Slider} and {@link Stepper}, whose value text is the text of their value
 * (given by the game for a stepper), the list {@link ListBox}, which draws its rows in place of its label and value
 * text, and the bar {@link Gauge}; a game makes its own by extending {@link CustomWidget} (ADR-0467). A widget belongs
 * to one page once added to it, until the page is cleared ({@link Page#clear()}); it owns nothing. Runtime thread only.
 * </p>
 *
 * <p>
 * Every widget may have a tooltip text ({@link #setTooltip(CharSequence)}) and a shortcut code
 * ({@link #setShortcut(int)}), unique in its page (REQ-UI-007, ADR-0276).
 * </p>
 *
 * @since 11.0.0
 */
public abstract class Widget
{
    /** Shortcut code meaning none, the default. */
    public static final int NO_SHORTCUT = 0;

    /** Number of directions. */
    private static final int DIRECTIONS = Direction.values().length;
    /** Empty text. */
    private static final String EMPTY = "";
    /** Name of the label, for the messages. */
    private static final String NAME_LABEL = "Label";
    /** Marker drawn before the value text of a focused value widget. */
    private static final String MARKER_BEFORE = "<";
    /** Marker drawn after the value text of a focused value widget. */
    private static final String MARKER_AFTER = ">";
    /** Distance between a value text and its markers, in pixels at scale {@code 1}. */
    private static final int MARKER_GAP = 5;
    /** End of the message of a {@code null} argument. */
    private static final String ERROR_NULL = " must not be null";

    /**
     * Checks that an argument is not {@code null}.
     *
     * @param value The argument.
     * @param name The name of the argument, for the message.
     * @throws IllegalArgumentException If the argument is {@code null}.
     */
    static void checkNotNull(Object value, String name)
    {
        if (value == null)
        {
            throw new IllegalArgumentException(name + ERROR_NULL);
        }
    }

    /**
     * Checks a size.
     *
     * @param width The width.
     * @param height The height.
     * @throws IllegalArgumentException If a size is below {@code 1}.
     */
    static void checkSize(int width, int height)
    {
        if (width < 1 || height < 1)
        {
            throw new IllegalArgumentException("Size below 1: " + width + " x " + height);
        }
    }

    /**
     * Tells whether a text is empty, without {@code CharSequence.isEmpty()}, which Android has only from API 35
     * (ADR-0044).
     *
     * @param text The text, read as it is now.
     * @return {@code true} if it has no character.
     */
    static boolean isEmpty(CharSequence text)
    {
        return EMPTY.contentEquals(text);
    }

    /** The id, unique in the screen. */
    private final String id;
    /** The target of the link of each direction, by ordinal, {@code null} for none. */
    private final Widget[] links = new Widget[DIRECTIONS];
    /** The left edge, in pixels of the logical frame. */
    private int x;
    /** The top edge, in pixels of the logical frame. */
    private int y;
    /** The width, in pixels. */
    private int width = 1;
    /** The height, in pixels. */
    private int height = 1;
    /** The label, read at each frame. */
    private CharSequence label;
    /** The value text, read at each frame. */
    private CharSequence valueText = EMPTY;
    /** {@code true} if enabled. */
    private boolean enabled = true;
    /** {@code true} if visible. */
    private boolean visible = true;
    /** The tooltip text, read at each frame, empty for none. */
    private CharSequence tooltip = EMPTY;
    /** The shortcut code, {@link #NO_SHORTCUT} for none. */
    private int shortcut = NO_SHORTCUT;
    /** The space left before the widget when its page places it in a line, in pixels. */
    private int gapBefore;
    /** The page of the widget, {@code null} until added to one. */
    private Page page;
    /** {@code true} once the rectangle was set. */
    private boolean placed;

    /**
     * Creates an enabled, visible widget at {@code (0, 0)} of size {@code 1} by {@code 1}, without value text.
     *
     * @param id The id, unique in the screen (never {@code null}, not empty).
     * @param label The label, read at each frame (never {@code null}, may be empty).
     * @throws IllegalArgumentException If the id is {@code null} or empty, or the label is {@code null}.
     */
    Widget(String id, CharSequence label)
    {
        super();

        checkNotNull(id, "Id");
        if (id.isEmpty())
        {
            throw new IllegalArgumentException("Id must not be empty");
        }
        checkNotNull(label, NAME_LABEL);
        this.id = id;
        this.label = label;
    }

    /**
     * Returns the id.
     *
     * @return The id, unique in the screen.
     */
    public final String getId()
    {
        return id;
    }

    /**
     * Returns the left edge.
     *
     * @return The left edge, in pixels of the logical frame relative to the viewport.
     */
    public final int getX()
    {
        return x;
    }

    /**
     * Returns the top edge.
     *
     * @return The top edge, in pixels of the logical frame relative to the viewport, Y down.
     */
    public final int getY()
    {
        return y;
    }

    /**
     * Returns the width.
     *
     * @return The width, in pixels (at least {@code 1}).
     */
    public final int getWidth()
    {
        return width;
    }

    /**
     * Returns the height.
     *
     * @return The height, in pixels (at least {@code 1}).
     */
    public final int getHeight()
    {
        return height;
    }

    /**
     * Sets the rectangle.
     *
     * @param x The left edge, in pixels of the logical frame relative to the viewport.
     * @param y The top edge, in pixels of the logical frame relative to the viewport, Y down.
     * @param width The width, in pixels (at least {@code 1}).
     * @param height The height, in pixels (at least {@code 1}).
     * @throws IllegalArgumentException If a size is below {@code 1}, or if the track of a {@link Slider} of a page
     *             would be narrower than {@code 1} pixel; nothing changes then.
     */
    public final void setBounds(int x, int y, int width, int height)
    {
        checkSize(width, height);
        checkWidth(page, width);
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        placed = true;
    }

    /**
     * Returns the space left before the widget in a column or a row.
     *
     * @return The space added to the spacing of the page, in pixels, {@code 0} by default.
     */
    public final int getGapBefore()
    {
        return gapBefore;
    }

    /**
     * Sets the space left before the widget, besides the spacing of the page, when a page places it in a column or a
     * row: a separation between two groups of options ({@link Page#column(int, int, int, int, int)}, ADR-0467). Nothing
     * is left before the first visible widget. Takes effect the next time the page is placed ({@link Page#layout()}).
     *
     * @param pixels The space above the widget in a column, on its left in a row, in pixels (at least {@code 0}).
     * @throws IllegalArgumentException If the space is negative; nothing changes then.
     */
    public final void setGapBefore(int pixels)
    {
        if (pixels < 0)
        {
            throw new IllegalArgumentException("Gap negative: " + pixels);
        }
        gapBefore = pixels;
    }

    /**
     * Returns the label.
     *
     * @return The label, drawn at the left of the rectangle.
     */
    public final CharSequence getLabel()
    {
        return label;
    }

    /**
     * Sets the label.
     *
     * @param label The label, read at each frame and never copied (never {@code null}, may be empty).
     * @throws IllegalArgumentException If the label is {@code null}.
     */
    public final void setLabel(CharSequence label)
    {
        checkNotNull(label, NAME_LABEL);
        this.label = label;
    }

    /**
     * Returns the value text.
     *
     * @return The value text, drawn at the right edge of the rectangle, empty for none.
     */
    public final CharSequence getValueText()
    {
        refreshValueText();
        return valueText;
    }

    /**
     * Sets the value text.
     *
     * @param text The value text (a key name, a resolution), read at each frame and never copied (never {@code null},
     *            empty for none).
     * @throws IllegalArgumentException If the text is {@code null}.
     */
    public final void setValueText(CharSequence text)
    {
        checkNotNull(text, "Value text");
        valueText = text;
    }

    /**
     * Tells whether the widget is enabled.
     *
     * @return {@code true} if enabled, the default.
     */
    public final boolean isEnabled()
    {
        return enabled;
    }

    /**
     * Enables or disables the widget. A disabled widget is drawn in the disabled look and skipped by the focus; if it
     * is focused, the focus passes on at the next update of its screen.
     *
     * @param enabled {@code true} to enable, {@code false} to disable.
     */
    public final void setEnabled(boolean enabled)
    {
        this.enabled = enabled;
    }

    /**
     * Tells whether the widget is visible.
     *
     * @return {@code true} if visible, the default.
     */
    public final boolean isVisible()
    {
        return visible;
    }

    /**
     * Shows or hides the widget. A hidden widget is neither drawn nor focusable nor pressed; if it is focused, the
     * focus passes on at the next update of its screen.
     *
     * @param visible {@code true} to show, {@code false} to hide.
     */
    public final void setVisible(boolean visible)
    {
        this.visible = visible;
    }

    /**
     * Returns the tooltip text.
     *
     * @return The text shown in a box near the widget, empty for none (the default).
     */
    public final CharSequence getTooltip()
    {
        return tooltip;
    }

    /**
     * Sets the tooltip text, shown for the widget under a hovering mouse after the tooltip delay of its screen, or for
     * a finger held still on it as long, enabled or disabled ({@link UiScreen}).
     *
     * @param text The text, read at each frame and never copied (never {@code null}, empty for none); {@code '\n'}
     *            breaks a line.
     * @throws IllegalArgumentException If the text is {@code null}.
     */
    public final void setTooltip(CharSequence text)
    {
        checkNotNull(text, "Tooltip");
        tooltip = text;
    }

    /**
     * Returns the shortcut code.
     *
     * @return The code chosen by the game, {@link #NO_SHORTCUT} for none (the default).
     */
    public final int getShortcut()
    {
        return shortcut;
    }

    /**
     * Sets the shortcut code: a code of {@link UiInput#addShortcut(int)} activates the widget as {@code confirm} would,
     * when it is enabled, visible and on the top page of its screen, without moving the focus ({@link UiScreen}).
     *
     * @param code The code chosen by the game (its key codes, for example), {@link #NO_SHORTCUT} for none.
     * @throws IllegalArgumentException If another widget of its page has the same code; nothing changes then.
     */
    public final void setShortcut(int code)
    {
        if (page != null)
        {
            page.checkShortcut(this, code);
        }
        shortcut = code;
    }

    /**
     * Tells whether the widget may take the focus now.
     *
     * @return {@code true} if it is of a kind that takes the focus (not a {@link Label}), enabled and visible.
     */
    public final boolean isFocusable()
    {
        return enabled && visible && canFocus();
    }

    /**
     * Returns the page of the widget.
     *
     * @return The page it was added to, {@code null} if not added yet, or once its page was cleared.
     */
    public final Page getPage()
    {
        return page;
    }

    /**
     * Tells whether a widget of this kind takes the focus.
     *
     * @return {@code true} if it does.
     */
    abstract boolean canFocus();

    /**
     * Returns the page the widget opens when activated.
     *
     * @return The page, {@code null} for none: a {@link Button} given a page returns it.
     */
    Page target()
    {
        return null;
    }

    /**
     * Activates the widget, on {@code confirm} while it is focused or on the release of the pointer over it.
     *
     * @param screen The screen whose update activates it.
     */
    abstract void activate(UiScreen screen);

    /**
     * Changes the value by a direction across the axis of the page, the focus being on the widget and no link set for
     * the direction.
     *
     * @param direction The direction.
     * @param pressed {@code true} for the move of the press of the direction, {@code false} for a repeat.
     * @return {@code true} if the value changed: nothing changes for a widget without value.
     */
    boolean shift(Direction direction, boolean pressed)
    {
        return false;
    }

    /**
     * Tells whether a direction goes to the widget before the page moves the focus, whatever the axis of the page.
     *
     * @param direction The direction.
     * @return {@code true} for {@link Direction#UP} and {@link Direction#DOWN} of a {@link ListBox}: the direction
     *         moves its selection, and leaves it by the rule of the page only at its ends.
     */
    boolean selects(Direction direction)
    {
        return false;
    }

    /**
     * Records the press of the pointer that captured the widget.
     *
     * @param px The horizontal position of the pointer, in pixels of the logical frame.
     * @param py The vertical position of the pointer, in pixels of the logical frame, Y down.
     */
    void pressAt(double px, double py)
    {
        // Nothing to record for a widget without rows
    }

    /**
     * Follows the pointer while the widget is captured: sets the value of a slider, scrolls the rows of a list.
     *
     * @param px The horizontal position of the pointer, in pixels of the logical frame.
     * @param py The vertical position of the pointer, in pixels of the logical frame, Y down.
     * @param theme The theme of the screen.
     * @return {@code true} if the value changed: nothing changes for a widget without value.
     */
    boolean drag(double px, double py, UiTheme theme)
    {
        return false;
    }

    /**
     * Makes one move of the press that captured the widget, at the press and at each repeat of a held press: steps
     * the value of a {@link Stepper} by the part pressed.
     *
     * @param px The horizontal position of the pointer, in pixels of the logical frame.
     * @param py The vertical position of the pointer, in pixels of the logical frame, Y down.
     * @return {@code true} if the value changed: nothing changes for a widget without a held press.
     */
    boolean hold(double px, double py)
    {
        return false;
    }

    /**
     * Ends the gesture of the pointer released over the captured widget: activates it as {@code confirm} does, unless
     * the widget decides otherwise (a {@link ListBox} activates the row of the press, if not dragged).
     *
     * @param screen The screen whose update releases it.
     * @param px The horizontal position of the pointer, in pixels of the logical frame.
     * @param py The vertical position of the pointer, in pixels of the logical frame, Y down.
     */
    void releaseAt(UiScreen screen, double px, double py)
    {
        activate(screen);
    }

    /**
     * Scrolls the widget by the wheel, the pointer being over it.
     *
     * @param rows The rows, positive down.
     */
    void scroll(int rows)
    {
        // Only a list scrolls
    }

    /**
     * Tells the listener of the screen that the player changed the value of the widget.
     *
     * @param listener The listener.
     */
    void notifyChange(UiListener listener)
    {
        listener.onChanged(this);
    }

    /**
     * Writes the value text again before it is read, for a widget that reads its value from a source.
     */
    void refreshValueText()
    {
        // The value text of most widgets is set at each change
    }

    /**
     * Acquires the images the widget draws, when its page opens.
     *
     * @param canvas The canvas of the screen, to acquire icons only: nothing is drawn yet.
     */
    void prepare(WidgetCanvas canvas)
    {
        // Most widgets draw no icon
    }

    /**
     * Draws the widget over the image or the fill of its state: by default its label at the padding from the left edge,
     * its value text at the padding from the right edge, both centered vertically in the text color of the state, and
     * the value markers of the theme around the value text of a value widget drawn focused or pressed.
     *
     * @param canvas The canvas.
     * @param state The state of the widget.
     */
    void draw(WidgetCanvas canvas, WidgetState state)
    {
        final UiTheme theme = canvas.getTheme();
        final int padding = theme.getPadding();
        final int top = canvas.getTextTop(y, height);
        final int right = x + width - padding;
        final int color = theme.getTextColor(state);
        final CharSequence value = getValueText();
        canvas.drawText(label, x + padding, top, TextAlign.LEFT, color);
        canvas.drawText(value, right, top, TextAlign.RIGHT, color);
        final boolean highlighted = state == WidgetState.FOCUSED || state == WidgetState.PRESSED;
        if (highlighted && theme.hasMarkers() && hasValueMarkers())
        {
            final int gap = MARKER_GAP * theme.getScale();
            final int before = right - canvas.getTextWidth(value) - gap;
            canvas.drawText(MARKER_BEFORE, before, top, TextAlign.RIGHT, theme.getMarkerColor());
            canvas.drawText(MARKER_AFTER, right + gap, top, TextAlign.LEFT, theme.getMarkerColor());
        }
    }

    /**
     * Tells whether the value markers of the theme are drawn around the value text while the widget is focused.
     *
     * @return {@code true} for a value widget.
     */
    boolean hasValueMarkers()
    {
        return false;
    }

    /**
     * Checks a width before the widget is placed.
     *
     * @param target The page of the widget, {@code null} if not added to one yet.
     * @param newWidth The width, at least {@code 1}.
     * @throws IllegalArgumentException If the widget cannot be drawn at that width; nothing changes then.
     */
    void checkWidth(Page target, int newWidth)
    {
        // Every width of at least 1 is drawable
    }

    /**
     * Tells whether the rectangle was set.
     *
     * @return {@code true} once placed by {@link #setBounds(int, int, int, int)} or a page.
     */
    final boolean isPlaced()
    {
        return placed;
    }

    /**
     * Sets the page of the widget, once added.
     *
     * @param page The page.
     */
    final void setPage(Page page)
    {
        this.page = page;
    }

    /**
     * Takes the widget out of its page: it has no page and no link, and keeps the rest.
     */
    final void detach()
    {
        page = null;
        for (int i = 0; i < DIRECTIONS; i++)
        {
            links[i] = null;
        }
    }

    /**
     * Returns the target of the link of a direction.
     *
     * @param direction The direction.
     * @return The widget the focus goes to, {@code null} for no link.
     */
    final Widget getLink(Direction direction)
    {
        return links[direction.ordinal()];
    }

    /**
     * Sets the target of the link of a direction.
     *
     * @param direction The direction.
     * @param target The widget the focus goes to.
     */
    final void setLink(Direction direction, Widget target)
    {
        links[direction.ordinal()] = target;
    }

    /**
     * Checks whether a point lies in the rectangle, the left and top edges in, the right and bottom edges out.
     *
     * @param px The horizontal position, in pixels of the logical frame.
     * @param py The vertical position, in pixels of the logical frame, Y down.
     * @return {@code true} if the point lies in the rectangle.
     */
    final boolean contains(double px, double py)
    {
        final double left = x;
        final double top = y;
        final boolean horizontal = px >= left && px < left + width;
        return horizontal && py >= top && py < top + height;
    }
}
