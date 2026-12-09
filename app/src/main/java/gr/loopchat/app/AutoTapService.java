package gr.loopchat.app;
import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Opt-in helper: while ChatGPT is in the foreground and the user switched it on, taps the single new action button
 * the chat shows after a finished answer. Reads only the ChatGPT window, only button labels, never sends text.
 */
public final class AutoTapService extends AccessibilityService {
 static final String PREFS = "autotap", K_ON = "on", K_CAP = "cap";
 static volatile boolean connected;
 static volatile List<String> lastSeen = Collections.emptyList();
 static volatile String lastStatus = "";
 private static final int MAX_NODES = 2500;
 private static final class Item {
  AccessibilityNodeInfo n; String label = "", hint = ""; final Rect r = new Rect();
  boolean clickable, enabled, visible, editable;
 }
 private final Handler handler = new Handler(Looper.getMainLooper());
 private final AutoTapEngine engine = new AutoTapEngine();
 private boolean wasOn;
 private long lastHash;
 private final Runnable poll = new Runnable() { @Override public void run() { long next = 3000; try { next = tick(); } catch (RuntimeException e) { lastStatus = "Σφάλμα: " + e.getClass().getSimpleName(); } handler.postDelayed(this, next); } };

 @Override protected void onServiceConnected() { connected = true; handler.removeCallbacks(poll); handler.post(poll); }
 @Override public boolean onUnbind(Intent i) { connected = false; handler.removeCallbacks(poll); return super.onUnbind(i); }
 @Override public void onDestroy() { connected = false; handler.removeCallbacks(poll); super.onDestroy(); }
 @Override public void onAccessibilityEvent(AccessibilityEvent e) { /* polling only; events are not read */ }
 @Override public void onInterrupt() {}

 private void collect(AccessibilityNodeInfo n, int depth, List<Item> out, long[] hash) {
  if (n == null || depth > 45 || out.size() >= MAX_NODES) return;
  Item it = new Item(); it.n = n;
  CharSequence t = n.getText(), d = n.getContentDescription(), h = n.getHintText();
  String text = t == null ? "" : t.toString().trim(), desc = d == null ? "" : d.toString().trim();
  it.label = !text.isEmpty() ? text : desc;
  it.hint = h == null ? "" : h.toString();
  hash[0] = hash[0] * 31 + text.hashCode();
  n.getBoundsInScreen(it.r);
  it.clickable = n.isClickable(); it.enabled = n.isEnabled(); it.visible = n.isVisibleToUser(); it.editable = n.isEditable();
  if (it.clickable && it.label.isEmpty()) it.label = childText(n, 0);
  out.add(it);
  for (int i = 0; i < n.getChildCount(); i++) collect(n.getChild(i), depth + 1, out, hash);
 }
 private String childText(AccessibilityNodeInfo n, int depth) {
  if (n == null || depth > 4) return "";
  StringBuilder sb = new StringBuilder();
  for (int i = 0; i < n.getChildCount(); i++) {
   AccessibilityNodeInfo c = n.getChild(i); if (c == null) continue;
   CharSequence t = c.getText();
   String s = t != null && t.length() > 0 ? t.toString().trim() : childText(c, depth + 1);
   if (!s.isEmpty()) { if (sb.length() > 0) sb.append(' '); sb.append(s); }
  }
  return sb.toString();
 }
 private static boolean click(AccessibilityNodeInfo n) {
  AccessibilityNodeInfo x = n;
  for (int i = 0; i < 4 && x != null; i++) {
   if (x.isClickable() && x.isEnabled() && x.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true;
   x = x.getParent();
  }
  return false;
 }
 private void stop(String why) {
  getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(K_ON, false).apply();
  engine.reset(); wasOn = false; lastStatus = "Σταμάτησε: " + why;
  Toast.makeText(this, "LoopChat Auto-tap: " + why, Toast.LENGTH_LONG).show();
 }

 private long tick() {
  SharedPreferences p = getSharedPreferences(PREFS, MODE_PRIVATE);
  if (!p.getBoolean(K_ON, false)) { if (wasOn) { engine.reset(); wasOn = false; } if (lastStatus.isEmpty() || lastStatus.startsWith("Ενεργό")) lastStatus = "Ανενεργό"; return 2000; }
  wasOn = true; engine.cap = Math.max(1, p.getInt(K_CAP, 20));
  AccessibilityNodeInfo root = getRootInActiveWindow();
  CharSequence pk = root == null ? null : root.getPackageName();
  if (pk == null || !NativeHandoff.PACKAGE.equals(pk.toString())) { lastStatus = "Ενεργό — περιμένει το ChatGPT στην οθόνη"; return 3000; }
  DisplayMetrics dm = getResources().getDisplayMetrics();
  List<Item> items = new ArrayList<>(); long[] hash = {7};
  collect(root, 0, items, hash);
  boolean settling = hash[0] != lastHash; lastHash = hash[0];
  boolean generating = false; int composerTop = Integer.MAX_VALUE;
  for (Item it : items) {
   if (it.clickable && it.visible && AutoTapPolicy.stopLabel(it.label)) generating = true;
   if (it.visible && (it.editable || AutoTapPolicy.composerHint(it.hint) || AutoTapPolicy.composerHint(it.label))) composerTop = Math.min(composerTop, it.r.top);
  }
  int limitBottom = composerTop == Integer.MAX_VALUE ? (int) (dm.heightPixels * 0.85) : composerTop;
  int minH = (int) (24 * dm.density), maxH = (int) (120 * dm.density);
  List<String> labels = new ArrayList<>(); List<Item> cands = new ArrayList<>();
  for (Item it : items) {
   if (AutoTapPolicy.candidate(it.label, it.r.left, it.r.top, it.r.right, it.r.bottom, it.clickable, it.enabled, it.visible, dm.widthPixels, minH, maxH, limitBottom)) { labels.add(it.label.trim()); cands.add(it); }
  }
  lastSeen = new ArrayList<>(labels);
  AutoTapEngine.Decision d = engine.step(generating, settling, labels, SystemClock.elapsedRealtime());
  lastStatus = "Ενεργό — " + (generating ? "το ChatGPT γράφει" : settling ? "η οθόνη αλλάζει" : "ηρεμία") + " • πατήματα: " + engine.clicks() + "/" + engine.cap;
  switch (d.kind) {
   case CLICK: {
    Item best = null;
    for (Item it : cands) if (it.label.trim().equals(d.label) && (best == null || it.r.top > best.r.top)) best = it;
    if (best == null || !click(best.n)) { stop("δεν μπόρεσα να πατήσω το κουμπί"); return 3000; }
    lastStatus = "Πάτησα: " + d.label; return 1500;
   }
   case STOP_AMBIGUOUS: stop("εμφανίστηκαν πολλά νέα κουμπιά, δεν μάντεψα"); break;
   case STOP_UNCONFIRMED: stop("δεν επιβεβαιώθηκε το πάτημα «" + d.label + "»"); break;
   case STOP_CAP: stop("έφτασε το όριο πατημάτων"); break;
   default: break;
  }
  return 1500;
 }
}
