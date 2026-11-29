package dev.overgrown.apoli.gui;

public record GuiBox(int x, int y, GuiAnchor anchor, int width, int height, int guiScaleLock) {

    public GuiBox sized(int width, int height) {
        return new GuiBox(x, y, anchor, width, height, guiScaleLock);
    }

    public int anchorX(int boxWidth) {
        return anchor.x(boxWidth);
    }

    public int anchorY(int boxHeight) {
        return anchor.y(boxHeight);
    }

    public int left(int boxWidth) {
        return anchor.x(boxWidth) - anchor.x(width) + x;
    }

    public int top(int boxHeight) {
        return anchor.y(boxHeight) - anchor.y(height) + y;
    }

    public int offsetX() {
        return x - anchor.x(width);
    }

    public int offsetY() {
        return y - anchor.y(height);
    }
}
