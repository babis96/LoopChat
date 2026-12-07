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
 /** Canonical conversation route or the exact home path. Never accept share/external routes. */
 static String pageRoute(String url){
  String route=conversationRoute(url);if(!route.isEmpty())return route;
  if(url==null||url.length()>2048)return "";
  try{URI u=new URI(url);return "https".equals(u.getScheme())&&"chatgpt.com".equals(u.getRawAuthority())&&(u.getRawPath().isEmpty()||"/".equals(u.getRawPath()))?"/":"";}catch(URISyntaxException ex){return "";}
 }
 /** A post-click route may be unsettled; only a fresh canonical chat can supply a receipt.
  * Unknown same-origin paths are wait-only, never navigation or send authorization.
  */
 enum AckRoute { HOME, SOURCE, FRESH, OWNED, UNRESOLVED, UNSAFE }
 static AckRoute ackRoute(String url,String source,boolean fresh){
  String route=pageRoute(url);
  if("/".equals(route))return AckRoute.HOME;
  if(!route.isEmpty())return route.equals(source)?AckRoute.SOURCE:fresh?AckRoute.FRESH:AckRoute.OWNED;
  if(url==null||url.isEmpty()||"about:blank".equals(url))return AckRoute.UNRESOLVED;
  if(url.length()>2048)return AckRoute.UNSAFE;
  try{
   URI u=new URI(url);if(!"https".equals(u.getScheme())||!"chatgpt.com".equals(u.getRawAuthority()))return AckRoute.UNSAFE;
   String p=u.getRawPath();if(p==null)return AckRoute.UNSAFE;
   if(p.matches("(?i)/(?:auth|login|logout|signup|share|settings|account|api)(?:/.*)?"))return AckRoute.UNSAFE;
   return AckRoute.UNRESOLVED;
  }catch(URISyntaxException ex){return AckRoute.UNSAFE;}
 }
 static boolean ackWaitOnly(AckRoute route){return route==AckRoute.HOME||route==AckRoute.SOURCE||route==AckRoute.UNRESOLVED;}
 /** SPA provisional IDs are navigation hints, not delivery evidence. */
 static final class HandoffTarget {
  enum Observation { NEW, SAME, HOME, REJECT }
  private String route="";
  private int changes;
  String route(){return route;}
  void reset(){route="";changes=0;}
  Observation observe(String candidate,String source,boolean unowned){
   if("/".equals(candidate))return Observation.HOME;
   if(reopenUrl(candidate).isEmpty()||candidate.equals(source)||!unowned)return Observation.REJECT;
   if(candidate.equals(route))return Observation.SAME;
   if(changes>=8)return Observation.REJECT;
   route=candidate;changes++;return Observation.NEW;
  }
 }
 static String reopenUrl(String route){
  return route!=null&&route.matches("/c/[A-Za-z0-9_-]{1,128}")?"https://chatgpt.com"+route:"";
 }
 static int optionsHeight(int heightDp){return Math.max(72,Math.min(240,heightDp/3));}
 static int progress(int value){return Math.max(0,Math.min(100,value));}
 static boolean loading(int value){return progress(value)<100;}
 static boolean sameConversation(String first,String second){
  String a=conversationRoute(first),b=conversationRoute(second);return !a.isEmpty()&&a.equals(b);
 }
 static boolean manualResetAllowed(boolean active,boolean evaluating,boolean foreground,boolean destroying,boolean hasView){
  return !active&&!evaluating&&foreground&&!destroying&&hasView;
 }
 static String resetDestination(String current){
  String url=reopenUrl(conversationRoute(current));return url.isEmpty()?"https://chatgpt.com/":url;
 }
}
