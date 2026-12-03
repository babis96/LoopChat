package gr.loopchat.app;
import java.util.*;

/** Bounded local library reads. Selection always uses the same ID snapshot as its labels. */
final class MissionLibraryPage {
 static final int SIZE=8;
 static int pages(int count){if(count<0)throw new IllegalArgumentException("Negative count");return Math.max(1,count/SIZE+(count%SIZE==0?0:1));}
 static int clamp(int requested,int count){return Math.max(0,Math.min(requested,pages(count)-1));}
 static List<String> slice(List<String> ids,int requested){int start=clamp(requested,ids.size())*SIZE;return new ArrayList<>(ids.subList(start,Math.min(ids.size(),start+SIZE)));}
}
