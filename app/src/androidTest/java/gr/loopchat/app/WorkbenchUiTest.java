package gr.loopchat.app;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class WorkbenchUiTest {
 @Test public void compactShellKeepsPrimaryControlsAndOneWebView(){
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
   scenario.onActivity(a->{
    assertNotNull(a.web);assertNotNull(a.projectButton);assertNotNull(a.status);assertNotNull(a.start);assertNotNull(a.pause);assertNotNull(a.test);
    assertTrue(a.start.getMinimumHeight()>=a.dp(48));assertTrue(a.pause.getMinimumHeight()>=a.dp(48));
    assertEquals(android.view.View.GONE,a.classicSettings.getVisibility());
    assertEquals(2,a.status.getMaxLines());
    assertEquals(1,webViews(a.rootView));
   });
  }
 }
 private int webViews(android.view.View v){
  if(v instanceof android.webkit.WebView)return 1;
  int n=0;if(v instanceof android.view.ViewGroup){android.view.ViewGroup g=(android.view.ViewGroup)v;for(int i=0;i<g.getChildCount();i++)n+=webViews(g.getChildAt(i));}return n;
 }
}
