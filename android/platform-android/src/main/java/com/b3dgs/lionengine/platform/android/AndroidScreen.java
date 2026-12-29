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
package com.b3dgs.lionengine.platform.android;

import android.app.Activity;
import android.content.Context;
import android.graphics.Insets;
import android.graphics.Point;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.view.Display;
import android.view.DisplayCutout;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;

import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.ScreenMode;

/**
 * Screen of the Android platform: the display modes of the device, the mode in effect, the system bars, the place of
 * the surface inside the insets of the window, and the display mode the window asks the system for (ADR-0043,
 * ADR-0061, ADR-0114, ADR-0144, REQ-DISPLAY-001, REQ-DISPLAY-003, REQ-DISPLAY-011).
 *
 * <p>
 * The window is laid out edge to edge, the system bars shown in {@link ScreenMode#WINDOWED} and hidden in the other
 * screen modes (shown again for a while by a swipe); the surface is kept inside the margins of {@link AndroidInsets} by
 * the margins of its layout parameters, when its parent gives margins (the content of the activity does). In
 * {@link ScreenMode#FULL_SCREEN} the window asks the system for the target mode ({@code preferredDisplayModeId},
 * API 23), otherwise for none. The system tells each change of the display
 * ({@code DisplayManager.DisplayListener}, API 17): the mode then in effect is given to the platform, as is the window
 * size of the windowed screen mode at each change of the insets or of the layout, and the insets of the system gestures
 * inside the surface are measured then ({@link AndroidSafeArea}). Main thread.
 * </p>
 */
final class AndroidScreen implements DisplayManager.DisplayListener,
                          View.OnApplyWindowInsetsListener,
                          View.OnLayoutChangeListener
{
    /**
     * Flags of the window laid out edge to edge below API 30, the system bars shown (API 16). Without
     * {@code SYSTEM_UI_FLAG_LAYOUT_STABLE}: with it, the system window insets would be those of the bars even while
     * they are hidden, and a view of the window fitting them would keep the bars' place in the full-screen modes.
     */
    @SuppressWarnings("deprecation")
    private static final int EDGE_TO_EDGE = View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN;
    /** Flags of the system bars hidden below API 30: edge to edge, immersive and sticky (API 19). */
    @SuppressWarnings("deprecation")
    private static final int IMMERSIVE = EDGE_TO_EDGE
                                         | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                         | View.SYSTEM_UI_FLAG_FULLSCREEN
                                         | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;

    /**
     * Reads the display modes of a display.
     *
     * @param display The display.
     * @return The modes of the system.
     */
    @SuppressWarnings("deprecation")
    static AndroidModes readModes(Display display)
    {
        final Point real = new Point();
        display.getRealSize(real);
        final Display.Mode current = display.getMode();
        final Display.Mode[] supported = display.getSupportedModes();
        final Display.Mode[] modes = supported.length > 0 ? supported : new Display.Mode[]
        {
            current
        };
        final int[] ids = new int[modes.length];
        final int[] widths = new int[modes.length];
        final int[] heights = new int[modes.length];
        final float[] rates = new float[modes.length];
        for (int i = 0; i < modes.length; i++)
        {
            ids[i] = modes[i].getModeId();
            widths[i] = modes[i].getPhysicalWidth();
            heights[i] = modes[i].getPhysicalHeight();
            rates[i] = modes[i].getRefreshRate();
        }
        final boolean turned = AndroidModes.isTurned(current.getPhysicalWidth(),
                                                     current.getPhysicalHeight(),
                                                     real.x,
                                                     real.y);
        return new AndroidModes(ids, widths, heights, rates, turned);
    }

    /**
     * Reads the insets of the window. The bars are read as the system window insets the surface receives while they
     * are shown ({@code WINDOWED}), so that a parent of the surface that already fits them (and consumes them) is not
     * counted twice, and as the stable insets while they are hidden, for the window size of {@code WINDOWED}.
     *
     * @param insets The insets the window gives to the surface.
     * @param windowed {@code true} if the bars are shown.
     * @return The insets of the system bars as shown and of the display cutout.
     */
    @SuppressWarnings("deprecation")
    private static AndroidInsets readInsets(WindowInsets insets, boolean windowed)
    {
        final int[] bars = new int[AndroidInsets.SIDES];
        final int[] cutout = new int[AndroidInsets.SIDES];
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
        {
            final int types = WindowInsets.Type.systemBars();
            final Insets shown = windowed ? insets.getInsets(types) : insets.getInsetsIgnoringVisibility(types);
            final Insets safe = insets.getInsets(WindowInsets.Type.displayCutout());
            set(bars, shown.left, shown.top, shown.right, shown.bottom);
            set(cutout, safe.left, safe.top, safe.right, safe.bottom);
        }
        else if (windowed)
        {
            set(bars,
                insets.getSystemWindowInsetLeft(),
                insets.getSystemWindowInsetTop(),
                insets.getSystemWindowInsetRight(),
                insets.getSystemWindowInsetBottom());
            readCutout(insets, cutout);
        }
        else
        {
            set(bars,
                insets.getStableInsetLeft(),
                insets.getStableInsetTop(),
                insets.getStableInsetRight(),
                insets.getStableInsetBottom());
            readCutout(insets, cutout);
        }
        return new AndroidInsets(bars, cutout);
    }

    /**
     * Reads the safe insets of the display cutout below API 30: from API 28, none before.
     *
     * @param insets The insets the window gives to the surface.
     * @param cutout The sides to set.
     */
    private static void readCutout(WindowInsets insets, int[] cutout)
    {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
        {
            final DisplayCutout safe = insets.getDisplayCutout();
            if (safe != null)
            {
                set(cutout,
                    safe.getSafeInsetLeft(),
                    safe.getSafeInsetTop(),
                    safe.getSafeInsetRight(),
                    safe.getSafeInsetBottom());
            }
        }
    }

    /**
     * Reads the insets of the system gestures, whether the system bars are shown or hidden: hidden, the first gesture
     * shows them again.
     *
     * @param insets The insets of the window.
     * @return The insets by side, zero below API 29.
     */
    @SuppressWarnings("deprecation")
    private static int[] readGestures(WindowInsets insets)
    {
        final int[] gestures = new int[AndroidInsets.SIDES];
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
        {
            final Insets system;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
            {
                system = insets.getInsetsIgnoringVisibility(WindowInsets.Type.systemGestures());
            }
            else
            {
                system = insets.getSystemGestureInsets();
            }
            set(gestures, system.left, system.top, system.right, system.bottom);
        }
        return gestures;
    }

    /**
     * Sets the four sides of insets.
     *
     * @param sides The sides to set.
     * @param left The left inset.
     * @param top The top inset.
     * @param right The right inset.
     * @param bottom The bottom inset.
     */
    private static void set(int[] sides, int left, int top, int right, int bottom)
    {
        sides[AndroidInsets.LEFT] = left;
        sides[AndroidInsets.TOP] = top;
        sides[AndroidInsets.RIGHT] = right;
        sides[AndroidInsets.BOTTOM] = bottom;
    }

    /** Activity of the platform. */
    private final Activity activity;
    /** Surface of the platform. */
    private final AndroidView view;
    /** Default display of the activity. */
    private final Display display;
    /** Display modes of the device. */
    private final AndroidModes modes;
    /** Insets of the system gestures inside the surface. */
    private final AndroidSafeArea safeArea = new AndroidSafeArea();
    /** Text entry. */
    private final AndroidTextEntry textEntry;
    /** Clipboard. */
    private final AndroidClipboard clipboard;
    /** Platform told of the changes, {@code null} until the start. */
    private AndroidPlatform platform;
    /** Screen mode realized by the window. */
    private ScreenMode screenMode = ScreenMode.FULL_WINDOW;
    /** Last insets of the window. */
    private AndroidInsets insets = AndroidInsets.NONE;

    /**
     * Creates the screen of an activity and reads the modes of its display.
     *
     * @param activity The activity.
     * @param view The surface.
     */
    @SuppressWarnings("deprecation")
    AndroidScreen(Activity activity, AndroidView view)
    {
        this.activity = activity;
        this.view = view;
        textEntry = new AndroidTextEntry(activity, view);
        clipboard = new AndroidClipboard(activity);
        display = activity.getWindowManager().getDefaultDisplay();
        modes = readModes(display);
    }

    /**
     * Returns the surface.
     *
     * @return The surface given at creation.
     */
    AndroidView getView()
    {
        return view;
    }

    /**
     * Returns the display modes of the device.
     *
     * @return The modes.
     */
    AndroidModes getModes()
    {
        return modes;
    }

    /**
     * Returns the insets of the system gestures inside the surface.
     *
     * @return The area, measured from the start.
     */
    AndroidSafeArea getSafeArea()
    {
        return safeArea;
    }

    /**
     * Returns the text entry.
     *
     * @return The text entry.
     */
    AndroidTextEntry getTextEntry()
    {
        return textEntry;
    }

    /**
     * Returns the clipboard.
     *
     * @return The clipboard.
     */
    AndroidClipboard getClipboard()
    {
        return clipboard;
    }

    /**
     * Reads the display mode in effect.
     *
     * @return The mode of the display.
     */
    DisplayMode readCurrent()
    {
        final Display.Mode mode = display.getMode();
        return modes.toMode(mode.getPhysicalWidth(), mode.getPhysicalHeight(), mode.getRefreshRate());
    }

    /**
     * Starts following the display, the insets and the layout of the surface, telling the changes to the platform.
     *
     * @param owner The platform.
     */
    void start(AndroidPlatform owner)
    {
        platform = owner;
        view.setOnApplyWindowInsetsListener(this);
        view.addOnLayoutChangeListener(this);
        textEntry.open();
        final DisplayManager manager = (DisplayManager) activity.getSystemService(Context.DISPLAY_SERVICE);
        if (manager != null)
        {
            manager.registerDisplayListener(this, null);
        }
    }

    /**
     * Stops following the display.
     */
    void stop()
    {
        final DisplayManager manager = (DisplayManager) activity.getSystemService(Context.DISPLAY_SERVICE);
        if (manager != null)
        {
            manager.unregisterDisplayListener(this);
        }
        view.setOnApplyWindowInsetsListener(null);
        view.removeOnLayoutChangeListener(this);
        textEntry.close();
    }

    /**
     * Realizes a screen mode and asks the system for a display mode.
     *
     * @param mode The screen mode.
     * @param target The display mode to ask for, {@code null} for none.
     */
    void realize(ScreenMode mode, DisplayMode target)
    {
        screenMode = mode;
        applyBars();
        final Window window = activity.getWindow();
        final WindowManager.LayoutParams attributes = window.getAttributes();
        attributes.preferredDisplayModeId = target == null ? AndroidModes.NO_ID : modes.getId(target);
        window.setAttributes(attributes);
        applyMargins();
        view.requestApplyInsets();
    }

    /**
     * Shows or hides the system bars for the realized screen mode, the window laid out edge to edge; called again at
     * each resume and focus gain, the system showing the bars again on its own.
     */
    @SuppressWarnings("deprecation")
    void applyBars()
    {
        final Window window = activity.getWindow();
        final boolean windowed = screenMode == ScreenMode.WINDOWED;
        if (windowed)
        {
            window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
        {
            window.setDecorFitsSystemWindows(false);
            final WindowInsetsController controller = window.getInsetsController();
            if (controller != null && windowed)
            {
                controller.show(WindowInsets.Type.systemBars());
            }
            else if (controller != null)
            {
                controller.hide(WindowInsets.Type.systemBars());
                controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        }
        else
        {
            window.getDecorView().setSystemUiVisibility(windowed ? EDGE_TO_EDGE : IMMERSIVE);
        }
    }

    /**
     * Sets the margins of the surface for the realized screen mode and the last insets, when its parent gives margins.
     */
    private void applyMargins()
    {
        final ViewGroup.LayoutParams params = view.getLayoutParams();
        if (params instanceof final ViewGroup.MarginLayoutParams margins)
        {
            final int left = insets.getMargin(screenMode, AndroidInsets.LEFT);
            final int top = insets.getMargin(screenMode, AndroidInsets.TOP);
            final int right = insets.getMargin(screenMode, AndroidInsets.RIGHT);
            final int bottom = insets.getMargin(screenMode, AndroidInsets.BOTTOM);
            final boolean horizontal = margins.leftMargin != left || margins.rightMargin != right;
            if (horizontal || margins.topMargin != top || margins.bottomMargin != bottom)
            {
                margins.setMargins(left, top, right, bottom);
                view.setLayoutParams(margins);
            }
        }
    }

    /**
     * Tells the platform the window size of the windowed screen mode: the space the parent gives to the surface and
     * its margins, less the margins of {@code WINDOWED}.
     */
    private void tellWindowSize()
    {
        int width = view.getWidth();
        int height = view.getHeight();
        final ViewGroup.LayoutParams params = view.getLayoutParams();
        if (params instanceof final ViewGroup.MarginLayoutParams margins)
        {
            width += margins.leftMargin + margins.rightMargin;
            height += margins.topMargin + margins.bottomMargin;
        }
        if (platform != null && width > 0 && height > 0)
        {
            platform.windowSizeChanged(insets.getWindowWidth(width), insets.getWindowHeight(height));
        }
    }

    /**
     * Measures the insets of the system gestures inside the surface, once it is laid out: those of the window, whatever
     * a parent of the surface consumes, less the distance from the edges of the window to those of the surface.
     */
    private void measureSafeArea()
    {
        final WindowInsets window = view.getRootWindowInsets();
        if (window != null && view.getWidth() > 0 && view.getHeight() > 0)
        {
            final int[] position = new int[2];
            view.getLocationInWindow(position);
            final View root = view.getRootView();
            final int[] outside = new int[AndroidInsets.SIDES];
            set(outside,
                position[0],
                position[1],
                root.getWidth() - position[0] - view.getWidth(),
                root.getHeight() - position[1] - view.getHeight());
            safeArea.measure(readGestures(window), outside);
        }
    }

    @Override
    public WindowInsets onApplyWindowInsets(View target, WindowInsets windowInsets)
    {
        insets = readInsets(windowInsets, screenMode == ScreenMode.WINDOWED);
        applyMargins();
        tellWindowSize();
        measureSafeArea();
        return target.onApplyWindowInsets(windowInsets);
    }

    @Override
    public void onLayoutChange(View target,
                               int left,
                               int top,
                               int right,
                               int bottom,
                               int oldLeft,
                               int oldTop,
                               int oldRight,
                               int oldBottom)
    {
        tellWindowSize();
        measureSafeArea();
    }

    @Override
    public void onDisplayAdded(int displayId)
    {
        // Only the display of the activity is followed.
    }

    @Override
    public void onDisplayRemoved(int displayId)
    {
        // The display of the activity stays while it lives.
    }

    @Override
    public void onDisplayChanged(int displayId)
    {
        if (platform != null && displayId == display.getDisplayId())
        {
            platform.displayModeChanged(readCurrent());
        }
    }
}
