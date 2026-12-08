package gr.loopchat.app;
import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.os.*;
import java.lang.ref.WeakReference;

public class LoopService extends Service {
 static WeakReference<LoopDriverPort> owner=new WeakReference<>(null);
 static int runningSession=-1;
 private static ServiceCoreDriver pendingCore;
 static void stageCore(ServiceCoreDriver core){if(core==null||pendingCore!=null||busyElsewhere(core))throw new IllegalStateException("Core already owned");pendingCore=core;attach(core);}
 static ServiceCoreDriver ownedCore(){LoopDriverPort current=currentDriver();return current instanceof ServiceCoreDriver?(ServiceCoreDriver)current:pendingCore;}
 static final String STOP="gr.loopchat.app.STOP";
 static final int NOTICE=101;
 final DriverLease lease=new DriverLease();final DriverTicket ticket=new DriverTicket();
 int session=-1; long leaseRenewedAt=-1; String lastNotice=""; static WeakReference<LoopService> instance=new WeakReference<>(null);
 static void kick(int session){LoopService s=instance.get();if(s!=null&&s.session==session){s.leaseHandler.removeCallbacks(s.driver);s.leaseHandler.post(s.driver);}}
 final Runnable driver=new Runnable(){public void run(){
  LoopDriverPort a=lease.owner();
  if(!lease.current(a,session)||!runningFor(session)){stopSelf();return;}
  if(!ensureLease(a))return;
  a.pulse();if(!lease.current(a,session)){stopSelf();return;}
  leaseHandler.removeCallbacks(this);
  if(lease.current(a,session)&&runningFor(session)){String message=a.notification();if(message!=null)updateNotice(message);leaseHandler.postDelayed(this,a.interval());}
 }};
 /** Transfer the existing live lease on the main thread. Never restart an FGS from background. */
 static boolean transfer(LoopDriverPort a,int oldEpoch,int newEpoch){
  LoopService s=instance.get();
  if(s==null||s.lease.owner()!=a||s.session!=oldEpoch||!runningFor(oldEpoch)||!s.lease.transfer(a,oldEpoch,newEpoch))return false;
  s.session=newEpoch;runningSession=newEpoch;s.lastNotice="";s.ticket.renew();
  s.updateNotice("Σειρά ΤΒ — συνέχεια με την ίδια υπηρεσία");
  s.leaseHandler.removeCallbacks(s.driver);s.leaseHandler.post(s.driver);return true;
 }
 static void health(int session,String message){LoopService s=instance.get();if(s!=null&&s.session==session)s.updateNotice(message);}
 void updateNotice(String message){String text=message.isEmpty()?"Παρακολούθηση συνομιλίας · πάτησε Παύση για διακοπή":message;if(text.equals(lastNotice))return;try{getSystemService(NotificationManager.class).notify(NOTICE,notice(text));lastNotice=text;}catch(Exception ignored){}}
 Notification notice(String message){
   Intent open=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP);
   PendingIntent show=PendingIntent.getActivity(this,session,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
   Intent stop=new Intent(this,LoopService.class).setAction(STOP).setData(android.net.Uri.parse("loopchat://stop/"+ticket.token())).putExtra("session",session).putExtra("ticket",ticket.token());
   PendingIntent halt=PendingIntent.getService(this,session,stop,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
   return new Notification.Builder(this,"loop_running").setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("LoopChat — ενεργός ΤΒ").setContentText(message).setStyle(new Notification.BigTextStyle().bigText(message)).setContentIntent(show).setOngoing(true).setOnlyAlertOnce(true).addAction(new Notification.Action.Builder(android.R.drawable.ic_media_pause,"Παύση",halt).build()).build();
 }

 PowerManager.WakeLock wake; Handler leaseHandler=new Handler(Looper.getMainLooper());
 boolean ensureLease(LoopDriverPort a){
  long now=SystemClock.elapsedRealtime();
  try{if(wake==null)throw new IllegalStateException("Missing wake lock");if(ViewHealth.leaseDue(wake.isHeld(),leaseRenewedAt,now)){wake.acquire(20*60*1000L);leaseRenewedAt=now;}return true;}
  catch(RuntimeException e){a.stop("Αδυναμία διατήρησης υπηρεσίας");stopSelf();return false;}
 }
 Runnable renewLease=new Runnable(){public void run(){LoopDriverPort a=lease.owner();if(!lease.current(a,session)){stopSelf();return;}if(ensureLease(a)){leaseHandler.removeCallbacks(this);leaseHandler.postDelayed(this,10*60*1000L);}}};
 static LoopDriverPort currentDriver(){
  LoopService service=instance.get();LoopDriverPort leased=service==null?null:service.lease.owner();
  return leased!=null&&leased.hasWork()?leased:pendingCore!=null&&pendingCore.hasWork()?pendingCore:owner.get();
 }
 static boolean busyElsewhere(LoopDriverPort candidate){
  LoopService service=instance.get();LoopDriverPort leased=service==null?null:service.lease.owner();
  return leased!=null&&leased!=candidate&&leased.hasWork()||pendingCore!=null&&pendingCore!=candidate&&pendingCore.hasWork();
 }
 static void attach(LoopDriverPort a){owner=new WeakReference<>(a);}
 static void detach(LoopDriverPort a){if(owner.get()==a)owner.clear();if(pendingCore==a)pendingCore=null;}
 static boolean runningFor(int s){return runningSession==s;}
 static boolean runningFor(LoopDriverPort driver,int s){LoopService service=instance.get();return service!=null&&runningSession==s&&service.lease.current(driver,s);}
 @Override public IBinder onBind(Intent i){return null;}
 @Override public int onStartCommand(Intent i,int flags,int id){
  LoopDriverPort a=pendingCore!=null&&pendingCore.hasWork()?pendingCore:owner.get();
  if(i==null){stopSelf();return START_NOT_STICKY;}
  int requested=i.getIntExtra("session",-1);
  if(STOP.equals(i.getAction())){
   if(requested==session&&ticket.matches(i.getStringExtra("ticket"))&&lease.current(lease.owner(),session)){lease.owner().stop("Παύση από ειδοποίηση");stopSelf();}
   return START_NOT_STICKY;
  }
  if(!DriverLease.eligible(a,requested)){if(lease.owner()==null)stopSelf();return START_NOT_STICKY;}
  if(lease.current(a,requested))return START_NOT_STICKY;
  if(lease.owner()!=null){return START_NOT_STICKY;} // An unrelated start cannot replace or stop a live lease.
  if(!lease.start(a,requested)){stopSelf();return START_NOT_STICKY;}
  if(pendingCore==a)pendingCore=null;
  session=requested;instance=new WeakReference<>(this);lastNotice="";ticket.renew();
  try{
   NotificationManager nm=getSystemService(NotificationManager.class);
   nm.createNotificationChannel(new NotificationChannel("loop_running","Ενεργός βρόχος",NotificationManager.IMPORTANCE_LOW));
   Notification n=notice("Παρακολούθηση συνομιλίας · πάτησε Παύση για διακοπή");
   if(Build.VERSION.SDK_INT>=34)startForeground(NOTICE,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);else startForeground(NOTICE,n);
   if(wake==null){wake=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"LoopChat:ActiveLoop");wake.setReferenceCounted(false);}
   leaseRenewedAt=-1;if(!ensureLease(a))return START_NOT_STICKY;
   runningSession=session;a.serviceOwnsTicker();leaseHandler.removeCallbacks(driver);leaseHandler.post(driver);leaseHandler.removeCallbacks(renewLease);leaseHandler.postDelayed(renewLease,10*60*1000L);
  }catch(Exception e){if(a.epoch()==session)a.stop("Αδυναμία υπηρεσίας παρασκηνίου");stopSelf();}
  return START_NOT_STICKY;
 }
 @Override public void onTrimMemory(int level){super.onTrimMemory(level);LoopDriverPort a=lease.owner();if(a instanceof ServiceCoreDriver&&a.hasWork()&&level!=android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN&&level>=android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)((ServiceCoreDriver)a).memoryPressure();}
 @Override public void onLowMemory(){super.onLowMemory();LoopDriverPort a=lease.owner();if(a instanceof ServiceCoreDriver&&a.hasWork())((ServiceCoreDriver)a).memoryPressure();}
 @Override public void onTaskRemoved(Intent i){LoopDriverPort a=lease.owner();if(lease.owns(a,session)&&a.epoch()==session)a.stop("Παύση: η εφαρμογή έκλεισε");stopSelf();super.onTaskRemoved(i);}
 @Override public void onDestroy(){LoopDriverPort a=lease.owner();boolean current=instance.get()==this;if(current){instance.clear();if(runningSession==session)runningSession=-1;}lease.clear();ticket.clear();leaseHandler.removeCallbacksAndMessages(null);if(wake!=null&&wake.isHeld())wake.release();stopForeground(STOP_FOREGROUND_REMOVE);if(a!=null)a.serviceStopped(session);super.onDestroy();}
}
