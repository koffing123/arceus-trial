package dev.empyrean.trial.finale;

import java.util.Locale;
import dev.empyrean.trial.finale.FlightPath.Point;
import dev.empyrean.trial.finale.FlightPath.Shot;

public final class TrialFilm {
    public static final int CHARGE=0, BEAM=1, AREA=2, FOCUS=3, SUMMON=4, IMPACT=5, METEOR=6, VERDICT=7, UNMAKING=8;
    public static final int FIRE=10, WATER=11, GRASS=12, GOSPEL=13, ORIGIN=14, CONVERGENCE=15;

    public static final int DASH=16, FLURRY=17, FIRESTREAM=18, SOLAR_BEAM=19, WAVE=20, ERUPTION=21,
        LIGHTNING=22, PROJECTILE=23, GUARD=24, RECOVERY=25, JUDGMENT=26, HEX=27;
    public record Faceoff(Shot left,Shot right){}

    private TrialFilm(){}

    static int forMove(String id,String category,boolean spread){
        return switch(id){
            case "extremespeed","quickattack","aquajet","bulletpunch" -> DASH;
            case "outrage","surgingstrikes","populationbomb","dragonrush" -> FLURRY;
            case "shadowclaw","collisioncourse","sunsteelstrike","seraphiclance" -> CHARGE;
            case "flamethrower","heatwave","blazekick" -> FIRESTREAM;
            case "solarbeam","paleverdict","zenithverdict","genesislight","hyperbeam" -> SOLAR_BEAM;
            case "icebeam","moongeistbeam","worldlinesever","spacialrend" -> BEAM;
            case "surf","muddywater","originpulse" -> WAVE;
            case "earthpower","earthquake","precipiceblades","thousandarrows" -> ERUPTION;
            case "thunder","thunderbolt","boltstrike" -> LIGHTNING;
            case "aurasphere","shadowball","energyball","fireblast","dracometeor" -> PROJECTILE;
            case "firmamentfall" -> METEOR;
            case "judgment","divineruination","sanctumnova","heavenswrath","ringbreakedict" -> JUDGMENT;
            case "legendarium","astralgospel" -> SUMMON;
            case "protect","detect","wideguard","celestialaegis","starweavesanctuary" -> GUARD;
            case "recover","roost","synthesis","healbell" -> RECOVERY;
            case "willowisp","toxic","thunderwave","edictofeternity" -> HEX;
            case "calmmind","stilling","stillpoint" -> FOCUS;
            default -> spread?AREA:switch(category.toLowerCase(Locale.ROOT)){
                case "physical" -> CHARGE;
                case "status" -> FOCUS;
                default -> PROJECTILE;
            };
        };
    }

    public static int length(int style){
        return switch(style){
            case CHARGE,DASH -> 30;
            case FLURRY -> 38;
            case BEAM,FIRESTREAM,PROJECTILE,HEX -> 40;
            case SOLAR_BEAM,ERUPTION,LIGHTNING -> 46;
            case WAVE,JUDGMENT -> 50;
            case GUARD,RECOVERY -> 34;
            case METEOR -> 54;
            case UNMAKING -> 137;
            case AREA,IMPACT -> 56;
            case FOCUS -> 30;
            case SUMMON -> 78;
            case FIRE,WATER,GRASS,GOSPEL,ORIGIN,CONVERGENCE -> 120;
            default -> 30;
        };
    }

    public static Shot meeting(Point player,Point boss,double u){
        var arrival=new Shot(player.add(1.8,2.25,-4.6+1.3*u),player.mix(boss,.24+u*.48));
        var reveal=new Shot(boss.add(7.3,3.1,-10.5),boss.add(0,.6,0));
        var greeting=new Shot(boss.add(4.4,1.65,-7.1),boss.add(0,1.1,0));

        if(u<.34)return arrival;
        return reveal.mix(greeting,FlightPath.ease((u-.34)/.66));
    }

    public static Shot selection(Shot base,Point allied,Point lead,Point foe,Point allyFace,Point bossFace,
                          double ticks,boolean flame,int alliedCount){
        return selection(base,allied,lead,foe,allyFace,bossFace,ticks,flame,alliedCount,1);
    }

    public static Shot selection(Shot base,Point allied,Point lead,Point foe,Point allyFace,Point bossFace,
                          double ticks,boolean flame,int alliedCount,double distance){
        double cycle=ticks%350;
        if(cycle<95){
            double angle=.165*(1-Math.cos(Math.TAU*cycle/95));
            var eye=base.eye().subtract(base.target());
            return new Shot(base.target().add(eye.x()*Math.cos(angle)-eye.z()*Math.sin(angle),
                eye.y()+angle*2,eye.x()*Math.sin(angle)+eye.z()*Math.cos(angle)),base.target());
        }
        var along=horizontal(allied.subtract(foe));
        var side=side(along);
        if(cycle<185){
            double t=(cycle-95)/90;
            var close=bossClose(bossFace,along,side,flame,t,distance);
            return flame?close:base.mix(close,window(t));
        }
        if(cycle<275){
            double t=(cycle-185)/90;
            double wide=alliedCount>1?1.3:0;
            var pose=new Shot(allyFace.add(along.scale(-4.5-t-wide)).add(side.scale(5.9-1.6*t))
                .add(0,1.6,0),lead.mix(allyFace,.75));
            return base.mix(pose,window(t));
        }
        double t=(cycle-275)/75;
        var pose=new Shot(allied.add(along.scale(5.7)).add(side.scale(7.5-2*t)).add(0,3.8,0),allied.mix(foe,.62));
        return base.mix(pose,window(t));
    }

    public static Faceoff faceoff(Point ally,Point boss,Point allyFace,Point bossFace,boolean flame,double drift,int allies){
        return faceoff(ally,boss,allyFace,bossFace,flame,drift,allies,1);
    }

    public static Faceoff faceoff(Point ally,Point boss,Point allyFace,Point bossFace,boolean flame,double drift,int allies,double distance){
        var toAlly=horizontal(ally.subtract(boss));
        var side=side(toAlly);
        var allyEye=allyFace.add(toAlly.scale(-5.8-(allies>1?1.4:0)+.9*drift))
            .add(side.scale(2.9-.9*drift)).add(0,1.6,0);
        return new Faceoff(new Shot(allyEye,ally.mix(allyFace,.76)),
            bossClose(bossFace,toAlly,side,flame,drift,distance));
    }

    private static Shot bossClose(Point face,Point front,Point side,boolean flame,double t,double distance){
        double lateral=flame?-7.2+1.3*t:5.2+1.4*t;
        var eye=face.add(front.scale((flame?6.6:8.4)-.9*t)).add(side.scale(lateral))
            .add(0,(flame?2.25:1.8)-.5*t,0);
        return new Shot(face.add(eye.subtract(face).scale(distance)),face);
    }

    private static double window(double t){return FlightPath.ease(t/.19)*(1-FlightPath.ease((t-.8)/.2));}

    private static Point horizontal(Point v){
        var flat=new Point(v.x(),0,v.z());
        return flat.length()<.5?new Point(0,0,1):flat.norm();
    }

    private static Point side(Point along){
        var result=new Point(along.z(),0,-along.x());
        return result.x()<0?result.scale(-1):result;
    }

    public static Shot decision(Point ally,Point foe,boolean doubles){
        var focus=ally.mix(foe,.51);
        double span=Math.min(43,ally.subtract(foe).length());
        double heightGap=Math.max(0,Math.abs(ally.y()-foe.y())-6);
        return new Shot(focus.add((doubles?9.6:8)+span*.57+heightGap*.66,
            (doubles?5.5:3.9)+span*.11,-span*.20-3),focus);
    }

    public static Shot beat(int style,Point user,Point target,double u){
        return beat(style,user,user.add(0,1,0),target,u,1);
    }

    public static Shot beat(int style,Point user,Point source,Point target,double u,int flank){
        double span=target.subtract(user).length();
        var along=horizontal(target.subtract(user));
        var side=side(along).scale(flank);
        var mid=user.mix(target,.5);
        double heightGap=Math.max(0,Math.abs(user.y()-target.y())-7);
        double travel=FlightPath.ease(u);
        return switch(style){
            case CHARGE -> {
                var focus=user.mix(target,.19+.62*travel);
                yield new Shot(focus.add(side.scale(6.8+Math.min(4,span*.18)+heightGap*.75)).add(along.scale(-3+4*travel)).add(0,1.65,0),focus);
            }
            case DASH -> dash(source,target,along,side,u);
            case FLURRY -> flurry(source,target,along,side,u);
            case BEAM,VERDICT,FIRESTREAM,SOLAR_BEAM,PROJECTILE -> beam(style,source,target,along,side,u);
            case WAVE -> wave(user,target,along,side,u);
            case ERUPTION,LIGHTNING,JUDGMENT -> descent(style,user,target,along,side,u);
            case GUARD,RECOVERY,HEX -> reaction(style,source,target,along,side,u);
            case METEOR -> meteor(target,u,.7,false);
            case UNMAKING -> meteor(target,u,115d/137,true);
            case AREA -> new Shot(mid.add(side.scale(11+span*.42+heightGap*.60)).add(0,7.7+4.3*travel,-2),mid);
            case FOCUS -> new Shot(user.add(side.scale(7.15)).add(along.scale(-3+5*travel)).add(0,2.15,0),user);
            case SUMMON -> new Shot(mid.add(side.scale(14.5+span*.38)).add(0,10-4*travel,-5.5),mid.add(0,2,0));
            case IMPACT -> new Shot(mid.add(side.scale(13+span*.37)).add(0,10.5+3*travel,-1),mid);
            case FIRE,WATER,GRASS,GOSPEL,ORIGIN,CONVERGENCE -> orbit(style,user,u);
            default -> decision(user,target,false);
        };
    }

    private static Shot dash(Point source,Point target,Point front,Point side,double u){
        if(u<.48){
            double t=FlightPath.ease(u/.48);
            var action=source.mix(target,t*.9);
            return new Shot(action.add(front.scale(-4.8+2*t)).add(side.scale(5.2+1.8*t))
                .add(0,-.25+t,0),action.mix(target,.21));
        }
        double t=FlightPath.ease((u-.48)/.52);
        return new Shot(target.add(front.scale(5.5+3*t)).add(side.scale(5+5*t)).add(0,1.25+2*t,0),
            target.mix(source,t*.22));
    }

    private static Shot flurry(Point source,Point target,Point front,Point side,double u){
        if(u<.26){
            return new Shot(source.add(side.scale(5.7)).add(front.scale(4.2)).add(0,1.3,0),source);
        }
        double t=FlightPath.ease((u-.26)/.74);
        double angle=Math.toRadians(-32+111*t);
        var aim=target.mix(source,.14+.12*t);
        return new Shot(aim.add(side.scale(Math.cos(angle)*(7+3*t))).add(front.scale(Math.sin(angle)*7))
            .add(0,1.8+2.4*t,0),aim);
    }

    private static Shot wave(Point user,Point target,Point front,Point side,double u){
        if(u<.64){
            double p=FlightPath.ease(u/.64);
            var crest=user.mix(target,.14+.76*p);
            return new Shot(crest.add(side.scale(10+3*p)).add(front.scale(-4+3*p)).add(0,11-3*p,0),
                crest.mix(target,.26));
        }
        double p=FlightPath.ease((u-.64)/.36);
        return new Shot(target.add(side.scale(7.6+4*p)).add(front.scale(6+4*p)).add(0,2+3*p,0),
            target.mix(user,p*.32));
    }

    private static Shot descent(int style,Point user,Point target,Point front,Point side,double u){
        if(style==ERUPTION){
            if(u<.39){
                double p=FlightPath.ease(u/.39);
                return new Shot(target.add(side.scale(9-4*p)).add(front.scale(4)).add(0,14-8*p,0),target);
            }
            double p=FlightPath.ease((u-.39)/.61);
            return new Shot(target.add(side.scale(5.5+15*p)).add(front.scale(5+2*p)).add(0,1.4+6*p,0),
                target.mix(user,.24*p));
        }
        if(style==JUDGMENT && u<.28){
            return new Shot(user.add(side.scale(10-9*u)).add(front.scale(6)).add(0,8+8*u,0),user);
        }
        double p=FlightPath.ease((u-(style==JUDGMENT?.28:0))/.64);
        var bolt=target.add(0,(style==JUDGMENT?19:27)*(1-p),0);
        double pull=FlightPath.ease((u-.60)/.40);
        return new Shot(bolt.add(side.scale(9+9*pull)).add(front.scale(6+3*pull)).add(0,2+6*pull,0),
            bolt.mix(target,.35+.45*p));
    }

    private static Shot reaction(int style,Point source,Point target,Point front,Point side,double u){
        double p=FlightPath.ease(u);
        if(style==GUARD)
            return new Shot(source.add(front.scale(5.3)).add(side.scale(5.8-2*p)).add(0,1.7+.6*p,0),source);
        if(style==RECOVERY)
            return new Shot(source.add(front.scale(-4.8+8*p)).add(side.scale(6.5+1.4*p)).add(0,6-3.1*p,0),source);
        var victim=source.mix(target,FlightPath.ease((u-.16)/.42));
        return new Shot(victim.add(front.scale(4)).add(side.scale(6.8+2*p)).add(0,3.5-1.3*p,0),victim);
    }

    private static Shot beam(int style,Point source,Point target,Point along,Point side,double u){
        boolean verdict=style==VERDICT, slow=style==SOLAR_BEAM, fire=style==FIRESTREAM;
        double release=verdict?SolarBattle.VERDICT_RELEASE/1.6:slow?.45:fire?.23:.31;
        double hit=verdict?SolarBattle.VERDICT_HIT/1.6:slow?.70:fire?.64:.66;
        double wind=FlightPath.ease(u/release);
        var charge=new Shot(source.add(side.scale((slow?7.6:6.2)-2.2*wind)).add(along.scale(4.7))
            .add(0,slow?2.1-1.5*wind:.95,0),source);
        if(u<release)return charge;
        if(u<hit){
            double t=(u-release)/(hit-release);
            var path=source.mix(target,verdict?FlightPath.ease(t):t);
            if(style==PROJECTILE)path=path.add(0,Math.sin(t*Math.PI)*1.15,0);
            double lateral=fire?5+4*t:slow?7.4+2*t:6.1+2*t;
            return new Shot(path.add(side.scale(lateral)).add(along.scale(-4.5+2*t))
                .add(0,fire?1.2+1.3*t:2.3,0),path.mix(target,.18));
        }
        double t=FlightPath.ease((u-hit)/(1-hit));
        var ground=target.mix(source,.21*t);
        return new Shot(ground.add(side.scale((fire?8.8:7.3)+9*t)).add(along.scale(4.4+3*t))
            .add(0,2.4+(slow?5.8:4)*t,0),ground);
    }

    private static Shot meteor(Point target,double u,double contact,boolean unmaking){
        if(u<contact){
            double p=u/contact;
            double descent=.4*p+.6*p*p;
            var rock=target.add((unmaking?17:8)*(1-descent),
                (unmaking?74:34)*(1-descent)+(unmaking?9:2),(unmaking?14:9)*(1-descent));
            double track=FlightPath.ease((p-.58)/.42);
            return new Shot(rock.mix(target,track*.75).add(unmaking?42:15,6+9*track,-(unmaking?34:16)),
                rock.mix(target,track*.83));
        }
        double pull=FlightPath.ease((u-contact)/(1-contact));
        if(unmaking)return new Shot(target.add(14+31*pull,6+29*pull,-13-24*pull),target.add(0,1.2+4*pull,0));
        return new Shot(target.add(12+18*pull,3+12*pull,-12-13*pull),target.add(0,.8+2.2*pull,0));
    }

    private static Shot orbit(int style,Point focus,double u){
        double angle=Math.toRadians(-53+104*FlightPath.ease(u));
        double r=switch(style){case ORIGIN,CONVERGENCE -> 23; case GOSPEL -> 19; case FIRE,WATER,GRASS -> 17; default -> 15;};
        double y=switch(style){
            case FIRE -> 1.9+3.4*u;
            case WATER -> 4.5+3.7*u;
            case GRASS -> 2.9+4.5*u;
            case GOSPEL -> 4.5+7*u;
            case ORIGIN -> 2.5+11*u;
            case CONVERGENCE -> 12-5*u;
            default -> 4;
        };
        return new Shot(focus.add(Math.cos(angle)*r,y,Math.sin(angle)*r),focus);
    }
}
