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
package com.b3dgs.lionengine.launcher.ios;

import org.robovm.apple.uikit.UIApplication;
import org.robovm.apple.uikit.UIScene;
import org.robovm.apple.uikit.UISceneConnectionOptions;
import org.robovm.apple.uikit.UISceneSession;
import org.robovm.apple.uikit.UIWindow;
import org.robovm.apple.uikit.UIWindowScene;
import org.robovm.apple.uikit.UIWindowSceneDelegateAdapter;

/**
 * Only scene of {@link GameApplication}: it opens the window and starts the game when the system connects it.
 */
public final class GameScene extends UIWindowSceneDelegateAdapter
{
    /** Window of the game, {@code null} until connected. */
    private UIWindow window;

    /**
     * Creates the scene, by the system.
     */
    public GameScene()
    {
        super();
    }

    @Override
    public void willConnect(UIScene scene, UISceneSession session, UISceneConnectionOptions options)
    {
        window = new UIWindow((UIWindowScene) scene);
        ((GameApplication) UIApplication.getSharedApplication().getDelegate()).launch(window);
    }

    @Override
    public void sceneDidDisconnect(UIScene scene)
    {
        ((GameApplication) UIApplication.getSharedApplication().getDelegate()).end();
        window = null;
    }

    @Override
    public UIWindow getWindow()
    {
        return window;
    }

    @Override
    public void setWindow(UIWindow shown)
    {
        window = shown;
    }
}
