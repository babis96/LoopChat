package gr.loopchat.app;
import org.junit.Test;
import static org.junit.Assert.*;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.runner.RunWith;
import java.util.*;

@RunWith(AndroidJUnit4.class)
public class ActionRouterTest {
 @Test public void initialAndPartialStates(){assertEquals(Collections.singletonList("TEST"),ActionRouter.plan(new String[]{"NOT_RUN","NOT_RUN","NOT_RUN","NOT_RUN"}).ids);assertEquals(Arrays.asList("ARCH","SYSTEM"),ActionRouter.plan(new String[]{"SUCCESS","NOT_RUN","SUCCESS","NOT_RUN"}).ids);}
 @Test public void pendingBeforeFailure(){assertEquals(ActionRouter.Next.CHECK_PENDING,ActionRouter.choose(new String[]{"ERROR","PENDING","NOT_RUN","NOT_RUN"}));}
 @Test public void failuresRequireReview(){for(String state:new String[]{"FAILED","ERROR","UNKNOWN"})assertEquals(ActionRouter.Next.REVIEW_FAILURE,ActionRouter.choose(new String[]{"SUCCESS",state,"NOT_RUN","SUCCESS"}));}
 @Test public void completeAndInvalid(){assertEquals(ActionRouter.Next.REVIEW_RESULTS,ActionRouter.choose(new String[]{"SUCCESS","SUCCESS","SUCCESS","SUCCESS"}));assertEquals(ActionRouter.Next.INVALID,ActionRouter.choose(new String[]{"SUCCESS","bad","SUCCESS","SUCCESS"}));assertEquals(ActionRouter.Next.INVALID,ActionRouter.choose(null));}
 @Test public void exhaustive1296Combinations(){String[] states={"NOT_RUN","PENDING","SUCCESS","FAILED","ERROR","UNKNOWN"};int n=0;for(String a:states)for(String b:states)for(String c:states)for(String d:states){String[] row={a,b,c,d};ActionRouter.Plan p=ActionRouter.plan(row);assertNotEquals(ActionRouter.Next.INVALID,p.next);if(Arrays.asList(row).contains("PENDING")){assertEquals(ActionRouter.Next.CHECK_PENDING,p.next);assertTrue(p.ids.isEmpty());}else if(!a.equals("SUCCESS"))assertEquals(Collections.singletonList("TEST"),p.ids);for(String id:p.ids){int i=Arrays.asList("TEST","ARCH","DISK","SYSTEM").indexOf(id);assertNotEquals("SUCCESS",row[i]);if(i>0)assertEquals("SUCCESS",a);}n++;}assertEquals(1296,n);}
 @Test public void reviewedRetrySelectionRespectsConnectionAndPending(){assertEquals(Collections.singletonList("TEST"),ActionRouter.plan(new String[]{"NOT_RUN","FAILED","SUCCESS","NOT_RUN"}).ids);assertEquals(Arrays.asList("ARCH","DISK"),ActionRouter.plan(new String[]{"SUCCESS","FAILED","UNKNOWN","SUCCESS"}).ids);assertTrue(ActionRouter.plan(new String[]{"SUCCESS","FAILED","PENDING","SUCCESS"}).ids.isEmpty());}
 @Test public void arbitraryTrustedCatalogRespectsGraph(){ActionRegistry.Catalog c=new ActionRegistry.Catalog(Arrays.asList(new ActionRegistry.Spec("B","B","echo",Arrays.asList("A"),"b"),new ActionRegistry.Spec("A","A","echo",Collections.emptyList(),"a")));Map<String,String> s=new HashMap<>();s.put("A","NOT_RUN");s.put("B","FAILED");assertEquals(Collections.singletonList("A"),ActionRouter.plan(c,s).ids);s.put("A","SUCCESS");assertEquals(Collections.singletonList("B"),ActionRouter.plan(c,s).ids);}
 @Test(expected=IllegalArgumentException.class) public void rejectsCyclicCatalog(){new ActionRegistry.Catalog(Arrays.asList(new ActionRegistry.Spec("A","A","echo",Arrays.asList("B")),new ActionRegistry.Spec("B","B","echo",Arrays.asList("A"))));}
 @Test(expected=IllegalArgumentException.class) public void rejectsMissingDependency(){new ActionRegistry.Catalog(Arrays.asList(new ActionRegistry.Spec("A","A","echo",Arrays.asList("B"))));}

 @Test public void indirectDependencyCannotBeSkippedByLegacySuccess(){
  ActionRegistry.Catalog c=new ActionRegistry.Catalog(Arrays.asList(
   new ActionRegistry.Spec("C","C","echo",Arrays.asList("B")),
   new ActionRegistry.Spec("B","B","echo",Arrays.asList("A")),
   new ActionRegistry.Spec("A","A","echo",Collections.emptyList())));
  Map<String,String> s=new HashMap<>();s.put("A","NOT_RUN");s.put("B","SUCCESS");s.put("C","FAILED");
  assertEquals(Collections.singletonList("A"),ActionRouter.plan(c,s).ids);
  s.put("A","SUCCESS");assertEquals(Collections.singletonList("C"),ActionRouter.plan(c,s).ids);
 }
 @Test(expected=IllegalArgumentException.class) public void rejectsDuplicateId(){ActionRegistry.Spec a=new ActionRegistry.Spec("A","A","echo",Collections.emptyList());new ActionRegistry.Catalog(Arrays.asList(a,a));}
}
