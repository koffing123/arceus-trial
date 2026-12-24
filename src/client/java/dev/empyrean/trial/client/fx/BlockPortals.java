package dev.empyrean.trial.client.fx;

import dev.empyrean.trial.client.fx.BlockBox.Skin;
import java.util.ArrayList;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3d;

public final class BlockPortals {
    private BlockPortals() {}

    public record Palette(int frame, int gem, int rim, int mid, int core, int deep, int ground, int groundInner) {}
    public static final Palette GOSPEL = new Palette(0xffffff, 0x56bb6e, 0xfff690, 0xe0bc57, 0x45ad54, 0x3d9f43, 0xf8e366, 0xe0bc57);
    public static final Palette DIALGA = new Palette(0xd3d7de, 0x9ed7f7, 0x9ed7f7, 0x4d8ec6, 0x3766b0, 0x2f52aa, 0x9ed7f7, 0x4d8ec6);
    public static final Palette PALKIA = new Palette(0xf2d3f2, 0xe2c0e3, 0xf2d3f2, 0xe2c0e3, 0xce6bd6, 0xa754ff, 0xf2d3f2, 0xce6bd6);
    public static final Palette GIRATINA = new Palette(0xffffff, 0xff4065, 0xff4065, 0xec103b, 0xb10530, 0x414153, 0xff4065, 0xd10c3d);

    public static final Palette GATE = new Palette(0xffebb0, 0x9ed7f7, 0xe5ddff, 0x9677dc,
        0x503987, 0x25194b, 0x9ed7f7, 0xffebb0);

    static final int SHADE = 0xadb0bc, WHITE = 0xffffff;

    static final Skin FRAME = Skin.volume("empyrean_trial", "effect/blocky/frame_gold");
    public static final Skin TILE = Skin.volume("empyrean_trial", "effect/blocky/tile");

    static final Skin DISC = Skin.volume("empyrean_trial", "effect/blocky/disc");
    private static final Identifier GLOW = Identifier.of("empyrean_finale", "textures/vfx/glow.png");
    private static final Vector3d UP = new Vector3d(0, 1, 0);

    private record Live(ClientWorld world, long start, double life, Vector3d centre, Vector3d normal,
                        double size, Palette palette, double floor) {}
    private static final ArrayList<Live> LIVE = new ArrayList<>();
    private static boolean registered;

    public static void register() {
        if (registered) return;
        registered = true;
        WorldRenderEvents.AFTER_ENTITIES.register(BlockPortals::render);
    }

    public static void invocation(Vec3d at) {
        spawn(at, new Vector3d(-1.4, 0, -4.4).normalize(), 4.25, 2.48, GOSPEL);
    }

    public static void legendarium(Vec3d at, Vec3d facing) {
        var n = new Vector3d(facing.x, 0, facing.z);
        if (n.lengthSquared() < 1e-4) n.set(0, 0, 1);
        spawn(at, n.normalize(), 2.65, 1.64, GOSPEL);
    }

    private static void spawn(Vec3d at, Vector3d normal, double size, double life, Palette palette) {
        var client = MinecraftClient.getInstance();
        var world = client.world;
        if (world == null) return;
        double floor = floorBelow(world, at, 8);
        if (LIVE.size() >= 12) LIVE.removeFirst();

        double y = Double.isNaN(floor) ? at.y : Math.max(at.y, floor + size * .6);
        LIVE.add(new Live(world, world.getTime(), life, new Vector3d(at.x, y, at.z), normal, size, palette, floor));
    }

    private static double floorBelow(ClientWorld world, Vec3d at, int depth) {
        var pos = BlockPos.ofFloored(at);
        for (int k = 0; k <= depth; k++) {
            var p = pos.down(k);
            var shape = world.getBlockState(p).getCollisionShape(world, p);
            if (!shape.isEmpty()) return p.getY() + shape.getMax(net.minecraft.util.math.Direction.Axis.Y);
        }
        return Double.NaN;
    }

    private static void render(WorldRenderContext ctx) {
        if (LIVE.isEmpty() || ctx.matrixStack() == null || ctx.consumers() == null) return;
        float delta = ctx.tickCounter().getTickDelta(false);
        var cam = ctx.camera().getPos();
        var camera = new Vector3d(cam.x, cam.y, cam.z);
        var matrix = ctx.matrixStack().peek().getPositionMatrix();
        LIVE.removeIf(l -> l.world != ctx.world() || (ctx.world().getTime() - l.start) / 20d > l.life + .1);
        for (var l : LIVE) {
            double age = (ctx.world().getTime() + delta - l.start) / 20d;
            double open = openness(age, l.life);
            if (open <= .01) continue;
            portal(ctx, matrix, camera, l.centre, l.normal, l.size, open, age, l.palette);
            if (!Double.isNaN(l.floor) && l.centre.y - l.floor < l.size * 1.6)
                ground(ctx, matrix, camera, new Vector3d(l.centre.x, l.floor, l.centre.z), l.size * .62,
                    age, open, l.palette);
        }
    }

    public static double openness(double age, double life) {
        if (age < 0) return 0;
        double in = Math.min(1, age / .35), close = Math.min(1, Math.max(0, (life - age) / .4));
        double back = 1 + 2.2 * Math.pow(in - 1, 3) + 1.2 * Math.pow(in - 1, 2);
        return Math.max(0, back) * smooth(close);
    }

    private static double smooth(double x) { x = Math.max(0, Math.min(1, x)); return x * x * (3 - 2 * x); }

    public static void portal(WorldRenderContext ctx, Matrix4f m, Vector3d cam, Vector3d c, Vector3d n,
                              double size, double open, double age, Palette p) {
        var cs = ctx.consumers();
        Vector3d right = new Vector3d(n).cross(UP);
        if (right.lengthSquared() < 1e-6) right.set(1, 0, 0);
        right.normalize();
        Vector3d up = new Vector3d(right).cross(n).normalize();
        if (up.y < 0) { up.negate(); right.negate(); }
        double rx = size * .44 * open, ry = size * .52 * open;
        double fade = Math.min(1, open * 1.4);

        int[] ramp = {mix(p.rim(), WHITE, .45), p.rim(), mix(p.rim(), p.mid(), .5), p.mid(),
            mix(p.mid(), p.core(), .5), mix(p.core(),0x27204d,.38), mix(p.deep(),0x151532,.70)};
        int layers = 5;

        double breathe = 1 + .03 * Math.sin(age * 3.1);
        double rowH = 2 * ry * .95 * breathe / 17;
        for (int layer = 0; layer < layers; layer++) {
            double s0 = .95 - layer * .16;
            int rows = (int)Math.round(s0 / .95 * 17);
            if (rows % 2 == 0) rows++;
            double kx = rx * s0 * breathe, ky = rows * rowH / 2;
            double tone = 1 + layer * 1.1;
            for (int r = 0; r < rows; r++) {
                double off = (r - (rows - 1) / 2.0) * rowH;
                double yn = off / ky;
                double half = kx * Math.sqrt(Math.max(0, 1 - yn * yn));
                half = Math.max(rowH * .5, Math.round(half / (rowH * .5)) * rowH * .5);
                Vector3d at = new Vector3d(c).fma(off, up);

                int tint = sample(ramp, tone - .55 * yn);
                BlockBox.draw(cs, m, cam, DISC, at, right, up, n, half * 2, rowH, .04 + .025 * layer,
                    tint, fade * (.7 + .06 * layer));
            }
        }

        double side=Math.copySign(1,new Vector3d(cam).sub(c).dot(n));
        for(int arm=0;arm<2;arm++) {
            for(int i=0;i<14;i++) {
                double u=(i+.5)/14, a=arm*Math.PI+u*3.6-age*1.5;
                double r=.85-.66*u, cs0=Math.cos(a),sn=Math.sin(a);
                Vector3d at=new Vector3d(c).fma(cs0*rx*r,right).fma(sn*ry*r,up).fma(side*.095,n);
                Vector3d tangent=new Vector3d(right).mul(rx*(-.66*cs0-3.6*r*sn))
                    .fma(ry*(-.66*sn+3.6*r*cs0),up);
                double length=tangent.length()/13;
                tangent.normalize();
                double w=ry*.09*Math.sin(Math.PI*u);
                BlockBox.draw(cs,m,cam,TILE,at,tangent,new Vector3d(tangent).cross(n),n,
                    length,w,.023,mix(p.rim(),WHITE,u*.83),fade);
            }
        }
        frame(ctx,m,cam,c,n,right,up,rx,ry,age*.35,fade,p);
    }

    public static void frame(WorldRenderContext ctx,Matrix4f m,Vector3d cam,Vector3d c,Vector3d n,
                             Vector3d right,Vector3d up,double rx,double ry,double spin,double fade,Palette p) {
        var cs=ctx.consumers();
        double unit=Math.min(rx,ry);
        if(unit<.012 || fade<.012)return;
        final int count=32;
        double half=Math.PI/count;
        var at=new Vector3d();
        var tangent=new Vector3d();
        var normal=new Vector3d();

        for(int i=0;i<count;i++){
            double a=spin+half*(2*i+1), x=Math.cos(a),y=Math.sin(a);
            tangent.set(right).mul(-rx*y).fma(ry*x,up);
            double span=2*Math.sin(half)*tangent.length();
            tangent.normalize();
            normal.set(right).mul(x/rx).fma(y/ry,up).normalize();
            at.set(c).fma(rx*x*Math.cos(half),right).fma(ry*y*Math.cos(half),up);
            double lit=.5+.5*normal.y;
            BlockBox.draw(cs,m,cam,FRAME,at,tangent,normal,n,span+unit*.026,unit*.125,unit*.145,
                mix(mix(p.frame(),SHADE,.54),p.frame(),lit),fade);
            at.fma(-unit*.074,normal);
            BlockBox.draw(cs,m,cam,TILE,at,tangent,normal,n,span+unit*.005,unit*.039,unit*.155,
                mix(p.rim(),WHITE,.32+.27*Math.cos(4*a+spin*4)),fade);
        }
        for(int i=0;i<8;i++){
            double a=spin+i*Math.PI/4,x=Math.cos(a),y=Math.sin(a);
            at.set(c).fma(rx*x,right).fma(ry*y,up);
            Vector3d u=rot(right,up,a+Math.PI/4),v=rot(up,right,-a-Math.PI/4);
            double size=unit*((i&1)==0?.235:.112);
            BlockBox.draw(cs,m,cam,FRAME,at,u,v,n,size,size,unit*.185,p.frame(),fade);
            BlockBox.draw(cs,m,cam,TILE,at,u,v,n,size*.68,size*.68,unit*.212,(i&1)==0?p.gem():p.rim(),fade);
            if((i&1)!=0)continue;
            BlockBox.draw(cs,m,cam,TILE,at,u,v,n,size*.27,size*.27,unit*.22,WHITE,fade);

            normal.set(right).mul(x).fma(y,up);
            tangent.set(right).mul(-y).fma(x,up);
            for(int side:new int[]{-1,1}){
                var wing=new Vector3d(at).fma(.185*side*unit,tangent).fma(.071*unit,normal);
                BlockBox.draw(cs,m,cam,FRAME,wing,rot(tangent,normal,-side*.34),rot(normal,tangent,side*.34),
                    n,.24*unit,.055*unit,.105*unit,p.frame(),fade);
            }
        }
    }

    public static void ground(WorldRenderContext ctx, Matrix4f m, Vector3d cam, Vector3d f, double radius,
                              double age, double open, Palette p) {
        var cs = ctx.consumers();
        double fade = Math.min(1, open * 1.3);
        double R = radius * Math.min(1, open);
        double y = f.y + .04;

        flatGlow(ctx, m, cam, new Vector3d(f.x, f.y + .02, f.z), R * 2.8, p.ground(), .3 * fade);
        flatGlow(ctx, m, cam, new Vector3d(f.x, f.y + .025, f.z), R * 1.6, mix(p.ground(), 0xffffff, .3), .28 * fade);
        ring(cs, m, cam, f.x, y, f.z, R, 24, age * .25, .22, p.ground(), p.deep(), fade);
        ring(cs, m, cam, f.x, y + .005, f.z, R * .82, 18, -age * .18, .1, mix(p.ground(), p.groundInner(), .5), p.deep(), fade * .75);
        ring(cs, m, cam, f.x, y + .01, f.z, R * .62, 12, -age * .4, .18, p.groundInner(), p.deep(), fade);
        for (int i = 0; i < 4; i++) {
            double a = -age * .4 + i * Math.PI / 2 + Math.PI / 4;
            Vector3d dir = new Vector3d(Math.cos(a), 0, Math.sin(a));
            Vector3d at = new Vector3d(f.x, y, f.z).fma(R * .81, dir);
            Vector3d side = new Vector3d(dir).cross(UP).normalize();
            BlockBox.draw(cs, m, cam, TILE, at, dir, UP, side, R * .3, .06, .12, p.groundInner(), fade);
        }
        double d = R * .2 * (1 + .1 * Math.sin(age * 3));
        BlockBox.draw(cs, m, cam, TILE, new Vector3d(f.x, y + .02, f.z), rot(new Vector3d(1, 0, 0), new Vector3d(0, 0, 1), .785 + age * .4),
            UP, rot(new Vector3d(0, 0, 1), new Vector3d(1, 0, 0), -(.785 + age * .4)), d, .08, d,
            mix(p.groundInner(), 0xffffff, .6), fade * .9);
    }

    private static void ring(net.minecraft.client.render.VertexConsumerProvider cs, Matrix4f m, Vector3d cam,
                             double x, double y, double z, double r, int n, double spin, double width, int tint, int deep, double alpha) {
        double len = 2 * Math.PI * r / n * .72;
        for (int i = 0; i < n; i++) {
            double a = spin + i * 2 * Math.PI / n;
            Vector3d radial = new Vector3d(Math.cos(a), 0, Math.sin(a));
            Vector3d tangent = new Vector3d(-Math.sin(a), 0, Math.cos(a));
            Vector3d at = new Vector3d(x, y, z).fma(r, radial);

            boolean rune = i % 3 == 0;
            double wave = .5 + .5 * Math.cos(a - spin - .9);
            int tone = rune ? mix(tint, WHITE, .55) : mix(mix(tint, deep, .3), mix(tint, WHITE, .2), wave);
            BlockBox.draw(cs, m, cam, TILE, at, tangent, UP, radial, len * (rune ? .55 : 1), .06, width * (rune ? 1.5 : 1),
                tone, alpha);
        }
    }

    private static void flatGlow(WorldRenderContext ctx, Matrix4f m, Vector3d cam, Vector3d at, double size, int tint, double alpha) {
        if (alpha < .012) return;
        var out = ctx.consumers().getBuffer(RenderLayer.getEntityTranslucentEmissive(GLOW));
        int a = (int)(Math.min(1, alpha) * 255);
        double h = size / 2;

        float[][] p = {{-1, -1}, {-1, 1}, {1, 1}, {1, -1}};
        for (var q : p) out.vertex(m, (float)(at.x + q[0] * h - cam.x), (float)(at.y - cam.y), (float)(at.z + q[1] * h - cam.z))
            .color(tint >> 16 & 255, tint >> 8 & 255, tint & 255, a).texture((q[0] + 1) / 2, (q[1] + 1) / 2)
            .overlay(655360).light(15728880).normal(0, 1, 0);
    }

    static int mix(int a, int b, double t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int)Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
        int g = (int)Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
        int bl = (int)Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
        return r << 16 | g << 8 | bl;
    }

    static int sample(int[] ramp, double x) {
        x = Math.max(0, Math.min(ramp.length - 1, x));
        int i = (int)Math.floor(x);
        return i >= ramp.length - 1 ? ramp[ramp.length - 1] : mix(ramp[i], ramp[i + 1], x - i);
    }

    private static Vector3d rot(Vector3d v, Vector3d w, double a) {
        return new Vector3d(v).mul(Math.cos(a)).fma(Math.sin(a), w);
    }
}
