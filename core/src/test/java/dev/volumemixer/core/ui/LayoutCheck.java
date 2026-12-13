package dev.volumemixer.core.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

final class LayoutCheck {
    private LayoutCheck() {}

    private static String show(Rect r) {
        return "[" + r.x + "," + r.y + " " + r.w + "x" + r.h + "]";
    }

    static void check(EditorDriver d, String caseName) {
        String at = " (" + caseName + " at " + d.canvas.w + "x" + d.canvas.h + ")";
        Map<String, Rect> regions = d.editor.regions();
        Rect panel = regions.get("panel");
        assertNotNull(panel, "no panel" + at);
        assertTrue(panel.inside(new Rect(0, 0, d.canvas.w, d.canvas.h)), "the panel leaves the screen" + at);

        List<Map.Entry<String, Rect>> parts = new ArrayList<Map.Entry<String, Rect>>();
        for (Map.Entry<String, Rect> e : regions.entrySet()) if (!e.getKey().equals("panel")) parts.add(e);
        for (int i = 0; i < parts.size(); i++) {
            Rect a = parts.get(i).getValue();
            assertTrue(a.w > 0 && a.h > 0 && a.inside(panel), parts.get(i).getKey() + " " + show(a) + " leaves the panel " + show(panel) + at);
            for (int j = i + 1; j < parts.size(); j++) {
                assertTrue(a.sharedArea(parts.get(j).getValue()) == 0, parts.get(i).getKey() + " lies over " + parts.get(j).getKey() + at);
            }
        }

        List<Map.Entry<String, Rect>> widgets = new ArrayList<Map.Entry<String, Rect>>(d.editor.ui.widgets().entrySet());
        for (int i = 0; i < widgets.size(); i++) {
            String id = widgets.get(i).getKey();
            Rect a = widgets.get(i).getValue();
            assertTrue(a.w > 0 && a.h > 0, "the widget " + id + " has no area" + at);
            assertTrue(inSomePart(parts, a), "the widget " + id + " " + show(a) + " is in no part of the panel" + at);
            for (int j = i + 1; j < widgets.size(); j++) {
                String other = widgets.get(j).getKey();
                Rect b = widgets.get(j).getValue();
                boolean nested = other.startsWith(id + ".") && b.inside(a) || id.startsWith(other + ".") && a.inside(b);
                if (!nested && a.sharedArea(b) > 0) fail("the widget " + id + " " + show(a) + " lies over " + other + " " + show(b) + at);
            }
        }

        List<RecordingCanvas.Text> texts = new ArrayList<RecordingCanvas.Text>();
        for (RecordingCanvas.Text t : d.canvas.texts) if (!t.text.isEmpty()) texts.add(t);
        for (int i = 0; i < texts.size(); i++) {
            RecordingCanvas.Text t = texts.get(i);
            Rect a = t.rect();
            assertTrue(inSomePart(parts, a), "the text \"" + t.text + "\" " + show(a) + " is in no part of the panel" + at);
            for (int j = i + 1; j < texts.size(); j++) {
                RecordingCanvas.Text u = texts.get(j);
                if (a.sharedArea(u.rect()) == 0) continue;
                fail("the text \"" + t.text + "\" " + show(a) + " lies over \"" + u.text + "\" " + show(u.rect()) + at);
            }
            for (Map.Entry<String, Rect> e : widgets) {
                Rect b = e.getValue();
                if (a.sharedArea(b) > 0 && !a.inside(b)) fail("the text \"" + t.text + "\" " + show(a) + " crosses the edge of " + e.getKey() + at);
            }
        }
    }

    private static boolean inSomePart(List<Map.Entry<String, Rect>> parts, Rect r) {
        for (Map.Entry<String, Rect> e : parts) if (r.inside(e.getValue())) return true;
        return false;
    }
}
