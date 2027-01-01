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

import java.awt.CardLayout;
import java.io.File;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;

import com.b3dgs.lionengine.editor.LevelDrawing;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.LevelPreview;
import com.b3dgs.lionengine.editor.view.level.CellTools;
import com.b3dgs.lionengine.editor.view.level.LevelEdit;
import com.b3dgs.lionengine.editor.view.level.LevelItem;
import com.b3dgs.lionengine.editor.view.level.LevelTool;
import com.b3dgs.lionengine.editor.view.level.LevelTools;
import com.b3dgs.lionengine.editor.view.level.ObjectTools;
import com.b3dgs.lionengine.editor.view.level.PlaceItem;
import com.b3dgs.lionengine.editor.view.level.PlaceTools;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The sides of the level tab that follow the selection (level-format.md, "Level tab", ADR-0389, ADR-0391): at the
 * right, in one tab, the tile palette of the selected tile layer or the palette of the definitions of the selected
 * object layer; in the other, the inspector of the level, or the inspector of the object selected by the object tools
 * ({@link ObjectTools}), which place the definition of the palette; the palette of the marks while the marks tool is
 * selected ({@link CellTools}), and the inspector of the entry, checkpoint or exit selected by the place tools ({@link
 * PlaceTools}, REQ-EDIT-015, ADR-0436). Thread: the Swing event thread.
 */
final class LevelSides
{
    /** The name of the tabs of the palettes and the inspectors. */
    static final String NAME_SIDEBAR = "sidebar";
    /** The card of the tile palette. */
    private static final String CARD_TILES = "tiles";
    /** The card of the palette of the definitions. */
    private static final String CARD_DEFINITIONS = "definitions";
    /** The card of the inspector of the level. */
    private static final String CARD_LEVEL = "level";
    /** The card of the inspector of the selected object. */
    private static final String CARD_OBJECT = "object";
    /** The card of the palette of the marks. */
    private static final String CARD_MARKS = "marks";
    /** The card of the inspector of the selected place. */
    private static final String CARD_PLACE = "place";
    /** The card of the brush palette. */
    private static final String CARD_BRUSH = "brush";
    /** The start of the cards of a tool of the game, followed by its name. */
    private static final String CARD_GAME = "game-";
    /** The card of the blocks palette. */
    private static final String CARD_BLOCKS = "blocks";

    /** The inspector of the selected object. */
    private final ObjectInspector object;
    /** The view of the level. */
    private final LevelPreview preview;
    /** The cards of the palettes. */
    private final CardLayout paletteCards = new CardLayout();
    /** The palettes. */
    private final JPanel palettes = new JPanel(paletteCards);
    /** The cards of the inspectors. */
    private final CardLayout inspectorCards = new CardLayout();
    /** The inspectors. */
    private final JPanel inspectors = new JPanel(inspectorCards);
    /** The palettes and the inspectors, one tab each. */
    private final JTabbedPane sidebar = new JTabbedPane();
    /** {@code true} while the palette of the definitions is shown. */
    private boolean definitionsShown;
    /** {@code true} while the inspector of an object is shown. */
    private boolean objectShown;
    /** The palettes of the tools. */
    private final LevelPalettes choices;
    /** The tools. */
    private final LevelTools tools;
    /** The assistant of the brush. */
    private final BrushAssistant assistant;
    /** The inspector of the selected place. */
    private final PlaceInspector place;
    /** The tool of the left button. */
    private LevelTool tool = LevelTool.PAINT;
    /** {@code true} while the inspector of a place is shown. */
    private boolean placeShown;
    /** The tool of the game selected, {@code null} while a tool of the engine is. */
    private GameTool game;
    /** The drawings of the game over the view. */
    private final List<LevelDrawing> drawings;
    /** The key of the level file and its resources as edited, for the drawings of the game. */
    private final LevelSource source;

    /**
     * Creates the sides: the tile palette and the inspector of the level shown.
     *
     * @param inspector The component of the {@link InspectorPanel} of the level document (never {@code null}).
     * @param preview The view of the level (never {@code null}).
     * @param dialogs The questions of the object tools (never {@code null}).
     * @param workspace The workspace, which gives the registry of the editor and the resources of the file (never
     *            {@code null}).
     * @param file The file of the level document (never {@code null}).
     * @param apply Applies the group of a gesture through the workspace, returning the message of its refusal,
     *            {@code null} if the document took it (never {@code null}).
     * @param selected Told when the selection of the object tools changes (never {@code null}).
     */
    LevelSides(JComponent inspector,
               LevelPreview preview,
               InspectorDialogs dialogs,
               Workspace workspace,
               File file,
               Function<LevelEdit, String> apply,
               Runnable selected)
    {
        super();

        this.preview = preview;
        drawings = workspace.getRegistry().getLevels().getDrawings();
        source = LevelSource.of(workspace, file);
        final Predicate<LevelEdit> post = edit -> apply.apply(edit) == null;
        object = new ObjectInspector(InspectorPanel.of(inspector), workspace, file, post);
        choices = new LevelPalettes(workspace.getRegistry().getLevels().getMarkNames());
        tools = new LevelTools(preview, dialogs, choices.toChoices(), workspace, file, post, selected);
        choices.getBlocks().bind(tools.getBlocks()::cut);
        assistant = BrushAssistant.of(preview, tools.getBrush(), post);
        place = PlaceInspector.create(apply, workspace, file);
        palettes.add(choices.getTiles().getComponent(), CARD_TILES);
        palettes.add(choices.getDefinitions().getComponent(), CARD_DEFINITIONS);
        palettes.add(choices.getMarks().getComponent(), CARD_MARKS);
        palettes.add(assistant.wrap(choices.getBrush().getComponent()), CARD_BRUSH);
        palettes.add(choices.getBlocks().getComponent(), CARD_BLOCKS);
        inspectors.add(inspector, CARD_LEVEL);
        inspectors.add(object.getComponent(), CARD_OBJECT);
        inspectors.add(place.getComponent(), CARD_PLACE);
        sidebar.setName(NAME_SIDEBAR);
        sidebar.addTab("Palette", EditorIcon.PAINT, palettes);
        sidebar.addTab("Properties", EditorIcon.CONTROL, inspectors);
    }

    /**
     * Sets the tool of the left button, whose palette the next {@link #showLayer(int, List, List)} shows.
     *
     * @param selectedTool The tool.
     */
    void setTool(LevelTool selectedTool)
    {
        if (selectedTool != tool && selectedTool.getGroup() != LevelTool.Group.SELECTION)
        {
            sidebar.setSelectedComponent(palettes);
        }
        tool = selectedTool;
    }

    /**
     * Adds the palettes and the properties of the tools of the game.
     *
     * @param added The tools.
     */
    void addGame(List<GameTool> added)
    {
        for (final GameTool one : added)
        {
            palettes.add(one.getPalette(), CARD_GAME + one.getName());
            final JComponent properties = one.getProperties();
            if (properties != null)
            {
                inspectors.add(properties, CARD_GAME + one.getName());
            }
        }
    }

    /**
     * Sets the tool of the game, whose palette and properties take the place of those of the engine.
     *
     * @param selectedGame The tool, {@code null} while a tool of the engine is selected.
     */
    void setGame(GameTool selectedGame)
    {
        final GameTool former = game;
        game = selectedGame;
        if (game != null && game != former)
        {
            sidebar.setSelectedComponent(palettes);
        }
        if (game != former)
        {
            showSelection();
        }
    }

    /**
     * Shows the properties of the tool of the game, or its palette.
     *
     * @param shown {@code true} for the properties.
     */
    void showGameProperties(boolean shown)
    {
        sidebar.setSelectedComponent(shown ? inspectors : palettes);
    }

    /**
     * Shows the palette of the selected layer.
     *
     * @param layer The index of the selected layer, {@link LayerList#NO_LAYER} for none.
     * @param files The keys of the object files offered.
     * @param ids The registry ids of the object kinds offered.
     */
    void showLayer(int layer, List<String> files, List<String> ids)
    {
        final Level level = preview.getLevel();
        final TileMap map = preview.getMap(layer);
        final boolean objects = level != null
                                && layer >= 0
                                && layer < level.layers().size()
                                && level.layers().get(layer) instanceof ObjectLayer;
        choices.getTiles().show(map);
        if (objects)
        {
            choices.getDefinitions().show(files, ids);
        }
        definitionsShown = objects;
        if (game == null)
        {
            paletteCards.show(palettes, objects ? CARD_DEFINITIONS : getCard(layer));
        }
        else
        {
            paletteCards.show(palettes, CARD_GAME + game.getName());
        }
    }

    /**
     * Shows the inspector of the selection of the object tools: of the selected object, else of the level.
     *
     * @return The index of the layer of the selection, {@link LayerList#NO_LAYER} without selection.
     */
    int showSelection()
    {
        final LevelItem item = tools.getObjects().getSelection();
        final PlaceItem selectedPlace = tools.getPlaces().getSelection();
        objectShown = object.show(item, preview.getLevel());
        placeShown = !objectShown && place.show(selectedPlace, preview.getLevel());
        final String card = getInspectorCard();
        inspectorCards.show(inspectors, card);
        final boolean selects = game == null && (tool.getGroup() == LevelTool.Group.SELECTION || placeShown);
        if (selects && !card.equals(CARD_LEVEL))
        {
            sidebar.setSelectedComponent(inspectors);
        }
        int layer = LayerList.NO_LAYER;
        if (item != null)
        {
            layer = item.layer();
        }
        else if (placeShown)
        {
            layer = selectedPlace.layer();
        }
        return layer;
    }

    /**
     * Returns the card of the inspectors to show.
     *
     * @return The card of the tool of the game, else of the selected place or object, else of the level.
     */
    private String getInspectorCard()
    {
        final String card;
        if (game != null && game.getProperties() != null)
        {
            card = CARD_GAME + game.getName();
        }
        else if (placeShown)
        {
            card = CARD_PLACE;
        }
        else
        {
            card = objectShown ? CARD_OBJECT : CARD_LEVEL;
        }
        return card;
    }

    /**
     * Tells whether the palette of the definitions is shown.
     *
     * @return {@code true} while an object layer is selected.
     */
    boolean isDefinitionsShown()
    {
        return definitionsShown;
    }

    /**
     * Tells whether the inspector of an object is shown.
     *
     * @return {@code true} while an object is selected.
     */
    boolean isObjectShown()
    {
        return objectShown;
    }

    /**
     * Tells whether the inspector of a place is shown.
     *
     * @return {@code true} while an entry, a checkpoint or an exit is selected.
     */
    boolean isPlaceShown()
    {
        return placeShown;
    }

    /**
     * Stops the tools listening to the workspace.
     */
    void close()
    {
        tools.close();
    }

    /**
     * Returns the tools.
     *
     * @return The tools.
     */
    LevelTools getTools()
    {
        return tools;
    }

    /**
     * Returns the palettes of the tools.
     *
     * @return The palettes.
     */
    LevelPalettes getChoices()
    {
        return choices;
    }

    /**
     * Returns the assistant of the brush.
     *
     * @return The assistant.
     */
    BrushAssistant getAssistant()
    {
        return assistant;
    }

    /**
     * Returns the inspector of the selected place.
     *
     * @return The inspector.
     */
    PlaceInspector getPlace()
    {
        return place;
    }

    /**
     * Returns the inspector of the selected object.
     *
     * @return The inspector.
     */
    ObjectInspector getObject()
    {
        return object;
    }

    /**
     * Returns the palettes, at the right of the view.
     *
     * @return The component of the palettes.
     */
    JComponent getPalettes()
    {
        return palettes;
    }

    /**
     * Returns the palettes and the inspectors, one tab each: a tool that has a palette shows it, a selection shows its
     * inspector.
     *
     * @return The tabs, at the right of the view.
     */
    JComponent getSidebar()
    {
        return sidebar;
    }

    /**
     * Returns the drawings of the game over the view (ADR-0445).
     *
     * @return The drawings of the registry, in their order.
     */
    List<LevelDrawing> getDrawings()
    {
        return drawings;
    }

    /**
     * Returns the key of the level file and its resources as edited, for the drawings of the game (ADR-0449).
     *
     * @return The source of the level.
     */
    LevelSource getSource()
    {
        return source;
    }

    /**
     * Returns the inspectors, below the layers.
     *
     * @return The component of the inspectors.
     */
    JComponent getInspectors()
    {
        return inspectors;
    }

    /**
     * Returns the palette of the tool on a layer that holds no object.
     *
     * @param layer The index of the selected layer.
     * @return The card of the palette: the brush, the blocks, the marks or the tiles.
     */
    private String getCard(int layer)
    {
        final String card;
        if (tool == LevelTool.BRUSH && tools.getBrush().show(layer))
        {
            card = CARD_BRUSH;
        }
        else if ((tool == LevelTool.BLOCK || tool == LevelTool.SELECT) && tools.getBlocks().show(layer))
        {
            card = CARD_BLOCKS;
        }
        else if (tool == LevelTool.MARKS)
        {
            card = CARD_MARKS;
        }
        else
        {
            card = CARD_TILES;
        }
        return card;
    }
}
