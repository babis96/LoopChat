package gr.loopchat.app;
import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.os.*;
import java.lang.ref.WeakReference;

public class LoopService extends Service {
 static WeakReference<MainActivity> owner=new WeakReference<>(null);
 static int runningSession=-1;
 static final String STOP="gr.loopchat.app.STOP";
 static final int NOTICE=101;
 int session=-1; long leaseRenewedAt=-1; String lastNotice=""; static WeakReference<LoopService> instance=new WeakReference<>(null);
 static void kick(int session){LoopService s=instance.get();if(s!=null&&s.session==session){s.leaseHandler.removeCallbacks(s.driver);s.leaseHandler.post(s.driver);}}
 final Runnable driver=new Runnable(){public void run(){
  MainActivity a=owner.get();
  if(a==null||!a.serviceWork()||a.epoch!=session||!a.backgroundRequested||!runningFor(session)){stopSelf();return;}
  if(!ensureLease(a))return;
  try{a.driveTick();}catch(RuntimeException e){a.stop("Σφάλμα παρακολούθησης — ασφαλής παύση χωρίς επανάληψη");stopSelf();return;}
  leaseHandler.removeCallbacks(this);
  if(a.serviceWork()&&a.epoch==session&&runningFor(session)){if(!a.active()&&a.batchActive())updateNotice("Σειρά ΤΒ — μετάβαση έργου χωρίς αποστολή");else if(a.recoveryLoading)updateNotice("Ανάκτηση προβολής — χωρίς επανάληψη αποστολής");else if(a.state.optBoolean("recoveryGuard"))updateNotice("Αναμονή επιβεβαίωσης μετά την ανάκτηση");else if(a.idleBlocksNetwork())updateNotice("Doze — αναμονή διαθέσιμου δικτύου");else if(a.connectivity.offline())updateNotice("Χωρίς δίκτυο — αναμονή");else if(!a.memoryGate.waiting()&&a.rendererUnresponsiveAt<0)updateNotice("Επιβεβαιωμένες αποστολές: "+a.state.optInt("confirmed")+" / "+a.state.optInt("count"));leaseHandler.postDelayed(this,a.driverInterval());}
 }};
 /** Transfer the existing live lease on the main thread. Never restart an FGS from background. */
 static boolean transfer(MainActivity a,int oldEpoch,int newEpoch){
  LoopService s=instance.get();
  if(s==null||owner.get()!=a||s.session!=oldEpoch||!runningFor(oldEpoch)||a.epoch!=newEpoch||!a.serviceWork()||!a.backgroundRequested)return false;
  s.session=newEpoch;runningSession=newEpoch;s.lastNotice="";
  s.updateNotice("Σειρά ΤΒ — συνέχεια με την ίδια υπηρεσία");
  s.leaseHandler.removeCallbacks(s.driver);s.leaseHandler.post(s.driver);return true;
 }
 static void health(int session,String message){LoopService s=instance.get();if(s!=null&&s.session==session)s.updateNotice(message);}
 void updateNotice(String message){String text=message.isEmpty()?"Παρακολούθηση συνομιλίας · πάτησε Παύση για διακοπή":message;if(text.equals(lastNotice))return;try{getSystemService(NotificationManager.class).notify(NOTICE,notice(text));lastNotice=text;}catch(Exception ignored){}}
 Notification notice(String message){
   Intent open=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP);
   PendingIntent show=PendingIntent.getActivity(this,session,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
   Intent stop=new Intent(this,LoopService.class).setAction(STOP).putExtra("session",session);
   PendingIntent halt=PendingIntent.getService(this,session,stop,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
   return new Notification.Builder(this,"loop_running").setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("LoopChat — ενεργός ΤΒ").setContentText(message).setStyle(new Notification.BigTextStyle().bigText(message)).setContentIntent(show).setOngoing(true).setOnlyAlertOnce(true).addAction(new Notification.Action.Builder(android.R.drawable.ic_media_pause,"Παύση",halt).build()).build();
 }

 PowerManager.WakeLock wake; Handler leaseHandler=new Handler(Looper.getMainLooper());
 boolean ensureLease(MainActivity a){
  long now=SystemClock.elapsedRealtime();
  try{if(wake==null)throw new IllegalStateException("Missing wake lock");if(ViewHealth.leaseDue(wake.isHeld(),leaseRenewedAt,now)){wake.acquire(20*60*1000L);leaseRenewedAt=now;}return true;}
  catch(RuntimeException e){a.stop("Αδυναμία διατήρησης υπηρεσίας");stopSelf();return false;}
 }
 Runnable renewLease=new Runnable(){public void run(){MainActivity a=owner.get();if(a==null||!a.serviceWork()||a.epoch!=session||!a.backgroundRequested){stopSelf();return;}if(ensureLease(a)){leaseHandler.removeCallbacks(this);leaseHandler.postDelayed(this,10*60*1000L);}}};
 static void attach(MainActivity a){owner=new WeakReference<>(a);}
 static void detach(MainActivity a){if(owner.get()==a)owner.clear();}
 static boolean runningFor(int s){return runningSession==s;}
 @Override public IBinder onBind(Intent i){return null;}
 @Override public int onStartCommand(Intent i,int flags,int id){
  MainActivity a=owner.get();
  if(i==null){stopSelf();return START_NOT_STICKY;}
  int requested=i.getIntExtra("session",-1);
  if(STOP.equals(i.getAction())){
   if(requested==session){if(a!=null&&a.epoch==session)a.stop("Παύση από ειδοποίηση");stopSelf();}
   return START_NOT_STICKY;
  }
  if(a==null||!a.serviceWork()||!a.backgroundRequested||a.epoch!=requested){stopSelf();return START_NOT_STICKY;}
  session=requested;instance=new WeakReference<>(this);lastNotice="";
  try{
   NotificationManager nm=getSystemService(NotificationManager.class);
   nm.createNotificationChannel(new NotificationChannel("loop_running","Ενεργός βρόχος",NotificationManager.IMPORTANCE_LOW));
   Notification n=notice("Παρακολούθηση συνομιλίας · πάτησε Παύση για διακοπή");
   if(Build.VERSION.SDK_INT>=34)startForeground(NOTICE,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);else startForeground(NOTICE,n);
   if(wake==null){wake=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"LoopChat:ActiveLoop");wake.setReferenceCounted(false);}
   leaseRenewedAt=-1;if(!ensureLease(a))return START_NOT_STICKY;
   runningSession=session;a.serviceOwnsTicker();leaseHandler.removeCallbacks(driver);leaseHandler.post(driver);leaseHandler.removeCallbacks(renewLease);leaseHandler.postDelayed(renewLease,10*60*1000L);
  }catch(Exception e){if(a.epoch==session)a.stop("Αδυναμία υπηρεσίας παρασκηνίου");stopSelf();}
  return START_NOT_STICKY;
 }
 @Override public void onTaskRemoved(Intent i){MainActivity a=owner.get();if(a!=null&&a.epoch==session)a.stop("Παύση: η εφαρμογή έκλεισε");stopSelf();super.onTaskRemoved(i);}
 @Override public void onDestroy(){if(instance.get()==this)instance.clear();leaseHandler.removeCallbacksAndMessages(null);if(runningSession==session)runningSession=-1;if(wake!=null&&wake.isHeld())wake.release();stopForeground(STOP_FOREGROUND_REMOVE);MainActivity a=owner.get();if(a!=null)a.serviceStopped(session);super.onDestroy();}
}
