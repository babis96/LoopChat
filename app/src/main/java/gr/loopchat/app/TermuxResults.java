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
 static synchronized String[] states(Context c){
  SharedPreferences p=prefs(c);TermuxActions.Action[] actions=TermuxActions.Action.values();String[] out=new String[actions.length];
  for(int i=0;i<actions.length;i++)out[i]=p.getString(key(actions[i],"state"),"NOT_RUN");
  return out;
 }
 static synchronized boolean pending(Context c){
  SharedPreferences p=prefs(c);for(TermuxActions.Action a:TermuxActions.Action.values())if("PENDING".equals(p.getString(key(a,"state"),"")))return true;
  return false;
 }
 static synchronized boolean begin(Context c,TermuxActions.Action[] actions,String id){
  if(pending(c)||id==null||!id.matches("[a-f0-9-]{36}")||actions==null||actions.length==0||actions.length>TermuxActions.Action.values().length)return false;
  Set<TermuxActions.Action> unique=new HashSet<>(Arrays.asList(actions));if(unique.size()!=actions.length||unique.contains(null))return false;
  SharedPreferences.Editor e=prefs(c).edit();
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
  SharedPreferences p=prefs(c);if(a==null||id==null||!id.equals(p.getString(key(a,"id"),""))||!"PENDING".equals(p.getString(key(a,"state"),"")))return false;
  String status=state(b),output="";
  if(a==TermuxActions.Action.TEST&&"SUCCESS".equals(status)&&!"TB_ACTION_OK".equals(b.getString("stdout","").trim()))status="FAILED";
  if(b!=null){
   output="exitCode: "+(b.get("exitCode") instanceof Integer?b.getInt("exitCode"):"?")+"\n";
   for(String k:new String[]{"stdout","stderr","errmsg"}){Object v=b.get(k);if(v instanceof String&&!((String)v).isEmpty())output+=k+": "+bounded((String)v)+"\n";}
  }
  return p.edit().putString(key(a,"state"),status).putString(key(a,"output"),output).commit();
 }
 static synchronized void abandon(Context c){
  SharedPreferences p=prefs(c);SharedPreferences.Editor e=p.edit();for(TermuxActions.Action a:TermuxActions.Action.values())if("PENDING".equals(p.getString(key(a,"state"),"")))e.putString(key(a,"state"),"UNKNOWN");e.commit();
 }
 static synchronized String report(Context c){
  SharedPreferences p=prefs(c);StringBuilder b=new StringBuilder("Τοπικά αποτελέσματα — όχι ανεξάρτητη πιστοποίηση.\n");
  for(TermuxActions.Action a:TermuxActions.Action.values())b.append("\n").append(a.preview()).append(" · ").append(p.getString(key(a,"state"),"NOT_RUN")).append("\n").append(p.getString(key(a,"output"),""));
  return b.toString();
 }
}
