package dev.empyrean.trial;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

public final class TrialPackets {
    private TrialPackets() {}
    public record Scene(int phase, int page, int serial, String text, String voice, int focus, boolean light, boolean gospelNight) implements CustomPayload {
        public Scene(int phase,int page,int serial,String text,String voice,int focus,boolean light) {
            this(phase,page,serial,text,voice,focus,light,false);
        }
        public static final Id<Scene> ID=new Id<>(TrialMod.id("scene"));
        static final PacketCodec<RegistryByteBuf,Scene> CODEC=PacketCodec.ofStatic((buf,s)->{
            buf.writeVarInt(s.phase);buf.writeVarInt(s.page);buf.writeVarInt(s.serial);
            buf.writeString(s.text);buf.writeString(s.voice);buf.writeVarInt(s.focus);buf.writeBoolean(s.light);buf.writeBoolean(s.gospelNight);
        }, buf->new Scene(buf.readVarInt(),buf.readVarInt(),buf.readVarInt(),buf.readString(2048),buf.readString(40),buf.readVarInt(),buf.readBoolean(),buf.readBoolean()));
        @Override public Id<Scene> getId(){return ID;}
    }

    public record Line(String speaker, String text) implements CustomPayload {
        public static final Id<Line> ID=new Id<>(TrialMod.id("story_line"));
        static final PacketCodec<RegistryByteBuf,Line> CODEC=PacketCodec.ofStatic(
            (buf,s)->{buf.writeString(s.speaker);buf.writeString(s.text);},buf->new Line(buf.readString(24),buf.readString(1024)));
        @Override public Id<Line> getId(){return ID;}
    }

    public record Tip(String icon, net.minecraft.text.Text text, boolean urgent) implements CustomPayload {
        public static final Id<Tip> ID=new Id<>(TrialMod.id("tip"));
        static final PacketCodec<RegistryByteBuf,Tip> CODEC=PacketCodec.ofStatic((buf,s)->{
            buf.writeString(s.icon);net.minecraft.text.TextCodecs.REGISTRY_PACKET_CODEC.encode(buf,s.text);buf.writeBoolean(s.urgent);
        },buf->new Tip(buf.readString(16),net.minecraft.text.TextCodecs.REGISTRY_PACKET_CODEC.decode(buf),buf.readBoolean()));
        @Override public Id<Tip> getId(){return ID;}
    }

    public record Abilities(java.util.UUID battle, java.util.List<Chip> chips) implements CustomPayload {
        public record Chip(String id, int count, String detail) {}
        public static final Id<Abilities> ID=new Id<>(TrialMod.id("abilities"));
        static final PacketCodec<RegistryByteBuf,Abilities> CODEC=PacketCodec.ofStatic((buf,s)->{
            buf.writeUuid(s.battle);
            buf.writeCollection(s.chips,(b,c)->{b.writeString(c.id);b.writeVarInt(c.count+1);b.writeString(c.detail);});
        },buf->new Abilities(buf.readUuid(),buf.readList(b->new Chip(b.readString(16),b.readVarInt()-1,b.readString(24)))));
        @Override public Id<Abilities> getId(){return ID;}
    }

    public record Voice(String key) implements CustomPayload {
        public static final Id<Voice> ID=new Id<>(TrialMod.id("voice"));
        static final PacketCodec<RegistryByteBuf,Voice> CODEC=PacketCodec.ofStatic(
            (buf,s)->buf.writeString(s.key),buf->new Voice(buf.readString(40)));
        @Override public Id<Voice> getId(){return ID;}
    }

    public record Veil(double x, double y, double z, int kind, int entityId) implements CustomPayload {
        public static final int CLEAR=0, TIDE=1, FAINT=2, MERGE=3, GOSPEL_REVEAL=4;
        public static final Id<Veil> ID=new Id<>(TrialMod.id("transformation_veil"));
        static final PacketCodec<RegistryByteBuf,Veil> CODEC=PacketCodec.ofStatic((buf,s)->{
            buf.writeDouble(s.x);buf.writeDouble(s.y);buf.writeDouble(s.z);buf.writeVarInt(s.kind);buf.writeVarInt(s.entityId);
        }, buf->new Veil(buf.readDouble(),buf.readDouble(),buf.readDouble(),buf.readVarInt(),buf.readVarInt()));
        @Override public Id<Veil> getId(){return ID;}
    }

    public record Field(int kind,double x,double y,double z) implements CustomPayload {
        public static final int NORMAL=0, FIRE=1, WATER=2, GRASS=5;
        public static final Id<Field> ID=new Id<>(TrialMod.id("plate_field"));
        static final PacketCodec<RegistryByteBuf,Field> CODEC=PacketCodec.ofStatic((buf,s)->{
            buf.writeVarInt(s.kind);buf.writeDouble(s.x);buf.writeDouble(s.y);buf.writeDouble(s.z);
        }, buf->new Field(buf.readVarInt(),buf.readDouble(),buf.readDouble(),buf.readDouble()));
        @Override public Id<Field> getId(){return ID;}
    }

    public record PlateCue(int move, double x, double floor, double z, double targetX, double targetZ, double blockPerUnit) implements CustomPayload {
        public static final Id<PlateCue> ID=new Id<>(TrialMod.id("plate_cue"));
        static final PacketCodec<RegistryByteBuf,PlateCue> CODEC=PacketCodec.ofStatic((buf,s)->{
            buf.writeVarInt(s.move);buf.writeDouble(s.x);buf.writeDouble(s.floor);buf.writeDouble(s.z);
            buf.writeDouble(s.targetX);buf.writeDouble(s.targetZ);buf.writeDouble(s.blockPerUnit);
        },buf->new PlateCue(buf.readVarInt(),buf.readDouble(),buf.readDouble(),buf.readDouble(),
            buf.readDouble(),buf.readDouble(),buf.readDouble()));
        @Override public Id<PlateCue> getId(){return ID;}
    }

    public record Impact(int kind,double x,double y,double z,double targetX,double targetY,double targetZ,
                         boolean missed) implements CustomPayload {
        public static final Id<Impact> ID=new Id<>(TrialMod.id("arena_impact"));
        static final PacketCodec<RegistryByteBuf,Impact> CODEC=PacketCodec.ofStatic((buf,p)->{
            buf.writeVarInt(p.kind);
            buf.writeDouble(p.x);buf.writeDouble(p.y);buf.writeDouble(p.z);
            buf.writeDouble(p.targetX);buf.writeDouble(p.targetY);buf.writeDouble(p.targetZ);
            buf.writeBoolean(p.missed);
        },buf->new Impact(buf.readVarInt(),buf.readDouble(),buf.readDouble(),buf.readDouble(),
            buf.readDouble(),buf.readDouble(),buf.readDouble(),buf.readBoolean()));
        @Override public Id<Impact> getId(){return ID;}
    }

    public record Counter(int boss, int user, int kind, String detail, boolean violet) implements CustomPayload {
        public static final Id<Counter> ID=new Id<>(TrialMod.id("cheese_counter"));
        static final PacketCodec<RegistryByteBuf,Counter> CODEC=PacketCodec.ofStatic((buf,c)->{
            buf.writeVarInt(c.boss);buf.writeVarInt(c.user);buf.writeVarInt(c.kind);buf.writeString(c.detail);buf.writeBoolean(c.violet);
        },buf->new Counter(buf.readVarInt(),buf.readVarInt(),buf.readVarInt(),buf.readString(24),buf.readBoolean()));
        @Override public Id<Counter> getId(){return ID;}
    }

    public record Advance(int serial) implements CustomPayload {
        public static final Id<Advance> ID=new Id<>(TrialMod.id("advance"));
        static final PacketCodec<RegistryByteBuf,Advance> CODEC=PacketCodec.ofStatic(
            (buf,s)->buf.writeVarInt(s.serial), buf->new Advance(buf.readVarInt()));
        @Override public Id<Advance> getId(){return ID;}
    }

    public record Intro(int state, int age, double lane, int boss, int scene, double ledge) implements CustomPayload {
        public static final int START=0, STOP=1;
        public Intro(int state, int age, double lane, int boss) { this(state, age, lane, boss, 0, 0); }
        public static final Id<Intro> ID=new Id<>(TrialMod.id("arena_intro"));
        static final PacketCodec<RegistryByteBuf,Intro> CODEC=PacketCodec.ofStatic((buf,s)->{
            buf.writeVarInt(s.state);buf.writeVarInt(s.age);buf.writeDouble(s.lane);buf.writeVarInt(s.boss);
            buf.writeVarInt(s.scene);buf.writeDouble(s.ledge);
        },buf->new Intro(buf.readVarInt(),buf.readVarInt(),buf.readDouble(),buf.readVarInt(),buf.readVarInt(),buf.readDouble()));
        @Override public Id<Intro> getId(){return ID;}
    }

    public record IntroSkip(int age) implements CustomPayload {
        public static final Id<IntroSkip> ID=new Id<>(TrialMod.id("arena_intro_skip"));
        static final PacketCodec<RegistryByteBuf,IntroSkip> CODEC=PacketCodec.ofStatic(
            (buf,s)->buf.writeVarInt(s.age),buf->new IntroSkip(buf.readVarInt()));
        @Override public Id<IntroSkip> getId(){return ID;}
    }
}
