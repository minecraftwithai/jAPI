package io.github.minecraftwithai.japi.client.gui;

import io.github.minecraftwithai.japi.data.GuiScreen.Rect;
import net.minecraft.util.Mth;

/** The part of the tree that is seen: dragging and coming closer. */
final class TreeView {
    /** Only sizes that keep the pixels square. */
    private static final float[] ZOOMS = {0.5f, 1, 2};

    private Rect window = new Rect(0, 0, 1, 1);
    private Rect content = new Rect(0, 0, 1, 1);
    private int zoom = 1;
    private double x;
    private double y;

    /** @param content all that there is to see, in the numbers of the tree */
    void set(Rect window, Rect content) {
        this.window = window;
        this.content = content;
        stay();
    }

    void reset() {
        zoom = 1;
        x = 0;
        y = 0;
    }

    Rect window() {
        return window;
    }

    float zoom() {
        return ZOOMS[zoom];
    }

    /** Of the tree, at the left side of the window. */
    double x() {
        return Math.round(x * zoom()) / zoom();
    }

    double y() {
        return Math.round(y * zoom()) / zoom();
    }

    double treeX(double screenX) {
        return x() + (screenX - window.x()) / zoom();
    }

    double treeY(double screenY) {
        return y() + (screenY - window.y()) / zoom();
    }

    Rect onScreen(Rect inTree) {
        return new Rect((int) Math.round(window.x() + (inTree.x() - x()) * zoom()), (int) Math.round(window.y() + (inTree.y() - y()) * zoom()),
                Math.round(inTree.width() * zoom()), Math.round(inTree.height() * zoom()));
    }

    void drag(double screenX, double screenY) {
        x -= screenX / zoom();
        y -= screenY / zoom();
        stay();
    }

    /** Closer or farther, around the mouse. */
    void zoom(int steps, double mouseX, double mouseY) {
        double keptX = treeX(mouseX);
        double keptY = treeY(mouseY);
        zoom = Mth.clamp(zoom + steps, 0, ZOOMS.length - 1);
        x = keptX - (mouseX - window.x()) / zoom();
        y = keptY - (mouseY - window.y()) / zoom();
        stay();
    }

    /** What fits is in the middle; the rest cannot be left behind. */
    private void stay() {
        x = stay(x, content.x(), content.width(), window.width() / zoom());
        y = stay(y, content.y(), content.height(), window.height() / zoom());
    }

    private static double stay(double at, double from, double size, double seen) {
        return size <= seen ? from - (seen - size) / 2 : Mth.clamp(at, from, from + size - seen);
    }
}
