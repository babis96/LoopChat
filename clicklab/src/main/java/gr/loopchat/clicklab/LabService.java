package gr.loopchat.clicklab;
import android.accessibilityservice.AccessibilityService;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.List;

/** Only acts on the exact synthetic fixture in this separate application. */
public final class LabService extends AccessibilityService {
 private static LabService instance;
 static boolean connected(){return instance!=null;}
 static void stopLab(){LabService service=instance;instance=null;if(service!=null)service.disableSelf();}
 @Override protected void onServiceConnected(){super.onServiceConnected();instance=this;}
 @Override public void onAccessibilityEvent(AccessibilityEvent event){
  LabActivity a=LabActivity.current;
  long now=SystemClock.elapsedRealtime();
  if(a==null||!a.foreground||!a.running||!a.gate.active(now)||event==null||!ClickGate.PACKAGE.contentEquals(event.getPackageName()==null?"":event.getPackageName()))return;
  AccessibilityNodeInfo root=getRootInActiveWindow();
  if(root==null||!ClickGate.PACKAGE.contentEquals(root.getPackageName()==null?"":root.getPackageName()))return;
  List<AccessibilityNodeInfo> nodes=root.findAccessibilityNodeInfosByViewId(ClickGate.ID);
  if(nodes==null||nodes.size()!=1)return;
  AccessibilityNodeInfo node=nodes.get(0);
  String pkg=node.getPackageName()==null?"":node.getPackageName().toString();
  String label=node.getText()==null?"":node.getText().toString();
  boolean ready=node.isClickable()&&node.isEnabled()&&node.isVisibleToUser()&&"android.widget.Button".contentEquals(node.getClassName()==null?"":node.getClassName());
  if(!a.gate.claim(SystemClock.elapsedRealtime(),a.foreground,pkg,node.getViewIdResourceName(),label,nodes.size(),ready))return;
  boolean accepted=node.performAction(AccessibilityNodeInfo.ACTION_CLICK);
  if(!accepted&&a.running){a.end("FAIL: το Android απέρριψε το κλικ");stopLab();}
 }
 @Override public void onInterrupt(){LabActivity a=LabActivity.current;if(a!=null&&a.running)a.end("Διακόπηκε η υπηρεσία");stopLab();}
 @Override public void onDestroy(){if(instance==this)instance=null;super.onDestroy();}
}
