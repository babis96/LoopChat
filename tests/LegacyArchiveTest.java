package gr.loopchat.app;

import java.util.*;

public final class LegacyArchiveTest {
 static int checks;
 static void check(boolean ok){checks++;if(!ok)throw new AssertionError("archive check "+checks);}
 static void rejects(Runnable action){boolean rejected=false;try{action.run();}catch(IllegalArgumentException|UnsupportedOperationException expected){rejected=true;}check(rejected);}
 public static void main(String[] args){
  Map<String,Object> raw=new HashMap<>();Set<String> tags=new HashSet<>(Arrays.asList("z","a"));
  raw.put("mission:id","{malformed\n");raw.put("archive:id"," raw \u0000 text ");raw.put("intake:draft","draft");raw.put("action:state","PENDING");raw.put("long",Long.MAX_VALUE);raw.put("int",7);raw.put("float",1.25f);raw.put("bool",true);raw.put("tags",tags);
  check(LegacyArchive.STORES.size()==6);check(new HashSet<>(LegacyArchive.STORES).size()==6);
  for(String store:LegacyArchive.STORES){
   Map<String,Object> saved=LegacyArchive.snapshot(store,raw);
   check(saved.equals(raw));check(saved!=raw);check(saved.get("archive:id").equals(" raw \u0000 text "));
   check(saved.get("mission:id").equals("{malformed\n"));check(saved.get("action:state").equals("PENDING"));check(saved.get("tags")!=tags);
   check(new ArrayList<>(saved.keySet()).equals(new ArrayList<>(new TreeSet<>(raw.keySet()))));
   rejects(()->saved.put("new","value"));rejects(()->((Set<?>)saved.get("tags")).clear());
   tags.add("later");check(!((Set<?>)saved.get("tags")).contains("later"));tags.remove("later");
   check(LegacyArchive.snapshot(store,Collections.emptyMap()).isEmpty());
  }
  rejects(()->LegacyArchive.snapshot("MainActivity",raw));rejects(()->LegacyArchive.snapshot("loopchat_journal",raw));rejects(()->LegacyArchive.snapshot("loopchat_projects",raw));
  rejects(()->LegacyArchive.snapshot(LegacyArchive.STORES.get(0),null));rejects(()->LegacyArchive.snapshot(LegacyArchive.STORES.get(0),Collections.singletonMap("bad",new Object())));
  rejects(()->LegacyArchive.snapshot(LegacyArchive.STORES.get(0),Collections.singletonMap("bad",Collections.singleton(42))));
  rejects(()->LegacyArchive.STORES.clear());check(raw.size()==9);check(tags.size()==2);
  System.out.println("PASS: "+checks+" legacy archive preservation checks");
 }
}
