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
package com.b3dgs.lionengine.examples.editor;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.inspector.InspectorModel;
import com.b3dgs.lionengine.editor.inspector.InspectorRow;
import com.b3dgs.lionengine.editor.view.EngineView;
import com.b3dgs.lionengine.editor.view.ParticlePreview;
import com.b3dgs.lionengine.render.RenderBackend;

/**
 * The preview of a particle file in the desktop editor, headless (desktop-editor.md "The particle editor",
 * REQ-EDIT-006, REQ-EDIT-012, ADR-0366).
 *
 * <p>
 * The editor opens the project folder in a {@link Workspace} with the registry of the engine, opens the particle file
 * {@value #DUST} as a document, and runs a view of the engine ({@link EngineView}) whose scene is the
 * {@link ParticlePreview} of the document: one emitter built from the file as a game builds it, at the center of the
 * logical frame of the registry, drawn by the render backend of the view. The view is paused and run one step at a
 * time, each step followed by a frame, as the step button of the particle tab does. After step {@value #CHANGE_STEP}
 * the inspector of the document ({@link InspectorModel}) changes the rate of the file from {@value #OLD_RATE} to
 * {@value #NEW_RATE} particles per second, as its spinner does: the group goes through the workspace, which checks
 * it with the particle reader of the engine, then the preview gives the new definition to its emitter through the
 * {@code ParticleReloader} of {@code edit-live}, so that step {@value #CHANGE_STEP} + 1 emits at the new rate, the
 * particles alive keeping their state. The file on the disk is not written: saving is the user's choice.
 * </p>
 *
 * @since 11.0.0
 */
public final class ParticlePreviewExample
{
    /** Path of the particle file in the project folder. */
    public static final String DUST = "particles/dust.json";
    /** Rate of the file, in particles per second. */
    public static final long OLD_RATE = 8L;
    /** Rate after the change, in particles per second. */
    public static final long NEW_RATE = 32L;
    /** Step after which the inspector changes the rate, from 1. */
    public static final int CHANGE_STEP = 30;
    /** Steps run, one frame after each. */
    public static final int STEPS = 60;
    /** Pointer of the rate in the file. */
    private static final String RATE = "/rate";

    /**
     * Private constructor.
     */
    private ParticlePreviewExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the row of the rate of an inspector.
     *
     * @param inspector The inspector of a particle file.
     * @return The row of {@value #RATE}.
     * @throws IllegalStateException If the inspector has none.
     */
    private static InspectorRow getRate(InspectorModel inspector)
    {
        final List<InspectorRow> rows = inspector.getRows();
        for (int i = 0; i < rows.size(); i++)
        {
            if (RATE.equals(rows.get(i).getPointer()))
            {
                return rows.get(i);
            }
        }
        throw new IllegalStateException("No row " + RATE);
    }

    /**
     * Opens the particle file of a project, runs its preview for {@value #STEPS} steps, the rate changed after step
     * {@value #CHANGE_STEP}, then closes the view.
     *
     * @param folder The project folder, holding {@value #DUST}.
     * @param backend The render backend of the view, which presents a frame after each step.
     * @param log The log of the loop of the view.
     * @return What the editor saw.
     * @throws IOException If the particle file cannot be read.
     */
    public static Result run(File folder, RenderBackend backend, Log log) throws IOException
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        final Workspace workspace = new Workspace(registry, List.of(folder));
        final File file = folder.toPath().resolve(DUST).toFile();
        final int width = registry.getLogicalWidth();
        final int height = registry.getLogicalHeight();
        // #region particle-preview
        final EditDocument document = workspace.open(file);
        final EngineView view = new EngineView(backend,
                                               width,
                                               height,
                                               renderer -> new ParticlePreview(document,
                                                                               renderer.getTextureStore(),
                                                                               width,
                                                                               height),
                                               () -> 0L,
                                               log);
        final ParticlePreview preview = (ParticlePreview) view.getScene();
        final InspectorModel inspector = new InspectorModel(workspace, file);
        view.pause();
        int changedAt = 0;
        for (int step = 1; step <= STEPS; step++)
        {
            view.step();
            view.getLoop().iterate();
            if (changedAt == 0 && Math.round(preview.getEmitter().getDefinition().getRate()) == NEW_RATE)
            {
                changedAt = step;
            }
            if (step == CHANGE_STEP)
            {
                inspector.change(getRate(inspector), Long.valueOf(NEW_RATE));
                preview.reload(workspace.getDocument(file));
            }
        }
        // #endregion particle-preview
        final double rate = preview.getEmitter().getDefinition().getRate();
        final int alive = preview.getEmitter().getCount();
        view.close();
        return new Result(changedAt,
                          rate,
                          alive,
                          new String(workspace.getDocument(file).toBytes(), StandardCharsets.UTF_8));
    }

    /**
     * What the editor saw.
     *
     * @param changedAt The first step run by the emitter at the new rate, {@code 0} if none.
     * @param rate The rate of the emitter at the end, in particles per second.
     * @param alive The particles alive at the end.
     * @param document The particle file as the workspace holds it, in its canonical form, not saved.
     * @since 11.0.0
     */
    public record Result(int changedAt, double rate, int alive, String document)
    {
        // Value type of the example.
    }
}
