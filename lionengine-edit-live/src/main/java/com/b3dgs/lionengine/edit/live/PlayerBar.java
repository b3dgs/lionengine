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

import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.ui.Button;
import com.b3dgs.lionengine.ui.Label;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The controls bar of a player: undo and redo of the file shown, or else of the last file changed, and close, labeled
 * by the strings of the game, and a line telling a refused change (ADR-0335 decisions 5 and 6, ADR-0411). No pause,
 * step or slowdown: the world stays paused while the interface is open. Runtime thread only; its refresh allocates
 * nothing while nothing changes.
 */
final class PlayerBar implements Bar
{
    /** Id of the undo button. */
    static final String UNDO = "edit:undo";
    /** Id of the redo button. */
    static final String REDO = "edit:redo";
    /** Id of the close button. */
    static final String CLOSE = "edit:close";
    /** Id of the line of a refusal. */
    static final String STATUS = "edit:status";
    /** The number of buttons. */
    static final int BUTTONS = 3;
    /** Width of the bar, in pixels. */
    static final int WIDTH = BUTTONS * LiveEditor.BUTTON_WIDTH + (BUTTONS - 1) * LiveEditor.SPACING;

    /** The editor. */
    private final LiveEditor editor;
    /** The inspector, for the file shown. */
    private final Inspector inspector;
    /** Undo of the file. */
    private final Button undoButton;
    /** Redo of the file. */
    private final Button redoButton;
    /** The line of a refusal. */
    private final Label statusLabel = new Label(STATUS, "");
    /** The text of a refusal. */
    private final String refused;
    /** The refusals seen. */
    private int refusals;

    /**
     * Creates the controls bar of an editor: of a player, or of the development profile.
     *
     * @param editor The editor.
     * @param inspector The inspector.
     * @param screen The screen of the bar.
     * @param row The height of a row, in pixels.
     * @return The bar, its page open on its screen.
     */
    static Bar create(LiveEditor editor, Inspector inspector, UiScreen screen, int row)
    {
        final Bar bar;
        if (editor.getDocumentSet().getPlayer() == null)
        {
            bar = new ControlsBar(editor, inspector, screen, row);
        }
        else
        {
            bar = new PlayerBar(editor, inspector, screen, row);
        }
        return bar;
    }

    /**
     * Creates the bar and opens its page on its screen.
     *
     * @param editor The editor, of the player profile.
     * @param inspector The inspector.
     * @param screen The screen of the bar.
     * @param row The height of a row, in pixels.
     */
    PlayerBar(LiveEditor editor, Inspector inspector, UiScreen screen, int row)
    {
        this.editor = editor;
        this.inspector = inspector;
        final StringTable strings = editor.getDocumentSet().getPlayer().getStrings();
        undoButton = new Button(UNDO, strings.get(LiveEditor.STRING_UNDO));
        redoButton = new Button(REDO, strings.get(LiveEditor.STRING_REDO));
        refused = strings.get(LiveEditor.STRING_REFUSED);
        final Page page = new Page(screen);
        page.setAxis(Page.Axis.HORIZONTAL);
        page.add(undoButton);
        page.add(redoButton);
        page.add(new Button(CLOSE, strings.get(LiveEditor.STRING_CLOSE)));
        page.row(0, 0, LiveEditor.BUTTON_WIDTH, row, LiveEditor.SPACING);
        statusLabel.setBounds(0, row + LiveEditor.SPACING, WIDTH, row);
        page.add(statusLabel);
        screen.open(page);
        refusals = editor.getRefusalCount();
    }

    /**
     * Returns the file that undo and redo name: the file shown, or else the last file changed.
     *
     * @return The key, {@code null} if none.
     */
    private ResourceKey target()
    {
        final ResourceKey shown = inspector.getShown();
        return shown == null ? editor.getDocumentSet().getPlayer().getLastChanged() : shown;
    }

    @Override
    public void refresh()
    {
        final ResourceKey key = target();
        final EditDocument document = key != null && editor.isOpened(key) ? editor.getDocument(key) : null;
        undoButton.setEnabled(document != null && document.canUndo());
        redoButton.setEnabled(document != null && document.canRedo());
        if (editor.getRefusalCount() != refusals)
        {
            refusals = editor.getRefusalCount();
            statusLabel.setLabel(refused);
        }
    }

    @Override
    public void onActivated(Widget widget)
    {
        final ResourceKey key = target();
        if (widget == undoButton && key != null)
        {
            editor.postUndo(key);
        }
        else if (widget == redoButton && key != null)
        {
            editor.postRedo(key);
        }
        else if (widget != undoButton && widget != redoButton)
        {
            editor.closeInterface();
        }
    }
}
