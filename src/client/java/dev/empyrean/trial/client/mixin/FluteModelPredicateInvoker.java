package dev.empyrean.trial.client.mixin;

import net.minecraft.client.item.ClampedModelPredicateProvider;
import net.minecraft.client.item.ModelPredicateProviderRegistry;
import net.minecraft.item.Item;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ModelPredicateProviderRegistry.class)
public interface FluteModelPredicateInvoker {
    @Invoker(value="register")
    static void empyreanRegister(Item item,Identifier key,ClampedModelPredicateProvider predicate) {
        throw new AssertionError();
    }
}
