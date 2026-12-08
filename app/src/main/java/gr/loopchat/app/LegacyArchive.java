package gr.loopchat.app;

import java.util.*;

/** Read-only typed snapshots of retired feature stores; never restores authority. */
final class LegacyArchive {
 static final List<String> STORES=Collections.unmodifiableList(Arrays.asList("loopchat_missions_v1","loopchat_workspace","quick_work_local","tb_actions_results_v1","loopchat_evidence","loopchat_queue"));
 static Map<String,Object> snapshot(String store,Map<String,?> raw){
  if(!STORES.contains(store)||raw==null)throw new IllegalArgumentException("Unknown legacy store");
  Map<String,Object> out=new TreeMap<>();
  for(Map.Entry<String,?> entry:raw.entrySet()){
   Object value=entry.getValue();
   if(value instanceof Set){
    Set<String> copy=new TreeSet<>();
    for(Object item:(Set<?>)value){if(!(item instanceof String))throw new IllegalArgumentException("Invalid preference set");copy.add((String)item);}
    value=Collections.unmodifiableSet(copy);
   }else if(!(value instanceof String||value instanceof Boolean||value instanceof Integer||value instanceof Long||value instanceof Float))throw new IllegalArgumentException("Invalid preference value");
   out.put(entry.getKey(),value);
  }
  return Collections.unmodifiableMap(out);
 }
 private LegacyArchive(){}
}
