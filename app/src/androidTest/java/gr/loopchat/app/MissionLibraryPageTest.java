package gr.loopchat.app;
import java.util.*;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class MissionLibraryPageTest {
 private List<String> ids(int n){List<String> a=new ArrayList<>();for(int i=0;i<n;i++)a.add("id-"+i);return a;}
 @Test public void emptyAndInvalidPagesClamp(){assertEquals(1,MissionLibraryPage.pages(0));assertTrue(MissionLibraryPage.slice(ids(0),100).isEmpty());assertEquals(0,MissionLibraryPage.clamp(-2,50));assertEquals(6,MissionLibraryPage.clamp(99,50));}
 @Test public void allFiftyIdsAppearExactlyOnce(){List<String> source=ids(50),out=new ArrayList<>();assertEquals(7,MissionLibraryPage.pages(source.size()));for(int p=0;p<7;p++){List<String> part=MissionLibraryPage.slice(source,p);assertTrue(part.size()<=8);out.addAll(part);}assertEquals(source,out);}
 @Test public void selectionSnapshotSurvivesListMutation(){List<String> source=ids(9),page=MissionLibraryPage.slice(source,1);source.clear();assertEquals(Collections.singletonList("id-8"),page);}
}
