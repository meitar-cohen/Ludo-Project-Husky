package View;

import Controller.TutorialController;
import Controller.TutorialSnapshot;
import Controller.TutorialSnapshot.Action;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.image.BufferedImage;

/**
 * Home choice and hands-on training UI. The controller, not the visual layout,
 * owns the allowed action and the result of each exercise.
 */
public final class AcademyPanel extends JPanel {
    private static final Color ICE=new Color(190,230,255), WHITE=new Color(244,250,255);
    private final BufferedImage background=RoomClip.picture("academy.png");
    private final CardLayout cards=new CardLayout();
    private final JPanel pages=new JPanel(cards);
    private TutorialController tutorial;
    private final AcademyBoardPanel board=new AcademyBoardPanel(this::selectPawn);
    private final JProgressBar progressBar=new JProgressBar();
    private final JLabel module=label("",14,true,ICE);
    private final JLabel completionCount=label("",20,true,ICE);
    private final JLabel progress=label("",14,true,ICE), title=label("",26,true,WHITE);
    private final JLabel instruction=label("",17,false,WHITE), outcome=label("",15,true,new Color(255,215,118));
    private final JLabel turn=label("",13,true,ICE);
    private final DieView die=new DieView(), boost=new DieView();
    private final CardLayout exerciseCards=new CardLayout();
    private final JPanel exerciseArea=new JPanel(exerciseCards);
    private final JPanel boostArea=new JPanel(new BorderLayout());
    private final JPanel dicePair=new JPanel(new GridLayout(1,0,8,0));
    private final JLabel boostTitle=label("BOOST DIE",12,true,ICE);
    private final JLabel stepTitle=label("STEP DIE",12,true,ICE);
    private final JLabel surpriseCaption=label("",15,true,ICE);
    private final JLabel equation=label("",16,true,ICE);
    private final JLabel questionText=label("",16,true,WHITE);
    private final JButton[] answerButtons=new JButton[4];
    private final JButton roll=button("Roll Dice",true), next=button("Next",true),
            previous=button("Previous",false), retry=button("Retry",false);

    public AcademyPanel(Runnable showRules,Runnable close) {
        super(new BorderLayout());
        setBackground(new Color(9,26,55));
        pages.setOpaque(false);
        pages.add(menu(showRules,close),"menu");
        pages.add(practice(close),"practice");
        pages.add(completion(close),"complete");
        add(pages,BorderLayout.CENTER);
        cards.show(pages,"menu");
    }

    private JPanel menu(Runnable showRules,Runnable close) {
        JPanel root=new JPanel(new GridBagLayout());
        root.setOpaque(false);
        JPanel text=new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text,BoxLayout.Y_AXIS));
        text.setBorder(new EmptyBorder(18,26,18,26));
        JLabel brand=label("HUSKY ACADEMY",39,true,WHITE);
        JLabel subtitle=label("Learn to play, your way.",21,false,ICE);
        for(JLabel l:new JLabel[]{brand,subtitle}) {l.setAlignmentX(Component.LEFT_ALIGNMENT);text.add(l);}
        text.add(Box.createVerticalStrut(30));
        text.add(choice("Interactive Tutorial","Practice moves and discover the rules step by step.",
                "Start Tutorial",this::startTutorial,true));
        text.add(Box.createVerticalStrut(15));
        text.add(choice("Game Rulebook","Read the rules at your own pace.",
                "Read Rules",showRules,false));
        text.add(Box.createVerticalStrut(19));
        JButton back=button("Back to Main Menu",false);back.setAlignmentX(Component.LEFT_ALIGNMENT);
        back.addActionListener(e->close.run());text.add(back);
        GridBagConstraints left=new GridBagConstraints();
        left.gridx=0;left.gridy=0;left.weightx=.64;left.weighty=1;
        left.fill=GridBagConstraints.BOTH;left.anchor=GridBagConstraints.WEST;
        root.add(text,left);
        GridBagConstraints right=new GridBagConstraints();
        right.gridx=1;right.gridy=0;right.weightx=.36;right.fill=GridBagConstraints.BOTH;
        JPanel blank=new JPanel(new BorderLayout());blank.setOpaque(false);
        JPanel topRight=new JPanel(new FlowLayout(FlowLayout.RIGHT,0,0));topRight.setOpaque(false);
        topRight.setBorder(new EmptyBorder(14,0,0,22));
        topRight.add(closeButton(close,"academyMenuClose"));
        blank.add(topRight,BorderLayout.NORTH);root.add(blank,right);
        return root;
    }

    private JPanel choice(String header,String body,String caption,Runnable go,boolean primary) {
        JPanel card=glass();card.setLayout(new BorderLayout(14,12));
        JPanel copy=new JPanel();copy.setOpaque(false);copy.setLayout(new BoxLayout(copy,BoxLayout.Y_AXIS));
        copy.add(label(header,24,true,WHITE));copy.add(Box.createVerticalStrut(5));
        copy.add(label("<html>"+body+"</html>",14,false,ICE));
        card.add(copy,BorderLayout.CENTER);
        JButton action=button(caption,primary);action.setName(primary?"startTutorial":"readRules");
        action.addActionListener(e->go.run());card.add(action,BorderLayout.EAST);
        card.setAlignmentX(Component.LEFT_ALIGNMENT);card.setMaximumSize(new Dimension(660,140));
        return card;
    }

    private JPanel practice(Runnable close) {
        JPanel root=new JPanel(new BorderLayout(18,10));root.setOpaque(false);
        root.setBorder(new EmptyBorder(14,22,14,22));
        JPanel header=new JPanel(new BorderLayout());header.setOpaque(false);
        header.add(label("HUSKY ACADEMY",24,true,WHITE),BorderLayout.WEST);
        module.setHorizontalAlignment(SwingConstants.CENTER);
        module.setName("academyModule");
        JPanel lessonHeader=new JPanel(new BorderLayout(0,3));
        lessonHeader.setOpaque(false);
        lessonHeader.setBorder(new EmptyBorder(3,22,6,22));
        lessonHeader.add(module,BorderLayout.CENTER);
        lessonHeader.add(progressBar,BorderLayout.SOUTH);
        header.add(lessonHeader,BorderLayout.CENTER);
        JButton menu=button("Academy Menu",false);menu.addActionListener(e->cards.show(pages,"menu"));
        JPanel navigation=new JPanel();navigation.setOpaque(false);
        navigation.setLayout(new BoxLayout(navigation,BoxLayout.X_AXIS));
        navigation.add(menu);navigation.add(Box.createHorizontalStrut(8));
        navigation.add(closeButton(close,"academyPracticeClose"));
        header.add(navigation,BorderLayout.EAST);root.add(header,BorderLayout.NORTH);
        root.add(board,BorderLayout.CENTER);
        JPanel controls=glass();controls.setPreferredSize(new Dimension(352,490));
        controls.setLayout(new BorderLayout(0,10));
        JPanel copy=new JPanel();copy.setOpaque(false);copy.setLayout(new GridBagLayout());
        GridBagConstraints line=new GridBagConstraints();
        line.gridx=0;line.weightx=1;line.fill=GridBagConstraints.HORIZONTAL;
        line.anchor=GridBagConstraints.NORTHWEST;
        progressBar.setName("academyProgressBar");
        progressBar.setForeground(new Color(92,173,255));
        progressBar.setBackground(new Color(39,63,95));
        progressBar.setBorderPainted(false);
        progressBar.setPreferredSize(new Dimension(260,7));
        JLabel[] lines={progress,title,instruction,turn,outcome};
        for(int i=0;i<lines.length;i++){
            line.gridy=i;line.insets=new Insets(0,0,i==lines.length-1?0:8,0);
            copy.add(lines[i],line);
        }
        controls.add(copy,BorderLayout.NORTH);
        exerciseArea.setOpaque(false);
        JPanel dice=new JPanel(new BorderLayout(0,4));dice.setOpaque(false);
        dicePair.setOpaque(false);
        JPanel stepArea=new JPanel(new BorderLayout());stepArea.setOpaque(false);
        stepTitle.setHorizontalAlignment(SwingConstants.CENTER);
        stepArea.add(stepTitle,BorderLayout.NORTH);stepArea.add(die,BorderLayout.CENTER);
        boostArea.setOpaque(false);
        boostTitle.setHorizontalAlignment(SwingConstants.CENTER);
        boostArea.add(boostTitle,BorderLayout.NORTH);boostArea.add(boost,BorderLayout.CENTER);
        dicePair.add(stepArea);dice.add(dicePair,BorderLayout.CENTER);
        equation.setHorizontalAlignment(SwingConstants.CENTER);dice.add(equation,BorderLayout.SOUTH);
        exerciseArea.add(dice,"dice");
        JPanel questionPanel=new JPanel(new BorderLayout(0,8));questionPanel.setOpaque(false);
        questionPanel.add(questionText,BorderLayout.NORTH);
        JPanel answers=new JPanel(new GridLayout(4,1,4,5));answers.setOpaque(false);
        for(int i=0;i<answerButtons.length;i++) {
            int option=i;
            JButton answer=button("",false);
            answer.setName("academyAnswer"+i);
            answer.setFont(new Font("Segoe UI",Font.BOLD,13));
            answer.setBorder(new EmptyBorder(5,6,5,6));
            answer.addActionListener(e->{if(tutorial.answerQuestion(option))refresh();});
            answers.add(answer);answerButtons[i]=answer;
        }
        questionPanel.add(answers,BorderLayout.CENTER);exerciseArea.add(questionPanel,"question");
        JPanel surpriseCard=new JPanel(new BorderLayout(0,6));surpriseCard.setOpaque(false);
        surpriseCard.add(new SurpriseBadge(),BorderLayout.CENTER);
        surpriseCaption.setHorizontalAlignment(SwingConstants.CENTER);
        surpriseCard.add(surpriseCaption,BorderLayout.SOUTH);
        exerciseArea.add(surpriseCard,"surprise");
        controls.add(exerciseArea,BorderLayout.CENTER);
        JPanel actions=new JPanel(new GridLayout(2,2,8,8));actions.setOpaque(false);
        roll.setName("academyRoll");next.setName("academyNext");
        roll.setBorder(new EmptyBorder(11,6,11,6));
        previous.setName("academyPrevious");retry.setName("academyRetry");
        roll.addActionListener(e->{
            boolean changed=switch(tutorial.snapshot().action()){
                case REVEAL_SURPRISE -> tutorial.revealSurprise();
                case ROLL_OPPONENT_DIE -> tutorial.rollOpponentDie();
                case PLAY_PARTNER_TURN -> tutorial.playPartnerTurn();
                default -> tutorial.roll();
            };
            if(changed) refresh();
        });
        next.addActionListener(e->{if(tutorial.next())refresh();});
        previous.addActionListener(e->{if(tutorial.previous())refresh();});
        retry.addActionListener(e->{tutorial.retry();refresh();});
        actions.add(roll);actions.add(next);actions.add(previous);actions.add(retry);
        controls.add(actions,BorderLayout.SOUTH);root.add(controls,BorderLayout.EAST);
        return root;
    }

    /** Separate celebration page, reached only after the final required action. */
    private JPanel completion(Runnable close){
        JPanel root=new JPanel(new GridBagLayout());
        root.setOpaque(false);
        JPanel card=glass();card.setPreferredSize(new Dimension(490,480));
        card.setLayout(new BoxLayout(card,BoxLayout.Y_AXIS));
        JPanel seal=new JPanel(){
            @Override protected void paintComponent(Graphics graphics){
                Graphics2D g=(Graphics2D)graphics.create();GameScreen.quality(g);
                int size=Math.min(getWidth(),getHeight())-10;
                int x=(getWidth()-size)/2,y=(getHeight()-size)/2;
                g.setColor(new Color(250,214,118,55));g.fillOval(x-5,y-5,size+10,size+10);
                g.setPaint(new GradientPaint(x,y,new Color(255,237,159),x+size,y+size,new Color(222,160,50)));
                g.fillOval(x,y,size,size);
                g.setStroke(new BasicStroke(3));g.setColor(new Color(255,249,214));
                g.drawOval(x+5,y+5,size-10,size-10);
                g.setColor(new Color(96,59,17));
                g.setStroke(new BasicStroke(8,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
                g.drawLine(x+size*27/100,y+size*51/100,x+size*44/100,y+size*68/100);
                g.drawLine(x+size*44/100,y+size*68/100,x+size*73/100,y+size*34/100);
                g.dispose();
            }
        };
        seal.setOpaque(false);seal.setPreferredSize(new Dimension(120,120));
        seal.setMaximumSize(new Dimension(120,120));seal.setAlignmentX(Component.CENTER_ALIGNMENT);
        card.add(seal);card.add(Box.createVerticalStrut(13));
        JLabel heading=label("Training complete!",32,true,WHITE);
        heading.setAlignmentX(Component.CENTER_ALIGNMENT);heading.setName("academyCompletionTitle");
        card.add(heading);card.add(Box.createVerticalStrut(8));
        completionCount.setName("academyCompletionCount");
        completionCount.setHorizontalAlignment(SwingConstants.CENTER);
        completionCount.setPreferredSize(new Dimension(330,30));
        completionCount.setMinimumSize(new Dimension(330,30));
        completionCount.setMaximumSize(new Dimension(330,30));
        completionCount.setAlignmentX(Component.CENTER_ALIGNMENT);card.add(completionCount);
        card.add(Box.createVerticalStrut(14));
        JLabel detail=label("<html><div style='text-align:center;width:330px'>You practised dice, movement, protection, questions, surprises and reaching the goal.</div></html>",16,false,WHITE);
        detail.setAlignmentX(Component.CENTER_ALIGNMENT);card.add(detail);
        card.add(Box.createVerticalGlue());
        JButton home=button("Back to Main Menu",true);
        home.setName("academyCompletionHome");home.addActionListener(e->close.run());
        JButton again=button("Practice again",false);
        again.setName("academyCompletionRestart");again.addActionListener(e->startTutorial());
        JButton menu=button("Academy Menu",false);
        menu.setName("academyCompletionMenu");menu.addActionListener(e->cards.show(pages,"menu"));
        for(JButton b:new JButton[]{home,again,menu}){
            b.setAlignmentX(Component.CENTER_ALIGNMENT);
            b.setMaximumSize(new Dimension(330,42));
            card.add(b);card.add(Box.createVerticalStrut(6));
        }
        GridBagConstraints c=new GridBagConstraints();c.gridx=0;c.gridy=0;
        c.insets=new Insets(15,15,15,15);root.add(card,c);
        return root;
    }

    private void startTutorial() {
        tutorial=new TutorialController();
        cards.show(pages,"practice");refresh();
    }

    private void selectPawn(int player,int slot) {
        if(tutorial!=null && (tutorial.snapshot().action()==Action.SELECT_OPPONENT
                ?tutorial.chooseOpponentPawn(player,slot):tutorial.selectPawn(player,slot))) refresh();
    }

    private void refresh() {
        TutorialSnapshot s=tutorial.snapshot();
        board.update(s);
        progressBar.setMaximum(s.lessonCount());
        progressBar.setValue(s.action()==Action.FINISHED?s.lessonCount():
                s.lessonIndex()+(s.action()==Action.CONTINUE?1:0));
        progressBar.getAccessibleContext().setAccessibleName(progressBar.getValue()+" of "+s.lessonCount()+" exercises completed");
        module.setText(s.lesson().module());
        boolean opponentRoll=s.action()==Action.ROLL_OPPONENT_DIE || s.opponentDie()>0;
        boolean ultra=s.ultraBoostPending() || s.ultraBoostUsed();
        die.value=opponentRoll?s.opponentDie():s.stepDie();die.repaint();
        stepTitle.setText(opponentRoll?"NORMAL DIE":s.action()==Action.PLAY_PARTNER_TURN?"BLUE STEP DIE":"STEP DIE");
        boost.value=s.boostDie();boost.ultra=ultra;boost.repaint();
        if(s.lesson().rings()>0 && !opponentRoll) {
            if(boostArea.getParent()!=dicePair) dicePair.add(boostArea);
            boostTitle.setText(ultra?"ULTRABOOST (1–6)":s.lesson().rings()==1?"BOOST DIE (1–3)":"BOOST DIE (1–6)");
            boostTitle.setForeground(ultra?new Color(231,188,255):ICE);
        } else dicePair.remove(boostArea);
        equation.setText(opponentRoll?(s.opponentDie()>0?"Round up ("+s.opponentDie()+" / 2) = "+((s.opponentDie()+1)/2):"")
                :s.boostDie()>0?s.stepDie()+" × ("+s.boostDie()+" − 1) = "+s.rolledSteps():"");
        if(s.lesson()==Enums.TutorialLesson.HOME_OVERSHOOT || s.lesson()==Enums.TutorialLesson.HOME_EXACT_FINISH)
            equation.setText(s.stepDie()>0?"Home path: step die = "+s.stepDie():"Only the step die counts here");
        if(s.question()!=null) {
            questionText.setText(wrapped(s.question().text()));
            for(int i=0;i<4;i++) {
                answerButtons[i].setText(s.question().options().get(i));answerButtons[i].setEnabled(true);
            }
            exerciseCards.show(exerciseArea,"question");
        } else {
            for(JButton answer:answerButtons) answer.setEnabled(false);
            if(s.action()==Action.REVEAL_SURPRISE || s.action()==Action.SELECT_OPPONENT) {
                surpriseCaption.setText(s.action()==Action.REVEAL_SURPRISE?"SURPRISE SQUARE":"SELECT BLUE PAWN");
                exerciseCards.show(exerciseArea,"surprise");
            } else exerciseCards.show(exerciseArea,"dice");
        }
        progress.setText("EXERCISE "+(s.lessonIndex()+1)+" OF "+s.lessonCount()
                +(s.revealedSurprise()!=null?"  •  "+s.revealedSurprise().getProbabilityPercent()+"% in game":""));
        title.setText(wrapped(switch(s.lesson()) {
            case ROLL_DICE -> "Roll the step die";
            case LEAVE_CASTLE -> "Bring a pawn out";
            case MOVE_PAWN -> "Move your pawn";
            case THREE_SIXES -> "Three sixes in a row";
            case CAPTURE -> "Capture an opponent";
            case STAR_PROTECTION -> "Safe star squares";
            case OWN_ARROW_PROTECTION -> "Own-colour arrows";
            case OTHER_ARROW_CAPTURE -> "Other-colour arrows";
            case DOUBLE_BLOCK -> "Double Block";
            case BLOCK_CHOOSE_ANOTHER -> "Choose a free pawn";
            case MEDIUM_BOOST -> "Medium: Boost die";
            case HARD_BOOST -> "Hard: Boost die";
            case ZERO_BOOST -> "Boost equals one";
            case QUESTION_EASY -> "Easy question";
            case QUESTION_MEDIUM -> "Medium question";
            case QUESTION_HARD -> "Hard question";
            case MEDIUM_ARROW -> "Medium: enter inner route";
            case HARD_OUTER_ARROW -> "Hard: enter middle route";
            case HARD_MIDDLE_ARROW -> "Hard: enter inner route";
            case ENTER_HOME -> "Enter your home path";
            case HOME_OVERSHOOT -> "Too many steps";
            case HOME_EXACT_FINISH -> "Reach the goal";
            case SURPRISE_FINISH,SURPRISE_OPPONENT,SURPRISE_CASTLE,SURPRISE_BACK_THREE,SURPRISE_SKIP,SURPRISE_ULTRABOOST ->
                s.revealedSurprise()==null?"Discover a surprise":switch(s.revealedSurprise()) {
                    case GO_TO_FINISH -> "Instant finish";
                    case MOVE_OPPONENT_BACK -> "Opponent movement";
                    case BACK_TO_CASTLE -> "Return to castle";
                    case BACK_3_SQUARES -> "Back 3 squares";
                    case LOSE_NEXT_TURN -> "Skip next turn";
                    case EXTRA_ULTRABOOST_TURN -> "UltraBoost bonus";
                };
        }));
        String prompt=switch(s.action()) {
            case ROLL -> s.ultraBoostPending()?"Roll again with the 6-sided UltraBoost instead of the usual 3-sided Boost."
                    :s.consecutiveSixes()>0
                    ?"You earned another roll. Press Roll Dice again."
                    :switch(s.lesson()) {
                        case CAPTURE -> "Roll the die to reach the blue pawn on a regular square.";
                        case STAR_PROTECTION -> "The blue pawn is standing on a safe star. Roll the die.";
                        case OWN_ARROW_PROTECTION -> "Blue is standing on its own blue arrow. Roll the die.";
                        case OTHER_ARROW_CAPTURE -> "Blue is standing on a green arrow, not its own colour. Roll the die.";
                        case DOUBLE_BLOCK -> "Two blue pawns share a square. Roll the die to approach their block.";
                        case BLOCK_CHOOSE_ANOTHER -> "One red pawn is blocked, but the other has a clear route. Roll the die.";
                        case MEDIUM_BOOST -> "Medium uses a step die (1–6) and a Boost die (1–3). Roll both.";
                        case HARD_BOOST -> "Hard uses a step die (1–6) and a Boost die (1–6). Roll both.";
                        case ZERO_BOOST -> "Roll both dice to see what happens when Boost is 1.";
                        case QUESTION_EASY,QUESTION_MEDIUM,QUESTION_HARD -> "Land on the coloured question square. Answer to move forward or backward.";
                        case SURPRISE_FINISH,SURPRISE_OPPONENT,SURPRISE_CASTLE,SURPRISE_BACK_THREE,SURPRISE_SKIP,SURPRISE_ULTRABOOST ->
                            "Roll and land on the purple (!) square to discover an effect.";
                        case MEDIUM_ARROW,HARD_OUTER_ARROW,HARD_MIDDLE_ARROW ->
                            "Red is two steps before its matching arrow. Roll both dice and follow the highlighted route inward.";
                        case ENTER_HOME -> "Red is near the end of the inner route. Roll both dice to enter the private red path.";
                        case HOME_OVERSHOOT -> "Only two steps remain. Roll the dice and see why a roll of 4 cannot finish the pawn.";
                        case HOME_EXACT_FINISH -> "Three red pawns have finished. The last needs exactly two steps. Roll the dice.";
                        default -> "Press Roll Dice to see what happens in this exercise.";
                    };
            case SELECT_PAWN -> s.outcome()==TutorialSnapshot.Outcome.SELECT_CASTLE_PAWN
                    ?"You rolled a 6! Click the highlighted red pawn in the castle."
                    :s.lesson()==Enums.TutorialLesson.DOUBLE_BLOCK
                        ?"Click the highlighted red pawn. Watch where it stops before the two blue pawns."
                        :s.lesson()==Enums.TutorialLesson.BLOCK_CHOOSE_ANOTHER
                            ?"Select the highlighted red pawn with a free route. You must use the full roll if possible."
                            :"Click the highlighted red pawn. The golden squares show its route.";
            case ANSWER_QUESTION -> "Answer to move "+(s.lesson().questionDifficulty().equals("easy")?1:s.lesson().questionDifficulty().equals("medium")?2:3)+" square(s).";
            case REVEAL_SURPRISE -> "You landed on a surprise square. Reveal the practice result.";
            case SELECT_OPPONENT -> "Click either highlighted blue pawn on the board.";
            case ROLL_OPPONENT_DIE -> "Roll one die. Blue moves back half, rounded up.";
            case PLAY_PARTNER_TURN -> "Play Blue's turn and watch whose turn comes next.";
            case CONTINUE -> s.lessonIndex()+1==s.lessonCount()?"Select Finish to complete your training.":"Select Next to try the next exercise.";
            case FINISHED -> "You completed the available practice exercises. Return to Academy Menu or practise again.";
        };
        instruction.setText(wrapped(prompt));
        turn.setText(s.gameComplete()?"Practice game complete":(s.currentPlayer()==0?"Current player: Red (you)":"Current player: Blue")
                +(s.skipPending()?" • Red skips next":""));
        outcome.setText(wrapped(switch(s.outcome()) {
            case NEED_SIX -> "No pawn is on the board. You need a 6 to leave the castle; the turn passes.";
            case EXTRA_ROLL -> "A 6 earns an extra roll.";
            case MOVE_COMPLETE -> s.lesson()==Enums.TutorialLesson.BLOCK_CHOOSE_ANOTHER
                    ?"You used the full roll instead of stopping at a Double Block. Your turn ends."
                    :"Pawn moved "+s.rolledSteps()+" squares. Your turn ends.";
            case THIRD_SIX_CANCELLED -> "The third 6 is cancelled. Your pawn stays where it was, and Blue takes the turn.";
            case CAPTURED -> s.lesson()==Enums.TutorialLesson.OTHER_ARROW_CAPTURE
                    ?"An arrow protects only its own colour. Blue returns to the castle."
                    :"You landed on an opponent on a regular square. Blue returns to the castle.";
            case PROTECTED -> s.lesson()==Enums.TutorialLesson.OWN_ARROW_PROTECTION
                    ?"Blue is safe on its own arrow. Both pawns remain on the square."
                    :"The star protects both pawns. No capture occurs.";
            case BLOCK_STOP -> "A Double Block cannot be crossed or landed on. With no other move available, Red stops one square before it.";
            case ZERO_BOOST -> "Boost 1 gives zero movement. No six was rolled, so the turn passes.";
            case QUESTION_CORRECT,QUESTION_WRONG,ULTRABOOST_COMPLETE,ULTRABOOST_READY,SURPRISE_RESULT,
                ARROW_CROSSED,HOME_ENTERED,HOME_TOO_FAR,GOAL_REACHED -> s.eventFeedback();
            default -> s.eventFeedback();
        }));
        roll.setText(switch(s.action()){
            case REVEAL_SURPRISE -> "Reveal Surprise";
            case ROLL_OPPONENT_DIE -> "Roll Die";
            case PLAY_PARTNER_TURN -> "Blue's Turn";
            case ROLL -> s.ultraBoostPending()?"Roll UltraBoost":"Roll Dice";
            default -> "Roll Dice";
        });
        roll.setEnabled(s.action()==Action.ROLL || s.action()==Action.REVEAL_SURPRISE
                || s.action()==Action.ROLL_OPPONENT_DIE || s.action()==Action.PLAY_PARTNER_TURN);
        next.setEnabled(s.action()==Action.CONTINUE);
        next.setText(s.lessonIndex()+1==s.lessonCount()?"Finish":"Next");
        previous.setEnabled(s.lessonIndex()>0);
        retry.setEnabled(s.action()!=Action.FINISHED);
        if(s.action()==Action.FINISHED){
            completionCount.setText(s.lessonCount()+" / "+s.lessonCount()+" exercises completed");
            cards.show(pages,"complete");
        }
        revalidate();repaint();
    }

    private static String wrapped(String text) {
        return "<html><div style='width: 260px'>"+text+"</div></html>";
    }
    private static JLabel label(String value,int size,boolean bold,Color color) {
        JLabel l=new JLabel(value);l.setFont(new Font("Segoe UI",bold?Font.BOLD:Font.PLAIN,size));
        l.setForeground(color);return l;
    }
    private static JButton button(String caption,boolean primary) {
        ModernButton b=new ModernButton(caption,primary?ModernButton.Style.PRIMARY:ModernButton.Style.SECONDARY);
        b.setFont(new Font("Segoe UI",Font.BOLD,15));return b;
    }
    private static JButton closeButton(Runnable close,String name) {
        ModernButton button=new ModernButton("",ModernButton.Style.DANGER);
        button.setName(name);
        button.setIcon(new CloseIcon());
        button.setBorder(new EmptyBorder(0,0,0,0));
        button.setPreferredSize(new Dimension(48,42));
        button.setMinimumSize(new Dimension(48,42));
        button.setMaximumSize(new Dimension(48,42));
        button.setToolTipText("Close Academy and return to main menu");
        button.getAccessibleContext().setAccessibleName("Close Academy");
        button.addActionListener(e->close.run());
        return button;
    }
    /** An icon rather than a font glyph, so font metrics and DPI cannot abbreviate X to "...". */
    private static final class CloseIcon implements Icon {
        @Override public int getIconWidth(){return 17;}
        @Override public int getIconHeight(){return 17;}
        @Override public void paintIcon(Component component, Graphics graphics,int x,int y) {
            Graphics2D g=(Graphics2D)graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(component.getForeground());
            g.setStroke(new BasicStroke(2.6f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            g.drawLine(x+3,y+3,x+14,y+14);
            g.drawLine(x+14,y+3,x+3,y+14);
            g.dispose();
        }
    }
    private static JPanel glass() {
        JPanel panel=new JPanel() {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g=(Graphics2D)graphics.create();GameScreen.quality(g);
                g.setColor(new Color(8,25,53,229));g.fillRoundRect(0,0,getWidth(),getHeight(),24,24);
                g.setColor(new Color(122,183,227,170));g.drawRoundRect(0,0,getWidth()-1,getHeight()-1,24,24);
                g.dispose();super.paintComponent(graphics);
            }
        };
        panel.setOpaque(false);panel.setBorder(new EmptyBorder(16,18,16,18));return panel;
    }
    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g=(Graphics2D)graphics.create();GameScreen.quality(g);
        if(background!=null) {
            double scale=Math.max((double)getWidth()/background.getWidth(),(double)getHeight()/background.getHeight());
            int w=(int)(background.getWidth()*scale),h=(int)(background.getHeight()*scale);
            g.drawImage(background,(getWidth()-w)/2,(getHeight()-h)/2,w,h,null);
        }
        g.dispose();
    }
    /** An independent practice marker, styled like the game's purple surprise square. */
    private static final class SurpriseBadge extends JPanel {
        SurpriseBadge(){setOpaque(false);}
        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g=(Graphics2D)graphics.create();GameScreen.quality(g);
            int d=Math.min(130,Math.min(getWidth()-14,getHeight()-14));
            if(d<=0){g.dispose();return;}
            int x=(getWidth()-d)/2,y=(getHeight()-d)/2;
            g.setColor(new Color(178,120,255,55));g.fillRoundRect(x-7,y-7,d+14,d+14,28,28);
            g.setPaint(new GradientPaint(x,y,new Color(203,155,255),x+d,y+d,new Color(106,58,193)));
            g.fillRoundRect(x,y,d,d,24,24);
            g.setColor(new Color(255,241,255));g.setStroke(new BasicStroke(2));g.drawRoundRect(x+2,y+2,d-4,d-4,24,24);
            g.setFont(new Font("Segoe UI",Font.BOLD,Math.max(12,d*2/3)));
            FontMetrics fm=g.getFontMetrics();
            g.drawString("!",x+(d-fm.stringWidth("!"))/2,y+(d-fm.getHeight())/2+fm.getAscent());
            g.dispose();
        }
    }

    private static final class DieView extends JPanel {
        int value;
        boolean ultra;
        DieView(){setOpaque(false);setPreferredSize(new Dimension(100,104));}
        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g=(Graphics2D)graphics.create();GameScreen.quality(g);
            int d=Math.min(106,Math.min(getWidth()-12,getHeight()-12));
            if(d<=0){g.dispose();return;}
            int x=(getWidth()-d)/2,y=(getHeight()-d)/2;
            g.setColor(ultra?new Color(207,144,255,100):new Color(116,198,255,65));g.fillRoundRect(x-5,y-5,d+10,d+10,24,24);
            g.setPaint(new GradientPaint(x,y,Color.WHITE,x+d,y+d,ultra?new Color(199,154,250):new Color(165,207,244)));
            g.fillRoundRect(x,y,d,d,19,19);
            g.setColor(new Color(14,37,78));
            if(value==0){g.setFont(new Font("Segoe UI",Font.BOLD,d/2));g.drawString("?",x+d/3,y+2*d/3);}
            else {
                int[][] positions=switch(value){
                    case 1->new int[][]{{2,2}};
                    case 2->new int[][]{{1,1},{3,3}};
                    case 3->new int[][]{{1,1},{2,2},{3,3}};
                    case 4->new int[][]{{1,1},{3,1},{1,3},{3,3}};
                    case 5->new int[][]{{1,1},{3,1},{2,2},{1,3},{3,3}};
                    default->new int[][]{{1,1},{3,1},{1,2},{3,2},{1,3},{3,3}};
                };
                int r=d/7;
                for(int[] p:positions)g.fillOval(x+p[0]*d/4-r/2,y+p[1]*d/4-r/2,r,r);
            }
            g.dispose();
        }
    }
}
