package gr.loopchat.app;
import org.junit.Test;
import static org.junit.Assert.*;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class ActionRouterTest {
 @Test public void initialAndPartialStates(){assertEquals(ActionRouter.Next.APPROVE_TEST,ActionRouter.choose(new String[]{"NOT_RUN","NOT_RUN","NOT_RUN"}));assertEquals(ActionRouter.Next.APPROVE_REMAINING,ActionRouter.choose(new String[]{"SUCCESS","NOT_RUN","SUCCESS"}));}
 @Test public void pendingBeforeFailure(){assertEquals(ActionRouter.Next.CHECK_PENDING,ActionRouter.choose(new String[]{"ERROR","PENDING","NOT_RUN"}));}
 @Test public void failuresNeverSuggestExecution(){for(String state:new String[]{"FAILED","ERROR","UNKNOWN"})assertEquals(ActionRouter.Next.REVIEW_FAILURE,ActionRouter.choose(new String[]{"SUCCESS",state,"NOT_RUN"}));}
 @Test public void completeAndInvalid(){assertEquals(ActionRouter.Next.REVIEW_RESULTS,ActionRouter.choose(new String[]{"SUCCESS","SUCCESS","SUCCESS"}));assertEquals(ActionRouter.Next.INVALID,ActionRouter.choose(new String[]{"SUCCESS","bad","SUCCESS"}));assertEquals(ActionRouter.Next.INVALID,ActionRouter.choose(null));}
 @Test public void exhaustive216Combinations(){String[] states={"NOT_RUN","PENDING","SUCCESS","FAILED","ERROR","UNKNOWN"};int n=0;for(String a:states)for(String b:states)for(String c:states){ActionRouter.Next next=ActionRouter.choose(new String[]{a,b,c});assertNotEquals(ActionRouter.Next.INVALID,next);if(a.equals("PENDING")||b.equals("PENDING")||c.equals("PENDING"))assertEquals(ActionRouter.Next.CHECK_PENDING,next);else if(a.matches("FAILED|ERROR|UNKNOWN")||b.matches("FAILED|ERROR|UNKNOWN")||c.matches("FAILED|ERROR|UNKNOWN"))assertEquals(ActionRouter.Next.REVIEW_FAILURE,next);n++;}assertEquals(216,n);}

 @Test public void reviewedRetrySelectionRespectsConnectionAndPending(){
  assertArrayEquals(new int[]{0},ActionRouter.retrySelection(new String[]{"ERROR","FAILED","UNKNOWN"}));
  assertArrayEquals(new int[]{0},ActionRouter.retrySelection(new String[]{"NOT_RUN","FAILED","SUCCESS"}));
  assertArrayEquals(new int[]{1,2},ActionRouter.retrySelection(new String[]{"SUCCESS","FAILED","UNKNOWN"}));
  assertArrayEquals(new int[0],ActionRouter.retrySelection(new String[]{"SUCCESS","FAILED","PENDING"}));
  assertArrayEquals(new int[0],ActionRouter.retrySelection(new String[]{"SUCCESS","SUCCESS","SUCCESS"}));
 }
}
