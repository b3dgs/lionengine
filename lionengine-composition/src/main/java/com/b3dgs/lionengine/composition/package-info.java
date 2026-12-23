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

/**
 * Optional ready-made scene composition: world, views, tile map, background, music, camera follow adapter, the audio
 * paused in the background ({@link com.b3dgs.lionengine.composition.BackgroundAudioPause}), the loop wiring, and what
 * the launcher of each front-end shares ({@link com.b3dgs.lionengine.composition.GameLaunch}, ADR-0487). The launchers
 * ({@code launcher-awt}, {@code launcher-lwjgl}, {@code launcher-android}) depend on it, and the desktop editor, which
 * checks the objects of a level with it. The objects, the change and the progress of a level are the package
 * {@code com.b3dgs.lionengine.composition.level}.
 */
package com.b3dgs.lionengine.composition;
