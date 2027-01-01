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

import java.io.File;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.JSplitPane;

import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.LevelPreview;
import com.b3dgs.lionengine.editor.view.level.LevelEdit;
import com.b3dgs.lionengine.editor.view.level.LevelLinks;
import com.b3dgs.lionengine.editor.view.level.ObjectTools;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * The tab of a level file (level-format.md, "Level tab", REQ-EDIT-012, ADR-0389, ADR-0391), on
 * the pattern of the object tab: the tools ({@link ToolStrip}) at the left of the view of its {@link LevelPreview},
 * under the bar of its {@link LevelControls}, with its overlay and its scroll bars ({@link LevelCanvas}), above the
 * refusal of the last reload or gesture; at the right the list of the layers ({@link LayerList}) above two tabs
 * ({@link LevelSides}): the palette of the tool, that is the tiles of the selected tile layer ({@link TilePalette}) or
 * the definitions of the selected object layer ({@link DefinitionPalette}), and the inspector of the level or of the
 * selected object ({@link ObjectInspector}).
 *
 * <p>
 * Every gesture (a paint, an erase or a fill of the tile tools; an object or a shape selected and moved, placed,
 * added or removed by the object tools ({@link ObjectTools}); a value of the selected object changed or reset; a
 * layer added, removed, renamed or moved; the level resized) is one group of {@link LevelEdits} over the document at
 * its current revision, applied through the workspace and
 * undone as one; a group the document refuses changes nothing and is shown below the view as {@value #NOT_APPLIED}
 * followed by its message. After each group, undo or redo applied to the document, {@link #reload(EditDocument)} gives
 * the view the document, then shows the layers, the palette and the scroll bars again. The view is iterated by the
 * {@link ViewTimer} of the shell while the tab is shown, and closed with the tab. Thread: the Swing event thread.
 * </p>
 */
final class LevelTab implements PreviewTab
{
    /** The name of the content of the tab. */
    static final String NAME_LEVEL = "level";
    /** The text before the message of a refusal of the view. */
    static final String REFUSED = RefusalLine.NOT_SHOWN;
    /** The text before the message of a gesture the document refused. */
    static final String NOT_APPLIED = RefusalLine.NOT_APPLIED;

    /**
     * Creates the tab of a level document: the view of its {@link LevelPreview} beside its layers, its
     * palettes and its inspector ({@link PreviewViews#level(Workspace, File, Clock)}) and its tile palette.
     *
     * @param inspector The inspector of the document.
     * @param workspace The workspace, which applies the groups of the gestures.
     * @param file The file of the level document, opened.
     * @param dialogs The questions of the controls and of the list of the layers.
     * @param clock The clock of the loop of the view.
     * @param state The state of the editor, which keeps the seed of the brush.
     * @return The tab, named {@link #NAME_LEVEL}.
     * @throws IllegalArgumentException If the preview cannot be created (the reader refuses the level, a tileset file
     *             is missing), with the message of the refusal; nothing is left open then.
     */
    static LevelTab open(JComponent inspector,
                         Workspace workspace,
                         File file,
                         InspectorDialogs dialogs,
                         Clock clock,
                         EditorState state)
    {
        final ViewPanel view = PreviewViews.open(workspace, file, clock);
        final LevelTab tab = new LevelTab(inspector, view, workspace, file, dialogs);
        tab.bind();
        tab.controls.setSeed(state.getBrushSeed());
        tab.controls.bindSeed(state::setBrushSeed);
        DefinitionPictures.show(tab.sides.getChoices().getDefinitions(), workspace, state);
        return tab;
    }

    /**
     * Returns the level tab of a content of a tab.
     *
     * @param content The content.
     * @return The level tab, {@code null} if the content is not one.
     */
    static LevelTab of(JComponent content)
    {
        return TabContents.getTab(content) instanceof final LevelTab level ? level : null;
    }

    /** The view. */
    private final ViewPanel view;
    /** The scene of the view. */
    private final LevelPreview preview;
    /** The workspace, which applies the groups of the gestures. */
    private final Workspace workspace;
    /** The file of the document. */
    private final File file;
    /** The palettes, the object tools and the inspector of the selected object. */
    private final LevelSides sides;
    /** The list of the layers. */
    private final LayerList layers;
    /** The controls. */
    private final LevelControls controls;
    /** The view with its overlay, its scroll bars and its tools. */
    private final LevelCanvas canvas;
    /** The line of the refusal. */
    private final RefusalLine refusal;
    /** The files the tab changes, and the order of their changes. */
    private final TabHistory history;
    /** The content of the tab. */
    private final PreviewPane pane;

    /**
     * Creates the tab.
     *
     * @param inspector The inspector of the document.
     * @param view The view of the preview.
     * @param workspace The workspace.
     * @param file The file of the document.
     * @param dialogs The questions of the controls and of the list of the layers.
     */
    private LevelTab(JComponent inspector, ViewPanel view, Workspace workspace, File file, InspectorDialogs dialogs)
    {
        this.view = view;
        this.workspace = workspace;
        this.file = file;
        preview = (LevelPreview) view.getView().getScene();
        sides = new LevelSides(inspector, preview, dialogs, workspace, file, this::apply, this::showSelection);
        layers = new LayerList(preview, dialogs, this::getTilesets, this::post, this::showLayer);
        controls = new LevelControls(view.getView(), dialogs, this::setZoom);
        canvas = new LevelCanvas(view, sides, controls, layers::getLayer);
        final JSplitPane side = new JSplitPane(JSplitPane.VERTICAL_SPLIT, layers.getComponent(), sides.getSidebar());
        pane = new PreviewPane(NAME_LEVEL, side, inspector, view, canvas.createCenter())
            .withControls(controls.getComponent());
        refusal = pane.getRefusal();
        history = new TabHistory(workspace, file);
    }

    /**
     * Adds the tools of the game, and selects the first one.
     *
     * @param factories What creates them, in their order; a tool that is {@code null} is left out.
     */
    @Override
    public void addTools(List<GameToolFactory> factories)
    {
        final List<GameTool> tools = LevelToolContext.createTools(this, workspace, history, factories);
        sides.addGame(tools);
        controls.getTools().addGame(tools, view);
    }

    /**
     * Shows a message below the view.
     *
     * @param message The message, {@code null} to hide the last one.
     */
    void tell(String message)
    {
        refusal.show(message);
    }

    /**
     * Returns the files the tab changes, with the order of their changes.
     *
     * @return The history.
     */
    @Override
    public TabHistory getHistory()
    {
        return history;
    }

    /**
     * Asks the new size of the level and resizes it, anchored at its bottom-left corner: the rows of every tile layer
     * cut or filled with empty cells in the same group.
     *
     * @return {@code true} if the level was resized.
     */
    boolean resize()
    {
        final Level level = preview.getLevel();
        final LevelEdit edit = level == null ? null : controls.askSize(level);
        return edit != null && post(edit);
    }

    /**
     * Applies the group of a gesture through the workspace, built over the document at its current revision; a
     * refusal is shown below the view.
     *
     * @param edit The gesture.
     * @return {@code true} if the document took a group.
     */
    boolean post(LevelEdit edit)
    {
        return apply(edit) == null;
    }

    /**
     * Applies the group of a gesture through the workspace, built over the document at its current revision; a
     * refusal is shown below the view.
     *
     * @param edit The gesture.
     * @return {@code null} if the document took a group, else the message of the refusal (empty when the gesture
     *         built no group or the document is closed).
     */
    String apply(LevelEdit edit)
    {
        final String refused = edit.apply(workspace, file);
        if (refused != null && !refused.isEmpty())
        {
            refusal.show(NOT_APPLIED + refused);
        }
        return refused;
    }

    /**
     * Starts the game of the registry at the cell under the pointer (ADR-0446, {@link PlayCursor}); a refusal shown
     * below the view as {@value PlayCursor#NOT_PLAYED} followed by the reason.
     *
     * @return {@code true} if the hook of the game was called and returned.
     */
    boolean playFromCursor()
    {
        final String refused = PlayCursor.play(workspace, file, preview.getLevel(), canvas.getCursor());
        refusal.show(refused == null ? null : PlayCursor.NOT_PLAYED + refused);
        return refused == null;
    }

    /**
     * Gives the view the document as it is now, then shows the layers, the palette and the scroll bars again; shows
     * the refusal, or hides the last one.
     *
     * @param document The document of the level file.
     * @return {@code true} if the view follows the document.
     */
    @Override
    public boolean reload(EditDocument document)
    {
        return show(preview.reload(document));
    }

    /**
     * Follows a change of a file the level may name, such as its tileset or an object file: every file is read again,
     * as edited (ADR-0480). Another level is not read by the view.
     *
     * @param changed The file changed, opened again or closed.
     * @param document Its document, {@code null} once closed.
     * @return {@code true} if the files were read again and accepted.
     */
    @Override
    public boolean follow(File changed, EditDocument document)
    {
        final EditDocument own = workspace.getDocument(file);
        final boolean companion = history.contains(changed);
        final boolean read = document == null || !LevelReader.FORMAT.equals(document.getFormat());
        if (companion)
        {
            controls.getTools().getGame().update();
            canvas.getOverlay().getGame().forget();
            canvas.repaint();
        }
        return own != null && read && (companion || show(preview.refresh(own)));
    }

    /**
     * Closes the view: its loop, its scene and its platform; the brush stops listening to the workspace.
     */
    @Override
    public void close()
    {
        sides.close();
        view.close();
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
    LevelPreview getPreview()
    {
        return preview;
    }

    /**
     * Returns the list of the layers.
     *
     * @return The list.
     */
    LayerList getLayers()
    {
        return layers;
    }

    /**
     * Returns the tile palette.
     *
     * @return The palette.
     */
    TilePalette getPalette()
    {
        return sides.getChoices().getTiles();
    }

    /**
     * Returns the palettes, the object tools and the inspector of the selected object.
     *
     * @return The sides of the tab.
     */
    LevelSides getSides()
    {
        return sides;
    }

    /**
     * Returns the controls.
     *
     * @return The controls.
     */
    LevelControls getControls()
    {
        return controls;
    }

    /**
     * Returns the view with its overlay, its scroll bars and its tools.
     *
     * @return The view of the tab.
     */
    LevelCanvas getCanvas()
    {
        return canvas;
    }

    /**
     * Returns the tileset files a tile layer may name.
     *
     * @return Their keys in the resources of the level file, the tileset files of the project without problem under
     *         its resource folder; empty once the document is closed.
     */
    List<String> getTilesets()
    {
        return getKeys(TilesetLoader.FORMAT);
    }

    /**
     * Returns the object files an object may name.
     *
     * @return Their keys in the resources of the level file, the object files of the project without problem under its
     *         resource folder; empty once the document is closed.
     */
    List<String> getObjectFiles()
    {
        return getKeys(ObjectDefinition.FORMAT);
    }

    /**
     * Returns the files of a format a level may name.
     *
     * @param format The format.
     * @return Their keys in the resources of the level file, the files of the project without problem under its
     *         resource folder; empty once the document is closed.
     */
    private List<String> getKeys(String format)
    {
        return LevelLinks.getKeys(workspace, file, format);
    }

    /**
     * Binds the actions of the parts and shows the layers.
     */
    private void bind()
    {
        sides.getChoices().getTiles().bind();
        sides.getChoices().getDefinitions().bind();
        layers.bind();
        controls.bind(this::resize, canvas::repaint, this::changeTool);
        controls.getTools().getGame().setTeller(this::tell);
        canvas.bind();
        refusal.showPreview(preview.getRefusal());
        layers.show();
    }

    /**
     * Shows the layers, the palette and the scroll bars again after the view read the level; shows the refusal, or
     * hides the last one.
     *
     * @param reloaded {@code true} if the view follows the level.
     * @return The value given.
     */
    private boolean show(boolean reloaded)
    {
        refusal.showPreview(reloaded ? null : preview.getRefusal());
        layers.show();
        canvas.update();
        showSelection();
        sides.getAssistant().refresh();
        controls.getTools().getGame().update();
        return reloaded;
    }

    /**
     * Sets the zoom of the view, the scroll bars following.
     *
     * @param zoom The zoom.
     */
    private void setZoom(int zoom)
    {
        canvas.getNavigation().setZoom(zoom);
    }

    /**
     * Follows the tool selected: its palette shown, the gesture in progress dropped.
     */
    private void changeTool()
    {
        canvas.cancel();
        showPalette();
    }

    /**
     * Shows the palette of the selected layer and tool: the tileset of a tile layer, the marks of the marks tool, the
     * definitions of an object layer.
     */
    private void showPalette()
    {
        sides.setTool(controls.getTool());
        sides.setGame(controls.getTools().getGame().getSelected());
        sides.showLayer(layers.getLayer(), getObjectFiles(), workspace.getRegistry().getLevels().getObjectIds());
    }

    /**
     * Shows the palette of the layer just selected, with a tool that works on it.
     */
    private void showLayer()
    {
        final int layer = layers.getLayer();
        final Level level = preview.getLevel();
        if (level != null && layer >= 0 && layer < level.layers().size())
        {
            controls.getTools().follow(level.layers().get(layer) instanceof TileLayer);
        }
        showPalette();
    }

    /**
     * Shows the inspector of the selection, its layer selected in the list of the layers.
     */
    private void showSelection()
    {
        final int layer = sides.showSelection();
        if (layer != LayerList.NO_LAYER && layer != layers.getLayer())
        {
            layers.select(layer);
        }
        canvas.repaint();
    }
}
