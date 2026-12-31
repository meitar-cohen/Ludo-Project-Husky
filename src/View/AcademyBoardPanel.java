package View;

import Enums.PieceState;

import javax.swing.JButton;
import javax.swing.JPanel;

import Controller.BoardGeometry;
import Controller.TutorialSnapshot;
import Controller.TutorialSnapshot.Action;
import Controller.TutorialSnapshot.Cell;
import Controller.TutorialSnapshot.Pawn;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;
import java.util.function.BiConsumer;

/** Clickable tutorial board; coordinates follow the production inner route. */
final class AcademyBoardPanel extends JPanel {
    private List<Point> route = BoardGeometry.innerPath(0);
    private final List<Point> inner = BoardGeometry.innerPath(0);
    private int rings;
    private final JButton[][] pawns = new JButton[2][4];
    private TutorialSnapshot state;
    private static final Color[] COLORS = { BoardPanel.GREEN, BoardPanel.YELLOW, BoardPanel.BLUE, BoardPanel.RED };

    AcademyBoardPanel(BiConsumer<Integer,Integer> onPawn) {
        setOpaque(false);
        setLayout(null);
        setPreferredSize(new Dimension(510,510));
        for (int player=0; player<2; player++) {
            for (int slot=0; slot<4; slot++) {
                final int p=player, s=slot;
                JButton pawn = new PawnButton(player);
                pawn.setName("academyPawn"+p+"_"+s);
                pawn.getAccessibleContext().setAccessibleName((p==0?"Red":"Blue")+" pawn "+(s+1));
                pawn.addActionListener(e -> onPawn.accept(p,s));
                pawn.setToolTipText((p==0?"Red":"Blue")+" pawn "+(s+1));
                pawns[player][slot]=pawn;
                add(pawn);
            }
        }
    }

    void update(TutorialSnapshot snapshot) {
        state=snapshot;
        rings=state.lesson().rings();
        route=rings==0?inner:BoardGeometry.ringPath(15+2*rings,0);
        for (Pawn pawn:state.pawns()) {
            JButton button=pawns[pawn.player()][pawn.slot()];
            button.setEnabled((state.action()==Action.SELECT_PAWN && pawn.player()==0
                    && pawn.slot()==state.eligiblePawn())
                    || (state.action()==Action.SELECT_OPPONENT && pawn.player()==1
                        && state.opponentChoices().contains(pawn.slot())));
            button.setVisible(true);
        }
        revalidate();
        doLayout();
        repaint();
    }

    private int side() { return Math.max(1,Math.min(getWidth(),getHeight())-18); }
    private int left() { return (getWidth()-side())/2; }
    private int top() { return (getHeight()-side())/2; }
    private double cell() { return side()/(15.0+2*rings); }
    private int start(int player) { return (player==0?3:2)*(route.size()/4); }
    private List<Pawn> occupants(Cell cell) {
        return state.pawns().stream().filter(p->cell.equals(p.cell())).toList();
    }

    @Override public void doLayout() {
        if (state==null) return;
        double c=cell();
        for (Pawn pawn:state.pawns()) {
            double x, y;
            double size=1.02;
            if (pawn.state()==PieceState.CASTLE) {
                x=rings+(pawn.player()==0?1.8:10.8)+(pawn.slot()%2)*2.4;
                y=rings+10.8+(pawn.slot()/2)*2.4;
                size=1.45;
            } else if(pawn.state()==PieceState.FINISHED) {
                // Keep the four finished pawns in the goal's corners,
                // away from the highlighted private home path and goal label.
                x=rings+6.5+pawn.slot()%2*2;
                y=rings+6.5+pawn.slot()/2*2;
                size=.68;
            } else {
                Cell p=pawn.cell();
                x=p.x()+.5; y=p.y()+.5;
                List<Pawn> stack=occupants(p);
                if(stack.size()>1) {
                    int i=stack.indexOf(pawn);
                    size=stack.size()==2?.64:.46;
                    x+=((i%2)*2-1)*(stack.size()==2?.23:.24);
                    if(stack.size()>2) y+=((i/2)*2-1)*.24;
                }
            }
            int d=Math.max(15,(int)(c*size));
            pawns[pawn.player()][pawn.slot()].setBounds(
                    (int)(left()+x*c-d/2.0),(int)(top()+y*c-d/2.0),d,d);
        }
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g=(Graphics2D)graphics.create();
        GameScreen.quality(g);
        g.translate(left(),top());
        g.scale(cell(),cell());
        g.setColor(new Color(9,26,58,220));
        g.fill(new RoundRectangle2D.Double(-.23,-.23,15.46+2*rings,15.46+2*rings,.65,.65));
        g.setColor(new Color(218,235,249));
        g.fill(new RoundRectangle2D.Double(0,0,15+2*rings,15+2*rings,.35,.35));
        for(int ring=0;ring<rings;ring++){
            List<Point> path=BoardGeometry.ringPath(15+2*rings,ring);
            for(Point p:path) tile(g,p.x,p.y,new Color(237,246,253));
            for(int k=0;k<4;k++){
                int start=k*path.size()/4;
                if(ring==0){
                    Point p=path.get(start);
                    tile(g,p.x,p.y,COLORS[k]);symbol(g,p,"#",Color.WHITE);
                }
                Point star=path.get((start+11)%path.size());
                tile(g,star.x,star.y,new Color(251,240,201));paintStar(g,star);
            }
            for(int k=0;k<4;k++){
                Point arrow=path.get(Math.floorMod(k*path.size()/4-7,path.size()));
                tile(g,arrow.x,arrow.y,blend(COLORS[k],Color.WHITE,.65));
                symbol(g,arrow,k==0?"→":k==1?"↓":k==2?"←":"↑",COLORS[k]);
            }
        }
        g.translate(rings,rings);
        int[] xs={0,9,9,0}, ys={0,0,9,9};
        for(int k=0;k<4;k++) {
            Color base=COLORS[k];
            if(k<2) base=blend(base,new Color(94,111,137),.62);
            g.setPaint(new GradientPaint(xs[k],ys[k],blend(base,Color.WHITE,.42),
                    xs[k]+6,ys[k]+6,base.darker()));
            g.fill(new RoundRectangle2D.Double(xs[k]+.1,ys[k]+.1,5.8,5.8,.7,.7));
            g.setColor(new Color(235,245,255,190));
            g.fill(new RoundRectangle2D.Double(xs[k]+.7,ys[k]+.7,4.6,4.6,.8,.8));
            for(int j=0;j<4;j++) {
                g.setColor(blend(base,Color.WHITE,.72));
                g.fill(new Ellipse2D.Double(xs[k]+1.15+(j%2)*2.4,ys[k]+1.15+(j/2)*2.4,1.3,1.3));
            }
        }
        for(Point p:inner) tile(g,p.x,p.y,new Color(237,246,253));
        for(int i=1;i<=5;i++) {
            tile(g,i,7,blend(COLORS[0],Color.WHITE,.38));
            tile(g,7,i,blend(COLORS[1],Color.WHITE,.38));
            tile(g,14-i,7,blend(COLORS[2],Color.WHITE,.38));
            tile(g,7,14-i,blend(COLORS[3],Color.WHITE,.38));
        }
        for(int k=0;k<4;k++) {
            Point p=inner.get(k*13);
            if(rings==0) tile(g,p.x,p.y,COLORS[k]);
            Point arrow=inner.get((k*13+50)%52);
            tile(g,arrow.x,arrow.y,blend(COLORS[k],Color.WHITE,.65));
            symbol(g,arrow,k==0?"→":k==1?"↓":k==2?"←":"↑",COLORS[k]);
            if(rings==0) symbol(g,p,"#",Color.WHITE);
            Point star=inner.get((k*13+8)%52);
            tile(g,star.x,star.y,new Color(251,240,201));
            paintStar(g,star);
        }
        g.setColor(new Color(28,53,88));
        g.fill(new RoundRectangle2D.Double(6.05,6.05,2.9,2.9,.55,.55));
        g.setColor(new Color(236,247,255));
        g.setFont(new Font("Segoe UI",Font.BOLD,1).deriveFont(.49f));
        if(state==null || !state.lesson().isHomeExercise())g.drawString("GOAL",6.8f,7.15f);
        g.translate(-rings,-rings);
        if(state!=null && state.eventStep()>=0) {
            Point event=route.get(Math.floorMod(start(0)+state.eventStep(),route.size()));
            if(state.lesson().hasSurprise()) {
                tile(g,event.x,event.y,BoardPanel.SURPRISE);
                symbol(g,event,"!",Color.WHITE);
            } else {
                Color questionColor=switch(state.lesson().questionDifficulty()){
                    case "easy"->BoardPanel.Q_EASY;
                    case "medium"->BoardPanel.Q_MEDIUM;
                    default->BoardPanel.Q_HARD;
                };
                tile(g,event.x,event.y,questionColor);symbol(g,event,"?",new Color(24,44,69));
            }
        }
        if(state!=null && state.lesson().isHomeExercise()){
            // The sixth home cell is inside the goal's coloured approach.
            tile(g,7+rings,8+rings,blend(COLORS[3],Color.WHITE,.38));
            tile(g,8+rings,7+rings,blend(COLORS[2],Color.WHITE,.38));
            tile(g,7+rings,6+rings,blend(COLORS[1],Color.WHITE,.38));
            tile(g,6+rings,7+rings,blend(COLORS[0],Color.WHITE,.38));
            tile(g,7+rings,7+rings,new Color(28,53,88));
            g.setColor(Color.WHITE);
            g.setFont(new Font("Segoe UI",Font.BOLD,1).deriveFont(.26f));
            g.drawString("GOAL",7.09f+rings,7.59f+rings);
        }
        if(state!=null && state.action()==Action.SELECT_PAWN)
            for(Cell c:state.movePreview())glowTile(g,new Point(c.x(),c.y()));
        if(state!=null) for(Cell cell:state.pawns().stream()
                .filter(p->p.state()==PieceState.BOARD && p.cell()!=null)
                .map(Pawn::cell).distinct().toList()) {
            List<Pawn> stack=occupants(cell);
            if(stack.size()>=2 && stack.stream().map(Pawn::player).distinct().count()==1) {
                g.setColor(new Color(59,138,243));
                g.setStroke(new BasicStroke(.09f));
                g.draw(new RoundRectangle2D.Double(cell.x()+.04,cell.y()+.04,.92,.92,.15,.15));
            }
        }
        g.dispose();
    }

    private static void paintStar(Graphics2D g,Point p) {
        java.awt.geom.Path2D star=new java.awt.geom.Path2D.Double();
        for(int i=0;i<10;i++){
            double angle=-Math.PI/2+i*Math.PI/5,r=i%2==0?.4:.17;
            double x=p.x+.5+Math.cos(angle)*r,y=p.y+.5+Math.sin(angle)*r;
            if(i==0) star.moveTo(x,y);else star.lineTo(x,y);
        }
        star.closePath();g.setColor(new Color(244,185,34));g.fill(star);
        g.setColor(new Color(170,113,16));g.setStroke(new BasicStroke(.045f));g.draw(star);
    }

    private static void glowTile(Graphics2D g,Point p) {
        g.setColor(new Color(255,209,92,160));
        g.fill(new RoundRectangle2D.Double(p.x+.06,p.y+.06,.88,.88,.18,.18));
        g.setColor(new Color(255,236,147));
        g.setStroke(new BasicStroke(.085f));
        g.draw(new RoundRectangle2D.Double(p.x+.06,p.y+.06,.88,.88,.18,.18));
    }
    private static void tile(Graphics2D g,int x,int y,Color color) {
        g.setColor(color);g.fillRect(x,y,1,1);
        g.setColor(new Color(104,132,160,130));g.setStroke(new BasicStroke(.025f));
        g.drawRect(x,y,1,1);
    }
    private static void symbol(Graphics2D g,Point p,String value,Color ink) {
        g.setColor(ink);g.setFont(new Font("Segoe UI",Font.BOLD,1).deriveFont(.65f));
        g.drawString(value,p.x+.21f,p.y+.74f);
    }
    private static Color blend(Color a,Color b,double amount) {
        return new Color((int)(a.getRed()*(1-amount)+b.getRed()*amount),
                (int)(a.getGreen()*(1-amount)+b.getGreen()*amount),
                (int)(a.getBlue()*(1-amount)+b.getBlue()*amount));
    }

    private static final class PawnButton extends JButton {
        private final Color paint;
        PawnButton(int player) {
            paint=player==0?BoardPanel.RED:BoardPanel.BLUE;
            setOpaque(false);setContentAreaFilled(false);setBorderPainted(false);
            setFocusPainted(false);setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g=(Graphics2D)graphics.create();
            GameScreen.quality(g);
            double d=Math.min(getWidth(),getHeight());
            g.scale(d/100,d/100);
            if(isEnabled()) {
                g.setColor(new Color(255,209,82,120));g.fillOval(1,1,98,98);
                g.setColor(new Color(255,240,165));g.setStroke(new BasicStroke(4));g.drawOval(4,4,92,92);
            }
            g.setColor(new Color(0,12,32,90));g.fillOval(14,57,74,32);
            Color base=isEnabled()?paint:blend(paint,new Color(88,109,132),.25);
            g.setPaint(new GradientPaint(18,15,blend(base,Color.WHITE,.7),85,80,base.darker()));
            g.fillOval(13,48,74,34);g.fillOval(27,13,46,48);
            g.setColor(new Color(255,255,255,150));g.fillOval(37,22,17,12);
            if(isFocusOwner()){g.setColor(Color.WHITE);g.setStroke(new BasicStroke(3));g.drawOval(7,7,86,86);}
            g.dispose();
        }
    }
}
