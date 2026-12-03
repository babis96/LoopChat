package gr.loopchat.clicklab;
/** One attempt, local fixture only. No persistence. */
final class ClickGate {
 static final String PACKAGE="gr.loopchat.clicklab";
 static final String ID=PACKAGE+":id/lab_target";
 static final String LABEL="Δοκιμαστικό κουμπί";
 private long deadline=-1;
 private boolean armed=false, attempted=false;
 void arm(long now){armed=true;attempted=false;deadline=now+10000;}
 void cancel(){armed=false;}
 boolean active(long now){return armed&&!attempted&&now<deadline;}
 boolean attempted(){return attempted;}
 boolean claim(long now,boolean foreground,String pkg,String id,String label,int matches,boolean ready){
  if(!active(now)||!foreground||!PACKAGE.equals(pkg)||!ID.equals(id)||!LABEL.equals(label)||matches!=1||!ready)return false;
  attempted=true;armed=false;return true;
 }
}
