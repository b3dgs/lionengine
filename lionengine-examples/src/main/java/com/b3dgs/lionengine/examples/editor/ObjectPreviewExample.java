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
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.EngineView;
import com.b3dgs.lionengine.editor.view.ObjectPreview;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.traits.Collidable;

/**
 * The preview of an object definition file in the desktop editor, headless (object-editors.md "The object definition
 * editor", REQ-EDIT-006, REQ-EDIT-012, ADR-0373).
 *
 * <p>
 * The extension of a game gives the editor the sprite it draws its object files with: here the object file
 * {@value #HERO} is paired with the walk of the sheet {@value SheetPreviewExample#HERO}
 * ({@link EditorRegistry#addObjectSprite(ResourceKey, ResourceKey, String)}). The editor opens the project folder in
 * a {@link Workspace} with the registry of the engine, opens the object file as a document, and runs a view of the
 * engine ({@link EngineView}) whose scene is the {@link ObjectPreview} of the document over the resources of the file
 * ({@link Workspace#getResources(File)}): the object created from the file in a world of its own, as the game creates
 * it, the walk played at its position with the pivot of the sheet, and over it the outline of its box drawn by the
 * debug drawing of the engine, at the scale of the game (16 pixels per meter by default). The view is paused and run
 * one step at a time, each step followed by a frame, as the step button of the object tab does. After step
 * {@value #WIDEN_STEP} a group widens the box from {@value #OLD_WIDTH} to {@value #NEW_WIDTH} meters: the workspace
 * checks it with the object reader of the engine, then the preview creates the object again from the new definition,
 * and the next frame outlines the wider box. After step {@value #REMOVE_STEP} a group removes the collidable: the next
 * frames show the sprite alone. The file on the disk is not written: saving is the user's choice.
 * </p>
 *
 * @since 11.0.0
 */
public final class ObjectPreviewExample
{
    /** Path of the object file in the project folder, which is its resource root. */
    public static final String HERO = "objects/hero.json";
    /** Name of the walk animation of the sheet of the hero. */
    public static final String WALK = "walk";
    /** Width of the box of the hero in the file, in meters. */
    public static final double OLD_WIDTH = 0.75;
    /** Width of the box of the hero after the change, in meters. */
    public static final double NEW_WIDTH = 2.0;
    /** Step after which the box is widened, from 1. */
    public static final int WIDEN_STEP = 20;
    /** Step after which the collidable is removed, from 1. */
    public static final int REMOVE_STEP = 40;
    /** Steps run, one frame after each. */
    public static final int STEPS = 60;
    /** Pointer of the collidable of the hero. */
    private static final String COLLIDABLE = "/traits/lionengine:collidable";
    /** Label of the groups of the example. */
    private static final String LABEL = "Object";

    /**
     * Private constructor.
     */
    private ObjectPreviewExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Opens the object file of a project, runs its preview for {@value #STEPS} steps, the box widened after step
     * {@value #WIDEN_STEP} and the collidable removed after step {@value #REMOVE_STEP}, then closes the view.
     *
     * @param folder The project folder, holding {@value #HERO}, the sheet {@value SheetPreviewExample#HERO} and its
     *            image.
     * @param backend The render backend of the view, which presents a frame after each step.
     * @param log The log of the loop of the view.
     * @return What the editor saw.
     * @throws IOException If the object file cannot be read.
     */
    public static Result run(File folder, RenderBackend backend, Log log) throws IOException
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        registry.addObjectSprite(new ResourceKey(HERO), new ResourceKey(SheetPreviewExample.HERO), WALK);
        final Workspace workspace = new Workspace(registry, List.of(folder));
        final File file = folder.toPath().resolve(HERO).toFile();
        final int width = registry.getLogicalWidth();
        final int height = registry.getLogicalHeight();
        // #region object-preview
        final EditDocument document = workspace.open(file);
        final Resources resources = workspace.getResources(file);
        final EngineView view = new EngineView(backend,
                                               width,
                                               height,
                                               renderer -> new ObjectPreview(document,
                                                                             registry,
                                                                             resources,
                                                                             renderer.getTextureStore(),
                                                                             width,
                                                                             height),
                                               () -> 0L,
                                               log);
        final ObjectPreview preview = (ObjectPreview) view.getScene();
        view.pause();
        final double[] widths =
        {
            getBoxWidth(preview), 0.0
        };
        int switches = 0;
        for (int step = 1; step <= STEPS; step++)
        {
            final int frame = preview.getSprite().getFrameIndex();
            view.step();
            view.getLoop().iterate();
            if (preview.getSprite().getFrameIndex() != frame)
            {
                switches++;
            }
            if (step == WIDEN_STEP)
            {
                change(workspace, file, preview, Operation.replace(COLLIDABLE + "/width", NEW_WIDTH));
                widths[1] = getBoxWidth(preview);
            }
            if (step == REMOVE_STEP)
            {
                change(workspace, file, preview, Operation.remove(COLLIDABLE));
            }
        }
        // #endregion object-preview
        final Result result = Result.of(preview, switches, widths, workspace.getDocument(file));
        view.close();
        return result;
    }

    /**
     * Applies a change to the object file through the workspace, as a widget of the object tab does, then gives the
     * document to the preview.
     *
     * @param workspace The workspace.
     * @param file The object file.
     * @param preview The preview of the file.
     * @param operation The change, applied as one group.
     */
    private static void change(Workspace workspace, File file, ObjectPreview preview, Operation operation)
    {
        workspace.apply(file, new OperationGroup(List.of(operation), LABEL));
        preview.reload(workspace.getDocument(file));
    }

    /**
     * Tells whether the object of a preview has a collidable, read from the storage of the world of the preview.
     *
     * @param preview The preview.
     * @return {@code true} if its object has a collidable, {@code false} if not or if the game registers no
     *         collidable.
     */
    static boolean hasBox(ObjectPreview preview)
    {
        final TraitStorage<Collidable> boxes = preview.getTraits().getStorage(Collidable.TYPE);
        return boxes != null && boxes.has(preview.getObject());
    }

    /**
     * Returns the width of the box of the object of a preview.
     *
     * @param preview The preview.
     * @return The width in meters, {@code 0} if the object has no collidable.
     */
    static double getBoxWidth(ObjectPreview preview)
    {
        final TraitStorage<Collidable> boxes = preview.getTraits().getStorage(Collidable.TYPE);
        double width = 0.0;
        if (boxes != null && boxes.has(preview.getObject()))
        {
            width = boxes.get(preview.getObject()).getWidth();
        }
        return width;
    }

    /**
     * What the editor saw.
     *
     * @param switches The changes of frame of the walk over the steps.
     * @param widthBefore The width of the box of the object at the opening, in meters.
     * @param widthAfter The width of the box of the object after the change, in meters.
     * @param boxRemoved {@code true} if the object of the preview had no collidable at the end.
     * @param objects The objects of the world of the preview at the end.
     * @param document The object file as the workspace holds it, in its canonical form, not saved.
     * @since 11.0.0
     */
    public record Result(int switches,
                         double widthBefore,
                         double widthAfter,
                         boolean boxRemoved,
                         int objects,
                         String document)
    {
        /**
         * Reads what the editor saw at the end of the run.
         *
         * @param preview The preview, still open.
         * @param switches The changes of frame of the walk.
         * @param widths The width of the box at the opening and after the change.
         * @param document The document of the object file.
         * @return What the editor saw.
         */
        static Result of(ObjectPreview preview, int switches, double[] widths, EditDocument document)
        {
            return new Result(switches,
                              widths[0],
                              widths[1],
                              !hasBox(preview),
                              preview.getWorld().getObjectCount(),
                              new String(document.toBytes(), StandardCharsets.UTF_8));
        }
    }
}
