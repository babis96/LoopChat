package gr.loopchat.app;
import java.util.*;

/** Recommendation only. No permissions, execution, retry or external message submission. */
final class ActionRouter {
 enum Next { CHECK_PENDING, REVIEW_FAILURE, APPROVE_TEST, APPROVE_REMAINING, REVIEW_RESULTS, INVALID }
 static Next choose(String[] states){
  if(states==null||states.length!=3)return Next.INVALID;
  for(String state:states)if(!Arrays.asList("NOT_RUN","PENDING","SUCCESS","FAILED","ERROR","UNKNOWN").contains(state))return Next.INVALID;
  for(String state:states)if("PENDING".equals(state))return Next.CHECK_PENDING;
  for(String state:states)if(Arrays.asList("FAILED","ERROR","UNKNOWN").contains(state))return Next.REVIEW_FAILURE;
  if("NOT_RUN".equals(states[0]))return Next.APPROVE_TEST;
  for(String state:states)if("NOT_RUN".equals(state))return Next.APPROVE_REMAINING;
  return Next.REVIEW_RESULTS;
 }
 static int[] retrySelection(String[] states){
  if(choose(states)!=Next.REVIEW_FAILURE)return new int[0];
  if(Arrays.asList("FAILED","ERROR","UNKNOWN").contains(states[0]))return new int[]{0};
  if(!"SUCCESS".equals(states[0]))return new int[0];
  int[] out=new int[2];int n=0;
  for(int i=1;i<states.length;i++)if(Arrays.asList("FAILED","ERROR","UNKNOWN").contains(states[i]))out[n++]=i;
  return Arrays.copyOf(out,n);
 }
 static String label(Next n){
  switch(n){
   case CHECK_PENDING:return "Έλεγχος εκκρεμούς αποτελέσματος";
   case REVIEW_FAILURE:return "Διάγνωση αποτυχίας";
   case APPROVE_TEST:return "Δοκιμή σύνδεσης Termux";
   case APPROVE_REMAINING:return "Εκτέλεση υπόλοιπων διαγνωστικών";
   case REVIEW_RESULTS:return "Ολοκληρώθηκαν τα διαγνωστικά";
   default:return "Έλεγχος τοπικών δεδομένων";
  }
 }
}
