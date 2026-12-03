package gr.loopchat.app;
import android.app.*;
import android.content.*;
import android.view.Gravity;
import android.widget.*;
import org.json.*;
import java.util.*;

/** User-operated chat bridge. Never reads the WebView, sends prompts, or starts a service. */
final class MissionScreen {
 private final Activity a;
 private final MissionStore store;
 MissionScreen(Activity a){this.a=a;store=new MissionStore(a);}
 static void show(Activity a){MissionScreen screen=new MissionScreen(a);String recent=a.getSharedPreferences("loopchat_workspace",Context.MODE_PRIVATE).getString("recent","");if(screen.store.ids().contains(recent))screen.detail(recent);else screen.library();}
 private void message(String title,String message){new AlertDialog.Builder(a).setTitle(title).setMessage(message).setPositiveButton("OK",null).show();}
 private void error(Exception e){message("Δεν αποθηκεύτηκε / δεν άνοιξε",e.getMessage()==null?"Μη έγκυρα δεδομένα":e.getMessage());}
 private LinearLayout box(){LinearLayout b=new LinearLayout(a);b.setOrientation(1);int p=(int)(16*a.getResources().getDisplayMetrics().density);b.setPadding(p,p,p,p);return b;}
 private ScrollView scroll(LinearLayout b){ScrollView sc=new ScrollView(a);sc.addView(b);return sc;}
 private TextView label(LinearLayout b,String text){TextView v=new TextView(a);v.setText(text);v.setTextIsSelectable(true);b.addView(v);return v;}
 private EditText field(LinearLayout b,String hint,String value,int lines){EditText e=new EditText(a);e.setHint(hint);e.setText(value);e.setGravity(Gravity.TOP);e.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);e.setMinLines(lines);b.addView(e);return e;}
 private void button(LinearLayout b,String text,Runnable run){Button v=new Button(a);v.setAllCaps(false);v.setText(text);v.setOnClickListener(w->run.run());b.addView(v);}
 private void copy(String label,String text){if(label.startsWith("LoopChat")&&!label.contains("snapshot")&&!label.equals("LoopChat report"))MissionWorkspace.bounded(text);ClipboardManager cm=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);cm.setPrimaryClip(ClipData.newPlainText(label,text));Toast.makeText(a,"Αντιγράφηκε — επικόλληση από εσένα",Toast.LENGTH_SHORT).show();if(NativeHandoff.isPromptLabel(label))new android.os.Handler(android.os.Looper.getMainLooper()).post(()->NativeHandoff.offer(a));}
 void library(){library(0);}
 private void library(int requestedPage){
  List<String> all=store.ids();int page=MissionLibraryPage.clamp(requestedPage,all.size()),pages=MissionLibraryPage.pages(all.size());
  List<String> ids=MissionLibraryPage.slice(all,page);
  List<String> labels=new ArrayList<>();labels.add("＋ Νέα αποστολή");labels.add("＋ Από το επιλεγμένο παλιό έργο");labels.add("＋ Εισαγωγή αντιγράφου");labels.add("★ Νέο έργο από έναν στόχο / εκκρεμής πρόταση");labels.add("Ομάδες έργων / κοινός στόχος");
  for(String id:ids){try{JSONObject m=store.get(id);labels.add(m.getString("title")+" · "+MissionModel.acceptedCount(m)+"/"+m.getJSONArray("criteria").length());}catch(Exception e){labels.add("Μη αναγνώσιμο έργο · "+id);}}
  AlertDialog.Builder builder=new AlertDialog.Builder(a).setTitle("Έργα · "+all.size()+" · Σελίδα "+(page+1)+"/"+pages).setItems(labels.toArray(new String[0]),(d,i)->{if(i==0){create(false);return;}if(i==1){create(true);return;}if(i==2){restoreDialog();return;}if(i==3){goalIntake();return;}if(i==4){portfolioLibrary();return;}detail(ids.get(i-5));}).setNegativeButton("Κλείσιμο",null);
  if(page>0)builder.setNeutralButton("Προηγούμενη",(d,i)->library(page-1));
  if(page+1<pages)builder.setPositiveButton("Επόμενη",(d,i)->library(page+1));
  builder.show();
 }
 private void create(boolean legacy){
  String oldName=legacy?ProjectNotes.current(a):"";
  final String raw;
  final JSONObject old;
  try{
   raw=legacy?a.getSharedPreferences("loopchat_projects",Context.MODE_PRIVATE).getString("project:"+oldName,null):null;
   old=legacy?LegacyMissionContext.capture(oldName,raw):new JSONObject();
  }catch(Exception e){error(new IllegalArgumentException("Δεν αναγνώστηκε το επιλεγμένο παλαιό έργο. Επίλεξε υπάρχον έργο από τις τοπικές σημειώσεις.",e));return;}
  LinearLayout b=box();label(b,"Ορίζεις τον στόχο και τα κριτήρια μία φορά. Μηδενικό πρόσθετο κόστος. Το παλιό έργο δεν τροποποιείται.");
  if(legacy){label(b,"Θα διατηρηθούν οι παλιές σημειώσεις ως μη επαληθευμένο αρχείο, χωρίς παλιές εγκρίσεις ή κατάσταση εκτέλεσης. Δεν θεωρείται ολοκληρωμένο κανένα νέο κριτήριο.");label(b,LegacyMissionContext.preview(old));}
  EditText title=field(b,"Όνομα αποστολής",oldName,1),goal=field(b,"Στόχος",old.optString("mission"),3),constraints=field(b,"Περιορισμοί",old.optString("constraints"),2),criteria=field(b,"Ένα κριτήριο ανά γραμμή", "",4);
  AlertDialog d=new AlertDialog.Builder(a).setTitle("Νέα αποστολή").setView(scroll(b)).setPositiveButton("Δημιουργία",null).setNegativeButton("Άκυρο",null).create();
  d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{try{
   List<String> cs=new ArrayList<>();for(String c:criteria.getText().toString().split("\\r?\\n"))if(!c.trim().isEmpty())cs.add(c.trim());
   JSONObject m=legacy?store.createFromLegacy(a,title.getText().toString(),goal.getText().toString(),constraints.getText().toString(),cs,oldName,raw):store.create(title.getText().toString(),goal.getText().toString(),constraints.getText().toString(),cs,"");d.dismiss();detail(m.getString("id"));
  }catch(Exception e){error(e);}}));d.show();
 }
 private void detail(String id){
  final JSONObject m;try{m=store.get(id);}catch(Exception e){quarantine(id,e);return;}
  try{
   a.getSharedPreferences("loopchat_workspace",Context.MODE_PRIVATE).edit().putString("recent",id).apply();int rev=MissionModel.integer(m,"revision");JSONArray criteria=m.getJSONArray("criteria");JSONObject reviews=m.getJSONObject("reviews"),cp=m.optJSONObject("checkpoint");
   LinearLayout b=box();
   JSONObject route=MissionWorkspace.route(m);String action=route.getString("action");
   label(b,m.getString("goal")+"\n\nΚριτήρια αποδεκτά: "+route.getInt("criteriaAccepted")+"/"+route.getInt("criteriaTotal")+" · Εργασίες: "+route.getInt("tasksAccepted")+"/"+route.getInt("tasksTotal")+"\nΈκδοση "+rev+" · Δεν υπάρχει ανεξάρτητη πιστοποίηση.");
   ProgressBar progress=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(route.getInt("criteriaTotal"));progress.setProgress(route.getInt("criteriaAccepted"));b.addView(progress);
   AlertDialog d=new AlertDialog.Builder(a).setTitle(m.getString("title")).setView(scroll(b)).setNegativeButton("Όλα τα έργα",(x,y)->library()).create();
   label(b,"ΕΠΟΜΕΝΗ ΕΝΕΡΓΕΙΑ: "+MissionWorkspace.label(action)+(route.getString("task").isEmpty()?"":" · "+route.getString("task")));
   String recovery=MissionRecovery.notice(m);if(!recovery.isEmpty())label(b,recovery);
   if(m.optJSONObject("legacyContext")!=null)button(b,"Αρχικές σημειώσεις παλιού έργου",()->message("Αρχείο — δηλώσεις χρήστη, όχι πιστοποίηση",m.optJSONObject("legacyContext").toString()));
   if(m.optBoolean("restoreReviewRequired")){label(b,"Εισαγόμενο αντίγραφο: η παλιά κατάσταση είναι αρχείο προς έλεγχο, όχι ενεργό σχέδιο. Έλεγξε ιδιαίτερα τυχόν αβέβαιες προηγούμενες ενέργειες.");button(b,"Προβολή παλιού snapshot",()->message("Αρχείο — μη επαληθευμένο",store.archive(id)));button(b,"Επιβεβαίωση ελέγχου αντιγράφου",()->{d.dismiss();confirmRestore(id,rev);});d.show();return;}
   if(m.has("restoredFrom"))button(b,"Προβολή αρχικού αντιγράφου",()->message("Αρχείο — μη επαληθευμένο",store.archive(id)));
   if("SUMMARY".equals(action))button(b,"Προβολή τελικής αναφοράς",()->{try{message("Αναφορά έργου",MissionWorkspace.report(store.get(id)));}catch(Exception e){error(e);}});
   else if("REVIEW_CRITERIA".equals(action)){
    if(cp!=null&&cp.getJSONArray("claims").length()>0)button(b,"Έλεγχος τελικών κριτηρίων",()->{d.dismiss();reviewList(id,rev);});
    button(b,"Αντιγραφή prompt τελικής αξιολόγησης",()->{try{copy("LoopChat final review",MissionWorkspace.finalReviewPrompt(store.get(id)));}catch(Exception e){error(e);}});
   }else if("PLAN_REQUIRED".equals(action))button(b,"Δημιουργία σχεδίου",()->{d.dismiss();planScreen(id);});
   else if("BATCH_WAIT".equals(action))button(b,"Εισαγωγή αποτελεσμάτων ομάδας",()->{d.dismiss();batchPending(id);});
   else if("WAIT_RESULT".equals(action)){
    button(b,"Εισαγωγή αποτελέσματος",()->{d.dismiss();taskResultDialog(id,rev);});
    button(b,"Αντιγραφή prompt τρέχουσας εργασίας",()->{try{copy("LoopChat task",MissionRecovery.prepared(store.get(id)));}catch(Exception e){error(e);}});
   }else if("READY".equals(action)){eventButton(b,d,id,rev,route.getString("task"),"START","Έναρξη και αντιγραφή prompt");if(MissionBatch.eligible(m).size()>=2)button(b,"Ομάδα ανεξάρτητων εργασιών",()->{d.dismiss();batchSelect(id);});}
   else button(b,MissionWorkspace.label(action),()->{d.dismiss();planScreen(id);});
   if(!"PLAN_REQUIRED".equals(action))button(b,"Πλήρες σχέδιο εργασιών",()->{d.dismiss();planScreen(id);});
   if(m.optJSONObject("plan")==null)button(b,"Ελεύθερη εργασία χωρίς σχέδιο",()->{try{copy("LoopChat mission prompt",MissionWorkspace.bounded(MissionModel.prompt(store.get(id))));}catch(Exception e){error(e);}});
   if(!m.getString("constraints").isEmpty())label(b,"Περιορισμοί: "+m.getString("constraints"));
   for(int i=0;i<criteria.length();i++){JSONObject c=criteria.getJSONObject(i);String cid=c.getString("id");JSONObject r=reviews.optJSONObject(cid);String state=r==null?"Εκκρεμεί":("USER_ACCEPTED".equals(r.optString("state"))?"Αποδεκτό":"Απαιτεί διόρθωση");label(b,cid+" — "+c.getString("text")+"\n"+state);}
   if(cp!=null)label(b,"Τελευταία αναφορά (μη επαληθευμένη): "+cp.getString("status")+"\n"+cp.getString("summary"));
   button(b,"Αντιγραφή αναφοράς έργου",()->{try{copy("LoopChat report",MissionWorkspace.report(store.get(id)));}catch(Exception e){error(e);}});
   if(MissionWorkspace.criterionReviewAvailable(m)){
    button(b,"Εισαγωγή checkpoint",()->{d.dismiss();importDialog(id,rev);});
    if(cp!=null&&cp.getJSONArray("claims").length()>0&&!"REVIEW_CRITERIA".equals(action))button(b,"Έλεγχος τεκμηρίων / αποδοχή",()->{d.dismiss();reviewList(id,rev);});
   }
   button(b,"Ιστορικό",()->{try{JSONArray h=store.get(id).getJSONArray("history");StringBuilder s=new StringBuilder();for(int i=h.length()-1;i>=0;i--){JSONObject x=h.getJSONObject(i);s.append(x.getInt("revision")).append(" · ").append(x.getString("status")).append("\n").append(x.getString("summary")).append("\n\n");}message("Ιστορικό αναφορών",s.length()==0?"Δεν υπάρχουν αναφορές":s.toString());}catch(Exception e){error(e);}});
   button(b,"Αντιγραφή τοπικού snapshot",()->{try{copy("LoopChat mission snapshot",store.get(id).toString(2));}catch(Exception e){error(e);}});
   label(b,"Στείλε το prompt στο chat και επικόλλησε εδώ μόνο το JSON της αναφοράς. Δεν αποστέλλονται αυτόματα μηνύματα από αυτή την οθόνη.");d.show();
  }catch(Exception e){error(e);}
 }
 private void importDialog(String id,int rev){
  LinearLayout b=box();label(b,"Επικόλλησε μόνο το JSON checkpoint από τη συνομιλία. Οι δηλώσεις του μοντέλου δεν πιστοποιούνται αυτόματα.");
  EditText raw=field(b,"JSON checkpoint","",6);button(b,"Επικόλληση από πρόχειρο",()->{ClipboardManager cm=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);ClipData clip=cm.getPrimaryClip();if(clip!=null&&clip.getItemCount()>0){CharSequence value=clip.getItemAt(0).getText();if(value!=null&&value.length()<=MissionModel.MAX_RAW)raw.setText(value);else raw.setError("Απαιτείται κείμενο έως 24000 χαρακτήρες");}});
  AlertDialog d=new AlertDialog.Builder(a).setTitle("Εισαγωγή αναφοράς").setView(scroll(b)).setPositiveButton("Έλεγχος και αποθήκευση",null).setNegativeButton("Άκυρο",(x,y)->detail(id)).create();
  d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{try{store.importReport(id,rev,raw.getText().toString());d.dismiss();detail(id);}catch(Exception e){error(e);}}));d.show();
 }
 private void reviewList(String id,int rev){
  try{JSONObject m=store.get(id);MissionModel.check(MissionModel.integer(m,"revision")==rev,"Το έργο άλλαξε");JSONArray claims=m.getJSONObject("checkpoint").getJSONArray("claims");String[] names=new String[claims.length()];for(int i=0;i<names.length;i++){JSONObject c=claims.getJSONObject(i);names[i]=c.getString("criterion")+" · "+c.getString("claim");}new AlertDialog.Builder(a).setTitle("Αναφορές προς αξιολόγηση").setItems(names,(d,i)->{try{reviewDialog(id,rev,claims.getJSONObject(i));}catch(Exception e){error(e);}}).setNegativeButton("Πίσω",(d,i)->detail(id)).show();
  }catch(Exception e){error(e);}
 }
 private void reviewDialog(String id,int rev,JSONObject c)throws JSONException{
  String cid=c.getString("criterion");LinearLayout b=box();label(b,cid+"\nΔήλωση: "+c.getString("claim")+"\nΑναφορά τεκμηρίου: "+c.getString("evidenceRef")+"\nΈλεγξε το πραγματικό παραδοτέο πριν αποφασίσεις.");EditText note=field(b,"Αιτιολόγηση της απόφασής σου","",3);
  AlertDialog d=new AlertDialog.Builder(a).setTitle("Αξιολόγηση από χρήστη").setView(scroll(b)).setPositiveButton("Αποδοχή",null).setNeutralButton("Απόρριψη",null).setNegativeButton("Άκυρο",(x,y)->detail(id)).create();
  d.setOnShowListener(v->{for(int k:new int[]{AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEUTRAL})d.getButton(k).setOnClickListener(w->{try{store.review(id,rev,cid,note.getText().toString(),k==AlertDialog.BUTTON_POSITIVE);d.dismiss();detail(id);}catch(Exception e){error(e);}});});d.show();
 }
 private void planScreen(String id){
  try{
   JSONObject m=store.get(id);int rev=m.getInt("revision");JSONObject p=m.optJSONObject("plan");
   LinearLayout b=box();AlertDialog d=new AlertDialog.Builder(a).setTitle("Σχέδιο εργασιών").setView(scroll(b)).setNegativeButton("Πίσω",(x,y)->detail(id)).create();
   if(p==null){
    label(b,"Ζήτησε από το chat ένα σχέδιο, εισήγαγέ το και έλεγξε τις εργασίες πριν το εγκρίνεις. Καμία αυτόματη εξωτερική ενέργεια.");
    button(b,"Αντιγραφή prompt σχεδιασμού",()->{try{copy("LoopChat plan",MissionPlan.planPrompt(store.get(id)));}catch(Exception e){error(e);}});
    button(b,"Εισαγωγή προτεινόμενου σχεδίου",()->{d.dismiss();planImport(id,rev);});
   }else{
    JSONObject decision=MissionPlan.decision(m);String action=decision.getString("action"),task=decision.getString("task");
    label(b,"Προσπάθειες: "+p.getInt("spent")+"/"+p.getInt("maxAttempts")+" · κόστος 0€ (τοπικός προϋπολογισμός)\nΕπόμενη ενέργεια: "+action+(task.isEmpty()?"":" · "+task)+"\nΗ αποδοχή εργασιών δηλώνεται από εσένα, δεν πιστοποιεί αυτόματα τα κριτήρια του έργου.");
    JSONObject signals=MissionPlan.stagnation(m);label(b,"Αποδεκτές εργασίες: "+signals.getInt("acceptedTasks")+" · αποτυχίες: "+signals.getInt("failedAttempts")+" · όμοιες αναφορές: "+signals.getInt("repeatedReports")+(signals.getBoolean("warning")?"\nΠιθανή στασιμότητα — έλεγξε τη μέθοδο.":""));
    JSONObject advanced=MissionStagnation.inspect(m);label(b,"Παρόμοιες αναφορές: "+advanced.getInt("similarReports")+" · επαναλαμβανόμενα σύνολα πηγών: "+advanced.getInt("repeatedReferenceSets")+(advanced.getBoolean("warning")?"\nΠιθανή στασιμότητα: "+advanced.getJSONArray("flaggedTasks"):"")+"\nΕνδείξεις μόνο — όχι απόδειξη αποτυχίας.");
    JSONArray tasks=p.getJSONArray("tasks");for(int k=0;k<tasks.length();k++){JSONObject t=tasks.getJSONObject(k);label(b,t.getString("id")+" · "+t.getString("title")+(t.has("parent")?" · Υποεργασία "+t.optString("parent"):"")+"\n"+t.getString("state")+" · "+t.getInt("attempts")+"/"+t.getInt("maxAttempts")+" · εξαρτήσεις "+t.getJSONArray("deps").toString()+"\nΣτρατηγική: "+t.getString("strategy")+(t.optBoolean("approvalRequired")?" · απαιτείται έγκριση":""));}
    if(!Arrays.asList("WAIT_RESULT","BATCH_WAIT","REVIEW","RECONCILE").contains(action)){
     button(b,"Διάσπαση σύνθετης εργασίας",()->{d.dismiss();splitList(id,rev);});
     if(p.optJSONArray("decompositions")==null){button(b,"Αντιγραφή prompt αναθεώρησης σχεδίου",()->{try{copy("LoopChat amendment",MissionPlan.amendmentPrompt(store.get(id)));}catch(Exception e){error(e);}});
     button(b,"Εισαγωγή αναθεωρημένου σχεδίου",()->{d.dismiss();planImport(id,rev,true);});}else label(b,"Η γενική αναθεώρηση ιεραρχικού σχεδίου δεν υποστηρίζεται ακόμη.");
     button(b,"Ανάκληση αποδεκτής εργασίας",()->{d.dismiss();invalidateList(id,rev);});
    }
    if("BATCH_WAIT".equals(action))button(b,"Εκκρεμής ομάδα",()->{d.dismiss();batchPending(id);});
    else if("READY".equals(action)){eventButton(b,d,id,rev,task,"START","Έναρξη επόμενης εργασίας");if(MissionBatch.eligible(m).size()>=2)button(b,"Ομάδα ανεξάρτητων εργασιών",()->{d.dismiss();batchSelect(id);});}
    else if("WAIT_RESULT".equals(action)){
     button(b,"Αντιγραφή prompt τρέχουσας εργασίας",()->{try{copy("LoopChat task",MissionRecovery.prepared(store.get(id)));}catch(Exception e){error(e);}});
     button(b,"Εισαγωγή αποτελέσματος και τεκμηρίων",()->{d.dismiss();taskResultDialog(id,rev);});
     eventButton(b,d,id,rev,task,"REPORT","Χειροκίνητη σύντομη αναφορά");eventButton(b,d,id,rev,task,"UNKNOWN","Αβέβαιη έκβαση / διακοπή");
    }else if("REVIEW".equals(action)){
     JSONObject reviewTask=MissionPlan.task(p,task);label(b,"Αναφορά: "+reviewTask.optString("report"));JSONArray records=reviewTask.optJSONArray("evidence");if(records!=null)for(int j=0;j<records.length();j++){JSONObject e=records.getJSONObject(j);label(b,e.getString("kind")+" · "+e.getString("reference")+"\n"+e.getString("trust")+(e.has("sha256")?"\nSHA-256: "+e.getString("sha256"):""));}
     button(b,"Προσθήκη τεκμηρίου",()->{d.dismiss();evidenceDialog(id,rev,task);});
     if(!"BLOCKED".equals(reviewTask.optString("batchStatus")))eventButton(b,d,id,rev,task,"ACCEPT","Αποδοχή μετά από έλεγχο");else label(b,"Αναφέρθηκε εμπόδιο — απαιτείται απόρριψη και διάγνωση.");eventButton(b,d,id,rev,task,"REJECT","Απόρριψη");
    }else if("RECONCILE".equals(action)){
     label(b,"Πριν συνεχίσεις, έλεγξε αν η προηγούμενη ενέργεια πραγματοποιήθηκε. Μην την επαναλάβεις στα τυφλά.");
     eventButton(b,d,id,rev,task,"APPLIED","Επιβεβαίωση υπάρχοντος αποτελέσματος");eventButton(b,d,id,rev,task,"NOT_APPLIED","Επιβεβαίωση μη εκτέλεσης");
    }else if("REPLAN".equals(action)){
     label(b,"Η προηγούμενη μέθοδος απέτυχε. Χρειάζεται διάγνωση και διαφορετική μέθοδος.");
     JSONObject diagnosis=MissionPlan.task(p,task).optJSONObject("diagnosis");
     if(diagnosis!=null){JSONObject advice=diagnosis.getJSONObject("advice");label(b,diagnosis.getString("failure")+" · "+diagnosis.getString("reason")+"\n"+MissionStrategy.label(advice.getString("action"))+" "+advice.getString("mode"));}
     button(b,"Διάγνωση / επανέλεγχος εμποδίου",()->{d.dismiss();diagnoseDialog(id,rev,task);});
     if(diagnosis!=null&&"PROPOSE_ALTERNATIVE".equals(diagnosis.getJSONObject("advice").getString("action"))){
      button(b,"Αντιγραφή prompt επανασχεδιασμού",()->{try{copy("LoopChat replan",MissionPlan.replanPrompt(store.get(id)));}catch(Exception e){error(e);}});
      eventButton(b,d,id,rev,task,"REPLAN","Καταχώριση διαφορετικής στρατηγικής");
     }
    }
   }d.show();
  }catch(Exception e){error(e);}
 }
 private void planImport(String id,int rev){planImport(id,rev,false);}
 private void planImport(String id,int rev,boolean amendment){
  LinearLayout b=box();EditText raw=field(b,"JSON προτεινόμενου σχεδίου","",6);EditText budget=field(b,"Συνολικό όριο προσπαθειών (1–100)","20",1);budget.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
  AlertDialog d=new AlertDialog.Builder(a).setTitle("Έλεγχος σχεδίου").setView(scroll(b)).setPositiveButton("Προεπισκόπηση",null).setNegativeButton("Άκυρο",(x,y)->planScreen(id)).create();
  d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{try{
   JSONObject m=store.get(id);MissionModel.check(m.getInt("revision")==rev,"Το έργο άλλαξε");
   final String input=raw.getText().toString();final int cap=Integer.parseInt(budget.getText().toString());MissionModel.check(cap>=1&&cap<=100,"Όριο 1–100");
   JSONObject proposed=amendment?MissionPlan.amendmentPreview(m,input,cap):MissionPlan.proposal(m,input);JSONArray tasks=proposed.getJSONArray("tasks");StringBuilder preview=new StringBuilder("Ελέγχεις το σχέδιο, όχι άδεια εξωτερικών ενεργειών. Όριο: "+cap+" προσπάθειες.\n\n");
   for(int k=0;k<tasks.length();k++){JSONObject t=tasks.getJSONObject(k);preview.append(t.getString("id")).append(" · ").append(t.getString("title")).append(" · ").append(t.getString("criterion")).append("\nΕξαρτήσεις: ").append(t.getJSONArray("deps")).append(" · Στρατηγική: ").append(t.getString("strategy")).append(" · Όριο: ").append(t.getInt("maxAttempts")).append(" · Έγκριση: ").append(t.getBoolean("approvalRequired")).append("\n\n");}
   new AlertDialog.Builder(a).setTitle("Έγκριση ακριβούς σχεδίου").setMessage(preview.toString()).setNegativeButton("Πίσω",null).setPositiveButton("Εγκρίνω το σχέδιο",(x,y)->{try{if(amendment)store.amendPlan(id,rev,input,cap);else store.approvePlan(id,rev,input,cap);d.dismiss();planScreen(id);}catch(Exception e){error(e);}}).show();
  }catch(Exception e){error(e);}}));d.show();
 }
 private void eventButton(LinearLayout b,AlertDialog parent,String id,int rev,String task,String action,String title){
  button(b,title,()->{
   LinearLayout inner=box();label(inner,"Εργασία "+task+" · "+action+"\nΗ καταχώριση είναι τοπική. Δεν εκτελεί εξωτερική ενέργεια.");
   EditText note=field(inner,"REPLAN".equals(action)?"νέο-ID: περιγραφή μεθόδου και QA":"Αιτιολόγηση / τεκμήριο","START".equals(action)?"Ο χρήστης ξεκινά την τοπική προσπάθεια": "",3);
   AlertDialog d=new AlertDialog.Builder(a).setTitle(title).setView(scroll(inner)).setNegativeButton("Άκυρο",null).setPositiveButton("Καταχώριση",null).create();
   d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{try{JSONObject updated=store.taskEvent(id,rev,task,action,note.getText().toString());d.dismiss();parent.dismiss();if("START".equals(action)){try{copy("LoopChat task",MissionRecovery.prepared(updated));}catch(Exception ex){error(ex);}}detail(id);}catch(Exception e){error(e);}}));d.show();
  });
 }
 private void evidenceDialog(String id,int rev,String task){
  LinearLayout b=box();label(b,"Αναφορά ή hash επικολλημένου κειμένου. Το hash αφορά μόνο την ταυτότητα του κειμένου, όχι την ορθότητα.");Spinner kind=new Spinner(a);String[] kinds={"USER_REFERENCE","MODEL_REPORT","LOCAL_TEXT_IDENTITY"};kind.setAdapter(new ArrayAdapter<String>(a,android.R.layout.simple_spinner_dropdown_item,kinds));b.addView(kind);
  EditText ref=field(b,"Πηγή / σύνδεσμος / αναφορά","",2),excerpt=field(b,"Πραγματικό κείμενο μόνο για LOCAL_TEXT_IDENTITY","",4);
  AlertDialog d=new AlertDialog.Builder(a).setTitle("Καταγραφή τεκμηρίου").setView(scroll(b)).setNegativeButton("Πίσω",(x,y)->planScreen(id)).setPositiveButton("Αποθήκευση",null).create();
  d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{try{store.attachEvidence(id,rev,task,String.valueOf(kind.getSelectedItem()),ref.getText().toString(),excerpt.getText().toString());d.dismiss();planScreen(id);}catch(Exception e){error(e);}}));d.show();
 }
 private void invalidateList(String id,int rev){
  try{JSONObject m=store.get(id);MissionModel.check(m.getInt("revision")==rev,"Το έργο άλλαξε");JSONArray tasks=m.getJSONObject("plan").getJSONArray("tasks");List<String> ids=new ArrayList<>(),labels=new ArrayList<>();
   for(int i=0;i<tasks.length();i++){JSONObject t=tasks.getJSONObject(i);if("USER_ACCEPTED".equals(t.getString("state"))){ids.add(t.getString("id"));labels.add(t.getString("id")+" · "+t.getString("title"));}}
   if(ids.isEmpty()){message("Ανάκληση","Δεν υπάρχουν αποδεκτές εργασίες.");return;}
   new AlertDialog.Builder(a).setTitle("Επίλεξε εργασία").setItems(labels.toArray(new String[0]),(d,i)->{try{
    String task=ids.get(i);LinearLayout b=box();label(b,"Επηρεάζονται: "+MissionEvidence.closure(m.getJSONObject("plan"),task)+"\nΗ αποδοχή ανακαλείται. Οι προσπάθειες και τα παλιά τεκμήρια διατηρούνται στο ιστορικό. Δεν αναιρούνται πραγματικές εξωτερικές πράξεις.");EditText why=field(b,"Αιτία ανάκλησης","",3);
    AlertDialog c=new AlertDialog.Builder(a).setTitle("Ανάκληση αποτελεσμάτων").setView(scroll(b)).setNegativeButton("Άκυρο",(x,y)->planScreen(id)).setPositiveButton("Ανάκληση",null).create();
    c.setOnShowListener(v->c.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{try{store.invalidate(id,rev,task,why.getText().toString());c.dismiss();planScreen(id);}catch(Exception e){error(e);}}));c.show();
   }catch(Exception e){error(e);}}).setNegativeButton("Πίσω",(d,i)->planScreen(id)).show();
  }catch(Exception e){error(e);}
 }
 private void restoreDialog(){
  LinearLayout b=box();label(b,"Εισαγωγή snapshot ως νέο έργο και πλήρες ιστορικό αρχείο. Καμία παλιά αποδοχή ή εκκρεμής ενέργεια δεν ενεργοποιείται αυτόματα.");EditText raw=field(b,"JSON αντίγραφο","",5);
  AlertDialog d=new AlertDialog.Builder(a).setTitle("Επαναφορά αντιγράφου").setView(scroll(b)).setNegativeButton("Άκυρο",(x,y)->library()).setPositiveButton("Εισαγωγή",null).create();
  d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{try{JSONObject m=store.restore(raw.getText().toString());d.dismiss();detail(m.getString("id"));}catch(Exception e){error(e);}}));d.show();
 }
 private void confirmRestore(String id,int rev){
  LinearLayout b=box();label(b,"Εξέτασε το παλιό snapshot και επιβεβαίωσε ότι γνωρίζεις ποιες εξωτερικές ενέργειες έχουν γίνει ή παραμένουν αβέβαιες. Το νέο σχέδιο πρέπει να τις λάβει υπόψη.");EditText note=field(b,"Αιτιολόγηση ελέγχου","",3);
  AlertDialog d=new AlertDialog.Builder(a).setTitle("Έλεγχος αντιγράφου").setView(scroll(b)).setNegativeButton("Άκυρο",(x,y)->detail(id)).setPositiveButton("Επιβεβαίωση",null).create();
  d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{try{store.confirmRestore(id,rev,note.getText().toString());d.dismiss();detail(id);}catch(Exception e){error(e);}}));d.show();
 }
 private void taskResultDialog(String id,int rev){
  LinearLayout b=box();label(b,"Επικόλλησε το JSON της ενεργής εργασίας. Η αναφορά και οι πηγές αποθηκεύονται μαζί ως μη επαληθευμένα δεδομένα. Δεν πραγματοποιείται νέα εξωτερική πράξη.");
  EditText raw=field(b,"JSON αποτελέσματος","",6);
  button(b,"Επικόλληση από πρόχειρο",()->{ClipboardManager cm=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);ClipData clip=cm.getPrimaryClip();if(clip!=null&&clip.getItemCount()>0){CharSequence value=clip.getItemAt(0).getText();if(value!=null&&value.length()<=MissionResult.MAX_RAW)raw.setText(value);else raw.setError("Απαιτείται κείμενο έως 16000 χαρακτήρες");}});
  AlertDialog d=new AlertDialog.Builder(a).setTitle("Αποτέλεσμα εργασίας").setView(scroll(b)).setNegativeButton("Πίσω",(x,y)->detail(id)).setPositiveButton("Έλεγχος και εισαγωγή",null).create();
  d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{try{store.importTaskResult(id,rev,raw.getText().toString());d.dismiss();detail(id);}catch(Exception e){error(e);}}));d.show();
 }
 private void goalIntake(){
  try{
   JSONObject existing=store.intakeDraft();if(existing!=null){intakeDetail(existing);return;}
   LinearLayout b=box();label(b,"Πες τι θέλεις να πετύχεις. Το chat θα προτείνει κριτήρια και σχέδιο, για μία συνολική έγκριση. Δεν χρειάζεται να τα γράψεις ένα προς ένα.");
   EditText goal=field(b,"Τι θέλεις να πετύχεις;","",4),constraints=field(b,"Προαιρετικοί περιορισμοί","",2);
   Spinner profile=new Spinner(a);profile.setAdapter(new ArrayAdapter<String>(a,android.R.layout.simple_spinner_dropdown_item,MissionRoles.PROFILES));b.addView(profile);
   AlertDialog d=new AlertDialog.Builder(a).setTitle("Νέο έργο").setView(scroll(b)).setNegativeButton("Πίσω",(x,y)->library()).setPositiveButton("Δημιουργία",null).create();
   d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{try{JSONObject draft=store.startIntake(goal.getText().toString(),constraints.getText().toString(),String.valueOf(profile.getSelectedItem()));d.dismiss();intakeDetail(draft);}catch(Exception e){error(e);}}));d.show();
  }catch(Exception e){error(e);}
 }
 private void intakeDetail(JSONObject draft)throws JSONException{
  String id=draft.getString("id");LinearLayout b=box();label(b,"Στόχος: "+draft.getString("goal")+"\nΠροφίλ: "+MissionRoles.select(draft.getString("profile"),draft.getString("goal"))+"\nΗ πρόταση αποθηκεύεται προσωρινά στο κινητό.");
  AlertDialog d=new AlertDialog.Builder(a).setTitle("Σχεδιασμός έργου").setView(scroll(b)).setNegativeButton("Πίσω",(x,y)->library()).create();
  button(b,"Αντιγραφή prompt σχεδιασμού",()->{try{copy("LoopChat intake",MissionIntake.prompt(draft));}catch(Exception e){error(e);}});
  EditText raw=field(b,"Επικόλλησε εδώ το JSON πρότασης","",5),budget=field(b,"Όριο προσπαθειών (1–100)","40",1);budget.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
  button(b,"Προεπισκόπηση κριτηρίων και σχεδίου",()->{try{
   final String input=raw.getText().toString();final int cap=Integer.parseInt(budget.getText().toString());JSONObject candidate=MissionIntake.candidate(draft,input,cap);
   new AlertDialog.Builder(a).setTitle("Μία συνολική έγκριση").setMessage(MissionIntake.preview(candidate)).setNegativeButton("Διόρθωση",null).setPositiveButton("Εγκρίνω",(x,y)->{try{JSONObject m=store.approveIntake(id,input,cap);d.dismiss();detail(m.getString("id"));}catch(Exception e){error(e);}}).show();
  }catch(Exception e){error(e);}});
  button(b,"Ακύρωση προσωρινού στόχου",()->new AlertDialog.Builder(a).setTitle("Διαγραφή πρόχειρου στόχου;").setNegativeButton("Όχι",null).setPositiveButton("Ναι",(x,y)->{try{store.cancelIntake(id);d.dismiss();library();}catch(Exception e){error(e);}}).show());
  d.show();
 }
 private void diagnoseDialog(String id,int rev,String task){
  LinearLayout b=box();label(b,"Κατάγραψε την πραγματική αιτία και μόνο τις μεθόδους που έχεις επιβεβαιώσει διαθέσιμες. Η συμβουλή δεν δίνει εξωτερική άδεια. Αν υπάρχει αβέβαιη πράξη, όριο υπηρεσίας ή έλλειψη έγκρισης, μην προχωράς πριν επιλυθεί.");
  Spinner failure=new Spinner(a);failure.setAdapter(new ArrayAdapter<String>(a,android.R.layout.simple_spinner_dropdown_item,MissionStrategy.FAILURES));b.addView(failure);
  String suggestedReason="";
  try{JSONObject current=store.get(id);JSONObject t=MissionPlan.task(current.getJSONObject("plan"),task);JSONObject suggestion=t.optJSONObject("failureSuggestion");JSONObject prior=t.optJSONObject("diagnosis");
   JSONObject source=prior!=null?prior:suggestion;
   if(source!=null){int index=Arrays.asList(MissionStrategy.FAILURES).indexOf(source.optString("failure"));if(index>=0)failure.setSelection(index);suggestedReason=source.optString("reason");label(b,prior!=null?"Προηγούμενη διάγνωση — επανέλεγχος":"Προτεινόμενη αιτία από το μοντέλο — μη επαληθευμένη");}
  }catch(Exception e){error(e);return;}
  EditText reason=field(b,"Τεκμηριωμένη αιτία / τι άλλαξε",suggestedReason,3);
  CheckBox[] options=new CheckBox[MissionStrategy.MODES.length];for(int i=0;i<options.length;i++){options[i]=new CheckBox(a);options[i].setText(MissionStrategy.MODES[i]);b.addView(options[i]);}
  AlertDialog d=new AlertDialog.Builder(a).setTitle("Διάγνωση αποτυχίας").setView(scroll(b)).setNegativeButton("Πίσω",(x,y)->planScreen(id)).setPositiveButton("Καταγραφή",null).create();
  d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{try{
   Set<String> available=new LinkedHashSet<>();for(int i=0;i<options.length;i++)if(options[i].isChecked())available.add(MissionStrategy.MODES[i]);
   store.diagnoseTask(id,rev,task,String.valueOf(failure.getSelectedItem()),reason.getText().toString(),available);d.dismiss();planScreen(id);
  }catch(Exception e){error(e);}}));d.show();
 }
 private void splitList(String id,int rev){
  try{JSONObject m=store.get(id);MissionModel.check(m.getInt("revision")==rev,"Το έργο άλλαξε");JSONObject p=m.getJSONObject("plan");MissionEvidence.idle(p);
   JSONArray tasks=p.getJSONArray("tasks");List<String> ids=new ArrayList<>(),labels=new ArrayList<>();
   for(int i=0;i<tasks.length();i++){JSONObject t=tasks.getJSONObject(i);if(MissionHierarchy.eligible(t)){ids.add(t.getString("id"));labels.add(t.getString("id")+" · "+t.getString("title"));}}
   if(ids.isEmpty()){message("Διάσπαση","Δεν υπάρχει επιλέξιμη εργασία.");return;}
   new AlertDialog.Builder(a).setTitle("Επίλεξε σύνθετη εργασία").setItems(labels.toArray(new String[0]),(d,i)->splitDialog(id,rev,ids.get(i))).setNegativeButton("Πίσω",(d,i)->planScreen(id)).show();
  }catch(Exception e){error(e);}
 }
 private void splitDialog(String id,int rev,String task){
  try{JSONObject m=store.get(id);MissionModel.check(m.getInt("revision")==rev,"Το έργο άλλαξε");
   LinearLayout b=box();label(b,"Διάσπαση σε 2–8 υποεργασίες. Κληρονομούνται οι εξαρτήσεις και οι εγκρίσεις. Δεν αυξάνεται το όριο προσπαθειών.");
   button(b,"Αντιγραφή prompt διάσπασης",()->{try{copy("LoopChat decomposition",MissionHierarchy.prompt(store.get(id),task));}catch(Exception e){error(e);}});
   EditText raw=field(b,"JSON υποεργασιών","",5);
   AlertDialog d=new AlertDialog.Builder(a).setTitle("Διάσπαση "+task).setView(scroll(b)).setNegativeButton("Πίσω",(x,y)->planScreen(id)).setPositiveButton("Προεπισκόπηση",null).create();
   d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{try{
    final String input=raw.getText().toString();JSONObject current=store.get(id);MissionModel.check(current.getInt("revision")==rev,"Το έργο άλλαξε");MissionModel.boundJson(input,16000);JSONObject x=new JSONObject(input);MissionModel.check(task.equals(x.getString("parent")),"Λάθος γονική εργασία");JSONObject proposed=MissionHierarchy.candidate(current,input);
    JSONArray tasks=proposed.getJSONObject("plan").getJSONArray("tasks");StringBuilder preview=new StringBuilder("Προτεινόμενο γράφημα:\n");
    for(int k=0;k<tasks.length();k++){JSONObject t=tasks.getJSONObject(k);preview.append(t.getString("id")).append(" · ").append(t.getString("title")).append(" · ").append(t.getString("state")).append("\nΕξαρτήσεις: ").append(t.getJSONArray("deps")).append(" · Έγκριση: ").append(t.getBoolean("approvalRequired")).append("\n");}
    new AlertDialog.Builder(a).setTitle("Έγκριση διάσπασης").setMessage(preview.toString()).setNegativeButton("Διόρθωση",null).setPositiveButton("Εγκρίνω",(x1,y)->{try{store.decompose(id,rev,input);d.dismiss();planScreen(id);}catch(Exception e){error(e);}}).show();
   }catch(Exception e){error(e);}}));d.show();
  }catch(Exception e){error(e);}
 }
 private void portfolioLibrary(){
  try{List<String> ids=store.portfolioIds();List<String> labels=new ArrayList<>();labels.add("＋ Νέα ομάδα έργων");for(String id:ids)labels.add(store.portfolio(id).getString("title"));
   new AlertDialog.Builder(a).setTitle("Κοινός στόχος").setItems(labels.toArray(new String[0]),(d,i)->{if(i==0)portfolioCreate();else portfolioDetail(ids.get(i-1));}).setNegativeButton("Πίσω",(d,i)->library()).show();
  }catch(Exception e){error(e);}
 }
 private void portfolioCreate(){
  try{List<String> ids=store.ids();if(ids.size()<2){message("Ομάδες","Χρειάζονται τουλάχιστον δύο έργα.");return;}
   LinearLayout b=box();EditText title=field(b,"Όνομα ομάδας","",1),goal=field(b,"Κοινός στόχος","",3);List<CheckBox> checks=new ArrayList<>();
   for(String id:ids){CheckBox c=new CheckBox(a);c.setText(store.get(id).getString("title"));checks.add(c);b.addView(c);}
   AlertDialog d=new AlertDialog.Builder(a).setTitle("Νέα ομάδα").setView(scroll(b)).setNegativeButton("Πίσω",(x,y)->portfolioLibrary()).setPositiveButton("Δημιουργία",null).create();
   d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{try{List<String> members=new ArrayList<>();for(int i=0;i<ids.size();i++)if(checks.get(i).isChecked())members.add(ids.get(i));JSONObject g=store.createPortfolio(title.getText().toString(),goal.getText().toString(),members);d.dismiss();portfolioDetail(g.getString("id"));}catch(Exception e){error(e);}}));d.show();
  }catch(Exception e){error(e);}
 }
 private void portfolioDetail(String id){
  try{JSONObject g=store.portfolio(id),status=store.portfolioStatus(id);LinearLayout b=box();label(b,"Κοινός στόχος: "+g.getString("goal")+"\nΈργα με αποδοχή χρήστη: "+status.getInt("userAcceptedMissions")+"/"+status.getInt("members")+" · μη διαθέσιμα: "+status.getInt("missing")+"\nΚριτήρια: "+status.getInt("criteriaAccepted")+"/"+status.getInt("criteriaTotal")+"\nΟ κοινός στόχος δεν έχει ανεξάρτητη πιστοποίηση. Η σειρά είναι σύσταση προσοχής, όχι αυτόματη εκτέλεση.");
   AlertDialog d=new AlertDialog.Builder(a).setTitle(g.getString("title")).setView(scroll(b)).setNegativeButton("Πίσω",(x,y)->portfolioLibrary()).create();
   button(b,"Αντιγραφή prompt συντονισμού",()->{try{copy("LoopChat portfolio",MissionPortfolio.synthesisPrompt(store.portfolio(id),store.portfolioStatus(id)));}catch(Exception e){error(e);}});
   JSONArray rows=status.getJSONArray("rows");for(int i=0;i<rows.length();i++){JSONObject r=rows.getJSONObject(i);String member=r.getString("id"),action=r.getString("action");if("MISSING".equals(action))label(b,"Μη διαθέσιμο έργο · "+member);else button(b,r.getString("title")+" — "+MissionWorkspace.label(action),()->{d.dismiss();detail(member);});}d.show();
  }catch(Exception e){error(e);}
 }
 private void batchSelect(String id){
  try{JSONObject m=store.get(id);int rev=m.getInt("revision");List<String> ids=MissionBatch.eligible(m);
   if(ids.size()<2){message("Ομάδα","Δεν υπάρχουν αρκετές ανεξάρτητες εργασίες.");return;}
   LinearLayout b=box();label(b,"Επίλεξε 2–5 εργασίες μόνο για παραγωγή περιεχομένου στην απάντηση. Όχι αλλαγές σε αποθετήρια, αποστολές, αγορές ή άλλες εξωτερικές πράξεις. Οι αναφορές απαιτούν χωριστό έλεγχο.");
   List<CheckBox> checks=new ArrayList<>();for(String task:ids){CheckBox c=new CheckBox(a);c.setText(task+" · "+MissionPlan.task(m.getJSONObject("plan"),task).getString("title"));checks.add(c);b.addView(c);}
   button(b,"Πρόταση ομάδας βάσει μεγέθους context",()->{try{List<String> recommended=MissionBatch.suggest(store.get(id));if(recommended.isEmpty()){message("Πρόταση","Δεν βρέθηκε ομάδα που χωρά στο όριο. Επίλεξε μεμονωμένη εργασία.");return;}for(int i=0;i<ids.size();i++)checks.get(i).setChecked(recommended.contains(ids.get(i)));}catch(Exception e){error(e);}});
   AlertDialog d=new AlertDialog.Builder(a).setTitle("Ομαδική εργασία").setView(scroll(b)).setNegativeButton("Πίσω",(x,y)->detail(id)).setPositiveButton("Έγκριση και αντιγραφή",null).create();
   d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{try{
    List<String> selected=new ArrayList<>();for(int i=0;i<ids.size();i++)if(checks.get(i).isChecked())selected.add(ids.get(i));
    JSONObject started=store.startBatch(id,rev,selected);d.dismiss();copy("LoopChat batch",MissionRecovery.prepared(started));batchPending(id);
   }catch(Exception e){error(e);}}));d.show();
  }catch(Exception e){error(e);}
 }
 private void batchPending(String id){
  try{JSONObject m=store.get(id),batch=m.getJSONObject("plan").getJSONObject("batch");int rev=m.getInt("revision");LinearLayout b=box();
   label(b,"Εκκρεμούν "+batch.getJSONArray("items").length()+" εργασίες. Επικόλλησε το JSON της ήδη αποσταλείσας ομάδας. Μην ξαναστείλεις στα τυφλά το prompt αν δεν γνωρίζεις την προηγούμενη έκβαση.");
   EditText raw=field(b,"JSON αποτελεσμάτων ομάδας","",6);
   AlertDialog d=new AlertDialog.Builder(a).setTitle("Εκκρεμής ομάδα").setView(scroll(b)).setNegativeButton("Πίσω",(x,y)->detail(id)).setPositiveButton("Εισαγωγή",null).create();
   button(b,"Αντιγραφή υπάρχοντος prompt (χωρίς αποστολή)",()->{try{copy("LoopChat batch",MissionRecovery.prepared(store.get(id)));}catch(Exception e){error(e);}});
   button(b,"Επικόλληση JSON",()->{ClipboardManager cm=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);ClipData clip=cm.getPrimaryClip();if(clip!=null&&clip.getItemCount()>0){CharSequence value=clip.getItemAt(0).getText();if(value!=null&&value.length()<=MissionBatch.MAX_RAW)raw.setText(value);else raw.setError("Μη έγκυρο μέγεθος");}});
   button(b,"Αβέβαιη έκβαση / διακοπή ομάδας",()->new AlertDialog.Builder(a).setTitle("Σήμανση όλων ως αβέβαιων;").setMessage("Οι προσπάθειες παραμένουν καταγεγραμμένες. Πρέπει να διευκρινιστούν πριν από νέα εργασία.").setNegativeButton("Όχι",null).setPositiveButton("Ναι",(x,y)->{try{store.abandonBatch(id,rev,"User marked interrupted batch as uncertain");d.dismiss();detail(id);}catch(Exception e){error(e);}}).show());
   d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{try{store.importBatch(id,rev,raw.getText().toString());d.dismiss();detail(id);}catch(Exception e){error(e);}}));d.show();
  }catch(Exception e){error(e);}
 }
 private void quarantine(String id,Exception error){
  LinearLayout b=box();label(b,"Απομονωμένο έργο — δεν επιτρέπονται νέες προσπάθειες ή αλλαγές. Το αρχικό τοπικό περιεχόμενο δεν διαγράφηκε.\n"+String.valueOf(error.getMessage()));
  button(b,"Αντιγραφή αρχικού snapshot (μη επαληθευμένο)",()->{try{String raw=store.rawSnapshot(id);if(raw.isEmpty()){message("Αρχείο","Δεν υπάρχει διαθέσιμο κείμενο.");return;}copy("LoopChat quarantine snapshot",raw);}catch(Exception e){error(e);}});
  new AlertDialog.Builder(a).setTitle("Ανάκτηση / έλεγχος έργου").setView(scroll(b)).setNegativeButton("Όλα τα έργα",(x,y)->library()).show();
 }
}
