package gr.loopchat.app;
import android.app.*;
import android.content.*;
import android.os.*;
import android.provider.Settings;
import android.widget.Toast;

/** One-shot resource snapshot, advisory only. No wake lock, periodic work or service launch. */
final class LocalResourcePanel {
 private static final String PREF="local_resource_limits";
 static int normalizeLimit(int value){return value==32||value==64||value==128?value:32;}
 static int fileLimitMiB(Context c){try{return normalizeLimit(c.getSharedPreferences(PREF,Context.MODE_PRIVATE).getInt("file_mib",128));}catch(RuntimeException e){return 32;}}
 static long fileLimitBytes(Context c){return fileLimitMiB(c)*1048576L;}
 private static void chooseLimit(Activity a){
  String[] labels={"32 MiB","64 MiB","128 MiB"};int[] values={32,64,128};
  int current=fileLimitMiB(a),selected=current==32?0:current==64?1:2;
  new AlertDialog.Builder(a).setTitle("Όριο τοπικού ελέγχου αρχείου").setSingleChoiceItems(labels,selected,(d,i)->{
   if(!a.getSharedPreferences(PREF,Context.MODE_PRIVATE).edit().putInt("file_mib",values[i]).commit())Toast.makeText(a,"Δεν αποθηκεύτηκε το όριο",Toast.LENGTH_SHORT).show();
   d.dismiss();show(a);
  }).setNegativeButton("Κλείσιμο",null).show();
 }
 static String mib(long bytes){return bytes<0?"Άγνωστο":(bytes/1048576L)+" MiB";}
 static int battery(int level,int scale){return level<0||scale<=0||level>scale?-1:(int)(100L*level/scale);}
 static String thermal(int value){
  switch(value){case 0:return "Κανονική";case 1:return "Ελαφρά";case 2:return "Μέτρια";case 3:return "Υψηλή";case 4:return "Κρίσιμη";case 5:return "Έκτακτη";case 6:return "Τερματισμός";default:return "Άγνωστη";}
 }
 static String report(long ram,long total,boolean low,int charge,boolean charging,int heat,long storage,boolean saver){
  String advice=ResourcePolicy.pauseReason(ResourcePolicy.Profile.NORMAL,charge,charging,heat,low);
  return "Μνήμη διαθέσιμη: "+mib(ram)+" / "+mib(total)+"\nΠίεση μνήμης: "+(ram<0?"Άγνωστη":low?"Ναι":"Όχι")+"\nΜπαταρία: "+(charge<0?"Άγνωστη":charge+"%")+(charging?" · φόρτιση":"")+"\nΘερμική κατάσταση: "+thermal(heat)+"\nΔιαθέσιμος χώρος εφαρμογής: "+mib(storage)+"\nΕξοικονόμηση Android: "+(saver?"Ενεργή":"Ανενεργή")+"\n\n"+(advice.isEmpty()?"Δεν ανιχνεύθηκε προειδοποίηση στα διαθέσιμα στοιχεία.":advice)+"\nΣτιγμιότυπο — δεν ελέγχει άλλες εφαρμογές και δεν αλλάζει τις ρυθμίσεις τους.";
 }
 static String read(Context c){
  long avail=-1,total=-1,space=-1;boolean low=false,charging=false,saver=false;int charge=-1,heat=-1;
  try{ActivityManager m=(ActivityManager)c.getSystemService(Context.ACTIVITY_SERVICE);if(m!=null){ActivityManager.MemoryInfo info=new ActivityManager.MemoryInfo();m.getMemoryInfo(info);avail=info.availMem;total=info.totalMem;low=info.lowMemory;}}catch(RuntimeException ignored){}
  try{Intent b=c.registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));if(b!=null){charge=battery(b.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),b.getIntExtra(BatteryManager.EXTRA_SCALE,-1));int status=b.getIntExtra(BatteryManager.EXTRA_STATUS,-1);charging=status==BatteryManager.BATTERY_STATUS_CHARGING||status==BatteryManager.BATTERY_STATUS_FULL;}}catch(RuntimeException ignored){}
  try{PowerManager p=(PowerManager)c.getSystemService(Context.POWER_SERVICE);if(p!=null){saver=p.isPowerSaveMode();if(Build.VERSION.SDK_INT>=29)heat=p.getCurrentThermalStatus();}}catch(RuntimeException ignored){}
  try{space=new StatFs(c.getFilesDir().getAbsolutePath()).getAvailableBytes();}catch(RuntimeException ignored){}
  return report(avail,total,low,charge,charging,heat,space,saver);
 }
 static void show(Activity a){
  new AlertDialog.Builder(a).setTitle("Πόροι συσκευής").setMessage(read(a)+"\n\nΌριο επόμενου τοπικού ελέγχου: "+fileLimitMiB(a)+" MiB")
   .setNeutralButton("Ρυθμίσεις Android",(d,i)->{try{a.startActivity(new Intent(Settings.ACTION_SETTINGS));}catch(RuntimeException e){Toast.makeText(a,"Δεν άνοιξαν οι ρυθμίσεις",Toast.LENGTH_SHORT).show();}})
   .setPositiveButton("Όριο αρχείου",(d,i)->chooseLimit(a)).setNegativeButton("Κλείσιμο",null).show();
 }
}
