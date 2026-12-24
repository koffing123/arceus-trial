package dev.empyrean.trial;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;

public final class FluteSong {
    private FluteSong(){}
    public static final int KEYS=24;

    private static final int[] CALL={13,0,3,0,13,2,15,12};
    public static int length(){return CALL.length;}
    public static int at(int i){return CALL[i];}
    public static int advance(int position,int key){
        if(key<0 || key>=KEYS || position<0 || position>=CALL.length)return 0;
        if(CALL[position]==key)return position+1;
        for(int n=position;n>0;n--){
            if(CALL[n-1]!=key)continue;
            int i=0;
            while(i<n-1 && CALL[i]==CALL[position-n+1+i])i++;
            if(i==n-1)return n;
        }
        return 0;
    }

    public record Open(int token,boolean dismiss,boolean reading) implements CustomPayload {
        public static final Id<Open> ID=new Id<>(TrialMod.id("flute_open"));
        static final PacketCodec<RegistryByteBuf,Open> CODEC=PacketCodec.ofStatic(
            (b,p)->{b.writeInt(p.token);b.writeBoolean(p.dismiss);b.writeBoolean(p.reading);},
            b->new Open(b.readInt(),b.readBoolean(),b.readBoolean()));
        public Id<Open> getId(){return ID;}
    }
    public record Key(int token,int note) implements CustomPayload {
        public static final Id<Key> ID=new Id<>(TrialMod.id("flute_note"));
        static final PacketCodec<RegistryByteBuf,Key> CODEC=PacketCodec.ofStatic(
            (b,p)->{b.writeInt(p.token);b.writeByte(p.note);}, b->new Key(b.readInt(),b.readByte()));
        public Id<Key> getId(){return ID;}
    }
    private static final class Performance {
        final ServerWorld world;
        final Hand hand;
        final ItemStack flute;
        final int token;
        final boolean encore;
        int position,finish,expires;
        Performance(ServerPlayerEntity player,Hand hand){
            this.hand=hand;
            flute=player.getStackInHand(hand);
            world=player.getServerWorld();
            token=player.getRandom().nextInt();
            encore=player.isSneaking();
            expires=player.getServer().getTicks()+6000;
        }
        boolean valid(ServerPlayerEntity p,int now){
            return p!=null && p.isAlive() && !p.isSpectator() && world==p.getServerWorld() &&
                p.getStackInHand(hand)==flute && TrialMod.isFlute(flute) && now<expires;
        }
    }
    private static final Map<UUID,Performance> playing=new HashMap<>();

    static void left(ServerPlayerEntity player){
        playing.remove(player.getUuid());
    }

    static boolean open(ServerPlayerEntity player,Hand hand,boolean reading){
        if(!ServerPlayNetworking.canSend(player,Open.ID))return false;
        if(reading){
            ServerPlayNetworking.send(player,new Open(0,false,true));
            return true;
        }
        if(!Trials.canPlayFlute(player) || player.isSpectator())return false;
        var previous=playing.get(player.getUuid());
        if(previous!=null && previous.finish!=0)return false;
        var session=new Performance(player,hand);
        playing.put(player.getUuid(),session);
        ServerPlayNetworking.send(player,new Open(session.token,false,false));
        return true;
    }

    static void register(){
        PayloadTypeRegistry.playS2C().register(Open.ID,Open.CODEC);
        PayloadTypeRegistry.playC2S().register(Key.ID,Key.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Key.ID,(key,ctx)->{
            var p=ctx.player();
            var s=playing.get(p.getUuid());
            int now=p.getServer().getTicks();
            if(s==null || key.token!=s.token || s.finish!=0 || !s.valid(p,now))return;
            if(key.note==-1){playing.remove(p.getUuid());return;}
            if(key.note<0 || key.note>=KEYS)return;
            s.position=advance(s.position,key.note);
            s.expires=now+6000;
            if(s.position==CALL.length){
                ServerPlayNetworking.send(p,new Open(s.token,true,false));
                if(!Trials.startFlute(p)){playing.remove(p.getUuid());return;}
                s.finish=now+18;
            }
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server->playing.clear());
        ServerTickEvents.END_SERVER_TICK.register(server->{
            if(playing.isEmpty())return;
            int now=server.getTicks();
            var it=playing.entrySet().iterator();
            while(it.hasNext()){
                var pair=it.next();
                var p=server.getPlayerManager().getPlayer(pair.getKey());
                var s=pair.getValue();
                if(!s.valid(p,now)){
                    it.remove();
                    if(p!=null && s.finish==0 && ServerPlayNetworking.canSend(p,Open.ID))
                        ServerPlayNetworking.send(p,new Open(s.token,true,false));
                    continue;
                }
                if(s.finish==0 || now<s.finish)continue;
                it.remove();
                Trials.finishFlute(p,s.hand,s.flute,s.encore);
                p.getItemCooldownManager().set(TrialMod.fluteItem(),12);
            }
        });
    }
}
