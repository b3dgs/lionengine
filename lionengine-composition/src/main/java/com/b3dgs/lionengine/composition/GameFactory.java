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
package com.b3dgs.lionengine.composition;

import com.b3dgs.lionengine.runtime.Scene;

/**
 * Creates a game for the launcher of its front-end, which gives it everything it needs in a {@link GameContext} and
 * runs the scene it returns (ADR-0487).
 *
 * <p>
 * The same factory serves the launchers of every front-end ({@code AwtLauncher}, {@code LwjglLauncher}, the
 * {@code WebLauncher} of a web page, and the {@code GameActivity} of Android and the {@code GameApplication} of iOS,
 * which are one), and a headless test through {@link GameLaunch}.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface GameFactory
{
    /**
     * Creates the game: loads what it needs before its first frame, adds its input states with
     * {@link GameContext#addInput(com.b3dgs.lionengine.input.InputState)} and tells what to release at the end with
     * {@link GameContext#onClose(Runnable)}. Called once, on the thread that creates the platform, before the loop
     * starts.
     *
     * @param context What the front-end gives the game (never {@code null}).
     * @return The first scene, entered at the first frame boundary, or {@code null} when the game already gave it to
     *         the scene manager of the wiring, as a scene flow started on it does ({@link GameWiring#start()}).
     */
    Scene create(GameContext context);
}
