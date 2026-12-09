package gr.loopchat.app;
import java.util.*;
/** Local URL registry, independent of chat content and message actions. */
final class ProjectLinks {
 static final int MAX_HISTORY=100;
 static boolean validName(String s){return s!=null&&!s.trim().isEmpty()&&s.equals(s.trim())&&s.length()<=100;}
 /** Validate each canonical route once per registry read, rejecting duplicates within
  * a project and across projects. The caller owns a fresh set for the whole read. */
 static void validateHistory(List<String> history,Set<String> seen){
  if(history.size()>MAX_HISTORY)throw new IllegalStateException("Όριο ιστορικού");
  for(String route:history)if(ClassicBrowser.reopenUrl(route).isEmpty()||!seen.add(route))throw new IllegalStateException("Μη έγκυρο ή διπλό ιστορικό");
 }
 static String active(List<String> history){return history.isEmpty()?"":history.get(history.size()-1);}
 static boolean bound(Map<String,List<String>> all,String name,String route,boolean needsCapacity){
  if(ClassicBrowser.reopenUrl(route).isEmpty())return false;
  List<String> history=all.get(name);
  return history!=null&&route.equals(active(history))&&(!needsCapacity||history.size()<MAX_HISTORY);
 }
 static String owner(Map<String,List<String>> all,String route){
  if(route.isEmpty())return "";
  for(Map.Entry<String,List<String>> e:all.entrySet())if(e.getValue().contains(route))return e.getKey();
  return "";
 }
 static String shortRoute(String route){
  if(ClassicBrowser.reopenUrl(route).isEmpty())return "Μη έγκυρος σύνδεσμος";
  String id=route.substring(3);return id.length()<=16?id:id.substring(0,8)+"…"+id.substring(id.length()-6);
 }
 static boolean allowedForProject(Map<String,List<String>> all,String name,String route){
  String assigned=owner(all,route);return assigned.isEmpty()||assigned.equals(name);
 }
 static List<String> link(Map<String,List<String>> all,String name,String url){
  if(!validName(name))throw new IllegalArgumentException("Μη έγκυρο όνομα έργου");
  String route=ClassicBrowser.conversationRoute(url);if(route.isEmpty())throw new IllegalArgumentException("Άνοιξε ιδιωτική συνομιλία");
  String owner=owner(all,route);
  if(!owner.isEmpty()&&!owner.equals(name))throw new IllegalArgumentException("Η συνομιλία ανήκει ήδη στο "+owner);
  List<String> result=new ArrayList<>(all.getOrDefault(name,Collections.emptyList()));
  if(active(result).equals(route))return result;
  result.remove(route);
  if(result.size()>=MAX_HISTORY)throw new IllegalArgumentException("Όριο ιστορικού — οι παλιές συνομιλίες διατηρούνται");
  result.add(route);return result;
 }
 static boolean home(String url){
  if(url==null)return false;
  try{java.net.URI u=new java.net.URI(url);return "https".equals(u.getScheme())&&"chatgpt.com".equals(u.getRawAuthority())&&(u.getRawPath().isEmpty()||"/".equals(u.getRawPath()));}
  catch(java.net.URISyntaxException e){return false;}
 }
 static List<String> transition(Map<String,List<String>> all,String name,String previous,String next){
  List<String> history=all.get(name);
  if(history==null||!active(history).equals(previous)||previous.equals(next)||ClassicBrowser.reopenUrl(next).isEmpty())return null;
  if(!owner(all,next).isEmpty()&&!owner(all,next).equals(name))return null;
  return link(all,name,ClassicBrowser.reopenUrl(next));
 }
 /** A durable receipt can be applied twice, but never override a later explicit selection. */
 static List<String> confirmedTransition(Map<String,List<String>> all,String name,String previous,String next){
  List<String> history=all.get(name);
  if(history==null||previous.equals(next)||ClassicBrowser.reopenUrl(previous).isEmpty()||ClassicBrowser.reopenUrl(next).isEmpty())return null;
  if(active(history).equals(next)&&history.contains(previous)&&name.equals(owner(all,next)))return new ArrayList<>(history);
  if(!owner(all,next).isEmpty())return null;
  return transition(all,name,previous,next);
 }
 /** Pending candidate is navigation only. Never assign a route owned by another project. */
 static String recoveryDestination(Map<String,List<String>> all,String name,String previous,String candidate){
  List<String> history=all.get(name);
  if(history==null||ClassicBrowser.reopenUrl(candidate).isEmpty()||candidate.equals(previous)||!history.contains(previous))return "";
  String active=active(history);
  if(active.equals(candidate)&&name.equals(owner(all,candidate)))return candidate;
  if(!active.equals(previous)||!owner(all,candidate).isEmpty())return "";
  return candidate;
 }
 static String legacyVerifiedDestination(Map<String,List<String>> all,String name,String candidate){
  List<String> history=all.get(name);
  if(history==null||history.isEmpty()||ClassicBrowser.reopenUrl(candidate).isEmpty()||!owner(all,candidate).isEmpty())return "";
  return candidate;
 }
 static List<String> retire(Map<String,List<String>> all,String name,String oldRoute,String activeRoute){
  List<String> history=all.get(name);if(history==null||oldRoute.equals(activeRoute)||!active(history).equals(activeRoute)||!history.contains(oldRoute)||!name.equals(owner(all,oldRoute)))return null;
  List<String> result=new ArrayList<>(history);result.remove(oldRoute);return result;
 }
 static boolean startBindingNeeded(Map<String,List<String>> all,String name,String route){
  return validName(name)&&!ClassicBrowser.reopenUrl(route).isEmpty()&&allowedForProject(all,name,route)&&!active(all.getOrDefault(name,Collections.emptyList())).equals(route);
 }
 static boolean freshHandoffTarget(Map<String,List<String>> all,String route,String previous){
  return !ClassicBrowser.reopenUrl(route).isEmpty()&&!route.equals(previous)&&owner(all,route).isEmpty();
 }
 static boolean candidate(String url,String oldRoute,boolean homeSeen){
  String r=ClassicBrowser.conversationRoute(url);return homeSeen&&!r.isEmpty()&&!r.equals(oldRoute);
 }
}
