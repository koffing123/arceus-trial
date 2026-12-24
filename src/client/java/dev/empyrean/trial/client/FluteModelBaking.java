package dev.empyrean.trial.client;

import dev.empyrean.trial.TrialMod;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.model.loading.v1.PreparableModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelModifier;

import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.BakedQuadFactory;
import net.minecraft.client.render.model.BasicBakedModel;
import net.minecraft.client.render.model.json.JsonUnbakedModel;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.slf4j.LoggerFactory;

final class FluteModelBaking {
    private static final Identifier ROTATIONS=TrialMod.id("model_data/flute_rotations.json");

    record ElementRotation(Vector3f pivot,Quaternionf quaternion) {}

    static void register() {
        PreparableModelLoadingPlugin.register((manager,executor)->CompletableFuture.supplyAsync(()->{
            try(var input=manager.getResourceOrThrow(ROTATIONS).getReader()){
                return readRotations(input);
            }catch(IOException|RuntimeException error){
                LoggerFactory.getLogger("EmpyreanTrial").error("Could not load the flute's edited rotations",error);
                return List.<ElementRotation>of();
            }
        },executor),(rotations,plugin)-> plugin.modifyModelAfterBake()
            .register((baked,context)->bakeFlute(baked,context,rotations)));
    }

    static List<ElementRotation> readRotations(Reader input) {
        var entries=JsonParser.parseReader(input).getAsJsonArray();
        var rotations=new ArrayList<ElementRotation>(entries.size());
        for(var entry:entries){
            var data=entry.getAsJsonObject();
            var point=data.getAsJsonArray("pivot");
            var q=data.getAsJsonArray("quaternion");
            rotations.add(new ElementRotation(new Vector3f(number(point,0),number(point,1),number(point,2)).div(16),
                new Quaternionf(number(q,0),number(q,1),number(q,2),number(q,3)).normalize()));
        }
        return List.copyOf(rotations);
    }

    private static float number(JsonArray set,int index) {
        return set.get(index).getAsFloat();
    }

    private static BakedModel bakeFlute(BakedModel baked,ModelModifier.AfterBake.Context context,
        List<ElementRotation> rotations) {
        var resource=context.resourceId();
        var top=context.topLevelId();
        boolean inventory=top!=null && top.variant().equals("inventory") &&
            (TrialMod.id("empyrean_flute").equals(top.id()) || TrialMod.id("creative_flute").equals(top.id()));
        if(!inventory && !TrialMod.id("item/empyrean_flute").equals(resource)
            && !TrialMod.id("item/creative_flute").equals(resource)
            && !TrialMod.id("item/empyrean_flute_playing").equals(resource))return baked;
        if(baked==null || !(context.sourceModel() instanceof JsonUnbakedModel source))return baked;
        var elements=source.getElements();
        if(elements.size()!=rotations.size())return baked;
        var quads=new ArrayList<BakedQuad>();
        var factory=new BakedQuadFactory();
        for(int i=0;i<elements.size();i++){
            var element=elements.get(i);
            var transform=rotations.get(i);
            for(var entry:element.faces.entrySet()){
                var face=entry.getValue();
                var sprite=context.textureGetter().apply(source.resolveSprite(face.textureId()));
                var quad=factory.bake(element.from,element.to,face,sprite,
                    entry.getKey(),context.settings(),null,element.shade);
                quads.add(rotateQuad(quad,transform));
            }
        }
        var faces=new EnumMap<Direction,List<BakedQuad>>(Direction.class);
        for(var direction:Direction.values())faces.put(direction,List.of());
        return new BasicBakedModel(List.copyOf(quads),faces,baked.useAmbientOcclusion(),baked.isSideLit(),baked.hasDepth(),
            baked.getParticleSprite(),baked.getTransformation(),baked.getOverrides());
    }

    static BakedQuad rotateQuad(BakedQuad quad,ElementRotation transform) {
        var q=transform.quaternion();
        if(q.x==0 && q.y==0 && q.z==0)return quad;
        int[] data=quad.getVertexData().clone();
        int stride=data.length/4;
        var point=new Vector3f();
        for(int vertex=0;vertex<4;vertex++){
            int start=stride*vertex;
            point.set(Float.intBitsToFloat(data[start]),Float.intBitsToFloat(data[start+1]),
                Float.intBitsToFloat(data[start+2])).sub(transform.pivot());
            q.transform(point).add(transform.pivot());
            data[start]=Float.floatToRawIntBits(point.x);
            data[start+1]=Float.floatToRawIntBits(point.y);
            data[start+2]=Float.floatToRawIntBits(point.z);
        }
        return new BakedQuad(data,quad.getColorIndex(),BakedQuadFactory.decodeDirection(data),quad.getSprite(),quad.hasShade());
    }
}
