package dev.empyrean.trial.finale;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

public record FinalePacket(int phase,int center,double x,double y,double z,int age) implements CustomPayload {
    public static final int STOP=0, RUN=1, FLIGHT=2, BATTLE=3, CUE=4, TRANSFORMATION=5,
        ESCAPE=6, DIVE=7, AFTERMATH=8, CAPTURE=9;
    public static final int CAPTURE_TICKS=224;
    public static final int CHANGE_TICK=(int)Math.round(2.7*CAPTURE_TICKS/8.2);

    public static double captureSeconds(double ticks) {
        return Math.clamp(ticks,0.0,CAPTURE_TICKS)*8.2/CAPTURE_TICKS;
    }
    public static final Id<FinalePacket> TYPE=new Id<>(Finale.id("scene"));
    public static final PacketCodec<RegistryByteBuf,FinalePacket> CODEC=PacketCodec.ofStatic((b,p)->{
        b.writeVarInt(p.phase); b.writeVarInt(p.center); b.writeDouble(p.x); b.writeDouble(p.y); b.writeDouble(p.z); b.writeVarInt(p.age);
    },b->new FinalePacket(b.readVarInt(),b.readVarInt(),b.readDouble(),b.readDouble(),b.readDouble(),b.readVarInt()));
    @Override public Id<FinalePacket> getId(){return TYPE;}
}
