package dev.empyrean.trial.compat.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.empyrean.trial.compat.fabric.api.client.model.loading.v1.ModelModifier;
import dev.empyrean.trial.compat.fabric.api.client.model.loading.v1.PreparableModelLoadingPlugin;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.Baker;
import net.minecraft.client.render.model.ModelBakeSettings;
import net.minecraft.client.render.model.ModelLoader;
import net.minecraft.client.render.model.UnbakedModel;
import net.minecraft.client.util.ModelIdentifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelLoader.class)
abstract class ModelLoaderMixin {
    @Inject(method = "bake", at = @At("HEAD"))
    private void empyrean$begin(ModelLoader.SpriteGetter sprites, CallbackInfo ci) { PreparableModelLoadingPlugin.Current.begin(); }

    @WrapOperation(method = "method_61072", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/render/model/ModelLoader$BakerImpl;bake(Lnet/minecraft/client/render/model/UnbakedModel;Lnet/minecraft/client/render/model/ModelBakeSettings;)Lnet/minecraft/client/render/model/BakedModel;"))
    private BakedModel empyrean$afterTopLevelBake(@Coerce Baker baker, UnbakedModel source, ModelBakeSettings settings,
            Operation<BakedModel> bake, ModelLoader.SpriteGetter sprites, ModelIdentifier id) {
        return PreparableModelLoadingPlugin.Current.apply(bake.call(baker, source, settings),
            new ModelModifier.AfterBake.Context(null, id, source, baker.getModelTextureGetter(), settings));
    }
}
