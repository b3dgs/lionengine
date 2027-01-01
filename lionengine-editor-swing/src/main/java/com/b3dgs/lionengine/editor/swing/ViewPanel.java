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
package com.b3dgs.lionengine.editor.swing;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.JComponent;
import javax.swing.UIManager;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.Problem;
import com.b3dgs.lionengine.editor.ViewPlatform;
import com.b3dgs.lionengine.editor.view.EngineView;
import com.b3dgs.lionengine.editor.view.ViewSceneFactory;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;

/**
 * A view of the engine in the desktop editor (desktop-editor.md, "Views of the engine" and "Lifecycle and threads",
 * ADR-0364): a lightweight Swing component showing the frames that {@link AwtRenderBackend} draws for the scene of an
 * {@link EngineView}, on an {@link ViewPlatform} whose canvas is never shown.
 *
 * <p>
 * The logical frame has the size the game gives the {@link EditorRegistry} (640 by 360 pixels by default). After each
 * present, the view copies the logical frame ({@link FrameSource#LOGICAL}) into an image of that size, and paints it
 * scaled by the largest whole factor that fits the component (at least 1), nearest neighbor, centered, the rest filled
 * with the background of the theme ({@code Panel.background}). An overlay of the editor is painted by Swing over the
 * frame, outside the render commands of the engine.
 * </p>
 *
 * <p>
 * Thread: the Swing event thread, which is the runtime thread of the view: {@link ViewTimer} calls {@link #iterate()}
 * while the view is shown, and {@link #close()} releases it.
 * </p>
 */
@SuppressWarnings("serial")
final class ViewPanel extends JComponent
{
    /** Key of the background color of the theme. */
    private static final String BACKGROUND = "Panel.background";
    /** Start of the message of a scene that failed. */
    private static final String STOPPED = "The view stopped, open the file again: ";
    /** Name of a listener in the message of a null one. */
    private static final String LISTENER = "Listener";
    /** The logger. */
    private static final Logger LOG = Logger.getLogger(ViewPanel.class.getName());

    /**
     * Returns the largest whole factor by which a logical frame fits an area, at least 1.
     *
     * @param width The width of the area in AWT units.
     * @param height The height of the area in AWT units.
     * @param logicalWidth The logical frame width in pixels (positive).
     * @param logicalHeight The logical frame height in pixels (positive).
     * @return The factor, {@code 1} when the area is smaller than the frame.
     */
    static int fit(int width, int height, int logicalWidth, int logicalHeight)
    {
        return Math.clamp(Math.min(width / logicalWidth, height / logicalHeight), 1, Integer.MAX_VALUE);
    }

    /** Platform of the view. */
    private final transient ViewPlatform platform;
    /** Loop and scene of the view. */
    private final transient EngineView view;
    /** Image of the logical frame, copied after each present. */
    private transient BufferedImage frame;
    /** Logical frame width in pixels. */
    private int logicalWidth;
    /** Logical frame height in pixels. */
    private int logicalHeight;
    /** Told when the frame took the size of the panel, {@code null} while the frame keeps the size of the game. */
    private transient Runnable filled;
    /** {@code true} once closed. */
    private boolean closed;
    /** {@code true} once the scene failed: its loop cannot run again. */
    private boolean failed;
    /** Told why the scene failed, {@code null} for none. */
    private transient Consumer<String> failure;

    /**
     * Creates a view of the logical frame size of the registry and starts its loop.
     *
     * @param registry The registry, giving the logical frame size of the game (never {@code null}).
     * @param factory The factory of the scene of the view (never {@code null}).
     * @param clock The clock of the loop, {@code System::nanoTime} in the editor (never {@code null}).
     * @param log The log of the loop and of the platform (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}, or the factory refuses (the platform closed
     *             then) or returns {@code null}.
     */
    ViewPanel(EditorRegistry registry, ViewSceneFactory factory, Clock clock, Log log)
    {
        Checks.notNull(registry, "Registry");
        Checks.notNull(log, "Log");
        logicalWidth = registry.getLogicalWidth();
        logicalHeight = registry.getLogicalHeight();
        platform = new ViewPlatform(logicalWidth, logicalHeight, log.getSink());
        final AwtRenderBackend backend = new AwtRenderBackend(platform);
        platform.attach(backend);
        view = createView(backend, factory, clock, log);
        createFrame();
        platform.start(view.getLoop(), view.getLoop().getInbox());
        setOpaque(true);
        setPreferredSize(new Dimension(logicalWidth, logicalHeight));
    }

    /**
     * Returns the horizontal position in the logical frame of a point of the component, as painted.
     *
     * @param x The horizontal position in the component, in AWT units.
     * @return The position in pixels of the logical frame, from its left; outside {@code [0, width)} beside it.
     */
    double toFrameX(int x)
    {
        final int scale = fit(getWidth(), getHeight(), logicalWidth, logicalHeight);
        final int left = (getWidth() - logicalWidth * scale) / 2;
        return (x - left) / (double) scale;
    }

    /**
     * Returns the vertical position in the logical frame of a point of the component, as painted.
     *
     * @param y The vertical position in the component, in AWT units.
     * @return The position in pixels of the logical frame, from its top; outside {@code [0, height)} beside it.
     */
    double toFrameY(int y)
    {
        final int scale = fit(getWidth(), getHeight(), logicalWidth, logicalHeight);
        final int top = (getHeight() - logicalHeight * scale) / 2;
        return (y - top) / (double) scale;
    }

    /**
     * Returns the horizontal position in the component of a point of the logical frame, as painted: the reverse of
     * {@link #toFrameX(int)}.
     *
     * @param frameX The position in pixels of the logical frame, from its left.
     * @return The position in the component, in AWT units, rounded down.
     */
    int toComponentX(double frameX)
    {
        final int scale = fit(getWidth(), getHeight(), logicalWidth, logicalHeight);
        final int left = (getWidth() - logicalWidth * scale) / 2;
        return left + (int) Math.floor(frameX * scale);
    }

    /**
     * Returns the vertical position in the component of a point of the logical frame, as painted: the reverse of
     * {@link #toFrameY(int)}.
     *
     * @param frameY The position in pixels of the logical frame, from its top.
     * @return The position in the component, in AWT units, rounded down.
     */
    int toComponentY(double frameY)
    {
        final int scale = fit(getWidth(), getHeight(), logicalWidth, logicalHeight);
        final int top = (getHeight() - logicalHeight * scale) / 2;
        return top + (int) Math.floor(frameY * scale);
    }

    /**
     * Runs one frame of the view and repaints it; nothing once the view is closed or its loop stopped or failed.
     */
    void iterate()
    {
        if (!closed && !failed && view.isActive())
        {
            try
            {
                fillPanel();
                platform.iterate();
            }
            // CHECKSTYLE IGNORE LINE: IllegalCatch
            catch (final RuntimeException exception)
            {
                fail(exception);
            }
            repaint();
        }
    }

    /**
     * Stops a view whose scene failed: a scene of a game must not stop the other views, nor fail again at each frame.
     *
     * @param exception What the scene threw.
     */
    private void fail(RuntimeException exception)
    {
        failed = true;
        LOG.log(Level.WARNING, exception, () -> STOPPED + getName());
        if (failure != null)
        {
            failure.accept(STOPPED + Problem.describe(exception));
        }
    }

    /**
     * Sets what is told why the scene failed.
     *
     * @param listener The listener (never {@code null}).
     */
    void setFailure(Consumer<String> listener)
    {
        Checks.notNull(listener, LISTENER);
        failure = listener;
    }

    /**
     * Gives the frame the size of the panel, from the next iteration on and each time the panel changes: the view then
     * shows more of its scene in a larger place, instead of a frame of the game enlarged in its middle. The scene is
     * resized by its owner.
     *
     * @param listener Told after each change of the size, {@link #getFrame()} having it (never {@code null}).
     */
    void fill(Runnable listener)
    {
        Checks.notNull(listener, LISTENER);
        filled = listener;
    }

    /**
     * Returns the loop and the scene of the view, with its play, pause, one step and time scale.
     *
     * @return The view.
     */
    EngineView getView()
    {
        return view;
    }

    /**
     * Returns the image of the logical frame, as copied after the last present.
     *
     * @return The image, opaque black before the first present.
     */
    BufferedImage getFrame()
    {
        return frame;
    }

    /**
     * Closes the view: its loop and its scene, then the worker pool of its platform. Nothing if already closed.
     */
    void close()
    {
        if (!closed)
        {
            closed = true;
            closeScene();
            platform.close();
        }
    }

    /**
     * Closes the scene; one that failed may not close, what it holds goes with the view.
     */
    private void closeScene()
    {
        try
        {
            view.close();
        }
        // CHECKSTYLE IGNORE LINE: IllegalCatch
        catch (final RuntimeException exception)
        {
            if (!failed)
            {
                throw exception;
            }
            LOG.log(Level.FINE, exception, () -> STOPPED + getName());
        }
    }

    /**
     * Gives the frame the size of the panel when it must fill it and does not.
     */
    private void fillPanel()
    {
        final boolean shown = filled != null && getWidth() > 0 && getHeight() > 0;
        if (shown && (getWidth() != logicalWidth || getHeight() != logicalHeight))
        {
            logicalWidth = getWidth();
            logicalHeight = getHeight();
            platform.resize(logicalWidth, logicalHeight);
            view.resize(logicalWidth, logicalHeight);
            createFrame();
            filled.run();
        }
    }

    /**
     * Creates the image of the frame, filled after each present.
     */
    private void createFrame()
    {
        frame = new BufferedImage(logicalWidth, logicalHeight, BufferedImage.TYPE_INT_RGB);
        final int[] pixels = ((DataBufferInt) frame.getRaster().getDataBuffer()).getData();
        view.setFrameListener(presented -> presented.capture(FrameSource.LOGICAL, pixels));
    }

    /**
     * Creates the loop and the scene of the view, the platform closed if the scene cannot be created.
     *
     * @param backend The render backend of the platform.
     * @param factory The factory of the scene.
     * @param clock The clock of the loop.
     * @param log The log of the loop.
     * @return The view.
     * @throws IllegalArgumentException If an argument is {@code null} or the factory refuses or returns {@code null}.
     */
    private EngineView createView(AwtRenderBackend backend, ViewSceneFactory factory, Clock clock, Log log)
    {
        try
        {
            return new EngineView(backend, logicalWidth, logicalHeight, factory, clock, log);
        }
        catch (final IllegalArgumentException exception)
        {
            platform.close();
            throw exception;
        }
    }

    @Override
    protected void paintComponent(Graphics graphics)
    {
        final Graphics2D g = (Graphics2D) graphics.create();
        try
        {
            final Color background = UIManager.getColor(BACKGROUND);
            g.setColor(background == null ? getBackground() : background);
            g.fillRect(0, 0, getWidth(), getHeight());
            final int scale = fit(getWidth(), getHeight(), logicalWidth, logicalHeight);
            final int width = logicalWidth * scale;
            final int height = logicalHeight * scale;
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            g.drawImage(frame, (getWidth() - width) / 2, (getHeight() - height) / 2, width, height, null);
        }
        finally
        {
            g.dispose();
        }
    }
}
