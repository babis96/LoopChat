package gr.loopchat.app;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import java.util.*;

@RunWith(AndroidJUnit4.class)
public class TermuxCompatibilityTest {
 @Test public void pendingResultIdentitySurvivesLegacyRetirement(){
  Context base=ApplicationProvider.getApplicationContext();
  String ns="__qa_termux_compat_"+UUID.randomUUID();
  SharedPreferences prefs=base.getSharedPreferences(ns,Context.MODE_PRIVATE);
  Context isolated=new ContextWrapper(base){
   @Override public SharedPreferences getSharedPreferences(String name,int mode){
    assertEquals("tb_actions_results_v1",name);
    return prefs;
   }
  };
  String id=UUID.randomUUID().toString(),unknown=UUID.randomUUID().toString();
  TermuxResultReceiver receiver=new TermuxResultReceiver();
  Bundle ok=new Bundle();ok.putInt("err",-1);ok.putInt("exitCode",0);ok.putString("stdout","TB_ACTION_OK");
  try{
   assertTrue(prefs.edit().putLong("revision",7)
    .putString("TEST:id",id).putString("TEST:state","PENDING")
    .putString("ARCH:id",unknown).putString("ARCH:state","UNKNOWN")
    .putString("ARCH:output","prior uncertainty").commit());
   Map<String,?> before=prefs.getAll();
   receiver.onReceive(isolated,null);
   receiver.onReceive(isolated,new Intent("wrong.action"));
   receiver.onReceive(isolated,TermuxActions.callback(isolated,TermuxActions.Action.TEST,unknown).putExtra("result",ok));
   receiver.onReceive(isolated,TermuxActions.callback(isolated,TermuxActions.Action.ARCH,unknown).putExtra("result",ok));
   receiver.onReceive(isolated,TermuxActions.callback(isolated,TermuxActions.Action.DISK,id).putExtra("result",ok));
   receiver.onReceive(isolated,new Intent("gr.loopchat.app.TERMUX_RESULT").setData(Uri.parse("loopchat-result://local/INVALID/"+id)).putExtra("result",ok));
   assertEquals(before,prefs.getAll());
   receiver.onReceive(isolated,TermuxActions.callback(isolated,TermuxActions.Action.TEST,id).putExtra("result",ok));
   assertEquals("SUCCESS",prefs.getString("TEST:state",""));
   assertEquals(id,prefs.getString("TEST:id",""));
   assertTrue(prefs.getString("TEST:output","").contains("TB_ACTION_OK"));
   assertEquals("UNKNOWN",prefs.getString("ARCH:state",""));
   assertEquals("prior uncertainty",prefs.getString("ARCH:output",""));
   assertEquals(8L,prefs.getLong("revision",0));
   assertFalse(TermuxResults.pending(isolated));
   Map<String,?> after=prefs.getAll();
   receiver.onReceive(isolated,TermuxActions.callback(isolated,TermuxActions.Action.TEST,id).putExtra("result",ok));
   assertEquals(after,prefs.getAll());
  }finally{assertTrue(base.deleteSharedPreferences(ns));}
  Log.i("LoopChatQA","TERMUX_COMPAT_PENDING_RESULT_PASS");
 }
}
