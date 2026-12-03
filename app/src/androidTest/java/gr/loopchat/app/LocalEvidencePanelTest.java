package gr.loopchat.app;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import java.io.ByteArrayInputStream;
@RunWith(AndroidJUnit4.class)
public class LocalEvidencePanelTest {
 @Test public void validMetadataAndRejectMissingFields(){String h="a".repeat(64);assertTrue(LocalEvidencePanel.valid("QA","file",h));assertFalse(LocalEvidencePanel.valid("","file",h));assertFalse(LocalEvidencePanel.valid("QA","",h));assertFalse(LocalEvidencePanel.valid("QA","file","bad"));}
 @Test public void knownDigestMatchesAndMismatchRecorded()throws Exception{String h="ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";EvidenceStore.Result r=EvidenceStore.hash(new ByteArrayInputStream(new byte[]{97,98,99}),3);assertEquals(h,r.sha256);assertTrue(EvidenceStore.record("QA","file",h,r).optBoolean("match"));assertFalse(EvidenceStore.record("QA","file","0".repeat(64),r).optBoolean("match"));}
 @Test(expected=java.io.IOException.class) public void byteLimitEnforced()throws Exception{EvidenceStore.hash(new ByteArrayInputStream(new byte[]{1,2}),1);}
}
