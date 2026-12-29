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

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.ui.Button;
import com.b3dgs.lionengine.ui.Label;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The controls bar of the in-game editor: pause and resume, step, the slowdowns, undo and redo of the file shown, save
 * and close, and the line of the last refusal (ADR-0335 decision 1, ADR-0354). Runtime thread only; its refresh
 * allocates nothing while nothing changes.
 */
final class ControlsBar implements Bar
{
    /** Id of the pause and resume button. */
    static final String PAUSE = "edit:pause";
    /** Id of the step button. */
    static final String STEP = "edit:step";
    /** Id of the button of the normal speed. */
    static final String NORMAL = "edit:normal";
    /** Id of the button of half the speed. */
    static final String HALF = "edit:half";
    /** Id of the button of a quarter of the speed. */
    static final String QUARTER = "edit:quarter";
    /** Id of the undo button. */
    static final String UNDO = "edit:undo";
    /** Id of the redo button. */
    static final String REDO = "edit:redo";
    /** Id of the save button. */
    static final String SAVE = "edit:save";
    /** Id of the close button. */
    static final String CLOSE = "edit:close";
    /** Id of the line of the last refusal. */
    static final String STATUS = "edit:status";
    /** Label of the pause button while the world runs. */
    static final String PAUSE_TEXT = "PAUSE";
    /** Label of the pause button while the world is paused. */
    static final String RESUME_TEXT = "RESUME";
    /** Number of buttons. */
    static final int BUTTONS = 9;

    /**
     * Returns the message of a refusal.
     *
     * @param refusal The refusal.
     * @return Its message, or the simple name of its class without message.
     */
    private static String message(RuntimeException refusal)
    {
        final String message = refusal.getMessage();
        return message == null ? refusal.getClass().getSimpleName() : message;
    }

    /** The editor. */
    private final LiveEditor editor;
    /** The inspector, which tells the file shown. */
    private final Inspector inspector;
    /** The places of the interface. */
    private final LiveLayout layout;
    /** The pause and resume button. */
    private final Button pauseButton;
    /** The step button. */
    private final Button stepButton;
    /** The button of the normal speed. */
    private final Button normalButton;
    /** The button of half the speed. */
    private final Button halfButton;
    /** The button of a quarter of the speed. */
    private final Button quarterButton;
    /** The undo button. */
    private final Button undoButton;
    /** The redo button. */
    private final Button redoButton;
    /** The save button. */
    private final Button saveButton;
    /** The line of the last refusal. */
    private final Label statusLabel = new Label(STATUS, "");
    /** The refusals shown. */
    private int refusals;
    /** The notices shown. */
    private int notices;
    /** The text of the widget selected in the page mode, shown last. */
    private String selection = "";
    /** {@code true} while the bar is at the bottom of the frame. */
    private boolean below;

    /**
     * Creates the bar and opens its page on its screen.
     *
     * @param editor The editor.
     * @param inspector The inspector.
     * @param screen The screen of the bar, its own.
     * @param layout The places of the interface.
     */
    ControlsBar(LiveEditor editor, Inspector inspector, UiScreen screen, LiveLayout layout)
    {
        this.editor = editor;
        this.inspector = inspector;
        this.layout = layout;
        pauseButton = new Button(PAUSE, PAUSE_TEXT);
        stepButton = new Button(STEP, "STEP");
        normalButton = new Button(NORMAL, "1X");
        halfButton = new Button(HALF, "HALF");
        quarterButton = new Button(QUARTER, "QUARTER");
        undoButton = new Button(UNDO, "UNDO");
        redoButton = new Button(REDO, "REDO");
        saveButton = new Button(SAVE, "SAVE");
        final Page page = new Page(screen);
        page.add(pauseButton);
        page.add(stepButton);
        page.add(normalButton);
        page.add(halfButton);
        page.add(quarterButton);
        page.add(undoButton);
        page.add(redoButton);
        page.add(saveButton);
        page.add(new Button(CLOSE, "CLOSE"));
        layout.placeBar(page, statusLabel);
        screen.open(page);
        refusals = editor.getRefusalCount();
        notices = editor.getNoticeCount();
        statusLabel.setLabel(editor.getNotice());
    }

    /**
     * Shows the state of the editor: the label of the pause button, undo and redo enabled when the file shown can,
     * the widget selected in the page mode, the message of a new refusal or the new notice of the editor.
     */
    @Override
    public void refresh()
    {
        pauseButton.setLabel(editor.isPaused() ? RESUME_TEXT : PAUSE_TEXT);
        final ResourceKey key = inspector.getEdited();
        final EditDocument document = key != null && editor.isOpened(key) ? editor.getDocument(key) : null;
        undoButton.setEnabled(document != null && document.canUndo());
        redoButton.setEnabled(document != null && document.canRedo());
        followPages();
        if (editor.getRefusalCount() != refusals)
        {
            refusals = editor.getRefusalCount();
            statusLabel.setLabel(message(editor.getLastRefusal()));
        }
        if (editor.getNoticeCount() != notices)
        {
            notices = editor.getNoticeCount();
            statusLabel.setLabel(editor.getNotice());
        }
    }

    /**
     * Follows the page mode: the place of the bar and the text of the widget selected.
     */
    private void followPages()
    {
        final PageMode pages = inspector.getPageMode();
        if (pages.isBarBelow() != below)
        {
            below = pages.isBarBelow();
            layout.moveBar(statusLabel.getPage(), below);
        }
        if (!pages.getText().equals(selection))
        {
            selection = pages.getText();
            statusLabel.setLabel(selection);
        }
    }

    @Override
    public void onActivated(Widget widget)
    {
        if (!simulate(widget))
        {
            edit(widget);
        }
    }

    /**
     * Applies a button of the simulation.
     *
     * @param widget The button activated.
     * @return {@code true} if it was a button of the simulation.
     */
    private boolean simulate(Widget widget)
    {
        boolean done = true;
        if (widget == pauseButton)
        {
            togglePause();
        }
        else if (widget == stepButton)
        {
            editor.step();
        }
        else if (widget == normalButton)
        {
            editor.setSlowdown(LiveEditor.NORMAL);
        }
        else if (widget == halfButton)
        {
            editor.setSlowdown(LiveEditor.HALF);
        }
        else if (widget == quarterButton)
        {
            editor.setSlowdown(LiveEditor.QUARTER);
        }
        else
        {
            done = false;
        }
        return done;
    }

    /**
     * Applies a button of the files: undo, redo, save or close (the last button, the line of the refusal being a label
     * that is never activated).
     *
     * @param widget The button activated.
     */
    private void edit(Widget widget)
    {
        if (widget == undoButton || widget == redoButton)
        {
            history(widget == undoButton);
        }
        else if (widget == saveButton)
        {
            saveJournal();
        }
        else
        {
            editor.closeInterface();
        }
    }

    /**
     * Posts the undo or the redo of the file shown, if any.
     *
     * @param undo {@code true} to undo, {@code false} to redo.
     */
    private void history(boolean undo)
    {
        final ResourceKey key = inspector.getEdited();
        if (key != null && undo)
        {
            editor.postUndo(key);
        }
        else if (key != null)
        {
            editor.postRedo(key);
        }
    }

    /**
     * Pauses a running world, resumes a paused one.
     */
    private void togglePause()
    {
        if (editor.isPaused())
        {
            editor.resume();
        }
        else
        {
            editor.pause();
        }
    }

    /**
     * Saves the journal; a failure is reported.
     */
    private void saveJournal()
    {
        try
        {
            editor.save();
        }
        catch (final ResourceException exception)
        {
            editor.report(LiveEditor.JOURNAL, exception);
        }
    }
}
