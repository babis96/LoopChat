package gr.loopchat.app;
import android.content.Intent;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class TermuxActionsTest {
 @Test public void exactFixedCommandsAndExplicitDestination(){
  String[] bins={"echo","uname","df","uname"};String[][] args={{"TB_ACTION_OK"},{"-m"},{"-h","."},{"-s"}};
  TermuxActions.Action[] actions=TermuxActions.Action.values();assertEquals(4,actions.length);
  for(int i=0;i<actions.length;i++){
   Intent x=TermuxActions.intent(actions[i]);assertEquals("com.termux.RUN_COMMAND",x.getAction());
   assertEquals("com.termux",x.getComponent().getPackageName());assertEquals("com.termux.app.RunCommandService",x.getComponent().getClassName());
   assertEquals("$PREFIX/bin/"+bins[i],x.getStringExtra("com.termux.RUN_COMMAND_PATH"));assertArrayEquals(args[i],x.getStringArrayExtra("com.termux.RUN_COMMAND_ARGUMENTS"));
   assertTrue(x.getBooleanExtra("com.termux.RUN_COMMAND_BACKGROUND",false));assertEquals(4,x.getExtras().size());
  }
 }
 @Test public void permissionAndBusyGate(){assertTrue(TermuxActions.permitted(true,false,false,false));for(int i=0;i<16;i++){boolean p=(i&1)!=0,a=(i&2)!=0,e=(i&4)!=0,r=(i&8)!=0;assertEquals(i==1,TermuxActions.permitted(p,a,e,r));}}
 @Test public void argumentsCannotBeChanged(){String[] a=TermuxActions.Action.TEST.arguments();a[0]="changed";assertEquals("TB_ACTION_OK",TermuxActions.Action.TEST.arguments()[0]);}
 @Test(expected=IllegalArgumentException.class) public void unknownActionRejected(){TermuxActions.intent(null);}
}
