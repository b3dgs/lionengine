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
package com.b3dgs.lionengine.editor.view;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.EditorExtension;
import com.b3dgs.lionengine.editor.EditorPictures;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.ViewPlatform;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The pictures of the documents drawn off screen by the views the window shows (editor-agents.md decision 1,
 * ADR-0414): the view of the format, of the table of {@link PreviewScenes}, created with the size asked in an
 * {@link EngineView} over a {@link ViewPlatform} and the
 * {@link AwtRenderBackend}, as the window creates them, so the same document, size and steps give the pixels of the
 * window (REQ-EDIT-006). A level is shown centered at the zoom {@value LevelPreview#MIN_ZOOM}. The fixed steps run one
 * by one on the clock of the view, which never moves, then one frame is drawn and read by the frame capture of the
 * renderer.
 *
 * <p>
 * Runs on the calling thread, which becomes the runtime thread of the view for the call and needs no display; the
 * platform, the view and what it loaded are released before {@link #draw} returns. Holds no state.
 * </p>
 *
 * <p>
 * It is also the {@link EditorExtension} that gives itself to the registry (ADR-0469): a launcher without the window
 * whose command {@code render} draws is {@code EditorLauncher.run(args, new ViewPictures(), new GameExtension())}. The
 * launcher of the window gives it by itself.
 * </p>
 *
 * @since 11.0.0
 */
public final class ViewPictures implements EditorPictures, EditorExtension
{
    /** The clock of the view, which never moves: the steps are run one by one. */
    private static final long NOW = 0L;

    /**
     * Runs the steps, then one frame, and reads it.
     *
     * @param platform The platform.
     * @param view The view.
     * @param width The width.
     * @param height The height.
     * @param steps The steps.
     * @return The pixels.
     */
    private static PixelBuffer capture(ViewPlatform platform, EngineView view, int width, int height, int steps)
    {
        if (view.getScene() instanceof final LevelPreview level && level.getRefusal() != null)
        {
            throw new IllegalArgumentException(level.getRefusal());
        }
        final int[] pixels = new int[width * height];
        view.setFrameListener(presented -> presented.capture(FrameSource.LOGICAL, pixels));
        platform.start(view.getLoop(), view.getLoop().getInbox());
        for (int i = 0; i < steps; i++)
        {
            view.step();
        }
        platform.iterate();
        final PixelBuffer picture = new PixelBuffer(width, height);
        picture.setPixels(pixels);
        return picture;
    }

    /**
     * Creates the pictures.
     */
    public ViewPictures()
    {
        super();
    }

    @Override
    public void register(EditorRegistry registry)
    {
        registry.setPictures(this);
    }

    @Override
    public boolean isDrawn(EditorRegistry registry, String format)
    {
        return PreviewScenes.has(registry, format);
    }

    @Override
    public PixelBuffer draw(EditDocument document,
                            EditorRegistry registry,
                            Resources resources,
                            int width,
                            int height,
                            int steps)
    {
        if (document == null || registry == null || resources == null)
        {
            throw new IllegalArgumentException("Document, registry and resources must not be null");
        }
        if (steps < 0)
        {
            throw new IllegalArgumentException("Steps negative: " + steps);
        }
        final Log log = new Log();
        final ViewPlatform platform = new ViewPlatform(width, height, log.getSink());
        try
        {
            final AwtRenderBackend backend = new AwtRenderBackend(platform);
            platform.attach(backend);
            final EngineView view = new EngineView(backend,
                                                   width,
                                                   height,
                                                   created -> PreviewScenes.create(document,
                                                                                   registry,
                                                                                   resources,
                                                                                   created.getTextureStore(),
                                                                                   width,
                                                                                   height),
                                                   () -> NOW,
                                                   log);
            try
            {
                return capture(platform, view, width, height, steps);
            }
            finally
            {
                view.close();
            }
        }
        finally
        {
            platform.close();
        }
    }
}
