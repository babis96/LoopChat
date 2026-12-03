package gr.loopchat.app;
import java.util.*;

/** Trusted compiled local catalog. Imported data cannot register executable actions. */
final class ActionRegistry {
 static final int MAX_ACTIONS=16;
 static final class Spec {
  final String id,label,bin;
  final List<String> dependencies;
  private final String[] args;
  Spec(String id,String label,String bin,List<String> deps,String... args){
   if(id==null||!id.matches("[A-Z][A-Z0-9_]{0,31}")||label==null||label.trim().isEmpty()||bin==null||!bin.matches("[a-z][a-z0-9_-]{0,31}")||deps==null||args==null)throw new IllegalArgumentException("Invalid action definition");
   this.id=id;this.label=label;this.bin=bin;this.dependencies=Collections.unmodifiableList(new ArrayList<>(deps));this.args=args.clone();
   for(String arg:this.args)if(arg==null||arg.length()>128)throw new IllegalArgumentException("Invalid argument");
  }
  String[] arguments(){return args.clone();}
  String preview(){return bin+" "+String.join(" ",args);}
 }
 static final class Catalog {
  private final Map<String,Spec> byId;
  final List<Spec> ordered;
  Catalog(List<Spec> definitions){
   if(definitions==null||definitions.isEmpty()||definitions.size()>MAX_ACTIONS)throw new IllegalArgumentException("Invalid catalog size");
   Map<String,Spec> index=new LinkedHashMap<>();
   for(Spec s:definitions)if(s==null||index.put(s.id,s)!=null)throw new IllegalArgumentException("Duplicate action");
   for(Spec s:index.values()){
    Set<String> seen=new HashSet<>();
    for(String d:s.dependencies)if(!index.containsKey(d)||!seen.add(d))throw new IllegalArgumentException("Invalid dependency");
   }
   List<Spec> order=new ArrayList<>();Set<String> visiting=new HashSet<>(),done=new HashSet<>();
   for(Spec s:index.values())visit(s,index,visiting,done,order);
   byId=Collections.unmodifiableMap(index);ordered=Collections.unmodifiableList(order);
  }
  private static void visit(Spec s,Map<String,Spec> index,Set<String> visiting,Set<String> done,List<Spec> order){
   if(done.contains(s.id))return;
   if(!visiting.add(s.id))throw new IllegalArgumentException("Dependency cycle");
   for(String d:s.dependencies)visit(index.get(d),index,visiting,done,order);
   visiting.remove(s.id);done.add(s.id);order.add(s);
  }
  Spec get(String id){Spec s=byId.get(id);if(s==null)throw new IllegalArgumentException("Unknown action");return s;}
 }
 static final Catalog LOCAL=new Catalog(Arrays.asList(
  new Spec("TEST","Δοκιμή σύνδεσης","echo",Collections.emptyList(),"TB_ACTION_OK"),
  new Spec("ARCH","Αρχιτεκτονική συσκευής","uname",Collections.singletonList("TEST"),"-m"),
  new Spec("DISK","Διαθέσιμος χώρος Termux","df",Collections.singletonList("TEST"),"-h","."),
  new Spec("SYSTEM","Τύπος λειτουργικού συστήματος","uname",Collections.singletonList("TEST"),"-s")
 ));
}
