package gr.loopchat.app;
import android.content.*;
import android.os.Bundle;
import java.util.*;

/** One batch at a time; a callback cannot dispatch work. Only latest per-action result is retained. */
final class TermuxResults {
 static final int LIMIT=4096;
 private static final String NS="tb_actions_results_v1";
 private static SharedPreferences prefs(Context c){return c.getSharedPreferences(NS,Context.MODE_PRIVATE);}
 private static String key(TermuxActions.Action a,String field){return a.name()+":"+field;}
 static final class Snapshot {
  final long revision;
  private final String[] states;
  Snapshot(long revision,String[] states){this.revision=revision;this.states=states.clone();}
  String[] states(){return states.clone();}
  boolean same(Snapshot other){return other!=null&&revision==other.revision&&Arrays.equals(states,other.states);}
 }
 private static long revision(SharedPreferences p){return p.getLong("revision",0);}
 static synchronized Snapshot snapshot(Context c){
  SharedPreferences p=prefs(c);List<ActionRegistry.Spec> specs=ActionRegistry.LOCAL.ordered;String[] out=new String[specs.size()];
  for(int i=0;i<out.length;i++)out[i]=p.getString(key(TermuxActions.Action.valueOf(specs.get(i).id),"state"),"NOT_RUN");
  return new Snapshot(revision(p),out);
 }
 static synchronized String[] states(Context c){return snapshot(c).states();}
 static synchronized boolean matches(Context c,Snapshot expected){return expected!=null&&expected.same(snapshot(c));}
 private static boolean canAdvance(SharedPreferences p){return revision(p)>=0&&revision(p)<Long.MAX_VALUE;}
 private static SharedPreferences.Editor change(SharedPreferences p){return p.edit().putLong("revision",revision(p)+1);}

 static synchronized boolean pending(Context c){
  SharedPreferences p=prefs(c);for(TermuxActions.Action a:TermuxActions.Action.values())if("PENDING".equals(p.getString(key(a,"state"),"")))return true;
  return false;
 }
 static synchronized boolean begin(Context c,TermuxActions.Action[] actions,String id,Snapshot expected){
  SharedPreferences p=prefs(c);
  if(!matches(c,expected)||!canAdvance(p)||pending(c)||id==null||actions==null||actions.length==0)return false;
  try{if(!UUID.fromString(id).toString().equals(id))return false;}catch(IllegalArgumentException ex){return false;}
  ActionRouter.Plan plan=ActionRouter.plan(expected.states());
  List<String> proposed=new ArrayList<>();for(TermuxActions.Action a:actions){if(a==null)return false;proposed.add(a.name());}
  if(!plan.ids.equals(proposed))return false;
  for(TermuxActions.Action a:TermuxActions.Action.values())if(id.equals(p.getString(key(a,"id"),"")))return false;
  SharedPreferences.Editor e=change(p);
  for(TermuxActions.Action a:actions)e.putString(key(a,"id"),id).putString(key(a,"state"),"PENDING").remove(key(a,"output"));
  return e.commit();
 }
 static String bounded(String s){if(s==null)return "";return s.length()>LIMIT?s.substring(0,LIMIT)+"\n[truncated]":s;}
 static String state(Bundle b){
  if(b==null||!(b.get("err") instanceof Integer))return "UNKNOWN";
  if(b.getInt("err")!=-1)return "ERROR";
  if(!(b.get("exitCode") instanceof Integer))return "UNKNOWN";
  return b.getInt("exitCode")==0?"SUCCESS":"FAILED";
 }
 static synchronized boolean finish(Context c,TermuxActions.Action a,String id,Bundle b){
  SharedPreferences p=prefs(c);if(!canAdvance(p)||a==null||id==null||!id.equals(p.getString(key(a,"id"),""))||!"PENDING".equals(p.getString(key(a,"state"),"")))return false;
  String status=state(b),output="";
  if(a==TermuxActions.Action.TEST&&"SUCCESS".equals(status)&&(!(b.get("stdout") instanceof String)||!"TB_ACTION_OK".equals(((String)b.get("stdout")).trim())))status="FAILED";
  if(b!=null){
   output="exitCode: "+(b.get("exitCode") instanceof Integer?b.getInt("exitCode"):"?")+"\n";
   for(String k:new String[]{"stdout","stderr","errmsg"}){Object v=b.get(k);if(v instanceof String&&!((String)v).isEmpty())output+=k+": "+bounded((String)v)+"\n";}
  }
  return change(p).putString(key(a,"state"),status).putString(key(a,"output"),output).commit();
 }
 static synchronized boolean abandon(Context c,Snapshot expected){
  SharedPreferences p=prefs(c);if(!matches(c,expected)||!canAdvance(p)||!pending(c))return false;
  SharedPreferences.Editor e=change(p);for(TermuxActions.Action a:TermuxActions.Action.values())if("PENDING".equals(p.getString(key(a,"state"),"")))e.putString(key(a,"state"),"UNKNOWN");return e.commit();
 }
 static synchronized String report(Context c){
  SharedPreferences p=prefs(c);StringBuilder b=new StringBuilder("Τοπικά αποτελέσματα — όχι ανεξάρτητη πιστοποίηση.\n");
  for(TermuxActions.Action a:TermuxActions.Action.values())b.append("\n").append(a.preview()).append(" · ").append(p.getString(key(a,"state"),"NOT_RUN")).append("\n").append(p.getString(key(a,"output"),""));
  return b.toString();
 }
}
