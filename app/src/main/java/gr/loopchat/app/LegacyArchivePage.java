package gr.loopchat.app;

/** Bounded display of raw archived text; never changes the underlying value. */
final class LegacyArchivePage {
 static final int SIZE=4096;
 static int count(String text){
  int points=text.codePointCount(0,text.length());
  return Math.max(1,points/SIZE+(points%SIZE==0?0:1));
 }
 static String read(String text,int index){
  if(index<0||index>=count(text))throw new IllegalArgumentException("Invalid archive page");
  int from=text.offsetByCodePoints(0,index*SIZE);
  int end=text.offsetByCodePoints(from,Math.min(SIZE,text.codePointCount(from,text.length())));
  return text.substring(from,end);
 }
 private LegacyArchivePage(){}
}
