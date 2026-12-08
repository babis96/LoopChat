package gr.loopchat.app;

import android.app.UiAutomation;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.util.Log;
import android.view.accessibility.AccessibilityNodeInfo;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import java.util.*;

@RunWith(AndroidJUnit4.class)
public class LegacyArchiveUiTest {
 private static AccessibilityNodeInfo find(String text){
  UiAutomation automation=InstrumentationRegistry.getInstrumentation().getUiAutomation();
  AccessibilityNodeInfo root=automation.getRootInActiveWindow();
  if(root==null)return null;
  for(AccessibilityNodeInfo node:root.findAccessibilityNodeInfosByText(text)){
   if(node.getText()!=null&&text.equalsIgnoreCase(node.getText().toString())&&node.isVisibleToUser())return node;
  }
  return null;
 }
 private static void click(String text){
  long end=SystemClock.elapsedRealtime()+10000;
  while(SystemClock.elapsedRealtime()<end){
   AccessibilityNodeInfo node=find(text);
   for(int depth=0;node!=null&&depth<6;depth++,node=node.getParent()){
    if(node.isClickable()&&node.performAction(AccessibilityNodeInfo.ACTION_CLICK))return;
   }
   SystemClock.sleep(150);
  }
  fail("Visible clickable fixture text not found: "+text);
 }
 private static void visible(String text){
  long end=SystemClock.elapsedRealtime()+10000;
  while(SystemClock.elapsedRealtime()<end){if(find(text)!=null)return;SystemClock.sleep(150);}
  fail("Fixture text not visible: "+text);
 }
 @Test public void settingsArchiveShowsExactLastPageWithoutWriting(){
  Context context=ApplicationProvider.getApplicationContext();
  String store="loopchat_workspace",key="!__qa_ui_"+UUID.randomUUID();
  String raw="x".repeat(4096)+"Ω";
  SharedPreferences prefs=context.getSharedPreferences(store,Context.MODE_PRIVATE);
  Map<String,?> original=prefs.getAll();assertFalse(original.containsKey(key));
  try{
   assertTrue(prefs.edit().putString(key,raw).commit());
   Map<String,?> before=prefs.getAll();
   LegacyArchiveIndex index=new LegacyArchiveIndex(before.keySet());
   int page=index.pageOf(key),position=index.page(page).indexOf(key);
   try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
    scenario.onActivity(activity->{
     assertFalse(activity.active());assertFalse(activity.evaluating());assertFalse(activity.batchActive());
     assertNull(LoopService.instance.get());
     if(activity.web!=null){activity.web.stopLoading();activity.web.getSettings().setBlockNetworkLoads(true);}
    });
    click("Ρυθμίσεις");
    scenario.onActivity(activity->activity.classicSettings.fullScroll(android.view.View.FOCUS_DOWN));
    click("Παλαιά δεδομένα");click(store);
    for(int p=0;p<page;p++)click("Επόμ.");
    click((page*LegacyArchiveIndex.ROWS+position+1)+". "+LegacyArchiveIndex.label(key));
    click("Τιμή · String");click("Επόμ.");visible("Ω");
    click("Πίσω");click("Πίσω");
    visible((page*LegacyArchiveIndex.ROWS+position+1)+". "+LegacyArchiveIndex.label(key));
    assertEquals(before,prefs.getAll());
   }
   assertEquals(before,prefs.getAll());
  }finally{assertTrue(prefs.edit().remove(key).commit());}
  assertEquals(original,prefs.getAll());
  Log.i("LoopChatQA","LEGACY_ARCHIVE_UI_PAGING_PASS");
 }
}
