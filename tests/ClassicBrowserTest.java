package gr.loopchat.app;
public final class ClassicBrowserTest {
 static int n;
 static void check(boolean b){n++;if(!b)throw new AssertionError("case "+n);}
 public static void main(String[] args){
  check(ClassicBrowser.conversationRoute("https://chatgpt.com/c/abc-123?x=1#test").equals("/c/abc-123"));
  check(ClassicBrowser.conversationRoute("https://chatgpt.com/c/abc/").equals("/c/abc"));
  check(ClassicBrowser.conversationRoute("https://chatgpt.com/").isEmpty());
  check(ClassicBrowser.conversationRoute("https://chatgpt.com/share/abc").isEmpty());
  check(ClassicBrowser.conversationRoute("http://chatgpt.com/c/abc").isEmpty());
  check(ClassicBrowser.conversationRoute("https://chatgpt.com.evil.test/c/abc").isEmpty());
  check(ClassicBrowser.conversationRoute("https://x@chatgpt.com/c/abc").isEmpty());
  check(ClassicBrowser.conversationRoute("https://chatgpt.com:443/c/abc").isEmpty());
  check(ClassicBrowser.conversationRoute("https://chatgpt.com/c/a%2Fb").isEmpty());
  check(ClassicBrowser.conversationRoute("https://chatgpt.com/c/abc/other").isEmpty());
  check(ClassicBrowser.conversationRoute(null).isEmpty());
  check(ClassicBrowser.reopenUrl("/c/abc").equals("https://chatgpt.com/c/abc"));
  check(ClassicBrowser.reopenUrl("//evil.test").isEmpty());
  check(ClassicBrowser.reopenUrl("/c/../evil").isEmpty());
  check(ClassicBrowser.optionsHeight(720)==240);
  check(ClassicBrowser.optionsHeight(300)==100);
  check(ClassicBrowser.optionsHeight(100)==72);
  check(ClassicBrowser.progress(-1)==0);
  check(ClassicBrowser.progress(101)==100);
  check(ClassicBrowser.progress(45)==45);
  check(ClassicBrowser.sameConversation("https://chatgpt.com/c/abc?x=1","https://chatgpt.com/c/abc/"));
  check(!ClassicBrowser.sameConversation("https://chatgpt.com/c/abc","https://chatgpt.com/c/xyz"));
  check(!ClassicBrowser.sameConversation("https://chatgpt.com/","https://chatgpt.com/"));
  check(!ClassicBrowser.sameConversation("https://chatgpt.com/c/abc","https://evil.test/c/abc"));
  check(ClassicBrowser.manualResetAllowed(false,false,true,false,true));
  check(!ClassicBrowser.manualResetAllowed(true,false,true,false,true));
  check(!ClassicBrowser.manualResetAllowed(false,true,true,false,true));
  check(!ClassicBrowser.manualResetAllowed(false,false,false,false,true));
  check(!ClassicBrowser.manualResetAllowed(false,false,true,true,true));
  check(!ClassicBrowser.manualResetAllowed(false,false,true,false,false));
  check(ClassicBrowser.resetDestination("https://chatgpt.com/c/abc?secret=1").equals("https://chatgpt.com/c/abc"));
  check(ClassicBrowser.resetDestination("https://evil.test/c/abc").equals("https://chatgpt.com/"));
  check(ClassicBrowser.resetDestination(null).equals("https://chatgpt.com/"));
  check(ClassicBrowser.loading(0));check(ClassicBrowser.loading(99));check(!ClassicBrowser.loading(100));check(!ClassicBrowser.loading(101));
  check(ClassicBrowser.pageRoute("https://chatgpt.com/c/abc/?q=1").equals("/c/abc"));
  check(ClassicBrowser.pageRoute("https://chatgpt.com/?q=1").equals("/"));
  check(ClassicBrowser.pageRoute("https://chatgpt.com").equals("/"));
  check(ClassicBrowser.pageRoute("https://evil.test/c/abc").isEmpty());
  check(ClassicBrowser.pageRoute("https://chatgpt.com/c/a%2Fb").isEmpty());
  ClassicBrowser.HandoffTarget t=new ClassicBrowser.HandoffTarget();
  check(t.observe("/","/c/old",true)==ClassicBrowser.HandoffTarget.Observation.HOME);
  check(t.observe("/c/provisional","/c/old",true)==ClassicBrowser.HandoffTarget.Observation.NEW);
  check(t.observe("/c/final","/c/old",true)==ClassicBrowser.HandoffTarget.Observation.NEW);
  check(t.route().equals("/c/final"));
  check(t.observe("/c/final","/c/old",true)==ClassicBrowser.HandoffTarget.Observation.SAME);
  check(t.observe("/c/old","/c/old",true)==ClassicBrowser.HandoffTarget.Observation.REJECT);
  check(t.observe("/c/other-project","/c/old",false)==ClassicBrowser.HandoffTarget.Observation.REJECT);
  check(t.observe("/share/abc","/c/old",true)==ClassicBrowser.HandoffTarget.Observation.REJECT);
  for(int i=0;i<6;i++)check(t.observe("/c/new"+i,"/c/old",true)==ClassicBrowser.HandoffTarget.Observation.NEW);
  check(t.observe("/c/overflow","/c/old",true)==ClassicBrowser.HandoffTarget.Observation.REJECT);
  t.reset();check(t.observe("/c/final","/c/old",true)==ClassicBrowser.HandoffTarget.Observation.NEW);
  System.out.println("PASS: "+n+" classic browser navigation, manual reset and compact controls checks");
 }
}
