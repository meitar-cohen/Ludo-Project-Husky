package View;

import java.awt.*;
import java.awt.geom.*;
import static View.SurpriseSceneArt.*;

/** Two individual reward animations, drawn without mutating game state. */
final class SurpriseRewardScenes {
    private SurpriseRewardScenes() {}

    static void finish(Graphics2D g,SurpriseVisual v,double t) {
        Color gold=v.accent();
        double fly=ease(phase(t,.05,.80));
        double arrive=phase(t,.62,1);
        // Destination: golden podium, trophy, and two beams of light.
        glow(g,560,134,142,gold,118);
        for(int i=0;i<5;i++){
            double fan=(i-2)*32;
            Path2D beam=new Path2D.Double();
            beam.moveTo(560,232);beam.lineTo(560+fan-14,0);
            beam.lineTo(560+fan+14,0);beam.closePath();
            g.setColor(alpha(gold,12+i*2));g.fill(beam);
        }
        platform(g,169,234,140,48,new Color(121,157,237),fly<.35);
        platform(g,557,235,206,63,gold,true);
        trophy(g,567,118,1.0,gold);
        // A dotted route bridges the two platforms; the pawn arcs above it.
        for(int i=0;i<12;i++){
            double k=i/11.0, x=mix(224,493,k),y=207-Math.sin(k*Math.PI)*66;
            double r=2.5+(k<fly?1.4:0);
            ellipse(g,x-r,y-r,r*2,r*2,alpha(gold,k<fly?220:65));
        }
        for(int i=5;i>=1;i--){
            double lag=Math.max(0,fly-i*.055);
            double px=mix(169,557,lag);
            double py=230-Math.sin(lag*Math.PI)*134;
            glow(g,px,py-20,22+i*3,gold,(int)(60*(6-i)/5.0));
        }
        double lift=Math.sin(fly*Math.PI)*134;
        pawn(g,mix(169,557,fly),229,57,v.pawnColor(),lift);
        if(arrive>0){
            confetti(g,557,108,arrive,gold);
            ring(g,557,229,50+arrive*58,13+arrive*13,alpha(gold,(int)(210*(1-arrive))),3);
        }
        text(g,"START",169,278,14,new Color(175,197,239),true);
        text(g,"GOAL",557,278,16,gold,true);
    }

    private static void trophy(Graphics2D g,double cx,double cy,double scale,Color gold){
        Graphics2D q=(Graphics2D)g.create();q.translate(cx,cy);q.scale(scale,scale);
        Color shade=new Color(163,98,25);
        // Handles with a metallic gradient and separate highlights.
        q.setStroke(new BasicStroke(10,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        q.setPaint(new GradientPaint(-55,-40,gold,55,20,shade));
        q.draw(new Arc2D.Double(-73,-48,65,64,80,260,Arc2D.OPEN));
        q.draw(new Arc2D.Double(8,-48,65,64,-160,260,Arc2D.OPEN));
        Path2D cup=new Path2D.Double();
        cup.moveTo(-47,-49);cup.lineTo(47,-49);cup.curveTo(44,-6,27,16,0,22);
        cup.curveTo(-27,16,-44,-6,-47,-49);cup.closePath();
        q.setPaint(new GradientPaint(-47,-20,new Color(255,245,175),47,8,shade));
        q.fill(cup);
        q.setColor(new Color(255,234,159));q.setStroke(new BasicStroke(2));q.draw(cup);
        ellipse(q,-47,-56,94,15,new GradientPaint(-47,-56,shade,47,-41,gold));
        round(q,-7,17,14,31,7,new GradientPaint(-7,20,gold,7,40,shade));
        round(q,-35,43,70,14,7,new GradientPaint(-35,43,gold,35,57,shade));
        round(q,-43,54,86,11,5,shade);
        sparkle(q,0,-15,17,new Color(255,249,204));
        q.dispose();
    }

    static void ultraBoost(Graphics2D g,SurpriseVisual v,double t){
        Color violet=v.accent();
        double power=ease(phase(t,.04,.80));
        double spin=Math.sin(Math.PI*power)*.38;
        double boostScale=.73+.27*power;
        double lift=Math.sin(Math.PI*power)*34;
        glow(g,530,143,175,violet,(int)(88+power*50));
        platform(g,210,234,166,55,new Color(103,179,255),false);
        platform(g,532,232,215,65,violet,true);

        // Two dice, but no random result is fabricated: the bonus die is yet to be rolled.
        die(g,210,145,85,0,new Color(103,179,255));
        for(int i=0;i<3;i++){
            double r=49+i*18+power*18;
            ring(g,532,136-lift,r,r*.72,alpha(violet,(int)(100-i*22)),2);
        }
        Graphics2D q=(Graphics2D)g.create();q.translate(532,132-lift);q.rotate(spin);q.scale(boostScale,boostScale);
        die(q,0,0,120,0,violet);q.dispose();
        double boltT=phase(t,.18,.75);
        for(int i=0;i<5;i++){
            double angle=i*Math.PI*2/5+.38;
            double r=95+14*boltT;
            double x=532+Math.cos(angle)*r,y=129+Math.sin(angle)*r*.72;
            bolt(g,x,y,angle,alpha(violet,165));
        }
        for(int i=0;i<14;i++){
            double p=(i/14.0+power*.44)%1;
            double x=mix(276,449,p),y=145-Math.sin(p*Math.PI)*28;
            sparkle(g,x,y,2+i%3,alpha(violet,130+i%3*30));
        }
        text(g,"+",370,153,48,new Color(222,229,255),false);
        text(g,"STEP DIE",210,278,15,new Color(183,211,255),true);
        text(g,"ULTRABOOST 1–6",532,278,15,mix(violet,Color.WHITE,.40),true);
        if(power>.76)confetti(g,532,87,phase(t,.64,1),violet);
    }

    static void bolt(Graphics2D g,double x,double y,double angle,Color color){
        Graphics2D q=(Graphics2D)g.create();q.translate(x,y);q.rotate(angle);
        Path2D bolt=new Path2D.Double();
        bolt.moveTo(-13,-22);bolt.lineTo(17,-13);bolt.lineTo(1,-2);bolt.lineTo(15,6);
        bolt.lineTo(-19,25);bolt.lineTo(-6,6);bolt.lineTo(-20,-2);bolt.closePath();
        q.setColor(color);q.fill(bolt);
        q.setStroke(new BasicStroke(1.1f));q.setColor(alpha(Color.WHITE,150));q.draw(bolt);
        q.dispose();
    }
}
