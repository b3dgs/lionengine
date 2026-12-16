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
package com.b3dgs.lionengine.edit.live;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.camera.ViewTransform;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.ui.Button;
import com.b3dgs.lionengine.ui.Label;
import com.b3dgs.lionengine.ui.ListBox;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiInput;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The level mode of the interface of the in-game editor: the objects of the level of the game selected, dragged to
 * move them and removed, and the definitions the game offers placed at a point (ADR-0335 decisions 1 and 3, ADR-0385,
 * decision 25 of the level format).
 *
 * <p>
 * Active when the game set its level on its {@link LiveObjects} before opening the interface, each object of the
 * level listed with the key of the level and its index in the order of the level as id. A press that no screen took:
 * </p>
 * <ul>
 * <li>on an object of the level selects it and shows the page of the level; held and moved more than
 * {@value ListBox#DRAG_DISTANCE} pixels on an axis from the press, it drags the object, its outline following the
 * pointer; the release posts one group that moves the object in the level by the distance the pointer moved, converted
 * to meters through the view ({@link LevelEdits#moveObject(int, int, double, double)});</li>
 * <li>on no entry sets the point of placing there, drawn as a square of {@value LiveObjects#EFFECT_SIZE} pixels, and
 * shows the page of the level;</li>
 * <li>on another entry selects it as without a level.</li>
 * </ul>
 *
 * <p>
 * The page of the level, in the inspector, holds the key of the level, the selected object (its name, else its file,
 * else its registry id), a {@value #REMOVE} button, enabled with an object selected, that posts its removal
 * ({@link LevelEdits#removeObject(int, int)}) and clears the selection, then a {@value #PLACE} label and one button per
 * definition the game offers, labeled as an object, enabled with a point, that posts the definition placed at the point
 * in the last object layer of the level ({@link LevelEdits#addObject(int, LevelObject)}), so that no other object
 * changes its index. Each gesture is one group of the level document, applied between two steps, followed by the
 * {@link LevelReloader} of the game and kept in the journal of the run; a gesture whose group cannot be built (no
 * object layer, an object the level does not hold) is reported. Runtime thread only; a gesture allocates its group,
 * and the label of the selected object is built again when the selection or the document changed.
 * </p>
 */
final class LevelMode
{
    /** Label of the button removing the selected object. */
    static final String REMOVE = "REMOVE";
    /** Label above the buttons placing a definition. */
    static final String PLACE = "PLACE";
    /** Suffix of the id of the label of the selected object. */
    private static final String OBJECT_ID = "#object";
    /** Suffix of the id of the remove button. */
    private static final String REMOVE_ID = "#remove";
    /** Suffix of the id of the label above the definitions, and prefix of the ids of their buttons. */
    private static final String PLACE_ID = "#place";
    /** Separator of the index of a definition in the id of its button. */
    private static final String DOT = ".";
    /** No selection. */
    private static final long NONE = -1L;

    /**
     * Returns the label of an object: its name, else the key of its file, else its registry id.
     *
     * @param object The object.
     * @return The label.
     */
    static String labelOf(LevelObject object)
    {
        final String label;
        if (object.name() != null)
        {
            label = object.name();
        }
        else if (object.file() != null)
        {
            label = object.file().path();
        }
        else
        {
            label = object.id();
        }
        return label;
    }

    /**
     * Returns the object layer and the index in it of an object of a level.
     *
     * @param level The level.
     * @param index The index of the object in the order of the level.
     * @return The index of its layer and its index in the layer, {@code null} if the level has no such object.
     */
    static int[] locate(Level level, long index)
    {
        final List<LevelLayer> layers = level.layers();
        long rest = index;
        int[] found = null;
        for (int i = 0; found == null && rest >= 0 && i < layers.size(); i++)
        {
            if (layers.get(i) instanceof final ObjectLayer layer)
            {
                final int count = layer.objects().size();
                if (rest < count)
                {
                    found = new int[]
                    {
                        i, (int) rest
                    };
                }
                rest -= count;
            }
        }
        return found;
    }

    /** The editor. */
    private final LiveEditor editor;
    /** The selection. */
    private final ObjectPicker picker;
    /** The screen of the inspector. */
    private final UiScreen screen;
    /** The key of the level, {@code null} when the mode is off. */
    private final ResourceKey key;
    /** The definitions offered. */
    private final List<LevelObject> definitions;
    /** The operations offered: all of them for the development profile, those of the scope for a player. */
    private final Set<LevelOperation> operations;
    /** The edits of a player, with their texts, {@code null} for the development profile. */
    private final PlayerEdits player;
    /** The label of the selected object. */
    private final Label objectLabel;
    /** The remove button. */
    private final Button removeButton;
    /** The buttons placing the definitions, in their order. */
    private final List<Button> placeButtons = new ArrayList<>();
    /** The operations of the document at its revision {@link #editsRevision}, {@code null} before the first. */
    private LevelEdits edits;
    /** The revision of {@link #edits}. */
    private int editsRevision;
    /** {@code true} when a point of placing is set. */
    private boolean pointed;
    /** The horizontal position of the point, in meters. */
    private double pointX;
    /** The vertical position of the point, in meters, Y up. */
    private double pointY;
    /** The index of the object pressed, {@value #NONE} if none. */
    private long pressed = NONE;
    /** The horizontal position of the press, in pixels of the frame. */
    private double pressX;
    /** The vertical position of the press, in pixels of the frame. */
    private double pressY;
    /** {@code true} once the press moved beyond the drag distance. */
    private boolean dragging;
    /** {@code true} when the outline of a drag ended is to be put back at the next update. */
    private boolean ended;
    /** The selected object whose label is shown. */
    private long shownObject = NONE;
    /** The revision of the document whose label is shown. */
    private int shownRevision = -1;

    /**
     * Creates the mode, on when the game set a level.
     *
     * @param editor The editor.
     * @param objects The entries the game lists, with its level.
     * @param picker The selection.
     * @param screen The screen of the inspector.
     */
    LevelMode(LiveEditor editor, LiveObjects objects, ObjectPicker picker, UiScreen screen)
    {
        this.editor = editor;
        this.picker = picker;
        this.screen = screen;
        key = objects.getLevel();
        player = editor.getDocumentSet().getPlayer();
        if (player == null)
        {
            definitions = objects.getDefinitions();
            operations = EnumSet.allOf(LevelOperation.class);
        }
        else
        {
            definitions = listed(objects.getDefinitions(), player.getDefinitions(key));
            operations = player.getOperations(key);
        }
        final String id = key == null ? "" : key.path();
        objectLabel = new Label(id + OBJECT_ID, "");
        removeButton = new Button(id + REMOVE_ID, text(LiveEditor.STRING_REMOVE, REMOVE));
        for (int i = 0; operations.contains(LevelOperation.PLACE) && i < definitions.size(); i++)
        {
            placeButtons.add(new Button(id + PLACE_ID + DOT + i, textOf(definitions.get(i))));
        }
    }

    /**
     * Tells whether a file is the level.
     *
     * @param file The key of the file, {@code null} for none.
     * @return {@code true} if the mode is on and the file is its level.
     */
    boolean isLevel(ResourceKey file)
    {
        return key != null && key.equals(file);
    }

    /**
     * Builds the page of the level, with the rows past the capacity of a page on the next pages.
     *
     * @param builder The builder of the pages.
     * @return The pages of the level.
     */
    FilePage build(PageBuilder builder)
    {
        final Page page = new Page(screen);
        final FilePage file = new FilePage(key, page);
        page.add(new Label(key.path(), player == null ? key.path() : ""));
        final List<Widget> rows = new ArrayList<>();
        rows.add(objectLabel);
        if (operations.contains(LevelOperation.REMOVE))
        {
            rows.add(removeButton);
        }
        if (!placeButtons.isEmpty())
        {
            rows.add(new Label(key.path() + PLACE_ID, text(LiveEditor.STRING_PLACE, PLACE)));
            rows.addAll(placeButtons);
        }
        builder.fill(file, page, rows, key.path());
        return file;
    }

    /**
     * Takes a press that no screen took, after the selection: arms the drag of an object of the level, or sets the
     * point of placing when no entry holds the pointer.
     *
     * @param view The view of the camera.
     * @param x The horizontal position of the pointer, in pixels of the frame.
     * @param y The vertical position of the pointer, in pixels of the frame, Y down.
     * @return The file to show: the level for an object of the level or no entry, else the file of the selection.
     */
    ResourceKey press(ViewTransform view, double x, double y)
    {
        ResourceKey shown = picker.getFile();
        pointed = false;
        if (key != null && shown == null)
        {
            pointed = true;
            pointX = view.toWorldX(x);
            pointY = view.toWorldY(y);
            shown = key;
        }
        else if (isLevel(shown) && operations.contains(LevelOperation.MOVE))
        {
            pressed = picker.getId();
            pressX = x;
            pressY = y;
            dragging = false;
        }
        return shown;
    }

    /**
     * Follows the pointer of a press on an object of the level: the outline moves with it once beyond the drag
     * distance, and the release posts the move. Allocates nothing but at the release of a drag.
     *
     * @param input The input of the step.
     * @param view The view of the camera.
     */
    void drag(UiInput input, ViewTransform view)
    {
        if (ended)
        {
            picker.setOffset(0.0, 0.0);
            ended = false;
        }
        if (pressed != NONE)
        {
            final double x = input.getPointerX();
            final double y = input.getPointerY();
            dragging = dragging
                       || Math.abs(x - pressX) > ListBox.DRAG_DISTANCE
                       || Math.abs(y - pressY) > ListBox.DRAG_DISTANCE;
            final double dx = view.toWorldX(x) - view.toWorldX(pressX);
            final double dy = view.toWorldY(y) - view.toWorldY(pressY);
            if (dragging)
            {
                picker.setOffset(dx, dy);
            }
            if (!input.isPrimaryHeld())
            {
                release(dx, dy);
            }
        }
    }

    /**
     * Ends the press on an object of the level: a drag posts the move of the object.
     *
     * @param dx The horizontal distance moved, in meters.
     * @param dy The vertical distance moved, in meters, Y up.
     */
    private void release(double dx, double dy)
    {
        final long index = pressed;
        if (dragging)
        {
            post(level -> move(level, index, dx, dy));
        }
        pressed = NONE;
        dragging = false;
        ended = true;
    }

    /**
     * Shows the state of the level on its page: the selected object, the buttons enabled. Allocates nothing while the
     * selection and the document are the same.
     */
    void refresh()
    {
        if (key != null)
        {
            final long selected = getSelected();
            removeButton.setEnabled(selected != NONE);
            for (int i = 0; i < placeButtons.size(); i++)
            {
                placeButtons.get(i).setEnabled(pointed);
            }
            final int revision = editor.isOpened(key) ? editor.getDocument(key).getRevision() : -1;
            if (selected != shownObject || revision != shownRevision)
            {
                shownObject = selected;
                shownRevision = revision;
                objectLabel.setLabel(describe(selected));
            }
        }
    }

    /**
     * Applies a button of the page of the level.
     *
     * @param widget The widget activated.
     */
    void activate(Widget widget)
    {
        final long selected = getSelected();
        if (widget == removeButton && selected != NONE && operations.contains(LevelOperation.REMOVE))
        {
            post(level -> remove(level, selected));
            picker.clear();
        }
        for (int i = 0; pointed && i < placeButtons.size(); i++)
        {
            if (widget == placeButtons.get(i))
            {
                final LevelObject definition = definitions.get(i);
                post(level -> place(level, definition));
            }
        }
    }

    /**
     * Draws the point of placing, a square of {@value LiveObjects#EFFECT_SIZE} pixels centered on it. Allocates
     * nothing.
     *
     * @param commands The command buffer of the frame.
     * @param shapes The shapes of the outline, with their layer.
     * @param view The view of the camera.
     */
    void draw(CommandBuffer commands, Shapes shapes, ViewTransform view)
    {
        if (pointed)
        {
            final double half = LiveObjects.EFFECT_SIZE / 2.0;
            shapes.color(ObjectPicker.OUTLINE);
            shapes.rectangle(commands,
                             (float) (view.toScreenX(pointX) - half),
                             (float) (view.toScreenY(pointY) - half),
                             LiveObjects.EFFECT_SIZE,
                             LiveObjects.EFFECT_SIZE);
        }
    }

    /**
     * Forgets the point and the press, when the inspector shows nothing.
     */
    void clear()
    {
        pointed = false;
        pressed = NONE;
        dragging = false;
        picker.setOffset(0.0, 0.0);
    }

    /**
     * Tells whether a point of placing is set.
     *
     * @return {@code true} after a press on no entry, until another press or the page closed.
     */
    boolean isPointed()
    {
        return pointed;
    }

    /**
     * Returns the selected object of the level.
     *
     * @return Its index in the order of the level, {@value #NONE} if none is selected.
     */
    long getSelected()
    {
        long selected = NONE;
        if (isLevel(picker.getFile()) && picker.getId() >= 0)
        {
            selected = picker.getId();
        }
        return selected;
    }

    /**
     * Returns the label of an object of the level.
     *
     * @param index The index of the object, {@value #NONE} for none.
     * @return Its label, empty for none or an object the document does not hold.
     */
    private String describe(long index)
    {
        String label = "";
        if (index != NONE && editor.isOpened(key))
        {
            try
            {
                final Level level = getEdits().getLevel();
                final int[] place = locate(level, index);
                if (place != null)
                {
                    label = describe(((ObjectLayer) level.layers().get(place[0])).objects().get(place[1]));
                }
            }
            catch (final DefinitionException exception)
            {
                editor.report(key, exception);
            }
        }
        return label;
    }

    /**
     * Returns the definitions the game offers that the scope of a player lists.
     *
     * @param offered The definitions the game offers.
     * @param listed The definitions the scope lists.
     * @return The definitions offered and listed, in the order offered.
     */
    private static List<LevelObject> listed(List<LevelObject> offered, List<LevelObject> listed)
    {
        final List<LevelObject> kept = new ArrayList<>();
        for (int i = 0; i < offered.size(); i++)
        {
            if (indexOf(listed, offered.get(i)) >= 0)
            {
                kept.add(offered.get(i));
            }
        }
        return kept;
    }

    /**
     * Returns the index of the definition of an object: the same file and registry id.
     *
     * @param definitions The definitions.
     * @param object The object.
     * @return The index, {@code -1} if none.
     */
    private static int indexOf(List<LevelObject> definitions, LevelObject object)
    {
        int found = -1;
        for (int i = 0; i < definitions.size() && found < 0; i++)
        {
            final LevelObject definition = definitions.get(i);
            if (Objects.equals(definition.file(), object.file()) && Objects.equals(definition.id(), object.id()))
            {
                found = i;
            }
        }
        return found;
    }

    /**
     * Returns the key of the text of a definition for a player: {@value LiveEditor#STRING_OBJECT} followed by its
     * name, or else the name of its file without folder and extension, or else its registry id.
     *
     * @param definition The definition.
     * @return The key.
     */
    static String keyOf(LevelObject definition)
    {
        final String name;
        if (definition.name() != null)
        {
            name = definition.name();
        }
        else if (definition.file() != null)
        {
            final String path = definition.file().path();
            final int dot = path.lastIndexOf('.');
            name = path.substring(path.lastIndexOf('/') + 1, dot > path.lastIndexOf('/') ? dot : path.length());
        }
        else
        {
            name = definition.id();
        }
        return LiveEditor.STRING_OBJECT + name;
    }

    /**
     * Returns a text: the string of a key for a player, the English constant otherwise.
     *
     * @param key The key of the string.
     * @param constant The constant.
     * @return The text.
     */
    private String text(String key, String constant)
    {
        return player == null ? constant : player.text(key);
    }

    /**
     * Returns the label of a definition: its text for a player, {@link #labelOf(LevelObject)} otherwise.
     *
     * @param definition The definition.
     * @return The label.
     */
    private String textOf(LevelObject definition)
    {
        return player == null ? labelOf(definition) : player.text(keyOf(definition));
    }

    /**
     * Describes an object of the level: its label for the development profile; for a player, the text of the
     * definition it is of, empty if none is offered.
     *
     * @param object The object.
     * @return The description.
     */
    private String describe(LevelObject object)
    {
        final String label;
        if (player == null)
        {
            label = labelOf(object);
        }
        else
        {
            final int index = indexOf(definitions, object);
            label = index < 0 ? "" : player.text(keyOf(definitions.get(index)));
        }
        return label;
    }

    /**
     * Posts the group of a gesture on the level; a group that cannot be built is reported.
     *
     * @param gesture The gesture.
     */
    private void post(Gesture gesture)
    {
        try
        {
            editor.post(key, gesture.build(getEdits()));
        }
        catch (final DefinitionException | ResourceException | IllegalArgumentException exception)
        {
            editor.report(key, exception);
        }
    }

    /**
     * Returns the operations of the document of the level at its revision.
     *
     * @return The operations, built again when the revision changed.
     * @throws DefinitionException If the document cannot be opened, or the level reader refuses it.
     * @throws ResourceException If the file cannot be read.
     */
    private LevelEdits getEdits()
    {
        final EditDocument document = editor.getDocument(key);
        if (edits == null || editsRevision != document.getRevision())
        {
            edits = new LevelEdits(document.getRoot());
            editsRevision = document.getRevision();
        }
        return edits;
    }

    /**
     * Builds the move of an object.
     *
     * @param level The operations of the level.
     * @param index The index of the object in the order of the level.
     * @param dx The horizontal distance, in meters.
     * @param dy The vertical distance, in meters, Y up.
     * @return The group.
     * @throws IllegalArgumentException If the level has no such object.
     */
    private OperationGroup move(LevelEdits level, long index, double dx, double dy)
    {
        final int[] place = find(level, index);
        final LevelObject object = ((ObjectLayer) level.getLevel().layers().get(place[0])).objects().get(place[1]);
        return level.moveObject(place[0], place[1], object.x() + dx, object.y() + dy);
    }

    /**
     * Builds the removal of an object.
     *
     * @param level The operations of the level.
     * @param index The index of the object in the order of the level.
     * @return The group.
     * @throws IllegalArgumentException If the level has no such object.
     */
    private OperationGroup remove(LevelEdits level, long index)
    {
        final int[] place = find(level, index);
        return level.removeObject(place[0], place[1]);
    }

    /**
     * Builds the placing of a definition at the point, in the last object layer.
     *
     * @param level The operations of the level.
     * @param definition The definition.
     * @return The group.
     * @throws IllegalArgumentException If the level has no object layer.
     */
    private OperationGroup place(LevelEdits level, LevelObject definition)
    {
        final List<LevelLayer> layers = level.getLevel().layers();
        int last = -1;
        for (int i = 0; i < layers.size(); i++)
        {
            if (layers.get(i) instanceof ObjectLayer)
            {
                last = i;
            }
        }
        if (last < 0)
        {
            throw new IllegalArgumentException("No object layer in the level: " + key.path());
        }
        return level.addObject(last,
                               new LevelObject(definition.file(),
                                               definition.id(),
                                               definition.name(),
                                               pointX,
                                               pointY,
                                               definition.values()));
    }

    /**
     * Finds an object of the level.
     *
     * @param level The operations of the level.
     * @param index The index of the object in the order of the level.
     * @return The index of its layer and its index in the layer.
     * @throws IllegalArgumentException If the level has no such object.
     */
    private int[] find(LevelEdits level, long index)
    {
        final int[] place = locate(level.getLevel(), index);
        if (place == null)
        {
            throw new IllegalArgumentException("No object " + index + " in the level: " + key.path());
        }
        return place;
    }

    /**
     * A gesture of the level mode: builds its group over the operations of the level.
     */
    @FunctionalInterface
    private interface Gesture
    {
        /**
         * Builds the group of the gesture.
         *
         * @param level The operations of the level at the revision of its document.
         * @return The group.
         * @throws IllegalArgumentException If the group cannot be built.
         */
        OperationGroup build(LevelEdits level);
    }
}
