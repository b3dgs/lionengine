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
package com.b3dgs.lionengine.platform.ios;

import org.robovm.apple.uikit.UIRectEdge;
import org.robovm.apple.uikit.UIViewController;

/**
 * Controller of the view of {@link IosPlatform}: no status bar, the home indicator dimmed, and the system gestures of
 * the edges asked twice, so that a finger of the player near an edge does not leave the game. Main thread.
 */
final class IosController extends UIViewController
{
    /**
     * Creates the controller.
     *
     * @param view The view of the platform.
     */
    IosController(IosView view)
    {
        super();
        setView(view);
    }

    @Override
    public boolean prefersStatusBarHidden()
    {
        return true;
    }

    @Override
    public boolean prefersHomeIndicatorAutoHidden()
    {
        // A hidden indicator gives the first swipe to the system: dimmed by the deferred gestures instead.
        return false;
    }

    @Override
    public UIRectEdge getPreferredScreenEdgesDeferringSystemGestures()
    {
        return UIRectEdge.All;
    }
}
