package io.github.minecraftwithai.japi.api.client;

import io.github.minecraftwithai.japi.data.Icon;
import net.minecraft.network.chat.Component;

/** How an element of a screen is now. What is not said stays as in the file. */
public final class Look {
    private boolean hidden;
    private boolean dim;
    private String state;
    private Double value;
    private Component text;
    private Icon icon;
    private int moveX;
    private int moveY;
    private int growX;
    private int growY;

    /** Neither it nor what is inside it is drawn. */
    public Look hide() {
        hidden = true;
        return this;
    }

    /** Darker, for what cannot be used. */
    public Look dim() {
        dim = true;
        return this;
    }

    /** Another state of its piece. One the piece does not have shows the normal one. */
    public Look state(String state) {
        this.state = state;
        return this;
    }

    /** How full a bar is, from 0 to 1. */
    public Look value(double value) {
        this.value = Math.max(0, Math.min(1, value));
        return this;
    }

    /** A piece around it called {@code ..._plate} follows the width of the text. */
    public Look text(Component text) {
        this.text = text;
        return this;
    }

    /** Another piece, or an item, in its place. */
    public Look icon(Icon icon) {
        this.icon = icon;
        return this;
    }

    public Look move(int x, int y) {
        moveX = x;
        moveY = y;
        return this;
    }

    /** Wider and taller than in the file, for a piece that stretches. */
    public Look grow(int width, int height) {
        growX = width;
        growY = height;
        return this;
    }

    public boolean isHidden() {
        return hidden;
    }

    public boolean isDim() {
        return dim;
    }

    public String stateOr(String fallback) {
        return state == null ? fallback : state;
    }

    public double valueOr(double fallback) {
        return value == null ? fallback : value;
    }

    /** Null for the text of the file. */
    public Component text() {
        return text;
    }

    /** Null for the piece of the file. */
    public Icon icon() {
        return icon;
    }

    public int moveX() {
        return moveX;
    }

    public int moveY() {
        return moveY;
    }

    public int growX() {
        return growX;
    }

    public int growY() {
        return growY;
    }
}
