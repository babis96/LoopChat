package gr.loopchat.app;

final class ResourcePolicy {
 enum Profile { NORMAL, ECONOMY, LONG_SESSION }
 static long polling(Profile p,boolean active,boolean generating,boolean offline){
  if(!active)return 5000;
  if(offline)return 5000;
  if(p==Profile.ECONOMY)return generating?10000:3000;
  if(p==Profile.LONG_SESSION)return generating?8000:2000;
  return generating?5000:1500;
 }
 // Expensive full DOM reads during handoff should not compete with renderer recovery.
 static long handoffPolling(long interval,int phase,int rendererStreak){
  return phase==3?Math.max(interval,rendererStreak>0?6000L:3000L):interval;
 }
 static long activityPolling(Profile p,boolean foreground,long fallback){long target=p==Profile.NORMAL?(foreground?2000:4000):p==Profile.LONG_SESSION?(foreground?4000:6000):5000;return Math.min(fallback,target);}
 static String pauseReason(Profile p,int battery,boolean charging,int thermal,boolean lowMemory){
  if(lowMemory)return "Χαμηλή διαθέσιμη μνήμη — ασφαλής παύση";
  if(thermal>=4)return "Υπερθέρμανση συσκευής — ασφαλής παύση";
  int min=p==Profile.ECONOMY?20:p==Profile.LONG_SESSION?15:10;
  if(!charging&&battery>=0&&battery<=min)return "Χαμηλή μπαταρία ("+battery+"%) — ασφαλής παύση";
  return "";
 }
 static Profile parse(String p){try{return Profile.valueOf(p);}catch(Exception e){return Profile.NORMAL;}}
}
