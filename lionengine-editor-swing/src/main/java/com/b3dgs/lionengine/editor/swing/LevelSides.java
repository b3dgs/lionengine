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

import com.b3dgs.lionengine.editor.LevelDrawing;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.LevelPreview;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The sides of the level tab that follow the selection (level-format.md "The level tab", decision 22, ADR-0389,
 * ADR-0391): at the right, the tile palette of the selected tile layer or the palette of the definitions of the
 * selected object layer; at the left below the layers, the inspector of the level, or the inspector of the object
 * selected by the object tools ({@link ObjectTools}), which place the definition of the palette; the palette of the
 * marks while the marks tool is selected ({@link CellTools}), and the inspector of the entry, checkpoint or exit
 * selected by the place tools ({@link PlaceTools}, REQ-EDIT-015, ADR-0436). Thread: the Swing event thread.
 */
final class LevelSides
{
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
    /** The card of the blocks palette. */
    private static final String CARD_BLOCKS = "blocks";

    /** The tile palette. */
    private final TilePalette tiles = new TilePalette();
    /** The palette of the definitions. */
    private final DefinitionPalette definitions = new DefinitionPalette();
    /** The inspector of the selected object. */
    private final ObjectInspector object;
    /** The object and shape tools, which hold the selection. */
    private final ObjectTools tools;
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
    /** {@code true} while the palette of the definitions is shown. */
    private boolean definitionsShown;
    /** {@code true} while the inspector of an object is shown. */
    private boolean objectShown;
    /** The marks tool, the tools of the entries, checkpoints and exits and the inspector of the selected place. */
    private final MarkerTools markers;
    /** The inspector of the selected place. */
    private final PlaceInspector place;
    /** The tool of the left button. */
    private LevelTool tool = LevelTool.PAINT;
    /** {@code true} while the inspector of a place is shown. */
    private boolean placeShown;
    /** The drawings of the game over the view. */
    private final List<LevelDrawing> drawings;
    /** The key of the level file and its resources as edited, for the drawings of the game. */
    private final LevelSource source;

    /**
     * Creates the sides: the tile palette and the inspector of the level shown.
     *
     * @param inspector The inspector of the level document (never {@code null}).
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
        drawings = workspace.getRegistry().getLevelHooks().getDrawings();
        source = LevelSource.of(workspace, file);
        final Predicate<LevelEdit> post = edit -> apply.apply(edit) == null;
        object = new ObjectInspector(workspace.getRegistry(), workspace.getResources(file), post);
        tools = new ObjectTools(preview, dialogs, definitions::getDefinition, post, selected);
        markers = new MarkerTools(preview, dialogs, workspace, file, apply, selected);
        place = markers.getInspector();
        palettes.add(tiles.getComponent(), CARD_TILES);
        palettes.add(definitions.getComponent(), CARD_DEFINITIONS);
        palettes.add(markers.getCells().getPalette().getComponent(), CARD_MARKS);
        final JComponent brush = markers.getBrush().getPalette().getComponent();
        palettes.add(markers.getAssistant().wrap(brush), CARD_BRUSH);
        palettes.add(markers.getBlocks().getPalette().getComponent(), CARD_BLOCKS);
        inspectors.add(inspector, CARD_LEVEL);
        inspectors.add(object.getComponent(), CARD_OBJECT);
        inspectors.add(place.getComponent(), CARD_PLACE);
    }

    /**
     * Sets the tool of the left button, whose palette the next {@link #showLayer(int, List, List)} shows.
     *
     * @param selectedTool The tool.
     */
    void setTool(LevelTool selectedTool)
    {
        tool = selectedTool;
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
        tiles.show(map);
        if (objects)
        {
            definitions.show(files, ids);
        }
        definitionsShown = objects;
        paletteCards.show(palettes, objects ? CARD_DEFINITIONS : getCard(layer));
    }

    /**
     * Shows the inspector of the selection of the object tools: of the selected object, else of the level.
     *
     * @return The index of the layer of the selection, {@link LayerList#NO_LAYER} without selection.
     */
    int showSelection()
    {
        final LevelItem item = tools.getSelection();
        final PlaceItem selectedPlace = markers.getPlaces().getSelection();
        objectShown = object.show(item, preview.getLevel());
        placeShown = !objectShown && place.show(selectedPlace, preview.getLevel());
        final String card;
        if (placeShown)
        {
            card = CARD_PLACE;
        }
        else
        {
            card = objectShown ? CARD_OBJECT : CARD_LEVEL;
        }
        inspectorCards.show(inspectors, card);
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
        markers.close();
    }

    /**
     * Returns the cell and place tools.
     *
     * @return The tools.
     */
    MarkerTools getMarkers()
    {
        return markers;
    }

    /**
     * Returns the cell tools.
     *
     * @return The marks tool.
     */
    CellTools getCells()
    {
        return markers.getCells();
    }

    /**
     * Returns the tools of the entries, checkpoints and exits.
     *
     * @return The place tools.
     */
    PlaceTools getPlaces()
    {
        return markers.getPlaces();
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
     * Returns the tile palette.
     *
     * @return The palette.
     */
    TilePalette getTiles()
    {
        return tiles;
    }

    /**
     * Returns the palette of the definitions.
     *
     * @return The palette.
     */
    DefinitionPalette getDefinitions()
    {
        return definitions;
    }

    /**
     * Returns the object and shape tools.
     *
     * @return The tools, which hold the selection.
     */
    ObjectTools getTools()
    {
        return tools;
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
        if (tool == LevelTool.BRUSH && markers.getBrush().show(layer))
        {
            card = CARD_BRUSH;
        }
        else if ((tool == LevelTool.BLOCK || tool == LevelTool.SELECT) && markers.getBlocks().show(layer))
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
