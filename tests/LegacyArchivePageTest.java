package gr.loopchat.app;

public final class LegacyArchivePageTest {
 static int checks;
 static void check(boolean ok){checks++;if(!ok)throw new AssertionError("page check "+checks);}
 static void rejects(Runnable r){boolean ok=false;try{r.run();}catch(IllegalArgumentException ex){ok=true;}check(ok);}
 static void roundTrip(String text,int expected){
  check(LegacyArchivePage.count(text)==expected);
  StringBuilder reconstructed=new StringBuilder();
  for(int i=0;i<expected;i++){
   String page=LegacyArchivePage.read(text,i);
   check(page.codePointCount(0,page.length())<=4096);
   check(page.isEmpty()||!Character.isLowSurrogate(page.charAt(0)));
   check(page.isEmpty()||!Character.isHighSurrogate(page.charAt(page.length()-1)));
   reconstructed.append(page);
  }
  check(text.contentEquals(reconstructed));
  rejects(()->LegacyArchivePage.read(text,-1));
  rejects(()->LegacyArchivePage.read(text,expected));
 }
 public static void main(String[] args){
  roundTrip("",1);roundTrip("{invalid\n raw\u0000 Ελληνικά}",1);
  roundTrip("a".repeat(4095),1);roundTrip("a".repeat(4096),1);roundTrip("a".repeat(4097),2);
  roundTrip("a".repeat(4095)+"\ud83d\ude00"+"b",2);
  roundTrip("\ud83d\ude00".repeat(8193),3);
  roundTrip("x".repeat(256000),63);
  System.out.println("PASS: "+checks+" legacy archive page checks");
 }
}
