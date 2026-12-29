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
package com.b3dgs.lionengine.platform.web;

import com.b3dgs.lionengine.render.opengl.GlContext;

/**
 * Page set by the test.
 */
final class FakePage implements Page
{
    /** Listener given by the platform. */
    private WebInputListener listener;
    /** Width of the canvas. */
    private int width;
    /** Height of the canvas. */
    private int height;
    /** Height the keyboard covers. */
    private int covered;
    /** Whether the page is shown. */
    private boolean visible = true;
    /** Whether the page fills the screen. */
    private boolean fullScreen;
    /** Whether the page can fill the screen. */
    private final boolean fullScreenSupported;
    /** What the platform asked, in order. */
    private final StringBuilder calls = new StringBuilder();

    /**
     * Creates the page.
     *
     * @param width The width of the canvas.
     * @param height The height of the canvas.
     * @param fullScreenSupported Whether the page can fill the screen.
     */
    FakePage(int width, int height, boolean fullScreenSupported)
    {
        super();
        this.width = width;
        this.height = height;
        this.fullScreenSupported = fullScreenSupported;
    }

    /**
     * Returns what the platform asked since the last call.
     *
     * @return The calls, each followed by a semicolon.
     */
    String takeCalls()
    {
        final String text = calls.toString();
        calls.setLength(0);
        return text;
    }

    /**
     * Returns the listener given by the platform.
     *
     * @return The listener.
     */
    WebInputListener getListener()
    {
        return listener;
    }

    /**
     * Sets the size of the canvas.
     *
     * @param width The width.
     * @param height The height.
     */
    void setSize(int width, int height)
    {
        this.width = width;
        this.height = height;
    }

    /**
     * Shows or hides the page.
     *
     * @param visible Whether it is shown.
     */
    void setVisible(boolean visible)
    {
        this.visible = visible;
    }

    /**
     * Leaves the full screen, as the player does with escape.
     */
    void leaveFullScreen()
    {
        fullScreen = false;
    }

    @Override
    public GlContext getContext()
    {
        return null;
    }

    @Override
    public boolean isReady()
    {
        return true;
    }

    @Override
    public void open(WebInputListener listener, WebPointerCapture capture)
    {
        this.listener = listener;
    }

    @Override
    public void await(boolean visible)
    {
        throw new UnsupportedOperationException("The test gives the frames");
    }

    @Override
    public boolean isVisible()
    {
        return visible;
    }

    @Override
    public void fit()
    {
        // The test sets the size.
    }

    @Override
    public int getWidth()
    {
        return width;
    }

    @Override
    public int getHeight()
    {
        return height;
    }

    @Override
    public boolean isFullScreenSupported()
    {
        return fullScreenSupported;
    }

    /**
     * Sets the height the keyboard covers.
     *
     * @param height The height.
     */
    void setCovered(int height)
    {
        covered = height;
    }

    @Override
    public void setTextEntry(boolean started)
    {
        calls.append("text ").append(started).append(';');
    }

    @Override
    public void setCaret(int x, int y, int caretHeight)
    {
        calls.append("caret ").append(x).append(' ').append(y).append(' ').append(caretHeight).append(';');
    }

    @Override
    public void copy(String text)
    {
        calls.append("copy ").append(text).append(';');
    }

    @Override
    public int getCoveredHeight()
    {
        return covered;
    }

    @Override
    public void setFullScreen(boolean full)
    {
        fullScreen = full;
    }

    @Override
    public boolean isFullScreen()
    {
        return fullScreen;
    }

    @Override
    public void setCaptured(boolean captured)
    {
        calls.append("captured ").append(captured).append(';');
    }

    @Override
    public void setCursorVisible(boolean visible)
    {
        calls.append("cursor ").append(visible).append(';');
    }

    @Override
    public void setTitle(String title)
    {
        calls.append("title ").append(title).append(';');
    }

    @Override
    public void setIcon(int width, int height, int[] argb)
    {
        calls.append("icon ").append(argb.length).append(';');
    }

    @Override
    public void close()
    {
        calls.append("close;");
    }
}
