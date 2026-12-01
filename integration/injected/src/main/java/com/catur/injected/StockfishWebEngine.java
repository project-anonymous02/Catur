package com.catur.injected;

import android.app.Activity;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.concurrent.atomic.AtomicBoolean;

/** Bundled Stockfish 19 Lite WASM worker hosted locally inside the Chess.com process. */
final class StockfishWebEngine implements AutoCloseable {
    interface Listener { void onUciLine(String line); }
    private final Activity activity;
    private final Listener listener;
    private final WebView web;
    private final AtomicBoolean pageReady=new AtomicBoolean(false);
    private volatile boolean closed;

    StockfishWebEngine(Activity activity, Listener listener) {
        this.activity=activity; this.listener=listener;
        web=new WebView(activity);
        WebSettings s=web.getSettings(); s.setJavaScriptEnabled(true); s.setDomStorageEnabled(false);
        s.setAllowFileAccess(false); s.setAllowContentAccess(false); s.setBlockNetworkLoads(true);
        web.setBackgroundColor(Color.TRANSPARENT);
        web.addJavascriptInterface(new Bridge(),"CaturUci");
        web.setWebViewClient(new WebViewClient(){
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request){return asset(request.getUrl().getLastPathSegment());}
            @Override public WebResourceResponse shouldInterceptRequest(WebView view,String url){return asset(android.net.Uri.parse(url).getLastPathSegment());}
            @Override public void onPageFinished(WebView view,String url){pageReady.set(true);send("uci");}
        });
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(1,1);
        web.setAlpha(0.01f); ((FrameLayout)activity.getWindow().getDecorView()).addView(web,lp);
        web.loadUrl("https://appassets.androidplatform.net/assets/stockfish19lite/engine.html");
    }

    private WebResourceResponse asset(String name){
        if(name==null)return null;
        String path;
        String mime;
        if(name.equals("engine.html")){path="stockfish19lite/engine.html";mime="text/html";}
        else if(name.equals("stockfish-19-lite-single.js")){path="stockfish19lite/stockfish-19-lite-single.js";mime="application/javascript";}
        else if(name.equals("stockfish-19-lite-single.wasm")){path="stockfish19lite/stockfish-19-lite-single.wasm";mime="application/wasm";}
        else return null;
        try(InputStream in=activity.getAssets().open(path)){
            byte[] data=new byte[in.available()];int off=0,n;while(off<data.length&&(n=in.read(data,off,data.length-off))>0)off+=n;
            return new WebResourceResponse(mime,"UTF-8",new ByteArrayInputStream(data));
        }catch(Exception e){return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));}
    }

    void send(String command){
        if(closed||command==null)return;
        String safe=command.replace("\\","\\\\").replace("'","\\'").replace("\n","");
        activity.runOnUiThread(()->{if(!closed&&pageReady.get())web.evaluateJavascript("window.caturSend && window.caturSend('"+safe+"')",null);});
    }
    void analyze(String fen,int depth){send("position fen "+fen);send("go depth "+Math.max(4,Math.min(30,depth)));}
    private final class Bridge { @JavascriptInterface public void onLine(String line){if(!closed&&listener!=null)listener.onUciLine(line==null?"":line);} }
    @Override public void close(){closed=true;activity.runOnUiThread(()->{try{web.stopLoading();web.loadUrl("about:blank");if(web.getParent() instanceof ViewGroup)((ViewGroup)web.getParent()).removeView(web);web.destroy();}catch(Exception ignored){}});}
}
