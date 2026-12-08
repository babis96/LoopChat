package gr.loopchat.app;
import org.json.JSONObject;

/** Applies the actual production engine result and selects its next action after durable storage. */
final class CoreDecision {
 static JSONObject accept(LoopCoreSession core,JSONObject result)throws Exception{
  JSONObject next=result.getJSONObject("state");
  RuntimeHealth.carry(core.state,next);core.state=next;return next;
 }
 interface Port {
  boolean persist(String reason,boolean running,boolean force);
  void stop(String reason);boolean advanceBatch();void refreshHealth();
  long deadline();void markNotSubmitted(String reason);void cleanup(String old);void recover();void send(String turn,String next);void rollover();
 }
 static void dispatch(LoopCoreSession core,JSONObject result,String cleanupOld,java.util.function.LongSupplier clock,Port port){
  String reason=result.optString("reason"),action=result.optString("action");
  if(!port.persist(reason,core.state.optBoolean("running"),false)){port.stop("Αδυναμία αποθήκευσης — ασφαλής παύση");return;}
  if(!core.state.optBoolean("running")){if("TB_COMPLETE".equals(reason)&&port.advanceBatch())return;port.stop(reason);return;}
  port.refreshHealth();
  if(port.deadline()>0&&clock.getAsLong()>=port.deadline()){if("send".equals(action))port.markNotSubmitted("SCHEDULED_PAUSE_BEFORE_FILL");port.stop("Προγραμματισμένη παύση — διατηρήθηκε η συνεδρία");return;}
  switch(action){case "cleanup":port.cleanup(cleanupOld);break;case "recover":port.recover();break;case "send":port.send(core.state.optString("sentTurn"),result.optString("nextPrompt"));break;case "rollover":port.rollover();break;default:break;}
 }
}
