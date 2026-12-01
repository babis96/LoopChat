package gr.loopchat.app;
import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.io.*;
import java.security.MessageDigest;
import java.util.Locale;

final class EvidenceStore {
 static final long MAX_BYTES=128L*1024*1024;
 static final int MAX_RECORDS=100;
 static final class Result {final String sha256;final long size;Result(String sha256,long size){this.sha256=sha256;this.size=size;}}
 static boolean validExpected(String value){return value!=null&&value.matches("(?i)[0-9a-f]{64}");}
 static Result hash(InputStream input,long limit)throws Exception{
  if(input==null)throw new IOException("No input");
  MessageDigest d=MessageDigest.getInstance("SHA-256");byte[] b=new byte[32768];long bytes=0;
  for(int n;(n=input.read(b))!=-1;){if(n==0)continue;bytes+=n;if(bytes>limit)throw new IOException("Size limit");d.update(b,0,n);}
  StringBuilder hex=new StringBuilder();for(byte x:d.digest())hex.append(String.format(Locale.ROOT,"%02x",x&255));return new Result(hex.toString(),bytes);
 }
 static JSONObject record(String project,String label,String expected,Result result){
  if(project==null||project.isEmpty()||label==null||label.trim().isEmpty()||label.length()>200||!validExpected(expected))throw new IllegalArgumentException("Invalid evidence metadata");
  JSONObject j=new JSONObject();SessionJournal.put(j,"project",project);SessionJournal.put(j,"label",label.trim());SessionJournal.put(j,"expected",expected.toLowerCase(Locale.ROOT));SessionJournal.put(j,"actual",result.sha256);SessionJournal.put(j,"bytes",result.size);SessionJournal.put(j,"match",expected.equalsIgnoreCase(result.sha256));SessionJournal.put(j,"time",System.currentTimeMillis());return j;
 }
 private static SharedPreferences prefs(Context c){return c.getSharedPreferences("loopchat_evidence",Context.MODE_PRIVATE);}
 static JSONArray load(Context c){try{return new JSONArray(prefs(c).getString("records","[]"));}catch(Exception e){return new JSONArray();}}
 static synchronized boolean add(Context c,JSONObject j){JSONArray a=load(c);a.put(j);JSONArray b=new JSONArray();for(int i=Math.max(0,a.length()-MAX_RECORDS);i<a.length();i++)b.put(a.optJSONObject(i));return prefs(c).edit().putString("records",b.toString()).commit();}
 static final class Summary {int matched,failed,unique;long lastMatchAt;JSONArray latest=new JSONArray();}
 static Summary summarize(JSONArray records,String project){
  Summary result=new Summary();java.util.HashSet<String> seen=new java.util.HashSet<>();
  for(int i=records.length()-1;i>=0;i--){
   JSONObject j=records.optJSONObject(i);if(j==null||!project.equals(j.optString("project")))continue;
   String label=j.optString("label");if(label.isEmpty()||!seen.add(label))continue;
   result.unique++;result.latest.put(j);
   if(j.optBoolean("match")){result.matched++;result.lastMatchAt=Math.max(result.lastMatchAt,j.optLong("time"));}else result.failed++;
  }
  return result;
 }
 static Summary summary(Context c,String project){return summarize(load(c),project);}
 static String report(Context c,String project){Summary s=summary(c,project);StringBuilder out=new StringBuilder();
  for(int i=0;i<s.latest.length();i++){JSONObject j=s.latest.optJSONObject(i);if(j==null)continue;out.append(j.optBoolean("match")?"MATCH ":"MISMATCH ").append(j.optString("label")).append(" · ").append(j.optLong("bytes")).append(" bytes\nSHA-256: ").append(j.optString("actual")).append("\nExpected: ").append(j.optString("expected")).append("\n\n");}
  return "Έργο: "+project+"\nΔιακριτά παραδοτέα με συμφωνία hash: "+s.matched+"/"+s.unique+"\nΑποκλίσεις: "+s.failed+"\nΜετρά μόνο ο τελευταίος έλεγχος ανά όνομα παραδοτέου. Η συμφωνία hash πιστοποιεί την ταυτότητα των bytes με το αναμενόμενο hash, όχι την ορθότητα ή την ολοκλήρωση της εργασίας.\n\n"+out;
 }
}
