package gr.loopchat.app;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.widget.*;
import java.util.List;

/** Settings screen for the opt-in auto-tap helper. */
public final class AutoTapActivity extends Activity {
 private TextView status;
 private EditText cap;
 private Switch on;
 private final Handler h = new Handler(Looper.getMainLooper());
 private final Runnable refresh = new Runnable() { @Override public void run() { render(); h.postDelayed(this, 1500); } };
 private SharedPreferences prefs() { return getSharedPreferences(AutoTapService.PREFS, MODE_PRIVATE); }
 private int capValue() { try { return Math.max(1, Math.min(500, Integer.parseInt(cap.getText().toString().trim()))); } catch (NumberFormatException e) { return 20; } }
 private void saveCap() { prefs().edit().putInt(AutoTapService.K_CAP, capValue()).apply(); }
 @Override public void onCreate(Bundle b) {
  super.onCreate(b);
  ScrollView scroll = new ScrollView(this); LinearLayout box = new LinearLayout(this); box.setOrientation(1);
  int pad = (int) (20 * getResources().getDisplayMetrics().density); box.setPadding(pad, pad, pad, pad); scroll.addView(box);
  TextView title = new TextView(this); title.setText("Αυτόματο πάτημα κουμπιών"); title.setTextSize(24); box.addView(title);
  TextView info = new TextView(this);
  info.setText("Όταν το ChatGPT τελειώσει μια απάντηση και εμφανίσει ΕΝΑ νέο κουμπί ενέργειας, το πατάει. Αν εμφανιστούν πολλά, αν δεν επιβεβαιωθεί το πάτημα ή αν φτάσει το όριο, σταματάει μόνο του. Δεν γράφει και δεν στέλνει κείμενο. Η οθόνη πρέπει να μένει αναμμένη με το ChatGPT μπροστά.\n\nΣε Android 13+: αν η Προσβασιμότητα είναι γκρι, άνοιξε Ρυθμίσεις → Εφαρμογές → LoopChat → ⋮ → «Να επιτρέπονται οι περιορισμένες ρυθμίσεις».");
  box.addView(info);
  Button acc = new Button(this); acc.setText("1. Ενεργοποίηση υπηρεσίας (Προσβασιμότητα)"); acc.setAllCaps(false);
  acc.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))); box.addView(acc);
  TextView capLabel = new TextView(this); capLabel.setText("2. Μέγιστα πατήματα ανά εκκίνηση"); box.addView(capLabel);
  cap = new EditText(this); cap.setInputType(InputType.TYPE_CLASS_NUMBER); cap.setText(String.valueOf(prefs().getInt(AutoTapService.K_CAP, 20))); box.addView(cap);
  on = new Switch(this); on.setText("3. Αυτόματο πάτημα ενεργό"); on.setChecked(prefs().getBoolean(AutoTapService.K_ON, false));
  on.setOnCheckedChangeListener((v, checked) -> {
   if (checked && !AutoTapService.connected) { Toast.makeText(this, "Ενεργοποίησε πρώτα την υπηρεσία στο βήμα 1.", Toast.LENGTH_LONG).show(); on.setChecked(false); return; }
   saveCap(); prefs().edit().putBoolean(AutoTapService.K_ON, checked).apply(); render();
  });
  box.addView(on);
  Button open = new Button(this); open.setText("Άνοιγμα ChatGPT"); open.setAllCaps(false);
  open.setOnClickListener(v -> { if (!NativeHandoff.open(this)) Toast.makeText(this, "Δεν βρέθηκε διαθέσιμο ChatGPT", Toast.LENGTH_LONG).show(); }); box.addView(open);
  status = new TextView(this); status.setPadding(0, pad, 0, 0); box.addView(status);
  setContentView(scroll);
 }
 private void render() {
  boolean isOn = prefs().getBoolean(AutoTapService.K_ON, false);
  if (on.isChecked() != isOn) on.setChecked(isOn);
  List<String> seen = AutoTapService.lastSeen;
  StringBuilder sb = new StringBuilder();
  sb.append("Υπηρεσία: ").append(AutoTapService.connected ? "συνδεδεμένη" : "ανενεργή (βήμα 1)").append('\n');
  sb.append("Κατάσταση: ").append(AutoTapService.lastStatus.isEmpty() ? "—" : AutoTapService.lastStatus).append("\n\nΚουμπιά που βλέπει τώρα (μόνο όσο είναι ενεργό και το ChatGPT είναι μπροστά):\n");
  if (seen.isEmpty()) sb.append("—"); else for (String s : seen) sb.append("• ").append(s).append('\n');
  status.setText(sb.toString());
 }
 @Override protected void onResume() { super.onResume(); h.post(refresh); }
 @Override protected void onPause() { h.removeCallbacks(refresh); saveCap(); super.onPause(); }
}
