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
package com.b3dgs.lionengine.showcase.android;

import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.PackageManager.NameNotFoundException;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.Showcase;
import com.b3dgs.lionengine.showcase.meadow.app.DevelopmentBuild;
import com.b3dgs.lionengine.showcase.meadow.app.Game;

/**
 * Fox Hop on an Android device (ADR-0145): virtual buttons run left and right at the bottom left, jump at the
 * bottom right and pause at the top right; the source of the game is the one of the desktop launcher {@code FoxHop}.
 *
 * <p>
 * In an application built with the Gradle property {@code showcase.develop=true}, whose manifest then holds the
 * meta-data {@value DevelopmentBuild#META_DATA} as {@code true}, the game holds its in-game editor
 * (in-game-editor.md, batch 7; REQ-EDIT-004, REQ-EDIT-005): two fingers held for a second on the frame, neither on a
 * button, open it over the play scene with the touch front-end, and the back key closes it. Without the property the
 * meta-data is {@code false} and the game holds none. With the property, the in-game editor also starts the session
 * of the desktop editor ({@code EditorSessions} of the development source folder, editor-attachment.md batch 7,
 * ADR-0407): UDP on every interface and TCP on {@code 127.0.0.1} of the device, port 19890, for
 * {@code adb forward tcp:19890 tcp:19890}; without it, the {@code EditorSessions} of the standard folder starts none
 * and the application links no class of {@code edit-session}.
 * </p>
 *
 * @since 11.0.0
 */
public final class FoxHopAndroid extends ShowcaseActivity
{
    /** Message logged when the manifest of the application cannot be read. */
    private static final String NO_MANIFEST = "No manifest, the game holds no in-game editor:";

    /**
     * Creates the activity.
     */
    public FoxHopAndroid()
    {
        super(MEADOW, Game.WIDTH, Game.HEIGHT);
    }

    @Override
    protected Showcase create(Platform platform, RenderBackend renderer, Resources resources, Log log)
    {
        final Game game;
        if (isDevelopment(log))
        {
            game = DevelopmentBuild.createEditing(platform,
                                                  renderer,
                                                  resources,
                                                  System::nanoTime,
                                                  log,
                                                  EditorSessions.create(System::nanoTime, log));
        }
        else
        {
            game = DevelopmentBuild.create(platform, renderer, resources, System::nanoTime, log);
        }
        return game;
    }

    /**
     * Reads the meta-data of the manifest that makes the application a development build.
     *
     * @param log The log of the game, given a manifest that cannot be read.
     * @return {@code true} for an application built with {@code showcase.develop=true}.
     */
    @SuppressWarnings("deprecation")
    private boolean isDevelopment(Log log)
    {
        Object value = null;
        try
        {
            final ApplicationInfo info = getPackageManager().getApplicationInfo(getPackageName(),
                                                                                PackageManager.GET_META_DATA);
            if (info.metaData != null)
            {
                value = info.metaData.get(DevelopmentBuild.META_DATA);
            }
        }
        catch (final NameNotFoundException exception)
        {
            log.log(LogLevel.WARNING, NO_MANIFEST, exception);
        }
        return DevelopmentBuild.isDevelopment(value);
    }
}
