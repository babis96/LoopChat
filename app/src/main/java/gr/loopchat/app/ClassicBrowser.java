package gr.loopchat.app;
import java.net.URI;
import java.net.URISyntaxException;

/** Local browser navigation only. No page content, scripts or chat actions. */
final class ClassicBrowser {
 static String conversationRoute(String url){
  if(url==null||url.length()>2048)return "";
  try{
   URI uri=new URI(url);
   if(!"https".equals(uri.getScheme())||!"chatgpt.com".equals(uri.getRawAuthority()))return "";
   String p=uri.getRawPath();
   if(p==null||!p.matches("/c/[A-Za-z0-9_-]{1,128}/?"))return "";
   return p.endsWith("/")?p.substring(0,p.length()-1):p;
  }catch(URISyntaxException e){return "";}
 }
 static String reopenUrl(String route){
  return route!=null&&route.matches("/c/[A-Za-z0-9_-]{1,128}")?"https://chatgpt.com"+route:"";
 }
 static int optionsHeight(int heightDp){return Math.max(72,Math.min(240,heightDp/3));}
 static int progress(int value){return Math.max(0,Math.min(100,value));}
}
