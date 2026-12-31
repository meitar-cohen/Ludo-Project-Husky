package View;

import Enums.SquareType;
import Enums.SurpriseEventType;

import javax.swing.*;
import javax.swing.border.EmptyBorder;

import Controller.BoardGeometry;

import java.awt.*;
import java.awt.image.BufferedImage;

/** Read-only illustrated guide; independent of any live game or practice session. */
public final class AcademyRulebookPanel extends JPanel {
    private static final Color NAVY=new Color(10,27,55), INK=new Color(20,39,69);
    private static final Color MUTED=new Color(73,92,118), ICE=new Color(189,224,247);
    private static final Color PAPER=new Color(242,247,252), LINE=new Color(212,225,238);
    private static final Color BLUE=new Color(55,86,199), PURPLE=new Color(122,77,194);
    private final BufferedImage background=RoomClip.picture("academy.png");
    private final JButton[] tabs=new JButton[Chapter.values().length];
    private final JLabel heading=label("",29,true,INK);
    private final JLabel pages=label("",13,true,MUTED);
    private final JTextArea intro=paragraph("",15,MUTED);
    private final JScrollPane scroll=new JScrollPane();
    private final JButton previous=new ModernButton("Previous",ModernButton.Style.SECONDARY);
    private final JButton next=new ModernButton("Next chapter",ModernButton.Style.PRIMARY);
    private final JButton done=new ModernButton("Got it",ModernButton.Style.PRIMARY);
    private int selected;

    private enum Chapter {
        GETTING_STARTED("Getting started","Getting started",
                "Choose your players and bring every pawn safely home."),
        DICE("Dice & difficulty","Dice & difficulty",
                "The board and dice change with your selected difficulty."),
        ROUTES("Routes & goal","Routes & goal",
                "Follow the shared paths, then enter your own coloured home path."),
        PROTECTION("Capture & protection","Capture & protection",
                "Know when a pawn is safe, when it can be captured and where a block stops movement."),
        QUESTIONS("Question squares","Question squares",
                "In Medium and Hard, answering correctly advances your pawn. An incorrect answer moves it back."),
        SURPRISES("Surprise squares","Surprise squares",
                "A purple (!) square triggers one random effect. The percentages are the chances in the actual game.");
        final String menu,title,intro;
        Chapter(String menu,String title,String intro){this.menu=menu;this.title=title;this.intro=intro;}
    }

    public AcademyRulebookPanel(Runnable close) {
        super(new BorderLayout(18,0));
        setBackground(NAVY);
        setBorder(new EmptyBorder(19,19,19,19));
        add(sidebar(close),BorderLayout.WEST);
        add(book(close),BorderLayout.CENTER);
        select(0);
    }

    private JPanel sidebar(Runnable close) {
        JPanel rail=surface(new Color(9,25,52,239),new Color(116,163,206,130),24);
        rail.setPreferredSize(new Dimension(218,400));
        rail.setBorder(new EmptyBorder(18,14,16,14));
        rail.setLayout(new BorderLayout(0,18));
        JPanel brand=new JPanel();brand.setOpaque(false);brand.setLayout(new BoxLayout(brand,BoxLayout.Y_AXIS));
        JLabel eyebrow=label("HUSKY ACADEMY",13,true,ICE);
        JLabel name=label("Game Rulebook",22,true,Color.WHITE);
        eyebrow.setAlignmentX(LEFT_ALIGNMENT);name.setAlignmentX(LEFT_ALIGNMENT);
        brand.add(eyebrow);brand.add(Box.createVerticalStrut(7));brand.add(name);
        rail.add(brand,BorderLayout.NORTH);
        JPanel menu=new JPanel(new GridLayout(6,1,0,6));menu.setOpaque(false);
        for(int i=0;i<tabs.length;i++){
            final int page=i;
            JButton tab=new NavigationButton(Chapter.values()[i].menu);
            tab.setName("rulebookChapter"+i);
            tab.setToolTipText(Chapter.values()[i].title);
            tab.addActionListener(e->select(page));tabs[i]=tab;menu.add(tab);
        }
        // Keep the menu compact even on tall monitors.
        JPanel menuWrap=new JPanel(new BorderLayout());menuWrap.setOpaque(false);
        menuWrap.add(menu,BorderLayout.NORTH);rail.add(menuWrap,BorderLayout.CENTER);
        JButton back=new ModernButton("Academy Menu",ModernButton.Style.SECONDARY);
        back.setName("rulebookBack");back.setToolTipText("Return to the Academy menu");
        back.addActionListener(e->close.run());rail.add(back,BorderLayout.SOUTH);
        return rail;
    }

    private JPanel book(Runnable close) {
        JPanel book=surface(PAPER,LINE,24);
        book.setLayout(new BorderLayout(0,0));
        book.setBorder(new EmptyBorder(18,20,16,20));
        JPanel header=new JPanel(new BorderLayout(10,0)){
            @Override public Dimension getPreferredSize(){
                int width=Math.max(220,book.getWidth()-40-54);
                intro.setSize(width,Short.MAX_VALUE);
                int height=heading.getPreferredSize().height+4+intro.getPreferredSize().height;
                return new Dimension(width+54,Math.max(40,height)+13);
            }
        };header.setOpaque(false);
        JPanel copy=new JPanel(new BorderLayout(0,4));copy.setOpaque(false);
        heading.setAlignmentX(LEFT_ALIGNMENT);
        intro.setAlignmentX(LEFT_ALIGNMENT);
        intro.setName("rulebookIntro");
        copy.add(heading,BorderLayout.NORTH);copy.add(intro,BorderLayout.CENTER);
        header.add(copy,BorderLayout.CENTER);
        JButton closeButton=new ModernButton("",ModernButton.Style.DANGER);
        closeButton.setName("rulebookClose");
        closeButton.getAccessibleContext().setAccessibleName("Close rulebook");
        closeButton.setPreferredSize(new Dimension(44,40));
        closeButton.setBorder(new EmptyBorder(0,0,0,0));
        closeButton.setIcon(new Icon(){
            public int getIconWidth(){return 19;}
            public int getIconHeight(){return 19;}
            public void paintIcon(Component c,Graphics graphics,int x,int y){
                Graphics2D g=(Graphics2D)graphics.create();GameScreen.quality(g);
                g.setColor(new Color(162,58,80));g.setStroke(new BasicStroke(2.5f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
                g.drawLine(x+3,y+3,x+16,y+16);g.drawLine(x+16,y+3,x+3,y+16);g.dispose();
            }
        });
        closeButton.addActionListener(e->close.run());
        JPanel closeWrap=new JPanel(new BorderLayout());closeWrap.setOpaque(false);
        closeWrap.add(closeButton,BorderLayout.NORTH);header.add(closeWrap,BorderLayout.EAST);
        header.setBorder(new EmptyBorder(0,0,13,0));book.add(header,BorderLayout.NORTH);

        scroll.setName("rulebookScroll");
        scroll.setBorder(null);scroll.setOpaque(false);scroll.getViewport().setOpaque(false);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS);
        scroll.getVerticalScrollBar().setUnitIncrement(28);
        ModernScrollBarUI.apply(scroll);
        book.add(scroll,BorderLayout.CENTER);

        JPanel footer=new JPanel(new BorderLayout(8,0));footer.setOpaque(false);
        footer.setBorder(new EmptyBorder(12,0,0,0));
        footer.add(pages,BorderLayout.WEST);
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.RIGHT,7,0));actions.setOpaque(false);
        previous.setName("rulebookPrevious");next.setName("rulebookNext");
        done.setName("quickRulesGotItButton");done.setToolTipText("Return to the Academy menu");
        for(JButton b:new JButton[]{previous,next,done})b.setBorder(new EmptyBorder(9,11,9,11));
        previous.addActionListener(e->select(selected-1));next.addActionListener(e->select(selected+1));
        done.addActionListener(e->close.run());
        actions.add(previous);actions.add(next);actions.add(done);
        footer.add(actions,BorderLayout.EAST);
        book.add(footer,BorderLayout.SOUTH);
        return book;
    }

    JButton doneButton(){return done;}

    private void select(int page) {
        if(page<0 || page>=tabs.length)return;
        selected=page;
        Chapter chapter=Chapter.values()[page];
        heading.setText(chapter.title);heading.setName("rulebookTitle");
        intro.setText(chapter.intro);
        ChapterContent content=new ChapterContent();
        switch(chapter){
            case GETTING_STARTED -> {
                content.addRow("Set up a game","Select 2–4 players, a unique name and colour for each player, and a difficulty. Each player starts with four pawns in their castle.",new Graphic("players",0,null));
                content.addRow("Roll a 6 to leave the castle","Click Roll Dice. A 6 allows a pawn to leave its castle and stand on the starting square (#). If no pawn is on the board and you do not roll a 6, your turn ends.",new Graphic("dice",6,null));
                content.addRow("Play your turn","Select an eligible pawn to move. A 6 earns another roll; the third consecutive 6 cancels only the third roll and passes the turn. The previous two moves remain.",new Graphic("sixes",0,null));
                content.addRow("Reach the goal","Finish all four of your pawns to complete your game. The remaining players continue until only one player without all four finished pawns remains.",new Graphic("goal",0,null));
            }
            case DICE -> {
                content.addRow("Easy • one die","Only the six-sided step die is used. Roll 4 → move 4 squares. The single inner route contains 52 squares. No question or surprise squares.",new Graphic("board",0,null));
                content.addRow("Medium • Boost (1–3)","Two dice: a step die (1–6) and a Boost die (1–3). Steps = Step Die × (Boost − 1). Example: 4 × (3 − 1) = 8. Outer 64 → inner 52.",new Graphic("board",1,null));
                content.addRow("Hard • Boost (1–6)","Two dice: a step die (1–6) and a Boost die (1–6). Steps = Step Die × (Boost − 1). Example: 5 × (6 − 1) = 25. Outer 72 → middle 64 → inner 52.",new Graphic("board",2,null));
                content.addRow("Boost = 1","The formula produces zero shared-path movement. The step die still governs leaving the castle on a 6, extra rolls and movement along the private home path.",new Graphic("formula",0,null));
                content.addRow("UltraBoost bonus","A surprise may give an immediate extra roll with a six-sided UltraBoost die. This bonus lasts one roll, bypasses the three-sixes cancellation rule and then restores the normal Boost.",new Graphic("ultra",6,null));
            }
            case ROUTES -> {
                content.addRow("Start (#)","A roll of 6 brings a pawn from its castle to its own coloured start. The start square is protected from capture.",new Graphic("tile",0,SquareType.START));
                content.addRow("Follow the rings clockwise","Easy uses the inner route. Medium starts on the outer ring; Hard starts on the larger outer ring. The matching arrows guide pawns to the next ring.",new Graphic("board",2,null));
                content.addRow("Your colour's arrow","In Medium and Hard, a matching arrow leads inward to the next path. Another colour's arrow behaves like an ordinary square for your pawn.",new Graphic("tile",0,SquareType.ARROW));
                content.addRow("Private home path and GOAL","Once a pawn reaches its own home path, use only the step die, not Boost. An exact roll is needed to finish. Opponents cannot enter your home path.",new Graphic("goal",0,null));
            }
            case PROTECTION -> {
                content.addRow("Capture on a regular square","Land on a single opponent pawn on an unprotected square to send it back to its castle. The opponent must roll a 6 to bring it back out.",new Graphic("capture",0,null));
                content.addRow("Protected squares","Star, start and surprise squares prevent capture. A matching-colour arrow protects its owner; an arrow of another colour is not a safe square for that pawn.",new Graphic("tile",0,SquareType.STAR));
                content.addRow("Double Block","Two or more pawns of the same player on a shared square form a block. Opponents cannot land on it, pass it in either direction, or take a pawn out onto it.",new Graphic("block",0,null));
                content.addRow("Choose a legal move","Use the full rolled distance if another pawn can move freely. If none can, a pawn may stop just before the opposing block. If it cannot move at all, the turn passes. Your own pawns may cross your block.",new Graphic("blocked",0,null));
            }
            case QUESTIONS -> {
                content.addRow("Easy question • 1 square","Answer correctly to move 1 square forward. Answer incorrectly to move 1 square backward.",new Graphic("question",1,SquareType.QUESTION));
                content.addRow("Medium question • 2 squares","Answer correctly to move 2 squares forward. Answer incorrectly to move 2 squares backward.",new Graphic("question",2,SquareType.QUESTION));
                content.addRow("Hard question • 3 squares","Answer correctly to move 3 squares forward. Answer incorrectly to move 3 squares backward.",new Graphic("question",3,SquareType.QUESTION));
                content.addRow("Landing and answer rules","Capture is checked before the question opens. A backward move stops at step 0 rather than returning to the castle. Double Blocks still apply. Movement caused by an answer does not trigger another question or surprise.",new Graphic("capture",0,null));
            }
            case SURPRISES -> {
                content.addRow("Instant finish","Your active pawn goes straight to GOAL.",new Graphic(SurpriseEventType.GO_TO_FINISH));
                content.addRow("Opponent movement","Choose an eligible opponent and one of their on-board pawns. Roll a normal die: move that pawn backward by half the roll, rounded up (5 → 3 squares). No target means no movement.",new Graphic(SurpriseEventType.MOVE_OPPONENT_BACK));
                content.addRow("Return to castle","Your active pawn returns to its castle and needs a 6 to leave again.",new Graphic(SurpriseEventType.BACK_TO_CASTLE));
                content.addRow("Back 3 squares","Your active pawn moves back three squares, stopping at step 0 or before a Double Block.",new Graphic(SurpriseEventType.BACK_3_SQUARES));
                content.addRow("Skip next turn","Your next turn is skipped once, including an extra roll from a 6 if applicable. Play continues with the next eligible player.",new Graphic(SurpriseEventType.LOSE_NEXT_TURN));
                content.addRow("UltraBoost extra turn","Roll again immediately with a six-sided UltraBoost. It lasts one roll and is exempt from the three-sixes cancellation.",new Graphic(SurpriseEventType.EXTRA_ULTRABOOST_TURN));
                content.addRow("After an effect","Capture is checked after a surprise moves a pawn. Movement respects Double Blocks and the route boundary. It does not activate another question or surprise.",new Graphic("tile",0,SquareType.SURPRISE));
            }
        }
        scroll.setViewportView(content);
        scroll.getViewport().setViewPosition(new Point(0,0));
        for(int i=0;i<tabs.length;i++){
            tabs[i].setSelected(i==page);
            tabs[i].getAccessibleContext().setAccessibleDescription(i==page?"Current chapter":"Open chapter");
            tabs[i].repaint();
        }
        pages.setText((page+1)+" / "+tabs.length);
        previous.setEnabled(page>0);next.setEnabled(page+1<tabs.length);
        revalidate();repaint();
    }

    /** Measure each card at its actual width, including wrapped headings and body text. */
    private static final class ChapterContent extends JPanel implements Scrollable {
        private static final int GAP=10;
        ChapterContent(){
            setOpaque(false);
            setLayout(null);
            setBorder(new EmptyBorder(0,0,4,8));
        }
        void addRow(String title,String description,Graphic visual){
            JPanel row=surface(Color.WHITE,LINE,17);
            row.setBorder(new EmptyBorder(12,12,12,14));row.setLayout(new BorderLayout(13,0));
            row.add(visual,BorderLayout.WEST);
            JPanel copy=new JPanel(new BorderLayout(0,5));copy.setOpaque(false);
            JTextArea titleArea=paragraph(title,17,INK);
            titleArea.setFont(titleArea.getFont().deriveFont(Font.BOLD));
            copy.add(titleArea,BorderLayout.NORTH);
            copy.add(paragraph(description,15,MUTED),BorderLayout.CENTER);
            row.add(copy,BorderLayout.CENTER);add(row);
        }
        private int rowHeight(JPanel row,int width){
            JPanel copy=(JPanel)((BorderLayout)row.getLayout()).getLayoutComponent(BorderLayout.CENTER);
            JTextArea title=(JTextArea)((BorderLayout)copy.getLayout()).getLayoutComponent(BorderLayout.NORTH);
            JTextArea body=(JTextArea)((BorderLayout)copy.getLayout()).getLayoutComponent(BorderLayout.CENTER);
            int textWidth=Math.max(60,width-26-13-108);
            title.setSize(textWidth,Short.MAX_VALUE);
            body.setSize(textWidth,Short.MAX_VALUE);
            return Math.max(100,title.getPreferredSize().height+5+body.getPreferredSize().height)+24;
        }
        private int viewportWidth(){
            if(getParent() instanceof JViewport viewport && viewport.getWidth()>0)return viewport.getWidth();
            return getWidth()>0?getWidth():760;
        }
        private int arrange(int width,boolean layout){
            int available=Math.max(200,width-8);
            int columns=available>=875?2:1;
            int cardWidth=(available-GAP*(columns-1))/columns;
            int y=0;
            for(int i=0;i<getComponentCount();i+=columns){
                int height=0;
                for(int j=0;j<columns && i+j<getComponentCount();j++)
                    height=Math.max(height,rowHeight((JPanel)getComponent(i+j),cardWidth));
                if(layout)for(int j=0;j<columns && i+j<getComponentCount();j++)
                    getComponent(i+j).setBounds(j*(cardWidth+GAP),y,cardWidth,height);
                y+=height+GAP;
            }
            return Math.max(0,y-GAP+4);
        }
        @Override public Dimension getPreferredSize(){
            int width=viewportWidth();
            return new Dimension(width,arrange(width,false));
        }
        @Override public void doLayout(){
            arrange(getWidth(),true);
        }
        public Dimension getPreferredScrollableViewportSize(){return getPreferredSize();}
        public int getScrollableUnitIncrement(Rectangle r,int o,int d){return 28;}
        public int getScrollableBlockIncrement(Rectangle r,int o,int d){return Math.max(50,r.height-40);}
        public boolean getScrollableTracksViewportWidth(){return true;}
        public boolean getScrollableTracksViewportHeight(){return false;}
    }

    @Override public void doLayout(){
        heading.setFont(heading.getFont().deriveFont(getWidth()<850?23f:29f));
        super.doLayout();
    }

    private static JTextArea paragraph(String text,int size,Color color){
        JTextArea a=new JTextArea(text);
        a.setFont(new Font("Segoe UI",Font.PLAIN,size));a.setForeground(color);
        a.setEditable(false);a.setOpaque(false);a.setLineWrap(true);a.setWrapStyleWord(true);
        a.setBorder(null);a.setMargin(new Insets(0,0,0,0));
        a.setFocusable(false);return a;
    }
    private static JLabel label(String text,int size,boolean bold,Color color){
        JLabel l=new JLabel(text);l.setFont(new Font("Segoe UI",bold?Font.BOLD:Font.PLAIN,size));l.setForeground(color);return l;
    }
    private static JPanel surface(Color fill,Color border,int radius){
        return new JPanel(){
            {setOpaque(false);}
            @Override protected void paintComponent(Graphics graphics){
                Graphics2D g=(Graphics2D)graphics.create();GameScreen.quality(g);
                g.setColor(fill);g.fillRoundRect(0,0,getWidth()-1,getHeight()-1,radius,radius);
                g.setColor(border);g.drawRoundRect(0,0,getWidth()-1,getHeight()-1,radius,radius);
                g.dispose();super.paintComponent(graphics);
            }
        };
    }

    private static final class NavigationButton extends JButton {
        NavigationButton(String caption){
            super(caption);setFont(new Font("Segoe UI",Font.BOLD,14));
            setOpaque(false);setContentAreaFilled(false);setBorderPainted(false);
            setBorder(new EmptyBorder(13,12,13,8));setHorizontalAlignment(LEFT);
            setFocusPainted(false);setForeground(Color.WHITE);setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }
        @Override protected void paintComponent(Graphics graphics){
            Graphics2D g=(Graphics2D)graphics.create();GameScreen.quality(g);
            if(isSelected()){
                g.setPaint(new GradientPaint(0,0,new Color(63,92,228),getWidth(),getHeight(),new Color(107,72,210)));
                g.fillRoundRect(0,0,getWidth(),getHeight(),14,14);
                g.setColor(new Color(197,217,255));g.fillRoundRect(0,8,3,getHeight()-16,3,3);
            }else if(getModel().isRollover()){
                g.setColor(new Color(56,79,121));g.fillRoundRect(0,0,getWidth(),getHeight(),14,14);
            }
            if(isFocusOwner()){g.setColor(ICE);g.drawRoundRect(1,1,getWidth()-3,getHeight()-3,13,13);}
            g.dispose();super.paintComponent(graphics);
        }
    }

    @Override protected void paintComponent(Graphics graphics){
        super.paintComponent(graphics);
        Graphics2D g=(Graphics2D)graphics.create();GameScreen.quality(g);
        if(background!=null){
            double scale=Math.max((double)getWidth()/background.getWidth(),(double)getHeight()/background.getHeight());
            int w=(int)(background.getWidth()*scale),h=(int)(background.getHeight()*scale);
            g.drawImage(background,(getWidth()-w)/2,(getHeight()-h)/2,w,h,null);
        }
        g.setColor(new Color(7,23,48,90));g.fillRect(0,0,getWidth(),getHeight());g.dispose();
    }

    /** Diagrams use the game's own square colours, board paths and actual surprise probabilities. */
    private static final class Graphic extends JComponent {
        final String kind;
        final int value;
        final SquareType square;
        final SurpriseEventType surprise;
        Graphic(String kind,int value,SquareType square){this(kind,value,square,null);}
        Graphic(SurpriseEventType event){this("surprise",event.getProbabilityPercent(),null,event);}
        private Graphic(String kind,int value,SquareType square,SurpriseEventType surprise){
            this.kind=kind;this.value=value;this.square=square;this.surprise=surprise;
            setPreferredSize(new Dimension(108,100));setMinimumSize(getPreferredSize());
            if(surprise!=null){
                setName("rulebookSurprise_"+surprise.name());
                setToolTipText(value+"% chance");
            }
        }
        @Override protected void paintComponent(Graphics graphics){
            Graphics2D g=(Graphics2D)graphics.create();GameScreen.quality(g);
            double scale=Math.min(getWidth()/108.0,getHeight()/100.0);
            g.translate((getWidth()-108*scale)/2,(getHeight()-100*scale)/2);g.scale(scale,scale);
            g.setColor(new Color(231,240,250));g.fillRoundRect(0,0,108,100,16,16);
            switch(kind){
                case "players" -> {pawn(g,36,30,BoardPanel.RED);pawn(g,72,30,BoardPanel.BLUE);pawn(g,36,70,BoardPanel.GREEN);pawn(g,72,70,BoardPanel.YELLOW);}
                case "dice" -> die(g,30,26,48,value,Color.WHITE);
                case "sixes" -> {die(g,7,28,28,6,Color.WHITE);die(g,40,28,28,6,Color.WHITE);die(g,73,28,28,6,new Color(251,197,202));g.setColor(new Color(183,57,73));g.setStroke(new BasicStroke(3));g.drawLine(75,30,99,54);g.drawLine(99,30,75,54);center(g,"3rd roll",54,79,12,MUTED);}
                case "board" -> miniBoard(g,value);
                case "formula" -> {die(g,9,20,38,4,Color.WHITE);die(g,61,20,38,1,new Color(206,222,253));center(g,"×",54,44,17,INK);center(g,"4 × (1−1) = 0",54,82,12,INK);}
                case "ultra" -> {die(g,9,20,38,2,Color.WHITE);die(g,61,20,38,6,new Color(210,176,255));center(g,"×",54,44,17,INK);center(g,"ULTRABOOST",54,82,11,PURPLE);}
                case "goal" -> {for(int i=0;i<4;i++){g.setColor(i<3?new Color(248,191,195):new Color(211,71,77));g.fillRoundRect(6+i*24,32,22,30,5,5);}pawn(g,20,46,BoardPanel.RED);center(g,"GOAL",91,51,8,Color.WHITE);center(g,"Exact roll",54,83,12,MUTED);}
                case "capture","block","blocked" -> collision(g,kind);
                case "tile" -> {
                    Color color=square==SquareType.STAR?null:square==SquareType.SURPRISE?BoardPanel.SURPRISE:BoardPanel.RED;
                    g.drawImage(GameScreen.legendSwatch(square,color),22,18,64,64,null);
                }
                case "question" -> {
                    Color color=value==1?BoardPanel.Q_EASY:value==2?BoardPanel.Q_MEDIUM:BoardPanel.Q_HARD;
                    g.drawImage(GameScreen.legendSwatch(SquareType.QUESTION,color),28,9,52,52,null);
                    center(g,"+"+value+"  /  −"+value,54,83,17,INK);
                }
                case "surprise" -> {
                    boolean reward=surprise==SurpriseEventType.GO_TO_FINISH||surprise==SurpriseEventType.EXTRA_ULTRABOOST_TURN;
                    Color accent=reward?new Color(22,138,112):PURPLE;
                    g.setColor(new Color(222,213,251));g.fillOval(23,9,62,62);
                    g.setColor(accent);g.setStroke(new BasicStroke(6,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
                    g.drawArc(28,14,52,52,90,-(int)Math.round(360*value/100.0));
                    center(g,value+"%",54,45,20,accent);
                    center(g,reward?"BONUS":"SURPRISE",54,86,10,MUTED);
                }
            }
            g.dispose();
        }
        private static void miniBoard(Graphics2D g,int rings){
            int n=15+2*rings;double cell=82.0/n,x=13,y=9;
            for(int i=0;i<rings;i++){
                g.setColor(i==0?new Color(131,155,220):new Color(157,190,239));
                for(Point p:BoardGeometry.ringPath(n,i)) g.fill(new java.awt.geom.Rectangle2D.Double(x+p.x*cell,y+p.y*cell,cell-.6,cell-.6));
            }
            g.setColor(new Color(106,157,202));
            for(Point p:BoardGeometry.innerPath(rings))g.fill(new java.awt.geom.Rectangle2D.Double(x+p.x*cell,y+p.y*cell,cell-.6,cell-.6));
            Color[] colors={BoardPanel.GREEN,BoardPanel.YELLOW,BoardPanel.RED,BoardPanel.BLUE};
            for(int i=0;i<4;i++){
                int cx=rings+(i%2)*9,cy=rings+(i/2)*9;
                g.setColor(colors[i]);g.fill(new java.awt.geom.RoundRectangle2D.Double(x+cx*cell+.5,y+cy*cell+.5,6*cell-1,6*cell-1,5,5));
            }
            g.setColor(NAVY);g.fill(new java.awt.geom.Rectangle2D.Double(x+(rings+6)*cell,y+(rings+6)*cell,cell*3,cell*3));
        }
        private static void collision(Graphics2D g,String kind){
            for(int i=0;i<3;i++){g.setColor(Color.WHITE);g.fillRoundRect(6+i*32,26,30,39,5,5);g.setColor(LINE);g.drawRoundRect(6+i*32,26,30,39,5,5);}
            if(kind.equals("capture")){
                pawn(g,21,48,BoardPanel.RED);pawn(g,85,48,BoardPanel.BLUE);
                center(g,"→",54,50,22,BLUE);center(g,"CAPTURE",54,85,11,MUTED);
            }else{
                pawn(g,49,44,BoardPanel.BLUE);pawn(g,61,48,BoardPanel.BLUE);
                if(kind.equals("blocked")){pawn(g,20,48,BoardPanel.RED);center(g,"×",84,50,25,new Color(192,56,73));}
                center(g,"DOUBLE BLOCK",54,85,10,MUTED);
            }
        }
        private static void pawn(Graphics2D g,int x,int y,Color tint){
            g.setColor(tint.darker());g.fillOval(x-11,y-2,22,13);
            g.setColor(tint);g.fillOval(x-8,y-13,16,18);
            g.setColor(new Color(255,255,255,155));g.fillOval(x-4,y-10,6,5);
        }
        private static void die(Graphics2D g,int x,int y,int size,int face,Color body){
            g.setColor(body);g.fillRoundRect(x,y,size,size,9,9);
            g.setColor(new Color(164,185,217));g.drawRoundRect(x,y,size,size,9,9);
            int[][] dots=switch(face){
                case 1 -> new int[][]{{2,2}};
                case 2 -> new int[][]{{1,1},{3,3}};
                case 4 -> new int[][]{{1,1},{3,1},{1,3},{3,3}};
                default -> new int[][]{{1,1},{3,1},{1,2},{3,2},{1,3},{3,3}};
            };
            g.setColor(INK);int r=Math.max(4,size/7);
            for(int[] d:dots)g.fillOval(x+d[0]*size/4-r/2,y+d[1]*size/4-r/2,r,r);
        }
        private static void center(Graphics2D g,String text,int x,int y,int size,Color color){
            g.setFont(new Font("Segoe UI",Font.BOLD,size));g.setColor(color);
            g.drawString(text,x-g.getFontMetrics().stringWidth(text)/2,y);
        }
    }
}
