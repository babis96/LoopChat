package gr.loopchat.app;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

/** Legacy action identities and result routing only. No new external dispatch. */
final class TermuxActions {
 enum Action {
  TEST, ARCH, DISK, SYSTEM;
  ActionRegistry.Spec spec(){return ActionRegistry.LOCAL.get(name());}
  String[] arguments(){return spec().arguments();}
  String preview(){return spec().preview();}
 }
 static Intent callback(Context c,Action action,String id){
  return new Intent(c,TermuxResultReceiver.class).setAction("gr.loopchat.app.TERMUX_RESULT")
    .setData(Uri.parse("loopchat-result://local/"+action.name()+"/"+id));
 }
 private TermuxActions(){}
}
