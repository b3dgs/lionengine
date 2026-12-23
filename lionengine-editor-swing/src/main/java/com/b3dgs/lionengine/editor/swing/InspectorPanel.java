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

import java.awt.BorderLayout;
import java.awt.GridBagLayout;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.inspector.InspectorModel;
import com.b3dgs.lionengine.editor.inspector.InspectorRow;
import com.b3dgs.lionengine.editor.inspector.RowKind;
import com.b3dgs.lionengine.resources.ResourceException;

/**
 * The inspector of a document in Swing (desktop-editor.md batch 6, "Widgets by kind", decisions 5 to 7, ADR-0365):
 * the components of the rows of an {@link InspectorModel}, built again at each new revision of the document.
 *
 * <p>
 * Each row is a line: its label (name, unit, the mark of a default, its description and hints as tooltip), its
 * component by kind, its actions (reset, remove, move, rename), and below it the refusal of its last change and its
 * rows. A change goes through the model, as one group: a typed value when confirmed or left, a held gesture (a slider
 * dragged, a spinner arrow held) as {@link InspectorModel#drag(InspectorRow, Object)} until it ends, one undo step
 * (decision 7); the components are not built again while a gesture is held. A group the document refuses changes
 * nothing and its message is shown below the field that posted it. The {@code basic} filter is a check box above the
 * rows. A row of kind {@link RowKind#CUSTOM}, and the document whose schema has a registered inspector, show the
 * {@link CustomInspector} bound to its name, or a label of its value when none is bound.
 * </p>
 *
 * <p>
 * Not thread-safe: the Swing event thread makes every call.
 * </p>
 */
final class InspectorPanel
{
    /** The name of the scroll pane of the inspector. */
    static final String INSPECTOR = "inspector";
    /** The name of the check box of the {@code basic} filter. */
    static final String BASIC = "basic";
    /** The client property of the scroll pane holding its inspector. */
    static final String PANEL = "lionengine.inspector";

    /**
     * Returns the key of a row: the name of its component, unique in a document.
     *
     * @param row The row.
     * @return The pointer of the row; a group of alternatives its pointer, {@code #} and its name; the form of a
     *         union its pointer and {@code #form}.
     */
    static String key(InspectorRow row)
    {
        final String key;
        final InspectorRow parent = row.getParent();
        if (row.getKind() == RowKind.ALTERNATIVES)
        {
            key = row.getPointer() + "#" + row.getName();
        }
        else if (parent != null && parent.getKind() == RowKind.UNION)
        {
            key = row.getPointer() + "#form";
        }
        else
        {
            key = row.getPointer();
        }
        return key;
    }

    /**
     * Returns the inspector held by a scroll pane.
     *
     * @param component The component.
     * @return The inspector, {@code null} if the component is not one.
     */
    static InspectorPanel of(JComponent component)
    {
        final Object panel = component.getClientProperty(PANEL);
        return panel instanceof final InspectorPanel inspector ? inspector : null;
    }

    /** The model. */
    private final InspectorModel model;
    /** The components of the extensions, by inspector name. */
    private final Map<String, CustomInspector> inspectors;
    /** Creates the questions over the component of an inspector. */
    private final Function<JComponent, InspectorDialogs> creator;
    /** The questions. */
    private final InspectorDialogs dialogs;
    /** The title above the rows. */
    private final String title;
    /** The rows. */
    private final JPanel rows = new JPanel(new GridBagLayout());
    /** The scroll pane. */
    private final JScrollPane scroll;
    /** The check box of the {@code basic} filter. */
    private final JCheckBox filter = new JCheckBox("Basic only");
    /** The keys of the groups folded. */
    private final Set<String> folded = new HashSet<>();
    /** The revision shown, {@code -1} before the first. */
    private int shown = -1;
    /** Whether a gesture is held. */
    private boolean held;
    /** The key of the row of the last refusal, {@code null} if none. */
    private String errorKey;
    /** The message of the last refusal. */
    private String error;
    /** The text typed refused, kept in its field, {@code null} if none. */
    private String draft;

    /**
     * Creates the inspector of a model, its rows not shown before {@link #create}.
     *
     * @param model The model (never {@code null}).
     * @param inspectors The components of the extensions, by inspector name (never {@code null}, kept).
     * @param dialogs The questions, created over the scroll pane of the inspector (never {@code null}).
     * @param title The title above the rows.
     */
    private InspectorPanel(InspectorModel model,
                           Map<String, CustomInspector> inspectors,
                           Function<JComponent, InspectorDialogs> dialogs,
                           String title)
    {
        this.model = model;
        this.inspectors = inspectors;
        this.title = title;
        final JPanel top = new JPanel(new BorderLayout());
        top.add(rows, BorderLayout.NORTH);
        scroll = new JScrollPane(top);
        scroll.setName(INSPECTOR);
        creator = dialogs;
        this.dialogs = dialogs.apply(scroll);
        filter.setName(BASIC);
    }

    /**
     * Creates the inspector of a model and shows its rows.
     *
     * @param model The model (never {@code null}).
     * @param inspectors The components of the extensions, by inspector name (never {@code null}, kept).
     * @param dialogs The questions, created over the scroll pane of the inspector (never {@code null}).
     * @param title The title above the rows.
     * @return The inspector.
     */
    static InspectorPanel create(InspectorModel model,
                                 Map<String, CustomInspector> inspectors,
                                 Function<JComponent, InspectorDialogs> dialogs,
                                 String title)
    {
        final InspectorPanel panel = new InspectorPanel(model, inspectors, dialogs, title);
        panel.scroll.putClientProperty(PANEL, panel);
        panel.filter.addActionListener(event -> panel.setBasicOnly(panel.filter.isSelected()));
        panel.show();
        return panel;
    }

    /**
     * Creates the inspector of another model with the components of the extensions and the questions of this one.
     *
     * @param other The model (never {@code null}).
     * @param name The title above its rows.
     * @return The inspector.
     */
    InspectorPanel open(InspectorModel other, String name)
    {
        return create(other, inspectors, creator, name);
    }

    /**
     * Returns the component of the inspector.
     *
     * @return The scroll pane, named {@link #INSPECTOR}.
     */
    JComponent getComponent()
    {
        return scroll;
    }

    /**
     * Returns the model.
     *
     * @return The model.
     */
    InspectorModel getModel()
    {
        return model;
    }

    /**
     * Returns the questions.
     *
     * @return The questions.
     */
    InspectorDialogs getDialogs()
    {
        return dialogs;
    }

    /**
     * Returns the component of the extension bound to an inspector name.
     *
     * @param inspector The name.
     * @return The component, {@code null} if none is bound.
     */
    CustomInspector getCustom(String inspector)
    {
        return inspector == null ? null : inspectors.get(inspector);
    }

    /**
     * Shows the rows again when the document has a new revision, unless a gesture is held.
     *
     * @return {@code true} if the rows were shown again.
     */
    boolean refresh()
    {
        final boolean rebuilt = model.refresh();
        final boolean changed = !held && (rebuilt || model.getRevision() != shown);
        if (changed)
        {
            errorKey = null;
            show();
        }
        return changed;
    }

    /**
     * Posts an edit of a row through the model; a refusal is shown below the row.
     *
     * @param row The row.
     * @param edit The edit, given the model.
     */
    void post(InspectorRow row, Function<InspectorModel, OperationGroup> edit)
    {
        try
        {
            edit.apply(model);
            errorKey = null;
            if (!held)
            {
                show();
            }
        }
        catch (final DefinitionException | ResourceException | IllegalArgumentException exception)
        {
            refuse(row, exception, null);
        }
    }

    /**
     * Posts a value of a row: a change, or the change of the gesture held.
     *
     * @param row The row.
     * @param value The value.
     */
    void postValue(InspectorRow row, Object value)
    {
        post(row, inspector -> held ? inspector.drag(row, value) : inspector.change(row, value));
    }

    /**
     * Shows a refusal below a row, until the next change accepted or the next revision; the rows shown again unless a
     * gesture is held.
     *
     * @param row The row.
     * @param message The message.
     * @param text The text typed kept in the field of the row, {@code null} to show the value of the document.
     */
    void refuse(InspectorRow row, String message, String text)
    {
        errorKey = key(row);
        error = message;
        draft = text;
        if (!held)
        {
            show();
        }
    }

    /**
     * Shows the refusal of an exception below a row, as {@link #refuse(InspectorRow, String, String)}.
     *
     * @param row The row.
     * @param error The refusal: a reading error of a text typed is shown with its line.
     * @param text The text typed kept in the field of the row, {@code null} to show the value of the document.
     */
    void refuse(InspectorRow row, Exception error, String text)
    {
        final String message;
        if (text != null && error instanceof final DefinitionException definition)
        {
            message = "Line " + definition.getLine() + ": " + definition.getMessage();
        }
        else
        {
            message = error.getMessage();
        }
        refuse(row, message, text);
    }

    /**
     * Returns the text typed refused of a row.
     *
     * @param row The row.
     * @return The text kept in its field, {@code null} if none.
     */
    String getDraft(InspectorRow row)
    {
        return key(row).equals(errorKey) ? draft : null;
    }

    /**
     * Returns the message shown below a row.
     *
     * @param row The row.
     * @return The message of its last refusal, {@code null} if none.
     */
    String getError(InspectorRow row)
    {
        return key(row).equals(errorKey) ? error : null;
    }

    /**
     * Starts a held gesture: the next values are merged into one undo step, the rows not shown again.
     */
    void hold()
    {
        held = true;
    }

    /**
     * Ends the held gesture and shows the rows again.
     */
    void release()
    {
        if (held)
        {
            held = false;
            model.endGesture();
            show();
        }
    }

    /**
     * Tells whether a gesture is held.
     *
     * @return {@code true} while held.
     */
    boolean isHeld()
    {
        return held;
    }

    /**
     * Tells whether a group is folded.
     *
     * @param row The row of the group.
     * @return {@code true} if its rows are hidden.
     */
    boolean isFolded(InspectorRow row)
    {
        return folded.contains(key(row));
    }

    /**
     * Folds or unfolds a group, then shows the rows again.
     *
     * @param row The row of the group.
     */
    void toggle(InspectorRow row)
    {
        final String key = key(row);
        if (!folded.remove(key))
        {
            folded.add(key);
        }
        show();
    }

    /**
     * Turns the {@code basic} filter on or off, then shows the rows again.
     *
     * @param basicOnly {@code true} to show the basic rows only.
     */
    void setBasicOnly(boolean basicOnly)
    {
        model.setBasicOnly(basicOnly);
        show();
    }

    /**
     * Shows the rows of the model at its revision.
     */
    void show()
    {
        shown = model.getRevision();
        filter.setSelected(model.isBasicOnly());
        rows.removeAll();
        final RowLayout layout = new RowLayout(this, rows);
        layout.addHeader(new JLabel(title), filter);
        final CustomInspector custom = getCustom(model.getInspector());
        if (custom == null)
        {
            layout.addRows(model.getRows(), 0);
        }
        else
        {
            layout.addWhole(custom.create(model, null));
        }
        rows.revalidate();
        rows.repaint();
    }
}
