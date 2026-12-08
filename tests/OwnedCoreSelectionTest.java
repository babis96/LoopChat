package gr.loopchat.app;

public final class OwnedCoreSelectionTest {
 static int checks;
 static void check(boolean ok){checks++;if(!ok)throw new AssertionError("selection check "+checks);}
 public static void main(String[] args){
  int allowed=0;
  for(int mask=0;mask<512;mask++){
   final int bits=mask;
   boolean debug=(bits&1)!=0,fixture=(bits&2)!=0;
   boolean actual=OwnedCoreSelection.allows(debug,fixture,(bits&4)!=0,(bits&8)!=0,(bits&16)!=0,(bits&32)!=0,()->(bits&64)!=0,()->(bits&128)!=0,()->(bits&256)!=0);
   // All seven session guards must pass; debug without explicit opt-in cannot migrate.
   boolean expected=(bits&508)==476&&(!debug||fixture);
   check(actual==expected);if(actual)allowed++;
  }
  check(allowed==3);
  int[] calls={0};
  java.util.function.BooleanSupplier trap=()->{calls[0]++;throw new AssertionError("late guard evaluated");};
  check(!OwnedCoreSelection.allows(true,false,true,true,true,false,trap,trap,trap));
  check(!OwnedCoreSelection.allows(false,false,false,true,true,false,trap,trap,trap));
  check(!OwnedCoreSelection.allows(false,false,true,false,true,false,trap,trap,trap));
  check(!OwnedCoreSelection.allows(false,false,true,true,false,false,trap,trap,trap));
  check(!OwnedCoreSelection.allows(false,false,true,true,true,true,trap,trap,trap));
  check(!OwnedCoreSelection.allows(false,false,true,true,true,false,()->false,trap,trap));
  check(!OwnedCoreSelection.allows(false,false,true,true,true,false,()->true,()->false,trap));
  check(calls[0]==0);
  System.out.println("PASS: "+checks+" owned-driver selection and short-circuit checks");
 }
}
