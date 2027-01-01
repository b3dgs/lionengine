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

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.launcher.android.GameActivity;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.android.AndroidLogSink;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.android.AssetProvider;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.Showcase;
import com.b3dgs.lionengine.showcase.ShowcaseSetup;

/**
 * Runs a game of the showcase on an Android device: the wiring of {@code DesktopLauncher} for Android (REQ-DOC-001,
 * ADR-0117, ADR-0145, ADR-0153).
 *
 * <p>
 * Each game has its activity, a subclass naming its asset folder, its logical frame and its creation. The {@link
 * GameActivity} of the engine owns the launch (ADR-0487): the platform, its OpenGL ES renderer, the input, the audio
 * backend, the saves in the private files folder of the application, and the release of the game when the activity is
 * destroyed. This class gives it the options every game shares, a full window whose frame fills the screen at the
 * largest scale that keeps its aspect in either orientation ({@link DisplayOptions#initialRequest(ScreenMode, int,
 * int)}, ADR-0317), and creates the game over an {@link AssetProvider} rooted at the folder of the game, whose files
 * the task {@code showcaseAssets} copied from the desktop resources, with its touch controls and what {@link
 * ShowcaseSetup} gives it on every front-end: its devices, the first gamepad slots as the gamepads of the players, its
 * settings, its CRT setting and its sound. Without an audio track the game plays silently. The game then runs on the GL
 * thread; the back key goes back in the menus and quits from the main menu, the game stopping its loop, which finishes
 * the activity.
 * </p>
 *
 * <p>
 * Background: the activity overrides neither {@code onPause} nor {@code onResume}; the game wires its audio system with
 * the background audio pause of {@code composition} ({@code GameWiring.attachAudio}, ADR-0147, ADR-0153) and keeps its
 * settings file up to date ({@link Showcase#keepSettings(com.b3dgs.lionengine.resources.SaveStore)}, ADR-0193), which
 * the platform tells on the GL thread before {@code onPause} returns and after the resume: the settings are saved, if
 * an option changed, within the 200 ms of ADR-0147 (about 4 ms, ADR-0192). Bog and Bone, the one game that
 * uses the network, holds the multicast lock itself while it hosts (ADR-0117 decision 1).
 * </p>
 *
 * @since 11.0.0
 */
public abstract class ShowcaseActivity extends GameActivity
{
    /** Asset folder of Neon Rally. */
    public static final String RALLY = "rally";
    /** Asset folder of Pearl Puff. */
    public static final String REEF = "reef";
    /** Asset folder of Fox Hop. */
    public static final String MEADOW = "meadow";
    /** Asset folder of Star Moth. */
    public static final String NEBULA = "nebula";
    /** Asset folder of Grim Hollow. */
    public static final String HOLLOW = "hollow";
    /** Asset folder of Copper Coast. */
    public static final String COAST = "coast";
    /** Asset folder of Crimson Fell. */
    public static final String FELL = "fell";
    /** Asset folder of Windfall Ridge. */
    public static final String RIDGE = "ridge";
    /** Asset folder of Moonlit Colonnade. */
    public static final String COLONNADE = "colonnade";
    /** Asset folder of the files shared by every game, such as the common strings files. */
    public static final String COMMON = "common";

    /** The asset folder of the game. */
    private final String folder;
    /** The logical frame width, in pixels. */
    private final int width;
    /** The logical frame height, in pixels. */
    private final int height;
    /** The game, once created. */
    private Showcase game;

    /**
     * Creates the activity of a game.
     *
     * @param folder The asset folder of the game.
     * @param width The logical frame width, in pixels.
     * @param height The logical frame height, in pixels.
     */
    protected ShowcaseActivity(String folder, int width, int height)
    {
        super();
        this.folder = folder;
        this.width = width;
        this.height = height;
    }

    /**
     * Creates the game.
     *
     * @param context What the launcher gives the game, its wiring not started.
     * @param resources The resources serving the files of the game from the assets, then the files shared by every
     *            game.
     * @return The game.
     */
    protected abstract Showcase createGame(GameContext context, Resources resources);

    @Override
    protected final LaunchOptions createOptions()
    {
        return LaunchOptions.of(folder, width, height)
                            .withDisplay(DisplayOptions.initialRequest(ScreenMode.FULL_WINDOW, width, height))
                            .withStorage(ShowcaseSetup.STORAGE)
                            .withShaders(createResources())
                            .withLog(new Log(new AndroidLogSink()));
    }

    /**
     * Creates the resources serving the files of the game from the assets, then the files shared by every game.
     *
     * @return The resources.
     */
    private Resources createResources()
    {
        return new Resources(new AssetProvider(getAssets(), folder), new AssetProvider(getAssets(), COMMON));
    }

    /**
     * Creates the game with its touch controls and gives it what the launcher opened.
     *
     * @param context What the launcher gives.
     * @return The first scene of the game.
     */
    @Override
    public final Scene create(GameContext context)
    {
        game = createGame(context, createResources());
        game.enableTouch();
        return ShowcaseSetup.prepare(game, context);
    }

    /**
     * Returns the game, for the device tests.
     *
     * @return The game, once created.
     */
    final Showcase getGame()
    {
        return game;
    }
}
