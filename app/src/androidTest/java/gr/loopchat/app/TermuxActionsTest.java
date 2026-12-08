package gr.loopchat.app;
import android.content.Context;
import android.content.Intent;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import java.util.*;

@RunWith(AndroidJUnit4.class)
public class TermuxActionsTest {
 @Test public void stableLegacyActionIdentities(){
  TermuxActions.Action[] actions=TermuxActions.Action.values();
  assertEquals(4,actions.length);
  assertArrayEquals(new String[]{"TEST","ARCH","DISK","SYSTEM"},Arrays.stream(actions).map(Enum::name).toArray(String[]::new));
 }
 @Test public void callbackTargetsOnlyPrivateReceiver(){
  Context c=ApplicationProvider.getApplicationContext();
  String id="11111111-1111-1111-1111-111111111111";
  Set<String> routes=new HashSet<>();
  for(TermuxActions.Action action:TermuxActions.Action.values()){
   Intent i=TermuxActions.callback(c,action,id);
   assertEquals("gr.loopchat.app.TERMUX_RESULT",i.getAction());
   assertEquals(c.getPackageName(),i.getComponent().getPackageName());
   assertEquals(TermuxResultReceiver.class.getName(),i.getComponent().getClassName());
   assertEquals("loopchat-result://local/"+action.name()+"/"+id,i.getDataString());
   assertNull(i.getExtras());
   assertTrue(routes.add(i.getDataString()));
  }
 }
 @Test public void argumentsCannotBeChanged(){
  String[] a=TermuxActions.Action.TEST.arguments();a[0]="changed";
  assertEquals("TB_ACTION_OK",TermuxActions.Action.TEST.arguments()[0]);
 }
 @Test public void noDispatchMethodsRemain(){
  Set<String> names=new HashSet<>();
  for(java.lang.reflect.Method method:TermuxActions.class.getDeclaredMethods())names.add(method.getName());
  assertEquals(Collections.singleton("callback"),names);
  for(java.lang.reflect.Method method:TermuxResults.class.getDeclaredMethods()){
   assertNotEquals("begin",method.getName());assertNotEquals("abandon",method.getName());
  }
  android.util.Log.i("LoopChatQA","TERMUX_DISPATCH_REMOVED_PASS");
 }
}
