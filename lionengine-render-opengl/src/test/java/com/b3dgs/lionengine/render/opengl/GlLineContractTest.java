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
package com.b3dgs.lionengine.render.opengl;

import com.b3dgs.lionengine.render.LineBackendContract;
import com.b3dgs.lionengine.render.RenderBackend;

/**
 * Binds the line contract of the {@code render-api} test JAR to the OpenGL renderer over the fake binding: every frame
 * of the suite is presented without error; the fake binding draws no pixel, so the checks of the pixels are skipped
 * here and run on a real context by the binding of {@code platform-lwjgl} (ADR-0256, ADR-0260, REQ-FLOOR-002,
 * REQ-RASTER-002).
 */
final class GlLineContractTest extends LineBackendContract
{
    @Override
    protected RenderBackend createBackend()
    {
        return new GlRenderBackend(GlFixtures.platform(WIDTH, HEIGHT, new FakeGlContext()), GlFixtures.resources());
    }

    /**
     * The fake binding draws no pixel.
     */
    @Override
    protected boolean isDrawn()
    {
        return false;
    }
}
