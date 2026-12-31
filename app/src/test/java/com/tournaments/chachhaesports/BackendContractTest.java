package com.tournaments.chachhaesports;
import com.google.gson.JsonParser;
import com.tournaments.chachhaesports.Models.*;
import static org.junit.Assert.*;
import org.junit.Test;

public class BackendContractTest {
 private Snap parse(String data){return new Snap("M1",JsonParser.parseString(data));}
 @Test public void balancesKeepPaise(){
  UserModel wallet=parse("{\"deposit\":10.25,\"bonus\":0,\"winnings\":1}").getValue(UserModel.class);
  assertEquals(10.25,wallet.getDeposit(),0.00001);
 }
 @Test public void acceptedSlotNamesAreOneBased(){
  Snap players=parse("{\"players\":[null,\"Alpha\",\"Bravo\"]}").child("players");
  assertEquals(2L,players.getChildrenCount());
  assertEquals("Alpha",players.child("1").getValue(String.class));
 }
 @Test public void matchNumericCapacityAndStringFee(){
  Match_model m=Match_model.fromSnapshot(parse("{\"tUser\":48,\"entryfee\":\"20\"}"));
  assertEquals("48",m.gettUser());assertEquals("20",m.getEntryfee());assertEquals("M1",m.getMatchid());
 }
 @Test public void missingRegistrationIsNotJoined(){
  assertFalse(parse("{\"state\":\"upcoming\"}").child("registration").exists());
 }
 @Test public void ledgerReferenceIsRetained(){
  txnModel t=parse("{\"txnId\":\"123456789012\",\"amount\":\"10\"}").getValue(txnModel.class);
  assertEquals("123456789012",t.getId());
 }
}
