package gr.loopchat.app;
import java.util.*;

/** Pure dependency-aware recommendation; cannot execute anything. */
final class ActionRouter {
 enum Next { CHECK_PENDING, REVIEW_FAILURE, APPROVE_TEST, APPROVE_REMAINING, REVIEW_RESULTS, INVALID }
 static final class Plan {
  final Next next;
  final List<String> ids;
  Plan(Next next,List<String> ids){this.next=next;this.ids=Collections.unmodifiableList(new ArrayList<>(ids));}
 }
 private static Plan empty(Next n){return new Plan(n,Collections.emptyList());}
 private static boolean failure(String s){return "FAILED".equals(s)||"ERROR".equals(s)||"UNKNOWN".equals(s);}
 private static boolean ready(ActionRegistry.Spec s,Set<String> satisfied){
  return satisfied.containsAll(s.dependencies);
 }
 static Plan plan(ActionRegistry.Catalog catalog,Map<String,String> states){
  if(catalog==null||states==null||states.size()!=catalog.ordered.size())return empty(Next.INVALID);
  for(ActionRegistry.Spec s:catalog.ordered)if(!Arrays.asList("NOT_RUN","PENDING","SUCCESS","FAILED","ERROR","UNKNOWN").contains(states.get(s.id)))return empty(Next.INVALID);
  for(String state:states.values())if("PENDING".equals(state))return empty(Next.CHECK_PENDING);
  boolean failed=false;for(String state:states.values())failed|=failure(state);
  Set<String> satisfied=new HashSet<>();
  for(ActionRegistry.Spec s:catalog.ordered)if("SUCCESS".equals(states.get(s.id))&&ready(s,satisfied))satisfied.add(s.id);
  List<String> selected=new ArrayList<>();
  if(failed){
   Set<String> needed=new HashSet<>();
   for(ActionRegistry.Spec s:catalog.ordered)if(failure(states.get(s.id)))collect(catalog,s,states,needed);
   for(ActionRegistry.Spec s:catalog.ordered)if(needed.contains(s.id)&&!"SUCCESS".equals(states.get(s.id))&&ready(s,satisfied))selected.add(s.id);
   return new Plan(Next.REVIEW_FAILURE,selected);
  }
  for(ActionRegistry.Spec s:catalog.ordered)if("NOT_RUN".equals(states.get(s.id))&&ready(s,satisfied))selected.add(s.id);
  if(!selected.isEmpty())return new Plan(selected.size()==1&&"TEST".equals(selected.get(0))?Next.APPROVE_TEST:Next.APPROVE_REMAINING,selected);
  for(String state:states.values())if(!"SUCCESS".equals(state))return empty(Next.INVALID);
  return empty(Next.REVIEW_RESULTS);
 }
 private static void collect(ActionRegistry.Catalog c,ActionRegistry.Spec s,Map<String,String> states,Set<String> needed){
  if(!needed.add(s.id))return;
  for(String d:s.dependencies)collect(c,c.get(d),states,needed);
 }
 static Plan plan(String[] states){
  if(states==null||states.length!=ActionRegistry.LOCAL.ordered.size())return empty(Next.INVALID);
  Map<String,String> byId=new LinkedHashMap<>();for(int i=0;i<states.length;i++)byId.put(ActionRegistry.LOCAL.ordered.get(i).id,states[i]);
  return plan(ActionRegistry.LOCAL,byId);
 }
 static Next choose(String[] states){return plan(states).next;}
 static String label(Next n){
  switch(n){
   case CHECK_PENDING:return "Έλεγχος εκκρεμούς αποτελέσματος";
   case REVIEW_FAILURE:return "Διάγνωση αποτυχίας";
   case APPROVE_TEST:return "Δοκιμή σύνδεσης Termux";
   case APPROVE_REMAINING:return "Εκτέλεση διαθέσιμων διαγνωστικών";
   case REVIEW_RESULTS:return "Ολοκληρώθηκαν τα διαγνωστικά";
   default:return "Έλεγχος τοπικών δεδομένων";
  }
 }
}
