package com.catur.injected;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.MotionEvent;
import android.os.SystemClock;
import android.widget.Button;
import android.app.AlertDialog;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.ArrayList;
import java.util.List;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Injected native Chess.com panel. It lives in the Chess.com Activity decor tree. */
public final class ChessComInjectedPanel {
    private static final int BG = Color.rgb(19, 23, 31);
    private static final int SURFACE = Color.rgb(31, 37, 48);
    private static final int TEXT = Color.rgb(239, 243, 249);
    private static final int MUTED = Color.rgb(155, 166, 183);
    private static final int ACCENT = Color.rgb(100, 210, 160);
    private static final Map<Activity, Panel> PANELS = new WeakHashMap<>();
    private ChessComInjectedPanel() {}

    public static void capture(View board, String fen) {
        if (board == null || fen == null || !validFen(fen)) return;
        Activity activity = activity(board.getContext());
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        activity.runOnUiThread(() -> panel(activity).position(board, fen));
    }

    public static void gameFinished(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        String pgn = readGamePgn(activity);
        activity.runOnUiThread(() -> panel(activity).finished(pgn));
    }

    /** Reads the same native move list Chess.com uses for its own Game Over PGN. */
    private static String readGamePgn(Activity activity) {
        try {
            Field boardField = null;
            for (Class<?> type = activity.getClass(); type != null && boardField == null; type = type.getSuperclass()) {
                try { boardField = type.getDeclaredField("c0"); } catch (NoSuchFieldException ignored) { }
            }
            if (boardField == null) return null;
            boardField.setAccessible(true);
            Object board = boardField.get(activity);
            if (board == null) return null;
            Method historyMethod = board.getClass().getMethod("getMovesHistory");
            Object history = historyMethod.invoke(board);
            if (!(history instanceof Iterable)) return null;
            Class<?> serializer = Class.forName("com.chess.coach.presentation.g");
            Method toPgn = serializer.getDeclaredMethod("G", Iterable.class);
            toPgn.setAccessible(true);
            Object result = toPgn.invoke(null, history);
            String pgn = result == null ? null : result.toString();
            return pgn == null || pgn.trim().isEmpty() ? null : pgn;
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static void activityDestroyed(Activity activity) {
        synchronized (PANELS) { Panel p = PANELS.remove(activity); if (p != null) p.detach(); }
    }

    private static Panel panel(Activity a) {
        synchronized (PANELS) {
            Panel p = PANELS.get(a);
            if (p == null) { p = new Panel(a); PANELS.put(a, p); }
            return p;
        }
    }

    private static Activity activity(Context c) {
        while (c instanceof android.content.ContextWrapper) {
            if (c instanceof Activity) return (Activity)c;
            c = ((android.content.ContextWrapper)c).getBaseContext();
        }
        return c instanceof Activity ? (Activity)c : null;
    }

    private static boolean validFen(String fen) {
        String[] f = fen.trim().split("\\s+");
        if (f.length != 6 || f[0].split("/", -1).length != 8) return false;
        int wk = 0, bk = 0;
        for (String rank : f[0].split("/")) {
            int n = 0;
            for (int i=0;i<rank.length();i++) {
                char c=rank.charAt(i);
                if (c>='1' && c<='8') n += c-'0';
                else if ("prnbqkPRNBQK".indexOf(c)>=0) { n++; if(c=='K')wk++; if(c=='k')bk++; }
                else return false;
            }
            if(n!=8)return false;
        }
        return wk==1 && bk==1 && (f[1].equals("w")||f[1].equals("b"))
                && (f[2].matches("-|K?Q?k?q?") ) && (f[3].equals("-")||f[3].matches("[a-h][36]"));
    }

    private static final class Panel {
        final Activity a; final FrameLayout decor; final LinearLayout root, body, header;
        final TextView status, fenView, eval, best, pv, tabLabel, report, openingView;
        final Button analyse, auto, human;
        boolean expanded=true, gameEnded=false, uciSeen=false, ready=false, batchRunning=false, autoMoveRequested=false; String fen="", autoMoveFen="", profile="Balanced", pgn=""; int depth=14, skillLevel=10, analysisIndex=0, currentScoreWhite=0; final List<String> positions=new ArrayList<>(); final List<Integer> evaluations=new ArrayList<>(); final List<String> bestMoves=new ArrayList<>(); final List<String> sanMoves=new ArrayList<>(); WeakReference<View> boardRef=new WeakReference<>(null); EvaluationGraphView graph; StockfishWebEngine engine;
        Panel(Activity a) {
            this.a=a; decor=(FrameLayout)a.getWindow().getDecorView();
            root=new LinearLayout(a); root.setOrientation(LinearLayout.VERTICAL); root.setPadding(dp(14),dp(12),dp(14),dp(12)); root.setBackground(bg(BG,18)); root.setElevation(dp(16));
            header=new LinearLayout(a); header.setGravity(Gravity.CENTER_VERTICAL);
            TextView title=label("STOCKFISH 19 LITE",TEXT,14,true); header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
            Button collapse=button("⌄"); header.addView(collapse); root.addView(header);
            status=label("Chess.com board connected · waiting for position",MUTED,11,false); root.addView(status,top(5));
            body=new LinearLayout(a); body.setOrientation(LinearLayout.VERTICAL);
            HorizontalScrollView tabs=new HorizontalScrollView(a); tabs.setHorizontalScrollBarEnabled(false); LinearLayout tabRow=new LinearLayout(a);
            tabLabel=label("ANALYSIS",ACCENT,11,true); tabRow.addView(tab("ANALYSIS",true)); tabRow.addView(tab("HUMAN MODE",false)); tabRow.addView(tab("AUTO MOVE",false)); tabs.addView(tabRow); body.addView(tabs,top(12));
            LinearLayout metrics=new LinearLayout(a); metrics.setGravity(Gravity.CENTER_VERTICAL); eval=label("--",ACCENT,27,true); best=label("BEST MOVE  --",TEXT,12,true); metrics.addView(eval,new LinearLayout.LayoutParams(0,-2,1)); metrics.addView(best,new LinearLayout.LayoutParams(0,-2,1.6f)); body.addView(metrics,top(12));
            pv=label("PV   Engine not started",TEXT,11,false); body.addView(pv,top(8));
            openingView=label("OPENING  Waiting for game history",MUTED,10,true); body.addView(openingView,top(9));
            report=label("GAME REVIEW\nFinish a game to build the move-by-move analysis.",TEXT,11,false); report.setMaxLines(80); report.setPadding(dp(10),dp(9),dp(10),dp(9)); report.setBackground(bg(SURFACE,10)); body.addView(report,top(9));
            graph=new EvaluationGraphView(a); body.addView(graph,new LinearLayout.LayoutParams(-1,dp(76)));
            TextView reviewNote=label("Engine estimates · centipawn-loss thresholds · not official Chess.com grades",MUTED,9,false); body.addView(reviewNote,top(5));
            TextView d=label("ANALYSIS DEPTH",MUTED,10,true); body.addView(d,top(12)); SeekBar depthBar=new SeekBar(a); depthBar.setMax(25); depthBar.setProgress(12); depthBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int v,boolean u){depth=Math.max(4,v+2);}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}}); body.addView(depthBar);
            fenView=label("FEN   Waiting for board…",MUTED,9,false); fenView.setMaxLines(2); body.addView(fenView,top(7));
            LinearLayout actions=new LinearLayout(a); analyse=button("ANALYZE GAME"); actions.addView(analyse,new LinearLayout.LayoutParams(0,dp(42),1)); body.addView(actions,top(12));
            human=button("Human Mode: Balanced"); auto=button("Auto Move: Locked"); LinearLayout modes=new LinearLayout(a); modes.addView(human,new LinearLayout.LayoutParams(0,dp(40),1)); modes.addView(auto,new LinearLayout.LayoutParams(0,dp(40),1)); body.addView(modes,top(8));
            ScrollView contentScroll=new ScrollView(a); contentScroll.setFillViewport(false); contentScroll.addView(body);
            root.addView(contentScroll,new LinearLayout.LayoutParams(-1,dp(390)));
            collapse.setOnClickListener(v->{expanded=!expanded;body.setVisibility(expanded?View.VISIBLE:View.GONE);collapse.setText(expanded?"⌄":"⌃");});
            analyse.setOnClickListener(v->{if(fen.isEmpty())status.setText("No valid board position captured");else if(!gameEnded)status.setText("Analysis unlocks after the game ends or in a verified bot/practice game");else startAnalysis();});
            engine=new StockfishWebEngine(a,this::onUciLine);
            human.setOnClickListener(v->chooseProfile());
            auto.setText("AUTO MOVE"); auto.setEnabled(true); auto.setAlpha(1f); auto.setOnClickListener(v->requestAutoMove());
            FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM); int m=dp(10);lp.setMargins(m,m,m,dp(20));decor.addView(root,lp);
        }
        View tab(String name,boolean selected){TextView t=label(name,selected?ACCENT:TEXT,10,true);t.setPadding(dp(12),dp(8),dp(12),dp(8));t.setBackground(bg(selected?SURFACE:BG,10));return t;}
        void position(View board,String f){boardRef=new WeakReference<>(board);fen=f;if(!gameEnded&&(positions.isEmpty()||!positions.get(positions.size()-1).equals(f)))positions.add(f);fenView.setText("FEN   "+f);status.setText("Live board position captured · "+(gameEnded?"game ended":"game in progress")+" · "+positions.size()+" positions");}
        void chooseProfile(){
            final String[] names={"Beginner","Casual","Balanced","Club","Strong","Stockfish"};
            final int[] levels={0,4,10,14,18,20};
            new AlertDialog.Builder(a).setTitle("Human Mode · Engine strength")
                    .setSingleChoiceItems(names,java.util.Arrays.asList(names).indexOf(profile),(dialog,which)->{
                        profile=names[which];skillLevel=levels[which];human.setText("Human Mode: "+profile);
                        if(uciSeen){engine.send("stop");engine.send("setoption name Skill Level value "+skillLevel);engine.send("isready");}
                        status.setText("Engine profile set to "+profile+". Applies to post-game analysis only in this build.");dialog.dismiss();
                    }).setNegativeButton("Cancel",null).show();
        }
        void startAnalysis(){if(positions.isEmpty()&&!fen.isEmpty())positions.add(fen);if(positions.isEmpty()){status.setText("No positions recorded for this game");return;}evaluations.clear();bestMoves.clear();analysisIndex=0;batchRunning=true;ready=false;report.setText("GAME REVIEW\nPreparing "+positions.size()+" positions…");status.setText("Starting move-by-move Stockfish review…");if(uciSeen){engine.send("stop");engine.send("setoption name Threads value 1");engine.send("setoption name Hash value 32");engine.send("setoption name Skill Level value "+skillLevel);engine.send("setoption name MultiPV value 1");engine.send("isready");} }
        void onUciLine(String line){
            if(line.equals("uciok")){uciSeen=true;engine.send("setoption name Threads value 1");engine.send("setoption name Hash value 32");engine.send("setoption name Skill Level value "+skillLevel);engine.send("setoption name MultiPV value 3");engine.send("isready");return;}
            if(line.equals("readyok")){ready=true;if(autoMoveRequested){status.setText("Stockfish ready · calculating move…");engine.analyze(fen,depth);}else{status.setText("Stockfish 19 Lite ready · analysing completed game");if(batchRunning)analyzeNextPosition();}return;}
            if(line.startsWith("info ")){String[] t=line.split(" ");int d=0;String score="",variation="";for(int i=0;i<t.length;i++){if(t[i].equals("depth")&&i+1<t.length)d=parseInt(t[i+1]);if(t[i].equals("score")&&i+2<t.length){if(t[i+1].equals("cp")){int cp=parseInt(t[i+2]);score=String.format(java.util.Locale.US,"%.2f",cp/100.0);if(analysisIndex<positions.size()){String[] f=positions.get(analysisIndex).split(" ");currentScoreWhite=f.length>1&&f[1].equals("b")?-cp:cp;}}else if(t[i+1].equals("mate")){int mate=parseInt(t[i+2]);score="#"+t[i+2];if(analysisIndex<positions.size()){String[] f=positions.get(analysisIndex).split(" ");int mateCp=mate==0?0:(mate>0?10000:-10000);currentScoreWhite=f.length>1&&f[1].equals("b")?-mateCp:mateCp;}}}if(t[i].equals("pv")&&i+1<t.length){StringBuilder b=new StringBuilder();for(int j=i+1;j<t.length;j++){if(b.length()>0)b.append(' ');b.append(t[j]);}variation=b.toString();break;}}if(!score.isEmpty())eval.setText(score);if(d>0)best.setText("DEPTH  "+d);if(!variation.isEmpty())pv.setText("PV   "+variation);return;}
            if(line.startsWith("bestmove ")){String[] t=line.split(" ");String move=t.length>1?t[1]:"--";best.setText("BEST MOVE  "+move);if(autoMoveRequested){autoMoveRequested=false;if(!fen.equals(autoMoveFen)){status.setText("Auto Move cancelled: board position changed while the engine was thinking.");return;}playMoveOnBoard(move);return;}if(batchRunning){evaluations.add(currentScoreWhite);bestMoves.add(move);analysisIndex++;graph.setScores(evaluations);if(analysisIndex<positions.size()){analyzeNextPosition();}else{batchRunning=false;renderMoveReport();}}else status.setText("Post-game analysis complete");}
            if(line.startsWith("error")||line.startsWith("__ERROR__")){autoMoveRequested=false;batchRunning=false;status.setText("Engine error: "+line);}
        }
        void requestAutoMove(){
            View board=boardRef.get();
            if(gameEnded||fen.isEmpty()||board==null||!board.isShown()){
                status.setText("Auto Move needs an active, visible chessboard and a live position."); return;
            }
            new AlertDialog.Builder(a).setTitle("Auto Move")
                    .setMessage("Stockfish's top move will be sent to the Chess.com board using native board input. Make sure it is your turn before continuing.")
                    .setPositiveButton("Continue",(dialog,which)->beginAutoMove())
                    .setNegativeButton("Cancel",null).show();
        }
        void beginAutoMove(){
            autoMoveRequested=true; autoMoveFen=fen; batchRunning=false;
            status.setText("Auto Move · calculating the top move…");
            if(uciSeen){engine.send("stop");engine.send("isready");}
        }
        void playMoveOnBoard(String uci){
            if(uci==null||!uci.matches("[a-h][1-8][a-h][1-8][qrbn]?")){status.setText("Engine returned no legal move for this position.");return;}
            View board=boardRef.get();
            if(board==null||board.getWidth()<=0||board.getHeight()<=0){status.setText("Chessboard view is not ready.");return;}
            boolean flipped=false;
            try{java.lang.reflect.Method m=board.getClass().getMethod("getFlipBoard");Object v=m.invoke(board);if(v instanceof Boolean)flipped=(Boolean)v;}catch(Throwable ignored){}
            final boolean rotate=flipped;
            board.post(()->{
                if(!board.isAttachedToWindow()){status.setText("Chessboard is no longer attached.");return;}
                tapSquare(board,uci.substring(0,2),rotate);
                board.postDelayed(()->{
                    if(!board.isAttachedToWindow()){status.setText("Chessboard is no longer attached.");return;}
                    tapSquare(board,uci.substring(2,4),rotate);
                    if(uci.length()==5){
                        board.postDelayed(()->selectPromotion(board,uci.charAt(4)),180);
                    }else status.setText("Auto Move sent: "+uci+" · waiting for board confirmation");
                },90);
            });
        }
        void tapSquare(View board,String square,boolean flipped){
            int file=square.charAt(0)-'a'; int rank=square.charAt(1)-'1';
            int col=flipped?7-file:file; int row=flipped?rank:7-rank;
            float left=board.getPaddingLeft(), top=board.getPaddingTop();
            float usableW=board.getWidth()-left-board.getPaddingRight();
            float usableH=board.getHeight()-top-board.getPaddingBottom();
            float x=left+(col+.5f)*usableW/8f; float y=top+(row+.5f)*usableH/8f;
            long down=SystemClock.uptimeMillis();
            MotionEvent e1=MotionEvent.obtain(down,down,MotionEvent.ACTION_DOWN,x,y,0);
            board.dispatchTouchEvent(e1); e1.recycle();
            long up=SystemClock.uptimeMillis();
            MotionEvent e2=MotionEvent.obtain(down,up,MotionEvent.ACTION_UP,x,y,0);
            board.dispatchTouchEvent(e2); e2.recycle();
        }
        void selectPromotion(View board,char promotion){
            String wanted=promotion=='q'?"queen":promotion=='r'?"rook":promotion=='b'?"bishop":"knight";
            View rootView=a.getWindow().getDecorView(); View option=findPromotionOption(rootView,wanted);
            if(option!=null){option.performClick();status.setText("Auto Move promotion selected: "+wanted+".");}
            else status.setText("Promotion dialog opened. Select "+wanted+" to finish the move.");
        }
        View findPromotionOption(View node,String wanted){
            if(node instanceof TextView){String label=((TextView)node).getText().toString().toLowerCase(java.util.Locale.ROOT);if(label.contains(wanted))return node;}
            CharSequence desc=node.getContentDescription();if(desc!=null&&desc.toString().toLowerCase(java.util.Locale.ROOT).contains(wanted))return node;
            if(node instanceof ViewGroup){ViewGroup group=(ViewGroup)node;for(int i=0;i<group.getChildCount();i++){View found=findPromotionOption(group.getChildAt(i),wanted);if(found!=null)return found;}}
            return null;
        }
        int parseInt(String s){try{return Integer.parseInt(s);}catch(Exception e){return 0;}}
        void analyzeNextPosition(){if(!batchRunning||analysisIndex>=positions.size())return;currentScoreWhite=0;status.setText("Analysing position "+(analysisIndex+1)+" / "+positions.size());engine.analyze(positions.get(analysisIndex),depth);}
        void renderMoveReport(){
            if(sanMoves.isEmpty()||evaluations.size()!=positions.size()){
                report.setText("POSITION REVIEW\n"+positions.size()+" captured positions\nMove history unavailable; only recorded positions can be evaluated.");
                status.setText("Position review complete · move history unavailable"); return;
            }
            StringBuilder b=new StringBuilder("MOVE-BY-MOVE REVIEW · ").append(sanMoves.size()).append(" plies\n");
            int shown=0;
            for(int i=0;i<sanMoves.size()&&shown<30;i++){
                int before=evaluations.get(i), after=evaluations.get(i+1);
                boolean white=positions.get(i).split(" ")[1].equals("w");
                int loss=Math.max(0,white?before-after:after-before);
                String grade=loss<=15?"Best":loss<=50?"Excellent":loss<=100?"Good":loss<=200?"Inaccuracy":loss<=400?"Mistake":"Blunder";
                String side=white?"White":"Black";
                String bestMove=i<bestMoves.size()?bestMoves.get(i):"--";
                b.append((i/2)+1).append(i%2==0?". ":"... ").append(sanMoves.get(i)).append("  ·  ").append(grade).append("  ·  ").append(loss).append(" cp  ·  engine ").append(bestMove).append("\n");
                shown++;
            }
            if(sanMoves.size()>shown)b.append("… and ").append(sanMoves.size()-shown).append(" more plies");
            report.setText(b.toString()); graph.setScores(evaluations);
            status.setText("Game Review complete · "+sanMoves.size()+" moves classified");
        }
        void finished(String capturedPgn){
            gameEnded=true; pgn=capturedPgn; sanMoves.clear();
            if(pgn!=null){
                try{
                    com.catur.chess.PgnDocument document=com.catur.chess.PgnDocument.parse(pgn);
                    positions.clear(); positions.add(document.startFen().toFen()); positions.addAll(document.fenAfterPly());
                    sanMoves.addAll(document.sanMoves());
                    openingView.setText("OPENING  "+OpeningBook.recognize(document.uciMoves()));
                    fen=positions.get(positions.size()-1); fenView.setText("FINAL FEN  "+fen);
                    status.setText("Game finished · native PGN captured · "+sanMoves.size()+" plies");
                }catch(Exception parseError){
                    openingView.setText("OPENING  PGN could not be replayed");
                    status.setText("Game finished · PGN parse failed; using captured positions");
                }
            }else{
                openingView.setText("OPENING  Native PGN unavailable");
                status.setText("Game finished · "+positions.size()+" board snapshots captured");
            }
            report.setText("GAME REVIEW\n"+(sanMoves.isEmpty()?"Move history unavailable.":sanMoves.size()+" plies ready for Stockfish evaluation."));
            analyse.setText("ANALYZE GAME");
        }
        void detach(){if(engine!=null)engine.close();if(root.getParent() instanceof ViewGroup)((ViewGroup)root.getParent()).removeView(root);}
        int dp(int n){return (int)(n*a.getResources().getDisplayMetrics().density+.5f);}
        LinearLayout.LayoutParams top(int n){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(n);return p;}
        TextView label(String s,int c,int size,boolean bold){TextView t=new TextView(a);t.setText(s);t.setTextColor(c);t.setTextSize(size);t.setIncludeFontPadding(false);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
        Button button(String s){Button b=new Button(a);b.setText(s);b.setTextSize(10);b.setTextColor(TEXT);b.setAllCaps(false);b.setBackground(bg(SURFACE,10));return b;}
        GradientDrawable bg(int c,int r){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(r));return d;}
    }

    private static final class EvaluationGraphView extends View {
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final List<Integer> scores = new ArrayList<>();
        EvaluationGraphView(Context context) { super(context); setMinimumHeight(56); }
        void setScores(List<Integer> values) { scores.clear(); scores.addAll(values); invalidate(); }
        @Override protected void onDraw(android.graphics.Canvas canvas) {
            super.onDraw(canvas);
            float w=getWidth(), h=getHeight(), mid=h/2f, pad=dp(5);
            paint.setColor(Color.rgb(75,86,101)); paint.setStrokeWidth(dp(1));
            canvas.drawLine(pad,mid,w-pad,mid,paint);
            if(scores.size()<2)return;
            int max=100;
            for(int value:scores)max=Math.max(max,Math.abs(value));
            max=Math.min(max,1200);
            paint.setColor(ACCENT); paint.setStrokeWidth(dp(2)); paint.setStyle(android.graphics.Paint.Style.STROKE);
            android.graphics.Path path=new android.graphics.Path();
            for(int i=0;i<scores.size();i++){
                float x=pad+(w-2*pad)*i/(float)(scores.size()-1);
                float y=mid-Math.max(-1f,Math.min(1f,scores.get(i)/(float)max))*(mid-pad);
                if(i==0)path.moveTo(x,y);else path.lineTo(x,y);
            }
            canvas.drawPath(path,paint); paint.setStyle(android.graphics.Paint.Style.FILL);
        }
        private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    }

    private static final class OpeningBook {
        private static final String[][] OPENINGS={
            {"King's Pawn Opening","e2e4"},
            {"Queen's Pawn Opening","d2d4"},
            {"Réti Opening","g1f3"},
            {"Ruy Lopez","e2e4 e7e5 g1f3 b8c6 f1b5"},
            {"Italian Game","e2e4 e7e5 g1f3 b8c6 f1c4"},
            {"Four Knights Game","e2e4 e7e5 g1f3 b8c6 b1c3 g8f6"},
            {"Sicilian Defense","e2e4 c7c5"},
            {"French Defense","e2e4 e7e6"},
            {"Caro-Kann Defense","e2e4 c7c6"},
            {"Scandinavian Defense","e2e4 d7d5"},
            {"Pirc Defense","e2e4 d7d6 d2d4 g8f6 b1c3 g7g6"},
            {"Queen's Gambit","d2d4 d7d5 c2c4"},
            {"Slav Defense","d2d4 d7d5 c2c4 c7c6"},
            {"King's Indian Defense","d2d4 g8f6 c2c4 g7g6 b1c3 f8g7"},
            {"Nimzo-Indian Defense","d2d4 g8f6 c2c4 e7e6 b1c3 f8b4"},
            {"English Opening","c2c4"},
            {"Réti Opening","g1f3 d7d5 c2c4"},
            {"London System","d2d4 d7d5 c1f4"}
        };
        static String recognize(List<String> moves){
            if(moves==null||moves.isEmpty())return "Unknown";
            String best="Unknown"; int bestLength=0;
            for(String[] entry:OPENINGS){String[] sequence=entry[1].split(" ");if(sequence.length>moves.size()||sequence.length<=bestLength)continue;boolean match=true;for(int i=0;i<sequence.length;i++)if(!sequence[i].equalsIgnoreCase(moves.get(i))){match=false;break;}if(match){best=entry[0];bestLength=sequence.length;}}
            return best;
        }
    }
}
