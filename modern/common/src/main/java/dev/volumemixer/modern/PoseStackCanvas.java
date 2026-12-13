package dev.volumemixer.modern;

//? if <1.20 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;

final class PoseStackCanvas extends FontCanvas {
    private final PoseStack pose;

    PoseStackCanvas(PoseStack pose, Font font, int width, int height) {
        super(font, width, height);
        this.pose = pose;
    }

    @Override public void fill(int x0, int y0, int x1, int y1, int argb) { GuiComponent.fill(pose, x0, y0, x1, y1, argb); }
    @Override public void text(String text, int x, int y, int argb) { font.draw(pose, text, x, y, argb); }
}
*///?}
