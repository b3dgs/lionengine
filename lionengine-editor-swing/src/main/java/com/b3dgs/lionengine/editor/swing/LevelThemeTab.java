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
package com.b3dgs.lionengine.editor.swing;

import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JComponent;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.Problem;
import com.b3dgs.lionengine.editor.ProjectPaths;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.LevelThemePreview;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.graphics.ThemeLoader;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.Clock;

/**
 * The tab of a theme file, the theme of a level (REQ-RASTER-007, ADR-0441, features/themes.md "The generator"): its
 * inspector, and beside it a view of the engine running the {@link LevelThemePreview} of the document, under the bar of
 * its {@link LevelThemeControls}, above the grid of its colors ({@link LevelThemeGrid}) and the refusal of the last
 * reload. It is not the window "Themes" of the editor (light and dark, {@code Themes}): the classes of this tab are
 * named {@code LevelTheme...}.
 *
 * <p>
 * The preview draws the theme over the level the user chooses (the button of the level), fades it to a second theme
 * chosen in the same way with the slider of the fade, and follows the mouse dragged over the view as the camera. The
 * generator button asks the key colors ({@link LevelThemeGeneration}) and applies the generated theme to the document
 * as one group, so it is checked by the reader of the format and undone as one; a group the document refuses changes
 * nothing and its message is shown below the view. After each group, undo or redo applied to the document,
 * {@link #reload(EditDocument)} gives the preview the document and shows its colors again; a theme the preview cannot
 * build leaves the view as it was. The view is iterated by the {@link ViewTimer} of the shell while the tab is shown,
 * and closed with the tab. Thread: the Swing event thread.
 * </p>
 */
final class LevelThemeTab implements PreviewTab
{
    /** The name of the content of the tab. */
    static final String NAME_THEME = "level-theme";
    /** The name of the bar of the controls. */
    static final String NAME_CONTROLS = "controls";
    /** The question of the level. */
    static final String LEVEL = "Level the theme is drawn over";
    /** The question of the second theme. */
    static final String SECOND = "Second theme of the fade";
    /** The answer that takes a level or a second theme back. */
    static final String NONE = "(none)";

    /**
     * Creates the tab of a theme document: its inspector beside the view of its {@link LevelThemePreview}
     * ({@link PreviewViews#levelTheme(Workspace, File, Clock)}).
     *
     * @param inspector The inspector of the document.
     * @param workspace The workspace, which applies the group of the generator and serves the files.
     * @param file The file of the theme document, opened.
     * @param dialogs The questions of the controls and of the generator.
     * @param clock The clock of the loop of the view.
     * @return The tab, named {@link #NAME_THEME}.
     * @throws IllegalArgumentException If the preview cannot be created (the reader refuses the theme or a file it
     *             names, a file is missing), with the message of the refusal; nothing is left open then.
     */
    static LevelThemeTab open(JComponent inspector,
                              Workspace workspace,
                              File file,
                              InspectorDialogs dialogs,
                              Clock clock)
    {
        final LevelThemeTab tab = new LevelThemeTab(inspector,
                                                    PreviewViews.open(workspace, file, clock),
                                                    workspace,
                                                    file,
                                                    dialogs);
        tab.bind();
        tab.grid.show(workspace.getDocument(file), tab.preview);
        return tab;
    }

    /**
     * Returns the level theme tab of a content of a tab.
     *
     * @param content The content.
     * @return The tab, {@code null} if the content is not one.
     */
    static LevelThemeTab of(JComponent content)
    {
        return TabContents.getTab(content) instanceof final LevelThemeTab theme ? theme : null;
    }

    /** The view. */
    private final ViewPanel view;
    /** The scene of the view. */
    private final LevelThemePreview preview;
    /** The workspace. */
    private final Workspace workspace;
    /** The file of the document. */
    private final File file;
    /** The questions. */
    private final InspectorDialogs dialogs;
    /** The controls. */
    private final LevelThemeControls controls;
    /** The grid of the colors. */
    private final LevelThemeGrid grid = new LevelThemeGrid();
    /** The line of the refusal. */
    private final RefusalLine refusal;
    /** The content of the tab. */
    private final PreviewPane pane;

    /**
     * Creates the tab.
     *
     * @param inspector The inspector of the document.
     * @param view The view of the preview.
     * @param workspace The workspace.
     * @param file The file of the document.
     * @param dialogs The questions of the controls.
     */
    private LevelThemeTab(JComponent inspector,
                          ViewPanel view,
                          Workspace workspace,
                          File file,
                          InspectorDialogs dialogs)
    {
        this.view = view;
        this.workspace = workspace;
        this.file = file;
        this.dialogs = dialogs;
        preview = (LevelThemePreview) view.getView().getScene();
        controls = new LevelThemeControls(view.getView(), dialogs).bind();
        pane = new PreviewPane(NAME_THEME, inspector, view).withControls(controls.getComponent());
        refusal = pane.getRefusal();
        pane.withFoot(grid.wrap(refusal.getLabel()));
    }

    /**
     * Asks the level to draw the theme over, then gives it to the preview.
     *
     * @return {@code true} if a level is drawn, or none is asked; {@code false} if the question was cancelled or the
     *         level refused (its message shown below the view).
     */
    boolean chooseLevel()
    {
        final String key = ask(LEVEL, LevelReader.FORMAT, null);
        boolean chosen = false;
        if (key != null)
        {
            final boolean none = NONE.equals(key);
            chosen = preview.setLevel(none ? null : new ResourceKey(key), workspace.getLiveResources(file));
            refusal.showPreview(chosen ? null : preview.getRefusal());
        }
        return chosen;
    }

    /**
     * Asks the second theme of the fade, then gives it to the preview, and enables the slider of the fade for it.
     *
     * @return {@code true} if a second theme is drawn, or none is asked; {@code false} if the question was cancelled
     *         or the theme refused (its message shown below the view).
     */
    boolean chooseSecond()
    {
        final String key = ask(SECOND, ThemeLoader.FORMAT, getDocument().getKey().path());
        boolean chosen = false;
        if (key != null)
        {
            final boolean none = NONE.equals(key);
            chosen = preview.setSecond(none ? null : new ResourceKey(key));
            refusal.showPreview(chosen ? null : preview.getRefusal());
            controls.getFade().setEnabled(preview.getSecond() != null);
        }
        return chosen;
    }

    /**
     * Opens the generator: the questions, then the generated theme applied to the document as one group.
     *
     * @return {@code true} if a group was applied to the document.
     */
    boolean generate()
    {
        OperationGroup group = null;
        try
        {
            group = LevelThemeGeneration.ask(workspace.getDocument(file),
                                             preview,
                                             workspace.getResources(file),
                                             dialogs);
        }
        catch (final DefinitionException | ResourceException | ImageDecodingException | IllegalArgumentException cause)
        {
            refusal.show(LevelThemeGeneration.NOT_GENERATED + Problem.describe(cause));
        }
        return group != null && apply(group);
    }

    /**
     * Sets the weight of the fade from the slider.
     *
     * @param percent The position of the slider, from {@code 0}, the theme of the file, to
     *            {@value LevelThemeControls#FADE_MAX}, the second theme.
     */
    void setFade(int percent)
    {
        controls.getFade().setValue(percent);
    }

    /**
     * Moves the camera of the preview from a point of the view: the left of the view is the left of the level, the top
     * of the view its top, the right and the bottom the last column and the last line that keep the frame in the level.
     *
     * @param x The horizontal position in the view, in AWT units.
     * @param y The vertical position in the view, in AWT units.
     */
    void drag(int x, int y)
    {
        final double fx = Math.clamp(view.toFrameX(x) / preview.getFrameWidth(), 0.0, 1.0);
        final double fy = Math.clamp(view.toFrameY(y) / preview.getFrameHeight(), 0.0, 1.0);
        final int rangeX = Math.max(0, preview.getLevelWidth() - preview.getFrameWidth());
        final int rangeY = Math.max(0, preview.getLevelHeight() - preview.getFrameHeight());
        preview.setCamera((int) Math.round(fx * rangeX), (int) Math.round(fy * rangeY));
    }

    /**
     * Gives the preview the document as it is now and shows its colors again; shows the refusal, or hides the last
     * one.
     *
     * @param document The document of the theme file.
     * @return {@code true} if the preview follows the document.
     */
    @Override
    public boolean reload(EditDocument document)
    {
        final boolean reloaded = preview.reload(document);
        refusal.showPreview(reloaded ? null : preview.getRefusal());
        if (reloaded)
        {
            grid.show(document, preview);
        }
        return reloaded;
    }

    /**
     * Follows a change of another file: the preview reads the theme, the level or the second theme again when it is the
     * file or names it, such as the background of a theme or the tileset of the level, as edited (ADR-0480).
     *
     * @param changed The file changed, saved, opened again or closed.
     * @param document Its document, {@code null} once closed.
     * @return {@code true} if the preview reads that file.
     */
    @Override
    public boolean follow(File changed, EditDocument document)
    {
        final Path path = changed.toPath().toAbsolutePath().normalize();
        final EditDocument own = getDocument();
        final ResourceKey level = preview.getLevel();
        final ResourceKey second = preview.getSecond();
        boolean follows = false;
        if (reads(own.getKey(), path))
        {
            follows = true;
            reload(own);
        }
        if (level != null && reads(level, path))
        {
            follows = true;
            final boolean shown = preview.setLevel(level, workspace.getLiveResources(file));
            refusal.showPreview(shown ? null : preview.getRefusal());
        }
        if (second != null && reads(second, path))
        {
            follows = true;
            refusal.showPreview(preview.setSecond(second) ? null : preview.getRefusal());
        }
        return follows;
    }

    @Override
    public PreviewPane getPane()
    {
        return pane;
    }

    /**
     * Returns the scene of the preview.
     *
     * @return The preview.
     */
    LevelThemePreview getPreview()
    {
        return preview;
    }

    /**
     * Returns the controls.
     *
     * @return The controls.
     */
    LevelThemeControls getControls()
    {
        return controls;
    }

    /**
     * Returns the grid of the colors.
     *
     * @return The grid.
     */
    LevelThemeGrid getGrid()
    {
        return grid;
    }

    /**
     * Binds the actions of the controls and the drag of the view.
     */
    private void bind()
    {
        controls.getLevel().addActionListener(event -> chooseLevel());
        controls.getSecond().addActionListener(event -> chooseSecond());
        controls.getGenerate().addActionListener(event -> generate());
        controls.getFade().addChangeListener(event -> preview.setWeight(controls.getFade().getValue()
                                                                        / (double) LevelThemeControls.FADE_MAX));
        final MouseAdapter drag = new MouseAdapter()
        {
            @Override
            public void mousePressed(MouseEvent event)
            {
                drag(event.getX(), event.getY());
            }

            @Override
            public void mouseDragged(MouseEvent event)
            {
                drag(event.getX(), event.getY());
            }
        };
        view.addMouseListener(drag);
        view.addMouseMotionListener(drag);
    }

    /**
     * Returns the document of the tab.
     *
     * @return The document, which the workspace keeps open as long as the tab is shown.
     * @throws IllegalStateException If the workspace does not hold the document any more.
     */
    private EditDocument getDocument()
    {
        final EditDocument document = workspace.getDocument(file);
        if (document == null)
        {
            throw new IllegalStateException("Document is not open: " + file);
        }
        return document;
    }

    /**
     * Asks a file of a format among those of the folder of the resources of the document.
     *
     * @param question The question.
     * @param format The format.
     * @param excluded The key of a file not offered, {@code null} for none.
     * @return The key chosen, {@value #NONE} for none, {@code null} if the question was cancelled.
     */
    private String ask(String question, String format, String excluded)
    {
        final File folder = ProjectPaths.getResourceFolder(file, getDocument().getKey());
        final List<String> keys = new ArrayList<>();
        keys.add(NONE);
        for (final String key : ProjectPaths.getKeys(workspace, folder, format))
        {
            if (!key.equals(excluded))
            {
                keys.add(key);
            }
        }
        return dialogs.choose(question, keys);
    }

    /**
     * Tells whether a file is a data file of the preview, or one it names.
     *
     * @param key The key of the data file.
     * @param path The path of the file, absolute and normalized.
     * @return {@code true} if it is; {@code false} if the data file cannot be read.
     */
    private boolean reads(ResourceKey key, Path path)
    {
        final Path folder = ProjectPaths.getResourceFolder(file, getDocument().getKey())
                                        .toPath()
                                        .toAbsolutePath()
                                        .normalize();
        boolean reads = path.equals(folder.resolve(key.path()));
        if (!reads && path.startsWith(folder))
        {
            final String name = folder.relativize(path).toString().replace(File.separatorChar, '/');
            final Resources live = workspace.getLiveResources(file);
            final int limit = JsonReader.DEFAULT_MAX_DOCUMENT_SIZE;
            final byte[] text = live.exists(key) ? live.readBytes(key, limit) : new byte[0];
            reads = new String(text, StandardCharsets.UTF_8).contains('"' + name + '"');
        }
        return reads;
    }

    /**
     * Applies a group through the workspace; a refusal is shown below the view.
     *
     * @param group The group.
     * @return {@code true} if the document took it.
     */
    private boolean apply(OperationGroup group)
    {
        boolean applied = false;
        try
        {
            workspace.apply(file, group);
            applied = true;
        }
        catch (final DefinitionException | ResourceException cause)
        {
            refusal.show(LevelThemeGeneration.NOT_GENERATED + Problem.describe(cause));
        }
        return applied;
    }
}
