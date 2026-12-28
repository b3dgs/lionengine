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

import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.RotationBackendContract;

/**
 * Binding of the {@link RotationBackendContract} suite on the OpenGL renderer, over a fake binding that draws no pixel:
 * the rotated frames are presented and the checks of the pixels are skipped; {@code GlQuadsTest} checks the rotated
 * vertices, and the binding of the suite on desktop OpenGL ({@code platform-lwjgl}) the pixels (ADR-0557,
 * REQ-SPRITE-019).
 */
final class GlRotationContractTest extends RotationBackendContract
{
    @Override
    protected RenderBackend createBackend()
    {
        return new GlRenderBackend(GlFixtures.platform(WIDTH, HEIGHT, new FakeGlContext()), GlFixtures.resources());
    }

    @Override
    protected boolean isGpu()
    {
        return true;
    }

    @Override
    protected boolean isDrawn()
    {
        return false;
    }
}
