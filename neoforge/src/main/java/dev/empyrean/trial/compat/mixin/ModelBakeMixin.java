package dev.empyrean.trial.compat.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.empyrean.trial.compat.fabric.api.client.model.loading.v1.ModelModifier;
import dev.empyrean.trial.compat.fabric.api.client.model.loading.v1.PreparableModelLoadingPlugin;
import java.util.function.Function;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.ModelBakeSettings;
import net.minecraft.client.render.model.UnbakedModel;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.SpriteIdentifier;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Mixin(targets = "net.minecraft.client.render.model.ModelLoader$BakerImpl")
abstract class ModelBakeMixin {
    @WrapOperation(method = "bake(Lnet/minecraft/util/Identifier;Lnet/minecraft/client/render/model/ModelBakeSettings;Ljava/util/function/Function;)Lnet/minecraft/client/render/model/BakedModel;",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/model/ModelLoader$BakerImpl;bakeUncached(Lnet/minecraft/client/render/model/UnbakedModel;Lnet/minecraft/client/render/model/ModelBakeSettings;Ljava/util/function/Function;)Lnet/minecraft/client/render/model/BakedModel;"))
    private BakedModel empyrean$afterBake(@Coerce Object baker, UnbakedModel source, ModelBakeSettings settings,
            Function<SpriteIdentifier, Sprite> textures, Operation<BakedModel> bake, Identifier id) {
        return PreparableModelLoadingPlugin.Current.apply(bake.call(baker, source, settings, textures),
            new ModelModifier.AfterBake.Context(id, null, source, textures, settings));
    }
}
