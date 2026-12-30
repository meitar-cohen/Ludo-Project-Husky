package View;

import java.awt.*;
import java.awt.geom.*;
import static View.SurpriseSceneArt.*;

/** Four distinct setback scenes, including the zero-distance and no-target cases. */
final class SurprisePenaltyScenes {
    private SurprisePenaltyScenes() {}

    static void castle(Graphics2D g,SurpriseVisual v,double t){
        Color amber=v.accent();
        double travel=ease(phase(t,.12,.88));
        platform(g,166,235,144,52,amber,travel<.28);
        platform(g,560,238,220,58,amber,true);
        glow(g,550,143,154,amber,106);
        drawCastle(g,560,210,amber);
        // Luminous portal opening above the active pawn's tile.
        double gate=phase(t,0,.45);
        ring(g,166,150,41+gate*8,69+gate*8,alpha(amber,(int)(150*(1-.65*travel))),3);
        ring(g,166,150,48+gate*10,77+gate*10,alpha(amber,(int)(65*(1-travel))),1.5f);
        for(int i=0;i<8;i++){
            double angle=i*Math.PI/4+travel*1.8;
            sparkle(g,166+Math.cos(angle)*49,150+Math.sin(angle)*76,3,
                    alpha(amber,(int)(180*(1-travel))));
        }
        double x=mix(166,560,travel),lift=Math.sin(travel*Math.PI)*108;
        for(int i=1;i<6;i++){
            double p=Math.max(0,travel-i*.05);
            glow(g,mix(166,560,p),221-Math.sin(p*Math.PI)*108-25,20+i*3,amber,36);
        }
        pawn(g,x,231,56*(1-.35*travel),v.pawnColor(),lift);
        text(g,"BOARD",166,278,14,new Color(188,202,231),true);
        text(g,"CASTLE",560,278,15,mix(amber,Color.WHITE,.23),true);
    }

    private static void drawCastle(Graphics2D g,double cx,double floor,Color accent){
        Color frost=mix(accent,new Color(143,184,227),.78);
        Color shade=new Color(56,78,120);
        // Original icy fortress with raised towers and warm archway.
        round(g,cx-66,floor-116,132,115,7,new GradientPaint((float)(cx-66),(float)(floor-116),frost,
                (float)(cx+66),(float)floor,shade));
        for(int i=0;i<4;i++){
            round(g,cx-66+i*33,floor-132,23,28,4,mix(frost,Color.WHITE,.25));
        }
        for(int side:new int[]{-1,1}){
            double tower=cx+side*76;
            round(g,tower-25,floor-157,50,160,8,new GradientPaint((float)(tower-25),(float)(floor-157),
                    mix(frost,Color.WHITE,.37),(float)(tower+25),(float)floor,shade));
            for(int j=0;j<3;j++)round(g,tower-26+j*18,floor-171,15,27,4,mix(frost,Color.WHITE,.26));
            round(g,tower-7,floor-122,14,29,6,new Color(32,49,90));
            glow(g,tower,floor-108,19,accent,48);
            for(int row=0;row<4;row++){
                line(g,tower-22,floor-135+row*30,tower+22,floor-135+row*30,new Color(26,51,91,70),1);
            }
        }
        for(int row=0; row<3;row++){
            line(g,cx-46,floor-92+row*30,cx+46,floor-92+row*30,new Color(26,51,91,70),1);
        }
        round(g,cx-31,floor-65,62,69,30,new GradientPaint((float)cx,(float)(floor-65),
                new Color(61,37,48),(float)cx,(float)floor,new Color(10,12,32)));
        glow(g,cx,floor-27,44,accent,102);
        line(g,cx-25,floor-7,cx+25,floor-7,alpha(accent,150),3);
        Path2D flag=new Path2D.Double();
        flag.moveTo(cx,floor-153);flag.lineTo(cx+35,floor-145);flag.lineTo(cx,floor-135);flag.closePath();
        line(g,cx,floor-153,cx,floor-114,mix(frost,Color.WHITE,.4),2);
        g.setColor(accent);g.fill(flag);
    }

    static void backThree(Graphics2D g,SurpriseVisual v,double t){
        Color rose=v.accent();
        double move=ease(phase(t,.12,.90));
        glow(g,380,142,173,rose,93);
        rewindIcon(g,380,77,rose,t);
        drawPath(g,v,380,197,140,move);
        text(g,v.resultLabel(),380,279,20,mix(rose,Color.WHITE,.30),true);
    }

    static void opponent(Graphics2D g,SurpriseVisual v,double t){
        Color blue=v.accent();
        if(!v.hasTarget()){
            noTarget(g,blue,t);
            return;
        }
        double reveal=ease(phase(t,.04,.44));
        double movement=ease(phase(t,.35,.92));
        glow(g,158,126,106,blue,95);
        platform(g,155,232,156,50,blue,false);
        Graphics2D q=(Graphics2D)g.create();
        q.translate(155,146-Math.sin(reveal*Math.PI)*20);
        q.rotate(Math.sin(reveal*Math.PI)*.35);
        // Only the actual die result is displayed; no extra roll is invented.
        die(q,0,0,86,v.normalDie(),blue);q.dispose();
        text(g,"NORMAL DIE",155,278,14,mix(blue,Color.WHITE,.40),true);
        for(int i=0;i<5;i++){
            double x=264+i*13;
            sparkle(g,x,143-Math.sin(i*.74)*8,3,alpha(blue,(int)(60+130*reveal)));
        }
        glow(g,513,153,160,blue,70);
        drawPath(g,v,520,203,100,movement);
        text(g,v.resultLabel(),520,279,20,mix(blue,Color.WHITE,.28),true);
    }

    private static void drawPath(Graphics2D g,SurpriseVisual v,double centre,double floor,double spacing,double movement){
        Color accent=v.accent();
        int n=v.stepsBack();
        // Actual controller movement is normally 0..3. Fit longer defensive inputs safely.
        int visualSteps=Math.min(n,6);
        double stepWidth=visualSteps>0?Math.min(spacing,430.0/visualSteps):spacing;
        double left=centre-visualSteps*stepWidth/2;
        double right=centre+visualSteps*stepWidth/2;
        double width=Math.min(102,stepWidth*.78);
        for(int i=0;i<=visualSteps;i++){
            double x=left+i*stepWidth;
            platform(g,x,floor,width,55,accent,i==0 || (movement<.06 && i==visualSteps));
            if(visualSteps>0)text(g,i==visualSteps?"0":"−"+(visualSteps-i),x,floor+35,15,
                    mix(accent,Color.WHITE,.38),true);
        }
        if(visualSteps==0){
            ring(g,centre,floor-42,43,43,alpha(accent,155),2);
            line(g,centre-25,floor-72,centre+25,floor-22,alpha(accent,175),4);
        }else{
            for(int i=0;i<visualSteps;i++){
                double x=left+(i+.69)*stepWidth;
                arrow(g,x,floor-48,stepWidth*.32,alpha(accent,180),true);
            }
            double moved=movement*visualSteps;
            double position=right-(moved*stepWidth);
            for(int i=1;i<5;i++){
                double trail=Math.min(right,position+i*stepWidth*.19);
                glow(g,trail,floor-35,24-i*3,accent,36);
            }
            double bounce=Math.abs(Math.sin(moved*Math.PI))*18;
            pawn(g,position,floor-8,55,v.pawnColor(),bounce);
            return;
        }
        // Zero is a distinct outcome, not a fake trip to another square.
        pawn(g,centre,floor-8,57,v.pawnColor(),0);
    }

    private static void rewindIcon(Graphics2D g,double cx,double cy,Color c,double t){
        ring(g,cx,cy,40,40,alpha(c,113),2);
        Graphics2D q=(Graphics2D)g.create();
        q.translate(cx,cy);q.rotate(-Math.sin(t*Math.PI)*.2);
        for(int i=0;i<2;i++){
            Path2D p=new Path2D.Double();
            double x=-22+i*23;
            p.moveTo(x,0);p.lineTo(x+24,-18);p.lineTo(x+24,18);p.closePath();
            q.setPaint(new GradientPaint((float)x,-18,mix(c,Color.WHITE,.35),(float)(x+24),18,c.darker()));q.fill(p);
        }
        q.dispose();
    }

    private static void noTarget(Graphics2D g,Color c,double t){
        glow(g,380,139,132,c,95);
        platform(g,380,231,188,55,c,false);
        double sway=Math.sin(t*Math.PI*2)*12*(1-t),x=380+sway;
        ring(g,x-10,123,42,42,alpha(c,210),7);
        line(g,x+22,156,x+54,188,mix(c,Color.WHITE,.30),12);
        for(int i=0;i<8;i++){
            double a=i*Math.PI/4+t;
            sparkle(g,x-10+Math.cos(a)*64,123+Math.sin(a)*64,3,alpha(c,140));
        }
        text(g,"NO TARGET",380,278,18,mix(c,Color.WHITE,.38),true);
    }

    static void skip(Graphics2D g,SurpriseVisual v,double t){
        Color ice=v.accent();
        double flow=ease(phase(t,.08,.92));
        glow(g,380,133,167,ice,102);
        platform(g,380,239,220,55,ice,true);
        for(int i=0;i<3;i++)ring(g,380,135,75+i*17,75+i*17,alpha(ice,68-i*13),1.8f);
        // Frosted hourglass. The sand moves once, then remains still.
        Graphics2D q=(Graphics2D)g.create();q.translate(380,143);
        Path2D glass=new Path2D.Double();
        glass.moveTo(-47,-75);glass.lineTo(47,-75);
        glass.curveTo(46,-28,13,-13,4,0);glass.curveTo(13,13,46,28,47,75);
        glass.lineTo(-47,75);glass.curveTo(-46,28,-13,13,-4,0);
        glass.curveTo(-13,-13,-46,-28,-47,-75);glass.closePath();
        q.setPaint(new GradientPaint(-47,-75,new Color(130,201,245,80),47,75,new Color(35,82,130,70)));q.fill(glass);
        q.setStroke(new BasicStroke(3));q.setColor(ice);q.draw(glass);
        Graphics2D sand=(Graphics2D)q.create();sand.clip(glass);
        double upper=-74+flow*61;
        round(sand,-52,upper,104,Math.max(0,-13-upper),2,new GradientPaint(-38,(float)upper,new Color(246,252,255),38,-13,ice));
        double lower=74-flow*53;
        round(sand,-52,lower,104,Math.max(0,74-lower),2,new GradientPaint(-40,(float)lower,ice,40,74,new Color(87,158,222)));
        if(flow<.99)line(sand,0,0,0,lower,alpha(ice,180),2);
        sand.dispose();
        round(q,-58,-84,116,14,7,new GradientPaint(-58,-84,new Color(235,250,255),58,-70,new Color(78,142,195)));
        round(q,-58,70,116,14,7,new GradientPaint(-58,70,new Color(235,250,255),58,84,new Color(78,142,195)));
        q.dispose();
        // Pause symbols are unmistakable even at the last frame.
        for(int side:new int[]{-1,1}){
            double x=380+side*178;
            ring(g,x,146,32,32,alpha(ice,110),2);
            round(g,x-11,129,8,34,4,mix(ice,Color.WHITE,.35));
            round(g,x+3,129,8,34,4,mix(ice,Color.WHITE,.35));
            for(int i=0;i<6;i++){
                double a=i*Math.PI/3;
                sparkle(g,x+Math.cos(a)*44,146+Math.sin(a)*44,3,alpha(ice,120));
            }
        }
        text(g,"SKIP 1 TURN",380,280,20,mix(ice,Color.WHITE,.38),true);
    }
}
