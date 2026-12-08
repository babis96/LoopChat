package gr.loopchat.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import java.util.*;

@RunWith(AndroidJUnit4.class)
public class LegacyArchiveAndroidTest {
 @Test public void typedReadPreservesExistingPreferences(){
  Context context=ApplicationProvider.getApplicationContext();
  String prefix="__qa_archive_"+UUID.randomUUID()+":";
  String raw="{invalid\n Ελληνικά "+ "😀".repeat(4097)+"\nTB_COMPLETE";
  Set<String> tags=new HashSet<>(Arrays.asList("",raw,"PENDING"));
  for(String name:LegacyArchive.STORES){
   SharedPreferences prefs=context.getSharedPreferences(name,Context.MODE_PRIVATE);
   Map<String,?> original=prefs.getAll();
   for(String key:original.keySet())assertFalse(key.startsWith(prefix));
   try{
    assertTrue(prefs.edit().putString(prefix+"raw",raw).putStringSet(prefix+"tags",tags)
     .putBoolean(prefix+"flag",false).putInt(prefix+"int",Integer.MIN_VALUE)
     .putLong(prefix+"long",Long.MAX_VALUE).putFloat(prefix+"float",-0.0f).commit());
    Map<String,?> before=prefs.getAll();
    Map<String,Object> read=LegacyArchiveDialog.read(context,name);
    assertEquals(before,read);
    assertEquals(raw,read.get(prefix+"raw"));
    assertEquals(tags,read.get(prefix+"tags"));
    assertEquals(0x80000000,Float.floatToRawIntBits((Float)read.get(prefix+"float")));
    assertTrue(read.get(prefix+"int") instanceof Integer);
    assertTrue(read.get(prefix+"long") instanceof Long);
    StringBuilder rebuilt=new StringBuilder();
    for(int p=0;p<LegacyArchivePage.count(raw);p++)rebuilt.append(LegacyArchivePage.read((String)read.get(prefix+"raw"),p));
    assertEquals(raw,rebuilt.toString());
    assertEquals(before,prefs.getAll());
   }finally{
    SharedPreferences.Editor cleanup=prefs.edit();
    for(String key:new String[]{"raw","tags","flag","int","long","float"})cleanup.remove(prefix+key);
    assertTrue(cleanup.commit());
   }
   assertEquals(original,prefs.getAll());
  }
  Log.i("LoopChatQA","LEGACY_ARCHIVE_READ_ONLY_PASS");
 }
 @Test public void rejectsUnrelatedStores(){
  Context context=ApplicationProvider.getApplicationContext();
  for(String name:Arrays.asList("MainActivity","loopchat_journal","loopchat_projects")){
   boolean rejected=false;try{LegacyArchiveDialog.read(context,name);}catch(IllegalArgumentException expected){rejected=true;}
   assertTrue(rejected);
  }
 }
}
