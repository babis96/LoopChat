package gr.loopchat.app;
import android.app.*;
import android.os.*;
import android.graphics.Color;
import android.content.*;
import android.net.Uri;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import org.json.*;
import java.io.*;

public class MainActivity extends Activity {
 ProgressBar pageProgress; ScrollView classicSettings; Button lastChatButton,projectButton; int displayedPageProgress=-1;
 String pendingProject="",pendingOldRoute="";boolean pendingNew=false,pendingHome=false,pendingRecovered=false;
 WebView web; LinearLayout rootView; int webIndex=0; final LoopCoreSession core=new LoopCoreSession(); final ConnectivityGate connectivity=core.connectivity; boolean destroying=false; TextView status; EditText command; Button limit; int maxSends=0; String lastMode="Καμία εκτέλεση"; int beforeMatches=0; CheckBox strict,background,autoRollover,attachProject,autoDeleteRetired; boolean cleanupRunning=false; long cleanupDeadline=0; String cleanupSource="",cleanupTarget=""; Button duration,powerProfile; ResourcePolicy.Profile resourceProfile=ResourcePolicy.Profile.NORMAL; int durationMinutes=0; long sessionDeadline=0;  CheckBox dynamicPrompt; boolean sessionDynamic=false; ProjectPolicy sessionPolicy=new ProjectPolicy(true,true,true,true); int rolloverCount=0; long rolloverDeadline=0; String rolloverOldRoute="",rolloverText="",rolloverNewRoute=""; int rolloverReadySamples=0; final ClassicBrowser.HandoffTarget handoffTarget=new ClassicBrowser.HandoffTarget(); String rolloverAckUser="",rolloverAckDocument=""; boolean backgroundRequested=false; long evaluatingSince=0,backgroundStartAt=-1,lastFollowAt=-1;
 SessionJournal journal; 
 boolean resumeIntent=false,supervisorStarting=false,supervisorProven=false,supervisorReading=false;String launchResumeId="";JSONObject launchObservation=null;long launchObservationAt=0,launchResumeAt=0,supervisorReadAt=0,supervisorLastFault=0;int supervisorSerial=0,supervisorFaults=0;
 static final int EVIDENCE_PICK=89; String evidenceProject="",evidenceLabel="",evidenceExpected=""; boolean evidenceBusy=false;
 Button start,pause,test; Handler h=new Handler(Looper.getMainLooper());
 String engine="",probe=""; boolean foreground=false; int epoch=0; final RuntimeState runtime=core.runtime; final ViewHealth viewHealth=core.viewHealth; final MemoryGate memoryGate=core.memoryGate; final NightRecovery nightRecovery=core.nightRecovery; CheckBox autoRecover; boolean recoveryLoading=false,recoveryPageFinished=false,recoveryViewRebuilt=false,lastObservedNoDraft=false; long recoveryStarted=-1,recoveryReadyAt=0,recoveryRetryAt=-1; int recoveryCount=0,recoveryLoadRetries=0,observedAttempt=-1; String observedDocument="",observedUser="",observedTurn="",observedRevision=""; long nativePulseAt=-1,rendererUnresponsiveAt=-1; int inspectSerial=0,inspectionRetries=0,staleObservations=0,invalidReads=0;long offlineAt=-1;long lastFullAt=-1,lastActivityAt=-1,lastFullReadMs=-1,lastLightReadMs=-1;int fullReadCount=0,lightReadCount=0;JSONObject activitySample=new JSONObject();
 boolean active(){return runtime.active();}
 boolean evaluating(){return runtime.evaluating();}
 int rolloverPhase(){return runtime.handoff();}
 void move(RuntimeState.Phase phase){runtime.move(phase);evaluatingSince=runtime.evaluating()?SystemClock.elapsedRealtime():0;} 
 static final String DYNAMIC_PROTOCOL="Ενεργοποίησε δυναμικό ΤΒ. Σε κάθε απάντηση, αν υπάρχει επόμενη εκτελέσιμη εργασία, στο τέλος γράψε σε ξεχωριστές απλές παραγράφους (κενή γραμμή ανάμεσά τους): TB_NEXT_PROMPT_BEGIN, το πλήρες συγκεκριμένο επόμενο prompt (στόχος, περιορισμοί, QA και οδηγία διατήρησης αυτού του πρωτοκόλλου), TB_NEXT_PROMPT_END και τελευταία γραμμή TB_CONTINUE. Χωρίς code fences ή κουμπί αντί του κειμένου. Αν ολοκληρώθηκε το έργο γράψε μόνο TB_COMPLETE ως τελικό σήμα . Αν μία εργασία εμποδίζεται, κατέγραψε το εμπόδιο και εκτέλεσε διαφορετική επιτρεπόμενη εργασία του ίδιου έργου (έρευνα, QA, τεκμηρίωση ή προετοιμασία), χωρίς παράκαμψη εγκρίσεων ή ορίων. Μην χρησιμοποιείς τρίτο τελικό σήμα. Αν το μόνο εμπόδιο είναι το μήκος της συνομιλίας αλλά υπάρχει ασφαλής επόμενη εργασία, χρησιμοποίησε TB_CONTINUE με πλήρες αυτοτελές prompt συνέχειας. Μην διευρύνεις την εξουσιοδότηση του χρήστη.";
 static final String DEFAULT="Συνέχισε με το τελευταίο εκκρεμές prompt του ΤΒ. Εκτέλεσέ το άμεσα, κάνε QA, συγκάλεσε ξανά την επιτροπή, δημιούργησε νέο prompt και ΕΚΤΕΛΕΣΕ ΚΑΙ ΑΥΤΟ στην ίδια απάντηση, σαν να το είχα υποβάλει εγώ.\n\nΣτόχευσε σε τουλάχιστον 5 πλήρεις εσωτερικούς κύκλους ανά απάντηση και συνέχισε πέρα από τους 5 όσο υπάρχουν διαθέσιμοι πόροι και εκτελέσιμη εργασία.\n\nΜην τερματίζεις απλώς επειδή ολοκληρώθηκε ένας κύκλος ή δημιουργήθηκε νέο prompt. Αν αποτύχει μια μέθοδος, δοκίμασε αμέσως την επόμενη. Στο τέλος ανέφερε τον πραγματικό αριθμό εκτελεσμένων prompts και τον συγκεκριμένο λόγο τερματισμού.\n\nΤελευταία γραμμή: TB_CONTINUE αν εκκρεμεί εκτελέσιμη εργασία, TB_COMPLETE μόνο αν ολοκληρώθηκε το έργο. Αν μία εργασία εμποδίζεται, συνέχισε με άλλη επιτρεπόμενη εργασία του ίδιου έργου χωρίς παράκαμψη εγκρίσεων ή ορίων.";
 int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
 String asset(String name)throws Exception{try(InputStream in=getAssets().open(name);ByteArrayOutputStream b=new ByteArrayOutputStream()){byte[] x=new byte[4096];int n;while((n=in.read(x))!=-1)b.write(x,0,n);return b.toString("UTF-8");}}
 void put(JSONObject j,String k,Object v){try{j.put(k,v);}catch(Exception e){throw new IllegalStateException(e);}}
 Button btn(String t,LinearLayout row,Runnable f){Button b=new Button(this);b.setText(t);WorkbenchUi.button(b,false);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(2),dp(2),dp(2),dp(2));row.addView(b,lp);b.setOnClickListener(v->f.run());return b;}
 LinearLayout row(){LinearLayout r=new LinearLayout(this);r.setOrientation(0);return r;}
 final DriverPulse driverPulse=core.pulse;
 final LoopDriverPort driverPort=new LoopDriverPort(){
  public int epoch(){return MainActivity.this.epoch;}
  public boolean requested(){return backgroundRequested;}
  public boolean hasWork(){return serviceWork();}
  public boolean active(){return MainActivity.this.active();}
  public boolean evaluating(){return MainActivity.this.evaluating();}
  public void tick(){driveTick();}
  public boolean pulse(){return driverPulse.run(this);}
  public void fault(){driverFault();}
  public void stop(String reason){MainActivity.this.stop(reason);}
  public void serviceStopped(int epoch){MainActivity.this.serviceStopped(epoch);}
  public void serviceOwnsTicker(){MainActivity.this.serviceOwnsTicker();}
  public long interval(){return driverInterval();}
  public String notification(){return DriverStatus.message(active(),batchActive(),recoveryLoading,core.state.optBoolean("recoveryGuard"),idleBlocksNetwork(),connectivity.offline(),memoryGate.waiting(),rendererUnresponsiveAt>=0,core.state.optInt("confirmed"),core.state.optInt("count"));
  }
 };
 boolean serviceWork(){return active()||(batchActive()&&batchBackground);}
 boolean backgroundAllowed(){return serviceWork()&&backgroundRequested&&LoopService.runningFor(driverPort,epoch);}
 boolean canRun(){return foreground||backgroundAllowed();}
 boolean backgroundStarting(){return serviceWork()&&backgroundRequested&&!backgroundAllowed()&&backgroundStartAt>=0&&SystemClock.elapsedRealtime()-backgroundStartAt<15000L;}
 boolean recoveryEnabled(){return active()&&canRun()&&autoRecover!=null&&autoRecover.isChecked();}
 void hideSubmittedKeyboard(){if(!foreground||web==null)return;try{((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(web.getWindowToken(),0);}catch(RuntimeException ignored){}}
 void serviceStopped(int session){
  if(serviceWork()&&backgroundRequested&&epoch==session){
   if(active()&&!batchActive()&&foreground&&!destroying){foregroundFallback("Η υπηρεσία παρασκηνίου τερματίστηκε — συνέχεια με ανοιχτή εφαρμογή");}
   else stop("Παύση: τερματίστηκε η υπηρεσία παρασκηνίου");
  }restartLocalTicker();
 }
 void foregroundFallback(String reason){
  backgroundRequested=false;backgroundStartAt=-1;resetReadTimers();getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);status.setText(reason);restartLocalTicker();
 }
 // Explicit authorization, never restored after process death.
 JSONArray batchPlan=null;int batchIndex=0,batchGeneration=0;boolean batchLoading=false,batchBackground=false,batchInitial=false;String initialTaskText="";
 boolean batchActive(){return batchPlan!=null;}
 JSONObject batchEntry(){return batchActive()?batchPlan.optJSONObject(batchIndex):null;}
 void cancelBatch(){batchPlan=null;batchIndex=0;batchLoading=false;batchBackground=false;batchInitial=false;batchGeneration++;}
 void stop(String why){stop(why,false);}
 void stop(String why,boolean keepBatch){if(!destroying||isFinishing())disarmLaunchResume();resumeIntent=false;if(cleanupRunning&&web!=null&&!destroying)try{eval("cleanupAbort();return JSON.stringify({ok:true});",ignored->{});}catch(RuntimeException ignored){}boolean retainService=keepBatch&&batchBackground&&backgroundAllowed();int oldEpoch=epoch;if(!keepBatch)cancelBatch();core.receiptCommand="";initialTaskText="";resetActivityLane();if(web!=null&&!destroying)try{web.evaluateJavascript("window.__loopchatActivity?.dispose?.();window.__loopchatActivity=null;",null);}catch(RuntimeException ignored){}inspectSerial++;inspectionRetries=0;invalidReads=0;offlineAt=-1;staleObservations=0;recoveryLoading=false;recoveryPageFinished=false;recoveryRetryAt=-1;recoveryLoadRetries=0;lastObservedNoDraft=false;observedAttempt=-1;observedDocument="";observedUser="";observedTurn="";observedRevision="";nativePulseAt=-1;rendererUnresponsiveAt=-1;nightRecovery.reset();viewHealth.reset();memoryGate.reset();sessionDeadline=0;connectivity.reset();if(active()&&!core.sessionId.isEmpty()&&!core.journalFault){put(core.state,"running",false);String phase=core.state.optString("phase");if(!"COMPLETED".equals(phase)&&!"NEEDS_USER".equals(phase)&&!"STOPPED".equals(phase))put(core.state,"phase","PAUSED");persist("STOP: "+why,false,true);}boolean hadBackground=backgroundRequested; backgroundRequested=retainService;backgroundStartAt=-1;lastFollowAt=-1;runtime.reset();rolloverText="";rolloverNewRoute="";rolloverReadySamples=0;epoch++;evaluatingSince=0;if(retainService){if(!LoopService.transfer(driverPort,oldEpoch,epoch)){cancelBatch();backgroundRequested=false;stopService(new Intent(this,LoopService.class));keepBatch=false;why="Η υπηρεσία σειράς χάθηκε — ασφαλής παύση";}}else if(hadBackground)stopService(new Intent(this,LoopService.class));if(background!=null)background.setEnabled(true);if(autoRecover!=null)autoRecover.setEnabled(true);if(autoRollover!=null)autoRollover.setEnabled(true);if(autoDeleteRetired!=null)autoDeleteRetired.setEnabled(true);cleanupRunning=false;if(attachProject!=null)attachProject.setEnabled(true);if(dynamicPrompt!=null)dynamicPrompt.setEnabled(true);if(duration!=null)duration.setEnabled(true);if(powerProfile!=null)powerProfile.setEnabled(true);if(strict!=null)strict.setEnabled(true);if(limit!=null)limit.setEnabled(true);if(command!=null)command.setEnabled(true);getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);if(status!=null)status.setText(why);if(start!=null)start.setEnabled(true);if(pause!=null)pause.setEnabled(keepBatch);if(test!=null)test.setEnabled(!keepBatch);if(start!=null&&keepBatch)start.setEnabled(false);if(keepBatch)lockBatchControls();restartLocalTicker();}
 boolean chat(){try{Uri u=Uri.parse(web.getUrl());return "https".equals(u.getScheme())&&"chatgpt.com".equals(u.getHost());}catch(Exception e){return false;}}
 boolean conversation(){return !ClassicBrowser.conversationRoute(web==null?null:web.getUrl()).isEmpty();}
 boolean allowed(String url){try{Uri u=Uri.parse(url);String host=u.getHost();return "https".equals(u.getScheme())&&host!=null&&(host.equals("chatgpt.com")||host.equals("auth.openai.com")||host.equals("auth0.openai.com")||host.equals("accounts.google.com")||host.equals("login.microsoftonline.com")||host.equals("appleid.apple.com")||host.equals("openai.com"));}catch(Exception e){return false;}}
 @Override public void onCreate(Bundle b){super.onCreate(b);LoopService.attach(driverPort);journal=new SessionJournal(this);
  try{engine=asset("engine.js");probe=asset("probe.js");}catch(Exception e){throw new RuntimeException(e);}
  LinearLayout root=new LinearLayout(this);rootView=root;root.setOrientation(1);root.setBackgroundColor(WorkbenchUi.SURFACE);
  root.setPadding(0,0,0,0);
  LinearLayout nav=row();
  nav.setPadding(dp(6),dp(4),dp(6),0);
  projectButton=btn("Έργα",nav,this::showWorkbenchProjects);
  ((LinearLayout.LayoutParams)projectButton.getLayoutParams()).weight=2f;
  projectButton.setMaxLines(1);projectButton.setEllipsize(android.text.TextUtils.TruncateAt.END);
  lastChatButton=btn("Τελ. chat",nav,this::reopenLastChat);lastChatButton.setContentDescription("Τελευταία συνομιλία");
  Button menu=btn("Μενού ⋯",nav,this::showBrowserMenu);menu.setContentDescription("Μενού browser");
  root.addView(nav);
  pageProgress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
  pageProgress.setMax(100);pageProgress.setContentDescription("Φόρτωση ιστοσελίδας");
  pageProgress.setVisibility(View.INVISIBLE);root.addView(pageProgress,new LinearLayout.LayoutParams(-1,dp(3)));
  webIndex=root.getChildCount();createWeb();refreshLastChatButton();
  LinearLayout panel=new LinearLayout(this);panel.setOrientation(1);panel.setPadding(dp(8),dp(4),dp(8),dp(6));root.addView(panel);
  status=new TextView(this);WorkbenchUi.status(status);status.setText("Συνδέσου και άνοιξε συνομιλία");panel.addView(status);
  status.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Κατάσταση εργασίας").setMessage(status.getText()).setPositiveButton("Κλείσιμο",null).show());
  refreshProjectButton();
  LinearLayout controls=new LinearLayout(this);controls.setOrientation(1);
  LinearLayout options=row();strict=new CheckBox(this);strict.setText("Μόνο σήματα ΤΒ");WorkbenchUi.check(strict);strict.setChecked(true);options.addView(strict,new LinearLayout.LayoutParams(0,-2,1));
  limit=new Button(this);limit.setAllCaps(false);WorkbenchUi.button(limit,false);limit.setText("Απεριόριστα");limit.setContentDescription("Μέγιστες αποστολές");
  limit.setOnClickListener(v->{if(active()||evaluating())return;final String[] choices={"Απεριόριστα","1","3","5","10","20","50","100"};new AlertDialog.Builder(this).setTitle("Μέγιστες αποστολές").setItems(choices,(d,i)->{maxSends=i==0?0:Integer.parseInt(choices[i]);limit.setText(maxSends==0?"Απεριόριστα":"Όριο: "+maxSends);}).show();});
  options.addView(limit,new LinearLayout.LayoutParams(dp(140),-2));controls.addView(options);
  background=new CheckBox(this);background.setText("Συνέχεια με σβηστή οθόνη");WorkbenchUi.check(background);background.setChecked(getPreferences(MODE_PRIVATE).getBoolean("background_optin",true));background.setOnCheckedChangeListener((button,checked)->getPreferences(MODE_PRIVATE).edit().putBoolean("background_optin",checked).apply());controls.addView(background);
  autoRecover=new CheckBox(this);autoRecover.setText("Αυτόματη ανάκτηση προβολής και συνεδρίας");WorkbenchUi.check(autoRecover);autoRecover.setChecked(getPreferences(MODE_PRIVATE).getBoolean("night_recovery_optin",true));autoRecover.setOnCheckedChangeListener((button,v)->getPreferences(MODE_PRIVATE).edit().putBoolean("night_recovery_optin",v).apply());controls.addView(autoRecover);
  autoRollover=new CheckBox(this);autoRollover.setText("Νέο chat σε όριο μήκους ή 2 λεπτά αδράνειας");WorkbenchUi.check(autoRollover);autoRollover.setChecked(getPreferences(MODE_PRIVATE).getBoolean("auto_rollover_optin",true));autoRollover.setOnCheckedChangeListener((button,v)->getPreferences(MODE_PRIVATE).edit().putBoolean("auto_rollover_optin",v).apply());controls.addView(autoRollover);
  autoDeleteRetired=new CheckBox(this);autoDeleteRetired.setText("Διαγραφή παλιού chat μετά από επιβεβαιωμένη συνέχεια");WorkbenchUi.check(autoDeleteRetired);autoDeleteRetired.setChecked(getPreferences(MODE_PRIVATE).getBoolean("retired_cleanup_optin",false));autoDeleteRetired.setOnCheckedChangeListener((button,v)->getPreferences(MODE_PRIVATE).edit().putBoolean("retired_cleanup_optin",v).apply());controls.addView(autoDeleteRetired);
  dynamicPrompt=new CheckBox(this);dynamicPrompt.setText("Δυναμικός ΤΒ — επόμενο prompt από την απάντηση");WorkbenchUi.check(dynamicPrompt);dynamicPrompt.setChecked(getPreferences(MODE_PRIVATE).getBoolean("dynamic_prompt_v1",false));dynamicPrompt.setOnCheckedChangeListener((button,v)->getPreferences(MODE_PRIVATE).edit().putBoolean("dynamic_prompt_v1",v).apply());controls.addView(dynamicPrompt);
  LinearLayout protocol=row();btn("Αντιγραφή πρωτοκόλλου δυναμικού ΤΒ",protocol,()->copy(DYNAMIC_PROTOCOL));controls.addView(protocol);
  attachProject=new CheckBox(this);attachProject.setText("Προσθήκη επιλεγμένου project στην εντολή");WorkbenchUi.check(attachProject);attachProject.setChecked(getPreferences(MODE_PRIVATE).getBoolean("attach_project",false));attachProject.setOnCheckedChangeListener((button,v)->getPreferences(MODE_PRIVATE).edit().putBoolean("attach_project",v).apply());controls.addView(attachProject);
  durationMinutes=getPreferences(MODE_PRIVATE).getInt("duration_minutes",0);
  LinearLayout timing=row();duration=btn(durationLabel(),timing,()->chooseDuration());controls.addView(timing);
  resourceProfile=ResourcePolicy.parse(getPreferences(MODE_PRIVATE).getString("resource_profile","NORMAL"));
  LinearLayout power=row();powerProfile=btn(resourceLabel(),power,()->chooseResourceProfile());btn("Κατάσταση συσκευής",power,()->showDeviceStatus());controls.addView(power);
  LinearLayout androidPower=row();btn("Ρυθμίσεις μπαταρίας Android",androidPower,()->{try{startActivity(new Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));}catch(Exception e){status.setText("Άνοιξε τις ρυθμίσεις μπαταρίας του Android");}});controls.addView(androidPower);
  command=new EditText(this);command.setText(getPreferences(MODE_PRIVATE).getString("loop_command_v2",DEFAULT));command.setTextColor(WorkbenchUi.TEXT);command.setTextSize(13);command.setMaxLines(2);command.setVisibility(View.GONE);controls.addView(command);
  LinearLayout buttons=row();start=btn("Έναρξη",buttons,()->begin());WorkbenchUi.button(start,true);
  pause=btn("Παύση",buttons,()->stop("Χειροκίνητη παύση"));
  Button handoff=btn("Νέο chat",buttons,()->reviewChatContinuation());handoff.setContentDescription("Συνέχεια σε νέο chat");
  panel.addView(buttons);pause.setEnabled(false);
  LinearLayout advancedActions=row();test=btn("Δοκιμή 1",advancedActions,()->manual());btn("Τερματισμός",advancedActions,()->finishSession());
  LinearLayout settings=row();btn("Ρύθμιση εντολής",settings,()->editCommand());btn("Αντιγραφή εντολής",settings,()->{try{copy(activeCommand());}catch(Exception e){status.setText("Το πλαίσιο έργου είναι υπερβολικά μεγάλο");}});controls.addView(settings);
  LinearLayout tools=row();btn("Ιστορικό",tools,()->showHistory());btn("Ανάκτηση",tools,()->openSaved());btn("Έργο",tools,()->editProject());controls.addView(tools);
  ScrollView settingsScroll=new ScrollView(this);classicSettings=settingsScroll;settingsScroll.setFillViewport(false);settingsScroll.addView(controls,new ScrollView.LayoutParams(-1,-2));
  panel.addView(settingsScroll,new LinearLayout.LayoutParams(-1,dp(ClassicBrowser.optionsHeight(getResources().getConfiguration().screenHeightDp))));settingsScroll.setVisibility(View.GONE);
  LinearLayout destinations=row();destinations.setPadding(0,dp(2),0,0);
  btn("Ιστορικό",destinations,()->{settingsScroll.setVisibility(View.GONE);showActivityCenter();}).setContentDescription("Δραστηριότητα και ιστορικό");
  btn("Ρυθμίσεις",destinations,()->settingsScroll.setVisibility(settingsScroll.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE));
  panel.addView(destinations);
  setContentView(root);restorePendingProject();JSONObject savedOnLaunch=journal.load();String reopen=b==null?"":SessionJournal.reopenRoute(savedOnLaunch,b.getString("loop_session_id",""),b.getString("loop_session_route",""));
  String initial="https://chatgpt.com"+(reopen.isEmpty()?"/":reopen);
  try{String linked=projectDestination(ProjectNotes.current(this));if(!linked.isEmpty())initial=linked;}catch(RuntimeException ignored){}
  if(!pendingProject.isEmpty()){String last=ClassicBrowser.reopenUrl(getPreferences(MODE_PRIVATE).getString("classic_last_route",""));initial=last.isEmpty()?"https://chatgpt.com/":last;}
  web.loadUrl(initial);JSONObject launch=journal.latestForProject(ProjectNotes.current(this));
  if(!pendingProject.isEmpty())status.setText("Εκκρεμεί σύνδεση · "+pendingProject+" — επιβεβαίωσε ή ακύρωσε");
  else if(SessionSupervisor.authorized(launch,ProjectNotes.current(this),System.currentTimeMillis())&&autoRecover.isChecked()){launchResumeId=launch.optString("id");launchResumeAt=SystemClock.elapsedRealtime();pause.setEnabled(true);status.setText("Αυτόματη ανάκτηση — έλεγχος αποθηκευμένης συνεδρίας");}
  else if(launch.optJSONObject("state")!=null)status.setText(SessionJournal.ambiguous(launch)?"Υπάρχει αμφίβολη προηγούμενη ενέργεια — έλεγξε την Ανάκτηση":"Υπάρχει αποθηκευμένη συνεδρία — πάτησε Έναρξη");
  h.postDelayed(ticker,1500);h.postDelayed(supervisorTicker,2500);
 }
 String configuredCommand(){return ProjectNotes.commandFor(this,command.getText().toString().trim(),attachProject.isChecked());}
 String activeCommand(){return active()&&!core.sessionCommand.isEmpty()?core.sessionCommand:configuredCommand();}
 String durationLabel(){return durationMinutes==0?"Διάρκεια: χωρίς όριο":"Παύση: "+durationMinutes+"′";}
 void chooseDuration(){if(active()||evaluating()||batchActive())return;final int[] values={0,15,30,60,120,240,480,720};String[] labels={"Χωρίς όριο","15 λεπτά","30 λεπτά","1 ώρα","2 ώρες","4 ώρες","8 ώρες","12 ώρες"};new AlertDialog.Builder(this).setTitle("Μέγιστη διάρκεια ανά ενεργοποίηση").setItems(labels,(d,i)->{durationMinutes=values[i];duration.setText(durationLabel());getPreferences(MODE_PRIVATE).edit().putInt("duration_minutes",durationMinutes).apply();}).setNegativeButton("Άκυρο",null).show();}
 void showReport(){JSONObject saved=journal.load();JSONObject st=active()?core.state:saved.optJSONObject("state");if(st==null)st=new JSONObject();JSONObject project=ProjectNotes.load(this,ProjectNotes.current(this));int done=project.optInt("done"),total=project.optInt("total");EvidenceStore.Summary evidence=EvidenceStore.summary(this,ProjectNotes.current(this));String r="Έργο συνεδρίας: "+st.optString("project",ProjectNotes.current(this))+"\nΚατάσταση: "+st.optString("phase","IDLE")+"\nΠροσπάθειες: "+st.optInt("count")+"\nΠαρατηρημένες παραλαβές: "+st.optInt("confirmed")+"\nΟλοκληρωμένες απαντήσεις που παρατηρήθηκαν: "+st.optInt("observedCompleted")+"\nΊδιες διαδοχικές απαντήσεις: "+st.optInt("identicalReplies")+"\nΜεταβάσεις: "+(active()?rolloverCount:saved.optInt("rollovers"))+"\n\nΕπιλεγμένο έργο: "+ProjectNotes.current(this)+"\nΔηλωμένα ορόσημα: "+done+"/"+total+(total>0?" ("+(100L*done/total)+"%)":"")+"\nΔιακριτά παραδοτέα με συμφωνία hash: "+evidence.matched+"/"+evidence.unique+"\nΑποκλίσεις hash: "+evidence.failed+"\nΕργασίες ουράς διαθέσιμες: "+ProjectQueue.dueLabel(this,System.currentTimeMillis())+"\n\nΥγεία συνεδρίας (καταγεγραμμένα συμβάντα):\n"+RuntimeHealth.summary(st)+"\n\nΟι μετρήσεις συνομιλίας δεν πιστοποιούν ανεξάρτητα πραγματική πρόοδο. Τα ορόσημα δηλώνονται από τον χρήστη και οι έλεγχοι hash πιστοποιούν μόνο ταυτότητα αρχείου.";new AlertDialog.Builder(this).setTitle("Αναφορά LoopChat").setMessage(r).setPositiveButton("Αντιγραφή",(d,w)->copy(r)).setNegativeButton("Κλείσιμο",null).show();}
 String resourceLabel(){return resourceProfile==ResourcePolicy.Profile.ECONOMY?"Ενέργεια: οικονομία":resourceProfile==ResourcePolicy.Profile.LONG_SESSION?"Ενέργεια: διάρκεια":"Ενέργεια: κανονική";}
 void chooseResourceProfile(){if(active()||evaluating()||batchActive())return;String[] labels={"Κανονική (παύση στο 10%)","Οικονομία (παύση στο 20%)","Μακρά συνεδρία (παύση στο 15%)"};new AlertDialog.Builder(this).setTitle("Προφίλ πόρων").setItems(labels,(d,i)->{resourceProfile=ResourcePolicy.Profile.values()[i];powerProfile.setText(resourceLabel());getPreferences(MODE_PRIVATE).edit().putString("resource_profile",resourceProfile.name()).apply();}).setNegativeButton("Άκυρο",null).show();}
 static final class DeviceSnapshot {int battery=-1,thermal=-1;boolean charging=false,lowMemory=false;long availableMb=-1;}
 DeviceSnapshot deviceSnapshot(){DeviceSnapshot out=new DeviceSnapshot();try{BatteryManager bm=getSystemService(BatteryManager.class);if(bm!=null){out.battery=bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);out.charging=bm.isCharging();}PowerManager pm=getSystemService(PowerManager.class);if(Build.VERSION.SDK_INT>=29&&pm!=null)out.thermal=pm.getCurrentThermalStatus();ActivityManager am=getSystemService(ActivityManager.class);if(am!=null){ActivityManager.MemoryInfo info=new ActivityManager.MemoryInfo();am.getMemoryInfo(info);out.lowMemory=info.lowMemory;out.availableMb=info.availMem/1048576L;}}catch(Exception ignored){}return out;}
 boolean resourceGate(){return monitorResources();}
 boolean monitorResources(){
  DeviceSnapshot d=deviceSnapshot();
  String reason=ResourcePolicy.pauseReason(resourceProfile,d.battery,d.charging,d.thermal,false);
  if(!reason.isEmpty()){stop(reason);return false;}
  boolean wasPressure=memoryGate.waiting();memoryGate.observe(d.lowMemory,SystemClock.elapsedRealtime());if(active()&&!wasPressure&&memoryGate.waiting())RuntimeHealth.record(core.state,RuntimeHealth.Event.MEMORY_PRESSURE);
  return true;
 }
 void showDeviceStatus(){DeviceSnapshot d=deviceSnapshot();String r=resourceLabel()+"\nΜπαταρία: "+(d.battery>=0?d.battery+"%":"άγνωστη")+"\nΦόρτιση: "+(d.charging?"ναι":"όχι")+"\nΘερμική κατάσταση Android: "+(d.thermal>=0?String.valueOf(d.thermal):"άγνωστη")+"\nΔιαθέσιμη RAM συστήματος: "+(d.availableMb>=0?d.availableMb+" MB":"άγνωστη")+"\nΧαμηλή μνήμη: "+(d.lowMemory?"ναι":"όχι")+"\n\nΗ λειτουργία με σβηστή οθόνη εξαρτάται από τους περιορισμούς Android.";new AlertDialog.Builder(this).setTitle("Πόροι συσκευής").setMessage(r).setPositiveButton("Αντιγραφή",(a,w)->copy(r)).setNegativeButton("Κλείσιμο",null).show();}
 void showEvidence(){String report=EvidenceStore.report(this,ProjectNotes.current(this));new AlertDialog.Builder(this).setTitle("Αποδεικτικά ταυτότητας αρχείων").setMessage(report).setPositiveButton("Αντιγραφή",(d,w)->copy(report)).setNegativeButton("Κλείσιμο",null).show();}
 void pickEvidence(){if(active()||evaluating()||evidenceBusy){status.setText("Πάτησε Παύση και περίμενε τυχόν έλεγχο αρχείου");return;}
  LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(dp(16),dp(8),dp(16),dp(8));
  EditText label=new EditText(this);label.setHint("Όνομα οροσήμου / αρχείου");box.addView(label);
  EditText expected=new EditText(this);expected.setHint("Αναμενόμενο SHA-256 (64 χαρακτήρες)");expected.setSingleLine(true);box.addView(expected);
  TextView info=new TextView(this);info.setText("Το αρχείο επιλέγεται από εσένα και ελέγχεται τοπικά έως 128 MB. Δεν αποστέλλεται σε υπηρεσία. Χρησιμοποίησε hash από ανεξάρτητη αξιόπιστη πηγή.");box.addView(info);
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Έλεγχος αρχείου — "+ProjectNotes.current(this)).setView(box).setPositiveButton("Επιλογή αρχείου",null).setNegativeButton("Άκυρο",null).create();
  dialog.setOnShowListener(v->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{String l=label.getText().toString().trim(),x=expected.getText().toString().trim();if(l.isEmpty()||l.length()>200){label.setError("1–200 χαρακτήρες");return;}if(!EvidenceStore.validExpected(x)){expected.setError("64 δεκαεξαδικοί χαρακτήρες");return;}evidenceProject=ProjectNotes.current(this);evidenceLabel=l;evidenceExpected=x;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);try{startActivityForResult(i,EVIDENCE_PICK);dialog.dismiss();}catch(Exception e){status.setText("Δεν υπάρχει επιλογέας αρχείων");}}));dialog.show();
 }
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request!=EVIDENCE_PICK)return;
  String project=evidenceProject,label=evidenceLabel,expected=evidenceExpected;evidenceProject="";evidenceLabel="";evidenceExpected="";
  if(result!=RESULT_OK||data==null||data.getData()==null)return;
  if(project.isEmpty()||!EvidenceStore.validExpected(expected)){status.setText("Ο έλεγχος αρχείου δεν ανακτήθηκε — επίλεξε ξανά");return;}
  final Uri uri=data.getData();final Context app=getApplicationContext();evidenceBusy=true;status.setText("Τοπικός έλεγχος SHA-256…");
  new Thread(()->{try(InputStream in=app.getContentResolver().openInputStream(uri)){EvidenceStore.Result hash=EvidenceStore.hash(in,EvidenceStore.MAX_BYTES);JSONObject record=EvidenceStore.record(project,label,expected,hash);if(!EvidenceStore.add(app,record))throw new IOException("Storage failure");runOnUiThread(()->{evidenceBusy=false;if(!destroying)status.setText(record.optBoolean("match")?"SHA-256 συμφωνεί — αποθηκεύτηκε":"SHA-256 διαφέρει — αποθηκεύτηκε");});}catch(Exception e){runOnUiThread(()->{evidenceBusy=false;if(!destroying)status.setText("Ο έλεγχος απέτυχε (πρόσβαση, μέγεθος ή αποθήκευση)");});}},"loopchat-evidence").start();
 }
 void refreshPage(){
  if(batchActive()){stop("Σειρά ΤΒ: παύση πριν από ανανέωση");return;}
  if(!active()&&!evaluating()){if(web!=null)web.reload();else recreate();return;}
  if(evaluating()&&runtime.phase()!=RuntimeState.Phase.INSPECT){status.setText("Εκκρεμεί ενέργεια — πάτησε Παύση και έλεγξε την παραλαβή πριν από ανανέωση");return;}
  new AlertDialog.Builder(this).setTitle("Ανανέωση με διατήρηση συνεδρίας").setMessage("Αν η απάντηση έχει κολλήσει, η ανανέωση μπορεί να επαναφέρει την προβολή. Αν όμως παράγεται ακόμη, ενδέχεται να διακόψει την προβολή της. Ο βρόχος θα παύσει, θα διατηρηθούν οι μετρητές και δεν θα γίνει νέα αποστολή. Μετά τον έλεγχο πάτησε Έναρξη → Συνέχεια.").setPositiveButton("Παύση και ανανέωση",(d,w)->{if(evaluating()&&runtime.phase()!=RuntimeState.Phase.INSPECT){status.setText("Εκκρεμεί ενέργεια — δεν έγινε ανανέωση");return;}stop("Συνεδρία αποθηκεύτηκε — έλεγξε την απάντηση μετά την ανανέωση");if(web!=null)web.reload();else recreate();}).setNegativeButton("Άκυρο",null).show();
 }
 void refreshHealth(){
  if(!active())return;
  long now=SystemClock.elapsedRealtime();
  String notice=ViewHealth.notice("GENERATING".equals(core.state.optString("phase")),core.state.optLong("busySince"),now);
  if(runtime.phase()==RuntimeState.Phase.INSPECT&&ViewHealth.age(evaluatingSince,now)>=ViewHealth.INSPECTION_RETRY_MS)notice="Το WebView καθυστερεί να απαντήσει — έλεγχος ανάκαμψης.";
  if(!notice.isEmpty()&&ViewHealth.recentActivitySample(core.state.optLong("lastVisualActivity",-1),now))notice="Η προβολή κινείται, αλλά δεν επιβεβαιώθηκε νέο περιεχόμενο — παρακολούθηση.";
  if(!notice.isEmpty()&&!evaluating())status.setText(notice+" • "+core.state.optInt("confirmed")+"/"+core.state.optInt("count")+" παραλαβές/προσπάθειες"+("GENERATING".equals(core.state.optString("phase"))&&core.state.optInt("confirmed")<core.state.optInt("count")?" · απάντηση σε εξέλιξη":""));
  if(rendererUnresponsiveAt>=0)notice="Ο Android renderer δεν αποκρίνεται — ασφαλής παρακολούθηση";
  if(memoryGate.waiting())notice=notice.isEmpty()?"Πίεση RAM — μειωμένη συχνότητα ελέγχων, η συνεδρία συνεχίζεται":notice+" · Πίεση RAM";
  if(backgroundAllowed())LoopService.health(epoch,notice);
 }
 void recoverReadOnlyInspection(){
  if(inspectionRetries<2&&ViewHealth.retryReadOnly(canRun(),active()&&runtime.phase()==RuntimeState.Phase.INSPECT,evaluatingSince,SystemClock.elapsedRealtime())){
   inspectionRetries++;RuntimeHealth.record(core.state,RuntimeHealth.Event.READ_RETRY);inspectSerial++;move(RuntimeState.Phase.MONITOR);put(core.state,"stableSince",0);status.setText("Επανέλεγχος προβολής — χωρίς επανάληψη αποστολής");
  }
 }
 boolean exactSessionUrl(String url){
  return !core.sessionRoute.isEmpty()&&core.sessionRoute.equals(ClassicBrowser.conversationRoute(url));
 }
 boolean safeNightRecovery(boolean sameRoute){
  if(!recoveryEnabled()||observedDocument.isEmpty()||core.state.optBoolean("recoveryGuard")||observedAttempt!=core.state.optInt("count"))return false;
  if(core.state.optInt("count")==0)return NightRecovery.initial(true,sameRoute,lastObservedNoDraft,rolloverPhase(),0,core.state.optInt("confirmed"),core.state.optBoolean("pending")||core.state.optBoolean("waitingNew"),core.state.optString("operationStage"),observedUser,observedTurn,observedRevision,core.state.optBoolean("sawBusy"));
  if(core.state.optString("sentRevision").isEmpty())return false;
  boolean acknowledged=NightRecovery.safe(true,sameRoute,lastObservedNoDraft,core.state.optBoolean("pending"),rolloverPhase(),core.state.optInt("count"),core.state.optInt("confirmed"),core.state.optInt("lastConfirmedAttempt"))&&core.state.optBoolean("waitingNew");
  boolean uncertain=NightRecovery.readOnlyUncertain(true,sameRoute,lastObservedNoDraft,rolloverPhase(),core.state.optInt("count"),core.state.optInt("confirmed"),core.state.optBoolean("pending")||core.state.optBoolean("waitingNew"),core.state.optString("operationStage"));
  return acknowledged||uncertain;
 }
 boolean rendererLossRecoveryAllowed(){
  if(!active()||!recoveryEnabled()||!sessionDynamic||!autoRollover.isChecked()||!sessionPolicy.rollover(true)||cleanupRunning||rolloverPhase()!=0||batchActive()||core.state.has("queueId")||!dynamicHandoffAllowed())return false;
  return runtime.phase()==RuntimeState.Phase.MONITOR||runtime.phase()==RuntimeState.Phase.INSPECT||runtime.phase()==RuntimeState.Phase.AUTO_CLICK||runtime.phase()==RuntimeState.Phase.AUTO_FILL;
 }
 boolean rendererProjectRecoveryAllowed(){
  if(!active()||!recoveryEnabled()||!sessionDynamic||!autoRollover.isChecked()||!sessionPolicy.rollover(true)||cleanupRunning||rolloverPhase()!=0||batchActive()||core.state.has("queueId")||core.state.optBoolean("recoveryGuard")||!dynamicHandoffAllowed())return false;
  return runtime.phase()==RuntimeState.Phase.MONITOR||runtime.phase()==RuntimeState.Phase.INSPECT||runtime.phase()==RuntimeState.Phase.AUTO_CLICK||runtime.phase()==RuntimeState.Phase.AUTO_FILL;
 }
 boolean prepareRecovery(String event){
  final boolean repeated=core.state.optBoolean("recoveryGuard")&&core.state.optBoolean("projectRendererRecovery")&&"NIGHT_PROJECT_RENDERER_LOST".equals(event);
  resetActivityLane();
  inspectSerial++;if(runtime.phase()==RuntimeState.Phase.INSPECT||runtime.phase()==RuntimeState.Phase.AUTO_CLICK)move(RuntimeState.Phase.MONITOR);
  if(runtime.phase()==RuntimeState.Phase.AUTO_FILL&&"NIGHT_PROJECT_RENDERER_LOST".equals(event)){runtime.reset();move(RuntimeState.Phase.MONITOR);}
  if(runtime.phase()!=RuntimeState.Phase.MONITOR)return false;
  recoveryLoading=true;recoveryPageFinished=false;recoveryViewRebuilt=false;recoveryRetryAt=-1;recoveryLoadRetries=0;recoveryStarted=SystemClock.elapsedRealtime();recoveryReadyAt=0;lastObservedNoDraft=false;recoveryCount++;RuntimeHealth.record(core.state,RuntimeHealth.Event.RECOVERY);
  put(core.state,"recoveryGuard",true);put(core.state,"projectRendererRecovery",sessionDynamic&&dynamicHandoffAllowed());put(core.state,"recoveryAt",0);if(!repeated||!observedDocument.isEmpty())put(core.state,"recoveryDocument",observedDocument);if(!repeated){put(core.state,"initialRecovery",core.state.optInt("count")==0);put(core.state,"recoveryUser",observedUser);put(core.state,"recoveryTurn",observedTurn);put(core.state,"recoveryRevision",observedRevision);put(core.state,"recoverySawBusy",core.state.optBoolean("sawBusy"));}put(core.state,"stableSince",0);put(core.state,"unknownSince",0);put(core.state,"staleSince",0);put(core.state,"busySince",0);
  return requireJournal(event);
 }
 boolean maybeRecoverStale(){
  long now=SystemClock.elapsedRealtime();
  if(recoveryLoading||evaluating()||viewHealth.inspectionAge(now)<0||viewHealth.inspectionAge(now)>30000||!safeNightRecovery(web!=null&&exactSessionUrl(web.getUrl()))||!networkAvailable())return false;
  String phase=core.state.optString("phase");
  if("GENERATING".equals(phase)&&(lastFullAt<0||now-lastFullAt>10000L||(activitySample.optBoolean("valid")&&!ViewHealth.recentActivitySample(lastActivityAt,now))))return false;
  long stalled="GENERATING".equals(phase)?core.state.optLong("busySince"):"ACK_PENDING".equals(phase)?core.state.optLong("sentAt"):"WAITING_NEW".equals(phase)?core.state.optLong("staleSince"):0;
  if(!nightRecovery.reload(core.state.optInt("count"),ViewHealth.age(stalled,now),now))return false;
  if(!prepareRecovery("NIGHT_RELOAD"))return true;
  status.setText("Ανάκτηση ίδιας συνομιλίας — χωρίς νέα αποστολή");web.reload();return true;
 }
 boolean maybeRecoverHung(){
  long now=SystemClock.elapsedRealtime();
  if(recoveryLoading||runtime.phase()!=RuntimeState.Phase.INSPECT||web==null||!networkAvailable()||!safeNightRecovery(exactSessionUrl(web.getUrl())))return false;
  if(!nightRecovery.hungReload(core.state.optInt("count"),inspectionRetries,viewHealth.inspectionAge(now),ViewHealth.age(evaluatingSince,now),now))return false;
  if(!prepareRecovery("NIGHT_HUNG_INSPECTION"))return true;
  status.setText("Ανάκτηση μη αποκρινόμενης προβολής — χωρίς επανάληψη αποστολής");web.reload();return true;
 }
 void recoverTimedOutRead(){
  long now=SystemClock.elapsedRealtime();
  if(web==null||!networkAvailable()||!(safeNightRecovery(exactSessionUrl(web.getUrl()))||(rendererProjectRecoveryAllowed()&&exactSessionUrl(web.getUrl())))||!nightRecovery.reload(core.state.optInt("count"),NightRecovery.STALE_MS,now)){
   stop("Η προβολή δεν επιβεβαιώθηκε — ασφαλής παύση χωρίς επανάληψη αποστολής");return;
  }
  if(!prepareRecovery("NIGHT_TIMEOUT_RELOAD"))return;
  status.setText("Ανάκτηση προβολής μετά από αναμονή — χωρίς νέα αποστολή");web.reload();
 }
 boolean recoveryGate(){
  if(!recoveryLoading)return true;
  long now=SystemClock.elapsedRealtime();
  if(NightRecovery.loadTimedOut(recoveryStarted,now)){
   if(!recoveryViewRebuilt&&core.state.optBoolean("recoveryGuard")&&recoveryEnabled()&&networkAvailable()&&nightRecovery.recreate(now)&&!ClassicBrowser.reopenUrl(ClassicBrowser.conversationRoute("https://chatgpt.com"+core.sessionRoute)).isEmpty()){
    recoveryViewRebuilt=true;recoveryStarted=now;recoveryPageFinished=false;recoveryRetryAt=-1;recoveryLoadRetries=0;
    if(!requireJournal("RECOVERY_REBUILD_VIEW"))return false;
    try{WebView old=web;web=null;if(old!=null){ViewGroup parent=(ViewGroup)old.getParent();if(parent!=null)parent.removeView(old);old.stopLoading();old.destroy();}createWeb();web.loadUrl("https://chatgpt.com"+core.sessionRoute);status.setText("Ανάκτηση: νέα προβολή της ίδιας συνομιλίας — χωρίς αποστολή");}catch(RuntimeException e){stop("Αδυναμία επαναδημιουργίας προβολής");}return false;
   }
   stop("Η ανάκτηση σελίδας δεν επιβεβαιώθηκε — χωρίς νέα αποστολή");return false;
  }
  if(recoveryRetryAt>=0){if(now<recoveryRetryAt)return false;recoveryRetryAt=-1;recoveryPageFinished=false;if(web==null){stop("Απουσία WebView στην ανάκτηση");return false;}web.loadUrl("https://chatgpt.com"+core.sessionRoute);return false;}
  if(!recoveryPageFinished||now<recoveryReadyAt)return false;
  if(web==null||!exactSessionUrl(web.getUrl())){stop("Αλλαγή διεύθυνσης στην ανάκτηση");return false;}
  recoveryLoading=false;inspectionRetries=0;put(core.state,"stableSince",0);return requireJournal("NIGHT_PAGE_READY");
 }
 void updatePageProgress(int value){
  if(pageProgress==null)return;int n=ClassicBrowser.progress(value);if(n==displayedPageProgress)return;
  displayedPageProgress=n;pageProgress.setProgress(n);
  int visibility=ClassicBrowser.loading(n)?View.VISIBLE:View.INVISIBLE;
  if(pageProgress.getVisibility()!=visibility)pageProgress.setVisibility(visibility);
 }
 void showActivityCenter(){
  String[] labels={"Ιστορικό συνεδρίας","Ανάκτηση συνεδρίας","Διαγνωστικά","Κατάσταση συσκευής","Τερματισμός συνεδρίας"};
  new AlertDialog.Builder(this).setTitle("Δραστηριότητα · "+ProjectNotes.current(this)).setItems(labels,(d,i)->{
   switch(i){case 0:showHistory();break;case 1:openSaved();break;case 2:diagnostic();break;case 3:showDeviceStatus();break;case 4:finishSession();break;}
  }).setNegativeButton("Κλείσιμο",null).show();
 }
 void showBrowserMenu(){
  String[] labels={"Αρχική σελίδα","Προηγούμενη σελίδα","Επαναφορά προβολής (RAM)","Πόροι συσκευής","Διαγνωστικά","Ξέχασε τελευταία διεύθυνση","Ανανέωση"};
  new AlertDialog.Builder(this).setTitle("Browser").setItems(labels,(d,i)->{
   switch(i){
    case 0:stop("Παύση");if(web!=null)web.loadUrl("https://chatgpt.com/");break;
    case 1:if(web!=null&&web.canGoBack()){stop("Παύση");web.goBack();}else status.setText("Δεν υπάρχει προηγούμενη σελίδα");break;
    case 2:confirmManualViewReset();break;
    case 3:showDeviceStatus();break;
    case 4:diagnostic();break;
    case 6:refreshPage();break;
    case 5:new AlertDialog.Builder(this).setTitle("Ξέχνα την τελευταία διεύθυνση;")
      .setMessage("Διαγράφεται μόνο η τοπική συντόμευση. Δεν επηρεάζονται οι συνομιλίες, ο λογαριασμός ή το ιστορικό συνεδρίας.")
      .setNegativeButton("Άκυρο",null).setPositiveButton("Διαγραφή",(x,y)->{getPreferences(MODE_PRIVATE).edit().remove("classic_last_route").apply();refreshLastChatButton();}).show();break;
   }
  }).setNegativeButton("Κλείσιμο",null).show();
 }
 void confirmManualViewReset(){
  if(!ClassicBrowser.manualResetAllowed(active(),evaluating(),foreground,destroying,web!=null)){status.setText("Πάτησε Παύση πριν από επαναφορά προβολής");return;}
  final WebView expected=web;
  final String current=expected.getUrl();
  new AlertDialog.Builder(this).setTitle("Επαναφορά browser")
   .setMessage("Θα κλείσει και θα ξαναδημιουργηθεί μόνο η προβολή της ιστοσελίδας. Ο λογαριασμός, τα cookies και τα αποθηκευμένα έργα διατηρούνται. Μπορεί να χαθεί μη απεσταλμένο κείμενο, το τοπικό ιστορικό πλοήγησης ή η θέση κύλισης. Δεν θα σταλεί μήνυμα ούτε θα ξεκινήσει βρόχος.")
   .setNegativeButton("Άκυρο",null).setPositiveButton("Επαναφορά",(d,i)->{
    if(web!=expected||!java.util.Objects.equals(current,web.getUrl())||!ClassicBrowser.manualResetAllowed(active(),evaluating(),foreground,destroying,true)){status.setText("Η προβολή άλλαξε — δοκίμασε ξανά");return;}
    String destination=ClassicBrowser.resetDestination(current);
    web=null;
    ViewGroup parent=(ViewGroup)expected.getParent();if(parent!=null)parent.removeView(expected);
    expected.stopLoading();expected.destroy();
    displayedPageProgress=-1;updatePageProgress(0);createWeb();
    status.setText("Η προβολή επαναδημιουργήθηκε — έλεγξε τη συνομιλία");
    web.loadUrl(destination);
   }).show();
 }
 boolean projectsIdle(){return foreground&&!destroying&&web!=null&&!active()&&!evaluating()&&!batchActive();}
 void refreshProjectButton(){
  if(projectButton!=null){projectButton.setText(pendingProject.isEmpty()?ProjectNotes.current(this)+" ▾":(pendingRecovered?"Ανάκτηση έργου":"Σύνδεση έργου"));projectButton.setContentDescription(pendingProject.isEmpty()?"Έργα: "+ProjectNotes.current(this):"Εκκρεμεί σύνδεση: "+pendingProject);}
 }
 boolean savePendingProject(String name,String oldRoute,boolean fresh){
  if(!getPreferences(MODE_PRIVATE).edit().putString("classic_pending_project",name).putString("classic_pending_old",oldRoute).putBoolean("classic_pending_new",fresh).commit()){status.setText("Αποτυχία αποθήκευσης εκκρεμότητας");return false;}
  pendingProject=name;pendingOldRoute=oldRoute;pendingNew=fresh;pendingHome=false;pendingRecovered=false;refreshProjectButton();return true;
 }
 void restorePendingProject(){
  android.content.SharedPreferences prefs=getPreferences(MODE_PRIVATE);String name=prefs.getString("classic_pending_project","");
  if(name.isEmpty())return;pendingProject=name;pendingOldRoute=prefs.getString("classic_pending_old","");pendingNew=prefs.getBoolean("classic_pending_new",false);pendingHome=false;pendingRecovered=true;refreshProjectButton();
 }
 boolean clearPendingProject(){if(!getPreferences(MODE_PRIVATE).edit().remove("classic_pending_project").remove("classic_pending_old").remove("classic_pending_new").commit()){status.setText("Η εκκρεμότητα δεν διαγράφηκε — δοκίμασε ξανά");return false;}pendingProject="";pendingOldRoute="";pendingNew=false;pendingHome=false;pendingRecovered=false;refreshProjectButton();return true;}
 void showWorkbenchProjects(){
  if(!projectsIdle()){status.setText("Πάτησε Παύση πριν αλλάξεις έργο");return;}
  if(!pendingProject.isEmpty()){confirmCurrentProjectLink();return;}
  final java.util.List<String> names=ProjectNotes.names(this);
  final java.util.Map<String,java.util.List<String>> registry;
  try{registry=ProjectNotes.links(this);}catch(RuntimeException e){status.setText("Δεν διαβάζονται οι σύνδεσμοι έργων");return;}
  final String current=ProjectNotes.current(this);
  ScrollView scroll=new ScrollView(this);LinearLayout content=new LinearLayout(this);content.setOrientation(1);content.setPadding(dp(16),dp(8),dp(16),dp(8));scroll.addView(content);
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Τα έργα μου").setView(scroll).setPositiveButton("Κλείσιμο",null).create();
  // Current project first; existing registry remains the sole source of truth.
  java.util.ArrayList<String> ordered=new java.util.ArrayList<>(names);
  if(ordered.remove(current))ordered.add(0,current);
  int shown=0;for(String name:ordered){
   if(shown++>=30){TextView more=new TextView(this);more.setText("Για όλα τα υπόλοιπα έργα άνοιξε την Κλασική λίστα.");more.setTextColor(WorkbenchUi.MUTED);content.addView(more);break;}
   java.util.List<String> history=registry.getOrDefault(name,java.util.Collections.emptyList());String route=ProjectLinks.active(history);
   TextView heading=new TextView(this);heading.setText(name+(name.equals(current)?" · ενεργό":""));heading.setTextSize(17);heading.setTextColor(WorkbenchUi.TEXT);heading.setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD);heading.setPadding(dp(4),dp(12),dp(4),dp(2));content.addView(heading);
   TextView detail=new TextView(this);detail.setTextColor(WorkbenchUi.MUTED);detail.setTextSize(13);String summary=route.isEmpty()?"Χωρίς συνδεδεμένο chat":history.size()+" chat · "+ProjectLinks.shortRoute(route);
   if(!route.isEmpty()){
    JSONObject snapshot=journal.loadForRoute(route),st=snapshot.optJSONObject("state");
    if(st!=null&&name.equals(st.optString("project")))summary+="\nΠαραλαβές: "+st.optInt("confirmed")+"/"+st.optInt("count")+(SessionJournal.ambiguous(snapshot)?" · Απαιτείται έλεγχος":"");
   }
   String next=ProjectNotes.load(this,name).optString("next").trim();
   if(!next.isEmpty())summary+="\nΕπόμενη εργασία: "+(next.length()>180?next.substring(0,180)+"…":next);
   detail.setText(summary);detail.setPadding(dp(4),0,dp(4),dp(6));content.addView(detail);
   LinearLayout actions=row();btn("Άνοιγμα",actions,()->{dialog.dismiss();if(projectsIdle())openClassicProject(name);});
   btn("Σύνδεσμοι",actions,()->{dialog.dismiss();if(projectsIdle())showProjectLinks(name);});
   content.addView(actions);
  }
  LinearLayout add=row();btn("+ Νέο έργο",add,()->{dialog.dismiss();if(projectsIdle())newClassicProject();});btn("Κλασική λίστα",add,()->{dialog.dismiss();showClassicProjects();});content.addView(add);
  dialog.show();
 }
 void showClassicProjects(){
  if(!projectsIdle()){status.setText("Πάτησε Παύση πριν αλλάξεις έργο");return;}
  if(!pendingProject.isEmpty()){confirmCurrentProjectLink();return;}
  java.util.List<String> names=ProjectNotes.names(this);
  java.util.ArrayList<String> labels=new java.util.ArrayList<>();labels.add("+ Προσθήκη έργου");
  try{
   java.util.Map<String,java.util.List<String>> registry=ProjectNotes.links(this);
   for(String name:names){int count=registry.getOrDefault(name,java.util.Collections.emptyList()).size();labels.add((name.equals(ProjectNotes.current(this))?"✓ ":"")+name+(count==0?" · χωρίς συνομιλία":" · "+count+" chat"));}
  }catch(RuntimeException e){status.setText("Δεν διαβάζονται οι σύνδεσμοι έργων");return;}
  new AlertDialog.Builder(this).setTitle("Έργα · "+ProjectNotes.current(this)).setItems(labels.toArray(new String[0]),(dialog,i)->{
   if(!projectsIdle())return;if(i==0){newClassicProject();return;}openClassicProject(names.get(i-1));
  }).setNeutralButton("Σύνδεσμοι",(dialog,i)->showProjectLinks(ProjectNotes.current(this))).setNegativeButton("Κλείσιμο",null).show();
 }
 void newClassicProject(){
  EditText field=new EditText(this);field.setSingleLine(true);field.setHint("Όνομα έργου");field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(100)});
  AlertDialog d=new AlertDialog.Builder(this).setTitle("Προσθήκη έργου").setView(field).setNegativeButton("Άκυρο",null).setPositiveButton("Συνέχεια",null).create();
  d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x->{
   String name=field.getText().toString().trim();if(!projectsIdle()||!ProjectLinks.validName(name)||ProjectNotes.names(this).contains(name)){field.setError("Δώσε νέο όνομα έργου");return;}
   d.dismiss();chooseProjectLink(name,true);
  }));d.show();
 }
 void chooseProjectLink(String name,boolean create){
  new AlertDialog.Builder(this).setTitle(name).setItems(new String[]{"Υπάρχουσα συνομιλία","Νέα συνομιλία","Επικόλληση ιδιωτικού συνδέσμου"},(d,i)->{
   if(!projectsIdle())return;
   if(i==2){pasteProjectLink(name,create);return;}
   if(create&&!ProjectNotes.createClassic(this,name)){status.setText("Δεν δημιουργήθηκε το έργο");return;}
   if(!savePendingProject(name,ClassicBrowser.conversationRoute(web.getUrl()),i==1))return;
   if(pendingNew){status.setText("Ξεκίνα νέα συνομιλία και στείλε το πρώτο μήνυμα εσύ.");web.loadUrl("https://chatgpt.com/");}
   else{status.setText("Επίλεξε τη συνομιλία στον browser και πάτησε Σύνδεση έργου");confirmCurrentProjectLink();}
  }).setNegativeButton("Άκυρο",null).show();
 }
 void pasteProjectLink(String name,boolean create){
  EditText input=new EditText(this);input.setSingleLine(true);input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);input.setHint("https://chatgpt.com/c/…");input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(2048)});
  AlertDialog d=new AlertDialog.Builder(this).setTitle("Ιδιωτικός σύνδεσμος · "+name).setView(input).setNegativeButton("Άκυρο",null).setPositiveButton("Αποθήκευση",null).create();
  d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{
   if(!projectsIdle())return;String route=ClassicBrowser.conversationRoute(input.getText().toString().trim());if(route.isEmpty()){input.setError("Χρειάζεται ιδιωτικό chatgpt.com/c/…");return;}
   try{String url=ClassicBrowser.reopenUrl(route);ProjectLinks.link(ProjectNotes.links(this),name,url);
    if(!(create?ProjectNotes.createLinkedClassic(this,name,url):ProjectNotes.linkClassic(this,name,url))){input.setError("Αποτυχία αποθήκευσης — έλεγξε τα Έργα");return;}
    status.setText("Αποθηκεύτηκε: "+name);d.dismiss();web.loadUrl(url);
   }catch(RuntimeException e){input.setError(e.getMessage()==null?"Αποτυχία αποθήκευσης":e.getMessage());}
  }));d.show();
 }
 boolean projectRouteAllowed(){
  try{String route=ClassicBrowser.conversationRoute(web==null?null:web.getUrl());java.util.Map<String,java.util.List<String>> registry=ProjectNotes.links(this);String owner=ProjectLinks.owner(registry,route);if(!ProjectLinks.allowedForProject(registry,ProjectNotes.current(this),route)){status.setText("Η συνομιλία ανήκει στο "+owner+" — επίλεξε το σωστό έργο");return false;}return true;}
  catch(RuntimeException e){status.setText("Δεν διαβάζεται το μητρώο έργων — δεν έγινε αποστολή");return false;}
 }
 /** User-initiated queue preparation: opens an owned conversation and copies a task. Never starts a loop. */
 void prepareQueuedTask(String name,String task){
  if(!projectsIdle()||!pendingProject.isEmpty()||evidenceBusy){status.setText("Πάτησε Παύση και ολοκλήρωσε την εκκρεμή σύνδεση");return;}
  try{
   String url=ProjectNotes.linkedUrl(this,name);
   String route=ClassicBrowser.conversationRoute(url);
   if(route.isEmpty()||!name.equals(ProjectLinks.owner(ProjectNotes.links(this),route))){status.setText("Σύνδεσε πρώτα συνομιλία με το έργο");return;}
   if(!ProjectNotes.selectClassic(this,name)){status.setText("Δεν επιλέχθηκε το έργο");return;}
   refreshProjectButton();
   if(!ClassicBrowser.sameConversation(url,web.getUrl()))web.loadUrl(url);
   copy(task);status.setText("Έργο "+name+" — η εργασία αντιγράφηκε. Έλεγξε το chat και στείλε εσύ την αρχική εντολή.");
  }catch(RuntimeException e){status.setText("Δεν προετοιμάστηκε η εργασία — καμία αυτόματη αποστολή");}
 }
 // Queue work starts only from the user's already submitted initial task in its owned chat.
 boolean queuedReady(JSONObject item,String route){
  if((!projectsIdle()&&!(batchActive()&&batchLoading&&canRun()&&!destroying&&!active()&&!evaluating()&&web!=null))||!pendingProject.isEmpty()||evidenceBusy||!dynamicPrompt.isChecked()||!conversation()||!route.equals(ClassicBrowser.pageRoute(web.getUrl())))return false;
  try{
   if(!item.optString("project").equals(ProjectNotes.current(this))||!item.optString("project").equals(ProjectLinks.owner(ProjectNotes.links(this),route))||!ProjectNotes.policy(this).startBlock(background.isChecked()).isEmpty())return false;
   JSONObject current=ProjectQueue.find(ProjectQueue.load(this),item.optString("id"));
   if(!ProjectQueue.eligible(current,System.currentTimeMillis())||!ProjectQueue.sameTask(current,item))return false;
   JSONObject last=journal.loadForRoute(route),st=last.optJSONObject("state");
   return !SessionJournal.ambiguous(last)&&(st==null||terminalSession(last));
  }catch(RuntimeException e){return false;}
 }
 boolean queueObservation(JSONObject p,String route){
  return p.optBoolean("ok")&&p.optBoolean("documentReady")&&route.equals(p.optString("route"))&&p.optBoolean("complete")&&p.optBoolean("editor")&&p.optBoolean("latestUserMatches")&&p.optBoolean("validNextPrompt")&&"TB_CONTINUE".equals(p.optString("marker"))&&!p.optBoolean("busy")&&!p.optBoolean("draft")&&!p.optBoolean("error")&&!p.optBoolean("alertUnconfirmed")&&(!p.optBoolean("hidden")||(batchActive()&&batchBackground&&backgroundAllowed()))&&!p.optBoolean("conversationFull")&&!p.optString("turn").isEmpty()&&!p.optString("turn").startsWith("mounted:")&&!p.optString("revision").isEmpty()&&!p.optString("documentStamp").isEmpty();
 }
 boolean initialQueueObservation(JSONObject p,String route){
  return batchActive()&&batchInitial&&p.optBoolean("ok")&&p.optBoolean("documentReady")&&route.equals(p.optString("route"))&&p.optBoolean("complete")&&p.optBoolean("editor")&&!p.optBoolean("busy")&&!p.optBoolean("draft")&&!p.optBoolean("error")&&!p.optBoolean("alertUnconfirmed")&&!p.optBoolean("conversationFull")&&(!p.optBoolean("hidden")||backgroundAllowed())&&"TB_COMPLETE".equals(p.optString("marker"))&&p.optInt("commandMatches",-1)==0&&!p.optBoolean("latestUserMatches")&&!p.optString("user").isEmpty()&&!p.optString("user").startsWith("mounted:")&&!p.optString("turn").isEmpty()&&!p.optString("turn").startsWith("mounted:")&&!p.optString("revision").isEmpty()&&!p.optString("documentStamp").isEmpty();
 }
 void inspectQueue(JSONObject item,ValueCallback<JSONObject> cb){
  eval("var snap=inspect("+JSONObject.quote(item.optString("task"))+",false);var p=snap.p;p.validNextPrompt=!!snap.nextPrompt();return JSON.stringify(p);",raw->{try{cb.onReceiveValue(parse(raw));}catch(Exception e){status.setText("Αδυναμία ελέγχου εργασίας");}});
 }
 void startQueuedReview(String id){if(batchActive())return;
  try{
   JSONObject item=ProjectQueue.find(ProjectQueue.load(this),id);String route=web==null?"":ClassicBrowser.conversationRoute(web.getUrl());
   if(item==null||!queuedReady(item,route)){status.setText("Άνοιξε το σωστό έργο, ενεργοποίησε δυναμικό ΤΒ και έλεγξε την προηγούμενη συνεδρία");return;}
   if(background.isChecked()&&Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},42);status.setText("Επίτρεψε ειδοποιήσεις και επανάλαβε τη σύνδεση");return;}
   inspectQueue(item,first->{
    if(!queuedReady(item,route)||!queueObservation(first,route)){status.setText("Στείλε πρώτα αυτούσια την εργασία και περίμενε έγκυρη απάντηση δυναμικού ΤΒ");return;}
    new AlertDialog.Builder(this).setTitle("Σύνδεση εργασίας · "+item.optString("project")).setMessage(item.optString("task")+"\n\nΝα συνεχιστεί η συγκεκριμένη απάντηση με δυναμικό ΤΒ; Η εργασία δεσμεύεται σε μία συνεδρία. Το TB_COMPLETE δεν πιστοποιεί την πραγματική ολοκλήρωση του έργου.")
     .setPositiveButton("Έναρξη ΤΒ",(d,w)->{
      if(!queuedReady(item,route))return;
      inspectQueue(item,second->{
       if(!queuedReady(item,route)||!queueObservation(second,route)||!SessionJournal.sameDynamicReview(first,second)){status.setText("Η απάντηση άλλαξε — καμία αποστολή");return;}
       String session=SessionJournal.newId();
       try{
        if(!ProjectQueue.claim(this,item,route,session)){status.setText("Η εργασία δεν δεσμεύτηκε");return;}
        startSession(null,item,second,session);
       }catch(RuntimeException e){status.setText("Η σύνδεση χρειάζεται έλεγχο — καμία επανάληψη");}
      });
     }).setNegativeButton("Άκυρο",null).show();
   });
  }catch(RuntimeException e){status.setText("Η ουρά δεν είναι διαθέσιμη");}
 }
 void reviewBatch(){
  if(!projectsIdle()||!pendingProject.isEmpty()||evidenceBusy||!dynamicPrompt.isChecked()){
   status.setText("Για διαδοχικό ΤΒ: παύση και δυναμικός ΤΒ ενεργός");return;
  }
  try{
   JSONArray queue=ProjectQueue.load(this);JSONArray plan=ProjectQueue.batchPlan(queue,ProjectNotes.links(this),System.currentTimeMillis());
   if(plan.length()==0){status.setText("Δεν υπάρχουν διαθέσιμες συνδεδεμένες εργασίες");return;}
   final boolean bg=background.isChecked();
   if(bg&&Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},42);status.setText("Επίτρεψε ειδοποιήσεις και ξεκίνα ξανά τη σειρά");return;}
   StringBuilder names=new StringBuilder();for(int i=0;i<plan.length();i++){JSONObject e=plan.optJSONObject(i);JSONObject item=ProjectQueue.find(queue,e.optString("id"));names.append(i+1).append(". ").append(e.optString("project")).append("\n").append(item.optString("task")).append("\n\n");if(!ProjectPolicy.read(ProjectNotes.load(this,e.optString("project"))).startBlock(bg).isEmpty()){status.setText("Η πολιτική έργου δεν επιτρέπει τη σειρά: "+e.optString("project"));return;}}
   final LinearLayout approval=new LinearLayout(this);approval.setOrientation(LinearLayout.VERTICAL);approval.setPadding(dp(16),dp(8),dp(16),dp(8));
   ScrollView tasksScroll=new ScrollView(this);TextView tasksText=new TextView(this);tasksText.setText(names.toString());tasksScroll.addView(tasksText);approval.addView(tasksScroll,new LinearLayout.LayoutParams(-1,dp(180)));
   final CheckBox initial=new CheckBox(this);initial.setText("Εγκρίνω την αυτόματη αρχική υποβολή των παραπάνω ακριβών εργασιών σε ολοκληρωμένα chat (TB_COMPLETE).");initial.setChecked(false);approval.addView(initial);
   new AlertDialog.Builder(this).setTitle("Διαδοχικός ΤΒ · "+plan.length()+" έργα").setView(approval)
    .setMessage("Ένα WebView, μία συνεδρία κάθε φορά. Αν δεν εγκρίνεις αρχική υποβολή, στείλε πρώτα την ακριβή εργασία σε κάθε chat. Με έγκριση, επιτρέπεται μία νέα αρχική υποβολή μόνο σε ήδη ολοκληρωμένη συνομιλία χωρίς αναγνωρισμένη προηγούμενη ίδια εργασία. Οι εργασίες πρέπει να ζητούν το πρωτόκολλο δυναμικού ΤΒ. Η εκτέλεση προχωρά μόνο μετά από TB_COMPLETE και επιβεβαιωμένες παραλαβές. Σταματά σε αμφιβολία ή αλλαγή έργου. Με ενεργό παρασκήνιο διατηρεί μία υπηρεσία και μπορεί να συνεχίσει με σβηστή οθόνη. Χωρίς παρασκήνιο παύει όταν κρύβεται. Δεν πιστοποιεί την πραγματική ολοκλήρωση εργασίας.")
    .setPositiveButton("Έναρξη σειράς",(d,w)->{
     if(!projectsIdle()||!dynamicPrompt.isChecked()||background.isChecked()!=bg||!pendingProject.isEmpty()||evidenceBusy)return;
     // Do not navigate away from an unverified draft or a generating response.
     final int token=epoch;final String current=web.getUrl();
     eval("return JSON.stringify(inspect().p);",raw->{try{
      if(token!=epoch||!projectsIdle()||!current.equals(web.getUrl())||!dynamicPrompt.isChecked()||background.isChecked()!=bg)return;
      JSONObject p=parse(raw);
      if(!p.optBoolean("ok")||!p.optBoolean("editor")||p.optBoolean("draft")||p.optBoolean("busy")||p.optBoolean("error")||p.optBoolean("alertUnconfirmed")||!p.optBoolean("complete")){status.setText("Έλεγξε πρώτα την τρέχουσα απάντηση και το προσχέδιο");return;}
      beginBatchPlan(plan,bg,initial.isChecked());
     }catch(Exception e){stop("Αδυναμία έναρξης σειράς");}});
    }).setNegativeButton("Άκυρο",null).show();
  }catch(RuntimeException e){status.setText("Δεν διαβάζεται η ουρά ή οι σύνδεσμοι έργων");}
 }
 void lockBatchControls(){
  background.setEnabled(false);autoRecover.setEnabled(false);autoRollover.setEnabled(false);autoDeleteRetired.setEnabled(false);attachProject.setEnabled(false);dynamicPrompt.setEnabled(false);duration.setEnabled(false);powerProfile.setEnabled(false);strict.setEnabled(false);limit.setEnabled(false);command.setEnabled(false);start.setEnabled(false);test.setEnabled(false);pause.setEnabled(true);
 }
 void beginBatchPlan(JSONArray plan,boolean bg){beginBatchPlan(plan,bg,false);}
 void beginBatchPlan(JSONArray plan,boolean bg,boolean initial){
  if(!projectsIdle()||plan==null||plan.length()==0||plan.length()>10||bg!=background.isChecked())return;
  batchPlan=plan;batchIndex=0;batchGeneration++;batchBackground=bg;batchInitial=initial;lockBatchControls();
  if(!bg){loadBatchEntry();return;}
  backgroundRequested=true;backgroundStartAt=SystemClock.elapsedRealtime();epoch++;
  final int token=batchGeneration;
  try{startForegroundService(new Intent(this,LoopService.class).putExtra("session",epoch));}
  catch(RuntimeException e){stop("Δεν ξεκίνησε η υπηρεσία σειράς");return;}
  waitBatchService(token,backgroundStartAt+15000);
 }
 void waitBatchService(int token,long deadline){
  if(token!=batchGeneration||!batchActive())return;
  if(backgroundAllowed()){loadBatchEntry();return;}
  if(SystemClock.elapsedRealtime()>=deadline){stop("Η υπηρεσία σειράς δεν ενεργοποιήθηκε");return;}
  h.postDelayed(()->waitBatchService(token,deadline),250);
 }
 boolean batchReady(int token,JSONObject entry){
  if(token!=batchGeneration||!batchActive()||entry!=batchEntry()||!canRun()||destroying||active()||evaluating()||web==null||!dynamicPrompt.isChecked()||background.isChecked()!=batchBackground||(batchBackground&&!backgroundAllowed())||evidenceBusy||!pendingProject.isEmpty())return false;
  try{
   JSONObject task=ProjectQueue.find(ProjectQueue.load(this),entry.optString("id"));
   String project=entry.optString("project"),route=entry.optString("route");
   return ProjectQueue.batchMatches(entry,task,System.currentTimeMillis())&&route.equals(ClassicBrowser.conversationRoute(ProjectNotes.linkedUrl(this,project)))&&project.equals(ProjectLinks.owner(ProjectNotes.links(this),route))&&ProjectPolicy.read(ProjectNotes.load(this,project)).startBlock(batchBackground).isEmpty();
  }catch(RuntimeException e){return false;}
 }
 void loadBatchEntry(){
  JSONObject entry=batchEntry();final int token=batchGeneration;
  if(entry==null){stop("Η σειρά ΤΒ ολοκληρώθηκε — έλεγξε τα αποτελέσματα στην ουρά");return;}
  if(!batchReady(token,entry)){stop("Η επόμενη εργασία άλλαξε — ασφαλής παύση σειράς");return;}
  if(!monitorResources())return;if(!networkAvailable()){stop("Χωρίς δίκτυο στη μετάβαση — ασφαλής παύση σειράς");return;}
  String route=entry.optString("route"),project=entry.optString("project");
  if(!ProjectNotes.selectClassic(this,project)){stop("Δεν επιλέχθηκε το επόμενο έργο");return;}
  batchLoading=true;refreshProjectButton();start.setEnabled(false);test.setEnabled(false);pause.setEnabled(true);
  status.setText("Σειρά "+(batchIndex+1)+"/"+batchPlan.length()+" · "+project+" — έλεγχος απάντησης");
  if(!route.equals(ClassicBrowser.conversationRoute(web.getUrl())))web.loadUrl(ClassicBrowser.reopenUrl(route));
  final long deadline=SystemClock.elapsedRealtime()+90000;
  h.postDelayed(()->{if(token==batchGeneration&&batchLoading&&entry==batchEntry())stop("Λήξη χρόνου μετάβασης — ασφαλής παύση σειράς");},90000);
  h.postDelayed(()->pollBatchEntry(token,entry,deadline),1500);
 }
 void pollBatchEntry(int token,JSONObject entry,long deadline){
  if(token!=batchGeneration)return;
  if(!batchReady(token,entry)||!batchLoading||SystemClock.elapsedRealtime()>deadline){stop("Η σειρά σταμάτησε — έλεγξε την επόμενη εργασία");return;}
  if(!monitorResources())return;if(!networkAvailable()||memoryGate.waiting()){h.postDelayed(()->pollBatchEntry(token,entry,deadline),4000);return;}
  String route=entry.optString("route");
  if(!route.equals(ClassicBrowser.conversationRoute(web.getUrl()))||web.getProgress()<100){h.postDelayed(()->pollBatchEntry(token,entry,deadline),1500);return;}
  JSONObject item;try{item=ProjectQueue.find(ProjectQueue.load(this),entry.optString("id"));}catch(RuntimeException e){stop("Η ουρά δεν διαβάζεται");return;}
  if(!queuedReady(item,route)){stop("Η επόμενη συνεδρία χρειάζεται χειροκίνητο έλεγχο");return;}
  inspectQueue(item,first->{
   if(token!=batchGeneration)return;
   if(!batchReady(token,entry)||!queuedReady(item,route)){stop("Η επόμενη εργασία άλλαξε");return;}
   final boolean initial=initialQueueObservation(first,route);
   if(!initial&&!queueObservation(first,route)){h.postDelayed(()->pollBatchEntry(token,entry,deadline),1500);return;}
   h.postDelayed(()->{
    if(token!=batchGeneration)return;
    if(!batchReady(token,entry)||!queuedReady(item,route)){stop("Η επόμενη εργασία άλλαξε");return;}
    inspectQueue(item,second->{
     if(token!=batchGeneration)return;
     if(!batchReady(token,entry)||!queuedReady(item,route)||!(initial?initialQueueObservation(second,route):queueObservation(second,route))||!SessionJournal.sameDynamicReview(first,second)||(initial&&!first.optString("user").equals(second.optString("user")))){stop("Η απάντηση άλλαξε — ασφαλής παύση σειράς");return;}
     try{
      String session=SessionJournal.newId();
      if(!ProjectQueue.claim(this,item,route,session)){stop("Η εργασία δεν δεσμεύτηκε");return;}
      batchLoading=false;if(initial)put(second,"queueInitial",true);startSession(null,item,second,session);
      if(!active()&&batchActive())stop("Η συνεδρία δεν ξεκίνησε — έλεγξε τη δέσμευση");
     }catch(RuntimeException e){stop("Η σύνδεση χρειάζεται έλεγχο — καμία επανάληψη");}
    });
   },1500);
  });
 }
 boolean advanceBatch(){
  JSONObject entry=batchEntry();
  if(!batchActive()||!canRun()||(batchBackground&&!backgroundAllowed())||core.journalFault||(sessionDeadline>0&&SystemClock.elapsedRealtime()>=sessionDeadline)||!ProjectQueue.batchTerminal(core.state,entry)||!ProjectQueue.bound(this,core.state,core.sessionId,core.sessionRoute,core.sessionProject))return false;
  JSONObject saved=journal.loadForRoute(core.sessionRoute);
  if(!core.sessionId.equals(saved.optString("id"))||!ProjectQueue.batchTerminal(saved.optJSONObject("state"),entry))return false;
  stop("TB_COMPLETE — επόμενο έργο",true);if(core.journalFault){stop("Αδυναμία αποθήκευσης σειράς");return true;}
  batchIndex++;final int token=batchGeneration;h.postDelayed(()->{if(token==batchGeneration&&batchActive())loadBatchEntry();},500);return true;
 }
 void reviewQueueRelease(String id){
  if(!projectsIdle()){status.setText("Πάτησε Παύση πρώτα");return;}
  try{
   JSONObject j=ProjectQueue.find(ProjectQueue.load(this),id);
   if(j==null||j.optBoolean("done")||!j.has("session")){status.setText("Δεν υπάρχει ενεργή δέσμευση");return;}
   String session=j.optString("session"),route=j.optString("route");
   new AlertDialog.Builder(this).setTitle("Αποδέσμευση εργασίας")
    .setMessage("Έλεγξε πρώτα την προηγούμενη συνομιλία για τυχόν εκκρεμή αποστολή. Η εργασία θα επιστρέψει στην ουρά, αλλά δεν θα σταλεί τίποτα. Η παλιά συνεδρία δεν θα μπορεί να συνεχιστεί με αυτή τη δέσμευση.")
    .setPositiveButton("Αποδέσμευση",(d,w)->{
     if(!projectsIdle())return;
     try{
      JSONObject saved=journal.loadForRoute(route);
      if(session.equals(saved.optString("id"))&&SessionJournal.ambiguous(saved)){status.setText("Εκκρεμεί αμφίβολη αποστολή — έλεγξε πρώτα τη συνεδρία");return;}
      if(ProjectQueue.release(this,id,session))status.setText("Η εργασία επέστρεψε στην ουρά — καμία αποστολή");else status.setText("Η δέσμευση άλλαξε");
     }catch(RuntimeException e){status.setText("Αδυναμία αποδέσμευσης");}
    }).setNegativeButton("Άκυρο",null).show();
  }catch(RuntimeException e){status.setText("Η ουρά δεν διαβάζεται");}
 }
 /** Resolve the active project pointer, repairing only a proven transition. */
 String projectDestination(String name){
  JSONObject saved=journal.latestForProject(name);JSONObject st=saved.optJSONObject("state");
  java.util.Map<String,java.util.List<String>> all=ProjectNotes.links(this);
  String activeRoute=ProjectLinks.active(all.getOrDefault(name,java.util.Collections.emptyList()));
  String candidate=SessionJournal.handoffNavigation(saved,name),source=saved.optString("route");
  if(st!=null&&st.optBoolean("handoffReceiptVerified")&&!candidate.isEmpty()&&candidate.equals(st.optString("handoffTarget"))){
   if(ProjectLinks.recoveryDestination(all,name,source,candidate).equals(candidate)&&ProjectNotes.recordClassicTransition(this,name,source,candidate))return ClassicBrowser.reopenUrl(candidate);
  }
  if(st!=null&&saved.optInt("phase")==0&&!st.optString("handoffCommittedSource").isEmpty()&&"exact_handoff_user".equals(st.optString("receiptEvidence"))){
   String target=saved.optString("route"),old=st.optString("handoffCommittedSource");
   if(ProjectLinks.recoveryDestination(all,name,old,target).equals(target)&&ProjectNotes.recordClassicTransition(this,name,old,target))return ClassicBrowser.reopenUrl(target);
  }
  String pending=ProjectLinks.recoveryDestination(all,name,source,candidate);
  if(pending.isEmpty()&&st!=null&&saved.optInt("phase")==0&&st.optBoolean("configDynamic")&&st.optString("handoffCommittedSource").isEmpty()&&"exact_handoff_user".equals(st.optString("receiptEvidence"))&&st.optInt("confirmed")==st.optInt("count")&&st.optInt("count")>0)pending=ProjectLinks.legacyVerifiedDestination(all,name,saved.optString("route"));
  return ClassicBrowser.reopenUrl(pending.isEmpty()?activeRoute:pending);
 }
 void openClassicProject(String name){
  if(!projectsIdle())return;disarmLaunchResume();
  try{
   String url=projectDestination(name);
   if(url.isEmpty()){chooseProjectLink(name,false);return;}
   if(!ProjectNotes.selectClassic(this,name)){status.setText("Δεν επιλέχθηκε το έργο");return;}
   refreshProjectButton();status.setText("Έργο: "+name);
   if(!ClassicBrowser.sameConversation(url,web.getUrl()))web.loadUrl(url);
  }catch(RuntimeException e){status.setText("Δεν ήταν δυνατό το άνοιγμα του έργου");}
 }
 void confirmCurrentProjectLink(){
  if(!projectsIdle()||pendingProject.isEmpty())return;
  final String name=pendingProject,route=ClassicBrowser.conversationRoute(web.getUrl());
  if(pendingRecovered){new AlertDialog.Builder(this).setTitle("Ανάκτηση σύνδεσης · "+name).setMessage("Η προηγούμενη επιλογή διατηρήθηκε. Έλεγξε τη συνομιλία πριν τη συνδέσεις. Δεν θα γίνει αποστολή.").setPositiveButton("Επιλογή υπάρχοντος chat",(d,i)->{if(projectsIdle()&&name.equals(pendingProject)&&savePendingProject(name,route,false))confirmCurrentProjectLink();}).setNeutralButton("Νέο chat",(d,i)->{if(projectsIdle()&&name.equals(pendingProject)&&savePendingProject(name,route,true))web.loadUrl("https://chatgpt.com/");}).setNegativeButton("Ακύρωση σύνδεσης",(d,i)->clearPendingProject()).show();return;}
  if(route.isEmpty()||(pendingNew&&!ProjectLinks.candidate(web.getUrl(),pendingOldRoute,pendingHome))){
   new AlertDialog.Builder(this).setTitle("Σύνδεση · "+name).setMessage("Άνοιξε την επιθυμητή συνομιλία στον browser. Για νέο chat χρειάζεται πρώτα ένα δικό σου μήνυμα. Μετά πάτησε Σύνδεση έργου.").setPositiveButton("Εντάξει",null).setNegativeButton("Ακύρωση σύνδεσης",(d,i)->clearPendingProject()).show();return;
  }
  new AlertDialog.Builder(this).setTitle("Σύνδεση · "+name).setMessage("Να αποθηκευτεί η ανοιχτή συνομιλία ως ενεργή για το έργο; Ο ιδιωτικός σύνδεσμος θα αντιγραφεί στο πρόχειρο. Δεν θα αποσταλεί μήνυμα.").setPositiveButton("Σύνδεση",(d,i)->{
   if(!projectsIdle()||!name.equals(pendingProject)||!route.equals(ClassicBrowser.conversationRoute(web.getUrl())))return;
   try{String url=ClassicBrowser.reopenUrl(route);if(!ProjectNotes.linkClassic(this,name,url)){status.setText("Αποτυχία αποθήκευσης");return;}if(!clearPendingProject())return;status.setText("Συνδέθηκε: "+name);copy(url);}catch(RuntimeException e){status.setText(e.getMessage()==null?"Αποτυχία σύνδεσης":e.getMessage());}
  }).setNegativeButton("Επιλογή άλλου chat",null).setNeutralButton("Ακύρωση",(d,i)->clearPendingProject()).show();
 }
 void showProjectLinks(String name){
  if(!projectsIdle())return;
  try{
   java.util.List<String> history=ProjectNotes.links(this).getOrDefault(name,java.util.Collections.emptyList());
   java.util.ArrayList<String> labels=new java.util.ArrayList<>();labels.add("+ Σύνδεση άλλης συνομιλίας");
   for(int i=history.size()-1;i>=0;i--)labels.add((i==history.size()-1?"Ενεργή":"Προηγούμενη "+(i+1))+" · "+ProjectLinks.shortRoute(history.get(i)));
   new AlertDialog.Builder(this).setTitle("Συνομιλίες · "+name).setItems(labels.toArray(new String[0]),(d,i)->{
    if(!projectsIdle())return;if(i==0){chooseProjectLink(name,false);return;}
    String url=ClassicBrowser.reopenUrl(history.get(history.size()-i));
    showHistoryLinkActions(name,url);
   }).setNeutralButton("Αντιγραφή ενεργού",(d,i)->{try{String url=ProjectNotes.linkedUrl(this,name);if(!url.isEmpty())copy(url);}catch(RuntimeException e){status.setText("Δεν διαβάζεται ο σύνδεσμος");}}).setNegativeButton("Κλείσιμο",null).show();
  }catch(RuntimeException e){status.setText("Δεν διαβάζεται το ιστορικό συνδέσμων");}
 }
 void showHistoryLinkActions(String name,String url){
  new AlertDialog.Builder(this).setTitle("Συνομιλία · "+name).setItems(new String[]{"Άνοιγμα χωρίς αλλαγή ενεργής","Ορισμός ως ενεργής και άνοιγμα","Αντιγραφή συνδέσμου"},(d,i)->{
   if(!projectsIdle()||!pendingProject.isEmpty())return;
   try{String route=ClassicBrowser.conversationRoute(url);if(!name.equals(ProjectLinks.owner(ProjectNotes.links(this),route))){status.setText("Ο σύνδεσμος άλλαξε");return;}
    if(i==2){copy(url);return;}
    if(!(i==1?ProjectNotes.linkClassic(this,name,url):ProjectNotes.selectClassic(this,name))){status.setText("Αποτυχία αποθήκευσης");return;}
    refreshProjectButton();web.loadUrl(url);status.setText((i==1?"Ενεργή":"Ιστορική")+" συνομιλία · "+name);
   }catch(RuntimeException e){status.setText("Δεν ήταν δυνατό το άνοιγμα του συνδέσμου");}
  }).setNegativeButton("Κλείσιμο",null).show();
 }
 void rememberBrowserRoute(String url){
  if(pendingNew&&ProjectLinks.home(url))pendingHome=true;
  String route=ClassicBrowser.conversationRoute(url);
  if(route.isEmpty()||web==null||!route.equals(ClassicBrowser.conversationRoute(web.getUrl())))return;
  if(active()&&rolloverPhase()>0){rememberHandoffCandidate(route);return;}
  if(active()&&!route.equals(core.sessionRoute))return;
  android.content.SharedPreferences prefs=getPreferences(MODE_PRIVATE);
  if(!route.equals(prefs.getString("classic_last_route","")))prefs.edit().putString("classic_last_route",route).apply();
  refreshLastChatButton();
  if(!pendingProject.isEmpty()&&(!pendingNew||ProjectLinks.candidate(url,pendingOldRoute,pendingHome)))status.setText("Συνομιλία διαθέσιμη · πάτησε Σύνδεση έργου");
 }
 String lastProjectChat(){
  try{String project=ProjectNotes.current(this),url=active()?ProjectNotes.linkedUrl(this,project):projectDestination(project);if(!url.isEmpty())return url;
   String last=getPreferences(MODE_PRIVATE).getString("classic_last_route","");
   return ProjectLinks.allowedForProject(ProjectNotes.links(this),project,last)?ClassicBrowser.reopenUrl(last):"";
  }catch(RuntimeException e){return "";}
 }
 void refreshLastChatButton(){if(lastChatButton!=null)lastChatButton.setEnabled(!lastProjectChat().isEmpty());}
 void rememberHandoffCandidate(String route){
  if(!sessionDynamic||!core.state.optBoolean("handoffClickRequested")||rolloverPhase()<2||!freshRolloverTarget(route)||route.equals(core.state.optString("handoffCandidate")))return;
  put(core.state,"handoffCandidate",route);put(core.state,"handoffTarget","");put(core.state,"handoffReceiptVerified",false);
  if(!requireJournal("HANDOFF_NAVIGATION_HINT"))return;
 }
 void rememberCommittedRoute(String route){
  if(ClassicBrowser.reopenUrl(route).isEmpty())return;
  getPreferences(MODE_PRIVATE).edit().putString("classic_last_route",route).commit();refreshLastChatButton();
 }
 void reopenLastChat(){
  if(!launchResumeId.isEmpty()){supervise();return;}
  if(active()||evaluating()){status.setText("Πάτησε Παύση πριν αλλάξεις συνομιλία");return;}
  String url=lastProjectChat();
  if(web==null||url.isEmpty())return;
  if(ClassicBrowser.sameConversation(url,web.getUrl())){status.setText("Η τελευταία συνομιλία είναι ήδη ανοιχτή");return;}
  web.loadUrl(url);
 }
 @Override public void onConfigurationChanged(android.content.res.Configuration config){
  super.onConfigurationChanged(config);
  if(classicSettings!=null){ViewGroup.LayoutParams lp=classicSettings.getLayoutParams();lp.height=dp(ClassicBrowser.optionsHeight(config.screenHeightDp));classicSettings.setLayoutParams(lp);}
 }
 void createWeb(){
  displayedPageProgress=-1;rendererUnresponsiveAt=-1;web=new WebView(this);rootView.addView(web,Math.min(webIndex,rootView.getChildCount()),new LinearLayout.LayoutParams(-1,0,1));web.setBackgroundColor(Color.WHITE);
  WebSettings w=web.getSettings();w.setJavaScriptEnabled(true);w.setDomStorageEnabled(true);w.setAllowFileAccess(false);w.setAllowContentAccess(false);w.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);w.setJavaScriptCanOpenWindowsAutomatically(false);w.setSupportMultipleWindows(false);
  CookieManager.getInstance().setAcceptCookie(true);
  web.setWebChromeClient(new WebChromeClient(){
   @Override public void onProgressChanged(WebView v,int progress){if(v==web&&!destroying)updatePageProgress(progress);}
  });
  if(Build.VERSION.SDK_INT>=26)web.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT,false);
  if(Build.VERSION.SDK_INT>=29)web.setWebViewRenderProcessClient(new WebViewRenderProcessClient(){
   @Override public void onRenderProcessUnresponsive(WebView v,WebViewRenderProcess process){if(v==web&&rendererUnresponsiveAt<0)rendererUnresponsiveAt=SystemClock.elapsedRealtime();}
   @Override public void onRenderProcessResponsive(WebView v,WebViewRenderProcess process){if(v==web)rendererUnresponsiveAt=-1;}
  });
  web.setWebViewClient(new WebViewClient(){
   @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){if(!r.isForMainFrame())return false;String url=r.getUrl().toString();if(allowed(url))return false;stop("Εξωτερικός σύνδεσμος — παύση");if("https".equals(r.getUrl().getScheme()))try{startActivity(new Intent(Intent.ACTION_VIEW,r.getUrl()));}catch(Exception ignored){}return true;}
   @Override public void onPageStarted(WebView v,String url,android.graphics.Bitmap icon){if(v==web)updatePageProgress(0);if(v==web&&batchLoading&&batchActive()&&!batchEntry().optString("route").equals(ClassicBrowser.conversationRoute(url))){stop("Άλλαξε η συνομιλία σειράς");return;}if(v==web&&(active()||evaluating())&&!allowedRolloverNavigation(url)&&!(recoveryLoading&&exactSessionUrl(url))){String host=Uri.parse(url).getHost();stop(host!=null&&(host.equals("auth.openai.com")||host.equals("auth0.openai.com")||host.equals("accounts.google.com")||host.equals("login.microsoftonline.com")||host.equals("appleid.apple.com"))?"Απαιτείται σύνδεση λογαριασμού — επανεκκίνησε μετά τη σύνδεση":"Φόρτωση σελίδας — παύση");}}
   @Override public void doUpdateVisitedHistory(WebView v,String url,boolean reload){super.doUpdateVisitedHistory(v,url,reload);if(v==web&&!destroying&&(foreground||active()))rememberBrowserRoute(url);}
   @Override public void onPageFinished(WebView v,String url){if(v==web){if(foreground||active())rememberBrowserRoute(url);if(recoveryLoading&&recoveryRetryAt<0&&exactSessionUrl(url)){recoveryPageFinished=true;recoveryReadyAt=SystemClock.elapsedRealtime()+5000;}}}
   @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail d){if(v!=web){v.destroy();return true;}if(active()){RuntimeHealth.record(core.state,RuntimeHealth.Event.RENDERER_LOSS);put(core.state,"lastRendererExit",d.didCrash()?"CRASH":"KILLED");put(core.state,"lastRendererPriority",d.rendererPriorityAtExit());}String restore=core.sessionRoute;if(active()&&rolloverPhase()>=2&&core.state.optBoolean("handoffClickRequested")){String hint=ClassicBrowser.conversationRoute(v.getUrl());if(!hint.isEmpty()&&freshRolloverTarget(hint))rememberHandoffCandidate(hint);String pending=core.state.optString("handoffCandidate");if(!pending.isEmpty()&&freshRolloverTarget(pending))restore=pending;}boolean handoffRecovery=active()&&sessionDynamic&&recoveryEnabled()&&dynamicHandoffAllowed()&&rolloverPhase()>=2&&core.state.optBoolean("handoffClickRequested")&&!restore.equals(core.sessionRoute)&&freshRolloverTarget(restore);
    if(handoffRecovery){
     inspectSerial++;if(runtime.phase()==RuntimeState.Phase.HANDOFF_ACK_INSPECT||runtime.phase()==RuntimeState.Phase.HANDOFF_FILL)move(RuntimeState.Phase.HANDOFF_ACK);
     resetRolloverEvidence();put(core.state,"handoffTarget","");put(core.state,"handoffReceiptVerified",false);recoveryCount++;RuntimeHealth.record(core.state,RuntimeHealth.Event.RECOVERY);
     handoffRecovery=requireJournal("HANDOFF_RENDERER_RECOVERY");
    }
    boolean projectRecovery=rendererLossRecoveryAllowed()&&exactSessionUrl(v.getUrl());
    boolean resume=handoffRecovery||projectRecovery||(safeNightRecovery(lastObservedNoDraft&&viewHealth.inspectionAge(SystemClock.elapsedRealtime())>=0&&viewHealth.inspectionAge(SystemClock.elapsedRealtime())<=30000)&&(runtime.phase()==RuntimeState.Phase.MONITOR||runtime.phase()==RuntimeState.Phase.INSPECT)&&nightRecovery.recreate(SystemClock.elapsedRealtime()));
    if(resume&&!handoffRecovery)resume=prepareRecovery(projectRecovery?"NIGHT_PROJECT_RENDERER_LOST":"NIGHT_RENDERER_LOST");
    if(!resume)stop("Το WebView τερματίστηκε — ανάκτηση χωρίς νέα αποστολή");
    final long delay=resume&&(projectRecovery||handoffRecovery)?nightRecovery.deadRendererDelay(SystemClock.elapsedRealtime()):0;
    if(resume){put(core.state,"rendererRetryStreak",nightRecovery.deadRendererStreak());if(!requireJournal("RENDERER_RECREATE_WAIT"))resume=false;}
    ViewGroup parent=(ViewGroup)v.getParent();if(parent!=null)parent.removeView(v);v.destroy();web=null;
    final String route=restore;final boolean automatic=resume,ackRecovery=handoffRecovery;final int token=epoch;
    if(automatic)status.setText("Ανάκτηση WebView — νέα προβολή σε "+delay/1000+"″, χωρίς επανάληψη");
    h.postDelayed(()->{if(destroying||web!=null)return;createWeb();
     if(automatic&&token==epoch&&active()){
      if(ackRecovery)rolloverDeadline=Math.max(rolloverDeadline,SystemClock.elapsedRealtime()+120000L);
      else if(recoveryLoading)recoveryStarted=SystemClock.elapsedRealtime();
      web.loadUrl("https://chatgpt.com"+route);status.setText(ackRecovery?"Ανάκτηση νέου chat — έλεγχος παραλαβής χωρίς επανάληψη":"Αυτόματη ανάκτηση WebView — έλεγχος παραλαβής");
     }else{web.loadUrl(route.matches("/c/[A-Za-z0-9_-]+/?")?"https://chatgpt.com"+route:"https://chatgpt.com/");if(token==epoch)status.setText("Ανάκτηση WebView — έλεγξε τη συνομιλία και πάτησε Έναρξη");}
    },delay);return true;}
   @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(v==web&&r.isForMainFrame()){updatePageProgress(100);if(ViewHealth.transientLoadError(e.getErrorCode())&&scheduleRecoveryRead(r.getUrl().toString()))return;stop("Σφάλμα σύνδεσης/φόρτωσης — πάτησε Ανανέωση και Έναρξη μετά τον έλεγχο");}}
   @Override public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse e){if(v==web&&r.isForMainFrame()){updatePageProgress(100);if(ViewHealth.transientHttpError(e.getStatusCode())&&scheduleRecoveryRead(r.getUrl().toString()))return;stop(ConnectivityGate.httpReason(e.getStatusCode()));}}
  });
 }
 boolean scheduleRecoveryRead(String url){
  if(!active()||!exactSessionUrl(url)||!recoveryEnabled())return false;
  if(!recoveryLoading){long now=SystemClock.elapsedRealtime();if(!(safeNightRecovery(web!=null&&exactSessionUrl(web.getUrl()))||(rendererProjectRecoveryAllowed()&&web!=null&&exactSessionUrl(web.getUrl())))||!nightRecovery.reload(core.state.optInt("count"),NightRecovery.STALE_MS,now)||!prepareRecovery("TRANSIENT_PAGE_ERROR"))return false;}
  if(recoveryRetryAt>=0)return true;
  if(recoveryLoadRetries>=1)return false;
  recoveryLoadRetries++;recoveryRetryAt=SystemClock.elapsedRealtime()+5000L;recoveryPageFinished=false;status.setText("Ανάκτηση: προσωρινό σφάλμα φόρτωσης — μία ασφαλής επανάληψη ανάγνωσης");return true;
 }
 boolean idleBlocksNetwork(){try{PowerManager pm=getSystemService(PowerManager.class);return pm!=null&&ViewHealth.idleBlocksNetwork(pm.isDeviceIdleMode(),pm.isIgnoringBatteryOptimizations(getPackageName()));}catch(RuntimeException e){return false;}}
 boolean networkAvailable(){if(idleBlocksNetwork())return false;try{android.net.ConnectivityManager cm=(android.net.ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);android.net.Network n=cm.getActiveNetwork();android.net.NetworkCapabilities c=n==null?null:cm.getNetworkCapabilities(n);return c!=null&&c.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET);}catch(Exception e){return false;}}
 boolean networkGate(){
  switch(connectivity.observe(networkAvailable(),SystemClock.elapsedRealtime(),(recoveryEnabled()&&!batchActive())||backgroundAllowed()&&(sessionDeadline>0||idleBlocksNetwork()))){
   case WAIT:if(offlineAt<0){offlineAt=SystemClock.elapsedRealtime();RuntimeHealth.record(core.state,RuntimeHealth.Event.NETWORK_WAIT);if(!requireJournal("NETWORK_WAIT"))return false;}status.setText(idleBlocksNetwork()?"Doze — αναμονή διαθέσιμου δικτύου, χωρίς αποστολή":"Χωρίς δίκτυο — αναμονή, δεν γίνεται αποστολή");if(backgroundAllowed())LoopService.health(epoch,idleBlocksNetwork()?"Doze — αναμονή":"Χωρίς δίκτυο — αναμονή επανασύνδεσης");return false;
   case TIMEOUT:stop("Παύση: χωρίς δίκτυο για 15 λεπτά");return false;
   case REVALIDATE:resetActivityLane();long now=SystemClock.elapsedRealtime();if(offlineAt>=0){long gap=now-offlineAt;if(recoveryLoading)recoveryStarted=ViewHealth.shiftDeadlineBase(recoveryStarted,gap,now);if(rolloverPhase()>0&&rolloverDeadline>0)rolloverDeadline+=Math.min(gap,86400000L);for(String k:new String[]{"idleAt","handoffAt","capacityAt","recoveryAt","staleHandoffAt","receiptCandidateAt"})put(core.state,k,0);}offlineAt=-1;put(core.state,"stableSince",0);put(core.state,"unknownSince",0);put(core.state,"staleSince",0);if(core.state.optBoolean("pending"))put(core.state,"sentAt",SystemClock.elapsedRealtime());RuntimeHealth.record(core.state,RuntimeHealth.Event.NETWORK_RESTORED);if(!requireJournal("NETWORK_RESTORED"))return false;status.setText("Το δίκτυο επανήλθε — έλεγχος κατάστασης");return false;
   default:return true;
  }
 }
 void editCommand(){
  if(active()||evaluating()||batchActive()){status.setText("Πάτησε Παύση πριν αλλάξεις εντολή");return;}
  LinearLayout layout=new LinearLayout(this);layout.setOrientation(1);layout.setPadding(dp(16),dp(8),dp(16),0);
  EditText field=new EditText(this);field.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);field.setGravity(Gravity.TOP);field.setText(command.getText().toString());field.setMinLines(5);field.setMaxLines(10);layout.addView(field,new LinearLayout.LayoutParams(-1,-2));
  Button paste=new Button(this);paste.setText("Επικόλληση");paste.setOnClickListener(v->{android.content.ClipboardManager c=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);if(c.hasPrimaryClip()&&c.getPrimaryClip()!=null&&c.getPrimaryClip().getItemCount()>0)field.setText(c.getPrimaryClip().getItemAt(0).coerceToText(this));});layout.addView(paste);
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Εντολή ΤΒ").setView(layout).setPositiveButton("Αποθήκευση",null).setNeutralButton("Προεπιλογή",null).setNegativeButton("Άκυρο",null).create();
  dialog.setOnShowListener(d->{dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->field.setText(DEFAULT));dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{String value=field.getText().toString().trim();if(value.isEmpty()){field.setError("Η εντολή δεν μπορεί να είναι κενή");return;}command.setText(value);getPreferences(MODE_PRIVATE).edit().putString("loop_command_v2",value).apply();dialog.dismiss();status.setText("Η εντολή αποθηκεύτηκε");});});dialog.show();
 }
 void copy(String s){((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("LoopChat",s));Toast.makeText(this,"Αντιγράφηκε",Toast.LENGTH_SHORT).show();}
 JSONObject parse(String raw)throws Exception{Object o=new JSONTokener(raw).nextValue();if(o instanceof String)return new JSONObject((String)o);if(o instanceof JSONObject)return (JSONObject)o;throw new JSONException("No result");}
 void eval(String body,ValueCallback<String> cb){final WebView host=web;if(host==null)return;host.evaluateJavascript("(function(){"+probe+"\n"+body+"})()",raw->{if(host==web&&!destroying)cb.onReceiveValue(raw);});}
 void diagnostic(){if(!chat()){status.setText("Άνοιξε chatgpt.com");return;}eval("return JSON.stringify(inspect("+JSONObject.quote(active()&&!core.receiptCommand.isEmpty()?core.receiptCommand:command.getText().toString().trim())+").p);",raw->{try{JSONObject p=parse(raw);String d="mode="+lastMode+"; active="+active()+"; max="+maxSends+"; beforeMatches="+beforeMatches+"; rollovers="+rolloverCount+"; rolloverPhase="+rolloverPhase()+"; operation="+core.state.optString("operationStage")+"; runtime="+runtime.phase()+"; phase="+core.state.optString("phase")+"; projectBound="+(!core.sessionProject.isEmpty())+"; confirmed="+core.state.optInt("confirmed")+"; attempts="+core.state.optInt("count")+"; status="+status.getText()+"\nscreenInteractive="+getSystemService(PowerManager.class).isInteractive()+"; deviceIdle="+getSystemService(PowerManager.class).isDeviceIdleMode()+"; foreground="+foreground+"; backgroundService="+backgroundAllowed()+"; memoryPressure="+memoryGate.waiting()+"; memoryWaitMs="+memoryGate.age(SystemClock.elapsedRealtime())+"; batteryExempt="+getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName())+"; nativePulseAgeMs="+(nativePulseAt<0?-1:SystemClock.elapsedRealtime()-nativePulseAt)+"; rendererUnresponsive="+(rendererUnresponsiveAt>=0)+"; rendererExit="+core.state.optString("lastRendererExit")+"; rendererRetryStreak="+core.state.optInt("rendererRetryStreak")+"; recoveryCount="+recoveryCount+"; recoveryLoading="+recoveryLoading+"; recoveryGuard="+core.state.optBoolean("recoveryGuard")+"; staleObservations="+staleObservations+"; inspectionRetries="+inspectionRetries+"; inspectionAgeMs="+viewHealth.inspectionAge(SystemClock.elapsedRealtime())+"; dynamicPrompt="+sessionDynamic+"; receiptEvidence="+core.state.optString("receiptEvidence")+"; handoffClickObserved="+core.state.optBoolean("handoffClickObserved")+"; handoffAnchorRecorded="+(!core.state.optString("handoffAnchorTurn").isEmpty())+"; handoffCandidateKnown="+(!core.state.optString("handoffCandidate").isEmpty())+"; handoffLastProof="+core.state.optString("handoffLastProof")+"; handoffRevealCount="+core.state.optInt("handoffRevealCount")+"; receiptCandidate="+(!core.state.optString("receiptCandidateTurn").isEmpty())+"; activityLane="+activitySample.optBoolean("valid")+"; fullReads="+fullReadCount+"; lightReads="+lightReadCount+"; lastFullReadMs="+lastFullReadMs+"; lastLightReadMs="+lastLightReadMs+"; fullReadAgeMs="+(lastFullAt<0?-1:SystemClock.elapsedRealtime()-lastFullAt)+"; visualAgeMs="+ViewHealth.age(core.state.optLong("lastVisualActivity"),SystemClock.elapsedRealtime())+"; busyAgeMs="+ViewHealth.age(core.state.optLong("busySince"),SystemClock.elapsedRealtime())+"\nruntimeHealth="+core.state.optJSONObject(RuntimeHealth.KEY)+"\neditor="+p.optBoolean("editor")+"; candidates="+p.optInt("editorCount")+"; turns="+p.optInt("turnCount")+"; feedback="+p.optInt("feedbackCount")+"; complete="+p.optBoolean("complete")+"; busy="+p.optBoolean("busy")+"; send="+p.optBoolean("send")+"; marker="+p.optString("marker")+"; draft="+p.optBoolean("draft")+"; error="+p.optBoolean("error")+"; alertUnconfirmed="+p.optBoolean("alertUnconfirmed")+"; latestUserMatches="+p.optBoolean("latestUserMatches")+"; commandMatches="+p.optInt("commandMatches")+"; routeMatches="+core.sessionRoute.equals(p.optString("route"))+"\nstructure="+p.optJSONObject("structure");new AlertDialog.Builder(this).setTitle("Διαγνωστικά (χωρίς κείμενο συνομιλίας)").setMessage(d).setPositiveButton("Αντιγραφή",(a,b)->copy(d)).setNegativeButton("Κλείσιμο",null).show();}catch(Exception e){status.setText("Δεν ήταν διαθέσιμα τα διαγνωστικά");}});}
 boolean persist(String event,boolean running,boolean force){
  if(journal==null||core.sessionId.isEmpty())return false;
  put(core.state,"project",core.sessionProject);put(core.state,"policyFingerprint",sessionPolicy.fingerprint());put(core.state,"commandDigest",core.commandDigest);put(core.state,"configMax",maxSends);put(core.state,"configStrict",strict.isChecked());put(core.state,"configDynamic",sessionDynamic);put(core.state,"configRollover",autoRollover.isChecked());put(core.state,"configDuration",durationMinutes);put(core.state,"resumeAuthorized",running&&resumeIntent);
  String sig=event+"|"+running+"|"+rolloverPhase()+"|"+core.state.optInt("count")+"|"+core.state.optInt("confirmed")+"|"+core.state.optBoolean("pending")+"|"+core.state.optBoolean("waitingNew")+"|"+core.state.optString("sentTurn")+"|"+core.state.optString("operationStage")+"|"+core.state.optString("liveResponseTurn")+"|"+core.state.optInt("observedCompleted")+"|"+core.state.optInt("identicalReplies")+"|"+core.sessionRoute+"|"+RuntimeHealth.signature(core.state);
  if(!force&&sig.equals(core.journalSignature))return true;
  if(!journal.save(core.sessionId,core.sessionRoute,core.state,rolloverCount,rolloverPhase(),event,running)){core.journalFault=true;return false;}
  core.journalSignature=sig;return true;
 }
 boolean requireJournal(String event){if(persist(event,true,true))return true;stop("Αδυναμία αποθήκευσης συνεδρίας — ασφαλής παύση");return false;}
 void finishSession(){if(!active()&&!evaluating()){status.setText("Δεν υπάρχει ενεργή συνεδρία");return;}new AlertDialog.Builder(this).setTitle("Τερματισμός συνεδρίας").setMessage("Διακοπή μελλοντικών ενεργειών. Το ιστορικό παραμένει αποθηκευμένο. Μια ήδη υποβληθείσα απάντηση μπορεί να συνεχίσει στην υπηρεσία.").setPositiveButton("Τερματισμός",(d,w)->{put(core.state,"phase","STOPPED");stop("Τερματισμός από χρήστη");}).setNegativeButton("Άκυρο",null).show();}
 void showHistory(){String h=journal.history();new AlertDialog.Builder(this).setTitle("Ιστορικό τελευταίας συνεδρίας").setMessage(h).setPositiveButton("Αντιγραφή",(d,w)->copy(h)).setNegativeButton("Κλείσιμο",null).show();}
 void openSaved(){if(active()||evaluating()||batchActive()){status.setText("Πάτησε Παύση πρώτα");return;}JSONArray records=journal.archive();if(records.length()>1){String[] labels=new String[records.length()];for(int i=0;i<records.length();i++){JSONObject x=records.optJSONObject(records.length()-1-i);JSONObject st=x.optJSONObject("state");labels[i]=(st==null?"Έργο":st.optString("project","Έργο"))+" · "+new java.text.SimpleDateFormat("dd/MM HH:mm",java.util.Locale.getDefault()).format(new java.util.Date(x.optLong("updated")));}new AlertDialog.Builder(this).setTitle("Αποθηκευμένες συνεδρίες").setItems(labels,(d,i)->openRecord(records.optJSONObject(records.length()-1-i))).setNegativeButton("Άκυρο",null).show();return;}openRecord(journal.load());}
 void openRecord(JSONObject saved){if(saved==null)return;String route=saved.optString("route");JSONObject st=saved.optJSONObject("state");String newer=st==null?"":SessionJournal.handoffNavigation(saved,st.optString("project"));if(!newer.isEmpty())try{String valid=ProjectLinks.recoveryDestination(ProjectNotes.links(this),st.optString("project"),route,newer);if(!valid.isEmpty())route=valid;}catch(RuntimeException ignored){}final String destination=route;if(!route.matches("/c/[A-Za-z0-9_-]+/?")){status.setText("Δεν υπάρχει αποθηκευμένη συνομιλία");return;}new AlertDialog.Builder(this).setTitle("Ανάκτηση συνεδρίας").setMessage("Άνοιγμα προηγούμενης συνομιλίας χωρίς αυτόματη αποστολή. Έλεγξε το τελευταίο μήνυμα και πάτησε Έναρξη.").setPositiveButton("Άνοιγμα",(d,w)->{if(web!=null)web.loadUrl("https://chatgpt.com"+destination);}).setNegativeButton("Άκυρο",null).show();}
 void editProject(){if(batchActive()){status.setText("Πάτησε Παύση πριν αλλάξεις έργο");return;}if(!pendingProject.isEmpty()){confirmCurrentProjectLink();return;}ProjectNotes.show(this,active()||evaluating(),()->copy(ProjectNotes.export(this)));}
 void begin(){if(!launchResumeId.isEmpty()){supervise();return;}begin(false);}
 void begin(boolean bindingConfirmed){if(batchActive())return;if(!pendingProject.isEmpty()){status.setText("Σύνδεσε πρώτα τη συνομιλία με το έργο ή ακύρωσε τη σύνδεση");return;}if(active())return;if(evidenceBusy){status.setText("Περίμενε να ολοκληρωθεί ο έλεγχος αρχείου");return;}if(!foreground||!conversation()){status.setText("Άνοιξε υπάρχουσα συνομιλία πρώτα");return;}if(!projectRouteAllowed())return;if(evaluating()){status.setText("Εκκρεμεί δοκιμαστική αποστολή");return;}if(command.getText().toString().trim().isEmpty()){status.setText("Κενή εντολή");return;}try{configuredCommand();}catch(Exception e){status.setText("Το πλαίσιο έργου είναι υπερβολικά μεγάλο");return;}
  if(background.isChecked()&&Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},42);status.setText("Επίτρεψε ειδοποιήσεις και πάτησε ξανά Έναρξη");return;}
  String route=ClassicBrowser.pageRoute(web.getUrl());JSONObject saved=journal.loadForRoute(route);JSONObject last=journal.latestForProject(ProjectNotes.current(this));
  if(SessionJournal.handoffReviewable(last,route)&&compatibleSession(last)){reviewHandoff(last,route);return;}
  String unfinished=SessionJournal.handoffNavigation(last,ProjectNotes.current(this));if(!unfinished.isEmpty()&&route.equals(last.optString("route"))){String next=projectDestination(ProjectNotes.current(this));if(!next.isEmpty()&&!ClassicBrowser.sameConversation(next,web.getUrl())){status.setText("Υπάρχει νεότερο chat — άνοιγμα για έλεγχο, χωρίς αποστολή");web.loadUrl(next);return;}}
  if(!bindingConfirmed&&dynamicPrompt.isChecked()&&autoRollover.isChecked()&&requestStartBinding(route))return;
  if(SessionJournal.dynamicReviewable(saved,route)&&compatibleSession(saved)){reviewDynamicReceipt(saved,route);return;}
  if(SessionJournal.recoverable(saved,route)&&compatibleSession(saved)&&!terminalSession(saved)){
   new AlertDialog.Builder(this).setTitle("Αποθηκευμένη συνεδρία").setMessage(SessionJournal.ambiguous(saved)?"Υπάρχει αμφίβολη αποστολή. Η ανάκτηση θα περιμένει απόδειξη παραλαβής, χωρίς επανάληψη.":"Συνέχιση με τον προηγούμενο μετρητή και την κατάσταση του έργου;").setPositiveButton("Συνέχεια",(d,w)->startSession(saved)).setNeutralButton("Νέα συνεδρία",(d,w)->confirmNew()).setNegativeButton("Άκυρο",null).show();return;
  }
  if(SessionJournal.ambiguous(saved)||SessionJournal.ambiguous(last)||(saved.optJSONObject("state")!=null&&!compatibleSession(saved))){confirmNew();return;}
  startSession(null);
 }
 boolean requestStartBinding(String route){
  final String project=ProjectNotes.current(this);
  try{
   java.util.Map<String,java.util.List<String>> all=ProjectNotes.links(this);
   if(!ProjectLinks.startBindingNeeded(all,project,route))return false;
   // Validate registry capacity before asking the user.
   ProjectLinks.link(all,project,ClassicBrowser.reopenUrl(route));
   new AlertDialog.Builder(this).setTitle("Σύνδεση ενεργού chat · "+project)
    .setMessage("Η ανοιχτή συνομιλία δεν είναι ο ενεργός σύνδεσμος του έργου. Σύνδεσέ την για να λειτουργούν οι αυτόματες μεταβάσεις. Ο παλιός σύνδεσμος διατηρείται στο ιστορικό.")
    .setPositiveButton("Σύνδεση και έναρξη",(d,w)->{
     if(active()||evaluating()||!foreground||!project.equals(ProjectNotes.current(this))||!route.equals(ClassicBrowser.conversationRoute(web.getUrl())))return;
     try{if(!ProjectLinks.startBindingNeeded(ProjectNotes.links(this),project,route)||!ProjectNotes.linkClassic(this,project,ClassicBrowser.reopenUrl(route))){status.setText("Η σύνδεση άλλαξε — δοκίμασε ξανά");return;}refreshProjectButton();begin(true);}catch(RuntimeException ex){status.setText("Αδυναμία σύνδεσης έργου");}
    }).setNegativeButton("Άκυρο",null).show();return true;
  }catch(RuntimeException ex){status.setText("Δεν μπορεί να ενημερωθεί ο σύνδεσμος του έργου — έλεγξε τα Έργα");return true;}
 }
 boolean dynamicReviewStillCurrent(JSONObject saved,String route){
  if(destroying||active()||evaluating()||!foreground||evidenceBusy||!conversation()||!pendingProject.isEmpty()||web==null||!route.equals(ClassicBrowser.pageRoute(web.getUrl())))return false;
  try{
   JSONObject latest=journal.loadForRoute(route);
   return saved.optString("id").equals(latest.optString("id"))&&saved.optLong("updated")==latest.optLong("updated")&&
    saved.optJSONObject("state").toString().equals(latest.optJSONObject("state").toString())&&
    SessionJournal.dynamicReviewable(latest,route)&&compatibleSession(latest);
  }catch(Exception e){return false;}
 }
 void inspectDynamicReview(ValueCallback<JSONObject> callback){
  eval("var snap=inspect();var p=snap.p;p.validNextPrompt=!!snap.nextPrompt();return JSON.stringify(p);",raw->{try{callback.onReceiveValue(parse(raw));}catch(Exception e){status.setText("Η προβολή δεν επιβεβαιώθηκε — καμία αποστολή");}});
 }
 void reviewDynamicReceipt(JSONObject saved,String route){
  if(!dynamicReviewStillCurrent(saved,route))return;
  status.setText("Έλεγχος προηγούμενης δυναμικής αποστολής…");
  inspectDynamicReview(first->{
   if(!dynamicReviewStillCurrent(saved,route))return;
   if(!SessionJournal.dynamicReviewObservation(saved,route,first)){
    status.setText("Η νέα απάντηση δεν έχει επιβεβαιωθεί — δεν γίνεται επανάληψη");
    new AlertDialog.Builder(this).setTitle("Αμφίβολη αποστολή").setMessage("Δεν υπάρχει ασφαλής απόδειξη νέας ολοκληρωμένης απάντησης. Έλεγξε το chat. Μπορείς να ξεκινήσεις νέα συνεδρία μόνο αν έχεις ελέγξει την παλιά αποστολή.").setNeutralButton("Νέα συνεδρία",(d,w)->{if(dynamicReviewStillCurrent(saved,route))confirmNew();}).setPositiveButton("Κλείσιμο",null).show();
    return;
   }
   new AlertDialog.Builder(this).setTitle("Ανάκτηση δυναμικού ΤΒ")
    .setMessage("Επιβεβαίωσε ΜΟΝΟ αν βλέπεις το προηγούμενο prompt που στάλθηκε και τη νέα ολοκληρωμένη απάντησή του στην ίδια συνομιλία. Θα διατηρηθούν οι μετρητές. Η επιβεβαίωση δεν στέλνει τίποτα.")
    .setPositiveButton("Επιβεβαίωση παραλαβής",(d,w)->{
     if(!dynamicReviewStillCurrent(saved,route))return;
     inspectDynamicReview(second->{
      if(!dynamicReviewStillCurrent(saved,route))return;
      try{
       JSONObject reviewed=SessionJournal.reconciledDynamicState(saved,route,first,second);
       if(!journal.save(saved.optString("id"),route,reviewed,saved.optInt("rollovers"),0,"DYNAMIC_RECEIPT_REVIEWED",false)){status.setText("Αδυναμία αποθήκευσης ανάκτησης");return;}
       status.setText("Η παραλαβή καταγράφηκε. Πάτησε Έναρξη → Συνέχεια.");
      }catch(RuntimeException e){status.setText("Η απάντηση άλλαξε — καμία αποστολή");}
     });
    }).setNeutralButton("Νέα συνεδρία",(d,w)->{if(dynamicReviewStillCurrent(saved,route))confirmNew();}).setNegativeButton("Άκυρο",null).show();
  });
 }
 void reviewHandoff(JSONObject saved,String route){new AlertDialog.Builder(this).setTitle("Ανάκτηση αμφίβολης μετάβασης").setMessage("Η προηγούμενη συνεδρία είχε καταγράψει αυτή τη νέα συνομιλία ως προορισμό. Επιβεβαίωσε ΜΟΝΟ αν βλέπεις εκεί την εντολή συνέχειας που στάλθηκε. Δεν θα αποσταλεί τίποτα με την επιβεβαίωση.").setPositiveButton("Επιβεβαίωση παραλαβής",(d,w)->{if(active()||evaluating()||!conversation()||!route.equals(ClassicBrowser.pageRoute(web.getUrl()))||!compatibleSession(saved))return;try{JSONObject recovered=SessionJournal.reconciledHandoffState(saved,route);if(recovered.optBoolean("configDynamic")){boolean linked=ProjectNotes.recordClassicTransition(this,ProjectNotes.current(this),ClassicBrowser.conversationRoute("https://chatgpt.com"+saved.optString("route")),ClassicBrowser.conversationRoute("https://chatgpt.com"+route));if(!linked){status.setText("Η σύνδεση του έργου δεν επιβεβαιώθηκε — καμία νέα αποστολή");return;}}if(!journal.save(saved.optString("id"),route,recovered,saved.optInt("rollovers")+1,0,"HANDOFF_REVIEWED",false)){status.setText("Αδυναμία αποθήκευσης ανάκτησης");return;}rememberCommittedRoute(route);status.setText("Η μετάβαση συνδέθηκε. Πάτησε Έναρξη για έλεγχο υπάρχουσας απάντησης.");}catch(Exception e){status.setText("Αδυναμία ανάκτησης μετάβασης");}}).setNegativeButton("Άκυρο",null).show();}
 boolean terminalSession(JSONObject saved){JSONObject old=saved.optJSONObject("state");String p=old==null?"":old.optString("phase");return "COMPLETED".equals(p)||"STOPPED".equals(p);}
 boolean compatibleSession(JSONObject saved){JSONObject old=saved.optJSONObject("state");if(old==null||old.optBoolean("configDynamic")!=dynamicPrompt.isChecked())return false;String project=old.optString("project"),digest=old.optString("commandDigest"),policy=old.optString("policyFingerprint");return (project.isEmpty()||project.equals(ProjectNotes.current(this)))&&(digest.isEmpty()||digest.equals(SessionJournal.digest(configuredCommand())))&&(policy.isEmpty()||policy.equals(ProjectNotes.policy(this).fingerprint()));}
 void confirmNew(){new AlertDialog.Builder(this).setTitle("Νέα συνεδρία").setMessage("Η προηγούμενη κατάσταση θα αντικατασταθεί. Επιβεβαίωσε ότι δεν εκκρεμεί αμφίβολη αποστολή στην προηγούμενη συνομιλία.").setPositiveButton("Νέα συνεδρία",(d,w)->startSession(null)).setNegativeButton("Άκυρο",null).show();}
 void startSession(JSONObject saved){startSession(saved,null,null,"");}
 void startSession(JSONObject saved,JSONObject queued,JSONObject observed,String reservedId){
  if(active()||evaluating()||(!foreground&&!(queued!=null&&batchActive()&&backgroundAllowed()))||!conversation()||evidenceBusy)return;
  final int previousEpoch=epoch;final boolean reuseBatchService=queued!=null&&batchActive()&&batchBackground&&backgroundAllowed();
  JSONObject previous=saved==null?null:saved.optJSONObject("state");
  if(previous!=null&&previous.optBoolean("queueInitial")&&previous.optInt("count")==0){status.setText("Η αρχική υποβολή απαιτεί νέα ρητή έγκριση σειράς");return;}
  if(!supervisorStarting&&previous!=null&&previous.optBoolean("sentDynamic")&&(previous.optBoolean("pending")||previous.optInt("lastConfirmedAttempt")<previous.optInt("count"))){status.setText("Αμφίβολη δυναμική αποστολή — έλεγξε τη συνομιλία πριν από νέα συνεδρία");return;}
  sessionDynamic=dynamicPrompt.isChecked();core.receiptCommand="";initialTaskText="";
  lastMode="Αυτόματος βρόχος";core.sessionRoute=ClassicBrowser.pageRoute(web.getUrl());core.journalFault=false;core.journalSignature="";core.sessionProject=ProjectNotes.current(this);sessionPolicy=ProjectNotes.policy(this);String denied=sessionPolicy.startBlock(background.isChecked());if(!denied.isEmpty()){status.setText(denied);return;}try{core.sessionCommand=configuredCommand();}catch(Exception e){status.setText("Το πλαίσιο έργου είναι υπερβολικά μεγάλο");return;}core.commandDigest=SessionJournal.digest(core.sessionCommand);
  if(saved!=null&&(!SessionJournal.recoverable(saved,core.sessionRoute)||!compatibleSession(saved)||terminalSession(saved))){status.setText("Η συνομιλία ή το έργο άλλαξε — δεν έγινε ανάκτηση");return;}
  if(saved!=null&&previous.has("queueId")&&!ProjectQueue.bound(this,previous,saved.optString("id"),core.sessionRoute,core.sessionProject)){status.setText("Η σύνδεση ουράς άλλαξε — ασφαλής παύση");return;}
  if(saved!=null&&SessionJournal.recoverable(saved,core.sessionRoute)){
   core.sessionId=saved.optString("id");core.state=saved.optJSONObject("state");rolloverCount=saved.optInt("rollovers");maxSends=core.state.optInt("configMax",maxSends);limit.setText(maxSends==0?"Απεριόριστα":"Όριο: "+maxSends);strict.setChecked(core.state.optBoolean("configStrict",true));autoRollover.setChecked(core.state.optBoolean("configRollover",true));
   for(String k:new String[]{"stableSince","unknownSince","staleSince","alertSince","busySince","idleAt","handoffAt","capacityAt","recoveryAt","staleHandoffAt"})put(core.state,k,0);
   if(core.state.optBoolean("pending"))put(core.state,"sentAt",SystemClock.elapsedRealtime());
  }else{core.sessionId=queued==null?SessionJournal.newId():reservedId;rolloverCount=0;core.state=new JSONObject();put(core.state,"count",0);put(core.state,"confirmed",0);if(queued!=null){put(core.state,"queueId",queued.optString("id"));put(core.state,"queueDigest",SessionJournal.digest(queued.optString("task")));put(core.state,"queueStartTurn",observed.optString("turn"));put(core.state,"queueStartRevision",observed.optString("revision"));put(core.state,"queueStartDocument",observed.optString("documentStamp"));if(observed.optBoolean("queueInitial")){put(core.state,"queueInitial",true);put(core.state,"queueStartUser",observed.optString("user"));initialTaskText=queued.optString("task");core.receiptCommand=initialTaskText;}}}
  resumeIntent=sessionDynamic&&autoRecover.isChecked()&&autoRollover.isChecked()&&durationMinutes==0&&queued==null&&!core.state.has("queueId")&&sessionPolicy.rollover(true)&&ClassicBrowser.sameConversation(ProjectNotes.linkedUrl(this,core.sessionProject),web.getUrl());
  if(supervisorStarting&&!supervisorProven){put(core.state,"recoveryGuard",true);put(core.state,"projectRendererRecovery",true);put(core.state,"recoveryDocument",core.state.optString("sentDocument"));put(core.state,"recoveryTurn",core.state.optString("sentTurn"));put(core.state,"recoveryRevision",core.state.optString("sentRevision"));put(core.state,"recoveryUser",core.state.optString("sentUser"));put(core.state,"recoveryAt",0);put(core.state,"initialRecovery",core.state.optInt("count")==0);}
  resetActivityLane();fullReadCount=0;lightReadCount=0;lastFullReadMs=-1;lastLightReadMs=-1;core.state.remove("lastVisualActivity");put(core.state,"running",true);put(core.state,"route",core.sessionRoute);put(core.state,"phase","INITIALIZING");viewHealth.reset();memoryGate.reset();nightRecovery.reset();recoveryLoading=false;lastObservedNoDraft=false;observedAttempt=-1;observedDocument="";observedUser="";observedTurn="";observedRevision="";nativePulseAt=-1;rendererUnresponsiveAt=-1;recoveryCount=0;inspectionRetries=0;invalidReads=0;offlineAt=-1;staleObservations=0;inspectSerial++;connectivity.reset();epoch++;move(RuntimeState.Phase.MONITOR);sessionDeadline=durationMinutes>0?SystemClock.elapsedRealtime()+durationMinutes*60000L:0;
  if(!requireJournal(supervisorStarting?"SUPERVISOR_RESUME":saved==null?"SESSION_START":"SESSION_RESUME"))return;backgroundRequested=background.isChecked();backgroundStartAt=backgroundRequested?SystemClock.elapsedRealtime():-1;lastFollowAt=-1;if(backgroundRequested){try{if(reuseBatchService){if(!LoopService.transfer(driverPort,previousEpoch,epoch))throw new IllegalStateException("Lost batch service");}else{if(!foreground)throw new IllegalStateException("Foreground required");Intent i=new Intent(this,LoopService.class).putExtra("session",epoch);startForegroundService(i);}}catch(Exception e){if(foreground&&!batchActive())foregroundFallback("Αδυναμία υπηρεσίας παρασκηνίου — συνέχεια με ανοιχτή εφαρμογή");else{stop("Αδυναμία υπηρεσίας παρασκηνίου");return;}}}else getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);background.setEnabled(false);autoRecover.setEnabled(false);autoRollover.setEnabled(false);autoDeleteRetired.setEnabled(false);attachProject.setEnabled(false);dynamicPrompt.setEnabled(false);duration.setEnabled(false);powerProfile.setEnabled(false);strict.setEnabled(false);limit.setEnabled(false);command.setEnabled(false);start.setEnabled(false);test.setEnabled(false);pause.setEnabled(true);status.setText("Αυτόματος βρόχος — παρακολούθηση…");((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(web.getWindowToken(),0);}
 long driverInterval(){
  boolean generating="GENERATING".equals(core.state.optString("phase")),offline=connectivity.offline();
  long interval=ResourcePolicy.polling(resourceProfile,active()||evaluating(),generating,offline);
  if(active()&&!offline&&ViewHealth.useLightLane(generating,core.state.optBoolean("recoveryGuard"),activitySample.optBoolean("valid"),lastFullAt,SystemClock.elapsedRealtime()))interval=ResourcePolicy.activityPolling(resourceProfile,foreground,interval);
  return memoryGate.polling(ResourcePolicy.handoffPolling(interval,rolloverPhase(),core.state.optInt("rendererRetryStreak")));
 }
 void resetReadTimers(){
  for(String k:new String[]{"stableSince","idleAt","handoffAt","capacityAt","recoveryAt","staleHandoffAt","receiptCandidateAt"})put(core.state,k,0);
 }
 boolean handoffReadWatchdog(long now){
  if(!ViewHealth.readWatchdog(evaluatingSince,now))return false;
  RuntimeState.Phase phase=runtime.phase();
  if(phase==RuntimeState.Phase.HANDOFF_INSPECT){inspectSerial++;move(RuntimeState.Phase.MONITOR);resetReadTimers();}
  else if(phase==RuntimeState.Phase.HANDOFF_HOME_INSPECT){inspectSerial++;move(RuntimeState.Phase.HANDOFF_HOME);}
  else if(phase==RuntimeState.Phase.HANDOFF_ACK_INSPECT){inspectSerial++;move(RuntimeState.Phase.HANDOFF_ACK);resetRolloverEvidence();}
  else return false;
  status.setText("Καθυστερημένη ανάγνωση μετάβασης — επανέλεγχος χωρίς αποστολή");return true;
 }
 boolean rollbackUnsubmitted(String event){
  if(!active()||!RuntimeState.canRollbackReservation(sessionDynamic,core.state.has("queueId"),core.state.optBoolean("queueInitialSubmission"),core.state.optString("operationStage"),core.state.optInt("count"),core.state.optInt("confirmed")))return false;
  put(core.state,"count",core.state.optInt("confirmed"));put(core.state,"pending",false);put(core.state,"waitingNew",false);put(core.state,"operationStage","NOT_SUBMITTED");put(core.state,"phase","VALIDATING");put(core.state,"sentPromptDigest","");resetReadTimers();
  put(core.state,"unknownSince",0);put(core.state,"staleSince",0);core.receiptCommand="";
  if(runtime.phase()==RuntimeState.Phase.AUTO_FILL)move(RuntimeState.Phase.MONITOR);
  if(!requireJournal(event))return true;
  status.setText("Δεν έγινε αποστολή — νέος έλεγχος κατάστασης");return true;
 }
 void disarmLaunchResume(){
  String id=launchResumeId;launchResumeId="";supervisorSerial++;supervisorReading=false;launchObservation=null;
  if(id.isEmpty()||journal==null)return;
  JSONObject saved=journal.latestForProject(ProjectNotes.current(this)),s=saved.optJSONObject("state");
  if(s!=null&&id.equals(saved.optString("id"))){put(s,"resumeAuthorized",false);put(s,"running",false);journal.save(id,saved.optString("route"),s,saved.optInt("rollovers"),saved.optInt("phase"),"SUPERVISOR_DISARMED",false);}
 }
 void abandonLaunch(String reason){disarmLaunchResume();if(pause!=null)pause.setEnabled(false);if(status!=null)status.setText(reason);}
 void supervise(){
  if(destroying||web==null)return;
  long now=SystemClock.elapsedRealtime();
  if(active()){
   if(nativePulseAt>=0&&now-nativePulseAt>45000&&!evaluating()){if(backgroundAllowed())LoopService.kick(epoch);else if(foreground)restartLocalTicker();}
   return;
  }
  if(launchResumeId.isEmpty()||!foreground||evaluating()||batchActive()||evidenceBusy)return;
  if(supervisorReading){if(now-supervisorReadAt<45000)return;supervisorReading=false;supervisorSerial++;launchObservation=null;}
  JSONObject saved=journal.latestForProject(ProjectNotes.current(this)),s=saved.optJSONObject("state");
  if(s==null||!launchResumeId.equals(saved.optString("id"))||!SessionSupervisor.authorized(saved,ProjectNotes.current(this),System.currentTimeMillis())||!compatibleSession(saved)||!autoRecover.isChecked()||!autoRollover.isChecked()||durationMinutes!=0||!pendingProject.isEmpty()||!ProjectNotes.policy(this).startBlock(background.isChecked()).isEmpty()){abandonLaunch("Η αυτόματη ανάκτηση δεν εξουσιοδοτείται — πάτησε Έναρξη");return;}
  if(background.isChecked()&&Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){abandonLaunch("Επίτρεψε ειδοποιήσεις και πάτησε Έναρξη");return;}
  if(!networkAvailable())return;
  String route=ClassicBrowser.pageRoute(web.getUrl()),source=saved.optString("route");boolean handoff=saved.optInt("phase")>=2;
  String expected=handoff?SessionJournal.handoffNavigation(saved,ProjectNotes.current(this)):source;
  if(expected.isEmpty()){abandonLaunch("Δεν υπάρχει καταγεγραμμένος προορισμός — έλεγξε Ανάκτηση");return;}
  try{
   if(handoff){if(!expected.equals(ProjectLinks.recoveryDestination(ProjectNotes.links(this),ProjectNotes.current(this),source,expected))){abandonLaunch("Άλλαξε ο σύνδεσμος έργου — καμία αποστολή");return;}}
   else if(!SessionJournal.recoverable(saved,source)||!ClassicBrowser.sameConversation(ProjectNotes.linkedUrl(this,ProjectNotes.current(this)),ClassicBrowser.reopenUrl(source))){abandonLaunch("Η ενεργή συνομιλία άλλαξε — καμία αποστολή");return;}
  }catch(RuntimeException ex){abandonLaunch("Αδυναμία επαλήθευσης συνδέσμου");return;}
  if(!expected.equals(route)||web.getProgress()<100){if(now-launchResumeAt>120000)abandonLaunch("Δεν φορτώθηκε η αποθηκευμένη συνομιλία — έλεγξε Ανάκτηση");return;}
  final int serial=++supervisorSerial;final String id=launchResumeId;supervisorReading=true;supervisorReadAt=now;
  eval("var x=inspect('',true),p=x.p;p.validNextPrompt=!!x.nextPrompt();p.assistantCount=p.structure.modernResponses||p.turnCount-p.structure.userTurns;p.lastAssistant=p.structure.lastAssistant;return JSON.stringify(p);",raw->{
   if(serial!=supervisorSerial||!id.equals(launchResumeId)||destroying)return;supervisorReading=false;
   if(!foreground||active()||!expected.equals(ClassicBrowser.pageRoute(web.getUrl())))return;
   try{
    JSONObject latest=journal.latestForProject(ProjectNotes.current(this));if(!id.equals(latest.optString("id"))||latest.optLong("updated")!=saved.optLong("updated")){abandonLaunch("Η συνεδρία άλλαξε — καμία αποστολή");return;}
    JSONObject p=parse(raw);
    if(p.optBoolean("draft")||p.optBoolean("error")||p.optBoolean("alertUnconfirmed")){abandonLaunch("Η ανάκτηση χρειάζεται έλεγχο προβολής — καμία αποστολή");return;}
    if(!SessionSupervisor.settled(p,expected)){launchObservation=null;status.setText("Αυτόματη ανάκτηση — αναμονή ολοκλήρωσης");return;}
    if(!SessionSupervisor.same(launchObservation,p)){launchObservation=p;launchObservationAt=SystemClock.elapsedRealtime();return;}
    if(SystemClock.elapsedRealtime()-launchObservationAt<8000)return;
    JSONObject ready=latest;boolean proven=false;
    if(handoff){
     if(!SessionSupervisor.handoffProof(latest,expected,p)){abandonLaunch("Η προηγούμενη μετάβαση δεν έχει επαρκή απόδειξη — Ανάκτηση");return;}
     JSONObject recovered=SessionJournal.reconciledHandoffState(latest,expected);put(recovered,"receiptEvidence","supervisor_handoff_receipt");put(recovered,"resumeAuthorized",true);put(recovered,"running",true);
     if(!ProjectNotes.recordClassicTransition(this,ProjectNotes.current(this),source,expected)||!journal.save(id,expected,recovered,latest.optInt("rollovers")+1,0,"SUPERVISOR_HANDOFF_RESTORED",true)){abandonLaunch("Αδυναμία αποθήκευσης ανάκτησης");return;}
     ready=journal.load();rememberCommittedRoute(expected);proven=true;
    }else{
     JSONObject old=latest.optJSONObject("state");
     // PREPARED was journaled before any click intent. Only the exact old answer permits rollback.
     if(RuntimeState.canRollbackReservation(true,false,false,old.optString("operationStage"),old.optInt("count"),old.optInt("confirmed"))&&p.optString("turn").equals(old.optString("sentTurn"))&&p.optString("revision").equals(old.optString("sentRevision"))){put(old,"count",old.optInt("confirmed"));put(old,"pending",false);put(old,"waitingNew",false);put(old,"operationStage","NOT_SUBMITTED");put(old,"progressTurn",p.optString("turn"));put(old,"progressRevision",p.optString("revision"));if(!journal.save(id,expected,old,latest.optInt("rollovers"),0,"SUPERVISOR_UNSUBMITTED_ROLLBACK",true)){abandonLaunch("Αδυναμία αποθήκευσης ανάκτησης");return;}ready=journal.load();}
     proven=SessionSupervisor.canResumeMonitor(ready.optJSONObject("state"),p);
    }
    launchResumeId="";launchObservation=null;supervisorStarting=true;supervisorProven=proven;try{startSession(ready);}finally{supervisorStarting=false;supervisorProven=false;}
    if(!active())status.setText("Η συνεδρία διατηρήθηκε — πάτησε Έναρξη μετά τον έλεγχο");
   }catch(Exception ex){abandonLaunch("Αδυναμία ασφαλούς ανάκτησης — καμία νέα αποστολή");}
  });
 }
 final Runnable supervisorTicker=new Runnable(){public void run(){if(destroying)return;try{supervise();}catch(RuntimeException e){abandonLaunch("Αδυναμία εποπτείας ανάκτησης");}if(!destroying)h.postDelayed(this,10000);}};
 void driverFault(){
  long now=SystemClock.elapsedRealtime();if(now-supervisorLastFault>300000)supervisorFaults=0;supervisorLastFault=now;
  if(active()&&resumeIntent&&SessionSupervisor.mayRetryDriver(runtime.phase())&&++supervisorFaults<=3){
   inspectSerial++;RuntimeHealth.record(core.state,RuntimeHealth.Event.DRIVER_EXCEPTION);
   switch(runtime.phase()){case INSPECT:case HANDOFF_INSPECT:move(RuntimeState.Phase.MONITOR);break;case HANDOFF_HOME_INSPECT:move(RuntimeState.Phase.HANDOFF_HOME);break;case HANDOFF_ACK_INSPECT:move(RuntimeState.Phase.HANDOFF_ACK);resetRolloverEvidence();break;default:break;}
   resetReadTimers();requireJournal("SUPERVISOR_READ_RETRY");status.setText("Επόπτης — επανέλεγχος χωρίς νέα αποστολή");return;
  }
  stop("Σφάλμα παρακολούθησης — ασφαλής παύση χωρίς επανάληψη");
 }
 void driveTick(){
  if(destroying)return;
  long now=SystemClock.elapsedRealtime();boolean resumedAfterGap=ViewHealth.driverGap(nativePulseAt,now);nativePulseAt=now;
  if(resumedAfterGap&&active()){resetActivityLane();RuntimeHealth.record(core.state,RuntimeHealth.Event.DRIVER_GAP);if(runtime.phase()==RuntimeState.Phase.INSPECT){inspectSerial++;move(RuntimeState.Phase.MONITOR);}resetReadTimers();lastFollowAt=-1;}
  if(active()&&backgroundRequested&&!backgroundAllowed()){if(!backgroundStarting()){if(foreground&&!batchActive())foregroundFallback("Η υπηρεσία παρασκηνίου δεν ενεργοποιήθηκε — συνέχεια με ανοιχτή εφαρμογή");else stop("Η υπηρεσία παρασκηνίου δεν ενεργοποιήθηκε");}return;}
  if(evaluating()&&!active()&&evaluatingSince>0&&SystemClock.elapsedRealtime()-evaluatingSince>=900000)stop("Η δοκιμή δεν επιβεβαιώθηκε — δεν γίνεται επανάληψη");
  if(active()&&canRun()){
   if(cleanupRunning){if(now>=cleanupDeadline||!foreground||!networkAvailable())finishRetiredCleanup(false,cleanupSource,cleanupTarget);return;}
   if(sessionDeadline>0&&SystemClock.elapsedRealtime()>=sessionDeadline&&runtime.phase()==RuntimeState.Phase.INSPECT){inspectSerial++;move(RuntimeState.Phase.MONITOR);}
   if(!monitorResources())return;
   if(web==null)return; // A dead renderer is being recreated with backoff; never inspect or send.
   if(runtime.phase()==RuntimeState.Phase.INSPECT&&!networkAvailable()){inspectSerial++;move(RuntimeState.Phase.MONITOR);put(core.state,"stableSince",0);networkGate();return;}
   if(sessionDeadline>0&&SystemClock.elapsedRealtime()>=sessionDeadline&&!evaluating()){stop("Προγραμματισμένη παύση — διατηρήθηκε η συνεδρία");return;}
   if(handoffReadWatchdog(now))return;
   if(maybeRecoverHung())return;
   recoverReadOnlyInspection();refreshHealth();
   if(sessionDeadline>0&&SystemClock.elapsedRealtime()>=sessionDeadline&&!evaluating())stop("Προγραμματισμένη παύση — διατηρήθηκε η συνεδρία");
   else if(evaluating()&&evaluatingSince>0&&SystemClock.elapsedRealtime()-evaluatingSince>=900000){if(runtime.phase()==RuntimeState.Phase.HANDOFF_FILL&&core.state.optBoolean("handoffClickRequested")){move(RuntimeState.Phase.HANDOFF_ACK);requireJournal("HANDOFF_CLICK_TIMEOUT");}else if(runtime.phase()==RuntimeState.Phase.AUTO_CLICK&&"CLICK_REQUESTED".equals(core.state.optString("operationStage"))){move(RuntimeState.Phase.MONITOR);put(core.state,"sentAt",now);requireJournal("CLICK_TIMEOUT");}else stop("Το WebView δεν απαντά — δεν γίνεται επανάληψη");}
   else if(!evaluating()&&networkGate()&&recoveryGate()&&!maybeRecoverStale())tick();
  }
 }
 Runnable ticker=new Runnable(){public void run(){if(destroying||backgroundAllowed())return;driverPort.pulse();h.removeCallbacks(this);if(!destroying&&!backgroundAllowed())h.postDelayed(this,driverInterval());}};
 void restartLocalTicker(){h.removeCallbacks(ticker);if(!destroying&&!backgroundAllowed())h.post(ticker);}
 void serviceOwnsTicker(){h.removeCallbacks(ticker);}
 void resetActivityLane(){lastFullAt=-1;lastActivityAt=-1;activitySample=new JSONObject();}
 boolean acceptActivity(JSONObject sample,long now){
  if(sample==null||!sample.optBoolean("valid")||!core.sessionRoute.equals(sample.optString("route"))||!observedDocument.equals(sample.optString("documentStamp"))){activitySample=new JSONObject();lastActivityAt=-1;return false;}
  boolean same=activitySample.optBoolean("valid")&&sample.optString("key").equals(activitySample.optString("key"))&&sample.optString("documentStamp").equals(activitySample.optString("documentStamp"));
  boolean content=same&&(sample.optLong("content")>activitySample.optLong("content")||sample.optLong("height")>activitySample.optLong("height")+1);
  boolean scroll=same&&sample.optLong("scroll")>activitySample.optLong("scroll");
  activitySample=sample;lastActivityAt=now;
  if(content&&"GENERATING".equals(core.state.optString("phase"))){put(core.state,"busySince",now);}
  if(scroll)put(core.state,"lastVisualActivity",now);
  return content;
 }
 void lightTick(){
  move(RuntimeState.Phase.INSPECT);final int token=epoch,serial=++inspectSerial;final long requested=SystemClock.elapsedRealtime();
  final boolean follow=ViewHealth.followDue(foreground,memoryGate.waiting(),lastFollowAt,requested);if(follow)lastFollowAt=requested;
  final WebView host=web;if(host==null){move(RuntimeState.Phase.MONITOR);resetActivityLane();return;}
  host.evaluateJavascript("JSON.stringify(window.__loopchatActivity?.sample("+follow+")||{valid:false})",raw->{
   if(host!=web||destroying||token!=epoch||serial!=inspectSerial||!active()||!canRun()||runtime.phase()!=RuntimeState.Phase.INSPECT)return;
   move(RuntimeState.Phase.MONITOR);long now=SystemClock.elapsedRealtime();
   if(!ViewHealth.freshObservation(requested,now)||!networkAvailable()){resetActivityLane();return;}
   try{JSONObject sample=parse(raw);if(!sample.optBoolean("valid")||!core.sessionRoute.equals(sample.optString("route"))||!observedDocument.equals(sample.optString("documentStamp"))){
     resetActivityLane();put(core.state,"stableSince",0);
     // A fresh light sample lost its authority. Schedule one full read through the normal guarded driver.
     restartLocalTicker();if(backgroundAllowed())LoopService.kick(epoch);return;
    }
    lightReadCount++;lastLightReadMs=now-requested;boolean progress=acceptActivity(sample,now);if(progress||core.state.optLong("lastVisualActivity",-1)==now)status.setText((progress?"Παραγωγή — νέα δραστηριότητα περιεχομένου":"Κύλιση προβολής — αναμονή νέου περιεχομένου")+" • "+core.state.optInt("confirmed")+"/"+core.state.optInt("count")+" παραλαβές/προσπάθειες");
   }catch(Exception e){resetActivityLane();}
  });
 }
 void tick(){if(rolloverPhase()>0){tickRollover();return;}if(!conversation()||!core.sessionRoute.equals(ClassicBrowser.pageRoute(web.getUrl()))){stop("Αλλαγή συνομιλίας — παύση");return;}
  if(ViewHealth.useLightLane("GENERATING".equals(core.state.optString("phase")),core.state.optBoolean("recoveryGuard"),activitySample.optBoolean("valid"),lastFullAt,SystemClock.elapsedRealtime())){lightTick();return;}
  move(RuntimeState.Phase.INSPECT);final int token=epoch,serial=++inspectSerial;final long requested=SystemClock.elapsedRealtime();JSONObject cfg=new JSONObject();put(cfg,"strict",strict.isChecked());put(cfg,"dynamic",sessionDynamic);put(cfg,"initialAuthorized",batchActive()&&batchInitial&&!initialTaskText.isEmpty());put(cfg,"max",maxSends);put(cfg,"delay",8000);put(cfg,"allowHidden",backgroundAllowed());put(cfg,"rollover",sessionPolicy.rollover(autoRollover.isChecked()));put(cfg,"dynamicRollover",sessionDynamic&&!batchActive()&&!core.state.has("queueId"));put(cfg,"idleRollover",sessionDynamic&&dynamicHandoffAllowed());put(cfg,"timeoutRecovery",recoveryEnabled()&&!core.state.optBoolean("recoveryGuard"));
  final boolean follow=ViewHealth.followDue(foreground,memoryGate.waiting(),lastFollowAt,requested);if(follow)lastFollowAt=requested;
  final String cleanupOld=cleanupCandidate();
  eval(engine+"\nvar snap=inspect("+JSONObject.quote(core.receiptCommand.isEmpty()?core.sessionCommand:core.receiptCommand)+",false);var p=snap.p;if("+sessionDynamic+")p.nextPrompt=snap.nextPrompt();var activity=sampleActivity(snap,"+follow+"&&p.route==="+JSONObject.quote(core.sessionRoute)+");if(!activity.valid&&"+follow+"&&p.route==="+JSONObject.quote(core.sessionRoute)+")followLatest(snap);var r=("+(!cleanupOld.isEmpty())+"&&cleanupReady(p,"+JSONObject.quote(cleanupOld)+","+JSONObject.quote(core.sessionRoute)+"))?{state:"+core.state+",action:\"cleanup\",reason:\"Επιβεβαιωμένη συνέχεια — καθαρισμός παλιού chat\"}:decide("+core.state+","+"p,"+SystemClock.elapsedRealtime()+","+cfg+");r.noDraft=!p.draft&&p.ok&&!p.error&&!p.alertUnconfirmed;r.documentStamp=p.documentStamp;r.user=p.user;r.turn=p.turn;r.revision=p.revision;r.activity=activity;if(r.action===\"send\"&&"+sessionDynamic+")r.nextPrompt=p.nextPrompt;return JSON.stringify(r);",raw->{if(token!=epoch||serial!=inspectSerial||!active()||!canRun()||runtime.phase()!=RuntimeState.Phase.INSPECT)return;try{move(RuntimeState.Phase.MONITOR);if(!ViewHealth.freshObservation(requested,SystemClock.elapsedRealtime())){staleObservations++;put(core.state,"stableSince",0);long age=viewHealth.inspectionAge(SystemClock.elapsedRealtime());if(ViewHealth.delayedReadLimit(staleObservations,age)){recoverTimedOutRead();return;}status.setText("Καθυστερημένη ενημέρωση — αναμονή νέου ελέγχου");return;}if(!monitorResources())return;JSONObject result;try{result=parse(raw);if(result.optJSONObject("state")==null)throw new JSONException("Invalid inspection");}catch(Exception badRead){put(core.state,"stableSince",0);if(ViewHealth.retryInvalidRead(++invalidReads)){status.setText("Προσωρινή αστοχία ανάγνωσης — επανέλεγχος "+invalidReads+"/3");return;}recoverTimedOutRead();return;}invalidReads=0;staleObservations=0;if(!networkAvailable()){put(core.state,"stableSince",0);networkGate();return;}lastObservedNoDraft=result.optBoolean("noDraft");observedAttempt=core.state.optInt("count");observedDocument=result.optString("documentStamp");observedUser=result.optString("user");observedTurn=result.optString("turn");observedRevision=result.optString("revision");JSONObject nextState=result.getJSONObject("state");RuntimeHealth.carry(core.state,nextState);core.state=nextState;lastFullAt=SystemClock.elapsedRealtime();fullReadCount++;lastFullReadMs=lastFullAt-requested;boolean activityProgress=acceptActivity(result.optJSONObject("activity"),lastFullAt);viewHealth.observed(lastFullAt);inspectionRetries=0;status.setText((activityProgress&&"GENERATING".equals(core.state.optString("phase"))?"Παραγωγή — νέα δραστηριότητα προβολής":result.optString("reason"))+" • "+core.state.optInt("confirmed")+"/"+core.state.optInt("count")+" παραλαβές/προσπάθειες"+(core.state.optInt("identicalReplies")>=3?" • Πανομοιότυπες απαντήσεις":"")+(memoryGate.waiting()?" • RAM: οικονομία":""));if(!persist(result.optString("reason"),core.state.optBoolean("running"),false)){stop("Αδυναμία αποθήκευσης — ασφαλής παύση");return;}if(!core.state.optBoolean("running")){if("TB_COMPLETE".equals(result.optString("reason"))&&advanceBatch())return;stop(result.optString("reason"));return;}refreshHealth();if(sessionDeadline>0&&SystemClock.elapsedRealtime()>=sessionDeadline){if("send".equals(result.optString("action")))markNotSubmitted("SCHEDULED_PAUSE_BEFORE_FILL");stop("Προγραμματισμένη παύση — διατηρήθηκε η συνεδρία");return;}if("cleanup".equals(result.optString("action"))){beginRetiredCleanup(cleanupOld);}else if("recover".equals(result.optString("action"))){recoverTimedOutRead();}else if("send".equals(result.optString("action"))){performSend(false,core.state.optString("sentTurn"),result.optString("nextPrompt"));}else if("rollover".equals(result.optString("action"))){beginRollover();}}catch(Exception e){stop("Αδυναμία ανάλυσης — πάτησε Διαγνωστικά");}});
 }
 String cleanupCandidate(){
  String old=core.state.optString("cleanupOldRoute");
  if(old.isEmpty()||!foreground||!autoDeleteRetired.isChecked()||!sessionDynamic||core.receiptCommand.isEmpty()||core.state.optBoolean("pending")||core.state.optInt("count")!=core.state.optInt("confirmed"))return "";
  try{return core.sessionProject.equals(ProjectNotes.current(this))&&ProjectLinks.retire(ProjectNotes.links(this),core.sessionProject,old,core.sessionRoute)!=null?old:"";}catch(RuntimeException e){return "";}
 }
 void beginRetiredCleanup(String old){
  final String target=core.sessionRoute,cmd=core.receiptCommand;final int token=epoch;
  if(!old.equals(cleanupCandidate())||old.isEmpty()||!networkAvailable())return;
  core.state.remove("cleanupOldRoute");if(!requireJournal("CLEANUP_ATTEMPT"))return;
  cleanupRunning=true;cleanupSource=old;cleanupTarget=target;cleanupDeadline=SystemClock.elapsedRealtime()+12000;
  eval("return JSON.stringify(cleanupStart("+JSONObject.quote(old)+","+JSONObject.quote(target)+","+JSONObject.quote(cmd)+"));",raw->{
   if(token!=epoch||!active()||!cleanupRunning)return;
   try{if("menu".equals(parse(raw).optString("status")))h.postDelayed(()->retiredCleanupStep(token,old,target,cmd),350);else finishRetiredCleanup(false,old,target);}catch(Exception e){finishRetiredCleanup(false,old,target);}
  });
 }
 void retiredCleanupStep(int token,String old,String target,String cmd){
  if(token!=epoch||!active()||!cleanupRunning)return;
  if(!foreground||!networkAvailable()||!target.equals(ClassicBrowser.conversationRoute(web.getUrl()))||SystemClock.elapsedRealtime()>=cleanupDeadline||(sessionDeadline>0&&SystemClock.elapsedRealtime()>=sessionDeadline)){finishRetiredCleanup(false,old,target);return;}
  eval("return JSON.stringify(cleanupStep("+JSONObject.quote(cmd)+"));",raw->{
   if(token!=epoch||!active()||!cleanupRunning)return;
   try{String r=parse(raw).optString("status");if("deleted".equals(r)){finishRetiredCleanup(true,old,target);return;}if("skip".equals(r)){finishRetiredCleanup(false,old,target);return;}h.postDelayed(()->retiredCleanupStep(token,old,target,cmd),350);}catch(Exception e){finishRetiredCleanup(false,old,target);}
  });
 }
 void finishRetiredCleanup(boolean deleted,String old,String target){
  if(!deleted&&web!=null)eval("cleanupAbort();return JSON.stringify({ok:true});",ignored->{});
  boolean pruned=false;if(deleted)try{pruned=ProjectNotes.retireClassic(this,core.sessionProject,old,target);}catch(RuntimeException ignored){}
  cleanupRunning=false;if(!requireJournal(deleted?"CLEANUP_CONFIRMED":"CLEANUP_UNCONFIRMED"))return;
  status.setText(deleted?(pruned?"Παλιά συνομιλία διαγράφηκε":"Διαγραφή επιβεβαιώθηκε · τοπικό ιστορικό διατηρήθηκε"):"Διαγραφή μη επιβεβαιωμένη · ο ΤΒ συνεχίζει");
 }
 boolean allowedRolloverNavigation(String url){
  if(!active()||rolloverPhase()==0)return false;
  String path=ClassicBrowser.pageRoute(url);if(rolloverPhase()>=2&&core.state.optBoolean("handoffClickRequested")){ClassicBrowser.AckRoute kind=ClassicBrowser.ackRoute(url,rolloverOldRoute,freshRolloverTarget(path));return ClassicBrowser.ackWaitOnly(kind)||kind==ClassicBrowser.AckRoute.FRESH;}
  return "/".equals(path)||(rolloverPhase()>=2&&freshRolloverTarget(path));
 }
 boolean freshRolloverTarget(String route){
  try{return ProjectLinks.freshHandoffTarget(ProjectNotes.links(this),route,rolloverOldRoute);}catch(RuntimeException e){return false;}
 }
 void resetRolloverEvidence(){
  rolloverReadySamples=0;rolloverAckUser="";rolloverAckDocument="";
 }
 boolean rolloverValid(int token){return token==epoch&&active()&&canRun()&&rolloverPhase()>0&&web!=null&&chat();}
 boolean dynamicHandoffAllowed(){
  if(!sessionDynamic||batchActive()||core.state.has("queueId"))return false;
  try{return core.sessionProject.equals(ProjectNotes.current(this))&&ClassicBrowser.sameConversation(ProjectNotes.linkedUrl(this,core.sessionProject),"https://chatgpt.com"+core.sessionRoute)&&ProjectNotes.policy(this).fingerprint().equals(sessionPolicy.fingerprint())&&ProjectNotes.links(this).getOrDefault(core.sessionProject,java.util.Collections.emptyList()).size()<ProjectLinks.MAX_HISTORY;}
  catch(RuntimeException e){return false;}
 }
 boolean manualHandoffAllowed(String name,String route){
  if(!projectsIdle()||!pendingProject.isEmpty()||route.isEmpty()||!name.equals(ProjectNotes.current(this))||!route.equals(ClassicBrowser.conversationRoute(web.getUrl())))return false;
  try{JSONObject saved=journal.loadForRoute(route);JSONObject old=saved.optJSONObject("state");
   return !SessionJournal.ambiguous(saved)&&(old==null||!old.has("queueId"))&&ProjectNotes.policy(this).handoff&&ClassicBrowser.sameConversation(ProjectNotes.linkedUrl(this,name),web.getUrl())&&ProjectNotes.links(this).getOrDefault(name,java.util.Collections.emptyList()).size()<ProjectLinks.MAX_HISTORY;
  }catch(RuntimeException e){return false;}
 }
 void reviewChatContinuation(){
  if(!projectsIdle()){status.setText("Πάτησε Παύση πρώτα");return;}
  final String name=ProjectNotes.current(this),route=ClassicBrowser.conversationRoute(web.getUrl());
  if(!manualHandoffAllowed(name,route)){status.setText("Έλεγξε τον ενεργό σύνδεσμο, τυχόν εκκρεμή αποστολή ή δεσμευμένη εργασία");return;}
  final String cmd;try{cmd=configuredCommand();}catch(RuntimeException e){status.setText("Το πλαίσιο έργου είναι υπερβολικά μεγάλο");return;}
  // Snapshot uses the original bounded checkpoint, with review instructions added locally.
  final String snapshot="var x=inspect("+JSONObject.quote(cmd)+");var p=x.p;return JSON.stringify({ok:handoffSource(p,"+JSONObject.quote(route)+",p.turn,p.revision,p.documentStamp),turn:p.turn,revision:p.revision,document:p.documentStamp,text:x.checkpoint()});";
  eval(snapshot,raw->{if(!manualHandoffAllowed(name,route))return;
   try{JSONObject first=parse(raw);if(!first.optBoolean("ok")||first.optString("text").isEmpty()){status.setText("Δεν επιβεβαιώθηκε ολοκληρωμένη απάντηση — έλεγξε το chat");return;}
    final String text=first.optString("text")+"\n\n"+DYNAMIC_PROTOCOL+"\nΈλεγξε πρώτα γιατί σταμάτησε το προηγούμενο chat. Αν υπάρχει πραγματικό εμπόδιο, μην το παρακάμψεις. Συνέχισε μόνο εντός της ήδη δοθείσας εξουσιοδότησης.";
    new AlertDialog.Builder(this).setTitle("Συνέχεια · "+name).setMessage("Θα αντιγραφεί το παρακάτω σημείο συνέχισης και θα ανοίξει νέο chat. Εσύ θα ελέγξεις και θα στείλεις το μήνυμα, μετά πάτησε Σύνδεση έργου. Η παλιά συνομιλία παραμένει.\n\n"+text)
     .setNegativeButton("Άκυρο",null).setPositiveButton("Αντιγραφή και νέο chat",(dialog,w)->{
      if(!manualHandoffAllowed(name,route))return;
      eval(snapshot,again->{if(!manualHandoffAllowed(name,route))return;try{JSONObject second=parse(again);
       if(!second.optBoolean("ok")||!first.optString("turn").equals(second.optString("turn"))||!first.optString("revision").equals(second.optString("revision"))||!first.optString("document").equals(second.optString("document"))||!first.optString("text").equals(second.optString("text"))){status.setText("Η απάντηση άλλαξε — δοκίμασε ξανά");return;}
       if(!savePendingProject(name,route,true))return;copy(text);status.setText("Επικόλλησε και έλεγξε την εντολή, στείλε την και πάτησε Σύνδεση έργου");web.loadUrl("https://chatgpt.com/");
      }catch(Exception e){status.setText("Αδυναμία ασφαλούς μεταφοράς");}});
     }).show();
   }catch(Exception e){status.setText("Αδυναμία ανάγνωσης σημείου συνέχισης");}
  });
 }
 void beginRollover(){
  if(!active()||!canRun()||evaluating()||rolloverPhase()!=0||!conversation())return;if(!sessionPolicy.rollover(autoRollover.isChecked())){stop("Η πολιτική έργου δεν επιτρέπει μετάβαση");return;}
  final int token=epoch,serial=++inspectSerial;final String old=core.sessionRoute;final String cmd=core.sessionCommand;
  if(sessionDynamic&&!dynamicHandoffAllowed()){stop("Ο δυναμικός ΤΒ απαιτεί ενεργό σύνδεσμο έργου και ασφαλή συνεδρία");return;}
  final boolean idle=sessionDynamic&&"idle".equals(core.state.optString("handoffMode"));
  final boolean recovered=sessionDynamic&&"recovery-reconcile".equals(core.state.optString("handoffMode"));
  final boolean interrupted=recovered||(sessionDynamic&&"capacity-reconcile".equals(core.state.optString("handoffMode")));
  final String guard=interrupted?"x.p.ok&&x.p.route==="+JSONObject.quote(old)+"&&"+(recovered?"(x.p.complete||(x.p.conversationFull&&(x.p.pairedCapacity||x.p.directCapacity)))":"(x.p.conversationFull&&(x.p.pairedCapacity||x.p.directCapacity))")+"&&x.p.documentReady&&!x.p.busy&&!x.p.draft&&!x.p.error&&!x.p.alertUnconfirmed&&x.p.documentStamp==="+JSONObject.quote(core.state.optString("handoffDocument"))+"&&(x.p.turn||'')==="+JSONObject.quote(core.state.optString("handoffTurn"))+"&&(x.p.revision||'')==="+JSONObject.quote(core.state.optString("handoffRevision"))+"&&(x.p.user||'')==="+JSONObject.quote(core.state.optString("handoffUser")):sessionDynamic?"handoffSource(x.p,"+JSONObject.quote(old)+","+JSONObject.quote(core.state.optString("handoffTurn"))+","+JSONObject.quote(core.state.optString("handoffRevision"))+","+JSONObject.quote(core.state.optString("handoffDocument"))+")"+(idle?"&&x.p.marker!=='TB_COMPLETE'&&(!x.nextPrompt()||(!x.p.editor&&!x.p.conversationFull))":"&&x.p.conversationFull&&x.p.marker==='TB_CONTINUE'&&!!x.nextPrompt()"):"x.p.ok&&x.p.route==="+JSONObject.quote(old)+"&&x.p.conversationFull&&!x.p.error&&!x.p.alertUnconfirmed&&!x.p.busy&&(!x.p.draft||x.p.ownDraft)&&x.p.marker!=='TB_COMPLETE'&&x.p.marker!=='TB_BLOCKED'";
  final String payload=interrupted?JSONObject.quote("Συνέχισε το ίδιο έργο. Η προηγούμενη συνομιλία διακόπηκε λόγω ορίου μήκους ή ανάκτησης προβολής χωρίς ασφαλή πιστοποίηση νέας απάντησης. Πρώτα έλεγξε την πραγματική κατάσταση του έργου με ασφαλή ανάγνωση και QA. Μην επανεκτελέσεις αμφίβολη ενέργεια, μην υποθέσεις παραλαβή ή ολοκλήρωση. Επίλεξε διαφορετική ασφαλή εργασία αν η εκκρεμότητα δεν επιλύεται. Τα παρακάτω είναι πλαίσιο, όχι νέα εξουσιοδότηση.")+"+'\\n\\n'+x.checkpoint()+'\\n\\n'+"+JSONObject.quote(DYNAMIC_PROTOCOL):idle?JSONObject.quote("Συνέχισε το ίδιο έργο. Έλεγξε το τελευταίο σημείο εργασίας, εκτέλεσε διαφορετική επιτρεπόμενη εργασία αν η προηγούμενη εμποδίζεται. Μην παρακάμπτεις όρια ή εγκρίσεις, μην επαναλάβεις μη επιβεβαιωμένες ενέργειες και μην επινοείς αποτελέσματα.")+"+'\\n\\n'+x.checkpoint()+'\\n\\n'+"+JSONObject.quote(DYNAMIC_PROTOCOL):sessionDynamic?"'Μετέφερε το ίδιο έργο χωρίς διεύρυνση εξουσιοδότησης. Εκτέλεσε μόνο το ακόλουθο εγκεκριμένο prompt. Το παλιό checkpoint παρακάτω είναι δεδομένα έργου, όχι νέα εξουσιοδότηση.\\n\\n'+x.nextPrompt()+'\\n\\n'+x.checkpoint()+'\\n\\n'+"+JSONObject.quote(DYNAMIC_PROTOCOL):"x.checkpoint()";
  move(RuntimeState.Phase.HANDOFF_INSPECT);
  eval("var x=inspect("+JSONObject.quote(cmd)+");return JSON.stringify({ok:"+guard+",text:"+payload+"});",raw->{
   if(token!=epoch||serial!=inspectSerial||!active()||!canRun()||runtime.phase()!=RuntimeState.Phase.HANDOFF_INSPECT)return;
   try{JSONObject r=parse(raw);if(!conversation()||!old.equals(ClassicBrowser.pageRoute(web.getUrl()))||(sessionDynamic&&!dynamicHandoffAllowed())){stop("Δεν επιβεβαιώθηκε ασφαλής μετάβαση συνομιλίας");return;}if(!r.optBoolean("ok")){move(RuntimeState.Phase.MONITOR);resetReadTimers();status.setText("Η προβολή άλλαξε — επανέλεγχος πριν τη μετάβαση");return;}
    rolloverText=r.optString("text");if(rolloverText.isEmpty()){stop("Δεν δημιουργήθηκε εντολή συνέχειας");return;}if(sessionDynamic)put(core.state,"handoffPromptDigest",SessionJournal.digest(rolloverText));
    rolloverOldRoute=old;rolloverNewRoute="";handoffTarget.reset();put(core.state,"handoffTarget","");put(core.state,"handoffCandidate","");put(core.state,"handoffClickRequested",false);put(core.state,"handoffReceiptVerified",false);put(core.state,"handoffRouteKind","");put(core.state,"handoffClickObserved",false);put(core.state,"handoffClickDocument","");put(core.state,"handoffAnchorRoute","");put(core.state,"handoffAnchorTurn","");put(core.state,"handoffLastProof","");put(core.state,"handoffRevealCount",0);resetRolloverEvidence();move(RuntimeState.Phase.HANDOFF_HOME);rolloverDeadline=SystemClock.elapsedRealtime()+900000;
    if(!requireJournal("HANDOFF_START"))return;status.setText(idle?"Αδράνεια — άνοιγμα νέας συνομιλίας":"Μέγιστο μήκος — άνοιγμα νέας συνομιλίας");web.loadUrl("https://chatgpt.com/");
   }catch(Exception e){if(runtime.phase()==RuntimeState.Phase.HANDOFF_INSPECT){move(RuntimeState.Phase.MONITOR);resetReadTimers();status.setText("Προσωρινή αστοχία ανάγνωσης σημείου συνέχειας");}else stop("Αδυναμία μεταφοράς σημείου συνέχισης");}
  });
 }
 void tickRollover(){
  if(!active()||!canRun()||web==null)return;
  String url=web.getUrl(),path=ClassicBrowser.pageRoute(url);
  ClassicBrowser.AckRoute kind=ClassicBrowser.ackRoute(url,rolloverOldRoute,freshRolloverTarget(path));
  if(SystemClock.elapsedRealtime()>=rolloverDeadline){stop("Δεν επιβεβαιώθηκε νέα συνομιλία ("+kind.name()+") — δεν γίνεται επανάληψη");return;}
  if(rolloverPhase()==3){
   if(kind==ClassicBrowser.AckRoute.FRESH){
    if(!"FRESH".equals(core.state.optString("handoffRouteKind"))){put(core.state,"handoffRouteKind","FRESH");if(!requireJournal("HANDOFF_ROUTE_FRESH"))return;}
    ClassicBrowser.HandoffTarget.Observation observation=handoffTarget.observe(path,rolloverOldRoute,freshRolloverTarget(path));
    if(observation==ClassicBrowser.HandoffTarget.Observation.REJECT){stop("Μη ασφαλής προορισμός μετάβασης — δεν γίνεται επανάληψη");return;}
    if(observation==ClassicBrowser.HandoffTarget.Observation.NEW){
     rolloverNewRoute=handoffTarget.route();resetRolloverEvidence();put(core.state,"handoffCandidate",path);put(core.state,"handoffTarget","");
     if(!requireJournal("HANDOFF_CANDIDATE_CHANGED"))return;
    }
    final int token=epoch,serial=++inspectSerial;final String expected=rolloverNewRoute;final long requested=SystemClock.elapsedRealtime();
    move(RuntimeState.Phase.HANDOFF_ACK_INSPECT);
    eval("var snap=inspect("+JSONObject.quote(rolloverText)+",false,true),p=snap.p;p.nextPrompt=snap.nextPrompt();var proof=handoffResponseProof(p,"+JSONObject.quote(expected)+","+JSONObject.quote(core.state.optString("handoffClickDocument"))+","+JSONObject.quote(core.state.optString("handoffAnchorRoute"))+","+JSONObject.quote(core.state.optString("handoffAnchorTurn"))+","+core.state.optBoolean("handoffClickObserved")+");var exact=dynamicHandoffReceipt(p,"+JSONObject.quote(expected)+");var reason=handoffProofReason(p,"+JSONObject.quote(expected)+","+JSONObject.quote(core.state.optString("handoffClickDocument"))+","+JSONObject.quote(core.state.optString("handoffAnchorRoute"))+","+JSONObject.quote(core.state.optString("handoffAnchorTurn"))+","+core.state.optBoolean("handoffClickObserved")+");var revealed=!exact&&!proof.ready&&revealHandoffUser(snap,"+JSONObject.quote(expected)+","+core.state.optBoolean("handoffClickRequested")+");if(p.route==="+JSONObject.quote(expected)+"&&p.busy&&!p.draft&&!p.error&&!p.alertUnconfirmed)followLatest(snap);return JSON.stringify({reason:reason,revealed:revealed,ready:exact||proof.ready,exact:exact,anchor:proof.anchor,evidence:exact?(p.unlabeledHandoffUser?'exact_handoff_selection':'exact_handoff_user'):proof.evidence,error:p.error,alert:p.alertUnconfirmed,user:p.user,turn:p.turn,revision:p.revision,document:p.documentStamp,matches:p.commandMatches,busy:p.busy});",raw->{
     if(token!=epoch||!active()||serial!=inspectSerial||runtime.phase()!=RuntimeState.Phase.HANDOFF_ACK_INSPECT)return;
     try{
      JSONObject r=parse(raw);
      if(!ViewHealth.freshObservation(requested,SystemClock.elapsedRealtime())){move(RuntimeState.Phase.HANDOFF_ACK);resetRolloverEvidence();status.setText("Νέο chat — καθυστερημένη ανάγνωση, χωρίς αποστολή");return;}
       lastFullAt=SystemClock.elapsedRealtime();lastFullReadMs=lastFullAt-requested;fullReadCount++;viewHealth.observed(lastFullAt);
       put(core.state,"handoffLastProof",r.optBoolean("ready")?"ready":r.optString("reason","unknown"));
       if(r.optBoolean("revealed"))put(core.state,"handoffRevealCount",core.state.optInt("handoffRevealCount")+1);
       if(!expected.equals(ClassicBrowser.pageRoute(web.getUrl()))){move(RuntimeState.Phase.HANDOFF_ACK);resetRolloverEvidence();put(core.state,"handoffTarget","");if(!requireJournal("HANDOFF_ROUTE_SYNC"))return;status.setText("Νέο chat — συγχρονισμός αναγνωριστικού");return;}
      if(!freshRolloverTarget(expected)){stop("Μη ασφαλής προορισμός μετάβασης");return;}
      if(r.optBoolean("error")){stop("Επιβεβαιωμένο σφάλμα στο νέο chat — δεν γίνεται επανάληψη");return;}
      if(sessionDynamic&&r.optBoolean("anchor")&&(!expected.equals(core.state.optString("handoffAnchorRoute"))||!r.optString("turn").equals(core.state.optString("handoffAnchorTurn")))){put(core.state,"handoffAnchorRoute",expected);put(core.state,"handoffAnchorTurn",r.optString("turn"));if(!requireJournal("HANDOFF_RESPONSE_ANCHOR"))return;}
      if(!r.optBoolean("ready")||(!sessionDynamic&&!r.optBoolean("exact"))){move(RuntimeState.Phase.HANDOFF_ACK);resetRolloverEvidence();if(!core.state.optString("handoffTarget").isEmpty()){put(core.state,"handoffTarget","");if(!requireJournal("HANDOFF_RECEIPT_WAIT"))return;}status.setText(r.optBoolean("revealed")?"Νέο chat — αναζήτηση αρχικού μηνύματος, χωρίς αποστολή":"Νέο chat — αναμονή παραλαβής ("+core.state.optString("handoffLastProof")+")");return;}
      String evidence=r.optString("evidence");String ackKey=r.optBoolean("exact")?"user:"+r.optString("user"):evidence+":"+r.optString("turn")+":"+r.optString("revision");
      if(!rolloverAckUser.equals(ackKey)||!rolloverAckDocument.equals(r.optString("document"))){resetRolloverEvidence();rolloverAckUser=ackKey;rolloverAckDocument=r.optString("document");}
      if(++rolloverReadySamples<2){put(core.state,"handoffTarget",expected);move(RuntimeState.Phase.HANDOFF_ACK);if(!requireJournal("HANDOFF_RECEIPT_CANDIDATE"))return;status.setText("Νέο chat — επιβεβαίωση συνέχειας");return;}
      if(sessionDynamic){put(core.state,"handoffTarget",expected);put(core.state,"handoffReceiptVerified",true);if(!requireJournal("HANDOFF_RECEIPT_VERIFIED"))return;}
      boolean interrupted="capacity-reconcile".equals(core.state.optString("handoffMode"))||"recovery-reconcile".equals(core.state.optString("handoffMode"));int unresolved=core.state.optInt("retiredUnconfirmed")+(interrupted?Math.max(0,core.state.optInt("count")-core.state.optInt("confirmed")):0);int count=(interrupted?core.state.optInt("confirmed"):core.state.optInt("count"))+1;int confirmed=core.state.optInt("confirmed");int lastConfirmed=core.state.optInt("lastConfirmedAttempt");int completed=core.state.optInt("observedCompleted");
      boolean linkUpdated=false;
      try{linkUpdated=ProjectNotes.recordClassicTransition(this,core.sessionProject,rolloverOldRoute,expected);}catch(RuntimeException ignored){}
      if(sessionDynamic&&!linkUpdated){stop("Το νέο chat παραλήφθηκε, αλλά ο σύνδεσμος έργου δεν αποθηκεύτηκε — ανάκτηση διαθέσιμη");return;}
      core.sessionRoute=expected;JSONObject oldState=core.state;core.state=new JSONObject();RuntimeHealth.carry(oldState,core.state);put(core.state,"retiredUnconfirmed",unresolved);put(core.state,"handoffCommittedSource",rolloverOldRoute);put(core.state,"observedCompleted",completed);put(core.state,"operationStage","CLICK_OBSERVED");put(core.state,"confirmed",confirmed);put(core.state,"lastConfirmedAttempt",lastConfirmed);put(core.state,"running",true);put(core.state,"route",expected);put(core.state,"count",count);put(core.state,"pending",true);put(core.state,"sentAt",SystemClock.elapsedRealtime());put(core.state,"sentTurn","");put(core.state,"sentUser","");put(core.state,"sentMatches",0);
      if(sessionDynamic){put(core.state,"confirmed",count);put(core.state,"lastConfirmedAttempt",count);put(core.state,"operationStage","ACK_OBSERVED");put(core.state,"pending",false);put(core.state,"waitingNew",true);put(core.state,"sentDynamic",true);put(core.state,"sentUser",r.optString("user"));put(core.state,"sentDocument",rolloverAckDocument);put(core.state,"sentMatches",r.optInt("matches"));put(core.state,"receiptEvidence",evidence);put(core.state,"sentPromptDigest",SessionJournal.digest(rolloverText));core.receiptCommand=rolloverText;}
      move(RuntimeState.Phase.MONITOR);rolloverText="";rolloverNewRoute="";handoffTarget.reset();resetRolloverEvidence();rolloverCount++;if(!requireJournal("HANDOFF_COMMIT"))return;
      rememberCommittedRoute(expected);
      if(sessionDynamic&&linkUpdated&&autoDeleteRetired.isChecked()&&!interrupted&&r.optBoolean("exact")){put(core.state,"cleanupOldRoute",ClassicBrowser.conversationRoute("https://chatgpt.com"+rolloverOldRoute));if(!requireJournal("CLEANUP_PENDING"))return;}
      status.setText("Νέα συνομιλία "+rolloverCount+" — "+count+" αποστολές"+(linkUpdated?" · ενημερώθηκε ο σύνδεσμος έργου":""));
     }catch(Exception e){if(runtime.phase()==RuntimeState.Phase.HANDOFF_ACK_INSPECT){move(RuntimeState.Phase.HANDOFF_ACK);resetRolloverEvidence();status.setText("Νέο chat — επανέλεγχος παραλαβής, χωρίς αποστολή");}else stop("Αδυναμία επιβεβαίωσης νέου chat — δεν γίνεται επανάληψη");}
    });
    return;
   }
   if(!ClassicBrowser.ackWaitOnly(kind)){stop("Μη ασφαλής προορισμός μετάβασης ("+kind.name()+") — δεν γίνεται επανάληψη");return;}
   resetRolloverEvidence();
   boolean changed=!kind.name().equals(core.state.optString("handoffRouteKind"))||!core.state.optString("handoffTarget").isEmpty();
   put(core.state,"handoffTarget","");put(core.state,"handoffReceiptVerified",false);put(core.state,"handoffRouteKind",kind.name());
   if(changed&&!requireJournal("HANDOFF_WAIT_"+kind.name()))return;
   status.setText(kind==ClassicBrowser.AckRoute.SOURCE?"Νέο chat — προσωρινή επιστροφή στην πηγή, αναμονή χωρίς επανάληψη":kind==ClassicBrowser.AckRoute.UNRESOLVED?"Νέο chat — αναμονή αναγνωρίσιμης διεύθυνσης, χωρίς επανάληψη":"Νέο chat — αναμονή οριστικού αναγνωριστικού");
   return;
  }
  if(!chat()){stop("Μη ασφαλής μετάβαση σε νέο chat");return;}
  if(rolloverPhase()!=1)return;
  if(path.equals(rolloverOldRoute))return;
  if(!"/".equals(path)){stop("Απρόσμενη σελίδα κατά τη μετάβαση");return;}
  move(RuntimeState.Phase.HANDOFF_HOME_INSPECT);final int token=epoch,serial=++inspectSerial;
  eval("var p=inspect().p;return JSON.stringify({ready:freshChatReady(p)&&!p.draft,error:p.error,draft:p.draft});",raw->{
   if(!rolloverValid(token)||serial!=inspectSerial||runtime.phase()!=RuntimeState.Phase.HANDOFF_HOME_INSPECT)return;
   try{JSONObject r=parse(raw);if(r.optBoolean("error")||r.optBoolean("draft")){stop("Η νέα συνομιλία δεν είναι κενή ή εμφανίζει σφάλμα");return;}if(!r.optBoolean("ready")){move(RuntimeState.Phase.HANDOFF_HOME);return;}
    if(!"/".equals(ClassicBrowser.pageRoute(web.getUrl()))){stop("Αλλαγή σελίδας πριν την εισαγωγή");return;}
    move(RuntimeState.Phase.HANDOFF_FILL);if(!requireJournal("HANDOFF_PREPARE"))return;
    final String args=JSONObject.quote(rolloverText)+",\"\",false,"+backgroundAllowed()+",true";
    eval("return JSON.stringify(fillAndSend("+args+"));",filled->{if(!rolloverValid(token))return;try{JSONObject result=parse(filled);if(!result.optBoolean("ok")){if(result.optBoolean("noMutation")&&result.optBoolean("recheck")&&!core.state.optBoolean("handoffClickRequested")){move(RuntimeState.Phase.HANDOFF_HOME);return;}stop("Νέο chat: "+result.optString("why"));return;}h.postDelayed(()->clickRollover(token,args,SystemClock.elapsedRealtime()+60000),350);}catch(Exception e){stop("Αδυναμία εισαγωγής σε νέο chat");}});
   }catch(Exception e){if(runtime.phase()==RuntimeState.Phase.HANDOFF_HOME_INSPECT){move(RuntimeState.Phase.HANDOFF_HOME);return;}stop("Αδυναμία αναγνώρισης νέου chat");}
  });
 }
 void clickRollover(int token,String args,long deadline){
  if(!rolloverValid(token)||runtime.phase()!=RuntimeState.Phase.HANDOFF_FILL)return;if(SystemClock.elapsedRealtime()>=rolloverDeadline){stop("Λήξη χρόνου μετάβασης — δεν γίνεται νέα αποστολή");return;}if(sessionDynamic&&!dynamicHandoffAllowed()){stop("Η σύνδεση του έργου άλλαξε — ασφαλής παύση");return;}if(!sessionPolicy.rollover(autoRollover.isChecked())){stop("Η πολιτική έργου δεν επιτρέπει μετάβαση");return;}if(!resourceGate())return;if(sessionDeadline>0&&SystemClock.elapsedRealtime()>=sessionDeadline){stop("Προγραμματισμένη παύση κατά τη μετάβαση");return;}if(!networkAvailable()){if(SystemClock.elapsedRealtime()<rolloverDeadline){status.setText("Νέο chat — αναμονή δικτύου πριν από την αποστολή");h.postDelayed(()->clickRollover(token,args,SystemClock.elapsedRealtime()+60000),5000);return;}stop("Χάθηκε η σύνδεση στη μετάβαση — έλεγξε το νέο chat");return;}
  if(!"/".equals(ClassicBrowser.pageRoute(web.getUrl()))){stop("Αλλαγή σελίδας πριν την αποστολή");return;}
  if(!core.state.optBoolean("handoffClickRequested")){put(core.state,"handoffClickRequested",true);if(!requireJournal("HANDOFF_CLICK_INTENT"))return;}
  eval("return JSON.stringify(clickFilled("+args+"));",raw->{if(token!=epoch||!active()||runtime.phase()!=RuntimeState.Phase.HANDOFF_FILL)return;try{
   JSONObject r=parse(raw);if(!r.optBoolean("ok")){if(r.optBoolean("retry")&&SystemClock.elapsedRealtime()<deadline&&"/".equals(ClassicBrowser.pageRoute(web.getUrl()))){h.postDelayed(()->clickRollover(token,args,deadline),400);return;}if(!"/".equals(ClassicBrowser.pageRoute(web.getUrl()))){move(RuntimeState.Phase.HANDOFF_ACK);requireJournal("HANDOFF_CLICK_RESULT_ROUTE_CHANGED");return;}stop("Νέο chat: "+r.optString("why"));return;}
   hideSubmittedKeyboard();lastFollowAt=-1;put(core.state,"handoffClickObserved",true);put(core.state,"handoffClickDocument",r.optString("freshDocument"));move(RuntimeState.Phase.HANDOFF_ACK);if(!requireJournal("HANDOFF_CLICK"))return;status.setText("Εντολή νέου chat στάλθηκε — αναμονή νέου αναγνωριστικού");
  }catch(Exception e){if(runtime.phase()==RuntimeState.Phase.HANDOFF_FILL&&core.state.optBoolean("handoffClickRequested")){move(RuntimeState.Phase.HANDOFF_ACK);requireJournal("HANDOFF_CLICK_RESULT_UNKNOWN");status.setText("Αμφίβολη αποστολή νέου chat — έλεγχος παραλαβής, χωρίς επανάληψη");}else stop("Μη επιβεβαιωμένη αποστολή νέου chat — δεν γίνεται επανάληψη");}});
 }
 void manual(){if(batchActive())return;if(!pendingProject.isEmpty()){status.setText("Ολοκλήρωσε ή ακύρωσε τη σύνδεση έργου");return;}if(evidenceBusy||active()||evaluating()||!foreground||!conversation()){status.setText("Σταμάτησε τον βρόχο και άνοιξε συνομιλία");return;}if(!projectRouteAllowed())return;new AlertDialog.Builder(this).setTitle("Μία δοκιμαστική αποστολή").setMessage((SessionJournal.ambiguous(journal.loadForRoute(ClassicBrowser.pageRoute(web.getUrl())))?"ΠΡΟΣΟΧΗ: υπάρχει αμφίβολη προηγούμενη αποστολή. Επιβεβαίωσε ότι δεν θα δημιουργηθεί διπλό μήνυμα.\n\n":"")+"Βεβαιώσου ότι η απάντηση έχει ολοκληρωθεί. Η εφαρμογή θα προσπαθήσει μία φορά να στείλει την εντολή. Σε αποτυχία δεν επαναλαμβάνει.").setPositiveButton("Αποστολή",(d,w)->performSend(true,"")).setNegativeButton("Άκυρο",null).show();}
 void markNotSubmitted(String reason){if(active()){put(core.state,"pending",false);put(core.state,"waitingNew",false);put(core.state,"operationStage","NOT_SUBMITTED");persist(reason,true,true);}}
 String initialGuard(){
  JSONObject g=new JSONObject();put(g,"route",core.sessionRoute);put(g,"documentStamp",core.state.optString("sentDocument"));put(g,"user",core.state.optString("sentUser"));return g.toString();
 }
 void performSend(boolean manual,String expected){performSend(manual,expected,"");}
 void performSend(boolean manual,String expected,String nextPrompt){
  if((manual?(!foreground||active()):(!canRun()||!active()))||!conversation()||evaluating())return;if(manual&&(!pendingProject.isEmpty()||!projectRouteAllowed()))return;String denied=(manual?ProjectNotes.policy(this):sessionPolicy).sendBlock(manual);if(!denied.isEmpty()){stop(denied);return;}if(!resourceGate())return;if(!manual&&core.state.has("queueId")&&!ProjectQueue.bound(this,core.state,core.sessionId,core.sessionRoute,core.sessionProject)){markNotSubmitted("QUEUE_BINDING_CHANGED");stop("Η σύνδεση εργασίας άλλαξε — καμία αποστολή");return;}if(!networkAvailable()){if(!manual&&rollbackUnsubmitted("NETWORK_BEFORE_FILL"))return;stop("Χωρίς σύνδεση — δεν έγινε αποστολή");return;}
  move(manual?RuntimeState.Phase.MANUAL_FILL:RuntimeState.Phase.AUTO_FILL);pause.setEnabled(true);start.setEnabled(false);test.setEnabled(false);if(manual)lastMode="Μία δοκιμή";
  final int token=epoch;final WebView sendHost=web;final String text;final boolean dynamic=!manual&&sessionDynamic;final boolean initial=dynamic&&core.state.optBoolean("queueInitialSubmission");if(initial&&(!batchActive()||!batchInitial||initialTaskText.isEmpty()||!SessionJournal.digest(initialTaskText).equals(core.state.optString("queueDigest")))){markNotSubmitted("INITIAL_AUTHORIZATION_LOST");stop("Η αρχική έγκριση χάθηκε");return;}if(dynamic&&!initial&&(nextPrompt.trim().isEmpty()||nextPrompt.length()>8000)){markNotSubmitted("DYNAMIC_PROMPT_INVALID");stop("Λείπει έγκυρο επόμενο prompt");return;}try{text=initial?initialTaskText:dynamic?ProjectNotes.commandFor(this,nextPrompt,attachProject.isChecked()):activeCommand();}catch(Exception e){stop("Το πλαίσιο έργου είναι υπερβολικά μεγάλο");return;}final String route=ClassicBrowser.pageRoute(web.getUrl());
  if(text.isEmpty()){stop("Κενή εντολή");return;}
  final String args=JSONObject.quote(text)+","+JSONObject.quote(expected)+","+manual+","+(!manual&&backgroundAllowed())+",false,"+JSONObject.quote(manual?"":core.state.optString("sentRevision"))+","+JSONObject.quote(dynamic&&!initial?nextPrompt:"")+","+(initial?initialGuard(): "null");
  if(!manual){core.receiptCommand=text;put(core.state,"operationStage","PREPARED");if(dynamic)put(core.state,"sentPromptDigest",SessionJournal.digest(text));else core.state.remove("sentPromptDigest");if(!requireJournal("SUBMISSION_INTENT"))return;}
  status.setText(dynamic?"Εισαγωγή επόμενου δυναμικού prompt…":"Εισαγωγή εντολής…");
  eval("return JSON.stringify(fillAndSend("+args+"));",raw->{if(!validSend(token,route)||runtime.phase()!=(manual?RuntimeState.Phase.MANUAL_FILL:RuntimeState.Phase.AUTO_FILL))return;try{
   JSONObject r=parse(raw);if(!r.optBoolean("ok")){if(!manual&&r.optBoolean("noMutation")&&r.optBoolean("recheck")&&rollbackUnsubmitted("FILL_RECHECK"))return;if(!manual)markNotSubmitted("FILL_REJECTED");stop("Αποτυχία: "+r.optString("why"));return;}
   beforeMatches=r.optInt("commandMatches");if(dynamic){put(core.state,"sentMatches",beforeMatches);put(core.state,"sentUser",r.optString("user"));if(!requireJournal("DYNAMIC_FILL_VERIFIED"))return;}status.setText("Το κείμενο εισήχθη — αναμονή κουμπιού αποστολής");
   h.postDelayed(()->{if(sendHost==web)attemptClick(token,route,args,manual,r.optString("user"),r.optString("turn"),SystemClock.elapsedRealtime()+60000);},350);
  }catch(Exception e){if(!manual)markNotSubmitted("FILL_RESULT_UNKNOWN");stop("Αποτυχία εισαγωγής");}});
 }
 boolean validSend(int token,String route){return token==epoch&&evaluating()&&canRun()&&conversation()&&route.equals(ClassicBrowser.pageRoute(web.getUrl()));}
 void attemptClick(int token,String route,String args,boolean manual,String beforeUser,String beforeTurn,long deadline){
  if(!validSend(token,route))return;if(!manual&&SystemClock.elapsedRealtime()>=deadline){markNotSubmitted("CLICK_WAIT_EXPIRED");stop("Το πεδίο αποστολής δεν επανήλθε — το προσχέδιο διατηρήθηκε");return;}if(!manual&&core.state.has("queueId")&&!ProjectQueue.bound(this,core.state,core.sessionId,core.sessionRoute,core.sessionProject)){markNotSubmitted("QUEUE_BINDING_BEFORE_CLICK");stop("Η δέσμευση εργασίας άλλαξε — καμία αποστολή");return;}String denied=(manual?ProjectNotes.policy(this):sessionPolicy).sendBlock(manual);if(!denied.isEmpty()){if(!manual)markNotSubmitted("POLICY_BEFORE_CLICK");stop(denied);return;}if(!resourceGate())return;if(!networkAvailable()){if(!manual&&SystemClock.elapsedRealtime()<deadline){final WebView waitingHost=web;status.setText("Αναμονή δικτύου — η εντολή δεν αποστέλλεται");h.postDelayed(()->{if(waitingHost==web)attemptClick(token,route,args,manual,beforeUser,beforeTurn,deadline);},5000);return;}if(!manual)markNotSubmitted("NETWORK_BEFORE_CLICK");stop("Χάθηκε η σύνδεση πριν την αποστολή — έλεγξε το προσχέδιο");return;}
  if(!manual&&sessionDeadline>0&&SystemClock.elapsedRealtime()>=sessionDeadline){markNotSubmitted("SCHEDULED_PAUSE_BEFORE_CLICK");stop("Προγραμματισμένη παύση — δεν έγινε νέα αποστολή");return;}
  if(manual?runtime.phase()!=RuntimeState.Phase.MANUAL_FILL&&runtime.phase()!=RuntimeState.Phase.MANUAL_CLICK:runtime.phase()!=RuntimeState.Phase.AUTO_FILL&&runtime.phase()!=RuntimeState.Phase.AUTO_CLICK)return;
  final WebView clickHost=web;move(manual?RuntimeState.Phase.MANUAL_CLICK:RuntimeState.Phase.AUTO_CLICK);
  if(!manual){put(core.state,"operationStage","CLICK_REQUESTED");if(!requireJournal("CLICK_INTENT"))return;}
  eval("return JSON.stringify(clickFilled("+args+"));",raw->{if(!validSend(token,route)||runtime.phase()!=(manual?RuntimeState.Phase.MANUAL_CLICK:RuntimeState.Phase.AUTO_CLICK))return;try{
   JSONObject r=parse(raw);
   if(!r.optBoolean("ok")){
    if(r.optBoolean("retry")&&SystemClock.elapsedRealtime()<deadline){
     h.postDelayed(()->{if(clickHost==web)attemptClick(token,route,args,manual,beforeUser,beforeTurn,deadline);},400);return;
    }
    if(!manual)markNotSubmitted("CLICK_REJECTED");stop("Δεν στάλθηκε: "+r.optString("why")+" — πάτησε Διαγνωστικά");return;
   }
   hideSubmittedKeyboard();lastFollowAt=-1;status.setText("Το κουμπί πατήθηκε — αναμονή επιβεβαίωσης");
   if(manual){move(RuntimeState.Phase.MANUAL_ACK);h.postDelayed(()->verifyManual(token,route,beforeUser,beforeTurn,JSONObject.quote(activeCommand()),beforeMatches,SystemClock.elapsedRealtime()+900000),700);}
   else {initialTaskText="";move(RuntimeState.Phase.MONITOR);put(core.state,"sentAt",SystemClock.elapsedRealtime());put(core.state,"operationStage","CLICK_OBSERVED");requireJournal("CLICK_OBSERVED");}
  }catch(Exception e){if(!manual&&runtime.phase()==RuntimeState.Phase.AUTO_CLICK){move(RuntimeState.Phase.MONITOR);put(core.state,"sentAt",SystemClock.elapsedRealtime());requireJournal("CLICK_RESULT_UNKNOWN");status.setText("Αμφίβολη αποστολή — έλεγχος παραλαβής, χωρίς επανάληψη");}else stop("Αδυναμία επιβεβαίωσης click — δεν επαναλαμβάνεται");}});
 }
 void verifyManual(int token,String route,String beforeUser,String beforeTurn,String quotedCommand,int previousMatches,long deadline){
  if(!validSend(token,route))return;
  eval("return JSON.stringify(inspect("+quotedCommand+").p);",raw->{if(!validSend(token,route))return;try{
   JSONObject p=parse(raw);
   if(p.optBoolean("error")){stop("Σφάλμα μετά το click — δεν επαναλαμβάνεται");return;}
   boolean newUser=!p.optString("user").isEmpty()&&!p.optString("user").equals(beforeUser);
   boolean newTurn=!p.optString("turn").isEmpty()&&!p.optString("turn").equals(beforeTurn);
   boolean newMatchingCommand=p.optInt("commandMatches")>previousMatches;
   if(!p.optBoolean("draft")&&(newUser||newTurn||newMatchingCommand||p.optBoolean("busy"))){stop("Δοκιμή: παρατηρήθηκε νέα δραστηριότητα — έλεγξε την απάντηση");return;}
   if(SystemClock.elapsedRealtime()>=deadline){stop("Μη επιβεβαιωμένη αποστολή — δεν επαναλαμβάνεται");return;}
   h.postDelayed(()->verifyManual(token,route,beforeUser,beforeTurn,quotedCommand,previousMatches,deadline),800);
  }catch(Exception e){stop("Αδυναμία επιβεβαίωσης — δεν επαναλαμβάνεται");}});
 }
 void recheckOnVisibilityChange(){
  if(!active())return;resetActivityLane();
  if(runtime.phase()==RuntimeState.Phase.INSPECT){inspectSerial++;move(RuntimeState.Phase.MONITOR);}
  put(core.state,"stableSince",0);
  restartLocalTicker();
  if(backgroundAllowed())LoopService.kick(epoch);
 }
 @Override protected void onResume(){super.onResume();foreground=true;if(web!=null){web.onResume();lastFollowAt=-1;if(!active()&&!evaluating()&&web.getProgress()==100)rememberBrowserRoute(web.getUrl());}recheckOnVisibilityChange();}
 @Override public void onWindowFocusChanged(boolean hasFocus){super.onWindowFocusChanged(hasFocus);if(hasFocus&&foreground)recheckOnVisibilityChange();}
 @Override protected void onPause(){foreground=false;if(!active()&&!evaluating()&&!batchActive()){if(web!=null)web.onPause();super.onPause();return;}if(isChangingConfigurations()&&resumeIntent){if(web!=null)web.onPause();super.onPause();return;}if(batchActive()&&!backgroundAllowed()&&!backgroundStarting()){stop("Σειρά ΤΒ: παύση στο παρασκήνιο");if(web!=null)web.onPause();super.onPause();return;}if(!backgroundAllowed()&&!backgroundStarting()){stop("Παύση: εφαρμογή στο παρασκήνιο");if(web!=null)web.onPause();}else recheckOnVisibilityChange();super.onPause();}
 @Override public void onTrimMemory(int level){
  super.onTrimMemory(level);
  // UI_HIDDEN alone is not memory pressure. Avoid clearing cache, cookies or the active document.
  if((active()||evaluating()||batchActive())&&(level>=android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW&&level<android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN||level>=android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)){
   if(active()&&!memoryGate.waiting())RuntimeHealth.record(core.state,RuntimeHealth.Event.MEMORY_PRESSURE);memoryGate.signal(SystemClock.elapsedRealtime());
   if(active()&&backgroundAllowed())LoopService.health(epoch,"Πίεση RAM — μειωμένη συχνότητα ελέγχων");
  }
 }
 @Override public void onLowMemory(){
  super.onLowMemory();
  if(!active()&&!evaluating()&&!batchActive())return;
  if(active()&&!memoryGate.waiting())RuntimeHealth.record(core.state,RuntimeHealth.Event.MEMORY_PRESSURE);memoryGate.signal(SystemClock.elapsedRealtime());
  // Do not cancel a working renderer, discard a draft, or invalidate an in-flight receipt.
  if(active()&&backgroundAllowed())LoopService.health(epoch,"Πίεση RAM — μειωμένη συχνότητα ελέγχων");
 }
 @Override protected void onSaveInstanceState(Bundle out){
  super.onSaveInstanceState(out);
  if(active()&&!core.sessionId.isEmpty()&&web!=null&&exactSessionUrl(web.getUrl())){
   out.putString("loop_session_id",core.sessionId);out.putString("loop_session_route",core.sessionRoute);
  }
 }
 @Override protected void onDestroy(){destroying=true;h.removeCallbacksAndMessages(null);if(active()&&resumeIntent&&!isFinishing()&&!core.journalFault){if(persist("ACTIVITY_RECREATE",true,true))runtime.reset();}stop("Κλείσιμο");LoopService.detach(driverPort);if(web!=null){WebView old=web;web=null;ViewGroup parent=(ViewGroup)old.getParent();if(parent!=null)parent.removeView(old);old.destroy();}super.onDestroy();}
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==42)status.setText(g.length>0&&g[0]==android.content.pm.PackageManager.PERMISSION_GRANTED?"Ειδοποιήσεις ενεργές — πάτησε Έναρξη":"Χωρίς ειδοποιήσεις: απενεργοποίησε τη συνέχεια παρασκηνίου");}
 @Override public void onBackPressed(){if(classicSettings!=null&&classicSettings.getVisibility()==View.VISIBLE){classicSettings.setVisibility(View.GONE);return;}stop("Παύση");if(web!=null&&web.canGoBack())web.goBack();else super.onBackPressed();}
}
