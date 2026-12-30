package com.jordansimsmith.secrets;

import java.util.Objects;
import org.jspecify.annotations.NullMarked;
import software.amazon.awssdk.services.secretsmanager.SecretsManagerClient;
import software.amazon.awssdk.services.secretsmanager.model.GetSecretValueRequest;
import software.amazon.awssdk.services.secretsmanager.model.PutSecretValueRequest;

@NullMarked
public class SecretsManagerSecrets implements Secrets {
  private final SecretsManagerClient secretsClient;

  public SecretsManagerSecrets(SecretsManagerClient secretsClient) {
    this.secretsClient = secretsClient;
  }

  @Override
  public String get(String name) {
    var req = GetSecretValueRequest.builder().secretId(name).build();
    var res = secretsClient.getSecretValue(req);
    return Objects.requireNonNull(res.secretString(), "secret has no string value: " + name);
  }

  @Override
  public void put(String name, String value) {
    var req = PutSecretValueRequest.builder().secretId(name).secretString(value).build();
    secretsClient.putSecretValue(req);
  }
}
