package dev.empyrean.trial.compat.fabric.api.client.model.loading.v1;

import java.util.function.Function;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.ModelBakeSettings;
import net.minecraft.client.render.model.UnbakedModel;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.ModelIdentifier;
import net.minecraft.client.util.SpriteIdentifier;
import net.minecraft.util.Identifier;

public final class ModelModifier {
    public interface AfterBake {
        BakedModel modifyModelAfterBake(BakedModel model, Context context);

        record Context(Identifier resourceId, ModelIdentifier topLevelId, UnbakedModel sourceModel,
                       Function<SpriteIdentifier, Sprite> textureGetter, ModelBakeSettings settings) {}
    }
}
