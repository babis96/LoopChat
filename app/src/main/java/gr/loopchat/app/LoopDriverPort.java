package gr.loopchat.app;

/** Main-thread execution boundary. No Activity, View, Context or Android types.
 * The current adapter is a migration bridge, not an independent runtime yet.
 */
interface LoopDriverPort {
 int epoch();
 boolean requested();
 boolean hasWork();
 boolean active();
 boolean evaluating();
 void tick();
 boolean pulse();
 void fault();
 void stop(String reason);
 void serviceStopped(int epoch);
 void serviceOwnsTicker();
 long interval();
 String notification();
}
