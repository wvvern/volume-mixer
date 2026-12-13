package dev.volumemixer.modern.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MouseHandler.class)
public interface MouseHandlerInvoker {
    //? if >=26.3 {
    @Invoker("onMove")
    void volumemixer$onMove(long handle, double x, double y, double dx, double dy);
    //?} else {
    /*@Invoker("onMove")
    void volumemixer$onMove(long handle, double x, double y);
    *///?}

    //? if >=1.21.9 {
    @Invoker("onButton")
    void volumemixer$onButton(long handle, net.minecraft.client.input.MouseButtonInfo button, int action);
    //?} else {
    /*@Invoker("onPress")
    void volumemixer$onPress(long handle, int button, int action, int modifiers);
    *///?}
}
