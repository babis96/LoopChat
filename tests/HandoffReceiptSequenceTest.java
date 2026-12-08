package gr.loopchat.app;

/** Exhaustive short sequences over actual transient receipt state, not actual delivery. */
public final class HandoffReceiptSequenceTest {
 static final String[] KEYS={"user:A","user:A","user:B","user:B",null,"", "user:A","user:A"};
 static final String[] DOCS={"D1","D2","D1","D2","D1","D1",null,""};
 static int checks;
 static void check(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
 public static void main(String[] args){
  int alphabet=KEYS.length+1, length=5, sequences=1;
  for(int i=0;i<length;i++)sequences*=alphabet;
  for(int seq=0;seq<sequences;seq++){
   CoreHandoffState state=new CoreHandoffState();
   int code=seq,previous=-1;
   for(int i=0;i<length;i++){
    int event=code%alphabet;code/=alphabet;
    if(event==KEYS.length){state.resetEvidence();previous=-1;}
    else{
     boolean valid=event<4;
     boolean expected=valid&&event==previous;
     check(state.observeReceipt(KEYS[event],DOCS[event])==expected);
     previous=valid?event:-1;
    }
    check((state.rolloverReadySamples>0)==(previous>=0));
    check(state.rolloverAckUser.equals(previous>=0?KEYS[previous]:""));
    check(state.rolloverAckDocument.equals(previous>=0?DOCS[previous]:""));
   }
  }
  System.out.println("PASS: "+checks+" transient receipt assertions across "+sequences+" sequences");
 }
}
