package dev.empyrean.trial.client;

import com.google.gson.Gson;
import dev.empyrean.trial.TrialMod;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.model.loading.v1.PreparableModelLoadingPlugin;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.BasicBakedModel;
import net.minecraft.client.texture.Sprite;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import org.joml.Matrix4f;
import org.joml.Vector3f;

final class PlushModelBaking {
    private static final Identifier DATA = TrialMod.id("model_data/arceus_plush.json");
    private static final Identifier PLUSH = TrialMod.id("arceus_plush");
    private static final Identifier BLOCK = TrialMod.id("block/arceus_plush");
    private static final Identifier ITEM = TrialMod.id("item/arceus_plush");

    static void register() {
        PreparableModelLoadingPlugin.register((manager, executor) ->
            CompletableFuture.supplyAsync(() -> {
                try (var reader = manager.getResourceOrThrow(DATA).getReader()) {
                    return new Gson().fromJson(reader, float[][][].class);
                } catch (IOException error) {
                    throw new UncheckedIOException(error);
                }
            }, executor), (mesh, plugin) -> plugin.modifyModelAfterBake().register((model, context) -> {
                var top = context.topLevelId();
                var id = context.resourceId();
                boolean plush = top != null && PLUSH.equals(top.id());
                if (model == null || !(plush || BLOCK.equals(id) || ITEM.equals(id))) return model;
                if (model instanceof PlushModel) return model;
                return new PlushModel(model, mesh, context.settings().getRotation().getMatrix());
            }));
    }

    private static final class PlushModel extends BasicBakedModel {
        PlushModel(BakedModel source, float[][][] mesh, Matrix4f rotation) {
            super(bake(mesh, rotation, source.getParticleSprite()), sides(), false, true, true,
                source.getParticleSprite(), source.getTransformation(), source.getOverrides());
        }
    }

    private static EnumMap<Direction, List<BakedQuad>> sides() {
        var sides = new EnumMap<Direction, List<BakedQuad>>(Direction.class);
        for (Direction side : Direction.values()) sides.put(side, List.of());
        return sides;
    }

    static List<BakedQuad> bake(float[][][] mesh, Matrix4f rotation, Sprite sprite) {
        var out = new ArrayList<BakedQuad>(mesh.length);
        var p = new Vector3f();
        var a = new Vector3f();
        var b = new Vector3f();
        for (var face : mesh) {
            int[] data = new int[32];
            for (int i = 0; i < face.length; ++i) {
                float[] v = face[i];
                p.set(v[0], v[1], v[2]).div(16f).sub(.5f, .5f, .5f);
                rotation.transformPosition(p).add(.5f, .5f, .5f);
                if (i == 0) a.set(p);
                if (i == 1) b.set(p).sub(a);
                if (i == 2) b.cross(p.x - a.x, p.y - a.y, p.z - a.z).normalize();
                int off = i * 8;
                data[off] = Float.floatToRawIntBits(p.x);
                data[off+1] = Float.floatToRawIntBits(p.y);
                data[off+2] = Float.floatToRawIntBits(p.z);
                data[off+3] = -1;
                data[off+4] = Float.floatToRawIntBits(sprite.getFrameU(v[3] / 256f));
                data[off+5] = Float.floatToRawIntBits(sprite.getFrameV(v[4] / 256f));
            }
            if (face.length == 3) System.arraycopy(data, 16, data, 24, 8);
            int normal = component(b.x) | component(b.y) << 8 | component(b.z) << 16;
            for (int i = 7; i < 32; i += 8) data[i] = normal;
            out.add(new BakedQuad(data, -1, Direction.getFacing(b.x, b.y, b.z), sprite, true));
        }
        return List.copyOf(out);
    }

    private static int component(float n) {
        return Math.round(n * 127) & 255;
    }
}
