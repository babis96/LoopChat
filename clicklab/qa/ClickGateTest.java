package gr.loopchat.clicklab;
public final class ClickGateTest {
 private static int checks=0;
 private static void check(boolean b){if(!b)throw new AssertionError("case "+checks);checks++;}
 public static void main(String[] args){
  ClickGate g=new ClickGate();
  check(!g.active(0));g.arm(100);
  check(g.active(100));
  check(!g.claim(101,false,ClickGate.PACKAGE,ClickGate.ID,ClickGate.LABEL,1,true));
  check(!g.claim(101,true,"other.app",ClickGate.ID,ClickGate.LABEL,1,true));
  check(!g.claim(101,true,ClickGate.PACKAGE,"wrong",ClickGate.LABEL,1,true));
  check(!g.claim(101,true,ClickGate.PACKAGE,ClickGate.ID,"wrong",1,true));
  check(!g.claim(101,true,ClickGate.PACKAGE,ClickGate.ID,ClickGate.LABEL,2,true));
  check(!g.claim(101,true,ClickGate.PACKAGE,ClickGate.ID,ClickGate.LABEL,1,false));
  check(g.claim(101,true,ClickGate.PACKAGE,ClickGate.ID,ClickGate.LABEL,1,true));
  check(g.attempted());check(!g.claim(102,true,ClickGate.PACKAGE,ClickGate.ID,ClickGate.LABEL,1,true));
  g.arm(1000);check(!g.active(11000));g.arm(12000);g.cancel();check(!g.active(12001));
  System.out.println("Click gate: "+checks+" checks PASS");
 }
}
