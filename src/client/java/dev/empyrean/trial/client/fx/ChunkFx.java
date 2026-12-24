package dev.empyrean.trial.client.fx;

import dev.empyrean.trial.client.fx.BlockBox.Skin;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import org.joml.Vector3d;

public final class ChunkFx {
    private ChunkFx() {}

    public static final Skin LIGHT = Skin.volume("empyrean_trial", "effect/chunk/light");
    public static final Skin GOLD = Skin.volume("empyrean_trial", "effect/chunk/gold");
    public static final Skin AMBER = Skin.volume("empyrean_trial", "effect/chunk/amber");
    public static final Skin ROSE = Skin.volume("empyrean_trial", "effect/chunk/rose");
    public static final Skin SKY = Skin.volume("empyrean_trial", "effect/chunk/sky");
    public static final Skin MINT = Skin.volume("empyrean_trial", "effect/chunk/mint");
    public static final Skin TIDE = Skin.volume("empyrean_trial", "effect/chunk/tide");
    public static final Skin LEAF = Skin.volume("empyrean_trial", "effect/chunk/leaf");
    public static final Skin EMBER = Skin.volume("empyrean_trial", "effect/chunk/ember");
    public static final Skin ROCK = Skin.volume("empyrean_trial", "effect/chunk/rock");

    public record Look(Skin core, Skin body, Skin deep, Skin... glints) {
        Skin glint(int i) { return glints[Math.floorMod(i, glints.length)]; }
    }

    public static final Look PRISM = new Look(LIGHT, GOLD, AMBER, ROSE, SKY, MINT);

    public static final Look PRISM_CUT = new Look(LIGHT, SKY, ROSE, GOLD, ROSE, SKY);
    public static final Look ORIGIN = new Look(LIGHT, GOLD, AMBER, LIGHT, GOLD);
    public static final Look WATER = new Look(SKY, TIDE, TIDE, LIGHT, SKY);
    public static final Look GRASS = new Look(LIGHT, LEAF, LEAF, MINT, GOLD);
    public static final Look FIRE = new Look(GOLD, EMBER, ROCK, AMBER, EMBER);

    public interface Sink {
        Vector3d eye();
        void box(Vector3d c, Vector3d x, Vector3d y, Vector3d z, double w, double h, double d, Skin skin);
    }

    public static Sink world(WorldRenderContext ctx, double offsetX) {
        var cam = ctx.camera().getPos();
        var camera = new Vector3d(cam.x, cam.y, cam.z);
        var eye = new Vector3d(cam.x - offsetX, cam.y, cam.z);
        var matrix = ctx.matrixStack().peek().getPositionMatrix();
        var consumers = ctx.consumers();
        var at = new Vector3d();
        return new Sink() {
            @Override public Vector3d eye() { return eye; }
            @Override public void box(Vector3d c, Vector3d x, Vector3d y, Vector3d z, double w, double h, double d, Skin skin) {
                BlockBox.glow(consumers, matrix, camera, skin, at.set(c.x + offsetX, c.y, c.z), x, y, z, w, h, d);
            }
        };
    }

    public static final class Frame {
        public final Vector3d dir, up, right;
        public Frame(Vector3d direction) {
            dir = new Vector3d(direction).normalize();
            var ref = Math.abs(dir.y) > .94 ? new Vector3d(0, 0, 1) : new Vector3d(0, 1, 0);
            right = new Vector3d(ref).cross(dir).normalize();
            up = new Vector3d(dir).cross(right).normalize();
        }

        Vector3d across(double angle, Vector3d out) {
            double c = Math.cos(angle), s = Math.sin(angle);
            return out.set(right.x * c + up.x * s, right.y * c + up.y * s, right.z * c + up.z * s);
        }
    }

    public static void cube(Sink to, Vector3d at, double size, double yaw, double tilt, Skin skin) {
        slab(to, at, size, size, size, yaw, tilt, skin);
    }

    public static void slab(Sink to, Vector3d at, double w, double h, double d, double yaw, double tilt, Skin skin) {
        double cy = Math.cos(yaw), sy = Math.sin(yaw), ct = Math.cos(tilt), st = Math.sin(tilt);
        var x = new Vector3d(cy * ct, st, sy * ct);
        var y = new Vector3d(-cy * st, ct, -sy * st);
        var z = new Vector3d(x).cross(y);
        to.box(at, x, y, z, w, h, d, skin);
    }

    public static void beam(Sink to, Vector3d a, Vector3d b, Look look, double width, double age) {
        var line = new Vector3d(b).sub(a);
        double length = line.length();
        if (length < .05 || width < .03) return;
        var f = new Frame(line);
        var p = new Vector3d();
        var x = new Vector3d();
        var y = new Vector3d();

        double step = Math.max(width * .95, length / 44);
        int parts = Math.max(2, (int)Math.ceil(length / step));
        step = length / parts;
        for (int i = 0; i < parts; i++) {
            double end = (parts - i) * step / width;
            double taper = end < 1.4 ? .62 + .38 * end / 1.4 : 1;
            double w = width * (.50 + .04 * ((i & 1) == 0 ? 1 : -1)) * taper;
            along(p, a, f, (i + .5) * step);
            to.box(p, f.right, f.up, f.dir, w, w, step * 1.02, look.core);
        }

        double pitch = Math.max(width * .80, length / 44);
        double run = (age * .55 * Math.max(1, width)) % (pitch * 2);
        for (int i = -2; i * pitch + run < length; i++) {
            double at = i * pitch + run;
            if (at < width * .2 || at > length - width * .5) continue;
            double room = Math.min(1, Math.min(at, length - at) / (width * 1.6));
            boolean big = (i & 1) == 0;
            double w = width * (big ? .80 : .64) * (.6 + .4 * room), d = pitch * (big ? .62 : .36);
            along(p, a, f, at);
            to.box(p, f.right, f.up, f.dir, w, w, d, big ? look.body : look.deep);
            f.across(Math.PI / 4, x);
            f.across(Math.PI * 3 / 4, y);
            to.box(p, x, y, f.dir, w * .90, w * .90, d * .74, look.body);
        }

        int glints = Math.min(26, Math.max(4, (int)(length / (width * .95))));
        for (int i = 0; i < glints; i++) {
            double u = ((i + .5) / glints + age * .012) % 1;
            double turn = u * length / width * 1.1 + (i & 1) * Math.PI - age * .22;
            double size = width * (.12 + .05 * (i % 3)) * Math.min(1, Math.min(u, 1 - u) * 9);
            f.across(turn, x);
            along(p, a, f, u * length).fma(width * .62, x);
            f.across(turn + Math.PI / 2, y);
            to.box(p, x, y, f.dir, size, size, size * 1.5, look.glint(i));
        }
        burst(to, a, f, look, width * .9, age);
    }

    public static void burst(Sink to, Vector3d at, Frame f, Look look, double size, double age) {
        var x = f.across(age * .16, new Vector3d());
        var y = f.across(age * .16 + Math.PI / 2, new Vector3d());
        to.box(at, x, y, f.dir, size, size, size * .55, look.body);
        f.across(-age * .12 + .6, x);
        f.across(-age * .12 + .6 + Math.PI / 2, y);
        to.box(at, x, y, f.dir, size * .72, size * .72, size * .86, look.core);
        var p = new Vector3d();
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3 + age * .2;
            f.across(a, x);
            f.across(a + Math.PI / 2, y);
            double s = size * ((i & 1) == 0 ? .26 : .18);
            p.set(at).fma(size * (.92 + .08 * Math.sin(age * .5 + i)), x);
            to.box(p, x, y, f.dir, s, s, s, look.glint(i));
        }
    }

    public static void charge(Sink to, Vector3d at, Vector3d direction, Look look, double size, double build, double age) {
        var f = new Frame(direction);
        burst(to, at, f, look, size * (.25 + .75 * build), age);
        var p = new Vector3d();
        var x = new Vector3d();
        for (int i = 0; i < 8; i++) {
            double u = (age * .07 + i * .618) % 1;
            f.across(i * 2.399963 + age * .05, x);
            p.set(at).fma(size * 2.6 * (1 - u) + size * .4, x).fma(size * .5 * Math.sin(i * 2.1), f.dir);
            cube(to, p, size * .24 * Math.sin(u * Math.PI) * build, age * .3 + i, .6, look.glint(i));
        }
    }

    public static void slash(Sink to, Vector3d a, Vector3d b, Vector3d bow, Look look, double width, double open, double close) {
        int parts = 19;
        var p = new Vector3d();
        var q = new Vector3d();
        var line = new Vector3d(b).sub(a);
        double step = line.length() / parts * 1.3;
        for (int i = 0; i < parts; i++) {
            double u = (i + .5) / parts;
            double shown = clamp((open * 1.35 - u) * 5) * (1 - clamp(close * 1.9 - u * .9));
            if (shown < .04) continue;
            double belly = Math.pow(Math.sin(u * Math.PI), 1.35);
            arc(p, a, line, bow, u);
            arc(q, a, line, bow, u + .02);
            var f = new Frame(q.sub(p));
            double w = width * (.10 + .50 * belly) * shown;
            to.box(p, f.right, f.up, f.dir, w * .55, w, step, look.core);

            double gap = width * (.42 + .5 * close) * (.35 + .65 * belly);
            to.box(q.set(p).fma(-gap - w * .35, f.up), f.right, f.up, f.dir, w * .34, w * .46, step * .9, u < .34 ? look.deep : look.body);
            if (i % 3 == 1) {
                q.set(p).fma(-gap * (1.9 + close * 1.6), f.up).fma(width * .3 * ((i & 2) - 1), f.right);
                cube(to, q, width * .24 * shown, i + close * 4, .7, look.glint(i / 3));
            }
        }
    }

    private static void arc(Vector3d out, Vector3d a, Vector3d line, Vector3d bow, double u) {
        out.set(a).fma(u, line).fma(4 * u * (1 - u), bow);
    }

    public static void shard(Sink to, Vector3d foot, Vector3d tip, Look look, double width, double grow) {
        var line = new Vector3d(tip).sub(foot).mul(grow);
        double length = line.length();
        if (length < .04) return;
        var f = new Frame(line);
        var p = new Vector3d();
        to.box(along(p, foot, f, length * .17), f.right, f.up, f.dir, width * .72 * grow, width * .72 * grow, length * .34, look.deep);
        to.box(along(p, foot, f, length * .44), f.right, f.up, f.dir, width * grow, width * grow, length * .36, look.body);
        to.box(along(p, foot, f, length * .70), f.right, f.up, f.dir, width * .66 * grow, width * .66 * grow, length * .26, look.body);
        to.box(along(p, foot, f, length * .90), f.right, f.up, f.dir, width * .34 * grow, width * .34 * grow, length * .20, look.core);
    }

    public static void gem(Sink to, Vector3d at, double size, double turn, Skin body, Skin core) {
        if (size < .03) return;
        double cy = Math.cos(turn), sy = Math.sin(turn);
        var x = new Vector3d(cy, 0, sy);
        var y = new Vector3d(0, 1, 0);
        var z = new Vector3d(x).cross(y);
        var p = new Vector3d();
        to.box(at, x, y, z, size, size * .62, size, body);
        for (int side = -1; side <= 1; side += 2) {
            to.box(p.set(at).add(0, side * size * .50, 0), x, y, z, size * .68, size * .42, size * .68, body);
            to.box(p.set(at).add(0, side * size * .84, 0), x, y, z, size * .34, size * .32, size * .34, core);
        }
        to.box(at, x, y, z, size * 1.12, size * .24, size * 1.12, core);
    }

    public static void stream(Sink to, Vector3d a, Vector3d b, double size, double gap, double age, double grow, Skin body, Skin core) {
        var line = new Vector3d(b).sub(a);
        double length = line.length();
        if (length < .05 || grow < .04) return;
        var f = new Frame(line);
        int count = Math.max(2, Math.min(44, (int)(length / gap)));
        double pitch = length / count, run = (age * .09) % 2;
        var p = new Vector3d();
        for (int i = -2; i < count; i++) {
            double at = (i + run) * pitch;
            if (at < 0 || at > length) continue;
            boolean big = (i & 1) == 0;
            double s = size * (big ? 1 : .6) * grow * Math.min(1, Math.min(at, length - at) / (pitch * .9) + .15);
            to.box(along(p, a, f, at), f.right, f.up, f.dir, s, s, s * 1.7, big ? body : core);
        }
    }

    public static void rays(Sink to, Vector3d at, Vector3d u, Vector3d v, double inner, double outer, double width,
                            int count, double turn, double grow, Skin body, Skin core) {
        if (grow < .04) return;
        var dir = new Vector3d();
        var side = new Vector3d();
        var n = new Vector3d(v).cross(u).normalize();
        var p = new Vector3d();
        for (int i = 0; i < count; i++) {
            double a = i * 2 * Math.PI / count + turn, c = Math.cos(a), s = Math.sin(a);
            dir.set(u).mul(c).fma(s, v);
            side.set(u).mul(-s).fma(c, v);
            double reach = (outer - inner) * ((i & 1) == 0 ? 1 : .62) * grow, w = width * grow;
            for (int k = 0; k < 3; k++) {
                double from = reach * (k == 0 ? 0 : k == 1 ? .46 : .78), len = reach * (k == 0 ? .46 : k == 1 ? .32 : .22);
                double t = w * (k == 0 ? 1 : k == 1 ? .64 : .34);
                to.box(p.set(at).fma(inner + from + len / 2, dir), side, dir, n, t, len, t, k == 0 ? body : core);
            }
        }
    }

    public static void tail(Sink to, Vector3d head, Vector3d end, Look look, double width, double age, double size) {
        int parts = 9;
        var line = new Vector3d(end).sub(head);
        var f = new Frame(line);
        var p = new Vector3d();
        var x = new Vector3d();
        for (int i = 1; i <= parts; i++) {
            double u = (i - .35) / parts;
            double s = width * (1 - u) * (1 - u * .25) * size;
            f.across(i * 2.1 + age * .18, x);
            p.set(head).fma(u, line).fma(width * .38 * u, x);
            cube(to, p, s, age * .22 + i * .9, .5 + i, i < 3 ? look.core : i < 6 ? look.body : look.deep);
            if (i % 2 == 0) {
                f.across(i * 2.1 + Math.PI + age * .18, x);
                p.set(head).fma(u, line).fma(width * (.35 + .6 * u), x);
                cube(to, p, s * .42, -age * .3 + i, .3, look.glint(i));
            }
        }
    }

    public static void ring(Sink to, Vector3d centre, Vector3d u, Vector3d v, double radius, double thick, double height,
                            Skin tile, Skin stud, double turn, double grow) {
        if (grow < .04 || radius < .02 || thick < .01) return;
        int count = Math.max(8, Math.min(96, (int)Math.round(radius * Math.PI * 2 / Math.max(.34, thick * 2.6))));
        count -= count % 2;
        double span = 2 * Math.PI * radius / count;
        var n = new Vector3d(v).cross(u).normalize();
        var p = new Vector3d();
        var out = new Vector3d();
        var along = new Vector3d();
        for (int i = 0; i < count; i++) {
            double a = i * 2 * Math.PI / count + turn, c = Math.cos(a), s = Math.sin(a);
            out.set(u).mul(c).fma(s, v);
            along.set(u).mul(-s).fma(c, v);
            p.set(centre).fma(radius, out);
            boolean big = (i & 1) == 0;
            double t = thick * (big ? 1.25 : .85) * grow;
            to.box(p, along, n, out, span * (big ? .62 : .78) * (.4 + .6 * grow), height * (big ? 1.2 : .8) * grow, t, big ? stud : tile);
        }
    }

    private static final Vector3d X = new Vector3d(1, 0, 0), Z = new Vector3d(0, 0, 1);

    public static void flatRing(Sink to, Vector3d centre, double radius, double thick, double height, Skin tile, Skin stud, double turn, double grow) {
        ring(to, centre, X, Z, radius, thick, height, tile, stud, turn, grow);
    }

    public static void facingRing(Sink to, Vector3d centre, Frame f, double radius, double squash, double thick, double depth,
                                  Skin tile, Skin stud, double turn, double grow) {
        if (squash >= .999) { ring(to, centre, f.right, f.up, radius, thick, depth, tile, stud, turn, grow); return; }

        int count = 16;
        var p = new Vector3d();
        var q = new Vector3d();
        for (int i = 0; i < count; i++) {
            oval(p, centre, f, radius, squash, (i - .5) * Math.PI * 2 / count + turn);
            oval(q, centre, f, radius, squash, (i + .5) * Math.PI * 2 / count + turn);
            var along = new Vector3d(q).sub(p);
            double span = along.length();
            if (span < 1e-4) continue;
            along.div(span);
            var out = new Vector3d(f.dir).cross(along).normalize();
            boolean big = (i & 1) == 0;
            to.box(p.add(q).mul(.5), along, f.dir, out, span * (big ? .62 : .82) * (.4 + .6 * grow), depth * grow,
                thick * (big ? 1.25 : .85) * grow, big ? stud : tile);
        }
    }

    private static void oval(Vector3d out, Vector3d centre, Frame f, double radius, double squash, double a) {
        double lift = radius * Math.sin(a);
        out.set(0).fma(radius * Math.cos(a), f.right).fma(lift, f.up);
        out.y *= squash;
        out.add(centre);
    }

    private static Vector3d along(Vector3d out, Vector3d a, Frame f, double d) { return out.set(a).fma(d, f.dir); }
    private static double clamp(double x) { return Math.max(0, Math.min(1, x)); }
}
