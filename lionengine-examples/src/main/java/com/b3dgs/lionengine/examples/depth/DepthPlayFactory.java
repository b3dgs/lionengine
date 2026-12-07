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
package com.b3dgs.lionengine.examples.depth;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * Creates the scene a depth launcher runs, from what the launcher loaded on its renderer (REQ-DOC-001, ADR-0254).
 *
 * <p>
 * {@link DepthDesktop} and {@link DepthLwjgl} call it once, before the platform starts, on the thread that creates the
 * game. The launcher owns the three arguments: it keeps them for the whole run, closes the scene when the platform has
 * stopped, then releases the font. A scene takes what it needs and leaves the rest.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface DepthPlayFactory
{
    /**
     * Creates the scene.
     *
     * @param cache The image cache of the game on the texture store of the renderer, serving the images of
     *            {@link DepthArt} (never {@code null}); the scene loads its images from it and releases them in
     *            {@link DepthPlay#close()}.
     * @param textures The texture store of the renderer, for the textures the scene creates itself (never
     *            {@code null}).
     * @param font The font of the game, loaded by the launcher and released by it after the scene is closed (never
     *            {@code null}).
     * @return The scene, not yet stepped.
     */
    DepthPlay create(ImageCache cache, TextureStore textures, BitmapFont font);
}
