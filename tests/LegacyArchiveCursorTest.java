package gr.loopchat.app;

import java.util.*;

public final class LegacyArchiveCursorTest {
 static int checks;
 static void check(boolean ok){checks++;if(!ok)throw new AssertionError("cursor "+checks);}
 static void verify(String text){
  LegacyArchivePage.Cursor cursor=new LegacyArchivePage.Cursor(text);
  int points=text.codePointCount(0,text.length()),pages=Math.max(1,(points+4095)/4096);
  check(cursor.pages()==pages);
  List<String> expected=new ArrayList<>();StringBuilder joined=new StringBuilder();
  for(int p=0;p<pages;p++){
   int start=text.offsetByCodePoints(0,p*4096),end=text.offsetByCodePoints(start,Math.min(4096,points-p*4096));
   expected.add(text.substring(start,end));String got=cursor.read(p);check(got.equals(expected.get(p)));joined.append(got);
  }
  check(joined.toString().equals(text));
  for(int p=pages-1;p>=0;p--)check(cursor.read(p).equals(expected.get(p)));
  Random random=new Random(42);for(int i=0;i<100;i++){int p=random.nextInt(pages);check(cursor.read(p).equals(expected.get(p)));}
  for(int bad:new int[]{-1,pages,Integer.MAX_VALUE}){boolean rejected=false;try{cursor.read(bad);}catch(IllegalArgumentException ex){rejected=true;}check(rejected);check(cursor.read(0).equals(expected.get(0)));}
 }
 public static void main(String[] args){
  for(String text:new String[]{"","a","a".repeat(4096),"a".repeat(4095)+"😀x","\ud800x\udc00".repeat(5000),"Ελληνικά😀".repeat(50000),"x".repeat(256000)})verify(text);
  System.out.println("PASS: "+checks+" archive cursor checks");
 }
}
