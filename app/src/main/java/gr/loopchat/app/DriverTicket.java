package gr.loopchat.app;

import java.util.UUID;

/** A notification from an earlier service instance cannot stop a later one with the same epoch. */
final class DriverTicket {
 private String token="";
 void renew(){token=UUID.randomUUID().toString();}
 String token(){return token;}
 boolean matches(String presented){return !token.isEmpty()&&token.equals(presented);}
 void clear(){token="";}
}
