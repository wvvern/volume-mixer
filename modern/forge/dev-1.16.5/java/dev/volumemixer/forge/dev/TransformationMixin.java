package dev.volumemixer.forge.dev;

import com.mojang.math.Transformation;
import net.minecraftforge.client.extensions.IForgeTransformationMatrix;
import org.spongepowered.asm.mixin.Mixin;

// Forge 1.16.5 dev harness workaround: Loom retains SRG names for methods moved to IForgeTransformationMatrix.
@Mixin(Transformation.class)
public abstract class TransformationMixin implements IForgeTransformationMatrix {
    public Transformation func_227987_b_() {
        return inverse();
    }

    public Transformation func_227985_a_(Transformation other) {
        return compose(other);
    }
}
