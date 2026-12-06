package gr.loopchat.app;
import java.util.*;
public final class ProjectLinksTest {
 static int n;
 static void check(boolean b){n++;if(!b)throw new AssertionError("case "+n);}
 static void reject(Runnable r){boolean bad=false;try{r.run();}catch(IllegalArgumentException e){bad=true;}check(bad);}
 public static void main(String[] args){
  Map<String,List<String>> m=new LinkedHashMap<>();
  String a="https://chatgpt.com/c/aaa",b="https://chatgpt.com/c/bbb";
  m.put("Α",ProjectLinks.link(m,"Α",a+"?x=1"));
  check(ProjectLinks.active(m.get("Α")).equals("/c/aaa"));
  check(ProjectLinks.owner(m,"/c/aaa").equals("Α"));
  reject(()->ProjectLinks.link(m,"Β",a));
  reject(()->ProjectLinks.link(m,"Α","https://chatgpt.com/share/aaa"));
  reject(()->ProjectLinks.link(m,"Α","https://evil.test/c/aaa"));
  reject(()->ProjectLinks.link(m,"",a));
  m.put("Α",ProjectLinks.link(m,"Α",b));check(m.get("Α").size()==2);
  check(ProjectLinks.active(m.get("Α")).equals("/c/bbb"));
  m.put("Α",ProjectLinks.link(m,"Α",a));check(ProjectLinks.active(m.get("Α")).equals("/c/aaa"));
  check(m.get("Α").size()==2);check(ProjectLinks.link(m,"Α",a).size()==2);
  check(!ProjectLinks.candidate(a,"/c/aaa",true));
  check(!ProjectLinks.candidate(b,"/c/aaa",false));
  check(ProjectLinks.candidate(b,"/c/aaa",true));
  check(!ProjectLinks.candidate("https://chatgpt.com/","",true));
  check(ProjectLinks.validName("Έργο"));check(!ProjectLinks.validName(" Έργο "));
  List<String> full=new ArrayList<>();for(int i=0;i<100;i++)full.add("/c/x"+i);m.put("Γ",full);
  reject(()->ProjectLinks.link(m,"Γ","https://chatgpt.com/c/new"));
  check(ProjectLinks.link(m,"Γ","https://chatgpt.com/c/x0").size()==100);
  check(full.get(0).equals("/c/x0"));
  check(ProjectLinks.home("https://chatgpt.com/?x=1"));
  check(ProjectLinks.home("https://chatgpt.com"));
  check(!ProjectLinks.home("https://chatgpt.com/c/abc"));
  check(!ProjectLinks.home("https://evil.test/"));
  check(ProjectLinks.transition(m,"Α","/c/aaa","/c/ccc").equals(Arrays.asList("/c/bbb","/c/aaa","/c/ccc")));
  check(ProjectLinks.transition(m,"Α","/c/bbb","/c/ccc")==null);
  check(ProjectLinks.transition(m,"Α","/c/aaa","/c/aaa")==null);
  check(ProjectLinks.transition(m,"Β","/c/aaa","/c/ccc")==null);
  check(ProjectLinks.transition(m,"Α","/c/aaa","/c/x0")==null);
  check(m.get("Α").size()==2);
  check(ProjectLinks.allowedForProject(m,"Α","/c/aaa"));
  check(!ProjectLinks.allowedForProject(m,"Β","/c/aaa"));
  check(ProjectLinks.allowedForProject(m,"Β","/c/unassigned"));
  check(!ProjectLinks.allowedForProject(m,"Α","/c/x0"));
  check(ProjectLinks.link(m,"Α",a+"/?view=1#fragment").equals(m.get("Α")));
  reject(()->ProjectLinks.link(m,"Β","https://chatgpt.com@evil.test/c/aaa"));
  reject(()->ProjectLinks.link(m,"Β","http://chatgpt.com/c/aaa"));
  reject(()->ProjectLinks.link(m,"Β","https://chatgpt.com/c/aaa/extra"));
  check(ProjectLinks.link(m,"Νέο","https://chatgpt.com/c/brandnew").equals(Arrays.asList("/c/brandnew")));
  check(!m.containsKey("Νέο"));
  check(ProjectLinks.shortRoute("/c/abc").equals("abc"));
  check(ProjectLinks.shortRoute("/c/12345678901234567890").equals("12345678…567890"));
  check(ProjectLinks.shortRoute(null).equals("Μη έγκυρος σύνδεσμος"));
  check(ProjectLinks.shortRoute("/share/abc").equals("Μη έγκυρος σύνδεσμος"));
  List<String> promoted=ProjectLinks.link(m,"Α",b);
  check(ProjectLinks.active(promoted).equals("/c/bbb"));
  check(promoted.size()==m.get("Α").size());
  check(ProjectLinks.active(m.get("Α")).equals("/c/aaa"));
  check(ProjectLinks.link(m,"Α",b).equals(promoted));
  check(!ProjectLinks.candidate(a,"/c/aaa",false));
  check(!ProjectLinks.candidate(b,"/c/aaa",false));
  check(ProjectLinks.retire(m,"Α","/c/bbb","/c/aaa").equals(Arrays.asList("/c/aaa")));
  check(ProjectLinks.retire(m,"Α","/c/aaa","/c/aaa")==null);
  check(ProjectLinks.retire(m,"Α","/c/x0","/c/aaa")==null);
  check(ProjectLinks.retire(m,"Α","/c/bbb","/c/other")==null);
  check(m.get("Α").size()==2);
  System.out.println("PASS: "+n+" project link ownership, history and candidate checks");
 }
}
