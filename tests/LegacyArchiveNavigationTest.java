package gr.loopchat.app;

import java.util.*;

public final class LegacyArchiveNavigationTest {
 static int checks;
 static void check(boolean ok){checks++;if(!ok)throw new AssertionError("navigation "+checks);}
 public static void main(String[] args){
  TreeSet<String> keys=new TreeSet<>();
  for(int i=0;i<10000;i++)keys.add(String.format(Locale.ROOT,"%05d",i));
  keys.add("😀".repeat(80)+"A");keys.add("😀".repeat(80)+"B");keys.add("");
  LegacyArchiveIndex index=new LegacyArchiveIndex(keys);
  int i=0;for(String key:keys){int page=index.pageOf(key);check(page==i/32);check(index.page(page).contains(key));i++;}
  for(String missing:Arrays.asList("absent","-1","😀".repeat(80)+"C")){
   boolean rejected=false;try{index.pageOf(missing);}catch(IllegalArgumentException ex){rejected=true;}check(rejected);
  }
  boolean rejected=false;try{new LegacyArchiveIndex(Collections.emptyList()).pageOf("");}catch(IllegalArgumentException ex){rejected=true;}check(rejected);
  check(index.pageOf("😀".repeat(80)+"A")==index.pageOf("😀".repeat(80)+"B"));
  System.out.println("PASS: "+checks+" archive navigation checks");
 }
}
