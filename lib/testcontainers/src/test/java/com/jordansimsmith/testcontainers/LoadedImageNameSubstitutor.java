package com.jordansimsmith.testcontainers;

import java.util.Objects;
import org.jspecify.annotations.NullMarked;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.ImageNameSubstitutor;
import org.testcontainers.utility.TestcontainersConfiguration;

@NullMarked
public class LoadedImageNameSubstitutor extends ImageNameSubstitutor {

  @Override
  public DockerImageName apply(DockerImageName original) {
    var imageName = original.getUnversionedPart();
    if (imageName.equals("testcontainers/ryuk")) {
      return LoadedImage.loadImage(
          getProperty("ryuk.image.name"), getProperty("ryuk.image.loader"));
    }

    if (imageName.equals("alpine")) {
      return LoadedImage.loadImage(
          getProperty("alpine.image.name"), getProperty("alpine.image.loader"));
    }

    var loadedPrefix = getProperty("loaded.image.prefix");
    if (imageName.startsWith(loadedPrefix)) {
      return original;
    }

    throw new IllegalArgumentException(
        "All images must be loaded, refusing to resolve image:" + original);
  }

  private static String getProperty(String key) {
    return Objects.requireNonNull(
        TestcontainersConfiguration.getInstance().getClasspathProperties().getProperty(key),
        "missing property: " + key);
  }

  @Override
  protected String getDescription() {
    return this.getClass().toString();
  }
}
