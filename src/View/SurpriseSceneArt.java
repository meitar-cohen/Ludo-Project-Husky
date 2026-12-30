package View;

import java.awt.*;
import java.awt.geom.*;

/** Small original illustration primitives shared by the six effects. */
final class SurpriseSceneArt {
    static final int W = 760, H = 300;
    private SurpriseSceneArt() {}

    static double clamp(double t) { return Math.max(0, Math.min(1, t)); }
    static double ease(double t) { t=clamp(t); return 1-Math.pow(1-t, 3); }
    static double phase(double t, double from, double to) { return clamp((t-from)/(to-from)); }
    static double mix(double a, double b, double t) { return a+(b-a)*t; }
    static Color mix(Color a, Color b, double t) {
        return new Color((int)mix(a.getRed(),b.getRed(),t),(int)mix(a.getGreen(),b.getGreen(),t),
                (int)mix(a.getBlue(),b.getBlue(),t));
    }
    static Color alpha(Color c, int a) { return new Color(c.getRed(),c.getGreen(),c.getBlue(), Math.max(0,Math.min(255,a))); }

    static void quality(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }
    static void round(Graphics2D g,double x,double y,double w,double h,double r,Paint color) {
        g.setPaint(color);g.fill(new RoundRectangle2D.Double(x,y,w,h,r,r));
    }
    static void ellipse(Graphics2D g,double x,double y,double w,double h,Paint c) {
        g.setPaint(c);g.fill(new Ellipse2D.Double(x,y,w,h));
    }
    static void line(Graphics2D g,double x1,double y1,double x2,double y2,Color color,float width) {
        g.setColor(color);g.setStroke(new BasicStroke(width,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(x1,y1,x2,y2));
    }
    static void text(Graphics2D g,String text,double x,double y,int size,Color color,boolean bold) {
        g.setFont(new Font("Segoe UI",bold?Font.BOLD:Font.PLAIN,size));
        g.setColor(color);g.drawString(text,(float)(x-g.getFontMetrics().stringWidth(text)/2.0),(float)y);
    }
    static void glow(Graphics2D g,double x,double y,double radius,Color color,int opacity) {
        if(radius<=0)return;
        g.setPaint(new RadialGradientPaint((float)x,(float)y,(float)radius,new float[]{0,.42f,1},
                new Color[]{alpha(color,opacity),alpha(color,opacity/3),alpha(color,0)}));
        g.fill(new Ellipse2D.Double(x-radius,y-radius,radius*2,radius*2));
    }
    static void ring(Graphics2D g,double x,double y,double rx,double ry,Color c,float stroke) {
        g.setColor(c);g.setStroke(new BasicStroke(stroke));
        g.draw(new Ellipse2D.Double(x-rx,y-ry,rx*2,ry*2));
    }
    static void sparkle(Graphics2D g,double x,double y,double r,Color color) {
        Path2D p=new Path2D.Double();
        p.moveTo(x,y-r);p.lineTo(x+r*.22,y-r*.22);p.lineTo(x+r,y);
        p.lineTo(x+r*.22,y+r*.22);p.lineTo(x,y+r);p.lineTo(x-r*.22,y+r*.22);
        p.lineTo(x-r,y);p.lineTo(x-r*.22,y-r*.22);p.closePath();
        g.setColor(color);g.fill(p);
    }
    static void confetti(Graphics2D g,double x,double y,double t,Color accent) {
        double e=ease(t);
        Color[] colors={accent,new Color(146,225,255),new Color(255,236,171),new Color(196,153,255)};
        for(int i=0;i<36;i++){
            double angle=(i*2.39996323);
            double r=28+e*(75+(i%7)*13);
            double px=x+Math.cos(angle)*r, py=y+Math.sin(angle)*r*.55+40*e*e;
            int a=(int)(210*(1-.38*e));
            if(i%3==0)sparkle(g,px,py,3+(i%4),alpha(colors[i%colors.length],a));
            else{
                Graphics2D q=(Graphics2D)g.create();q.translate(px,py);q.rotate(angle+t*4);
                round(q,-3,-6,6,12,3,alpha(colors[i%colors.length],a));q.dispose();
            }
        }
    }
    static void arrow(Graphics2D g,double x,double y,double length,Color c,boolean left) {
        double d=left?-1:1;
        line(g,x,y,x+d*length,y,c,5);
        line(g,x+d*length,y,x+d*(length-10),y-10,c,5);
        line(g,x+d*length,y,x+d*(length-10),y+10,c,5);
    }

    /** Shaded, isometric platform with a luminous rim. */
    static void platform(Graphics2D g,double x,double y,double w,double h,Color accent,boolean lit) {
        ellipse(g,x-w*.54,y+h*.37,w*1.08,h*.62,new Color(0,0,0,90));
        round(g,x-w/2,y-h*.26,w,h*.68,18,new GradientPaint(0,(float)(y-h/2),
                new Color(32,48,83),0,(float)(y+h),new Color(7,14,36)));
        round(g,x-w/2,y-h/2,w,h*.68,18,new GradientPaint(0,(float)(y-h/2),
                mix(accent,new Color(54,64,96),.7),0,(float)y,new Color(22,34,66)));
        g.setColor(alpha(accent,lit?225:75));g.setStroke(new BasicStroke(lit?2.5f:1f));
        g.draw(new RoundRectangle2D.Double(x-w/2+1,y-h/2+1,w-2,h*.68-2,18,18));
        if(lit)glow(g,x,y,Math.max(w*.75,30),accent,42);
    }
    /** Soft-shadow, bevelled pawn: its colour is the actual affected player's colour. */
    static void pawn(Graphics2D g,double x,double floor,double size,Color tint,double lift) {
        double y=floor-lift;
        ellipse(g,x-size*.57,floor-size*.09,size*1.14,size*.25,new Color(1,7,20,120));
        Paint base=new GradientPaint((float)(x-size/2),(float)(y-size*.20),mix(tint,Color.WHITE,.45),
                (float)(x+size/2),(float)(y+size*.24),tint.darker().darker());
        ellipse(g,x-size*.47,y-size*.20,size*.94,size*.34,base);
        round(g,x-size*.29,y-size*.67,size*.58,size*.58,size*.32,
                new GradientPaint((float)(x-size*.3),(float)(y-size*.7),mix(tint,Color.WHITE,.44),
                        (float)(x+size*.3),(float)(y-size*.08),tint.darker()));
        ellipse(g,x-size*.32,y-size*.96,size*.64,size*.64,
                new RadialGradientPaint((float)(x-size*.13),(float)(y-size*.79),(float)(size*.58),
                        new float[]{0,.42f,1},new Color[]{mix(tint,Color.WHITE,.72),tint,tint.darker().darker()}));
        ellipse(g,x-size*.19,y-size*.84,size*.16,size*.10,new Color(255,255,255,150));
    }
    static void die(Graphics2D g,double x,double y,double size,int face,Color accent) {
        double r=size*.18;
        round(g,x-size/2+5,y-size/2+8,size,size,r,new Color(0,0,0,85));
        round(g,x-size/2,y-size/2,size,size,r,new GradientPaint((float)(x-size/2),(float)(y-size/2),
                Color.WHITE,(float)(x+size/2),(float)(y+size/2),mix(accent,Color.WHITE,.5)));
        g.setColor(alpha(accent,220));g.setStroke(new BasicStroke(2f));
        g.draw(new RoundRectangle2D.Double(x-size/2,y-size/2,size,size,r,r));
        Color dot=new Color(24,31,64);
        if(face==0){text(g,"?",x,y+size*.19,(int)(size*.55),dot,true);return;}
        int[][] dots=switch(face){
            case 1 -> new int[][]{{0,0}};
            case 2 -> new int[][]{{-1,-1},{1,1}};
            case 3 -> new int[][]{{-1,-1},{0,0},{1,1}};
            case 4 -> new int[][]{{-1,-1},{1,-1},{-1,1},{1,1}};
            case 5 -> new int[][]{{-1,-1},{1,-1},{0,0},{-1,1},{1,1}};
            default -> new int[][]{{-1,-1},{1,-1},{-1,0},{1,0},{-1,1},{1,1}};
        };
        for(int[] p:dots)ellipse(g,x+p[0]*size*.26-size*.067,y+p[1]*size*.26-size*.067,size*.134,size*.134,dot);
    }

    static void backdrop(Graphics2D g,Color accent,double t) {
        round(g,0,0,W,H,28,new GradientPaint(0,0,new Color(12,22,48),W,H,new Color(25,29,68)));
        glow(g,380,130,320,accent,67);
        glow(g,102,36,160,accent,28);
        // Original aurora-like streaks and a receding floor grid.
        for(int i=0;i<4;i++){
            Path2D curve=new Path2D.Double();
            curve.moveTo(-30,32+i*17);
            curve.curveTo(160,5+i*12,405,115+i*14,795,5+i*18);
            g.setColor(alpha(accent,14+i*5));g.setStroke(new BasicStroke(1.5f));g.draw(curve);
        }
        for(int i=0;i<52;i++){
            double x=(i*147.19)%W,y=(i*47.31)%190;
            double a=.65+.30*Math.sin(i*.8+t*Math.PI);
            int opacity=(int)(28+65*a);
            if(i%9==0)sparkle(g,x,y,2.5,alpha(accent,opacity));
            else ellipse(g,x,y,1.7,1.7,alpha(Color.WHITE,opacity));
        }
        for(int i=-5;i<=5;i++)line(g,380+i*76,198,380+i*152,H,new Color(139,166,221,22),1);
        for(int i=0;i<7;i++){
            double y=200+i*i*2.7;
            line(g,0,y,W,y,new Color(139,166,221,19),1);
        }
    }
    static void placeholder(Graphics2D g,SurpriseVisual visual,double t){
        Color c=visual.accent();double grow=ease(t);
        glow(g,380,140,120,c,130);
        ring(g,380,139,68+grow*12,68+grow*12,alpha(c,145),2.5f);
        platform(g,380,248,190,52,c,true);
        round(g,327,77,106,106,24,new GradientPaint(327,77,mix(c,Color.WHITE,.5),433,183,c.darker()));
        text(g,"!",380,153,70,new Color(25,28,65),true);
    }
}
