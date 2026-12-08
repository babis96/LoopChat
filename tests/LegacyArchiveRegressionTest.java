package gr.loopchat.app;

import java.util.*;

/** Combined preservation and paging regression; synthetic data only. */
public final class LegacyArchiveRegressionTest {
 static int checks;
 static void check(boolean ok){checks++;if(!ok)throw new AssertionError("archive regression "+checks);}
 static void roundTrip(String text){
  StringBuilder out=new StringBuilder();
  for(int p=0;p<LegacyArchivePage.count(text);p++){
   String part=LegacyArchivePage.read(text,p);
   check(part.codePointCount(0,part.length())<=LegacyArchivePage.SIZE);
   out.append(part);
  }
  check(text.contentEquals(out));
 }
 public static void main(String[] args){
  String raw="\u0000\r\n Ελληνικά \ud800"+"x".repeat(4090)+"\ud83d\ude00\udc00\nTB_NEXT_PROMPT_BEGIN\nTB_COMPLETE\n";
  Set<String> set=new HashSet<>(Arrays.asList("",raw,"UNKNOWN"));
  Map<String,Object> values=new HashMap<>();
  values.put("raw",raw);values.put("set",set);values.put("zero",-0.0f);
  values.put("nan",Float.intBitsToFloat(0x7fc01234));values.put("long",Long.MIN_VALUE);
  values.put("int",Integer.MIN_VALUE);values.put("flag",false);
  for(String store:LegacyArchive.STORES){
   Map<String,Object> snapshot=LegacyArchive.snapshot(store,values);
   check(snapshot.equals(values));check(snapshot.get("long") instanceof Long);
   check(snapshot.get("int") instanceof Integer);check(snapshot.get("flag") instanceof Boolean);
   check(Float.floatToRawIntBits((Float)snapshot.get("zero"))==0x80000000);
   check(Float.floatToRawIntBits((Float)snapshot.get("nan"))==0x7fc01234);
   roundTrip((String)snapshot.get("raw"));
   for(Object entry:(Set<?>)snapshot.get("set"))roundTrip((String)entry);
   set.clear();check(((Set<?>)snapshot.get("set")).size()==3);
   set.addAll(Arrays.asList("",raw,"UNKNOWN"));
   check(snapshot.equals(values));
  }
  check(values.size()==7);check(set.size()==3);
  System.out.println("PASS: "+checks+" combined archive/paging regression checks");
 }
}
