package com.jordansimsmith.tcgaccounting.accounts.server;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class TransactionIds {
  public static String format(String bankAccount, String bankTransactionId) {
    try {
      var identity = bankAccount.length() + ":" + bankAccount + bankTransactionId;
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256")
                  .digest(identity.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new RuntimeException(e);
    }
  }
}
