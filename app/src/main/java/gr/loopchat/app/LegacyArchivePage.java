package gr.loopchat.app;

/** Bounded display of raw archived text; never changes the underlying value. */
final class LegacyArchivePage {
 static final int SIZE=4096;
 static int count(String text){return new Cursor(text).pages();}
 static String read(String text,int index){return new Cursor(text).read(index);}
 static final class Cursor {
  private final String text;
  private final int points;
  private int page,offset;
  Cursor(String text){this.text=text;points=text.codePointCount(0,text.length());}
  int pages(){return Math.max(1,points/SIZE+(points%SIZE==0?0:1));}
  String read(int index){
   if(index<0||index>=pages())throw new IllegalArgumentException("Invalid archive page");
   offset=text.offsetByCodePoints(offset,(index-page)*SIZE);page=index;
   int end=text.offsetByCodePoints(offset,Math.min(SIZE,points-index*SIZE));
   return text.substring(offset,end);
  }
 }
 private LegacyArchivePage(){}
}
