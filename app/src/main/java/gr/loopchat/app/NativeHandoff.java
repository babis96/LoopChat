package gr.loopchat.app;
import java.util.Arrays;

/** Retained historical label contract; no launch or clipboard behavior. */
final class NativeHandoff {
 static final String PACKAGE = "com.openai.chatgpt";
 private NativeHandoff() {}
 static boolean isPromptLabel(String label) {
  return Arrays.asList("LoopChat final review","LoopChat task","LoopChat mission prompt","LoopChat plan","LoopChat amendment","LoopChat replan","LoopChat intake","LoopChat decomposition","LoopChat portfolio","LoopChat batch","LoopChat Quick Work").contains(label);
 }
}
