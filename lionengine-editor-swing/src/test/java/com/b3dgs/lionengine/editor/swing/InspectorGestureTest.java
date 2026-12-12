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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.EventQueue;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Path;
import java.util.Map;

import javax.swing.JLabel;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.editor.Workspace;

/**
 * Test the changes of the {@link InspectorPanel} (desktop-editor.md, "Commits and gestures", decision 7): a spinner
 * held and a slider dragged are one undo step, a value typed is posted when confirmed or left, a refused value shows
 * its message at its field and changes nothing, a free value not read shows its line. Headless (decision 16).
 */
final class InspectorGestureTest
{
    /** The precision of a real read. */
    private static final double PRECISION = 0.0;
    /** The key of the count. */
    private static final String COUNT = "/count";
    /** The key of the title. */
    private static final String TITLE = "/title";

    /** The folder of the file. */
    @TempDir
    Path temp;
    /** The workspace. */
    private Workspace workspace;
    /** The file. */
    private File file;
    /** The inspector. */
    private InspectorPanel panel;

    /**
     * Opens the file and its inspector.
     *
     * @throws IOException If the file cannot be written or read.
     */
    @BeforeEach
    void open() throws IOException
    {
        workspace = KindsFile.open(temp, KindsFile.registry(), KindsFile.TEXT);
        file = KindsFile.file(temp);
        panel = KindsFile.panel(workspace, temp, new FakeInspectorDialogs(), Map.of());
    }

    /**
     * Returns the root of the document.
     *
     * @return The root.
     */
    private JsonObject root()
    {
        return workspace.getDocument(file).getRoot();
    }

    /**
     * Test a spinner held: its values merged into one undo step, the components kept while held.
     *
     * @throws InterruptedException If interrupted while the release is dispatched.
     * @throws InvocationTargetException If the release fails.
     */
    @Test
    void testSpinnerHeld() throws InterruptedException, InvocationTargetException
    {
        final JSpinner count = KindsFile.get(panel, COUNT, JSpinner.class);
        final SpinnerGesture gesture = (SpinnerGesture) count.getClientProperty(SpinnerGesture.GESTURE);

        gesture.mousePressed(new MouseEvent(count, MouseEvent.MOUSE_PRESSED, 0L, 0, 0, 0, 1, false));
        count.setValue(Long.valueOf(5L));
        count.setValue(Long.valueOf(6L));
        count.setValue(Long.valueOf(7L));

        assertTrue(panel.isHeld());
        assertSame(count, KindsFile.get(panel, COUNT, JSpinner.class));
        assertEquals(7L, root().get("count").asLong());

        gesture.mouseReleased(new MouseEvent(count, MouseEvent.MOUSE_RELEASED, 0L, 0, 0, 0, 1, false));
        EventQueue.invokeAndWait(() ->
        {
            // The release is dispatched after the events of the release.
        });

        assertFalse(panel.isHeld());
        assertEquals(Long.valueOf(7L), KindsFile.get(panel, COUNT, JSpinner.class).getValue());
        assertEquals(7, KindsFile.get(panel, COUNT + NumberEditor.SLIDER, JSlider.class).getValue());
        workspace.undo(file);
        assertEquals(4L, root().get("count").asLong());
        assertFalse(workspace.getDocument(file).canUndo());
    }

    /**
     * Test a slider dragged: one undo step, the spinner following it.
     */
    @Test
    void testSliderDragged()
    {
        final JSlider slider = KindsFile.get(panel, "/speed" + NumberEditor.SLIDER, JSlider.class);
        final JSpinner speed = KindsFile.get(panel, "/speed", JSpinner.class);

        slider.setValueIsAdjusting(true);
        slider.setValue(30);
        slider.setValue(40);

        assertTrue(panel.isHeld());
        assertEquals(Double.valueOf(0.8), speed.getValue());

        slider.setValueIsAdjusting(false);

        assertFalse(panel.isHeld());
        assertEquals(0.8, root().get("speed").asDouble(), PRECISION);
        workspace.undo(file);
        assertEquals(0.5, root().get("speed").asDouble(), PRECISION);
        assertFalse(workspace.getDocument(file).canUndo());
    }

    /**
     * Test values changed without a gesture: each its own undo step, the slider moved by the keys.
     */
    @Test
    void testChanges()
    {
        KindsFile.get(panel, "/drag", JSpinner.class).setValue(Double.valueOf(0.75));
        KindsFile.get(panel, COUNT + NumberEditor.SLIDER, JSlider.class).setValue(2);

        assertEquals(0.75, root().get("drag").asDouble(), PRECISION);
        assertEquals(2L, root().get("count").asLong());
        assertFalse(panel.isHeld());
        workspace.undo(file);
        assertEquals(4L, root().get("count").asLong());
        assertTrue(workspace.getDocument(file).canUndo());
    }

    /**
     * Test a text typed: posted when confirmed, and when left only if changed.
     */
    @Test
    void testTyped()
    {
        final JTextField title = KindsFile.get(panel, TITLE, JTextField.class);
        title.setText("hello");
        title.postActionEvent();

        assertEquals("hello", root().get("title").asString());

        final JTextField next = KindsFile.get(panel, TITLE, JTextField.class);
        leave(next);
        assertTrue(workspace.getDocument(file).canUndo());
        next.setText("world");
        leave(next);

        assertEquals("world", root().get("title").asString());
        workspace.undo(file);
        assertEquals("hello", root().get("title").asString());
    }

    /**
     * Leaves a text field: its focus lost, not temporarily.
     *
     * @param field The field.
     */
    private static void leave(JTextField field)
    {
        final FocusEvent lost = new FocusEvent(field, FocusEvent.FOCUS_LOST);
        for (final FocusListener listener : field.getFocusListeners())
        {
            listener.focusLost(lost);
        }
    }

    /**
     * Test refused values: the message shown at the field, the document unchanged, the field showing the document;
     * the message cleared by the next change accepted.
     */
    @Test
    void testRefused()
    {
        final JTextField title = KindsFile.get(panel, TITLE, JTextField.class);
        title.setText("far too long");
        title.postActionEvent();

        final JLabel error = KindsFile.get(panel, TITLE + RowLayout.ERROR, JLabel.class);
        assertTrue(error.getText().contains("title"), error.getText());
        assertNull(root().get("title"));
        assertEquals("none", KindsFile.get(panel, TITLE, JTextField.class).getText());

        KindsFile.get(panel, "/high", JSpinner.class).setValue(Double.valueOf(-1.0));
        assertNotNull(KindsFile.find(panel.getComponent(), "/high" + RowLayout.ERROR));
        assertNull(KindsFile.find(panel.getComponent(), TITLE + RowLayout.ERROR));
        assertNull(root().get("high"));

        KindsFile.get(panel, "/drag", JSpinner.class).setValue(Double.valueOf(0.25));
        assertNull(KindsFile.find(panel.getComponent(), "/high" + RowLayout.ERROR));
    }

    /**
     * Test a free value: a text that is not JSON shown at its line and kept, nothing posted; a JSON text posted when
     * confirmed.
     */
    @Test
    void testFreeValue()
    {
        final JTextArea data = KindsFile.get(panel, "/data", JTextArea.class);
        data.setText("[1,\n");
        data.getActionMap().get(Commit.ACTION).actionPerformed(null);

        assertTrue(KindsFile.get(panel, "/data" + RowLayout.ERROR, JLabel.class).getText().startsWith("Line "));
        assertEquals("[1,\n", KindsFile.get(panel, "/data", JTextArea.class).getText());
        assertNull(root().get("data"));

        final JTextArea next = KindsFile.get(panel, "/data", JTextArea.class);
        next.setText("{\"a\": [1, 2]}");
        next.getActionMap().get(Commit.ACTION).actionPerformed(null);

        assertEquals(2, root().get("data").asObject().get("a").asArray().size());
        assertEquals(ValueText.of(root().get("data")), KindsFile.get(panel, "/data", JTextArea.class).getText());
    }
}
