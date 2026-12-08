package gr.loopchat.app;

import java.util.*;

public final class LegacyArchiveIndexTest {
 static int checks;
 static void check(boolean value){checks++;if(!value)throw new AssertionError("index check "+checks);}
 static void reject(Runnable r){boolean failed=false;try{r.run();}catch(IllegalArgumentException|UnsupportedOperationException expected){failed=true;}check(failed);}
 public static void main(String[] args){
  for(int n:new int[]{0,1,31,32,33,64,65,10000}){
   List<String> source=new ArrayList<>();for(int i=n;i>0;i--)source.add("key "+i);
   List<String> expected=new ArrayList<>(source);Collections.sort(expected);
   LegacyArchiveIndex index=new LegacyArchiveIndex(source);source.clear();
   check(index.pages()==Math.max(1,(n+31)/32));List<String> actual=new ArrayList<>();
   for(int p=0;p<index.pages();p++){List<String> page=index.page(p);check(page.size()<=32);actual.addAll(page);reject(()->page.add("bad"));}
   check(actual.equals(expected));reject(()->index.page(-1));reject(()->index.page(index.pages()));
  }
  String common="😀".repeat(80);String a=common+"A",b=common+"B";
  check(LegacyArchiveIndex.label(a).equals(LegacyArchiveIndex.label(b)));
  LegacyArchiveIndex duplicates=new LegacyArchiveIndex(Arrays.asList(a,b));check(duplicates.page(0).equals(Arrays.asList(a,b)));
  check(LegacyArchiveIndex.label(a).codePointCount(0,LegacyArchiveIndex.label(a).length())==81);
  check(LegacyArchiveIndex.label("a\r\nb").equals("a  b"));check(LegacyArchiveIndex.label("").isEmpty());
  System.out.println("PASS: "+checks+" bounded archive index checks");
 }
}
