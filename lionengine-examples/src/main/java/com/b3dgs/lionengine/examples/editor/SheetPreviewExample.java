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
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.EngineView;
import com.b3dgs.lionengine.editor.view.SheetPreview;
import com.b3dgs.lionengine.graphics.AnimatedSprite;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The preview of a sprite sheet file in the desktop editor, headless (object-editors.md "The sprite sheet editor",
 * REQ-EDIT-006, REQ-EDIT-012, ADR-0371).
 *
 * <p>
 * The editor opens the project folder in a {@link Workspace} with the registry of the engine, opens the sheet file
 * {@value #HERO} as a document, and runs a view of the engine ({@link EngineView}) whose scene is the
 * {@link SheetPreview} of the document, in its animation mode: the walk of the sheet played by an animated sprite at
 * the center of the logical frame, as a game plays it, its image {@code hero.png} read from the resources of the
 * project folder, the resource root of the file. The
 * view is paused and run one step at a time, each step followed by a frame, as the step button of the sheet tab does.
 * After step {@value #CHANGE_STEP} a group gives the walk a frame duration of {@value #NEW_DURATION} seconds instead of
 * {@value #OLD_DURATION}: the workspace checks it with the sheet reader of the engine, then the preview gives the new
 * animation to its sprite through the {@code SheetReloader} of {@code edit-live}, which keeps the frame and the time
 * spent in it, so that the next steps stay on that frame. After step {@value #REBUILD_STEP} a group halves the width
 * of the cells: the reloader refuses other cells, so the preview builds the sheet again from the document and plays
 * the walk from its start. The file on the disk is not written: saving is the user's choice.
 * </p>
 *
 * @since 11.0.0
 */
public final class SheetPreviewExample
{
    /** Path of the sheet file in the project folder, which is its resource root. */
    public static final String HERO = "hero.json";
    /** Duration of a frame of the walk in the file, in seconds. */
    public static final double OLD_DURATION = 0.1;
    /** Duration of a frame of the walk after the change, in seconds. */
    public static final double NEW_DURATION = 0.5;
    /** Width of the cells after the second change, in pixels. */
    public static final long NEW_CELL_WIDTH = 8L;
    /** Step after which the duration changes, from 1. */
    public static final int CHANGE_STEP = 20;
    /** Step after which the width of the cells changes, from 1. */
    public static final int REBUILD_STEP = 40;
    /** Steps run, one frame after each. */
    public static final int STEPS = 60;
    /** Name of the walk animation. */
    public static final String WALK = "walk";
    /** Pointer of the duration of a frame of the walk. */
    private static final String DURATION = "/animations/walk/frameDuration";
    /** Pointer of the width of the cells. */
    private static final String CELL_WIDTH = "/cellWidth";
    /** Label of the groups of the example. */
    private static final String LABEL = "Sheet";

    /**
     * Private constructor.
     */
    private SheetPreviewExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Opens the sheet file of a project, plays its walk for {@value #STEPS} steps, the duration changed after step
     * {@value #CHANGE_STEP} and the cells after step {@value #REBUILD_STEP}, then closes the view.
     *
     * @param folder The project folder, holding {@value #HERO} and its image.
     * @param resources The resources the sheet file is read with: the project folder as a resource root.
     * @param backend The render backend of the view, which presents a frame after each step.
     * @param log The log of the loop of the view.
     * @return What the editor saw.
     * @throws IOException If the sheet file cannot be read.
     */
    public static Result run(File folder, Resources resources, RenderBackend backend, Log log) throws IOException
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        final Workspace workspace = new Workspace(registry, List.of(folder));
        final File file = folder.toPath().resolve(HERO).toFile();
        final int width = registry.getLogicalWidth();
        final int height = registry.getLogicalHeight();
        // #region sheet-preview
        final EditDocument document = workspace.open(file);
        final EngineView view = new EngineView(backend,
                                               width,
                                               height,
                                               renderer -> new SheetPreview(document,
                                                                            resources,
                                                                            renderer.getTextureStore(),
                                                                            width,
                                                                            height),
                                               () -> 0L,
                                               log);
        final SheetPreview preview = (SheetPreview) view.getScene();
        preview.setMode(SheetPreview.Mode.ANIMATION);
        preview.selectAnimation(WALK);
        view.pause();
        final int[] switches = new int[2];
        boolean kept = false;
        for (int step = 1; step <= STEPS; step++)
        {
            final int frame = preview.getSprite().getFrameIndex();
            view.step();
            view.getLoop().iterate();
            if (preview.getSprite().getFrameIndex() != frame && step <= REBUILD_STEP)
            {
                switches[step <= CHANGE_STEP ? 0 : 1]++;
            }
            if (step == CHANGE_STEP)
            {
                kept = change(workspace, file, preview, Operation.replace(DURATION, NEW_DURATION));
            }
            if (step == REBUILD_STEP)
            {
                change(workspace, file, preview, Operation.replace(CELL_WIDTH, NEW_CELL_WIDTH));
            }
        }
        // #endregion sheet-preview
        final Result result = new Result(switches[0],
                                         switches[1],
                                         kept,
                                         preview.getSheet().getAnimation(WALK).getFrameDuration(0),
                                         preview.getSheet().getCellWidth(),
                                         new String(workspace.getDocument(file).toBytes(), StandardCharsets.UTF_8));
        view.close();
        return result;
    }

    /**
     * Applies a change to the sheet file through the workspace, as a widget of the sheet tab does, then gives the
     * document to the preview.
     *
     * @param workspace The workspace.
     * @param file The sheet file.
     * @param preview The preview of the file.
     * @param operation The change, applied as one group.
     * @return {@code true} if the sprite of the preview kept its frame and the time spent in it.
     */
    private static boolean change(Workspace workspace, File file, SheetPreview preview, Operation operation)
    {
        final AnimatedSprite sprite = preview.getSprite();
        final int frame = sprite.getFrameIndex();
        final double time = sprite.getFrameTime();
        workspace.apply(file, new OperationGroup(List.of(operation), LABEL));
        preview.reload(workspace.getDocument(file));
        final AnimatedSprite now = preview.getSprite();
        return now == sprite && now.getFrameIndex() == frame && Double.compare(now.getFrameTime(), time) == 0;
    }

    /**
     * What the editor saw.
     *
     * @param switchesBefore The changes of frame of the walk up to step {@value #CHANGE_STEP}.
     * @param switchesAfter The changes of frame of the walk after step {@value #CHANGE_STEP}, up to step
     *            {@value #REBUILD_STEP}.
     * @param frameKept {@code true} if the change of the duration kept the sprite, its frame and the time spent in it.
     * @param duration The duration of the first frame of the walk of the sheet at the end, in seconds.
     * @param cellWidth The width of the cells of the sheet at the end, in pixels.
     * @param document The sheet file as the workspace holds it, in its canonical form, not saved.
     * @since 11.0.0
     */
    public record Result(int switchesBefore,
                         int switchesAfter,
                         boolean frameKept,
                         double duration,
                         int cellWidth,
                         String document)
    {
        // Value type of the example.
    }
}
