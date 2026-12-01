package com.catur.injected;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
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
        activity.runOnUiThread(() -> panel(activity).position(fen));
    }

    public static void gameFinished(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        activity.runOnUiThread(() -> panel(activity).finished());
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
        final TextView status, fenView, eval, best, pv, tabLabel;
        final Button analyse, auto, human;
        boolean expanded=true, gameEnded=false, uciSeen=false, ready=false; String fen="", pendingFen="", profile="Balanced"; int depth=14, skillLevel=10; StockfishWebEngine engine;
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
            TextView d=label("ANALYSIS DEPTH",MUTED,10,true); body.addView(d,top(12)); SeekBar depthBar=new SeekBar(a); depthBar.setMax(25); depthBar.setProgress(12); depthBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int v,boolean u){depth=Math.max(4,v+2);}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}}); body.addView(depthBar);
            fenView=label("FEN   Waiting for board…",MUTED,9,false); fenView.setMaxLines(2); body.addView(fenView,top(7));
            LinearLayout actions=new LinearLayout(a); analyse=button("ANALYZE GAME"); actions.addView(analyse,new LinearLayout.LayoutParams(0,dp(42),1)); body.addView(actions,top(12));
            human=button("Human Mode: Balanced"); auto=button("Auto Move: Locked"); LinearLayout modes=new LinearLayout(a); modes.addView(human,new LinearLayout.LayoutParams(0,dp(40),1)); modes.addView(auto,new LinearLayout.LayoutParams(0,dp(40),1)); body.addView(modes,top(8));
            root.addView(body);
            collapse.setOnClickListener(v->{expanded=!expanded;body.setVisibility(expanded?View.VISIBLE:View.GONE);collapse.setText(expanded?"⌄":"⌃");});
            analyse.setOnClickListener(v->{if(fen.isEmpty())status.setText("No valid board position captured");else if(!gameEnded)status.setText("Analysis unlocks after the game ends or in a verified bot/practice game");else startAnalysis();});
            engine=new StockfishWebEngine(a,this::onUciLine);
            human.setOnClickListener(v->chooseProfile());
            auto.setEnabled(false); auto.setAlpha(0.55f); auto.setOnClickListener(v->status.setText("Auto Move remains locked: this build cannot yet verify a bot/practice session safely."));
            FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM); int m=dp(10);lp.setMargins(m,m,m,dp(20));decor.addView(root,lp);
        }
        View tab(String name,boolean selected){TextView t=label(name,selected?ACCENT:TEXT,10,true);t.setPadding(dp(12),dp(8),dp(12),dp(8));t.setBackground(bg(selected?SURFACE:BG,10));return t;}
        void position(String f){fen=f;fenView.setText("FEN   "+f);status.setText("Live board position captured · "+(gameEnded?"game ended":"game in progress"));}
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
        void startAnalysis(){pendingFen=fen;ready=false;status.setText("Starting Stockfish 19 Lite…");if(uciSeen){engine.send("setoption name Threads value 1");engine.send("setoption name Hash value 32");engine.send("setoption name Skill Level value "+skillLevel);engine.send("setoption name MultiPV value 3");engine.send("isready");} }
        void onUciLine(String line){
            if(line.equals("uciok")){uciSeen=true;engine.send("setoption name Threads value 1");engine.send("setoption name Hash value 32");engine.send("setoption name Skill Level value "+skillLevel);engine.send("setoption name MultiPV value 3");engine.send("isready");return;}
            if(line.equals("readyok")){ready=true;status.setText("Stockfish 19 Lite ready · analysing completed game");if(!pendingFen.isEmpty()){engine.analyze(pendingFen,depth);pendingFen="";}return;}
            if(line.startsWith("info ")){String[] t=line.split(" ");int d=0;String score="",variation="";for(int i=0;i<t.length;i++){if(t[i].equals("depth")&&i+1<t.length)d=parseInt(t[i+1]);if(t[i].equals("score")&&i+2<t.length){if(t[i+1].equals("cp"))score=String.format(java.util.Locale.US,"%.2f",parseInt(t[i+2])/100.0);else if(t[i+1].equals("mate"))score="#"+t[i+2];}if(t[i].equals("pv")&&i+1<t.length){StringBuilder b=new StringBuilder();for(int j=i+1;j<t.length;j++){if(b.length()>0)b.append(' ');b.append(t[j]);}variation=b.toString();break;}}if(!score.isEmpty())eval.setText(score);if(d>0)best.setText("DEPTH  "+d);if(!variation.isEmpty()){int mpv=1;for(int k=0;k<t.length-1;k++)if(t[k].equals("multipv"))mpv=parseInt(t[k+1]);pv.setText("LINE "+mpv+"   "+variation);}return;}
            if(line.startsWith("bestmove ")){String[] t=line.split(" ");best.setText("BEST MOVE  "+(t.length>1?t[1]:"--"));status.setText("Post-game analysis complete");}
            if(line.startsWith("error")||line.startsWith("__ERROR__"))status.setText("Engine error: "+line);
        }
        int parseInt(String s){try{return Integer.parseInt(s);}catch(Exception e){return 0;}}
        void finished(){gameEnded=true;status.setText("Game finished · post-game analysis available");analyse.setText("ANALYZE GAME");}
        void detach(){if(engine!=null)engine.close();if(root.getParent() instanceof ViewGroup)((ViewGroup)root.getParent()).removeView(root);}
        int dp(int n){return (int)(n*a.getResources().getDisplayMetrics().density+.5f);}
        LinearLayout.LayoutParams top(int n){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(n);return p;}
        TextView label(String s,int c,int size,boolean bold){TextView t=new TextView(a);t.setText(s);t.setTextColor(c);t.setTextSize(size);t.setIncludeFontPadding(false);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
        Button button(String s){Button b=new Button(a);b.setText(s);b.setTextSize(10);b.setTextColor(TEXT);b.setAllCaps(false);b.setBackground(bg(SURFACE,10));return b;}
        GradientDrawable bg(int c,int r){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(r));return d;}
    }
}
