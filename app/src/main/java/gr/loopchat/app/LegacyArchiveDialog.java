package gr.loopchat.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import java.util.*;
import java.util.function.Consumer;

/** Local, explicitly opened, read-only view. No storage writes or execution entry points. */
final class LegacyArchiveDialog {
 private final Activity activity;
 private LegacyArchiveDialog(Activity activity){this.activity=activity;}
 static void open(Activity activity){new LegacyArchiveDialog(activity).stores();}
 private void stores(){
  if(activity.isFinishing()||activity.isDestroyed())return;
  String[] names=LegacyArchive.STORES.toArray(new String[0]);
  new AlertDialog.Builder(activity).setTitle("Παλαιά δεδομένα · μόνο ανάγνωση")
   .setItems(names,(d,i)->store(names[i])).setNegativeButton("Κλείσιμο",null).show();
 }
 static Map<String,Object> read(Context context,String name){
  if(!LegacyArchive.STORES.contains(name))throw new IllegalArgumentException("Unknown legacy store");
  return LegacyArchive.snapshot(name,context.getSharedPreferences(name,Context.MODE_PRIVATE).getAll());
 }
 private void store(String name){
  try{
   Map<String,Object> snapshot=read(activity,name);
   keys(name,snapshot,new LegacyArchiveIndex(snapshot.keySet()),0);
  }catch(RuntimeException error){
   new AlertDialog.Builder(activity).setTitle("Αδυναμία ανάγνωσης")
    .setMessage("Τα δεδομένα δεν τροποποιήθηκαν.").setPositiveButton("Πίσω",(d,w)->stores()).show();
  }
 }
 private void index(String title,LegacyArchiveIndex index,int page,Consumer<String> select,Runnable back){
  if(activity.isFinishing()||activity.isDestroyed())return;
  List<String> values=index.page(page);String[] labels=new String[values.size()];
  for(int i=0;i<values.size();i++)labels[i]=(page*LegacyArchiveIndex.ROWS+i+1)+". "+LegacyArchiveIndex.label(values.get(i));
  AlertDialog.Builder dialog=new AlertDialog.Builder(activity).setTitle(title+" · "+(page+1)+"/"+index.pages());
  if(labels.length==0)dialog.setMessage("Δεν υπάρχουν εγγραφές.");
  else dialog.setItems(labels,(d,i)->select.accept(values.get(i)));
  dialog.setNeutralButton("Πίσω",(d,w)->back.run());
  if(page>0)dialog.setNegativeButton("Προηγ.",(d,w)->index(title,index,page-1,select,back));
  if(page+1<index.pages())dialog.setPositiveButton("Επόμ.",(d,w)->index(title,index,page+1,select,back));
  dialog.show();
 }
 private void keys(String name,Map<String,Object> snapshot,LegacyArchiveIndex index,int page){
  index(name,index,page,key->record(name,snapshot,index,key),this::stores);
 }
 private void record(String name,Map<String,Object> snapshot,LegacyArchiveIndex index,String key){
  if(activity.isFinishing()||activity.isDestroyed())return;
  Runnable back=()->record(name,snapshot,index,key);
  Object value=snapshot.get(key);
  new AlertDialog.Builder(activity).setTitle("Εγγραφή · "+LegacyArchiveIndex.label(key))
   .setItems(new String[]{"Πλήρες κλειδί","Τιμή · "+type(value)},(d,i)->{
    if(i==0)text("Πλήρες κλειδί",key,0,back);
    else value(value,back);
   }).setNegativeButton("Πίσω",(d,w)->keys(name,snapshot,index,index.pageOf(key))).show();
 }
 private static String type(Object value){return value instanceof Set?"StringSet":value.getClass().getSimpleName();}
 private void value(Object value,Runnable back){
  if(value instanceof Set){
   List<String> values=new ArrayList<>();for(Object item:(Set<?>)value)values.add((String)item);
   LegacyArchiveIndex index=new LegacyArchiveIndex(values);
   members(index,0,back);
  }else text(type(value),String.valueOf(value),0,back);
 }
 private void members(LegacyArchiveIndex index,int page,Runnable back){
  index("StringSet",index,page,item->text("Στοιχείο StringSet",item,0,()->members(index,index.pageOf(item),back)),back);
 }
 private void text(String title,String content,int page,Runnable back){
  text(title,new LegacyArchivePage.Cursor(content),page,back);
 }
 private void text(String title,LegacyArchivePage.Cursor cursor,int page,Runnable back){
  if(activity.isFinishing()||activity.isDestroyed())return;
  int pages=cursor.pages();
  AlertDialog.Builder dialog=new AlertDialog.Builder(activity).setTitle(title+" · "+(page+1)+"/"+pages)
   .setMessage(cursor.read(page)).setNeutralButton("Πίσω",(d,w)->back.run());
  if(page>0)dialog.setNegativeButton("Προηγ.",(d,w)->text(title,cursor,page-1,back));
  if(page+1<pages)dialog.setPositiveButton("Επόμ.",(d,w)->text(title,cursor,page+1,back));
  dialog.show();
 }
}
