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
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.b3dgs.lionengine.ThreadConfinement;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceException;

/**
 * A stack of pages of widgets, driven by the {@link UiInput} the game fills each update and drawn as render commands:
 * focus navigation with the repeat of a held direction, activation by the keys and by the pointer, the page stack and
 * the listener, the values of the value widgets and the selection and scroll of the lists, the image buttons, the
 * tooltips, the shortcut codes, the gauges and the focus of a grid (REQ-UI-001 to REQ-UI-008, ADR-0198, ADR-0201,
 * ADR-0203, ADR-0207, ADR-0216, ADR-0222, ADR-0276, ADR-0281, ADR-0467).
 *
 * <p>
 * Pages: a {@link Page} belongs to the screen given at its creation, and the ids of the widgets of all its pages are
 * unique. {@link #open(Page)} puts a page on top of the stack (the game opens the first page so); a {@link Button}
 * given a page opens it when activated. Each opening gives the page the focus of its first focusable widget.
 * {@code back} closes the top page and gives the focus back to the widget that opened it, the page under it keeping its
 * focus when the game opened the page; {@code back} on the only page tells the listener
 * ({@link UiListener#onBack(Page)}), so that the game resumes, quits or opens a dialog. {@link #closePage()} closes the
 * top page as {@code back} does, for a button that goes back, the only page included: the stack is then empty, and the
 * screen draws and reads nothing until the game opens a page again. {@link #closePages()} goes back to the first page.
 * Only the top page is updated, and drawn alone unless it is an overlay ({@link Page#setOverlay(boolean)}): a dialog
 * over a page, the page under it drawn first; a dialog over the game, or in another theme, is a second screen.
 * </p>
 *
 * <p>
 * Update ({@link #update(UiInput, double)}, once per update step): in this order, a focused widget made disabled or
 * hidden passes the focus on (a page without focus takes its first focusable widget); the pointer is handled (below);
 * the shortcut codes of the input activate their widgets (below); the directions held move the focus (the rules of
 * {@link Page}), the last direction pressed moving once on the step where it is first held, then once at the repeat
 * delay ({@value #DEFAULT_REPEAT_DELAY} s by default) and once at each
 * repeat interval ({@value #DEFAULT_REPEAT_INTERVAL} s by default) after it while it stays held, in the seconds given
 * to the updates (a paused overlay menu still counts the steps the game gives it); a step that reaches several repeat
 * instants makes one move per instant, and releasing the last direction pressed stops the repeat until a new press,
 * even while another direction stays held; {@code confirm} activates the focused widget; {@code back} goes back; the
 * focus is checked again.
 * </p>
 *
 * <p>
 * Pointer (ADR-0198 decision 4, ADR-0203), read only inside the frame, but for the release of a press the screen took:
 * a finger lifted is outside the frame at that step, and the widget is read under its last position (ADR-0467). The
 * widget under the pointer is the visible widget of the top page whose rectangle holds it (left and top edges in, right
 * and bottom edges out), the last in the order of the page when several overlap. A primary press on a focusable widget
 * captures it and gives it the focus; the release over the same widget activates it, as {@code confirm} does, and a
 * release elsewhere activates nothing (sliding off cancels). A press and its release in one step are a tap, which
 * activates. A captured widget is drawn pressed while the pointer is over it. The capture ends at the release, at a
 * step where the primary button is neither held nor released, at a new press, and, without activation, when its widget
 * is no longer focusable or no longer on the top page; a capture ended so keeps the gesture until the release. When the
 * input says the pointer hovers (a mouse), the focus goes to the focusable widget the pointer enters, the listener
 * being told; the focus stays when the pointer leaves the widgets, and does not follow the pointer while a widget is
 * captured. A finger moves the focus by its presses only. The focus is drawn after a direction, {@code confirm} or a
 * hover, and hidden after a press without hover, until the next of them, so that a touch menu shows no highlight left
 * behind. The update returns {@code true} when the pointer was over a visible widget of the top page or over its frame
 * at the start of the step, or when a gesture of the screen (a capture, or a capture ended before its release) was in
 * progress during the step, the step of its release included: the game then ignores that press for its world.
 * </p>
 *
 * <p>
 * Value widgets (ADR-0207): a direction across the axis of the page, without a link of the focused widget for it, goes
 * to the focused widget instead of moving the focus: {@link Direction#LEFT} and {@link Direction#RIGHT} flip a
 * {@link Toggle} (on the step of their press only), go to the previous or next value of a {@link Choice} (wrapping),
 * and change a {@link Slider} or a {@link Stepper} by one step (clamped); the repeat of a held direction stops at the
 * first move that changes nothing. {@code confirm} and a press and release of the pointer flip a toggle and go to the
 * next value of a choice. A press on the track of a slider, or right of it, sets its value at the pointer, and the
 * value follows the pointer while the primary button is held and the pointer inside the frame, the step of the release
 * included; a press on its label only gives it the focus. A press on the {@code -} or the {@code +} part of a {@link
 * Stepper} steps it down or up at once, and goes on stepping with the repeat times of the screen while the primary
 * button is held with the pointer over that part. On a page placed in a grid ({@link Page#grid(int, int, int, int, int,
 * int)}) no direction is across the axis: every direction moves the focus in two dimensions, and a value widget changes
 * by {@code confirm} and the pointer only.
 * </p>
 *
 * <p>
 * Lists (ADR-0216): {@link Direction#UP} and {@link Direction#DOWN} go to a focused {@link ListBox} first, whatever the
 * axis of the page, and move its selection without wrapping, the first visible row following it; at the first or last
 * row, a held direction stops, and a new press leaves the list by the rule of the page (its link, else the axis or the
 * grid).
 * {@code confirm} activates the selected row. A press and a release of the pointer on one row, the pointer having
 * moved {@value ListBox#DRAG_DISTANCE} pixels or less vertically, select and activate it; a move beyond that distance
 * with the button held scrolls the rows by whole rows and activates nothing.
 * </p>
 *
 * <p>
 * Shortcuts (ADR-0276): for each code of the input ({@link UiInput#addShortcut(int)}), in their order, the enabled,
 * visible widget of the top page that has it ({@link Widget#setShortcut(int)}) is activated as {@code confirm} would
 * activate it: a button opens its page and the listener is told, a toggle flips, a choice goes to its next value, a
 * list activates its selected row, a slider does nothing; the focus neither moves nor is shown. A code that no such
 * widget has does nothing; the top page is read again for each code.
 * </p>
 *
 * <p>
 * Tooltips (ADR-0276): the tooltip text of a widget ({@link Widget#setTooltip(CharSequence)}) is shown for the visible
 * widget of the top page under a hovering mouse, enabled or disabled, once the pointer has stayed over it for the
 * tooltip delay ({@value #DEFAULT_TOOLTIP_DELAY} s by default, {@link #setTooltipDelay(double)}; the seconds of the
 * steps after the step it entered), until the pointer leaves it; a step with the primary button pressed or held hides
 * it until the pointer leaves the widget. With a finger, it is shown for the widget pressed once the press is held as
 * long without moving more than {@value ListBox#DRAG_DISTANCE} pixels on an axis, until the release: the press is
 * cancelled when it shows, so that the release activates nothing; what acts at the press, the track of a slider and the
 * parts of a stepper, has acted before. A change of the top page, or its widget hidden, hides it. The box holds the
 * lines of the text ({@code '\n'} breaks a line) in the font, the padding of the theme around them, filled with the
 * tooltip color of the theme or drawn with its tooltip image, the lines in the text color of {@link
 * WidgetState#NORMAL}; it is placed above the widget, its left edge at the widget's, moved left to stay inside the
 * tooltip bounds ({@link #setTooltipBounds(int, int, int, int)}, open to the right and below the origin of the frame by
 * default), and below the widget when there is no room above. It is drawn after every widget, the box on {@code layer +
 * 2} and the text on {@code layer + 3}. The listener is not told.
 * </p>
 *
 * <p>
 * Listener ({@link #setListener(UiListener)}, one per screen): told during the update of each move of the focus by a
 * direction or a link ({@link UiListener#onFocused(Widget)}), of each activation of a button
 * and of the selected row of a list ({@link UiListener#onActivated(Widget)}, after the page of a button is opened), of
 * each change of a value or of the selection of a list by the player ({@link UiListener#onChanged(Widget)}, once per
 * change; {@link UiListener#onStepped(Widget, int)} for a choice, with its direction), and of {@code back} on the only
 * page. A focus given by a hovering mouse is told as a move; a focus given by a press, an opening or a {@code back} is
 * not. It may change the widgets, open and close pages, or close the screen: the update reads the top page again after
 * each call and stops once the screen is closed.
 * </p>
 *
 * <p>
 * Drawing ({@link #render(CommandBuffer, int)}): the frame of the top page, if it has one ({@link Page#setFrame(int,
 * int, int, int)}), on the layer given, then each visible widget of the page, in order: its fill over its
 * rectangle on the layer given, in the fill color of its {@link WidgetState} in the {@link UiTheme} (none for
 * {@link UiTheme#NO_FILL}), or the {@link NineSlice} image of its state in place of the fill, or the image of
 * {@link WidgetState#NORMAL} with the fill drawn over it for a state without image of its own; then, on the layer
 * above, its label, its left edge at the padding from the left edge of the rectangle, and its value text, its right
 * edge at the padding from the right edge, both in the text color of the state, at the scale of the theme, their top at
 * {@code y + floorDiv(height - lineHeight * scale, 2)}, so that the line of the font is centered in the rectangle. A
 * fill is a filled rectangle of the {@link Shapes} of the screen, one command of its texture of one white pixel tinted
 * with the fill color, whose alpha is the opacity (ADR-0197). The state is {@link WidgetState#DISABLED} for a disabled
 * widget, {@link WidgetState#PRESSED} for the captured widget while the pointer is over it, {@link WidgetState#FOCUSED}
 * for the focus of the page while it is shown, {@link WidgetState#NORMAL} otherwise. A slider draws its track then its
 * knob on the layer of the fills, after its fill ({@link Slider}). When the theme has value markers
 * ({@link UiTheme#hasMarkers()}), a value widget drawn focused or pressed has a {@code <} whose right edge is
 * {@code 5 * scale} pixels left of its value text and a {@code >} whose left edge is {@code 5 * scale} pixels right of
 * it, in the marker color, on the layer of the texts. A list draws its visible rows in place of its label and value
 * text, its selected row filled in the selection color of the theme ({@link ListBox}). An {@link ImageButton} draws its
 * icon and its key hint in place of its label and value text. A {@link Gauge} draws its bar inside its padding on the
 * layer of the fills, in the gauge colors of the theme, and its label centered over it in place of its label and value
 * text. A {@link CustomWidget} of a game draws itself over its fill ({@link WidgetCanvas}). Updating and drawing
 * allocate nothing (ADR-0019), once the image of each icon was acquired.
 * </p>
 *
 * <p>
 * Resources: the screen creates its {@link Shapes} in the {@link TextureStore} given at its creation, the store of the
 * render backend, and acquires the images of its theme from the {@link ImageCache} given (one handle per state that has
 * an image, and one for the tooltip image), and the images of the icons of a page when it opens, so that a missing file
 * fails there and no frame reads one, or the first time it draws an icon set later (ADR-0467); it closes the shapes,
 * releasing their texture, and releases the images at {@link #close()}, called by the scene that created the screen
 * (twice is harmless). Pages and widgets own nothing; the font of the theme and the cache stay owned by the game.
 * Runtime thread only ({@link ThreadConfinement}, ADR-0018): an update or a frame on another thread throws.
 * </p>
 *
 * @since 11.0.0
 */
public final class UiScreen implements AutoCloseable
{
    /** Default delay before the first repeat of a held direction, in seconds. */
    public static final double DEFAULT_REPEAT_DELAY = 0.4;
    /** Default interval between two repeats of a held direction, in seconds. */
    public static final double DEFAULT_REPEAT_INTERVAL = 0.1;
    /** Default delay before a tooltip is shown, in seconds. */
    public static final double DEFAULT_TOOLTIP_DELAY = 0.5;

    /** Layers of a page: its fills, then its texts. */
    private static final int PAGE_LAYERS = 2;
    /** Message of a use after the close. */
    private static final String ERROR_CLOSED = "Screen is closed";
    /** Listener of a screen without listener. */
    private static final UiListener NO_LISTENER = new UiListener()
    {
        // Every event ignored
    };

    /**
     * Checks repeat times.
     *
     * @param delaySeconds The delay before the first repeat.
     * @param intervalSeconds The interval between two repeats.
     * @throws IllegalArgumentException If a time is not finite or not positive.
     */
    private static void checkRepeat(double delaySeconds, double intervalSeconds)
    {
        if (!Double.isFinite(delaySeconds) || delaySeconds <= 0.0)
        {
            throw new IllegalArgumentException("Repeat delay not finite or not positive: " + delaySeconds);
        }
        if (!Double.isFinite(intervalSeconds) || intervalSeconds <= 0.0)
        {
            throw new IllegalArgumentException("Repeat interval not finite or not positive: " + intervalSeconds);
        }
    }

    /** The theme. */
    private final UiTheme theme;
    /** The shapes of the fills, closed at the close. */
    private final Shapes shapes;
    /** The images of the theme, released at the close. */
    private final ThemeImages images;
    /** The canvas the widgets draw on, which holds the images of the icons, released at the close. */
    private final WidgetCanvas canvas;
    /** The tooltip. */
    private final TooltipTracker tooltips = new TooltipTracker();
    /** The pages of the stack, the top last. */
    private final List<Page> stack = new ArrayList<>();
    /** The widget that opened each page of the stack, {@code null} for a page the game opened. */
    private final List<Widget> openers = new ArrayList<>();
    /** The ids of the widgets of the pages of the screen. */
    private final Set<String> ids = new HashSet<>();
    /** The repeat of the held directions. */
    private final DirectionRepeat repeat = new DirectionRepeat(DEFAULT_REPEAT_DELAY, DEFAULT_REPEAT_INTERVAL);
    /** The check of the runtime thread. */
    private final ThreadConfinement confinement = new ThreadConfinement("UiScreen");
    /** The listener. */
    private UiListener listener = NO_LISTENER;
    /** The widget captured by a press, {@code null} for none. */
    private Widget captured;
    /** {@code true} while the pointer is over the captured widget: it is drawn pressed. */
    private boolean capturedOver;
    /** {@code true} while the gesture of a capture ended before its release goes on, until the release. */
    private boolean holding;
    /** The widget a hovering pointer was over at the previous update, {@code null} for none. */
    private Widget hovered;
    /** {@code true} while the focus is drawn: after a direction, {@code confirm} or a hover, not after a touch. */
    private boolean focusShown = true;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates a screen without page, without listener, with the default repeat times, creates its shapes and acquires
     * the images of its theme. On the runtime thread, the owner of the cache.
     *
     * @param theme The theme (never {@code null}).
     * @param cache The image cache of the game (never {@code null}), the one that loaded the font of the theme, from
     *            which the screen acquires the {@link NineSlice} images of the theme (ADR-0198 decision 9, ADR-0222)
     *            and the images of the icons of its image buttons (ADR-0276).
     * @param textures The texture store of the render backend (never {@code null}), in which the shapes of the fills
     *            create their texture: the store of the cache.
     * @throws IllegalArgumentException If an argument is {@code null}, or if the borders of an image of the theme
     *             leave no center pixel.
     * @throws ResourceException If an image of the theme is missing or cannot be read.
     * @throws ImageDecodingException If an image of the theme cannot be decoded.
     * @throws IllegalStateException If an image would exceed the limit of the cache, or if called on another thread
     *             than the owner of the cache. On any of these failures, the shapes are closed and the images already
     *             acquired are released.
     */
    public UiScreen(UiTheme theme, ImageCache cache, TextureStore textures)
    {
        super();

        Widget.checkNotNull(theme, "Theme");
        Widget.checkNotNull(cache, "Cache");
        Widget.checkNotNull(textures, "Textures");
        this.theme = theme;
        shapes = new Shapes(textures);
        try
        {
            images = new ThemeImages(theme, cache);
        }
        catch (final IllegalArgumentException
                     | IllegalStateException
                     | ResourceException
                     | ImageDecodingException exception)
        {
            shapes.close();
            throw exception;
        }
        canvas = new WidgetCanvas(theme, shapes, images, cache);
    }

    /**
     * Returns the theme.
     *
     * @return The theme the screen draws with.
     */
    public UiTheme getTheme()
    {
        return theme;
    }

    /**
     * Sets the listener of the screen, the only one: it replaces the previous one.
     *
     * @param listener The listener, called during {@link #update(UiInput, double)}; {@code null} for none.
     * @throws IllegalStateException If the screen is closed.
     */
    public void setListener(UiListener listener)
    {
        checkOpen();
        if (listener == null)
        {
            this.listener = NO_LISTENER;
        }
        else
        {
            this.listener = listener;
        }
    }

    /**
     * Sets the repeat times of a held direction; a direction held goes on repeating with them from now.
     *
     * @param delaySeconds The delay between the first move and the first repeat, in seconds (finite, positive),
     *            {@value #DEFAULT_REPEAT_DELAY} by default.
     * @param intervalSeconds The interval between two repeats, in seconds (finite, positive),
     *            {@value #DEFAULT_REPEAT_INTERVAL} by default.
     * @throws IllegalArgumentException If a time is invalid; nothing changes then.
     * @throws IllegalStateException If the screen is closed.
     */
    public void setRepeat(double delaySeconds, double intervalSeconds)
    {
        checkOpen();
        checkRepeat(delaySeconds, intervalSeconds);
        repeat.setTimes(delaySeconds, intervalSeconds);
    }

    /**
     * Returns the delay before the first repeat of a held direction.
     *
     * @return The delay, in seconds.
     */
    public double getRepeatDelay()
    {
        return repeat.getDelay();
    }

    /**
     * Returns the interval between two repeats of a held direction.
     *
     * @return The interval, in seconds.
     */
    public double getRepeatInterval()
    {
        return repeat.getInterval();
    }

    /**
     * Sets the delay before a tooltip is shown: the time a hovering mouse stays over a widget, or a finger holds its
     * press still on it.
     *
     * @param seconds The delay, in seconds (finite, positive), {@value #DEFAULT_TOOLTIP_DELAY} by default.
     * @throws IllegalArgumentException If the delay is not finite or not positive; nothing changes then.
     * @throws IllegalStateException If the screen is closed.
     */
    public void setTooltipDelay(double seconds)
    {
        checkOpen();
        if (!Double.isFinite(seconds) || seconds <= 0.0)
        {
            throw new IllegalArgumentException("Tooltip delay not finite or not positive: " + seconds);
        }
        tooltips.setDelay(seconds);
    }

    /**
     * Returns the delay before a tooltip is shown.
     *
     * @return The delay, in seconds.
     */
    public double getTooltipDelay()
    {
        return tooltips.getDelay();
    }

    /**
     * Sets the bounds of the tooltip box, usually the logical frame: the box is moved to stay inside them. By default
     * {@code (0, 0)} and a size of {@link Integer#MAX_VALUE}: the screen does not know the frame, so the game gives it.
     *
     * @param x The left edge, in pixels of the logical frame relative to the viewport.
     * @param y The top edge, in pixels of the logical frame relative to the viewport, Y down.
     * @param width The width, in pixels (at least {@code 1}).
     * @param height The height, in pixels (at least {@code 1}).
     * @throws IllegalArgumentException If a size is below {@code 1}; nothing changes then.
     * @throws IllegalStateException If the screen is closed.
     */
    public void setTooltipBounds(int x, int y, int width, int height)
    {
        checkOpen();
        Widget.checkSize(width, height);
        tooltips.setBounds(x, y, width, height);
    }

    /**
     * Puts a page on top of the stack and gives it the focus of its first focusable widget. Closing it with
     * {@code back} or {@link #closePage()} leaves the page under it with its focus.
     *
     * @param page The page (never {@code null}, of this screen, not in the stack).
     * @throws IllegalArgumentException If the page is {@code null}, of another screen or already in the stack; nothing
     *             changes then.
     * @throws IllegalStateException If the screen is closed, or if the rectangle of an icon of the page leaves its
     *             image (the message names its key) or its image would exceed the limit of the cache; the page stays
     *             closed then.
     * @throws ResourceException If the image of an icon of the page is missing or cannot be read; the page stays closed
     *             then.
     * @throws ImageDecodingException If the image of an icon of the page cannot be decoded; the page stays closed then.
     */
    public void open(Page page)
    {
        checkOpen();
        Widget.checkNotNull(page, "Page");
        if (page.getScreen() != this)
        {
            throw new IllegalArgumentException("Page of another screen");
        }
        if (indexOf(page) >= 0)
        {
            throw new IllegalArgumentException("Page already in the stack");
        }
        push(page, null);
    }

    /**
     * Closes the top page as {@code back} does: the page under it, if any, gets back the focus of the widget that
     * opened the closed page, or keeps its own. Closing the only page leaves an empty stack: a dialog closed so may be
     * opened again with {@link #open(Page)}. The listener is not called.
     *
     * @throws IllegalStateException If the screen is closed or has no page.
     */
    public void closePage()
    {
        checkOpen();
        if (stack.isEmpty())
        {
            throw new IllegalStateException("No page to close");
        }
        pop();
    }

    /**
     * Closes every page above the first one, as so many calls of {@link #closePage()}: back to the title page of a
     * menu. Does nothing with one page or none. The listener is not called.
     *
     * @throws IllegalStateException If the screen is closed.
     */
    public void closePages()
    {
        checkOpen();
        while (stack.size() > 1)
        {
            pop();
        }
    }

    /**
     * Returns the top page.
     *
     * @return The page updated and drawn, {@code null} if the stack is empty.
     */
    public Page getPage()
    {
        final int count = stack.size();
        Page page = null;
        if (count > 0)
        {
            page = stack.get(count - 1);
        }
        return page;
    }

    /**
     * Updates the top page with the input of a step, as described in the class documentation. Allocates nothing.
     *
     * @param input The input of the step, filled by the game (never {@code null}); read, not kept.
     * @param seconds The duration of the step, in seconds (finite, at least {@code 0}); a step of {@code s} seconds
     *            makes at most {@code 1 + s / interval} repeat moves.
     * @return {@code true} if the pointer was over a visible widget of the top page or its frame at the start of the
     *         step, or if a gesture of the screen was in progress during the step: the game ignores the pointer for its
     *         world then.
     * @throws IllegalArgumentException If the input is {@code null} or the duration invalid; nothing changes then.
     * @throws IllegalStateException If the screen is closed, or if called on another thread than the runtime thread.
     */
    public boolean update(UiInput input, double seconds)
    {
        checkOpen();
        Widget.checkNotNull(input, "Input");
        if (!Double.isFinite(seconds) || seconds < 0.0)
        {
            throw new IllegalArgumentException("Seconds not finite or negative: " + seconds);
        }
        confinement.check();
        final int moves = repeat.update(input, seconds);
        validateFocus();
        validateCapture();
        final boolean taken = updatePointer(input, seconds);
        applyShortcuts(input);
        final Direction direction = repeat.getActive();
        if (direction != null && moves > 0)
        {
            focusShown = true;
            moveRepeated(direction, moves, repeat.isPressed());
        }
        if (input.isConfirmPressed())
        {
            focusShown = true;
            confirm();
        }
        if (input.isBackPressed())
        {
            back();
        }
        validateFocus();
        validateCapture();
        tooltips.validate(getPage());
        return taken || isGesture();
    }

    /**
     * Adds the render commands of the top page, and of the pages under an overlay, as described in the class
     * documentation: fills and icons on {@code layer}, texts on {@code layer + 1}, the tooltip box on {@code layer + 2}
     * and its text on {@code layer + 3}. For an overlay ({@link Page#setOverlay(boolean)}), the pages under it are
     * drawn first, the lowest one drawn on {@code layer} and each next one two layers above. Allocates nothing once the
     * image of each icon was acquired.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param layer The layer of the fills; the texts go to the layer above.
     * @throws IllegalArgumentException If the buffer is {@code null}.
     * @throws IllegalStateException If the screen is closed, the sheet of the font is released, if called on another
     *             thread than the runtime thread, or if the rectangle of an icon leaves its image (the message names
     *             its key) or its image would exceed the limit of the cache.
     * @throws ResourceException If the image of an icon set since the page opened is missing or cannot be read.
     * @throws ImageDecodingException If the image of an icon set since the page opened cannot be decoded.
     */
    public void render(CommandBuffer commands, int layer)
    {
        checkOpen();
        Widget.checkNotNull(commands, "Commands");
        confinement.check();
        final int top = stack.size() - 1;
        if (top >= 0)
        {
            int index = top;
            while (index > 0 && stack.get(index).isOverlay())
            {
                index--;
            }
            int pageLayer = layer;
            while (index < top)
            {
                renderPage(commands, stack.get(index), pageLayer);
                pageLayer += PAGE_LAYERS;
                index++;
            }
            renderPage(commands, stack.get(top), pageLayer);
            tooltips.render(commands, theme, shapes, images, stack.get(top), pageLayer);
        }
    }

    /**
     * Closes the shapes, releasing their texture, and releases the images of the theme and of the icons. Idempotent;
     * the screen cannot be updated, drawn or changed afterwards. The pages stay as they are. On the runtime thread, the
     * owner of the cache, or once it has ended (ADR-0119).
     */
    @Override
    public void close()
    {
        if (!closed)
        {
            shapes.close();
            images.close();
            canvas.release();
            tooltips.hide();
            closed = true;
            captured = null;
            capturedOver = false;
        }
    }

    /**
     * Returns the widget captured by a press.
     *
     * @return The widget, {@code null} for none.
     */
    Widget getCaptured()
    {
        return captured;
    }

    /**
     * Checks whether the focus is drawn.
     *
     * @return {@code true} after a direction, {@code confirm} or a hover, {@code false} after a press without hover.
     */
    boolean isFocusShown()
    {
        return focusShown;
    }

    /**
     * Registers the id of a widget added to a page of the screen.
     *
     * @param widget The widget.
     * @throws IllegalArgumentException If a widget of the screen has the same id; nothing changes then.
     */
    void register(Widget widget)
    {
        if (!ids.add(widget.getId()))
        {
            throw new IllegalArgumentException("Duplicate widget id: " + widget.getId());
        }
    }

    /**
     * Frees the id of a widget removed from a page of the screen.
     *
     * @param widget The widget.
     */
    void unregister(Widget widget)
    {
        ids.remove(widget.getId());
    }

    /**
     * Tells whether a page is in the stack.
     *
     * @param page The page.
     * @return {@code true} from its opening to its closing.
     */
    boolean isOpened(Page page)
    {
        return indexOf(page) >= 0;
    }

    /**
     * Returns the widget whose tooltip is shown.
     *
     * @return The widget, {@code null} while no tooltip is shown.
     */
    Widget getTooltipWidget()
    {
        return tooltips.getShown();
    }

    /**
     * Activates a button or an image button: opens its page, unless it is already in the stack, then tells the
     * listener.
     *
     * @param button The button.
     */
    void activate(Widget button)
    {
        final Page page = button.target();
        if (page != null && indexOf(page) < 0)
        {
            push(page, button);
        }
        listener.onActivated(button);
    }

    /**
     * Tells the listener that the player activated a widget without page: the selected row of a list.
     *
     * @param widget The widget.
     */
    void activated(Widget widget)
    {
        listener.onActivated(widget);
    }

    /**
     * Tells the listener that the player changed the value of a widget.
     *
     * @param widget The widget.
     */
    void changed(Widget widget)
    {
        widget.notifyChange(listener);
    }

    /**
     * Checks that the screen is not closed.
     *
     * @throws IllegalStateException If the screen is closed.
     */
    private void checkOpen()
    {
        if (closed)
        {
            throw new IllegalStateException(ERROR_CLOSED);
        }
    }

    /**
     * Returns the index of a page in the stack.
     *
     * @param page The page.
     * @return The index, {@code -1} if not in the stack.
     */
    private int indexOf(Page page)
    {
        int index = -1;
        final int count = stack.size();
        for (int i = 0; i < count && index < 0; i++)
        {
            if (stack.get(i) == page)
            {
                index = i;
            }
        }
        return index;
    }

    /**
     * Acquires the images of the icons of a page, then puts it on top of the stack and gives it the focus of its first
     * focusable widget.
     *
     * @param page The page.
     * @param opener The widget that opened it, {@code null} if the game did.
     */
    private void push(Page page, Widget opener)
    {
        final List<Widget> widgets = page.getWidgets();
        final int count = widgets.size();
        for (int i = 0; i < count; i++)
        {
            widgets.get(i).prepare(canvas);
        }
        stack.add(page);
        openers.add(opener);
        page.focusFirst();
    }

    /**
     * Closes the top page and gives the focus back to its opener in the page under it, if any.
     */
    private void pop()
    {
        final int top = stack.size() - 1;
        stack.remove(top);
        final Widget opener = openers.remove(top);
        if (opener == null)
        {
            validateFocus();
        }
        else
        {
            stack.get(top - 1).restoreFocus(opener);
        }
    }

    /**
     * Passes the focus of the top page on from a widget that is no longer focusable.
     */
    private void validateFocus()
    {
        final Page page = getPage();
        if (!closed && page != null)
        {
            page.validateFocus();
        }
    }

    /**
     * Moves the focus of the top page in a direction, or changes the value of its focused widget across the axis, as
     * many times as the repeat says, telling the listener of each move or change; stops at the first that changes
     * nothing.
     *
     * @param direction The active direction.
     * @param moves The number of moves.
     * @param pressed {@code true} if the direction was pressed in this step: its first move is the move of the press.
     */
    private void moveRepeated(Direction direction, int moves, boolean pressed)
    {
        boolean moving = true;
        for (int i = 0; i < moves && moving && !closed; i++)
        {
            final Page page = getPage();
            moving = page != null && move(page, direction, pressed && i == 0);
        }
    }

    /**
     * Moves the focus of a page in a direction, or changes the value of its focused widget when the direction is across
     * the axis and the widget has no link for it, and tells the listener.
     *
     * @param page The top page.
     * @param direction The direction.
     * @param pressed {@code true} for the move of the press of the direction.
     * @return {@code true} if the focus or the value changed.
     */
    private boolean move(Page page, Direction direction, boolean pressed)
    {
        final Widget focus = page.getFocus();
        final boolean changed;
        if (focus != null && focus.selects(direction))
        {
            changed = select(page, focus, direction, pressed);
        }
        else if (focus != null && focus.getLink(direction) == null && page.isAcross(direction))
        {
            changed = shift(focus, direction, pressed);
        }
        else
        {
            changed = moveFocus(page, direction);
        }
        return changed;
    }

    /**
     * Moves the selection of a list by a direction, and leaves the list by the rule of the page on the press of the
     * direction at an end.
     *
     * @param page The top page.
     * @param focus The focused list.
     * @param direction The direction.
     * @param pressed {@code true} for the move of the press of the direction.
     * @return {@code true} if the selection or the focus changed.
     */
    private boolean select(Page page, Widget focus, Direction direction, boolean pressed)
    {
        boolean changed = shift(focus, direction, pressed);
        if (!changed && pressed)
        {
            changed = moveFocus(page, direction);
        }
        return changed;
    }

    /**
     * Changes the value of the focused widget by a direction, and tells the listener of a change.
     *
     * @param focus The focused widget.
     * @param direction The direction.
     * @param pressed {@code true} for the move of the press of the direction.
     * @return {@code true} if the value changed.
     */
    private boolean shift(Widget focus, Direction direction, boolean pressed)
    {
        final boolean changed = focus.shift(direction, pressed);
        if (changed)
        {
            changed(focus);
        }
        return changed;
    }

    /**
     * Moves the focus of a page by a direction, and tells the listener of a move.
     *
     * @param page The top page.
     * @param direction The direction.
     * @return {@code true} if the focus moved.
     */
    private boolean moveFocus(Page page, Direction direction)
    {
        final boolean moved = page.move(direction);
        if (moved)
        {
            listener.onFocused(page.getFocus());
        }
        return moved;
    }

    /**
     * Checks whether a gesture of the screen is in progress: a widget captured, or a capture ended before its release.
     *
     * @return {@code true} while the primary button of a press the screen took is held.
     */
    private boolean isGesture()
    {
        return captured != null || holding;
    }

    /**
     * Ends the capture of a widget that is no longer focusable or no longer on the top page, without activation; its
     * gesture goes on until the release.
     */
    private void validateCapture()
    {
        if (captured != null && !isCapturable(captured))
        {
            captured = null;
            capturedOver = false;
            holding = true;
        }
    }

    /**
     * Tells whether a widget can be captured, or stay so.
     *
     * @param widget The widget.
     * @return {@code true} if the screen is open and the widget is focusable and on the top page.
     */
    private boolean isCapturable(Widget widget)
    {
        final Page page = getPage();
        return !closed && page != null && widget.isFocusable() && widget.getPage() == page;
    }

    /**
     * Activates the widgets of the shortcut codes of a step, as {@code confirm} would, without moving the focus.
     *
     * @param input The input of the step.
     */
    private void applyShortcuts(UiInput input)
    {
        final int count = input.getShortcutCount();
        for (int i = 0; i < count && !closed; i++)
        {
            final Page page = getPage();
            if (page != null)
            {
                final Widget widget = page.getShortcutWidget(input.getShortcut(i));
                if (widget != null)
                {
                    widget.activate(this);
                }
            }
        }
    }

    /**
     * Handles the pointer of a step: the hover, the press, the tooltip, the release, then the end of the gesture.
     *
     * @param input The input of the step.
     * @param seconds The duration of the step.
     * @return {@code true} if the pointer was over a visible widget of the top page or its frame at the start of the
     *         step, or a gesture was in progress at its start.
     */
    private boolean updatePointer(UiInput input, double seconds)
    {
        final Page page = getPage();
        final Widget over = findWidget(page, input);
        final boolean taken = over != null || isGesture() || isOverFrame(page, input);
        final boolean hover = input.isPointerHover();
        hover(over, hover);
        scroll(over, input);
        if (!closed && input.isPrimaryPressed())
        {
            press(over, hover, input);
        }
        drag(input, seconds);
        followTooltip(over, input, seconds);
        if (!closed && input.isPrimaryReleased())
        {
            release(over, input);
        }
        if (!input.isPrimaryHeld())
        {
            captured = null;
            holding = false;
        }
        capturedOver = captured != null && captured == over;
        return taken;
    }

    /**
     * Returns the widget under the pointer of a step.
     *
     * @param page The top page, {@code null} for none.
     * @param input The input of the step.
     * @return The visible widget of the page under it, {@code null} for none or a position not read.
     */
    private Widget findWidget(Page page, UiInput input)
    {
        Widget over = null;
        if (page != null && isPointerRead(input))
        {
            over = page.getWidgetAt(input.getPointerX(), input.getPointerY());
        }
        return over;
    }

    /**
     * Tells whether the pointer is over the frame of the top page.
     *
     * @param page The top page, {@code null} for none.
     * @param input The input of the step.
     * @return {@code true} if it is, inside the frame of the game.
     */
    private static boolean isOverFrame(Page page, UiInput input)
    {
        final boolean inside = page != null && input.isPointerInside();
        return inside && page.isInFrame(input.getPointerX(), input.getPointerY());
    }

    /**
     * Scrolls the widget under the pointer by the wheel, unless a widget is pressed.
     *
     * @param over The widget under the pointer, {@code null} for none.
     * @param input The input of the step.
     */
    private void scroll(Widget over, UiInput input)
    {
        final int rows = input.getScroll();
        if (rows != 0 && over != null && captured == null && isCapturable(over))
        {
            over.scroll(rows);
        }
    }

    /**
     * Tells whether the position of the pointer is read in a step: while it is inside the frame, and at the release of
     * a press, the one the screen holds or the one of the same step, since a finger lifted is outside the frame from
     * then, its position being the last one it touched. A mouse released off the frame is over no widget by its
     * position.
     *
     * @param input The input of the step.
     * @return {@code true} if a widget may be under the pointer.
     */
    private boolean isPointerRead(UiInput input)
    {
        final boolean lifted = input.isPrimaryReleased() && (captured != null || input.isPrimaryPressed());
        return lifted || input.isPointerInside();
    }

    /**
     * Follows the pointer for the tooltip, and ends the capture of a press whose long press shows its tooltip: its
     * release activates nothing, its gesture staying the screen's until then.
     *
     * @param over The widget under the pointer at the start of the step, {@code null} for none.
     * @param input The input of the step.
     * @param seconds The duration of the step.
     */
    private void followTooltip(Widget over, UiInput input, double seconds)
    {
        if (!closed && tooltips.update(over, input, seconds) && captured != null)
        {
            captured = null;
            holding = true;
        }
    }

    /**
     * Gives the focus to the focusable widget a hovering pointer enters, unless a widget is captured, and tells the
     * listener when the focus changes.
     *
     * @param over The widget under the pointer, {@code null} for none.
     * @param hover {@code true} if the pointer hovers.
     */
    private void hover(Widget over, boolean hover)
    {
        Widget entered = null;
        if (hover)
        {
            entered = over;
        }
        if (entered != hovered)
        {
            hovered = entered;
            if (captured == null && entered != null && entered.isFocusable())
            {
                enter(entered);
            }
        }
    }

    /**
     * Shows the focus and gives it to the focusable widget a hovering pointer entered, telling the listener when it
     * changes.
     *
     * @param entered The widget entered.
     */
    private void enter(Widget entered)
    {
        focusShown = true;
        final Page page = entered.getPage();
        if (page.getFocus() != entered)
        {
            page.setFocus(entered);
            listener.onFocused(entered);
        }
    }

    /**
     * Handles a press: hides the focus without hover, then captures a focusable widget of the top page under the
     * pointer and gives it the focus.
     *
     * @param over The widget under the pointer at the start of the step, {@code null} for none.
     * @param hover {@code true} if the pointer hovers.
     * @param input The input of the step.
     */
    private void press(Widget over, boolean hover, UiInput input)
    {
        captured = null;
        holding = false;
        if (!hover)
        {
            focusShown = false;
        }
        if (over != null && isCapturable(over))
        {
            captured = over;
            over.getPage().setFocus(over);
            over.pressAt(input.getPointerX(), input.getPointerY());
        }
    }

    /**
     * Sets the value of the captured widget at the pointer while the primary button is pressed, held or released in
     * this step and the pointer read, makes the moves of its held press, and tells the listener of each
     * change.
     *
     * @param input The input of the step.
     * @param seconds The duration of the step.
     */
    private void drag(UiInput input, double seconds)
    {
        final Widget target = captured;
        if (!closed && target != null && isDragging(input))
        {
            final double px = input.getPointerX();
            final double py = input.getPointerY();
            if (target.drag(px, py, theme))
            {
                changed(target);
            }
            final int moves = countHold(input, seconds);
            for (int i = 0; i < moves && !closed && target.hold(px, py); i++)
            {
                changed(target);
            }
        }
    }

    /**
     * Counts the moves of the held press of the captured widget in a step: one at the press, then one at the repeat
     * delay and at each repeat interval after it, none in the step of the release.
     *
     * @param input The input of the step.
     * @param seconds The duration of the step.
     * @return The number of moves.
     */
    private int countHold(UiInput input, double seconds)
    {
        final int moves;
        if (input.isPrimaryPressed())
        {
            repeat.startPress();
            moves = 1;
        }
        else if (input.isPrimaryReleased())
        {
            moves = 0;
        }
        else
        {
            moves = repeat.updatePress(seconds);
        }
        return moves;
    }

    /**
     * Tells whether the pointer of a step drags the captured widget: the primary button pressed or held with the
     * pointer inside the frame, or released, a finger lifted being outside the frame.
     *
     * @param input The input of the step.
     * @return {@code true} if the captured widget follows the pointer in this step.
     */
    private static boolean isDragging(UiInput input)
    {
        final boolean down = input.isPrimaryPressed() || input.isPrimaryHeld();
        return input.isPrimaryReleased() || down && input.isPointerInside();
    }

    /**
     * Handles a release: ends the gesture and releases the captured widget when the pointer is over it, which
     * activates it.
     *
     * @param over The widget under the pointer at the start of the step, {@code null} for none.
     * @param input The input of the step.
     */
    private void release(Widget over, UiInput input)
    {
        final Widget target = captured;
        captured = null;
        holding = false;
        if (target != null && target == over)
        {
            target.releaseAt(this, input.getPointerX(), input.getPointerY());
        }
    }

    /**
     * Activates the focused widget of the top page.
     */
    private void confirm()
    {
        final Page page = getPage();
        if (!closed && page != null)
        {
            final Widget focus = page.getFocus();
            if (focus != null)
            {
                focus.activate(this);
            }
        }
    }

    /**
     * Closes the top page, or tells the listener when it is the only one.
     */
    private void back()
    {
        final int count = stack.size();
        if (!closed && count > 1)
        {
            pop();
        }
        else if (!closed && count == 1)
        {
            listener.onBack(stack.get(0));
        }
    }

    /**
     * Returns the state of a widget of a page drawn.
     *
     * @param page The page, the top one or one under an overlay, whose focus is not shown.
     * @param widget The widget.
     * @return The state that selects its colors.
     */
    private WidgetState getState(Page page, Widget widget)
    {
        final WidgetState state;
        if (!widget.isEnabled())
        {
            state = WidgetState.DISABLED;
        }
        else if (page != getPage())
        {
            state = WidgetState.NORMAL;
        }
        else if (capturedOver && widget == captured)
        {
            state = WidgetState.PRESSED;
        }
        else if (focusShown && widget == page.getFocus())
        {
            state = WidgetState.FOCUSED;
        }
        else
        {
            state = WidgetState.NORMAL;
        }
        return state;
    }

    /**
     * Adds the frame of a page, then its visible widgets, in order.
     *
     * @param commands The command buffer.
     * @param page The page.
     * @param layer The layer of the fills; the font is on the layer above.
     */
    private void renderPage(CommandBuffer commands, Page page, int layer)
    {
        final List<Widget> widgets = page.getWidgets();
        final int count = widgets.size();
        canvas.begin(commands, layer);
        page.drawFrame(canvas);
        for (int i = 0; i < count; i++)
        {
            final Widget widget = widgets.get(i);
            if (widget.isVisible())
            {
                canvas.draw(widget, getState(page, widget));
            }
        }
    }
}
