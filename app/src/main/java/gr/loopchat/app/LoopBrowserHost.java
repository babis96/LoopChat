package gr.loopchat.app;

import android.content.Context;
import android.content.MutableContextWrapper;
import android.os.Looper;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.webkit.WebView;

/** Experimental ownership boundary for exactly one WebView.
 * It never submits, navigates, or changes document visibility by itself.
 * Production migration is gated on offline device experiments.
 */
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
 void attach(ViewGroup parent,ViewGroup.LayoutParams params){
  mainThread();if(parent==null||params==null)throw new IllegalArgumentException("Missing parent");
  WebView v=view();
  if(v.getParent()!=null)throw new IllegalStateException("Browser already attached");
  context.setBaseContext(parent.getContext());
  try{parent.addView(v,params);}catch(RuntimeException e){context.setBaseContext(app);throw e;}
 }
 void detach(){
  mainThread();WebView v=view();ViewParent p=v.getParent();
  try{if(p instanceof ViewGroup)((ViewGroup)p).removeView(v);else if(p!=null)throw new IllegalStateException("Unexpected WebView parent");}
  finally{context.setBaseContext(app);}
 }
 boolean applicationContextOnly(){mainThread();return context.getBaseContext()==app;}
 @Override public void close(){
  mainThread();if(view==null)return;WebView v=view;
  try{detach();}finally{view=null;context.setBaseContext(app);try{v.stopLoading();}finally{v.destroy();}}
 }
}
