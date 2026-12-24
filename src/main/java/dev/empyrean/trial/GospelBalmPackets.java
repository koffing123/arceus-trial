package dev.empyrean.trial;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

public final class GospelBalmPackets {
    public static final int PRESS=0, RELEASE=1, CANCEL=2;
    public static final int WARNING=0, LOCK=1, BEAM=2, SKY=3, WAVE=4, BALM=5, HIT=6;
    public static final int BEAM_WARNING=8, SKY_WARNING=9, INSCRIPTION=10, RETURN_LIGHT=11;
    public static final float SKY_HALF_HEIGHT=8.5f;

    public static final int STAIR_SEAL_ID=30_000;
    public static final int MAX_BOXES=40;

    public record Box(int id,int material,double x,double y,double z,float hx,float hy,float hz,float alpha) {
        void write(RegistryByteBuf buf) {
            buf.writeVarInt(id);
            buf.writeByte(material);
            buf.writeDouble(x);
            buf.writeDouble(y);
            buf.writeDouble(z);
            buf.writeFloat(hx);
            buf.writeFloat(hy);
            buf.writeFloat(hz);
            buf.writeFloat(alpha);
        }

        static Box read(RegistryByteBuf buf) {
            return new Box(buf.readVarInt(),buf.readUnsignedByte(),buf.readDouble(),buf.readDouble(),buf.readDouble(),
                buf.readFloat(),buf.readFloat(),buf.readFloat(),buf.readFloat());
        }
    }

    public record Frame(int run,int ward,int flash,int state,int gifts,List<Box> boxes) implements CustomPayload {
        public static final int RECOVERING=0, ACTIVE=1, COMPLETE=2;
        public boolean enabled(){return state==ACTIVE;}

        public static final Id<Frame> ID=new Id<>(TrialMod.id("balm_frame"));
        static final PacketCodec<RegistryByteBuf,Frame> CODEC=PacketCodec.ofStatic((buf,p)->{
            buf.writeVarInt(p.run);
            buf.writeByte(p.ward);
            buf.writeByte(p.flash);
            buf.writeByte(p.state);
            buf.writeByte(p.gifts);
            buf.writeByte(p.boxes.size());
            for(var box:p.boxes)box.write(buf);
        },buf->{
            int run=buf.readVarInt(),ward=buf.readUnsignedByte(),flash=buf.readUnsignedByte();
            int state=buf.readUnsignedByte();
            int gifts=buf.readUnsignedByte(),size=buf.readUnsignedByte();
            if(size>MAX_BOXES)throw new IllegalArgumentException("Too many Gospel arena boxes");
            var boxes=new ArrayList<Box>(size);
            for(int i=0;i<size;i++)boxes.add(Box.read(buf));
            return new Frame(run,ward,flash,state,gifts,List.copyOf(boxes));
        });

        @Override public Id<Frame> getId(){return ID;}
    }

    public record Input(int run,int mode) implements CustomPayload {
        public static final Id<Input> ID=new Id<>(TrialMod.id("balm_input"));
        static final PacketCodec<RegistryByteBuf,Input> CODEC=PacketCodec.ofStatic(
            (buf,p)->{buf.writeVarInt(p.run);buf.writeByte(p.mode);},
            buf->new Input(buf.readVarInt(),buf.readUnsignedByte()));

        @Override public Id<Input> getId(){return ID;}
    }

    private GospelBalmPackets() {}
}
