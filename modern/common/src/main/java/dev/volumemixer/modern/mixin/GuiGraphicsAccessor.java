package dev.volumemixer.modern.mixin;

//? if >=1.21.6 {
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

//? if >=26.1 {
@Mixin(net.minecraft.client.gui.GuiGraphicsExtractor.class)
public interface GuiGraphicsAccessor {
    @Accessor("guiRenderState")
    net.minecraft.client.renderer.state.gui.GuiRenderState volumemixer$guiRenderState();
}
//?} else {
/*@Mixin(net.minecraft.client.gui.GuiGraphics.class)
public interface GuiGraphicsAccessor {
    @Accessor("guiRenderState")
    net.minecraft.client.gui.render.state.GuiRenderState volumemixer$guiRenderState();
}
*///?}
//?}
