package com.jordansimsmith.testcontainers;

import java.io.IOException;
import org.jspecify.annotations.NullMarked;
import org.testcontainers.utility.DockerImageName;

@NullMarked
public class LoadedImage {
  public static DockerImageName loadImage(String image, String loader) {
    try {
      var builder = new ProcessBuilder(loader);
      builder.redirectErrorStream(true);
      var process = builder.start();
      var code = process.waitFor();
      if (code != 0) {
        var error = new String(process.getInputStream().readAllBytes());
        throw new RuntimeException("failed to load image: " + image + " with error: " + error);
      }
    } catch (IOException | InterruptedException e) {
      throw new RuntimeException(e);
    }

    return DockerImageName.parse(image);
  }
}
