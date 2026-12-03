package gr.loopchat.app;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import org.json.JSONObject;

@RunWith(AndroidJUnit4.class)
public class NativeHandoffTest {
 @Test public void officialPackage(){assertEquals("com.openai.chatgpt",NativeHandoff.PACKAGE);}
 @Test public void quickPromptHasBoundaries() throws Exception {
  String p=QuickWorkScreen.prompt("Test","No cost","M1");
  assertTrue(p.contains("Όχι εξωτερικές αλλαγές"));assertTrue(p.contains("Η αναφορά δεν είναι πιστοποίηση"));
 }
 @Test public void quickPackMatchesContract() throws Exception {
  String p=QuickWorkScreen.prompt("  Test  ","No cost","M1");
  JSONObject pack=new JSONObject(p.substring(p.indexOf("\n")+1));
  assertEquals("M1",pack.getString("id"));assertEquals("Test",pack.getString("goal"));
  assertEquals(1,pack.getInt("version"));assertEquals(0,pack.getInt("revision"));assertEquals(0,pack.getInt("maxCost"));
  assertEquals("CONTENT_ONLY",pack.getString("scope"));assertEquals("USER_SELECTED_CONTENT_SCOPE",pack.getString("trust"));
 }
 @Test(expected=IllegalArgumentException.class) public void rejectsEmptyGoal() throws Exception {QuickWorkScreen.prompt("   ","","M1");}
 @Test(expected=IllegalArgumentException.class) public void rejectsOversizeConstraints() throws Exception {QuickWorkScreen.prompt("Test","x".repeat(2001),"M1");}
 @Test(expected=IllegalArgumentException.class) public void rejectsInvalidIdentifier() throws Exception {QuickWorkScreen.prompt("Test","","../../bad");}
}
