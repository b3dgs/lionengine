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
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * A stack of pages of widgets, driven by the {@link UiInput} the game fills each update and drawn as render commands:
 * focus navigation with the repeat of a held direction, activation, the page stack and the listener (REQ-UI-001,
 * REQ-UI-002, REQ-UI-003, REQ-UI-006, ADR-0198, ADR-0200).
 *
 * <p>
 * Pages: a {@link Page} belongs to the screen given at its creation, and the ids of the widgets of all its pages are
 * unique. {@link #open(Page)} puts a page on top of the stack (the game opens the first page so); a {@link Button}
 * given a page opens it when activated. Each opening gives the page the focus of its first focusable widget.
 * {@code back} closes the top page and gives the focus back to the widget that opened it, the page under it keeping its
 * focus when the game opened the page; {@code back} on the only page tells the listener
 * ({@link UiListener#onBack(Page)}), so that the game resumes, quits or opens a dialog. {@link #closePage()} closes the
 * top page as {@code back} does, for a button that goes back. Only the top page is updated and drawn: a dialog over a
 * page is a page the game draws over the other, or a second screen.
 * </p>
 *
 * <p>
 * Update ({@link #update(UiInput, double)}, once per update step): in this order, a focused widget made disabled or
 * hidden passes the focus on (a page without focus takes its first focusable widget); the directions held move the
 * focus (the rules of {@link Page}), the last direction pressed moving once on the step where it is first held, then
 * once at the repeat delay ({@value #DEFAULT_REPEAT_DELAY} s by default) and once at each repeat interval
 * ({@value #DEFAULT_REPEAT_INTERVAL} s by default) after it while it stays held, in the seconds given to the updates
 * (a paused overlay menu still counts the steps the game gives it); a step that reaches several repeat instants makes
 * one move per instant, and releasing the last direction pressed stops the repeat until a new press, even while
 * another direction stays held; {@code confirm} activates the focused widget; {@code back} goes back; the focus is
 * checked again. The pointer of the input is not read by this screen yet.
 * </p>
 *
 * <p>
 * Listener ({@link #setListener(UiListener)}, one per screen): told during the update of each move of the focus by a
 * direction or a link ({@link UiListener#onFocused(Widget)}), of each activation ({@link
 * UiListener#onActivated(Widget)}, after the page of a button is opened), and of {@code back} on the only page. It may
 * change the widgets, open and close pages, or close the screen: the update reads the top page again after each call
 * and stops once the screen is closed.
 * </p>
 *
 * <p>
 * Drawing ({@link #render(CommandBuffer, int)}): each visible widget of the top page, in order: its fill over its
 * rectangle on the layer given, in the fill color of its {@link WidgetState} in the {@link UiTheme} (none for
 * {@link UiTheme#NO_FILL}); then, on the layer above, its label, its left edge at the padding from the left edge of the
 * rectangle, and its value text, its right edge at the padding from the right edge, both in the text color of the
 * state, at the scale of the theme, their top at {@code y + floorDiv(height - lineHeight * scale, 2)}, so that the line
 * of the font is centered in the rectangle. A fill is one command of a texture of one opaque white pixel, scaled to the
 * rectangle and tinted with the color made opaque, the opacity of the color given as the alpha of the command: a
 * backend without the tint effect draws a translucent white rectangle. The state is {@link WidgetState#DISABLED} for a
 * disabled widget, {@link WidgetState#FOCUSED} for the focus of the page, {@link WidgetState#NORMAL} otherwise.
 * Updating and drawing allocate nothing (ADR-0019).
 * </p>
 *
 * <p>
 * Resources: the screen adds to the {@link ImageCache} at its creation an image of one opaque white pixel, derived from
 * the key {@code lionengine/ui/white-pixel} with the discriminator {@code white} (no resource is read), or acquires it
 * when another screen of the cache added it, and releases it at {@link #close()}, called by the scene that created the
 * screen (twice is harmless). Pages and widgets own nothing; the font of the theme stays owned by the game. Runtime
 * thread only ({@link ThreadConfinement}, ADR-0018): an update or a frame on another thread throws.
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

    /** Opaque white color of the white pixel. */
    private static final int WHITE = 0xFFFFFFFF;
    /** Key of the white pixel, from which no resource is read. */
    private static final ResourceKey WHITE_PIXEL = new ResourceKey("lionengine/ui/white-pixel");
    /** Discriminator of the white pixel. */
    private static final String WHITE_DISCRIMINATOR = "white";
    /** Opaque bits of a color. */
    private static final int OPAQUE = 0xFF000000;
    /** Shift of the alpha of a packed color. */
    private static final int ALPHA_SHIFT = 24;
    /** Largest alpha of a packed color. */
    private static final double ALPHA_MAX = 255.0;
    /** Message of a use after the close. */
    private static final String ERROR_CLOSED = "Screen is closed";
    /** Listener of a screen without listener. */
    private static final UiListener NO_LISTENER = new UiListener()
    {
        // Every event ignored
    };

    /**
     * Acquires the image of one opaque white pixel: adds it to the cache, or acquires it when another screen added it.
     *
     * @param cache The image cache.
     * @return The image.
     */
    private static Image acquireWhite(ImageCache cache)
    {
        final Image image;
        if (cache.has(WHITE_PIXEL, WHITE_DISCRIMINATOR))
        {
            image = cache.acquire(WHITE_PIXEL, WHITE_DISCRIMINATOR);
        }
        else
        {
            final PixelBuffer pixel = new PixelBuffer(1, 1);
            pixel.setPixel(0, 0, WHITE);
            image = cache.add(WHITE_PIXEL, WHITE_DISCRIMINATOR, pixel);
        }
        return image;
    }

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
    /** The image of one opaque white pixel, released at the close. */
    private final Image fillImage;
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
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates a screen without page, without listener, with the default repeat times, and acquires its white pixel.
     *
     * @param theme The theme (never {@code null}).
     * @param cache The image cache of the white pixel (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the white pixel would exceed the limit of the cache, or if called on another
     *             thread than the owner of the cache.
     */
    public UiScreen(UiTheme theme, ImageCache cache)
    {
        super();

        Widget.checkNotNull(theme, "Theme");
        Widget.checkNotNull(cache, "Cache");
        this.theme = theme;
        fillImage = acquireWhite(cache);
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
     * Puts a page on top of the stack and gives it the focus of its first focusable widget. Closing it with
     * {@code back} or {@link #closePage()} leaves the page under it with its focus.
     *
     * @param page The page (never {@code null}, of this screen, not in the stack).
     * @throws IllegalArgumentException If the page is {@code null}, of another screen or already in the stack; nothing
     *             changes then.
     * @throws IllegalStateException If the screen is closed.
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
     * Closes the top page as {@code back} does: the page under it gets back the focus of the widget that opened the
     * closed page, or keeps its own. The listener is not called.
     *
     * @throws IllegalStateException If the screen is closed or has fewer than two pages.
     */
    public void closePage()
    {
        checkOpen();
        if (stack.size() < 2)
        {
            throw new IllegalStateException("No page under the top page");
        }
        pop();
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
     * @throws IllegalArgumentException If the input is {@code null} or the duration invalid; nothing changes then.
     * @throws IllegalStateException If the screen is closed, or if called on another thread than the runtime thread.
     */
    public void update(UiInput input, double seconds)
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
        moveFocus(repeat.getActive(), moves);
        if (input.isConfirmPressed())
        {
            confirm();
        }
        if (input.isBackPressed())
        {
            back();
        }
        validateFocus();
    }

    /**
     * Adds the render commands of the top page, as described in the class documentation: fills on {@code layer}, texts
     * on {@code layer + 1}. The layer of the font is restored afterwards. Allocates nothing.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param layer The layer of the fills; the texts go to the layer above.
     * @throws IllegalArgumentException If the buffer is {@code null}.
     * @throws IllegalStateException If the screen is closed, the sheet of the font is released, or if called on
     *             another thread than the runtime thread.
     */
    public void render(CommandBuffer commands, int layer)
    {
        checkOpen();
        Widget.checkNotNull(commands, "Commands");
        confinement.check();
        final Page page = getPage();
        if (page != null)
        {
            final BitmapFont font = theme.getFont();
            final int previous = font.getLayer();
            font.setLayer(layer + 1);
            try
            {
                renderWidgets(commands, page, layer);
            }
            finally
            {
                font.setLayer(previous);
            }
        }
    }

    /**
     * Releases the white pixel. Idempotent; the screen cannot be updated, drawn or changed afterwards. The pages stay
     * as they are.
     *
     * @throws IllegalStateException If called on another thread than the owner of the cache.
     */
    @Override
    public void close()
    {
        if (!closed)
        {
            fillImage.release();
            closed = true;
        }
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
     * Activates a button: opens its page, unless it is already in the stack, then tells the listener.
     *
     * @param button The button.
     */
    void activate(Button button)
    {
        final Page page = button.getTargetPage();
        if (page != null && indexOf(page) < 0)
        {
            push(page, button);
        }
        listener.onActivated(button);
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
     * Puts a page on top of the stack and gives it the focus of its first focusable widget.
     *
     * @param page The page.
     * @param opener The widget that opened it, {@code null} if the game did.
     */
    private void push(Page page, Widget opener)
    {
        stack.add(page);
        openers.add(opener);
        page.focusFirst();
    }

    /**
     * Closes the top page and gives the focus back to its opener in the page under it.
     */
    private void pop()
    {
        final int top = stack.size() - 1;
        stack.remove(top);
        final Widget opener = openers.remove(top);
        final Page page = stack.get(top - 1);
        if (opener == null)
        {
            page.validateFocus();
        }
        else
        {
            page.restoreFocus(opener);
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
     * Moves the focus of the top page in a direction, as many times as the repeat says, telling the listener of each
     * move; stops at the first move that does not change the focus.
     *
     * @param direction The active direction, {@code null} for none.
     * @param moves The number of moves.
     */
    private void moveFocus(Direction direction, int moves)
    {
        boolean moving = direction != null;
        for (int i = 0; i < moves && moving && !closed; i++)
        {
            final Page page = getPage();
            moving = page != null && page.move(direction);
            if (moving)
            {
                listener.onFocused(page.getFocus());
            }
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
     * Returns the state of a widget of the top page.
     *
     * @param page The top page.
     * @param widget The widget.
     * @return The state that selects its colors.
     */
    private static WidgetState getState(Page page, Widget widget)
    {
        final WidgetState state;
        if (!widget.isEnabled())
        {
            state = WidgetState.DISABLED;
        }
        else if (widget == page.getFocus())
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
     * Adds the fill, the label and the value text of each visible widget of a page, in order.
     *
     * @param commands The command buffer.
     * @param page The page.
     * @param layer The layer of the fills; the font is on the layer above.
     */
    private void renderWidgets(CommandBuffer commands, Page page, int layer)
    {
        final List<Widget> widgets = page.getWidgets();
        final int count = widgets.size();
        for (int i = 0; i < count; i++)
        {
            final Widget widget = widgets.get(i);
            if (widget.isVisible())
            {
                renderWidget(commands, widget, getState(page, widget), layer);
            }
        }
    }

    /**
     * Adds the fill, the label and the value text of a widget.
     *
     * @param commands The command buffer.
     * @param widget The widget.
     * @param state The state of the widget.
     * @param layer The layer of the fill; the font is on the layer above.
     */
    private void renderWidget(CommandBuffer commands, Widget widget, WidgetState state, int layer)
    {
        final int x = widget.getX();
        final int y = widget.getY();
        final int width = widget.getWidth();
        final int height = widget.getHeight();
        final int fill = theme.getFillColor(state);
        if (fill != UiTheme.NO_FILL)
        {
            final double alpha = (fill >>> ALPHA_SHIFT) / ALPHA_MAX;
            commands.add(fillImage.getTexture(), 0, 0, 1, 1)
                    .position((float) x, (float) y)
                    .scale((float) width, (float) height)
                    .tint(fill | OPAQUE)
                    .alpha((float) alpha)
                    .layer(layer);
        }
        final BitmapFont font = theme.getFont();
        final int scale = theme.getScale();
        final int padding = theme.getPadding();
        final int color = theme.getTextColor(state);
        final int top = y + Math.floorDiv(height - font.getLineHeight() * scale, 2);
        final int left = x + padding;
        final int right = x + width - padding;
        font.draw(commands, widget.getLabel(), left, top, TextAlign.LEFT, scale, color);
        font.draw(commands, widget.getValueText(), right, top, TextAlign.RIGHT, scale, color);
    }
}
