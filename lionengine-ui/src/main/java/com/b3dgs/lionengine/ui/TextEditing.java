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
package com.b3dgs.lionengine.ui;

import com.b3dgs.lionengine.input.TextEdit;
import com.b3dgs.lionengine.input.TextEdits;
import com.b3dgs.lionengine.platform.Clipboard;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.TextEntry;

/**
 * The field of a {@link UiScreen} the player edits, from the start of its editing to its end: the edits of each step,
 * the blinking caret, the text entry and the clipboard of the platform (REQ-UI-009, ADR-0593).
 */
final class TextEditing
{
    /** Time the caret is shown, then hidden, in seconds. */
    static final double BLINK = 0.5;

    /** The screen. */
    private final UiScreen screen;
    /** The text entry of the platform, {@code null} if it has none or is not known. */
    private TextEntry entry;
    /** The clipboard of the platform, {@code null} if it has none or is not known. */
    private Clipboard clipboard;
    /** The field edited, {@code null} for none. */
    private TextField field;
    /** The text at the start of the editing. */
    private String original = "";
    /** Time since the caret was last shown by an edit, in seconds, below twice {@link #BLINK}. */
    private double elapsed;

    /**
     * Creates the editing of a screen, without a field.
     *
     * @param screen The screen.
     */
    TextEditing(UiScreen screen)
    {
        super();

        this.screen = screen;
    }

    /**
     * Sets the platform whose text entry and clipboard are used. Ends the editing in progress.
     *
     * @param platform The platform, {@code null} for none.
     */
    void setPlatform(Platform platform)
    {
        end();
        entry = platform == null ? null : platform.getCapability(TextEntry.class);
        clipboard = platform == null ? null : platform.getCapability(Clipboard.class);
    }

    /**
     * Returns the field edited.
     *
     * @return The field, {@code null} for none.
     */
    TextField getField()
    {
        return field;
    }

    /**
     * Starts the editing of a field, the caret at the end of its text, or asks the on-screen keyboard again for the
     * field already edited.
     *
     * @param target The field, focused.
     */
    void start(TextField target)
    {
        if (target != field)
        {
            end();
            field = target;
            original = target.getText();
            target.getBuffer().move(TextEdit.END, false);
            target.getView().setEdited(true);
        }
        elapsed = 0.0;
        if (entry != null)
        {
            entry.start();
            follow();
        }
    }

    /**
     * Ends the editing, the text staying as it is. Does nothing while no field is edited.
     */
    void end()
    {
        if (field != null)
        {
            field.getView().setEdited(false);
            field = null;
            if (entry != null)
            {
                entry.stop();
            }
        }
    }

    /**
     * Ends the editing of a field that is no longer focused on the top page, or no longer focusable.
     */
    void validate()
    {
        if (field != null)
        {
            final Page page = field.getPage();
            final boolean focused = page != null && page == screen.getPage() && page.getFocus() == field;
            if (!focused || !field.isFocusable())
            {
                end();
            }
        }
    }

    /**
     * Edits the field with the input of a step, then tells the listener of what the player did.
     *
     * @param input The input of the step.
     * @param seconds The duration of the step.
     */
    void update(UiInput input, double seconds)
    {
        final TextField target = field;
        final TextEdits edits = input.getTextEdits();
        final int count = edits == null ? 0 : edits.getCount();
        TextEdit done = getGamepadEnd(input);
        elapsed = count > 0 ? 0.0 : (elapsed + seconds) % (BLINK + BLINK);
        boolean changed = false;
        for (int i = 0; i < count && done == null; i++)
        {
            final TextEdit kind = edits.getKind(i);
            switch (kind)
            {
                case ACCEPT, CANCEL -> done = kind;
                case COPY -> copy(target);
                case CUT -> changed |= copy(target) && target.getBuffer().eraseSelection();
                default -> changed |= target.apply(edits, i);
            }
        }
        if (done == TextEdit.CANCEL)
        {
            changed = !target.getBuffer().isEqual(original);
            restore(target, changed);
        }
        finish(target, done, changed);
    }

    /**
     * Follows the field after the input of the step was read: the composition and the caret it draws, and the place
     * the text entry is told.
     *
     * @param input The input of the step.
     */
    void follow(UiInput input)
    {
        if (field != null)
        {
            field.getView().setComposition(input.getComposition());
            follow();
        }
    }

    /**
     * Lays out the field edited, and tells the text entry where its caret is.
     */
    private void follow()
    {
        final UiTheme theme = screen.getTheme();
        final TextFieldView view = field.getView();
        view.setCaretShown(elapsed < BLINK);
        view.layout(theme);
        if (entry != null)
        {
            final int height = theme.getFont().getLineHeight() * theme.getScale();
            final int top = field.getY() + Math.floorDiv(field.getHeight() - height, 2);
            entry.setCaret(view.getCaretX(theme), top, height);
        }
    }

    /**
     * Tells how a gamepad ends the editing: it types nothing, so its {@code confirm} and {@code back} accept and
     * cancel, while those of a keyboard may be bound to keys that type.
     *
     * @param input The input of the step.
     * @return {@link TextEdit#ACCEPT}, {@link TextEdit#CANCEL}, or {@code null} if it does not.
     */
    private static TextEdit getGamepadEnd(UiInput input)
    {
        TextEdit end = null;
        if (input.isGamepadPressed() && input.isConfirmPressed())
        {
            end = TextEdit.ACCEPT;
        }
        else if (input.isGamepadPressed() && input.isBackPressed())
        {
            end = TextEdit.CANCEL;
        }
        return end;
    }

    /**
     * Copies the selection of a field to the clipboard.
     *
     * @param target The field.
     * @return {@code true} if something is selected and the platform has a clipboard.
     */
    private boolean copy(TextField target)
    {
        final TextBuffer buffer = target.getBuffer();
        final boolean copied = clipboard != null && buffer.getStart() < buffer.getEnd();
        if (copied)
        {
            clipboard.setText(buffer.get(buffer.getStart(), buffer.getEnd()));
        }
        return copied;
    }

    /**
     * Gives a field the text it had at the start of the editing.
     *
     * @param target The field.
     * @param changed {@code true} if its text is another one.
     */
    private void restore(TextField target, boolean changed)
    {
        if (changed)
        {
            target.setText(original);
        }
    }

    /**
     * Ends the editing if the player asked it, then tells the listener.
     *
     * @param target The field edited in the step.
     * @param done How the player ended the editing, {@code null} if it goes on.
     * @param changed {@code true} if the text changed in the step.
     */
    private void finish(TextField target, TextEdit done, boolean changed)
    {
        if (done != null)
        {
            end();
        }
        if (changed)
        {
            screen.changed(target);
        }
        if (done == TextEdit.ACCEPT && !screen.isClosed())
        {
            screen.activated(target);
        }
    }
}
