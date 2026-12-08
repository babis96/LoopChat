package gr.loopchat.app;

import java.util.*;

/** Bounded index for a single immutable archive snapshot. Labels are not identifiers. */
final class LegacyArchiveIndex {
 static final int ROWS=32;
 private final List<String> entries;
 LegacyArchiveIndex(Collection<String> values){
  entries=new ArrayList<>(values);Collections.sort(entries);
 }
 int pages(){return Math.max(1,entries.size()/ROWS+(entries.size()%ROWS==0?0:1));}
 List<String> page(int page){
  if(page<0||page>=pages())throw new IllegalArgumentException("Invalid index page");
  int start=page*ROWS;return Collections.unmodifiableList(entries.subList(start,start+Math.min(ROWS,entries.size()-start)));
 }
 int pageOf(String value){
  int position=Collections.binarySearch(entries,value);
  if(position<0)throw new IllegalArgumentException("Unknown archive entry");
  return position/ROWS;
 }
 static String label(String value){
  int points=value.codePointCount(0,value.length());
  String prefix=value.substring(0,value.offsetByCodePoints(0,Math.min(80,points)));
  return prefix.replace('\n',' ').replace('\r',' ')+(points>80?"…":"");
 }
}
