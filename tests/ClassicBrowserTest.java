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
  System.out.println("PASS: "+n+" classic browser navigation and compact controls checks");
 }
}
