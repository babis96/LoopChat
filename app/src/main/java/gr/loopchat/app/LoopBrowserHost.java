package gr.loopchat.app;

import android.content.Context;
import android.content.MutableContextWrapper;
import android.os.Looper;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.webkit.WebView;

/** Ownership boundary for exactly one WebView. No automatic navigation, submission or visibility changes. */
final class LoopBrowserHost implements AutoCloseable {
 private final Context app;
 private final MutableContextWrapper context;
 private WebView view;
 LoopBrowserHost(Context supplied){
  mainThread();
  app=supplied.getApplicationContext();
  if(app==null)throw new IllegalArgumentException("Application context required");
  context=new MutableContextWrapper(app);
  view=new WebView(context);
 }
 private static void mainThread(){
  if(Looper.myLooper()!=Looper.getMainLooper())throw new IllegalStateException("WebView owner must use the main thread");
 }
 WebView view(){
  mainThread();if(view==null)throw new IllegalStateException("Browser host closed");return view;
 }
 boolean attached(){return view().getParent()!=null;}
 void attach(ViewGroup parent,ViewGroup.LayoutParams params){attach(parent,parent==null?0:parent.getChildCount(),params);}
 void attach(ViewGroup parent,int index,ViewGroup.LayoutParams params){
  mainThread();if(parent==null||params==null)throw new IllegalArgumentException("Missing parent");
  WebView v=view();
  if(v.getParent()!=null)throw new IllegalStateException("Browser already attached");
  context.setBaseContext(parent.getContext());
  try{parent.addView(v,index,params);}catch(RuntimeException e){context.setBaseContext(app);throw e;}
 }
 void detach(){
  mainThread();WebView v=view();ViewParent p=v.getParent();
  try{if(p instanceof ViewGroup)((ViewGroup)p).removeView(v);else if(p!=null)throw new IllegalStateException("Unexpected WebView parent");}
  finally{context.setBaseContext(app);}
 }
 boolean applicationContextOnly(){mainThread();return context.getBaseContext()==app;}
 /** Result belongs only to the same live view. A detached UI does not invalidate a read. */
 void evaluate(String script,android.webkit.ValueCallback<String> callback){
  mainThread();WebView expected=view();
  expected.evaluateJavascript(script,raw->{if(owns(expected)&&callback!=null)callback.onReceiveValue(raw);});
 }
 void installClients(android.webkit.WebViewClient navigation,android.webkit.WebChromeClient chrome,android.webkit.WebViewRenderProcessClient renderer){
  mainThread();WebView expected=view();
  expected.setWebViewClient(navigation);expected.setWebChromeClient(chrome);
  if(android.os.Build.VERSION.SDK_INT>=29&&renderer!=null)expected.setWebViewRenderProcessClient(renderer);
 }
 boolean owns(WebView candidate){mainThread();return view!=null&&view==candidate;}
 boolean closed(){mainThread();return view==null;}
 @Override public void close(){release(false);}
 void rendererGone(){release(true);}
 private void release(boolean dead){
  mainThread();if(view==null)return;WebView v=view;
  try{detach();}finally{view=null;context.setBaseContext(app);try{if(!dead)v.stopLoading();}finally{v.destroy();}}
 }
}
