package gr.loopchat.app;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
@RunWith(AndroidJUnit4.class)
public class LocalResourcePanelTest {
 @Test public void batteryValidation(){assertEquals(50,LocalResourcePanel.battery(1,2));assertEquals(-1,LocalResourcePanel.battery(1,0));assertEquals(-1,LocalResourcePanel.battery(3,2));}
 @Test public void unknownMetrics(){assertEquals("Άγνωστο",LocalResourcePanel.mib(-1));assertEquals("Άγνωστη",LocalResourcePanel.thermal(-1));assertTrue(LocalResourcePanel.report(-1,-1,false,-1,false,-1,-1,false).contains("Πίεση μνήμης: Άγνωστη"));}
 @Test public void reportsResourceWarning(){assertTrue(LocalResourcePanel.report(100,1000,true,50,false,0,500,false).contains("Χαμηλή διαθέσιμη μνήμη"));assertTrue(LocalResourcePanel.report(100,1000,false,5,false,0,500,false).contains("Χαμηλή μπαταρία"));assertTrue(LocalResourcePanel.report(100,1000,false,80,false,4,500,false).contains("Υπερθέρμανση"));}
 @Test public void fileLimitValidation(){assertEquals(32,LocalResourcePanel.normalizeLimit(-1));assertEquals(32,LocalResourcePanel.normalizeLimit(999));assertEquals(64,LocalResourcePanel.normalizeLimit(64));assertEquals(128,LocalResourcePanel.normalizeLimit(128));}
}
