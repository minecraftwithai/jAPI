package io.github.minecraftwithai.japi.client.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.minecraftwithai.japi.client.gui.GuiPainter.Part;
import org.junit.jupiter.api.Test;

class GuiPainterTest {
    /** Each pixel of the result, as the drawing tools work it out. */
    private static int pixel(int at, int wanted, int size, int before, int after) {
        if (at >= wanted - after) {
            return at - wanted + size;
        }
        return at < before ? at : before + (at - before) % (size - before - after);
    }

    @Test
    void theCornersStayAndTheMiddleRepeats() {
        for (int[] piece : new int[][] {{12, 3, 3}, {72, 20, 20}, {9, 0, 0}, {30, 4, 7}}) {
            for (int wanted = piece[1] + piece[2] + 1; wanted < 200; wanted++) {
                int at = 0;
                while (at < wanted) {
                    Part part = GuiPainter.part(at, wanted, piece[0], piece[1], piece[2]);
                    for (int i = 0; i < part.length(); i++) {
                        assertEquals(pixel(at + i, wanted, piece[0], piece[1], piece[2]), part.from() + i, "pixel " + (at + i) + " of " + wanted);
                    }
                    at += part.length();
                }
                assertEquals(wanted, at);
            }
        }
    }
}
