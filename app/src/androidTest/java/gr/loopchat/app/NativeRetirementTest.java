package gr.loopchat.app;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.util.Log;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import java.util.*;

@RunWith(AndroidJUnit4.class)
public class NativeRetirementTest {
 private static Set<String> names(PackageManager pm,Intent intent){
  Set<String> result=new HashSet<>();
  for(ResolveInfo info:pm.queryIntentActivities(intent,0))result.add(info.activityInfo.name);
  return result;
 }
 private static void absent(PackageManager pm,ComponentName component)throws Exception{
  try{pm.getActivityInfo(component,PackageManager.MATCH_DISABLED_COMPONENTS);fail("Retired component still registered: "+component);}
  catch(PackageManager.NameNotFoundException expected){}
 }
 @Test public void onlyClassicLauncherAndPrivateCompatibilityReceiver()throws Exception{
  Context context=ApplicationProvider.getApplicationContext();
  String pkg=context.getPackageName();
  PackageManager pm=context.getPackageManager();
  Intent launcher=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(pkg);
  assertEquals(Collections.singleton(MainActivity.class.getName()),names(pm,launcher));
  for(String action:Arrays.asList(Intent.ACTION_SEND,Intent.ACTION_PROCESS_TEXT,Intent.ACTION_SEND_MULTIPLE)){
   Intent share=new Intent(action).addCategory(Intent.CATEGORY_DEFAULT).setType("text/plain").setPackage(pkg);
   assertTrue("Unexpected share handler: "+action,names(pm,share).isEmpty());
  }
  absent(pm,new ComponentName(pkg,pkg+".NativeWorkspaceActivity"));
  absent(pm,new ComponentName(pkg,pkg+".NativeMarkerShare"));
  ActivityInfo main=pm.getActivityInfo(new ComponentName(context,MainActivity.class),0);
  assertTrue(main.exported);
  assertFalse(pm.getReceiverInfo(new ComponentName(context,TermuxResultReceiver.class),0).exported);
  assertFalse(pm.getServiceInfo(new ComponentName(context,LoopService.class),0).exported);
  Log.i("LoopChatQA","NATIVE_ENTRYPOINT_RETIREMENT_PASS");
 }
}
